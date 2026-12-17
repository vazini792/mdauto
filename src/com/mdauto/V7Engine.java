package com.mdauto;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * MDAuto v7 engine depth (module C). Original MDAuto code.
 *
 * <p>Adds, without touching Engine/Store:
 * <ul>
 *   <li>Per-action error policy: continue / stop / retry-with-backoff,
 *       stored per macro+action index (plus a global default), with a
 *       runner ({@link #runActionWithPolicy}) the integrator can call
 *       from Engine.execRange, and a flat detailed runner
 *       ({@link #runMacroDetailed}) for macros without flow markers.</li>
 *   <li>Execution-log detail model: one record per run with one row per
 *       action (timing, attempts, result, error), persisted to
 *       {@code v7_execlog.json} (newest first, capped).</li>
 *   <li>Variable inspector data: typed snapshot of global + local
 *       variables, diffing between two snapshots, search and formatting
 *       for a UI list.</li>
 *   <li>Action-block library storage: blocks in their own
 *       {@code action_blocks.json} (separate from macros.json) with
 *       CRUD, duplicate, extract-from-macro, import/export and
 *       input/output validation. Blocks reuse the Macro model with
 *       kind="block", so Engine.runBlock semantics stay identical once
 *       a block is synced into Store (see {@link BlockLibrary#syncToStore}).</li>
 *   <li>Password-encrypted backup: AES-256-GCM with a PBKDF2-HMAC-SHA256
 *       derived key, for export/import of the Store JSON backup.</li>
 * </ul>
 */
public final class V7Engine {
    private V7Engine() {}

    // ==================================================================
    // 1. Per-action error policy
    // ==================================================================

    public enum ErrorMode { CONTINUE, STOP, RETRY }

    /** What to do when one action fails (throws, or returns an
     *  "Error: ..." result string, which is how most Engine actions
     *  report failure). */
    public static final class ErrorPolicy {
        public ErrorMode mode = ErrorMode.CONTINUE;
        /** Extra attempts after the first failure (RETRY only), 0..10. */
        public int maxRetries = 2;
        /** Delay before retry n is backoffMs * n, capped at 30s. */
        public long backoffMs = 500;
        /** If non-empty, only retry when the error text contains this
         *  (case-insensitive); other errors fall through to CONTINUE. */
        public String retryOnlyIfContains = "";

        public ErrorPolicy() {}
        public ErrorPolicy(ErrorMode mode, int maxRetries, long backoffMs) {
            this.mode = mode == null ? ErrorMode.CONTINUE : mode;
            this.maxRetries = clampRetries(maxRetries);
            this.backoffMs = Math.max(0, Math.min(30000, backoffMs));
        }

        static int clampRetries(int n) { return Math.max(0, Math.min(10, n)); }

        /** Spec form used in UI fields / action comments:
         *  "continue", "stop", "retry", "retry:3", "retry:3:1000",
         *  "retry:3:1000:timeout" (last part = retryOnlyIfContains). */
        public static ErrorPolicy parse(String spec) {
            ErrorPolicy p = new ErrorPolicy();
            if (spec == null) return p;
            String s = spec.trim();
            if (s.isEmpty()) return p;
            String[] parts = s.split(":", 4);
            String head = parts[0].trim().toLowerCase(Locale.US);
            if ("stop".equals(head) || "halt".equals(head)
                    || "abort".equals(head)) {
                p.mode = ErrorMode.STOP;
            } else if ("retry".equals(head)) {
                p.mode = ErrorMode.RETRY;
                if (parts.length > 1) p.maxRetries =
                        clampRetries(parseInt(parts[1], p.maxRetries));
                if (parts.length > 2) p.backoffMs = Math.max(0,
                        Math.min(30000, parseLong(parts[2], p.backoffMs)));
                if (parts.length > 3) p.retryOnlyIfContains = parts[3].trim();
            } else {
                p.mode = ErrorMode.CONTINUE;
            }
            return p;
        }

        public String toSpec() {
            switch (mode) {
                case STOP: return "stop";
                case RETRY:
                    return "retry:" + maxRetries + ":" + backoffMs
                            + (retryOnlyIfContains.isEmpty() ? ""
                                    : ":" + retryOnlyIfContains);
                default: return "continue";
            }
        }

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("mode", mode.name().toLowerCase(Locale.US));
                o.put("maxRetries", maxRetries);
                o.put("backoffMs", backoffMs);
                o.put("retryOnlyIfContains", retryOnlyIfContains);
            } catch (Exception ignored) {}
            return o;
        }

        public static ErrorPolicy fromJson(JSONObject o) {
            if (o == null) return new ErrorPolicy();
            ErrorPolicy p = parse(o.optString("mode", "continue"));
            p.maxRetries = clampRetries(o.optInt("maxRetries", p.maxRetries));
            p.backoffMs = Math.max(0, Math.min(30000,
                    o.optLong("backoffMs", p.backoffMs)));
            p.retryOnlyIfContains = o.optString("retryOnlyIfContains", "");
            return p;
        }

        boolean shouldRetry(String errorText) {
            if (mode != ErrorMode.RETRY) return false;
            if (retryOnlyIfContains.isEmpty()) return true;
            return errorText != null && errorText.toLowerCase(Locale.US)
                    .contains(retryOnlyIfContains.toLowerCase(Locale.US));
        }
    }

    private static final String PREFS = "v7engine";

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Global default policy applied when an action has none of its own.
     *  Default is CONTINUE, matching pre-v7 Engine behaviour. */
    public static ErrorPolicy defaultPolicy(Context ctx) {
        return ErrorPolicy.parse(prefs(ctx).getString("default_policy", ""));
    }

    public static void setDefaultPolicy(Context ctx, ErrorPolicy p) {
        prefs(ctx).edit().putString("default_policy",
                p == null ? "" : p.toSpec()).apply();
    }

    /** Policy for one action of one macro. Keyed by macro id + index;
     *  if the macro is reordered the policy follows the slot, not the
     *  action — the editor should clear policies on reorder (see
     *  {@link #clearPolicies}). Falls back to the global default. */
    public static ErrorPolicy policyFor(Context ctx, Macro m, int actionIndex) {
        String spec = prefs(ctx).getString(
                "policy_" + m.id + "_" + actionIndex, null);
        return spec == null ? defaultPolicy(ctx) : ErrorPolicy.parse(spec);
    }

    public static void setPolicy(Context ctx, Macro m, int actionIndex,
                                 ErrorPolicy p) {
        SharedPreferences.Editor e = prefs(ctx).edit();
        String key = "policy_" + m.id + "_" + actionIndex;
        if (p == null) e.remove(key); else e.putString(key, p.toSpec());
        e.apply();
    }

    public static void clearPolicies(Context ctx, Macro m) {
        SharedPreferences sp = prefs(ctx);
        SharedPreferences.Editor e = sp.edit();
        String prefix = "policy_" + m.id + "_";
        for (String k : sp.getAll().keySet())
            if (k.startsWith(prefix)) e.remove(k);
        e.apply();
    }

    /** Outcome of running one action under a policy. */
    public static final class Outcome {
        public String result = "";
        public String error = "";      // "" when the action succeeded
        public int attempts = 1;
        public long durationMs = 0;
        /** True when the policy says the macro must stop here. */
        public boolean stopMacro = false;
        public boolean ok() { return error.isEmpty(); }
    }

    static boolean isErrorResult(String r) {
        return r != null && (r.startsWith("Error:")
                || r.contains("\nError:")
                || r.startsWith("Permission not granted"));
    }

    /**
     * Run one action honouring its error policy. This is the hook for
     * Engine.execRange: replace the plain runAction call in the default
     * branch with this and return FLOW_STOP when outcome.stopMacro.
     * Flow-marker actions (if/loop/...) must not be passed here.
     */
    public static Outcome runActionWithPolicy(Context ctx, Macro m,
            int actionIndex, Macro.ActionItem a, Map<String, String> vars) {
        ErrorPolicy policy = policyFor(ctx, m, actionIndex);
        Outcome out = new Outcome();
        long start = System.currentTimeMillis();
        while (true) {
            try {
                String r = Engine.runActionPublic(ctx, m, a, vars);
                out.result = r == null ? "" : r;
                out.error = isErrorResult(out.result) ? out.result : "";
            } catch (Exception e) {
                out.result = "Error: " + e.getMessage();
                out.error = out.result;
            }
            if (out.ok()) break;
            if (policy.shouldRetry(out.error)
                    && out.attempts <= policy.maxRetries) {
                long wait = Math.min(30000, policy.backoffMs * out.attempts);
                out.attempts++;
                if (wait > 0) {
                    try { Thread.sleep(wait); }
                    catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
                continue;
            }
            break;
        }
        out.durationMs = System.currentTimeMillis() - start;
        out.stopMacro = !out.ok() && policy.mode == ErrorMode.STOP;
        if (!out.ok() && out.attempts > 1)
            out.result += " (after " + out.attempts + " attempts)";
        if (out.stopMacro)
            out.result += " — macro stopped by error policy";
        return out;
    }

    // ==================================================================
    // 2. Execution-log detail model
    // ==================================================================

    /** One action row inside a run record. */
    public static final class ActionLog {
        public int index;
        public String type = "";
        public String label = "";
        public String paramPreview = "";
        public String result = "";
        public String error = "";
        public int attempts = 1;
        public long startedAt = 0;
        public long durationMs = 0;
        /** "ok" | "error" | "skipped" | "stopped" */
        public String status = "ok";

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("index", index); o.put("type", type);
                o.put("label", label); o.put("param", paramPreview);
                o.put("result", result); o.put("error", error);
                o.put("attempts", attempts); o.put("startedAt", startedAt);
                o.put("durationMs", durationMs); o.put("status", status);
            } catch (Exception ignored) {}
            return o;
        }

        public static ActionLog fromJson(JSONObject o) {
            ActionLog a = new ActionLog();
            a.index = o.optInt("index", 0);
            a.type = o.optString("type", "");
            a.label = o.optString("label", "");
            a.paramPreview = o.optString("param", "");
            a.result = o.optString("result", "");
            a.error = o.optString("error", "");
            a.attempts = o.optInt("attempts", 1);
            a.startedAt = o.optLong("startedAt", 0);
            a.durationMs = o.optLong("durationMs", 0);
            a.status = o.optString("status", "ok");
            return a;
        }
    }

    /** One whole macro run, with per-action detail. */
    public static final class ExecLog {
        public String id = UUID.randomUUID().toString();
        public String macroId = "";
        public String macroName = "";
        public String trigger = "";
        public long startedAt = 0;
        public long finishedAt = 0;
        /** "ok" | "error" | "stopped" | "skipped" */
        public String status = "ok";
        public String summary = "";
        public List<ActionLog> actions = new ArrayList<>();
        /** Variable names whose value changed during the run. */
        public List<String> changedVariables = new ArrayList<>();

        public long durationMs() {
            return finishedAt <= 0 ? 0 : Math.max(0, finishedAt - startedAt);
        }
        public int errorCount() {
            int n = 0;
            for (ActionLog a : actions) if (!a.error.isEmpty()) n++;
            return n;
        }

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id); o.put("macroId", macroId);
                o.put("macroName", macroName); o.put("trigger", trigger);
                o.put("startedAt", startedAt);
                o.put("finishedAt", finishedAt);
                o.put("status", status); o.put("summary", summary);
                JSONArray aa = new JSONArray();
                for (ActionLog a : actions) aa.put(a.toJson());
                o.put("actions", aa);
                JSONArray cv = new JSONArray();
                for (String s : changedVariables) cv.put(s);
                o.put("changedVariables", cv);
            } catch (Exception ignored) {}
            return o;
        }

        public static ExecLog fromJson(JSONObject o) {
            ExecLog e = new ExecLog();
            e.id = o.optString("id", e.id);
            e.macroId = o.optString("macroId", "");
            e.macroName = o.optString("macroName", "");
            e.trigger = o.optString("trigger", "");
            e.startedAt = o.optLong("startedAt", 0);
            e.finishedAt = o.optLong("finishedAt", 0);
            e.status = o.optString("status", "ok");
            e.summary = o.optString("summary", "");
            JSONArray aa = o.optJSONArray("actions");
            if (aa != null) for (int i = 0; i < aa.length(); i++) {
                JSONObject ao = aa.optJSONObject(i);
                if (ao != null) e.actions.add(ActionLog.fromJson(ao));
            }
            JSONArray cv = o.optJSONArray("changedVariables");
            if (cv != null) for (int i = 0; i < cv.length(); i++)
                e.changedVariables.add(cv.optString(i, ""));
            return e;
        }

        /** Plain-text rendering for a log-detail screen / share sheet. */
        public String format() {
            StringBuilder sb = new StringBuilder();
            sb.append(macroName).append("  [").append(status).append("]  ")
              .append(durationMs()).append("ms\n");
            sb.append("Trigger: ").append(trigger)
              .append("   Actions: ").append(actions.size())
              .append("   Errors: ").append(errorCount()).append('\n');
            for (ActionLog a : actions) {
                sb.append("  ").append(a.index + 1).append(". ")
                  .append(a.label.isEmpty() ? a.type : a.label)
                  .append(" — ").append(a.status)
                  .append(" (").append(a.durationMs).append("ms");
                if (a.attempts > 1)
                    sb.append(", ").append(a.attempts).append(" attempts");
                sb.append(")\n");
                if (!a.result.isEmpty())
                    sb.append("     ").append(preview(a.result, 300))
                      .append('\n');
            }
            if (!changedVariables.isEmpty())
                sb.append("Variables changed: ")
                  .append(join(changedVariables, ", ")).append('\n');
            return sb.toString();
        }
    }

    private static final int MAX_EXEC_LOGS = 100;

    private static File execLogFile(Context ctx) {
        return new File(ctx.getFilesDir(), "v7_execlog.json");
    }

    public static synchronized List<ExecLog> execLogs(Context ctx) {
        List<ExecLog> out = new ArrayList<>();
        try {
            File f = execLogFile(ctx);
            if (!f.exists()) return out;
            JSONArray arr = new JSONArray(Vars.readAll(f));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(ExecLog.fromJson(o));
            }
        } catch (Exception ignored) {}
        return out;
    }

    public static synchronized void recordExecLog(Context ctx, ExecLog log) {
        List<ExecLog> all = execLogs(ctx);
        all.add(0, log);
        while (all.size() > MAX_EXEC_LOGS) all.remove(all.size() - 1);
        try {
            JSONArray arr = new JSONArray();
            for (ExecLog e : all) arr.put(e.toJson());
            writeFile(execLogFile(ctx), arr.toString());
        } catch (Exception ignored) {}
        // Keep the existing coarse run history in sync.
        LogStore.add(ctx, log.macroName, log.trigger,
                log.summary.isEmpty() ? log.status : log.summary);
    }

    public static synchronized void clearExecLogs(Context ctx) {
        try { writeFile(execLogFile(ctx), "[]"); } catch (Exception ignored) {}
    }

    /** Filter helper for the log UI: macro name/id substring + status. */
    public static List<ExecLog> filterExecLogs(List<ExecLog> logs,
                                               String query, String status) {
        List<ExecLog> out = new ArrayList<>();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.US);
        for (ExecLog e : logs) {
            if (status != null && !status.isEmpty()
                    && !status.equalsIgnoreCase(e.status)) continue;
            if (!q.isEmpty()
                    && !e.macroName.toLowerCase(Locale.US).contains(q)
                    && !e.macroId.toLowerCase(Locale.US).contains(q)
                    && !e.trigger.toLowerCase(Locale.US).contains(q)) continue;
            out.add(e);
        }
        return out;
    }

    /**
     * Detailed runner for flat macros (no if/loop markers): runs each
     * action under its error policy, records an {@link ExecLog}, and
     * returns it. Macros using flow markers should keep going through
     * Engine (which the integrator can upgrade with
     * {@link #runActionWithPolicy}); this runner reports such markers
     * as skipped instead of mis-executing them. Blocking: call off the
     * main thread.
     */
    public static ExecLog runMacroDetailed(Context ctx, Macro m,
                                           Map<String, String> varsIn) {
        Map<String, String> vars = varsIn == null
                ? new HashMap<>() : new HashMap<>(varsIn);
        vars.put("macro_name", m.name);
        vars.put("macro_id", m.id);
        if (!vars.containsKey("trigger_type")) vars.put("trigger_type", m.trigger);
        Map<String, String> before = Vars.all(ctx);

        ExecLog log = new ExecLog();
        log.macroId = m.id; log.macroName = m.name; log.trigger = m.trigger;
        log.startedAt = System.currentTimeMillis();
        boolean stopped = false;
        StringBuilder summary = new StringBuilder();

        for (int i = 0; i < m.actions.size(); i++) {
            Macro.ActionItem a = m.actions.get(i);
            ActionLog row = new ActionLog();
            row.index = i; row.type = a.type;
            row.label = Macro.actionLabel(a.type);
            row.paramPreview = preview(
                    (a.param + (a.param2.isEmpty() ? "" : " | " + a.param2)), 120);
            row.startedAt = System.currentTimeMillis();
            if (stopped) {
                row.status = "skipped";
                row.result = "Skipped (macro stopped by error policy)";
                log.actions.add(row);
                continue;
            }
            if (isFlowMarker(a.type)) {
                row.status = "skipped";
                row.result = "Flow marker: run this macro via Engine "
                        + "(detailed runner handles flat macros)";
                log.actions.add(row);
                continue;
            }
            // v12: action-level constraints gate the detailed runner too.
            if (!a.constraints.isEmpty()
                    && !Engine.constraintsPass(ctx, a.constraints,
                            a.constraintsOr, vars)) {
                row.status = "skipped";
                row.result = "Skipped (action constraint not met)";
                log.actions.add(row);
                continue;
            }
            Outcome o = runActionWithPolicy(ctx, m, i, a, vars);
            row.result = o.result; row.error = o.error;
            row.attempts = o.attempts; row.durationMs = o.durationMs;
            row.status = o.ok() ? "ok" : (o.stopMacro ? "stopped" : "error");
            log.actions.add(row);
            if (summary.length() > 0) summary.append('\n');
            summary.append(row.label).append(": ").append(preview(o.result, 200));
            if (o.stopMacro) stopped = true;
        }

        log.finishedAt = System.currentTimeMillis();
        log.status = stopped ? "stopped"
                : (log.errorCount() > 0 ? "error" : "ok");
        log.summary = summary.length() == 0 ? "No actions" : summary.toString();
        Map<String, String> after = Vars.all(ctx);
        for (Map.Entry<String, String> e : after.entrySet())
            if (!e.getValue().equals(before.get(e.getKey())))
                log.changedVariables.add(e.getKey());
        Collections.sort(log.changedVariables);
        recordExecLog(ctx, log);
        return log;
    }

    static boolean isFlowMarker(String type) {
        if (type == null) return false;
        switch (type) {
            case "if": case "if_confirmed": case "else": case "else_if":
            case "else_if_confirmed": case "endif": case "loop":
            case "end_loop": case "break_loop": case "continue_loop":
            case "if_condition": case "confirm_next": case "repeat_previous":
                return true;
            default: return false;
        }
    }

    // ==================================================================
    // 3. Variable inspector data
    // ==================================================================

    public static final class VarInfo {
        public String name = "";
        public String value = "";
        /** Vars.typeOf vocabulary: boolean/integer/decimal/string/
         *  dictionary/array/color. */
        public String type = "string";
        /** "global" (persisted) or "local" (run-scoped). */
        public String scope = "global";
        public int size = 0;          // chars, or entries for dict/array
        public String preview = "";

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("name", name); o.put("value", value);
                o.put("type", type); o.put("scope", scope);
                o.put("size", size); o.put("preview", preview);
            } catch (Exception ignored) {}
            return o;
        }
    }

    /** Typed snapshot of all variables: persisted globals plus the
     *  optional run-local map (locals shadow globals of the same name). */
    public static List<VarInfo> inspectVariables(Context ctx,
                                                 Map<String, String> locals) {
        Map<String, VarInfo> byName = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : Vars.all(ctx).entrySet())
            byName.put(e.getKey(), varInfo(e.getKey(), e.getValue(), "global"));
        if (locals != null)
            for (Map.Entry<String, String> e : locals.entrySet())
                byName.put(e.getKey(), varInfo(e.getKey(),
                        e.getValue() == null ? "" : e.getValue(), "local"));
        List<VarInfo> out = new ArrayList<>(byName.values());
        Collections.sort(out, (a, b) -> a.name.compareToIgnoreCase(b.name));
        return out;
    }

    private static VarInfo varInfo(String name, String value, String scope) {
        VarInfo v = new VarInfo();
        v.name = name; v.value = value == null ? "" : value; v.scope = scope;
        v.type = Vars.typeOf(v.value);
        v.preview = preview(v.value.replace('\n', ' '), 80);
        if ("dictionary".equals(v.type)) {
            try { v.size = new JSONObject(v.value).length(); }
            catch (Exception e) { v.size = v.value.length(); }
        } else if ("array".equals(v.type)) {
            try { v.size = new JSONArray(v.value).length(); }
            catch (Exception e) { v.size = v.value.length(); }
        } else {
            v.size = v.value.length();
        }
        return v;
    }

    /** Names added / removed / changed between two global snapshots. */
    public static final class VarDiff {
        public List<String> added = new ArrayList<>();
        public List<String> removed = new ArrayList<>();
        public List<String> changed = new ArrayList<>();
        public boolean isEmpty() {
            return added.isEmpty() && removed.isEmpty() && changed.isEmpty();
        }
        public String format() {
            if (isEmpty()) return "No variable changes";
            StringBuilder sb = new StringBuilder();
            if (!added.isEmpty()) sb.append("+ ").append(join(added, ", ")).append('\n');
            if (!changed.isEmpty()) sb.append("~ ").append(join(changed, ", ")).append('\n');
            if (!removed.isEmpty()) sb.append("- ").append(join(removed, ", ")).append('\n');
            return sb.toString().trim();
        }
    }

    public static VarDiff diffVariables(Map<String, String> before,
                                        Map<String, String> after) {
        VarDiff d = new VarDiff();
        if (before == null) before = Collections.emptyMap();
        if (after == null) after = Collections.emptyMap();
        for (Map.Entry<String, String> e : after.entrySet()) {
            if (!before.containsKey(e.getKey())) d.added.add(e.getKey());
            else if (!e.getValue().equals(before.get(e.getKey())))
                d.changed.add(e.getKey());
        }
        for (String k : before.keySet())
            if (!after.containsKey(k)) d.removed.add(k);
        Collections.sort(d.added);
        Collections.sort(d.removed);
        Collections.sort(d.changed);
        return d;
    }

    /** Inspector search: name/value substring + optional type filter. */
    public static List<VarInfo> filterVariables(List<VarInfo> vars,
                                                String query, String type) {
        List<VarInfo> out = new ArrayList<>();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.US);
        for (VarInfo v : vars) {
            if (type != null && !type.isEmpty()
                    && !type.equalsIgnoreCase(v.type)) continue;
            if (!q.isEmpty()
                    && !v.name.toLowerCase(Locale.US).contains(q)
                    && !v.value.toLowerCase(Locale.US).contains(q)) continue;
            out.add(v);
        }
        return out;
    }

    public static String formatVariables(List<VarInfo> vars) {
        StringBuilder sb = new StringBuilder();
        for (VarInfo v : vars)
            sb.append(v.name).append(" (").append(v.type)
              .append(", ").append(v.scope).append(") = ")
              .append(v.preview).append('\n');
        return sb.toString().trim();
    }

    // ==================================================================
    // 4. Action-block library storage
    // ==================================================================

    /**
     * Reusable action blocks in their own file, so the library can be
     * browsed/exported independently of the macro list. A block is a
     * Macro with kind="block"; {@link #syncToStore} mirrors the library
     * into macros.json so the existing run_block action finds blocks by
     * name/id exactly as before.
     */
    public static final class BlockLibrary {
        private BlockLibrary() {}

        private static File file(Context ctx) {
            return new File(ctx.getFilesDir(), "action_blocks.json");
        }

        public static synchronized List<Macro> list(Context ctx) {
            List<Macro> out = new ArrayList<>();
            try {
                File f = file(ctx);
                if (!f.exists()) return out;
                JSONArray arr = new JSONArray(Vars.readAll(f));
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    Macro b = Macro.fromJson(o);
                    b.kind = "block";
                    out.add(b);
                }
            } catch (Exception ignored) {}
            Collections.sort(out,
                    (a, b) -> a.name.compareToIgnoreCase(b.name));
            return out;
        }

        public static synchronized void saveAll(Context ctx, List<Macro> blocks) {
            try {
                JSONArray arr = new JSONArray();
                for (Macro b : blocks) { b.kind = "block"; arr.put(b.toJson()); }
                writeFile(file(ctx), arr.toString());
            } catch (Exception ignored) {}
        }

        public static synchronized Macro byNameOrId(Context ctx, String key) {
            if (key == null) return null;
            String k = key.trim();
            for (Macro b : list(ctx)) if (b.id.equals(k)) return b;
            for (Macro b : list(ctx)) if (b.name.equalsIgnoreCase(k)) return b;
            return null;
        }

        /** Insert or replace by id. Returns the stored block. */
        public static synchronized Macro upsert(Context ctx, Macro block) {
            block.kind = "block";
            List<Macro> all = list(ctx);
            for (int i = 0; i < all.size(); i++)
                if (all.get(i).id.equals(block.id)) {
                    all.set(i, block); saveAll(ctx, all); return block;
                }
            all.add(block); saveAll(ctx, all);
            return block;
        }

        public static synchronized boolean delete(Context ctx, String id) {
            List<Macro> all = list(ctx);
            boolean removed = all.removeIf(b -> b.id.equals(id));
            if (removed) saveAll(ctx, all);
            return removed;
        }

        /** Copy with a fresh id and " (copy)" name suffix. */
        public static synchronized Macro duplicate(Context ctx, String id) {
            Macro src = byNameOrId(ctx, id);
            if (src == null) return null;
            Macro copy = Macro.fromJson(src.toJson());
            copy.id = UUID.randomUUID().toString();
            copy.name = src.name + " (copy)";
            return upsert(ctx, copy);
        }

        /**
         * Extract actions[from..to) of a macro into a new library block.
         * The source macro is left unchanged; the editor can then replace
         * the range with a run_block action naming the new block.
         */
        public static synchronized Macro extractFromMacro(Context ctx, Macro src,
                int from, int to, String blockName,
                String inputs, String outputs) {
            Macro b = new Macro();
            b.actions.clear();
            int lo = Math.max(0, from);
            int hi = Math.min(src.actions.size(), to);
            for (int i = lo; i < hi; i++) {
                Macro.ActionItem a = src.actions.get(i);
                b.actions.add(new Macro.ActionItem(a.type, a.param, a.param2));
            }
            if (b.actions.isEmpty())
                b.actions.add(new Macro.ActionItem("toast", "", ""));
            b.name = blockName == null || blockName.trim().isEmpty()
                    ? src.name + " block" : blockName.trim();
            b.category = src.category;
            b.trigger = "manual";
            b.blockInputs = inputs == null ? "" : inputs;
            b.blockOutputs = outputs == null ? "" : outputs;
            return upsert(ctx, b);
        }

        /** Problems with a block's declared interface; empty = valid.
         *  Checks duplicate/blank input+output names and self-reference
         *  (a block invoking itself by name would recurse to the depth
         *  guard). */
        public static List<String> validate(Macro block) {
            List<String> problems = new ArrayList<>();
            List<String> seen = new ArrayList<>();
            for (String raw : (block.blockInputs + "," + block.blockOutputs)
                    .split(",")) {
                String n = raw.trim();
                if (n.isEmpty()) continue;
                if (seen.contains(n.toLowerCase(Locale.US)))
                    problems.add("Duplicate variable in interface: " + n);
                seen.add(n.toLowerCase(Locale.US));
            }
            for (Macro.ActionItem a : block.actions)
                if ("run_block".equals(a.type)
                        && a.param.trim().equalsIgnoreCase(block.name))
                    problems.add("Block invokes itself by name");
            if (block.actions.isEmpty()) problems.add("Block has no actions");
            return problems;
        }

        /** How many macros/blocks invoke this block via run_block. */
        public static int usageCount(Context ctx, Macro block) {
            int n = 0;
            List<Macro> all = new ArrayList<>(Store.load(ctx));
            all.addAll(list(ctx));
            for (Macro m : all) {
                if (m.id.equals(block.id)) continue;
                for (Macro.ActionItem a : m.actions)
                    if ("run_block".equals(a.type)
                            && (a.param.trim().equalsIgnoreCase(block.name)
                                || a.param.trim().equals(block.id))) { n++; break; }
            }
            return n;
        }

        /** Mirror library blocks into macros.json (replacing same-id
         *  entries) so Engine.runBlock resolves them. Returns count. */
        public static synchronized int syncToStore(Context ctx) {
            List<Macro> blocks = list(ctx);
            for (Macro b : blocks) Store.update(ctx, b);
            return blocks.size();
        }

        /** Adopt blocks already living in macros.json into the library
         *  (one-time migration path). Returns count adopted. */
        public static synchronized int adoptFromStore(Context ctx) {
            int n = 0;
            for (Macro m : Store.load(ctx))
                if ("block".equals(m.kind)) { upsert(ctx, m); n++; }
            return n;
        }

        public static String exportJson(Context ctx) {
            try {
                JSONObject root = new JSONObject();
                root.put("app", "MDAuto");
                root.put("kind", "action-blocks");
                root.put("version", 1);
                JSONArray arr = new JSONArray();
                for (Macro b : list(ctx)) arr.put(b.toJson());
                root.put("blocks", arr);
                return root.toString(2);
            } catch (Exception e) { return "{}"; }
        }

        /** Import library JSON (or a bare array). Id collisions get
         *  fresh ids. Returns count imported, -1 on parse failure. */
        public static synchronized int importJson(Context ctx, String text) {
            try {
                JSONArray arr;
                String t = text.trim();
                if (t.startsWith("[")) arr = new JSONArray(t);
                else {
                    JSONObject root = new JSONObject(t);
                    arr = root.optJSONArray("blocks");
                    if (arr == null) arr = root.optJSONArray("macros");
                    if (arr == null) return -1;
                }
                List<String> ids = new ArrayList<>();
                for (Macro b : list(ctx)) ids.add(b.id);
                int count = 0;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    Macro b = Macro.fromJson(o);
                    if (ids.contains(b.id))
                        b.id = UUID.randomUUID().toString();
                    ids.add(b.id);
                    upsert(ctx, b);
                    count++;
                }
                return count;
            } catch (Exception e) { return -1; }
        }
    }

    // ==================================================================
    // 5. Password-encrypted backup (AES-256-GCM + PBKDF2)
    // ==================================================================

    /**
     * Envelope format (text-safe, so it can go through share sheets and
     * files alike):
     * <pre>
     * MDAUTO-ENC1
     * iterations=&lt;n&gt;
     * &lt;base64(salt[16] || iv[12] || AES-GCM ciphertext+tag)&gt;
     * </pre>
     * Key: PBKDF2-HMAC-SHA256, 120k iterations by default, 256-bit.
     * A wrong password fails GCM tag verification — there is no
     * password hint or recovery, by design.
     */
    public static final class BackupCrypto {
        private BackupCrypto() {}

        public static final String HEADER = "MDAUTO-ENC1";
        public static final int DEFAULT_ITERATIONS = 120000;
        private static final int SALT_BYTES = 16;
        private static final int IV_BYTES = 12;
        private static final int KEY_BITS = 256;

        public static boolean isEncrypted(String text) {
            return text != null && text.trim().startsWith(HEADER);
        }

        public static String encrypt(String plainText, char[] password)
                throws Exception {
            return encrypt(plainText, password, DEFAULT_ITERATIONS);
        }

        public static String encrypt(String plainText, char[] password,
                                     int iterations) throws Exception {
            if (password == null || password.length == 0)
                throw new IllegalArgumentException("Password is empty");
            SecureRandom rnd = new SecureRandom();
            byte[] salt = new byte[SALT_BYTES]; rnd.nextBytes(salt);
            byte[] iv = new byte[IV_BYTES]; rnd.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(password, salt, iterations),
                    new GCMParameterSpec(128, iv));
            byte[] ct = cipher.doFinal(
                    plainText.getBytes(StandardCharsets.UTF_8));
            byte[] blob = new byte[salt.length + iv.length + ct.length];
            System.arraycopy(salt, 0, blob, 0, salt.length);
            System.arraycopy(iv, 0, blob, salt.length, iv.length);
            System.arraycopy(ct, 0, blob, salt.length + iv.length, ct.length);
            return HEADER + "\niterations=" + iterations + "\n"
                    + base64Encode(blob) + "\n";
        }

        /** @throws Exception with a user-readable message on wrong
         *  password or corrupt input. */
        public static String decrypt(String envelope, char[] password)
                throws Exception {
            if (!isEncrypted(envelope))
                throw new IllegalArgumentException(
                        "Not an MDAuto encrypted backup");
            if (password == null || password.length == 0)
                throw new IllegalArgumentException("Password is empty");
            int iterations = DEFAULT_ITERATIONS;
            StringBuilder b64 = new StringBuilder();
            for (String line : envelope.trim().split("\\r?\\n")) {
                String l = line.trim();
                if (l.equals(HEADER) || l.isEmpty()) continue;
                if (l.startsWith("iterations=")) {
                    iterations = parseInt(l.substring("iterations=".length()),
                            DEFAULT_ITERATIONS);
                } else b64.append(l);
            }
            byte[] blob;
            try { blob = base64Decode(b64.toString()); }
            catch (Exception e) {
                throw new IllegalArgumentException("Backup data is corrupt");
            }
            if (blob.length <= SALT_BYTES + IV_BYTES)
                throw new IllegalArgumentException("Backup data is corrupt");
            byte[] salt = new byte[SALT_BYTES];
            byte[] iv = new byte[IV_BYTES];
            System.arraycopy(blob, 0, salt, 0, SALT_BYTES);
            System.arraycopy(blob, SALT_BYTES, iv, 0, IV_BYTES);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(password, salt, iterations),
                    new GCMParameterSpec(128, iv));
            try {
                byte[] pt = cipher.doFinal(blob, SALT_BYTES + IV_BYTES,
                        blob.length - SALT_BYTES - IV_BYTES);
                return new String(pt, StandardCharsets.UTF_8);
            } catch (Exception e) {
                throw new IllegalArgumentException(
                        "Wrong password or corrupt backup");
            }
        }

        private static SecretKeySpec key(char[] password, byte[] salt,
                                         int iterations) throws Exception {
            PBEKeySpec spec = new PBEKeySpec(password, salt,
                    Math.max(10000, iterations), KEY_BITS);
            try {
                byte[] raw = SecretKeyFactory
                        .getInstance("PBKDF2WithHmacSHA256")
                        .generateSecret(spec).getEncoded();
                return new SecretKeySpec(raw, "AES");
            } finally { spec.clearPassword(); }
        }

        /** Encrypted export of the full Store backup (macros+variables). */
        public static String exportEncrypted(Context ctx, char[] password)
                throws Exception {
            return encrypt(Store.exportJson(ctx), password);
        }

        /** Decrypt + import. Returns macros imported (Store semantics),
         *  or throws with a readable message. */
        public static int importEncrypted(Context ctx, String envelope,
                                          char[] password) throws Exception {
            String json = decrypt(envelope, password);
            int n = Store.importJson(ctx, json);
            if (n < 0) throw new IllegalArgumentException(
                    "Decrypted backup is not valid MDAuto JSON");
            return n;
        }
    }

    // ==================================================================
    // Small pure-Java helpers (no android.util.Base64: minSdk 24 has no
    // java.util.Base64 either, that arrived in API 26)
    // ==================================================================

    private static final char[] B64 =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
                    .toCharArray();

    static String base64Encode(byte[] data) {
        StringBuilder sb = new StringBuilder((data.length + 2) / 3 * 4);
        for (int i = 0; i < data.length; i += 3) {
            int b0 = data[i] & 0xFF;
            int b1 = i + 1 < data.length ? data[i + 1] & 0xFF : 0;
            int b2 = i + 2 < data.length ? data[i + 2] & 0xFF : 0;
            sb.append(B64[b0 >> 2]);
            sb.append(B64[((b0 & 3) << 4) | (b1 >> 4)]);
            sb.append(i + 1 < data.length
                    ? B64[((b1 & 0xF) << 2) | (b2 >> 6)] : '=');
            sb.append(i + 2 < data.length ? B64[b2 & 0x3F] : '=');
        }
        return sb.toString();
    }

    static byte[] base64Decode(String s) {
        int[] rev = new int[128];
        java.util.Arrays.fill(rev, -1);
        for (int i = 0; i < B64.length; i++) rev[B64[i]] = i;
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        int acc = 0, bits = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '=' || Character.isWhitespace(c)) continue;
            if (c >= 128 || rev[c] < 0)
                throw new IllegalArgumentException("Bad base64");
            acc = (acc << 6) | rev[c];
            bits += 6;
            if (bits >= 8) {
                bits -= 8;
                out.write((acc >> bits) & 0xFF);
            }
        }
        return out.toByteArray();
    }

    static String preview(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    static String join(List<String> parts, String sep) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (sb.length() > 0) sb.append(sep);
            sb.append(p);
        }
        return sb.toString();
    }

    static int parseInt(String s, int fallback) {
        try { return Integer.parseInt(s.trim()); }
        catch (Exception e) { return fallback; }
    }

    static long parseLong(String s, long fallback) {
        try { return Long.parseLong(s.trim()); }
        catch (Exception e) { return fallback; }
    }

    private static void writeFile(File f, String text) throws Exception {
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    /** Iterate a JSONObject's keys as a list (org.json has no keySet). */
    static List<String> jsonKeys(JSONObject o) {
        List<String> keys = new ArrayList<>();
        Iterator<String> it = o.keys();
        while (it.hasNext()) keys.add(it.next());
        return keys;
    }
}
