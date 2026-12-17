package com.mdauto;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;

/**
 * MDAuto v8 engine depth: execution profiler, error classification with
 * friendly bilingual explanations, a persisted error journal, a per-macro
 * circuit breaker, guarded execution with retry, and macro/catalog
 * validation. Sits on top of {@link V7Engine} (error policies, detailed
 * exec logs) and {@link Engine}; it does not replace either.
 *
 * Integrator hooks (see V8-SCREENS-NOTES.md):
 *   - call {@link #runMacroProfiled} instead of
 *     V7Engine.runMacroDetailed for flat macros, or feed any ExecLog to
 *     {@link Profiler#recordExecLog} after a run;
 *   - call {@link Profiler#record} / {@link Errors#record} from the
 *     Engine action loop if profiling flow-marker macros too;
 *   - gate trigger firing with {@link CircuitBreaker#allow}.
 *
 * Original MDAuto code.
 */
public final class V8Engine {
    private V8Engine() {}

    private static final String PREFS = "v8engine";

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static String readFile(File f) {
        try { return Vars.readAll(f); } catch (Exception e) { return ""; }
    }

    static void writeFile(File f, String text) {
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
    }

    // ==================================================================
    // 1. Execution profiler
    // ==================================================================

    /**
     * Timing statistics per key (macro id, or "action:<type>").
     * Keeps the last {@link #MAX_SAMPLES} durations per key so p50/p95
     * are real percentiles of recent runs, not estimates. Persisted to
     * v8_profile.json; recording is cheap and can be switched off.
     */
    public static final class Profiler {
        private Profiler() {}

        public static final int MAX_SAMPLES = 200;
        public static final String KEY_ENABLED = "profiler_enabled";

        public static boolean enabled(Context ctx) {
            return prefs(ctx).getBoolean(KEY_ENABLED, true);
        }

        public static void setEnabled(Context ctx, boolean on) {
            prefs(ctx).edit().putBoolean(KEY_ENABLED, on).apply();
        }

        /** Statistics for one profiled key. */
        public static final class Stats {
            public String key = "";
            public String label = "";
            public int count = 0;
            public int errors = 0;
            public long totalMs = 0;
            public long minMs = Long.MAX_VALUE;
            public long maxMs = 0;
            public long lastMs = 0;
            public long lastAt = 0;
            public final List<Long> samples = new ArrayList<>();

            public double avgMs() {
                return count == 0 ? 0 : (double) totalMs / count;
            }
            public double errorRate() {
                return count == 0 ? 0 : (double) errors / count;
            }
            /** Real percentile over retained samples; 0 when empty. */
            public long percentile(int p) {
                if (samples.isEmpty()) return 0;
                List<Long> s = new ArrayList<>(samples);
                Collections.sort(s);
                int idx = (int) Math.ceil(p / 100.0 * s.size()) - 1;
                if (idx < 0) idx = 0;
                if (idx >= s.size()) idx = s.size() - 1;
                return s.get(idx);
            }
            public long p50() { return percentile(50); }
            public long p95() { return percentile(95); }

            public JSONObject toJson() {
                JSONObject o = new JSONObject();
                try {
                    o.put("key", key); o.put("label", label);
                    o.put("count", count); o.put("errors", errors);
                    o.put("totalMs", totalMs);
                    o.put("minMs", minMs == Long.MAX_VALUE ? 0 : minMs);
                    o.put("maxMs", maxMs); o.put("lastMs", lastMs);
                    o.put("lastAt", lastAt);
                    JSONArray a = new JSONArray();
                    for (Long v : samples) a.put(v.longValue());
                    o.put("samples", a);
                } catch (Exception ignored) {}
                return o;
            }

            public static Stats fromJson(JSONObject o) {
                Stats s = new Stats();
                s.key = o.optString("key", "");
                s.label = o.optString("label", "");
                s.count = o.optInt("count", 0);
                s.errors = o.optInt("errors", 0);
                s.totalMs = o.optLong("totalMs", 0);
                s.minMs = o.optLong("minMs", 0);
                if (s.count == 0) s.minMs = Long.MAX_VALUE;
                s.maxMs = o.optLong("maxMs", 0);
                s.lastMs = o.optLong("lastMs", 0);
                s.lastAt = o.optLong("lastAt", 0);
                JSONArray a = o.optJSONArray("samples");
                if (a != null) for (int i = 0; i < a.length(); i++)
                    s.samples.add(a.optLong(i, 0));
                return s;
            }

            public String format(boolean fa) {
                return (label.isEmpty() ? key : label)
                        + " — " + count + (fa ? " اجرا" : " runs")
                        + ", " + (fa ? "میانگین " : "avg ")
                        + Math.round(avgMs()) + "ms"
                        + ", p50 " + p50() + "ms, p95 " + p95() + "ms"
                        + ", max " + maxMs + "ms"
                        + (errors > 0 ? ", " + errors
                                + (fa ? " خطا" : " errors") : "");
            }
        }

        private static File file(Context ctx) {
            return new File(ctx.getFilesDir(), "v8_profile.json");
        }

        private static Map<String, Stats> cache;

        public static synchronized Map<String, Stats> all(Context ctx) {
            if (cache != null) return cache;
            Map<String, Stats> out = new LinkedHashMap<>();
            try {
                String text = readFile(file(ctx));
                if (!text.trim().isEmpty()) {
                    JSONArray arr = new JSONArray(text);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        Stats s = Stats.fromJson(o);
                        if (!s.key.isEmpty()) out.put(s.key, s);
                    }
                }
            } catch (Exception ignored) {}
            cache = out;
            return cache;
        }

        private static synchronized void persist(Context ctx) {
            try {
                JSONArray arr = new JSONArray();
                for (Stats s : all(ctx).values()) arr.put(s.toJson());
                writeFile(file(ctx), arr.toString());
            } catch (Exception ignored) {}
        }

        /** Record one timing. No-op when the profiler is switched off. */
        public static synchronized void record(Context ctx, String key,
                String label, long durationMs, boolean error) {
            if (ctx == null || key == null || key.isEmpty()) return;
            if (!enabled(ctx)) return;
            Stats s = all(ctx).get(key);
            if (s == null) {
                s = new Stats(); s.key = key;
                all(ctx).put(key, s);
            }
            if (label != null && !label.isEmpty()) s.label = label;
            long d = Math.max(0, durationMs);
            s.count++;
            if (error) s.errors++;
            s.totalMs += d;
            s.minMs = Math.min(s.minMs, d);
            s.maxMs = Math.max(s.maxMs, d);
            s.lastMs = d;
            s.lastAt = System.currentTimeMillis();
            s.samples.add(d);
            while (s.samples.size() > MAX_SAMPLES) s.samples.remove(0);
            persist(ctx);
        }

        /** Feed a finished detailed run: macro total + every action. */
        public static void recordExecLog(Context ctx, V7Engine.ExecLog log) {
            if (log == null) return;
            record(ctx, "macro:" + log.macroId, log.macroName,
                    log.durationMs(), !"ok".equals(log.status));
            for (V7Engine.ActionLog a : log.actions) {
                if ("skipped".equals(a.status)) continue;
                record(ctx, "action:" + a.type,
                        a.label.isEmpty() ? Macro.actionLabel(a.type)
                                : a.label,
                        a.durationMs, !a.error.isEmpty());
            }
        }

        public static Stats forMacro(Context ctx, String macroId) {
            return all(ctx).get("macro:" + macroId);
        }

        public static Stats forAction(Context ctx, String type) {
            return all(ctx).get("action:" + type);
        }

        /** Keys with the given prefix ("macro:"/"action:"), slowest
         *  average first. */
        public static List<Stats> slowest(Context ctx, String prefix,
                                          int limit) {
            List<Stats> out = new ArrayList<>();
            for (Stats s : all(ctx).values())
                if (prefix == null || s.key.startsWith(prefix)) out.add(s);
            Collections.sort(out, (a, b) ->
                    Double.compare(b.avgMs(), a.avgMs()));
            if (limit > 0 && out.size() > limit)
                return new ArrayList<>(out.subList(0, limit));
            return out;
        }

        /** Keys with the highest error rate (at least 3 runs). */
        public static List<Stats> mostErrorProne(Context ctx, int limit) {
            List<Stats> out = new ArrayList<>();
            for (Stats s : all(ctx).values())
                if (s.count >= 3 && s.errors > 0) out.add(s);
            Collections.sort(out, (a, b) ->
                    Double.compare(b.errorRate(), a.errorRate()));
            if (limit > 0 && out.size() > limit)
                return new ArrayList<>(out.subList(0, limit));
            return out;
        }

        public static synchronized void clear(Context ctx) {
            cache = new LinkedHashMap<>();
            writeFile(file(ctx), "[]");
        }

        /** Plain-text report for the log viewer / share sheet. */
        public static String formatReport(Context ctx, boolean fa) {
            StringBuilder sb = new StringBuilder();
            sb.append(fa ? "گزارش کارایی ماکروها\n" : "Macro performance\n");
            List<Stats> macros = slowest(ctx, "macro:", 20);
            if (macros.isEmpty())
                sb.append(fa ? "هنوز داده‌ای ثبت نشده است.\n"
                        : "No runs recorded yet.\n");
            for (Stats s : macros) sb.append("• ").append(s.format(fa))
                    .append('\n');
            sb.append(fa ? "\nکندترین اکشن‌ها\n" : "\nSlowest actions\n");
            for (Stats s : slowest(ctx, "action:", 15))
                sb.append("• ").append(s.format(fa)).append('\n');
            List<Stats> bad = mostErrorProne(ctx, 10);
            if (!bad.isEmpty()) {
                sb.append(fa ? "\nپرخطاترین‌ها\n" : "\nMost error-prone\n");
                for (Stats s : bad) sb.append("• ").append(s.format(fa))
                        .append('\n');
            }
            return sb.toString().trim();
        }

        /** Pure percentile helper (also used by V8Tests). */
        public static long percentileOf(List<Long> values, int p) {
            Stats s = new Stats();
            s.samples.addAll(values);
            return s.percentile(p);
        }
    }

    // ==================================================================
    // 2. Error classification + journal
    // ==================================================================

    /** Coarse error categories with bilingual explanation + fix hint. */
    public enum ErrorCategory {
        PERMISSION, NETWORK, TIMEOUT, FILE, PARSE, NOT_FOUND,
        SECURITY, STATE, UNKNOWN
    }

    public static final class ClassifiedError {
        public ErrorCategory category = ErrorCategory.UNKNOWN;
        public String raw = "";
        public boolean retryable = false;

        public String title(boolean fa) {
            switch (category) {
                case PERMISSION: return fa ? "دسترسی داده نشده"
                        : "Permission not granted";
                case NETWORK: return fa ? "خطای شبکه" : "Network error";
                case TIMEOUT: return fa ? "تمام شدن زمان انتظار"
                        : "Timed out";
                case FILE: return fa ? "خطای فایل" : "File error";
                case PARSE: return fa ? "داده نامعتبر" : "Invalid data";
                case NOT_FOUND: return fa ? "یافت نشد" : "Not found";
                case SECURITY: return fa ? "خطای امنیتی"
                        : "Security error";
                case STATE: return fa ? "وضعیت نامناسب دستگاه"
                        : "Device state problem";
                default: return fa ? "خطای نامشخص" : "Unknown error";
            }
        }

        public String hint(boolean fa) {
            switch (category) {
                case PERMISSION: return fa
                        ? "از «دستیار دسترسی‌ها» دسترسی لازم این قابلیت را فعال کنید."
                        : "Open the permission wizard and grant what this feature needs.";
                case NETWORK: return fa
                        ? "اتصال اینترنت و نشانی مقصد را بررسی کنید؛ تلاش دوباره ممکن است موفق شود."
                        : "Check the connection and destination; a retry may succeed.";
                case TIMEOUT: return fa
                        ? "مقصد دیر پاسخ داد؛ زمان انتظار را بیشتر کنید یا دوباره تلاش کنید."
                        : "The destination was slow; raise the timeout or retry.";
                case FILE: return fa
                        ? "مسیر فایل و دسترسی حافظه را بررسی کنید."
                        : "Check the file path and storage access.";
                case PARSE: return fa
                        ? "قالب داده (JSON/عدد/تاریخ) با انتظار اکشن نمی‌خواند."
                        : "The data format (JSON/number/date) does not match what the action expects.";
                case NOT_FOUND: return fa
                        ? "برنامه، فایل یا مقصد موردنظر روی دستگاه نیست."
                        : "The app, file or target does not exist on this device.";
                case SECURITY: return fa
                        ? "گواهی، رمز یا سیاست امنیتی مانع شد."
                        : "A certificate, password or security policy blocked it.";
                case STATE: return fa
                        ? "قابلیت لازم (مثل وای‌فای یا بلوتوث) خاموش یا در دسترس نیست."
                        : "A needed feature (Wi-Fi, Bluetooth, …) is off or unavailable.";
                default: return fa
                        ? "جزئیات خام خطا در گزارش ثبت شده است."
                        : "The raw error detail was recorded in the log.";
            }
        }
    }

    public static final class Errors {
        private Errors() {}

        private static final int MAX_JOURNAL = 300;

        /** Classify an Engine result string / exception message. */
        public static ClassifiedError classify(String raw) {
            ClassifiedError c = new ClassifiedError();
            c.raw = raw == null ? "" : raw;
            String s = c.raw.toLowerCase(Locale.US);
            if (containsAny(s, "permission", "not granted", "denied",
                    "securityexception", "requires android.permission",
                    "accessibility service is not", "not enabled in settings")) {
                c.category = ErrorCategory.PERMISSION;
            } else if (containsAny(s, "timeout", "timed out",
                    "sockettimeout")) {
                c.category = ErrorCategory.TIMEOUT;
                c.retryable = true;
            } else if (containsAny(s, "unknownhost", "no internet",
                    "network", "connection refused", "connection reset",
                    "unable to resolve", "failed to connect",
                    "econnrefused", "unreachable")) {
                c.category = ErrorCategory.NETWORK;
                c.retryable = true;
            } else if (containsAny(s, "certificate", "ssl", "tls",
                    "handshake", "wrong password", "decrypt",
                    "bad padding", "aeadbadtag")) {
                c.category = ErrorCategory.SECURITY;
            } else if (containsAny(s, "no such file", "filenotfound",
                    "enoent", "is a directory", "permission denied: /",
                    "read-only", "no space")) {
                c.category = ErrorCategory.FILE;
            } else if (containsAny(s, "json", "parse", "numberformat",
                    "malformed", "invalid format", "unexpected token",
                    "for input string")) {
                c.category = ErrorCategory.PARSE;
            } else if (containsAny(s, "not found", "no activity found",
                    "activitynotfound", "package not", "no such app",
                    "does not exist")) {
                c.category = ErrorCategory.NOT_FOUND;
            } else if (containsAny(s, "bluetooth is off", "wifi is off",
                    "wi-fi is off", "adapter is disabled",
                    "not available", "is disabled", "turned off")) {
                c.category = ErrorCategory.STATE;
                c.retryable = true;
            }
            return c;
        }

        public static ClassifiedError classify(Throwable t) {
            if (t == null) return classify("");
            String name = t.getClass().getSimpleName();
            String msg = t.getMessage() == null ? "" : t.getMessage();
            ClassifiedError c = classify(name + ": " + msg);
            if (c.category == ErrorCategory.UNKNOWN) {
                if (t instanceof SecurityException)
                    c.category = ErrorCategory.SECURITY;
                else if (t instanceof java.io.FileNotFoundException)
                    c.category = ErrorCategory.FILE;
                else if (t instanceof java.net.SocketTimeoutException) {
                    c.category = ErrorCategory.TIMEOUT;
                    c.retryable = true;
                } else if (t instanceof java.io.IOException) {
                    c.category = ErrorCategory.NETWORK;
                    c.retryable = true;
                } else if (t instanceof NumberFormatException)
                    c.category = ErrorCategory.PARSE;
            }
            c.raw = name + (msg.isEmpty() ? "" : ": " + msg);
            return c;
        }

        private static boolean containsAny(String s, String... needles) {
            for (String n : needles) if (s.contains(n)) return true;
            return false;
        }

        /** True for Engine-style failure strings. */
        public static boolean isErrorText(String r) {
            return r != null && (r.startsWith("Error:")
                    || r.contains("\nError:")
                    || r.startsWith("Permission not granted"));
        }

        /** One journal row. */
        public static final class JournalEntry {
            public long time;
            public String macro = "";
            public String action = "";
            public String category = "UNKNOWN";
            public String message = "";

            public JSONObject toJson() {
                JSONObject o = new JSONObject();
                try {
                    o.put("time", time); o.put("macro", macro);
                    o.put("action", action); o.put("category", category);
                    o.put("message", message);
                } catch (Exception ignored) {}
                return o;
            }
            public static JournalEntry fromJson(JSONObject o) {
                JournalEntry e = new JournalEntry();
                e.time = o.optLong("time", 0);
                e.macro = o.optString("macro", "");
                e.action = o.optString("action", "");
                e.category = o.optString("category", "UNKNOWN");
                e.message = o.optString("message", "");
                return e;
            }
        }

        private static File journalFile(Context ctx) {
            return new File(ctx.getFilesDir(), "v8_errors.json");
        }

        public static synchronized List<JournalEntry> journal(Context ctx) {
            List<JournalEntry> out = new ArrayList<>();
            try {
                String text = readFile(journalFile(ctx));
                if (!text.trim().isEmpty()) {
                    JSONArray arr = new JSONArray(text);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o != null) out.add(JournalEntry.fromJson(o));
                    }
                }
            } catch (Exception ignored) {}
            return out;
        }

        /** Classify + append to the journal (newest first, capped). */
        public static synchronized ClassifiedError record(Context ctx,
                String macroName, String actionType, String raw) {
            ClassifiedError c = classify(raw);
            if (ctx == null) return c;
            JournalEntry e = new JournalEntry();
            e.time = System.currentTimeMillis();
            e.macro = macroName == null ? "" : macroName;
            e.action = actionType == null ? "" : actionType;
            e.category = c.category.name();
            e.message = c.raw.length() > 500
                    ? c.raw.substring(0, 500) : c.raw;
            List<JournalEntry> all = journal(ctx);
            all.add(0, e);
            while (all.size() > MAX_JOURNAL) all.remove(all.size() - 1);
            try {
                JSONArray arr = new JSONArray();
                for (JournalEntry j : all) arr.put(j.toJson());
                writeFile(journalFile(ctx), arr.toString());
            } catch (Exception ignored) {}
            return c;
        }

        public static synchronized void clearJournal(Context ctx) {
            writeFile(journalFile(ctx), "[]");
        }

        /** Counts per category, for the log/settings summary. */
        public static Map<String, Integer> journalSummary(Context ctx) {
            Map<String, Integer> out = new LinkedHashMap<>();
            for (JournalEntry e : journal(ctx)) {
                Integer n = out.get(e.category);
                out.put(e.category, n == null ? 1 : n + 1);
            }
            return out;
        }
    }

    // ==================================================================
    // 3. Guarded execution + circuit breaker
    // ==================================================================

    /** Result of a guarded call: value, or classified error + attempts. */
    public static final class SafeResult<T> {
        public T value;
        public ClassifiedError error;
        public int attempts = 1;
        public long durationMs = 0;
        public boolean ok() { return error == null; }
    }

    /**
     * Run a callable honouring a V7 error policy. Unlike the action
     * runner this also refuses to retry non-retryable categories
     * (permission/parse/security) even under RETRY, because retrying
     * those cannot succeed and only delays the macro.
     */
    public static <T> SafeResult<T> runGuarded(Callable<T> call,
            V7Engine.ErrorPolicy policy) {
        SafeResult<T> r = new SafeResult<>();
        V7Engine.ErrorPolicy p = policy == null
                ? new V7Engine.ErrorPolicy() : policy;
        long start = System.currentTimeMillis();
        while (true) {
            try {
                r.value = call.call();
                r.error = null;
                break;
            } catch (Exception e) {
                r.error = Errors.classify(e);
                boolean mayRetry = p.mode == V7Engine.ErrorMode.RETRY
                        && r.error.retryable
                        && r.attempts <= p.maxRetries
                        && (p.retryOnlyIfContains.isEmpty()
                            || r.error.raw.toLowerCase(Locale.US).contains(
                                p.retryOnlyIfContains.toLowerCase(
                                        Locale.US)));
                if (!mayRetry) break;
                long wait = Math.min(30000, p.backoffMs * r.attempts);
                r.attempts++;
                if (wait > 0) {
                    try { Thread.sleep(wait); }
                    catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }
        r.durationMs = System.currentTimeMillis() - start;
        return r;
    }

    /**
     * Per-macro circuit breaker: after {@link #FAILURE_LIMIT} failed
     * runs inside {@link #WINDOW_MS} the macro is paused for
     * {@link #COOLDOWN_MS} so a broken trigger loop cannot spin the
     * device. State is in prefs, so it survives process death.
     */
    public static final class CircuitBreaker {
        private CircuitBreaker() {}

        public static final int FAILURE_LIMIT = 5;
        public static final long WINDOW_MS = 10 * 60 * 1000L;
        public static final long COOLDOWN_MS = 15 * 60 * 1000L;
        public static final String KEY_ENABLED = "breaker_enabled";

        public static boolean enabled(Context ctx) {
            return prefs(ctx).getBoolean(KEY_ENABLED, true);
        }
        public static void setEnabled(Context ctx, boolean on) {
            prefs(ctx).edit().putBoolean(KEY_ENABLED, on).apply();
        }

        /** Milliseconds of cooldown left; 0 = allowed to run. */
        public static long cooldownLeftMs(Context ctx, String macroId) {
            if (!enabled(ctx) || macroId == null) return 0;
            long until = prefs(ctx).getLong("cb_until_" + macroId, 0);
            return Math.max(0, until - System.currentTimeMillis());
        }

        public static boolean allow(Context ctx, String macroId) {
            return cooldownLeftMs(ctx, macroId) <= 0;
        }

        /** Record a finished run; returns true if the breaker tripped. */
        public static synchronized boolean recordOutcome(Context ctx,
                String macroId, boolean success) {
            if (macroId == null) return false;
            SharedPreferences p = prefs(ctx);
            String key = "cb_fails_" + macroId;
            if (success) {
                p.edit().remove(key).apply();
                return false;
            }
            long now = System.currentTimeMillis();
            List<Long> fails = new ArrayList<>();
            for (String part : p.getString(key, "").split(",")) {
                if (part.trim().isEmpty()) continue;
                try {
                    long t = Long.parseLong(part.trim());
                    if (now - t <= WINDOW_MS) fails.add(t);
                } catch (NumberFormatException ignored) {}
            }
            fails.add(now);
            SharedPreferences.Editor e = p.edit();
            if (fails.size() >= FAILURE_LIMIT && enabled(ctx)) {
                e.putLong("cb_until_" + macroId, now + COOLDOWN_MS);
                e.remove(key);
                e.apply();
                return true;
            }
            StringBuilder sb = new StringBuilder();
            for (Long t : fails) {
                if (sb.length() > 0) sb.append(',');
                sb.append(t);
            }
            e.putString(key, sb.toString()).apply();
            return false;
        }

        public static void reset(Context ctx, String macroId) {
            prefs(ctx).edit()
                    .remove("cb_until_" + macroId)
                    .remove("cb_fails_" + macroId).apply();
        }

        /** Pure trip decision, exposed for tests. */
        public static boolean shouldTrip(List<Long> failureTimes,
                                         long now) {
            int n = 0;
            for (Long t : failureTimes)
                if (t != null && now - t <= WINDOW_MS) n++;
            return n >= FAILURE_LIMIT;
        }
    }

    /**
     * Profiled detailed run: circuit-breaker gate, V7 detailed runner
     * (per-action error policies), profiler + error-journal recording.
     * Returns null when the breaker is cooling down. Blocking: call off
     * the main thread. Flow-marker macros still belong to Engine; feed
     * their ExecLog (if produced) to Profiler.recordExecLog instead.
     */
    public static V7Engine.ExecLog runMacroProfiled(Context ctx, Macro m,
            Map<String, String> varsIn) {
        if (m == null) return null;
        if (!CircuitBreaker.allow(ctx, m.id)) {
            LogStore.add(ctx, m.name, m.trigger,
                    "Paused by circuit breaker ("
                    + (CircuitBreaker.cooldownLeftMs(ctx, m.id) / 1000)
                    + "s left)");
            return null;
        }
        V7Engine.ExecLog log = V7Engine.runMacroDetailed(ctx, m, varsIn);
        Profiler.recordExecLog(ctx, log);
        for (V7Engine.ActionLog a : log.actions)
            if (!a.error.isEmpty())
                Errors.record(ctx, m.name, a.type, a.error);
        boolean tripped = CircuitBreaker.recordOutcome(ctx, m.id,
                "ok".equals(log.status));
        if (tripped) LogStore.add(ctx, m.name, m.trigger,
                "Circuit breaker tripped after repeated failures");
        return log;
    }

    // ==================================================================
    // 4. Validation (macro + catalog audit)
    // ==================================================================

    /** One validation finding. severity: "error" | "warning". */
    public static final class Issue {
        public final String severity;
        public final String code;
        public final String messageEn;
        public final String messageFa;
        Issue(String severity, String code, String en, String fa) {
            this.severity = severity; this.code = code;
            this.messageEn = en; this.messageFa = fa;
        }
        public String message(boolean fa) {
            return fa ? messageFa : messageEn;
        }
    }

    private static Set<String> idSet(String[] ids) {
        Set<String> s = new HashSet<>();
        Collections.addAll(s, ids);
        return s;
    }

    public static boolean isKnownTrigger(String id) {
        return id != null && idSet(Macro.TRIGGERS).contains(
                ItemConfig.baseType(id));
    }
    public static boolean isKnownAction(String id) {
        return id != null && idSet(Macro.ACTIONS).contains(
                ItemConfig.baseType(id));
    }
    public static boolean isKnownConstraint(String id) {
        return id != null && idSet(Macro.CONSTRAINTS).contains(
                ItemConfig.baseType(id));
    }

    /**
     * Structural validation of one macro without running it: unknown
     * item ids, imported placeholders, unbalanced if/loop markers,
     * empty blocks, duplicate variable names in a block interface.
     * When ctx is non-null, run_macro/run_block targets are checked
     * against the store + block library too.
     */
    public static List<Issue> validateMacro(Context ctx, Macro m) {
        List<Issue> out = new ArrayList<>();
        if (m == null) {
            out.add(new Issue("error", "null_macro",
                    "Macro is missing", "ماکرو وجود ندارد"));
            return out;
        }
        if (m.name == null || m.name.trim().isEmpty())
            out.add(new Issue("warning", "empty_name",
                    "Macro has no name", "ماکرو نام ندارد"));
        if (!"block".equals(m.kind) && !isKnownTrigger(m.trigger))
            out.add(new Issue("error", "unknown_trigger",
                    "Unknown trigger: " + m.trigger,
                    "تریگر ناشناخته: " + m.trigger));
        if (m.actions.isEmpty())
            out.add(new Issue("error", "no_actions",
                    "Macro has no actions", "ماکرو هیچ اکشنی ندارد"));
        int ifDepth = 0, loopDepth = 0;
        for (int i = 0; i < m.actions.size(); i++) {
            Macro.ActionItem a = m.actions.get(i);
            String base = ItemConfig.baseType(a.type);
            if (ImportMapping.PLACEHOLDER.equals(base)) {
                out.add(new Issue("warning", "placeholder_action",
                        "Action " + (i + 1) + " is an imported placeholder"
                                + " and will not run",
                        "اکشن " + (i + 1) + " جای‌نگهدار وارداتی است و اجرا نمی‌شود"));
                continue;
            }
            if (!isKnownAction(a.type))
                out.add(new Issue("error", "unknown_action",
                        "Unknown action " + (i + 1) + ": " + a.type,
                        "اکشن ناشناخته " + (i + 1) + ": " + a.type));
            switch (base) {
                case "if": case "if_confirmed": case "if_condition":
                    ifDepth++; break;
                case "endif":
                    if (ifDepth == 0) out.add(new Issue("error",
                            "unbalanced_endif",
                            "End-if without a matching if (action "
                                    + (i + 1) + ")",
                            "پایان‌شرط بدون شرط متناظر (اکشن "
                                    + (i + 1) + ")"));
                    else ifDepth--;
                    break;
                case "loop": loopDepth++; break;
                case "end_loop":
                    if (loopDepth == 0) out.add(new Issue("error",
                            "unbalanced_end_loop",
                            "End-loop without a matching loop (action "
                                    + (i + 1) + ")",
                            "پایان‌حلقه بدون حلقه متناظر (اکشن "
                                    + (i + 1) + ")"));
                    else loopDepth--;
                    break;
                case "run_macro": case "run_block":
                    if (ctx != null && a.param != null
                            && !a.param.trim().isEmpty()
                            && Store.byNameOrId(ctx, a.param.trim()) == null
                            && V7Engine.BlockLibrary.byNameOrId(ctx,
                                    a.param.trim()) == null)
                        out.add(new Issue("warning", "missing_target",
                                "Target not found: " + a.param.trim(),
                                "مقصد یافت نشد: " + a.param.trim()));
                    break;
                default: break;
            }
        }
        if (ifDepth > 0)
            out.add(new Issue("error", "unclosed_if",
                    ifDepth + " if block(s) never closed",
                    ifDepth + " بلوک شرط بسته نشده است"));
        if (loopDepth > 0)
            out.add(new Issue("error", "unclosed_loop",
                    loopDepth + " loop(s) never closed",
                    loopDepth + " حلقه بسته نشده است"));
        for (Macro.Constraint c : m.constraints)
            if (!isKnownConstraint(c.type))
                out.add(new Issue("error", "unknown_constraint",
                        "Unknown constraint: " + c.type,
                        "محدودیت ناشناخته: " + c.type));
        if ("block".equals(m.kind)) {
            for (String problem : V7Engine.BlockLibrary.validate(m))
                out.add(new Issue("warning", "block_interface",
                        problem, problem));
        }
        return out;
    }

    /** Validate every stored macro + library block. Key = macro name. */
    public static Map<String, List<Issue>> validateAll(Context ctx) {
        Map<String, List<Issue>> out = new LinkedHashMap<>();
        for (Macro m : Store.load(ctx)) {
            List<Issue> issues = validateMacro(ctx, m);
            if (!issues.isEmpty()) out.put(m.name, issues);
        }
        for (Macro b : V7Engine.BlockLibrary.list(ctx)) {
            List<Issue> issues = validateMacro(ctx, b);
            if (!issues.isEmpty()) out.put(b.name, issues);
        }
        return out;
    }

    /** Catalog audit result: the numbers V8Tests asserts on. */
    public static final class CatalogAudit {
        public int triggers, actions, constraints;
        public int importTotal, importMapped;
        public int mappedTriggers, mappedActions, mappedConstraints;
        public final List<String> placeholders = new ArrayList<>();
        public final List<String> duplicateIds = new ArrayList<>();
        public final List<String> mappedButUnknown = new ArrayList<>();
        public int itemConfigExplicit;

        public boolean ok() {
            return duplicateIds.isEmpty() && mappedButUnknown.isEmpty()
                    && importTotal == ImportMapping.TOTAL
                    && importMapped == ImportMapping.MAPPED;
        }
        public String format(boolean fa) {
            return (fa ? "کاتالوگ: " : "Catalog: ")
                    + triggers + (fa ? " تریگر، " : " triggers, ")
                    + actions + (fa ? " اکشن، " : " actions, ")
                    + constraints + (fa ? " محدودیت" : " constraints")
                    + (fa ? " | ورود: " : " | Import: ")
                    + importMapped + "/" + importTotal
                    + (fa ? " نگاشت‌شده" : " mapped")
                    + " (" + mappedTriggers + "/" + mappedActions + "/"
                    + mappedConstraints + ")";
        }
    }

    /** Recompute catalog + import-mapping numbers from live data. */
    public static CatalogAudit auditCatalog() {
        CatalogAudit a = new CatalogAudit();
        a.triggers = Macro.TRIGGERS.length;
        a.actions = Macro.ACTIONS.length;
        a.constraints = Macro.CONSTRAINTS.length;
        collectDuplicates(Macro.TRIGGERS, "trigger:", a.duplicateIds);
        collectDuplicates(Macro.ACTIONS, "action:", a.duplicateIds);
        collectDuplicates(Macro.CONSTRAINTS, "constraint:",
                a.duplicateIds);
        Set<String> trig = idSet(Macro.TRIGGERS);
        Set<String> act = idSet(Macro.ACTIONS);
        Set<String> con = idSet(Macro.CONSTRAINTS);
        for (Map.Entry<String, ImportMapping.Entry> e
                : ImportMapping.all().entrySet()) {
            ImportMapping.Entry en = e.getValue();
            a.importTotal++;
            if (en.isPlaceholder()) {
                a.placeholders.add(e.getKey());
                continue;
            }
            a.importMapped++;
            Set<String> catalog = "trigger".equals(en.kind) ? trig
                    : "action".equals(en.kind) ? act : con;
            if ("trigger".equals(en.kind)) a.mappedTriggers++;
            else if ("action".equals(en.kind)) a.mappedActions++;
            else a.mappedConstraints++;
            if (!catalog.contains(en.mdautoId))
                a.mappedButUnknown.add(e.getKey() + " -> " + en.mdautoId);
        }
        Collections.sort(a.placeholders);
        try { a.itemConfigExplicit = ItemConfig.explicitCount(); }
        catch (Exception ignored) { a.itemConfigExplicit = -1; }
        return a;
    }

    private static void collectDuplicates(String[] ids, String prefix,
                                          List<String> out) {
        Set<String> seen = new HashSet<>();
        for (String id : ids)
            if (!seen.add(id)) out.add(prefix + id);
    }

    /** Which permission-features a macro needs, by item id. Used by the
     *  permission wizard to show "needed by your macros". Keys match
     *  V8Screens.PermissionWizardActivity feature ids. */
    public static Set<String> featuresNeededBy(Macro m) {
        Set<String> out = new HashSet<>();
        if (m == null) return out;
        addFeatureFor(out, m.trigger);
        for (Macro.ActionItem a : m.actions)
            addFeatureFor(out, ItemConfig.baseType(a.type));
        for (Macro.Constraint c : m.constraints)
            addFeatureFor(out, ItemConfig.baseType(c.type));
        return out;
    }

    private static void addFeatureFor(Set<String> out, String id) {
        if (id == null) return;
        String s = id.toLowerCase(Locale.US);
        if (s.contains("sms") || s.contains("mms")) out.add("sms");
        if (s.contains("call") || s.contains("phone")
                || s.contains("dial")) out.add("phone");
        if (s.contains("location") || s.contains("geofence")
                || s.contains("gps")) out.add("location");
        if (s.contains("camera") || s.contains("photo")
                || s.contains("qr") || s.contains("barcode")
                || s.contains("torch") || s.contains("flashlight"))
            out.add("camera");
        if (s.contains("record_audio") || s.contains("voice")
                || s.contains("microphone") || s.contains("sound_level")
                || s.contains("speech")) out.add("microphone");
        if (s.contains("notification")) {
            out.add("notifications");
            out.add("notification_listener");
        }
        if (s.contains("battery") || s.contains("interval")
                || s.contains("time")) out.add("battery");
        if (s.contains("file") || s.contains("folder")
                || s.contains("zip")) out.add("all_files");
        if (s.contains("location") || s.contains("geofence"))
            out.add("bg_location");
        if (s.contains("secure_setting") || s.contains("logcat")
                || s.contains("system_setting")) out.add("adb_grants");
        if (s.contains("ui_") || s.contains("screen")
                || s.contains("accessibility") || s.contains("gesture")
                || s.contains("click") || s.contains("swipe"))
            out.add("accessibility");
        if (s.contains("calendar")) out.add("calendar");
        if (s.contains("contact")) out.add("contacts");
        if (s.contains("bluetooth") || s.contains("ble_"))
            out.add("bluetooth");
        if (s.contains("file") || s.contains("zip")
                || s.contains("folder")) out.add("storage");
        if (s.contains("overlay") || s.contains("floating")
                || s.contains("scene")) out.add("overlay");
        if (s.contains("brightness") || s.contains("wallpaper")
                || s.contains("ringtone") || s.contains("write_settings"))
            out.add("write_settings");
        if (s.contains("alarm") || s.contains("time")
                || s.contains("interval") || s.contains("sunrise")
                || s.contains("sunset")) out.add("exact_alarm");
        if (s.contains("dnd") || s.contains("do_not_disturb"))
            out.add("dnd");
        if (s.contains("app_launched") || s.contains("foreground_app")
                || s.contains("usage")) out.add("usage");
        if (s.contains("body") || s.contains("heart")
                || s.contains("activity_recognition")) out.add("sensors");
        if (s.contains("lock") || s.contains("admin"))
            out.add("device_admin");
    }

    /** feature id -> names of stored macros needing it. */
    public static Map<String, List<String>> featureUsage(Context ctx) {
        Map<String, List<String>> out = new HashMap<>();
        for (Macro m : Store.load(ctx)) {
            for (String f : featuresNeededBy(m)) {
                List<String> names = out.get(f);
                if (names == null) {
                    names = new ArrayList<>();
                    out.put(f, names);
                }
                names.add(m.name);
            }
        }
        return out;
    }
}
