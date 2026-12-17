package com.mdauto;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.WallpaperManager;
import android.app.admin.DevicePolicyManager;
import android.bluetooth.BluetoothAdapter;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.CalendarContract;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.telephony.SmsManager;
import android.view.KeyEvent;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** Macro engine: trigger dispatch, constraint checks, ordered multi-action
 *  execution with {variable} substitution. Original MDAuto code. */
public class Engine {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static TextToSpeech tts;
    private static boolean torchOn;
    private static Ringtone ringtone;
    private static MediaPlayer player;

    /** v3 trigger/action ids (also in Macro.TRIGGERS / Macro.ACTIONS,
     *  which is what the editor UI lists). Exposed for integrators. */
    public static final String[] V3_TRIGGERS = {
            "interval", "sunrise", "sunset", "webhook", "file_changed",
            "widget_tapped", "tile_tapped", "floating_button"};
    public static final String[] V3_ACTIONS = {
            "if", "else", "endif", "loop", "end_loop", "break_loop",
            "continue_loop", "run_block", "var_op", "scene_dialog",
            "floating_button"};

    // ---------- Trigger dispatch ----------
    public static void fire(Context ctx, String trigger, int param) {
        V6.onTriggerEvent(trigger, String.valueOf(param));
        if (!V5.automationEnabled(ctx)) return;
        dispatchTrigger(ctx, trigger, null, param, null);
    }

    public static void fireText(Context ctx, String trigger, String eventText,
                                Map<String, String> vars) {
        V6.onTriggerEvent(trigger, eventText);
        if (!V5.automationEnabled(ctx)) return;
        dispatchTrigger(ctx, trigger, eventText == null ? "" : eventText,
                0, vars);
    }

    /**
     * v12 multi-trigger dispatch: every enabled trigger item of every
     * macro is considered. Items matching this event (type, parameter
     * match, trigger-level constraints) are fed into the macro's
     * group logic (V12Engine.noteTriggersFired); the macro runs when
     * the logic is satisfied. A single-trigger "any" macro behaves
     * exactly as before v12.
     */
    private static void dispatchTrigger(Context ctx, String trigger,
            String eventText, int numericParam, Map<String, String> vars) {
        for (Macro m : Store.load(ctx)) {
            if (!m.enabled || "block".equals(m.kind)) continue;
            Map<String, String> runVars = vars == null
                    ? new HashMap<>() : new HashMap<>(vars);
            List<Macro.TriggerItem> matched = new ArrayList<>();
            for (Macro.TriggerItem t : m.allTriggers()) {
                if (t.disabled || !t.type.equals(trigger)) continue;
                Macro view = m.triggerView(t);
                view.triggerParam = V12Config.stripExtras(t.param);
                if (V5.triggerDisabled(ctx, view)) continue;
                boolean ok = eventText == null
                        ? numericMatches(view, numericParam)
                        : textMatches(view, eventText);
                if (!ok) continue;
                if (!triggerExtrasOk(ctx, m, t, eventText, runVars))
                    continue;
                // Trigger-level constraints gate this trigger firing.
                String blocked = constraintsBlock(ctx, t.constraints,
                        t.constraintsOr, runVars);
                if (blocked != null) {
                    LogStore.add(ctx, m.name, t.type,
                            "Trigger skipped: constraint not met (" + blocked + ")");
                    continue;
                }
                matched.add(t);
            }
            if (!matched.isEmpty())
                runIfGroupSatisfied(ctx, m, matched, runVars);
        }
    }


    // ---------- v13 extras plumbing helpers ----------
    private static final java.util.concurrent.ConcurrentHashMap<String, Long>
            TRIGGER_LAST_FIRED =
            new java.util.concurrent.ConcurrentHashMap<>();

    static boolean xOn(Map<String, String> x, String key) {
        return x != null && "on".equals(x.get(key));
    }

    static boolean xOff(Map<String, String> x, String key) {
        return x != null && "off".equals(x.get(key));
    }

    static String xGet(Map<String, String> x, String key) {
        String v = x == null ? null : x.get(key);
        return v == null ? "" : v.trim();
    }

    /** Match haystack against pattern honouring x_match / x_regex /
     *  x_ignore_case extras (default: contains, case-insensitive,
     *  the historic behaviour). Empty pattern matches everything. */
    static boolean matchExtra(String hay, String pattern,
            Map<String, String> x, String matchKey) {
        if (pattern == null || pattern.trim().isEmpty()) return true;
        String h = hay == null ? "" : hay;
        String p = pattern.trim();
        boolean ignoreCase = !xOff(x, "x_ignore_case");
        String mode = xGet(x, matchKey);
        if (xOn(x, "x_regex") || "regex".equals(mode)) {
            try {
                return Pattern.compile(p, ignoreCase
                        ? Pattern.CASE_INSENSITIVE : 0)
                        .matcher(h).find();
            } catch (Exception e) { return false; }
        }
        if ("exact".equals(mode))
            return ignoreCase ? h.equalsIgnoreCase(p) : h.equals(p);
        return ignoreCase
                ? h.toLowerCase(Locale.US)
                        .contains(p.toLowerCase(Locale.US))
                : h.contains(p);
    }

    public static boolean csvContains(String csv, String value) {
        if (csv == null || csv.trim().isEmpty() || value == null)
            return false;
        String v = value.toLowerCase(Locale.US);
        for (String item : csv.split(",")) {
            String want = item.trim().toLowerCase(Locale.US);
            if (!want.isEmpty() && (v.equals(want) || v.contains(want)))
                return true;
        }
        return false;
    }

    /** Generic trigger extras: match mode/regex/ignore-case,
     *  exclude/only app lists, cooldown, save-to-variable.
     *  Returns false when this trigger item must not fire. */
    private static boolean triggerExtrasOk(Context ctx, Macro m,
            Macro.TriggerItem t, String eventText,
            Map<String, String> runVars) {
        Map<String, String> x = V12Config.extras(t.param);
        if (x.isEmpty()) return true;
        String event = eventText == null ? "" : eventText;
        String pattern = V12Config.stripExtras(t.param).trim();
        boolean hasMatch = !xGet(x, "x_match").isEmpty()
                || xOn(x, "x_regex") || xOff(x, "x_ignore_case");
        if (hasMatch && !pattern.isEmpty() && !event.isEmpty()) {
            // Structured params (sender|body etc.) keep their own
            // matching; generic match applies to plain patterns.
            if (!pattern.contains("|")
                    && !matchExtra(event, pattern, x, "x_match"))
                return false;
        }
        if (csvContains(xGet(x, "x_exclude_apps"), event)) return false;
        String onlyApps = xGet(x, "x_selected_apps");
        if (!onlyApps.isEmpty() && !event.isEmpty()
                && !csvContains(onlyApps, event)) return false;
        String apps = xGet(x, "x_apps");
        if (!apps.isEmpty() && !event.isEmpty()) {
            boolean in = csvContains(apps, event);
            if (xOn(x, "x_exclude") ? in : !in) return false;
        }
        int cooldown = parseIntOr(x.get("x_cooldown"), 0);
        if (cooldown > 0) {
            String key = m.id + ":" + t.id;
            long now = System.currentTimeMillis();
            Long last = TRIGGER_LAST_FIRED.get(key);
            if (last != null && now - last < cooldown * 1000L)
                return false;
            TRIGGER_LAST_FIRED.put(key, now);
        }
        String saveVar = xGet(x, "x_save_var");
        if (!saveVar.isEmpty()) {
            Vars.set(ctx, saveVar, event);
            if (runVars != null) runVars.put(saveVar, event);
        }
        return true;
    }

    private static void runIfGroupSatisfied(Context ctx, Macro m,
            List<Macro.TriggerItem> matched, Map<String, String> vars) {
        V12Engine.TriggerDecision d =
                V12Engine.noteTriggersFired(m, matched, vars);
        if (!d.shouldRun) {
            LogStore.add(ctx, m.name, matched.get(0).type,
                    "Trigger latched, waiting for " + d.pendingIds.size()
                            + " more trigger(s) (AND group)");
            return;
        }
        fireMacro(ctx, m, d.vars);
    }

    /**
     * A specific trigger item fired (MonitorService crossing detectors,
     * alarms, webhook/file watchers): trigger-level constraints and
     * group logic are enforced, then macro-level constraints.
     * Integrator hook for item-aware callers.
     */
    public static void fireTriggerItem(Context ctx, Macro m,
            Macro.TriggerItem t, Map<String, String> vars) {
        if (m == null || t == null || !m.enabled
                || "block".equals(m.kind) || t.disabled) return;
        if (!V5.automationEnabled(ctx)) return;
        Macro view = m.triggerView(t);
        view.triggerParam = V12Config.stripExtras(t.param);
        if (V5.triggerDisabled(ctx, view)) return;
        Map<String, String> runVars = vars == null
                ? new HashMap<>() : new HashMap<>(vars);
        String eventText = runVars.get("trigger_text");
        if (eventText == null) eventText = runVars.get("event_text");
        if (!triggerExtrasOk(ctx, m, t, eventText, runVars)) return;
        String blocked = constraintsBlock(ctx, t.constraints,
                t.constraintsOr, runVars);
        if (blocked != null) {
            LogStore.add(ctx, m.name, t.type,
                    "Trigger skipped: constraint not met (" + blocked + ")");
            return;
        }
        List<Macro.TriggerItem> matched = new ArrayList<>();
        matched.add(t);
        runIfGroupSatisfied(ctx, m, matched, runVars);
    }

    /** fireTriggerItem by ids (e.g. AlarmReceiver, which receives
     *  macroId + triggerId extras from scheduleAlarms). Falls back to
     *  the primary trigger when triggerId is unknown/absent. */
    public static void fireTriggerItemById(Context ctx, String macroId,
            String triggerId, Map<String, String> vars) {
        Macro m = macroId == null ? null : Store.byId(ctx, macroId);
        if (m == null) return;
        Macro.TriggerItem t = m.findTrigger(triggerId);
        fireTriggerItem(ctx, m, t == null ? m.primaryTrigger() : t, vars);
    }

    /** Run one macro because its trigger fired (macro-level constraints
     *  enforced). Legacy entry point: runs immediately, bypassing
     *  trigger-group latching - item-aware callers should use
     *  {@link #fireTriggerItem} so AND groups are honoured. */
    public static void fireMacro(final Context ctx, final Macro m,
                                 final Map<String, String> vars) {
        String invoked = vars != null && vars.containsKey("trigger_type")
                ? vars.get("trigger_type") : m.trigger;
        V5.noteInvocation(invoked);
        String blocked = constraintBlock(ctx, m, vars);
        if (blocked != null) {
            LogStore.add(ctx, m.name, invoked, "Skipped: constraint not met (" + blocked + ")");
            return;
        }
        executeInternal(ctx, m, vars, 0);
    }

    /** Manual run (Run button / templates): constraints bypassed. */
    public static void execute(Context ctx, Macro m) {
        V5.noteInvocation("manual");
        executeInternal(ctx, m, null, 0);
    }

    private static void executeInternal(final Context ctx, final Macro m,
                                        final Map<String, String> vars, final int depth) {
        final Context app = ctx.getApplicationContext();
        new Thread(() -> {
            V5.macroStarted(m);
            String result;
            try {
                result = runMacroSync(app, m, vars, depth);
            } finally {
                V5.macroFinished(m);
            }
            updateRunState(app, m, result);
            LogStore.add(app, m.name,
                    vars != null && vars.containsKey("trigger_type")
                            ? vars.get("trigger_type") : m.trigger, result);
            if (depth == 0 && V11.notifyOnRun(app))
                notify(app, m.name, result == null ? "OK" : result);
            else if (depth == 0 && V11.notifyOnError(app) && result != null
                    && result.contains("Error:"))
                notify(app, m.name, result);
            if (depth == 0 && !m.hasTriggerType("macro_finished")
                    && !m.hasTriggerType("macro_error")) {
                java.util.Map<String,String> ev = new HashMap<>();
                ev.put("finished_macro", m.name);
                ev.put("macro_result", result == null ? "" : result);
                ev.put("macro_error_macro_name", m.name);
                ev.put("macro_error_text", result == null ? "" : result);
                fireText(app, "macro_finished", m.name, ev);
                if (result != null && result.contains("Error:"))
                    fireText(app, "macro_error", m.name, ev);
            }
        }, "mdauto-macro").start();
    }

    private static void updateRunState(Context ctx, Macro m, String result) {
        Macro fresh = Store.byId(ctx, m.id);
        Macro target = fresh != null ? fresh : m;
        target.lastRun = System.currentTimeMillis();
        target.lastResult = result == null ? "OK"
                : (result.length() > 500 ? result.substring(0, 500) : result);
        if (fresh != null) Store.update(ctx, target);
    }

    private static boolean numericMatches(Macro m, int param) {
        m.triggerParam = V12Config.stripExtras(m.triggerParam);
        try {
            switch (m.trigger) {
                case "battery_low":
                    return param >= 0 && param < Integer.parseInt(m.triggerParam.trim());
                case "battery_high":
                    return param >= 0 && param > Integer.parseInt(m.triggerParam.trim());
                case "shake": {
                    int thr = m.triggerParam.trim().isEmpty() ? 18
                            : Integer.parseInt(m.triggerParam.trim());
                    return param >= thr;
                }
                case "light_above":
                    return param >= Integer.parseInt(m.triggerParam.trim());
                case "light_below":
                    return param <= Integer.parseInt(m.triggerParam.trim());
                case "battery_temp_above":
                    return param >= Integer.parseInt(m.triggerParam.trim());
                case "battery_temp_below":
                    return param <= Integer.parseInt(m.triggerParam.trim());
                default: return true;
            }
        } catch (Exception e) { return false; }
    }

    private static boolean textMatches(Macro m, String event) {
        String p = V12Config.stripExtras(m.triggerParam).trim();
        if (p.isEmpty()) return true;
        Boolean v6 = V6.triggerMatches(m, event);
        if (v6 != null) return v6;
        Boolean v5 = V5.triggerMatches(m, event);
        if (v5 != null) return v5;
        String ev = event.toLowerCase(Locale.US);
        switch (m.trigger) {
            case "sms_received":
            case "notification_posted": {
                String[] parts = p.split("\\|", 2);
                String[] evParts = event.split("\\|", 2);
                String first = parts[0].trim().toLowerCase(Locale.US);
                String second = parts.length > 1 ? parts[1].trim().toLowerCase(Locale.US) : "";
                String evFirst = evParts[0].toLowerCase(Locale.US);
                String evSecond = evParts.length > 1 ? evParts[1].toLowerCase(Locale.US) : ev;
                return (first.isEmpty() || evFirst.contains(first))
                        && (second.isEmpty() || evSecond.contains(second));
            }
            case "app_launched":
                return event.equalsIgnoreCase(p) || ev.contains(p.toLowerCase(Locale.US));
            case "calendar_soon": {
                String[] parts = p.split("\\|", 2);
                return parts.length < 2 || parts[1].trim().isEmpty()
                        || ev.contains(parts[1].trim().toLowerCase(Locale.US));
            }
            case "app_installed": case "app_removed": case "app_updated": {
                for (String pkg : p.split(",")) {
                    String want = pkg.trim().toLowerCase(Locale.US);
                    if (!want.isEmpty() && ev.equals(want)) return true;
                }
                return false;
            }
            case "variable_changed": {
                String[] parts = p.split("\\|", 3);
                String[] evParts = event.split("=", 2);
                String name = evParts[0].trim();
                String value = evParts.length > 1 ? evParts[1] : "";
                if (parts.length == 1)
                    return name.equalsIgnoreCase(parts[0].trim());
                if (!name.equalsIgnoreCase(parts[0].trim())) return false;
                if (parts.length < 3) return true;
                return compare(value, parts[1].trim(), parts[2]);
            }
            case "intent_received": {
                String[] parts = p.split("\\|", 2);
                String[] evParts = event.split("\\|", 2);
                if (!evParts[0].trim().equals(parts[0].trim())) return false;
                if (parts.length < 2 || parts[1].trim().isEmpty()) return true;
                String extras = evParts.length > 1 ? evParts[1] : "";
                for (String kv : parts[1].split(",")) {
                    String want = kv.trim().toLowerCase(Locale.US);
                    if (!want.isEmpty()
                            && !extras.toLowerCase(Locale.US).contains(want))
                        return false;
                }
                return true;
            }
            case "macro_finished": case "macro_error":
                return event.equalsIgnoreCase(p);
            case "dock_connected":
                return p.equalsIgnoreCase("any") || ev.contains(p.toLowerCase(Locale.US));
            default:
                return ev.contains(p.toLowerCase(Locale.US));
        }
    }

    // ---------- Constraints ----------
    /** Returns null if the macro-level constraints pass, else a reason. */
    public static String constraintBlock(Context ctx, Macro m) {
        return constraintBlock(ctx, m, null);
    }

    public static String constraintBlock(Context ctx, Macro m,
                                        Map<String, String> vars) {
        return constraintsBlock(ctx, m.constraints, m.constraintsOr, vars);
    }

    /**
     * Evaluate a constraint list at any level (macro/trigger/action).
     * Returns null when satisfied, else a short reason. Disabled and
     * placeholder constraints are ignored. With {@code or} false every
     * constraint must hold (AND); with true at least one must hold.
     * A constraint's negate flag inverts it; a bad parameter counts as
     * not satisfied even when negated. {@code vars} is the running
     * scope (locals/trigger extras) for variable constraints.
     */
    public static String constraintsBlock(Context ctx,
            List<Macro.Constraint> list, boolean or,
            Map<String, String> vars) {
        if (list == null || list.isEmpty()) return null;
        String firstReason = null;
        boolean anyCounted = false;
        for (Macro.Constraint c : list) {
            if (c.disabled || ImportMapping.PLACEHOLDER.equals(c.type))
                continue;
            anyCounted = true;
            boolean ok;
            String reason;
            try {
                ok = constraintOk(ctx, c, vars);
                if (c.negate) ok = !ok;
                reason = (c.negate ? "not " : "")
                        + Macro.constraintLabel(c.type)
                        + (c.param == null || c.param.isEmpty()
                                ? "" : " " + c.param);
            } catch (Exception e) {
                ok = false;
                reason = Macro.constraintLabel(c.type) + " (bad parameter)";
            }
            if (ok && or) return null;
            if (!ok) {
                if (!or) return reason;
                if (firstReason == null) firstReason = reason;
            }
        }
        if (!anyCounted) return null;
        return or ? firstReason : null;
    }

    /** Boolean form of {@link #constraintsBlock}. */
    public static boolean constraintsPass(Context ctx,
            List<Macro.Constraint> list, boolean or,
            Map<String, String> vars) {
        return constraintsBlock(ctx, list, or, vars) == null;
    }

    private static boolean constraintOk(Context ctx, Macro.Constraint c)
            throws Exception {
        return constraintOk(ctx, c, null);
    }

    private static boolean constraintOk(Context ctx, Macro.Constraint c,
            Map<String, String> vars) throws Exception {
        // v12: deepened-config extras suffix never reaches parsers;
        // selected extras are honoured below / in the v12 hooks.
        java.util.Map<String, String> x = V12Config.extras(c.param);
        String p = V12Config.stripExtras(c.param).trim();
        Boolean v12a = V12Shizuku.evalConstraint(ctx, c.type, p);
        if (v12a != null) return v12a;
        Boolean v12b = V12PluginWear.evalConstraint(ctx, c.type, p);
        if (v12b != null) return v12b;
        if ("overlay_showing".equals(c.type)
                && !xGet(x, "x_drawer_type").isEmpty()) {
            Boolean r = constraintExtras(ctx, c.type, p, x);
            if (r != null) return r;
        }
        if ("overlay_showing".equals(c.type)) {
            String[] parts = p.split("\\|", 2);
            String which = parts[0].trim();
            boolean showing;
            if ("scene".equals(which)) {
                String id = x.get("x_identifier");
                showing = (id != null && !id.trim().isEmpty())
                        ? V12Scenes.isShowing(id.trim())
                        : (!V12Scenes.showingKeys().isEmpty()
                                || V5.sceneShowing);
            } else {
                Boolean v5 = V5.constraint(ctx,
                        new Macro.Constraint(c.type, p));
                showing = v5 != null && v5;
                // V5 already applied the |off suffix; do not invert twice.
                return showing;
            }
            return parts.length > 1 && "off".equals(parts[1].trim())
                    ? !showing : showing;
        }
        // ---- v13 constraint extras intercepts ----
        if (!x.isEmpty()) {
            Boolean extraResult = constraintExtras(ctx, c.type, p, x);
            if (extraResult != null) return extraResult;
        }
        switch (c.type) {
            case "time_range": {
                String[] parts = p.split("-");
                int now = minutesOfDay(Calendar.getInstance());
                int from = parseHHMM(parts[0]), to = parseHHMM(parts[1]);
                return from <= to ? (now >= from && now <= to) : (now >= from || now <= to);
            }
            case "battery_gte": return Vars.batteryPercent(ctx) >= Integer.parseInt(p);
            case "battery_lte": {
                int b = Vars.batteryPercent(ctx);
                return b >= 0 && b <= Integer.parseInt(p);
            }
            case "wifi_connected": return wifiConnected(ctx);
            case "wifi_disconnected": return !wifiConnected(ctx);
            case "screen_on": return screenOn(ctx);
            case "screen_off": return !screenOn(ctx);
            case "charging": return Receivers.isCharging(ctx);
            case "not_charging": return !Receivers.isCharging(ctx);
            case "var_compare": {
                String[] parts = p.split("\\|", 3);
                if (parts.length < 3) return false;
                // v12: locals/trigger scope first, then globals.
                return compare(lookupVar(ctx, parts[0].trim(), vars),
                        parts[1].trim(),
                        Vars.substitute(ctx, parts[2], vars));
            }
            case "invocation_is": {
                // v12: match trigger type, trigger item id, or any of the
                // invoked ids (trigger-that-invoked branching, incl. two
                // triggers of the same type). Falls back to the V5
                // last-invocation record when no scope is available.
                java.util.Set<String> invoked = new java.util.HashSet<>();
                if (vars != null) {
                    if (vars.containsKey("trigger_type"))
                        invoked.add(vars.get("trigger_type"));
                    if (vars.containsKey("trigger_id"))
                        invoked.add(vars.get("trigger_id"));
                    String ids = vars.get("invoked_trigger_ids");
                    if (ids != null) for (String id : ids.split(","))
                        invoked.add(id.trim());
                    String types = vars.get("invoked_trigger_types");
                    if (types != null) for (String ty : types.split(","))
                        invoked.add(ty.trim());
                }
                if (invoked.isEmpty()) {
                    Boolean v5 = V5.constraint(ctx, c);
                    return v5 != null && v5;
                }
                for (String want : p.split(","))
                    for (String got : invoked)
                        if (want.trim().equalsIgnoreCase(got)) return true;
                return false;
            }
            case "day_of_week": {
                String today = new SimpleDateFormat("EEE", Locale.US).format(new Date());
                for (String d : p.split(","))
                    if (d.trim().equalsIgnoreCase(today)) return true;
                return false;
            }
            default: {
                Macro.Constraint clean =
                        new Macro.Constraint(c.type, p);
                clean.disabled = c.disabled; clean.negate = c.negate;
                Boolean v6 = V6.constraint(ctx, clean);
                if (v6 != null) return v6;
                Boolean v5 = V5.constraint(ctx, clean);
                if (v5 != null) return v5;
                Boolean v4 = V4.constraint(ctx, clean);
                return v4 == null || v4;
            }
        }
    }


    /** v13: constraint extras. Null = not handled here. */
    private static Boolean constraintExtras(Context ctx, String type,
            String p, Map<String, String> x) {
        try {
            switch (type) {
                case "clipboard_match": {
                    ClipboardManager cm = (ClipboardManager)
                            ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                    String clip = "";
                    if (cm != null && cm.hasPrimaryClip()
                            && cm.getPrimaryClip() != null
                            && cm.getPrimaryClip().getItemCount() > 0) {
                        CharSequence cs = cm.getPrimaryClip()
                                .getItemAt(0).coerceToText(ctx);
                        clip = cs == null ? "" : cs.toString();
                    }
                    String pattern = p;
                    int bar = p.indexOf('|');
                    if (bar > 0 && p.substring(0, bar).trim()
                            .matches("==|!=|contains|starts_with|ends_with|regex|matches"))
                        return compare(clip, p.substring(0, bar).trim(),
                                p.substring(bar + 1));
                    return matchExtra(clip, pattern, x, "x_match");
                }
                case "notification_present": {
                    MDAutoNotificationListener l =
                            MDAutoNotificationListener.get();
                    if (l == null) return false;
                    String[] parts = p.split("\\|", 2);
                    String wantPkg = parts[0].trim();
                    String wantText = parts.length > 1
                            ? parts[1].trim() : "";
                    for (String[] row : l.activeRows()) {
                        if (!wantPkg.isEmpty()
                                && !row[0].equalsIgnoreCase(wantPkg)
                                && !csvContains(wantPkg, row[0]))
                            continue;
                        if (csvContains(xGet(x, "x_exclude_apps"),
                                row[0])) continue;
                        if (xOn(x, "x_ignore_ongoing")
                                && "1".equals(row[3])) continue;
                        if (!wantText.isEmpty()
                                && !matchExtra(row[1] + " " + row[2],
                                        wantText, x, "x_match_title"))
                            continue;
                        if (!matchExtra(row[1], xGet(x, "x_title"),
                                x, "x_match_title")) continue;
                        if (!matchExtra(row[2], xGet(x, "x_message"),
                                x, "x_match_message")) continue;
                        if (xOn(x, "x_exact")) {
                            String t = xGet(x, "x_title");
                            String msg = xGet(x, "x_message");
                            if (!t.isEmpty() && !row[1].equals(t))
                                continue;
                            if (!msg.isEmpty() && !row[2].equals(msg))
                                continue;
                        }
                        return true;
                    }
                    return false;
                }
                case "foreground_app": {
                    String mech = xGet(x, "x_mechanism");
                    String fg = null;
                    if ("accessibility".equals(mech)) {
                        MDAutoAccessibilityService svc =
                                MDAutoAccessibilityService.get();
                        if (svc != null) fg = svc.currentPackage();
                    }
                    if (fg == null || fg.isEmpty())
                        fg = V4.foregroundApp(ctx);
                    if (fg == null || fg.isEmpty())
                        fg = Vars.get(ctx, "launched_app");
                    if (fg == null || fg.isEmpty()) return false;
                    String wants = p;
                    String more = xGet(x, "x_apps");
                    if (!more.isEmpty())
                        wants = wants.isEmpty() ? more
                                : wants + "," + more;
                    boolean in = false;
                    for (String want : wants.split(",")) {
                        String w = want.trim();
                        if (w.isEmpty()) continue;
                        if (xOn(x, "x_by_package")
                                ? fg.equalsIgnoreCase(w)
                                : fg.toLowerCase(Locale.US).contains(
                                        w.toLowerCase(Locale.US)))
                            in = true;
                    }
                    return xOn(x, "x_exclude") ? !in : in;
                }
                case "calendar_busy": {
                    long now = System.currentTimeMillis();
                    int advance = parseIntOr(x.get("x_advance_min"), 0);
                    long end = now + Math.max(0, advance) * 60000L;
                    android.net.Uri uri = CalendarContract.Instances
                            .CONTENT_URI.buildUpon()
                            .appendPath(String.valueOf(now))
                            .appendPath(String.valueOf(
                                    Math.max(now + 1, end))).build();
                    try (Cursor cur = ctx.getContentResolver().query(uri,
                            new String[]{
                                CalendarContract.Instances.TITLE,
                                CalendarContract.Instances
                                        .CALENDAR_DISPLAY_NAME,
                                CalendarContract.Instances.AVAILABILITY,
                                CalendarContract.Instances.ALL_DAY,
                                CalendarContract.Instances.DESCRIPTION},
                            null, null, null)) {
                        while (cur != null && cur.moveToNext()) {
                            String title = cur.getString(0);
                            String cal = cur.getString(1);
                            int avail = cur.getInt(2);
                            boolean allDay = cur.getInt(3) != 0;
                            String desc = cur.getString(4);
                            if (xOn(x, "x_ignore_all_day") && allDay)
                                continue;
                            String wantAvail = xGet(x, "x_availability");
                            if ("busy".equals(wantAvail)
                                    && avail != CalendarContract.Events
                                            .AVAILABILITY_BUSY) continue;
                            if ("free".equals(wantAvail)
                                    && avail != CalendarContract.Events
                                            .AVAILABILITY_FREE) continue;
                            if ("tentative".equals(wantAvail)
                                    && avail != CalendarContract.Events
                                            .AVAILABILITY_TENTATIVE)
                                continue;
                            if (!matchExtra(cal, xGet(x, "x_calendar"),
                                    x, "x_match")) continue;
                            if (!matchExtra((title == null ? "" : title)
                                    + " " + (desc == null ? "" : desc),
                                    xGet(x, "x_detail"), x, "x_match"))
                                continue;
                            if (!p.isEmpty() && !matchExtra(title, p,
                                    x, "x_match")) continue;
                            return true;
                        }
                    }
                    return false;
                }
                case "hotspot_on": {
                    boolean on = V5.hotspotOn(ctx);
                    boolean wantOff = p.equalsIgnoreCase("off");
                    if (wantOff) return !on;
                    if (!on) return false;
                    if (xOn(x, "x_check_clients")) {
                        int clients = hotspotClients();
                        int want = parseIntOr(x.get("x_client_count"), 0);
                        String op = xGet(x, "x_client_op");
                        if ("<=".equals(op)) return clients <= want;
                        if ("==".equals(op)) return clients == want;
                        return clients >= want;
                    }
                    return true;
                }
                case "speaking": {
                    boolean speaking = V5.isSpeaking()
                            || (tts != null && tts.isSpeaking());
                    boolean wantOff = p.equalsIgnoreCase("off");
                    if (wantOff) return !speaking;
                    if (!speaking) return false;
                    String engine = xGet(x, "x_engine");
                    if (!engine.isEmpty()
                            && !V5.ttsEngineName().toLowerCase(Locale.US)
                                    .contains(engine.toLowerCase(
                                            Locale.US)))
                        return false;
                    String lang = xGet(x, "x_language");
                    if (!lang.isEmpty()
                            && !lang.equalsIgnoreCase(
                                    V5.ttsLanguageTag()))
                        return false;
                    return true;
                }
                case "floating_text_showing": {
                    boolean showing = V4.floatingShowing();
                    boolean wantOff = p.equalsIgnoreCase("off");
                    if (wantOff) return !showing;
                    if (!showing) return false;
                    return matchExtra(V4.floatingText(),
                            xGet(x, "x_identifier"), x, "x_match");
                }
                case "floating_button_showing": {
                    boolean showing = Extras.OverlayService.isRunning();
                    boolean wantOff = p.equalsIgnoreCase("off");
                    if (wantOff) return !showing;
                    if (!showing) return false;
                    String id = xGet(x, "x_identifier");
                    return id.isEmpty() || matchExtra(
                            Extras.OverlayService.currentLabel(), id,
                            x, "x_match");
                }
                case "overlay_showing": {
                    // x_identifier handled above; drawer type here.
                    String drawerType = xGet(x, "x_drawer_type");
                    if (drawerType.isEmpty()) return null;
                    boolean showing;
                    if ("edge".equals(drawerType))
                        showing = V11.EdgeDrawerService.isRunning();
                    else if ("app".equals(drawerType)
                            || "custom".equals(drawerType))
                        showing = V5.drawerShowing;
                    else showing = false;
                    String[] parts = p.split("\\|", 2);
                    return parts.length > 1
                            && "off".equals(parts[1].trim())
                            ? !showing : showing;
                }
                case "usb_tethering_on": {
                    Boolean base = V5.constraint(ctx,
                            new Macro.Constraint(type, p));
                    if (base == null || !base) return base;
                    String iface = xGet(x, "x_interface");
                    if (iface.isEmpty()) return true;
                    for (String name : V5.networkIfaces())
                        if (name.toLowerCase(Locale.US).contains(
                                iface.toLowerCase(Locale.US)))
                            return true;
                    return false;
                }
                case "ambient_display_on": {
                    String setting = xGet(x, "x_setting");
                    if (setting.isEmpty()) return null;
                    String v = Settings.Secure.getString(
                            ctx.getContentResolver(), "doze_always_on");
                    boolean always = "1".equals(v);
                    if ("always".equals(setting)) return always;
                    if ("never".equals(setting)) return !always;
                    return true; // auto: ambient follows device policy
                }
                case "keyboard_showing": {
                    Boolean base = V5.constraint(ctx,
                            new Macro.Constraint(type, p));
                    if (base == null || !base) return base;
                    String app = xGet(x, "x_app");
                    if (app.isEmpty()) return true;
                    String fg = V4.foregroundApp(ctx);
                    return fg != null && csvContains(app, fg);
                }
                case "android_auto_connected": {
                    Boolean base = V5.constraint(ctx,
                            new Macro.Constraint(type, p));
                    String mode = xGet(x, "x_mode");
                    if (mode.isEmpty() || base == null) return base;
                    // car mode on = in car; phone = not in car mode
                    return "car".equals(mode) ? base : !base;
                }
                case "wear_connected": {
                    Boolean base = V12PluginWear.evalConstraint(
                            ctx, type, p);
                    if (base == null || !base) return base;
                    String op = xGet(x, "x_battery_op");
                    if (op.isEmpty()) return true;
                    int battery = V12PluginWear.wearBattery(ctx);
                    if (battery < 0) return false;
                    int want = parseIntOr(x.get("x_battery"), 50);
                    if ("<=".equals(op)) return battery <= want;
                    if ("==".equals(op)) return battery == want;
                    return battery >= want;
                }
                default:
                    return null;
            }
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean wifiEnabled(Context ctx) {
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext()
                    .getSystemService(Context.WIFI_SERVICE);
            return wm != null && wm.isWifiEnabled();
        } catch (Exception e) { return false; }
    }

    private static boolean bluetoothOn() {
        try {
            BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
            return bt != null && bt.isEnabled();
        } catch (Exception e) { return false; }
    }

    private static String packageForLabel(Context ctx, String label) {
        try {
            for (android.content.pm.ApplicationInfo ai
                    : ctx.getPackageManager()
                            .getInstalledApplications(0)) {
                String name = String.valueOf(ctx.getPackageManager()
                        .getApplicationLabel(ai));
                if (name.equalsIgnoreCase(label.trim()))
                    return ai.packageName;
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static int hotspotClients() {
        int n = 0;
        try {
            java.io.BufferedReader br = new java.io.BufferedReader(
                    new java.io.FileReader("/proc/net/arp"));
            String line;
            boolean first = true;
            while ((line = br.readLine()) != null) {
                if (first) { first = false; continue; }
                String[] f = line.trim().split("\\s+");
                if (f.length >= 4 && !"00:00:00:00:00:00".equals(f[3]))
                    n++;
            }
            br.close();
        } catch (Exception ignored) {}
        return n;
    }

    public static boolean compareValues(String a, String op, String e) {
        return compare(a, op, e);
    }

    /** Evaluate one constraint by id (used by the v5 logic constraint). */
    public static boolean evalConstraint(Context ctx, String type, String param)
            throws Exception {
        return constraintOk(ctx, new Macro.Constraint(type, param));
    }

    static boolean compare(String actual, String op, String expected) {
        if (actual == null) actual = "";
        switch (op) {
            case "==": case "=": case "equals": {
                Double a = tryNum(actual), e = tryNum(expected);
                return (a != null && e != null) ? a.doubleValue() == e.doubleValue()
                        : actual.equals(expected);
            }
            case "!=": return !compare(actual, "==", expected);
            case "contains":
                return actual.toLowerCase(Locale.US)
                        .contains(expected.toLowerCase(Locale.US));
            case "starts_with":
                return actual.toLowerCase(Locale.US)
                        .startsWith(expected.toLowerCase(Locale.US));
            case "ends_with":
                return actual.toLowerCase(Locale.US)
                        .endsWith(expected.toLowerCase(Locale.US));
            case "matches": case "regex":
                try { return Pattern.compile(expected).matcher(actual).find(); }
                catch (Exception e) { return false; }
            case "empty": return actual.trim().isEmpty();
            case "not_empty": return !actual.trim().isEmpty();
            case "in": {
                for (String item : expected.split(","))
                    if (actual.equalsIgnoreCase(item.trim())) return true;
                return false;
            }
            case ">": case "<": case ">=": case "<=": {
                Double a = tryNum(actual), e = tryNum(expected);
                if (a == null || e == null) return false;
                if (op.equals(">")) return a > e;
                if (op.equals("<")) return a < e;
                if (op.equals(">=")) return a >= e;
                return a <= e;
            }
            default: return false;
        }
    }

    private static Double tryNum(String s) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return null; }
    }

    public static boolean wifiConnected(Context ctx) {
        try {
            ConnectivityManager cm = (ConnectivityManager)
                    ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network n = cm.getActiveNetwork();
            if (n == null) return false;
            NetworkCapabilities caps = cm.getNetworkCapabilities(n);
            return caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        } catch (Exception e) { return false; }
    }

    public static boolean screenOn(Context ctx) {
        PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isInteractive();
    }

    private static int minutesOfDay(Calendar cal) {
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
    }
    private static int parseHHMM(String s) {
        String[] p = s.trim().split(":");
        return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
    }

    // ---------- Execution ----------
    // Flow signals returned by execRange.
    private static final int FLOW_NORMAL = 0, FLOW_BREAK = 1,
            FLOW_CONTINUE = 2, FLOW_STOP = 3, FLOW_GOTO = 4;
    private static final int MAX_LOOP_ITERATIONS = 1000;
    private static final int MAX_ACTION_EXECUTIONS = 10000;
    /** v12: goto jump cap per run (in addition to the execution cap). */
    private static final int MAX_GOTO_JUMPS = 1000;

    private static class ExecState {
        final StringBuilder results = new StringBuilder();
        Macro.ActionItem previous;
        int executions;
        /** Whole-macro label registry (v12): name -> action index. */
        Map<String, Integer> labels = new HashMap<>();
        int gotoTarget = -1;
        int gotoCount;
        /** EndIf indices whose Else branch must be skipped because a
         *  goto jumped into the If branch above it. */
        final java.util.Set<Integer> skipElseEndifs = new java.util.HashSet<>();
    }

    static String runMacroSync(Context ctx, Macro m, Map<String, String> vars, int depth) {
        if (depth > 5) return "Stopped: run-macro nesting too deep (max 5)";
        // v12: per-run local scope. Declared locals are seeded here and
        // shadow globals; the caller's own locals do not leak in.
        V12Engine.LocalScope local = V12Engine.childScope(vars, m);
        local.put("macro_name", m.name);
        local.put("macro_id", m.id);
        if (!local.containsKey("trigger_type"))
            local.put("trigger_type", m.trigger);
        ExecState state = new ExecState();
        state.labels = V12Engine.labelRegistry(m);
        V6.noteRunning(m);
        int flow;
        try {
            flow = execRange(ctx, m, 0, m.actions.size(), local, depth, state);
        } finally {
            V6.noteFinished(m);
            // Output locals / block outputs go back to the caller map.
            V12Engine.writeBackOutputs(vars, m, local);
        }
        if (flow == FLOW_BREAK || flow == FLOW_CONTINUE)
            state.results.append(state.results.length() == 0 ? "" : "\n")
                    .append(flow == FLOW_BREAK
                            ? "Break outside a loop (ignored)"
                            : "Continue outside a loop (ignored)");
        return state.results.length() == 0 ? "No actions"
                : state.results.toString().trim();
    }

    /** Execute actions[from..to). Handles structured If/Else/EndIf and
     *  Loop/EndLoop marker actions (nested), legacy if_condition /
     *  repeat_previous, and stop/break/continue flow signals. */
    private static int execRange(Context ctx, Macro m, int from, int to,
                                 Map<String, String> vars, int depth,
                                 ExecState state) {
        boolean skipNext = false;
        int i = from;
        while (i < to) {
            Macro.ActionItem a = m.actions.get(i);
            String type = a.type == null ? "" : a.type;
            if (skipNext && !"if_condition".equals(type)) {
                appendResult(state.results, a, "Skipped (if condition false)");
                skipNext = false;
                i++;
                continue;
            }
            skipNext = false;
            if (a.disabled) {
                appendResult(state.results, a, "Skipped (action disabled)");
                if ("if".equals(type) || "if_confirmed".equals(type)) {
                    int end = findIfEnd(m, i, to);
                    i = end < 0 ? to : end + 1;
                } else if ("loop".equals(type)) {
                    int end = findLoopEnd(m, i, to);
                    i = end < 0 ? to : end + 1;
                } else {
                    i++;
                }
                continue;
            }
            if (V6.isCancelled(m)) {
                appendResult(state.results, a, "Cancelled");
                return FLOW_STOP;
            }
            if (++state.executions > MAX_ACTION_EXECUTIONS) {
                appendResult(state.results, a,
                        "Stopped: too many actions executed (runaway loop guard)");
                return FLOW_STOP;
            }
            // v12 action-level constraints. If/ElseIf markers carry
            // their branch condition here and Loop markers a
            // while-condition, so those are evaluated in their own
            // cases below, not as a skip. Else/End markers ignore them.
            if (!a.constraints.isEmpty()
                    && !"if".equals(type) && !"if_confirmed".equals(type)
                    && !"else_if".equals(type)
                    && !"else_if_confirmed".equals(type)
                    && !"loop".equals(type) && !"else".equals(type)
                    && !"endif".equals(type) && !"end_loop".equals(type)) {
                String blocked = constraintsBlock(ctx, a.constraints,
                        a.constraintsOr, vars);
                if (blocked != null) {
                    appendResult(state.results, a,
                            "Skipped (action constraint not met: "
                                    + blocked + ")");
                    i++;
                    continue;
                }
            }
            Map<String, String> localSnapshot = null;
            try {
                switch (type) {
                    case "label":
                        appendResult(state.results, a,
                                "Label '" + a.param.trim() + "'");
                        i++;
                        continue;
                    case "goto": {
                        // v12: labels are registered across the whole
                        // macro (incl. inside If/Loop nesting and action
                        // blocks' flat lists), not just this block.
                        String want = Vars.substitute(ctx, a.param, vars)
                                .trim();
                        Integer targetBox = state.labels.get(want);
                        if (targetBox == null) {
                            appendResult(state.results, a,
                                    "Goto: label '" + want + "' not found");
                            i++;
                            continue;
                        }
                        if (++state.gotoCount > MAX_GOTO_JUMPS) {
                            appendResult(state.results, a,
                                    "Stopped: too many goto jumps ("
                                            + MAX_GOTO_JUMPS
                                            + ", runaway goto loop guard)");
                            return FLOW_STOP;
                        }
                        int target = targetBox;
                        appendResult(state.results, a, "Goto '" + want + "'");
                        // Jumping into an If branch: its Else branch
                        // must not also run when reached.
                        int endif = innermostIfEndContaining(m, target);
                        if (endif >= 0) state.skipElseEndifs.add(endif);
                        if (target >= from && target < to) {
                            i = target;
                        } else {
                            // Cross-block jump: propagate to the frame
                            // whose range contains the target.
                            state.gotoTarget = target;
                            return FLOW_GOTO;
                        }
                        continue;
                    }
                    case "stop_macro":
                        appendResult(state.results, a, "Macro stopped");
                        return FLOW_STOP;
                    case "break_loop":
                        appendResult(state.results, a, "Breaking out of loop");
                        return FLOW_BREAK;
                    case "continue_loop":
                        appendResult(state.results, a, "Next loop iteration");
                        return FLOW_CONTINUE;
                    case "if": case "if_confirmed": {
                        int end = findIfEnd(m, i, to);
                        if (end < 0) {
                            appendResult(state.results, a,
                                    "If without matching End If (rest treated as its body)");
                            end = to;
                        }
                        // Segments: [if|else_if|else, start, segEnd)
                        List<int[]> segments = ifSegments(m, i, end);
                        boolean ran = false;
                        int jumpTo = -1;
                        for (int[] seg : segments) {
                            Macro.ActionItem marker = m.actions.get(seg[0]);
                            boolean isElse = "else".equals(marker.type);
                            // Once a branch ran, later markers are not
                            // evaluated (else_if_confirmed must not prompt).
                            boolean ok;
                            if (ran) ok = false;
                            else if (isElse) ok = true;
                            else if ("if_confirmed".equals(marker.type)
                                    || "else_if_confirmed".equals(marker.type))
                                ok = V6.confirm(ctx, m, marker, vars)
                                        && constraintsPass(ctx,
                                                marker.constraints,
                                                marker.constraintsOr, vars);
                            else {
                                // v12: marker constraints are the branch
                                // condition (reference pattern). Param
                                // condition and constraints both apply
                                // when both are present.
                                boolean hasParam = marker.param != null
                                        && !marker.param.trim().isEmpty();
                                ok = (!hasParam
                                        || evalCondition(ctx, marker.param, vars))
                                        && constraintsPass(ctx,
                                                marker.constraints,
                                                marker.constraintsOr, vars)
                                        && (hasParam
                                                || !marker.constraints.isEmpty());
                            }
                            appendResult(state.results, marker,
                                    isElse ? (ran ? "Else skipped"
                                                  : "Else branch runs")
                                           : (ok ? "True" : "False"));
                            if (ok && !ran) {
                                ran = true;
                                int flow = execRange(ctx, m, seg[1], seg[2],
                                        vars, depth, state);
                                if (flow == FLOW_GOTO) {
                                    if (state.gotoTarget >= from
                                            && state.gotoTarget < to) {
                                        jumpTo = state.gotoTarget;
                                        break;
                                    }
                                    return flow;
                                }
                                if (flow != FLOW_NORMAL) return flow;
                            }
                        }
                        i = jumpTo >= 0 ? jumpTo
                                : (end < to) ? end + 1 : to;
                        continue;
                    }
                    case "else": case "else_if": case "else_if_confirmed": {
                        // Reached by falling through a branch entered
                        // via goto: skip the Else branch entirely.
                        int endif = matchingEndIf(m, i);
                        if (endif >= 0 && state.skipElseEndifs.remove(endif)) {
                            appendResult(state.results, a,
                                    "Else branch skipped (entered If via goto)");
                            i = endif + 1;
                        } else {
                            appendResult(state.results, a,
                                    "Stray " + Macro.actionLabel(type)
                                            + " (ignored)");
                            i++;
                        }
                        continue;
                    }
                    case "endif":
                        state.skipElseEndifs.remove(i);
                        appendResult(state.results, a,
                                "Stray " + Macro.actionLabel(type) + " (ignored)");
                        i++;
                        continue;
                    case "loop": {
                        int end = findLoopEnd(m, i, to);
                        if (end < 0) {
                            appendResult(state.results, a,
                                    "Loop without matching End Loop (rest treated as its body)");
                            end = to;
                        }
                        int flow = runLoop(ctx, m, a, i + 1, end,
                                vars, depth, state);
                        if (flow == FLOW_STOP) return FLOW_STOP;
                        if (flow == FLOW_GOTO) {
                            if (state.gotoTarget >= from
                                    && state.gotoTarget < to) {
                                i = state.gotoTarget;
                                continue;
                            }
                            return flow;
                        }
                        i = (end < to) ? end + 1 : to;
                        continue;
                    }
                    case "end_loop":
                        appendResult(state.results, a, "Stray End Loop (ignored)");
                        i++;
                        continue;
                    case "confirm_next": {
                        boolean ok = V6.confirm(ctx, m, a, vars);
                        appendResult(state.results, a, ok
                                ? "Confirmed, next action runs"
                                : "Not confirmed, next action skipped");
                        skipNext = !ok;
                        i++;
                        continue;
                    }
                    case "if_condition": {
                        boolean ok = evalCondition(ctx, a.param, vars);
                        appendResult(state.results, a, ok
                                ? "True, next action runs"
                                : "False, next action skipped");
                        skipNext = !ok;
                        i++;
                        continue;
                    }
                    case "repeat_previous": {
                        localSnapshot = snapshotLocalGlobals(ctx, vars);
                        if (state.previous == null) {
                            appendResult(state.results, a,
                                    "Nothing to repeat (no previous action)");
                        } else {
                            int n = (int) Math.max(0, Math.min(100, parseLong(
                                    Vars.substitute(ctx, a.param, vars), 1)));
                            String last = "";
                            for (int k = 0; k < n; k++)
                                last = runAction(ctx, m, state.previous, vars, depth);
                            appendResult(state.results, a, "Repeated '"
                                    + Macro.actionLabel(state.previous.type)
                                    + "' " + n + "x, last: " + last);
                        }
                        captureLocalWrites(ctx, vars, localSnapshot);
                        i++;
                        continue;
                    }
                    default: {
                        // v12 locals: actions that write a variable
                        // whose name is a declared local (output-var
                        // style actions in any engine layer) write the
                        // local, not the global. set_var/var_op handle
                        // locals directly; run_macro/run_block outputs
                        // are handled by scope write-back.
                        if (!"set_var".equals(type) && !"var_op".equals(type)
                                && !"run_macro".equals(type)
                                && !"run_block".equals(type))
                            localSnapshot = snapshotLocalGlobals(ctx, vars);
                        V7Engine.Outcome o = V7Engine.runActionWithPolicy(
                                ctx, m, i, a, vars);
                        captureLocalWrites(ctx, vars, localSnapshot);
                        appendResult(state.results, a, o.result);
                        state.previous = a;
                        if (o.stopMacro) return FLOW_STOP;
                        i++;
                    }
                }
            } catch (Exception e) {
                captureLocalWrites(ctx, vars, localSnapshot);
                appendResult(state.results, a, "Error: " + e.getMessage());
                state.previous = a;
                i++;
            }
        }
        return FLOW_NORMAL;
    }

    /** Index of the End If matching the If at `start`, or -1. */
    private static int findIfEnd(Macro m, int start, int to) {
        int depth = 0;
        for (int i = start; i < to; i++) {
            String t = m.actions.get(i).type;
            if ("if".equals(t) || "if_confirmed".equals(t)) depth++;
            else if ("endif".equals(t) && --depth == 0) return i;
        }
        return -1;
    }

    /** Segments of an If block as {markerIndex, bodyStart, bodyEnd}. */
    private static List<int[]> ifSegments(Macro m, int start, int end) {
        List<int[]> segments = new ArrayList<>();
        int depth = 0;
        int marker = start;
        for (int i = start; i < end; i++) {
            String t = m.actions.get(i).type;
            if ("if".equals(t) || "if_confirmed".equals(t)) depth++;
            else if ("endif".equals(t)) depth--;
            else if (depth == 1 && ("else".equals(t) || "else_if".equals(t)
                    || "else_if_confirmed".equals(t))) {
                segments.add(new int[]{marker, marker + 1, i});
                marker = i;
            }
        }
        segments.add(new int[]{marker, marker + 1, end});
        return segments;
    }

    /** Index of the End Loop matching the Loop at `start`, or -1. */
    private static int findLoopEnd(Macro m, int start, int to) {
        int depth = 0;
        for (int i = start; i < to; i++) {
            String t = m.actions.get(i).type;
            if ("loop".equals(t)) depth++;
            else if ("end_loop".equals(t) && --depth == 0) return i;
        }
        return -1;
    }

    /** EndIf matching an Else/ElseIf marker at {@code elseIndex}, or -1. */
    private static int matchingEndIf(Macro m, int elseIndex) {
        int depth = 0;
        for (int i = elseIndex + 1; i < m.actions.size(); i++) {
            String t = m.actions.get(i).type;
            if ("if".equals(t) || "if_confirmed".equals(t)) depth++;
            else if ("endif".equals(t)) {
                if (depth == 0) return i;
                depth--;
            }
        }
        return -1;
    }

    /** EndIf of the innermost If block strictly containing {@code idx},
     *  or -1 when idx is not inside any If block. */
    private static int innermostIfEndContaining(Macro m, int idx) {
        int best = -1, bestSpan = Integer.MAX_VALUE;
        for (int i = 0; i < idx; i++) {
            String t = m.actions.get(i).type;
            if (!"if".equals(t) && !"if_confirmed".equals(t)) continue;
            int end = findIfEnd(m, i, m.actions.size());
            if (end > idx && end - i < bestSpan) {
                best = end;
                bestSpan = end - i;
            }
        }
        return best;
    }

    /** Snapshot globals that share a name with declared locals, so a
     *  write to such a name during an action can be captured into the
     *  local scope. Null when the macro declares no locals. */
    private static Map<String, String> snapshotLocalGlobals(
            Context ctx, Map<String, String> vars) {
        if (!(vars instanceof V12Engine.LocalScope)) return null;
        V12Engine.LocalScope scope = (V12Engine.LocalScope) vars;
        if (scope.localNames.isEmpty()) return null;
        Map<String, String> snap = new HashMap<>();
        for (String name : scope.localNames) snap.put(name, Vars.get(ctx, name));
        return snap;
    }

    /** Move global writes to declared-local names into the local scope
     *  and restore the globals. Note: a concurrent macro writing the
     *  same global during the action would be captured too; declared
     *  locals shadowing globals is the documented trade-off. */
    private static void captureLocalWrites(Context ctx,
            Map<String, String> vars, Map<String, String> snapshot) {
        if (snapshot == null
                || !(vars instanceof V12Engine.LocalScope)) return;
        V12Engine.LocalScope scope = (V12Engine.LocalScope) vars;
        for (Map.Entry<String, String> e : snapshot.entrySet()) {
            String now = Vars.get(ctx, e.getKey());
            if (!now.equals(e.getValue())) {
                scope.put(e.getKey(), now);
                Vars.set(ctx, e.getKey(), e.getValue());
            }
        }
    }

    /** Loop forms (param): "5" count; "" until break; "while:name|op|value";
     *  "until:name|op|value"; "foreach:item|arrayVar" / "foreach:item in
     *  arrayVar" (dictionary iterates its keys, {loop_value} = entry value;
     *  a comma list literal also works). Sets {loop_index} (0-based),
     *  {loop_count} (1-based), {loop_item}, {loop_key}, {loop_value};
     *  outer loop variables are restored afterwards. */
    private static int runLoop(Context ctx, Macro m, Macro.ActionItem loopAction,
                               int from, int to, Map<String, String> vars,
                               int depth, ExecState state) {
        String spec = Vars.substitute(ctx, loopAction.param, vars).trim();
        String lower = spec.toLowerCase(Locale.US);
        List<String[]> items = null; // {item, key, value} for foreach
        long count = -1;
        String whileCond = null, untilCond = null;
        if (spec.isEmpty()) {
            count = MAX_LOOP_ITERATIONS;
        } else if (lower.startsWith("while:") || lower.startsWith("while ")) {
            whileCond = spec.substring(6).trim();
        } else if (lower.startsWith("until:") || lower.startsWith("until ")) {
            untilCond = spec.substring(6).trim();
        } else if (lower.startsWith("foreach:") || lower.startsWith("for:")) {
            String rest = spec.substring(spec.indexOf(':') + 1).trim();
            String itemName = "loop_item", source = rest;
            int pipe = rest.indexOf('|');
            int inAt = rest.toLowerCase(Locale.US).indexOf(" in ");
            if (pipe >= 0) {
                itemName = rest.substring(0, pipe).trim();
                source = rest.substring(pipe + 1).trim();
            } else if (inAt >= 0) {
                itemName = rest.substring(0, inAt).trim();
                source = rest.substring(inAt + 4).trim();
            }
            if (itemName.isEmpty()) itemName = "loop_item";
            items = foreachItems(ctx, source, vars);
            vars.put("_foreach_name", itemName);
        } else {
            count = parseLong(spec, -1);
            if (count < 0) {
                appendResult(state.results, loopAction,
                        "Bad loop parameter: " + spec
                                + " (use a count, while:..., until:... or foreach:item|arrayVar)");
                return FLOW_NORMAL;
            }
        }
        String[] savedKeys = {"loop_index", "loop_count", "loop_item",
                "loop_key", "loop_value"};
        Map<String, String> saved = new HashMap<>();
        for (String k : savedKeys) if (vars.containsKey(k)) saved.put(k, vars.get(k));
        String foreachName = vars.remove("_foreach_name");
        int iterations = 0;
        int flow = FLOW_NORMAL;
        try {
            while (iterations < MAX_LOOP_ITERATIONS) {
                if (items != null && iterations >= items.size()) break;
                if (count >= 0 && iterations >= count) break;
                if (whileCond != null && !evalCondition(ctx, whileCond, vars)) break;
                if (untilCond != null && evalCondition(ctx, untilCond, vars)) break;
                // v12: constraints on the Loop marker are a
                // while-condition, checked before each iteration.
                if (!loopAction.constraints.isEmpty()
                        && !constraintsPass(ctx, loopAction.constraints,
                                loopAction.constraintsOr, vars)) break;
                vars.put("loop_index", String.valueOf(iterations));
                vars.put("loop_count", String.valueOf(iterations + 1));
                if (items != null) {
                    String[] item = items.get(iterations);
                    vars.put("loop_item", item[0]);
                    vars.put("loop_key", item[1]);
                    vars.put("loop_value", item[2]);
                    if (foreachName != null && !foreachName.isEmpty())
                        vars.put(foreachName, item[0]);
                }
                flow = execRange(ctx, m, from, to, vars, depth, state);
                iterations++;
                if (flow == FLOW_BREAK) { flow = FLOW_NORMAL; break; }
                if (flow == FLOW_STOP || flow == FLOW_GOTO) break;
                flow = FLOW_NORMAL; // continue / normal: next iteration
            }
        } finally {
            for (String k : savedKeys) {
                if (saved.containsKey(k)) vars.put(k, saved.get(k));
                else vars.remove(k);
            }
        }
        appendResult(state.results, loopAction,
                "Looped " + iterations + "x"
                        + (iterations >= MAX_LOOP_ITERATIONS
                           ? " (iteration cap reached)" : ""));
        return flow;
    }

    private static List<String[]> foreachItems(Context ctx, String source,
                                               Map<String, String> vars) {
        List<String[]> out = new ArrayList<>();
        String raw = lookupVar(ctx, source, vars);
        String type = Vars.typeOf(raw);
        try {
            if ("array".equals(type)) {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    String v = String.valueOf(arr.opt(i));
                    out.add(new String[]{v, String.valueOf(i), v});
                }
                return out;
            }
            if ("dictionary".equals(type)) {
                JSONObject obj = new JSONObject(raw);
                List<String> keys = new ArrayList<>();
                java.util.Iterator<String> it = obj.keys();
                while (it.hasNext()) keys.add(it.next());
                java.util.Collections.sort(keys);
                for (String k : keys)
                    out.add(new String[]{k, k, String.valueOf(obj.opt(k))});
                return out;
            }
        } catch (Exception ignored) {}
        if (source.contains(",")) {
            for (String item : source.split(","))
                out.add(new String[]{item.trim(), item.trim(), item.trim()});
        } else if (!raw.isEmpty()) {
            out.add(new String[]{raw, raw, raw});
        }
        return out;
    }

    /** Variable lookup honouring local/trigger vars before globals,
     *  with dict/array path support (user.name, items[0]). */
    static String lookupVar(Context ctx, String name, Map<String, String> vars) {
        if (name == null) return "";
        String n = name.trim();
        if (vars != null) {
            String root = Vars.pathParts(n).isEmpty()
                    ? n : Vars.pathParts(n).get(0);
            if (vars.containsKey(root))
                return Vars.substitute(ctx, "{" + n + "}", vars);
        }
        return Vars.get(ctx, n);
    }

    /** Condition forms:
     *    name|op|value   (op: == != contains starts_with ends_with matches
     *                     > < >= <= empty not_empty in; name may be a path)
     *    name            (truthy: not empty / false / 0)
     *    constraint[:param] e.g. battery_gte:50, wifi_connected, screen_on,
     *                     charging, time_range:22:00-07:00, day_of_week:Mon,Tue
     *  A leading "not " negates. */
    static boolean evalCondition(Context ctx, String param,
                                 Map<String, String> vars) {
        String spec = param == null ? "" : param.trim();
        if (spec.isEmpty()) return false;
        boolean negate = false;
        if (spec.toLowerCase(Locale.US).startsWith("not ")) {
            negate = true;
            spec = spec.substring(4).trim();
        }
        boolean result;
        // Constraint spec "type:param" (incl. v5 logic expressions, whose
        // leaves contain '|' params) wins over the var|op|value form.
        int colon0 = spec.indexOf(':');
        if (colon0 > 0 && isConstraintType(spec.substring(0, colon0).trim())) {
            try {
                result = constraintOk(ctx, new Macro.Constraint(
                        spec.substring(0, colon0).trim(),
                        Vars.substitute(ctx,
                                spec.substring(colon0 + 1).trim(), vars)),
                        vars);
            } catch (Exception e) { result = false; }
            return negate != result;
        }
        String[] parts = spec.split("\\|", 3);
        if (parts.length == 3) {
            result = compare(lookupVar(ctx, parts[0], vars), parts[1].trim(),
                    Vars.substitute(ctx, parts[2], vars));
        } else if (parts.length == 2) {
            result = compare(lookupVar(ctx, parts[0], vars), parts[1].trim(), "");
        } else {
            String head = spec;
            String cparam = "";
            int colon = spec.indexOf(':');
            if (colon > 0) {
                head = spec.substring(0, colon).trim();
                cparam = spec.substring(colon + 1).trim();
            }
            if (isConstraintType(head)) {
                try {
                    result = constraintOk(ctx, new Macro.Constraint(head,
                            Vars.substitute(ctx, cparam, vars)), vars);
                } catch (Exception e) { result = false; }
            } else {
                String v = lookupVar(ctx, spec, vars).trim();
                result = !v.isEmpty() && !v.equalsIgnoreCase("false")
                        && !v.equals("0");
            }
        }
        return negate != result;
    }

    private static boolean isConstraintType(String type) {
        for (String c : Macro.CONSTRAINTS) if (c.equals(type)) return true;
        return false;
    }

    private static void appendResult(StringBuilder sb, Macro.ActionItem a, String r) {
        if (sb.length() > 0) sb.append('\n');
        sb.append(Macro.actionLabel(a.type)).append(": ")
          .append(r == null ? "OK" : r);
        if (sb.length() > 3000) sb.setLength(3000);
    }

    private static boolean hasPerm(Context ctx, String perm) {
        return Build.VERSION.SDK_INT < 23
                || ctx.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
    }

    private static String needPerm(String what) {
        return "Permission not granted: " + what + " (grant it in Settings tab)";
    }

    private static boolean scopeIsLocal(V12Engine.LocalScope scope,
                                        String name) {
        return scope != null && scope.isLocal(name);
    }

    static String runActionPublic(Context ctx, Macro m, Macro.ActionItem a,
                                    Map<String, String> vars) throws Exception {
        return runAction(ctx, m, a, vars, 0);
    }

    private static String runAction(Context ctx, Macro m, Macro.ActionItem a,
                                    Map<String, String> vars, int depth) throws Exception {
        // v12: capture deepened-config extras, then hand every engine
        // layer a copy whose param has the extras suffix stripped, so
        // no delegate parser ever sees "#v12#...".
        final java.util.Map<String, String> x =
                V12Config.extras(a.param);
        if (!x.isEmpty() || a.param.contains(V12Config.MARKER)) {
            Macro.ActionItem clean = new Macro.ActionItem(a.type,
                    V12Config.stripExtras(a.param), a.param2);
            clean.id = a.id; clean.disabled = a.disabled;
            clean.label = a.label; clean.comment = a.comment;
            clean.constraints = a.constraints;
            clean.constraintsOr = a.constraintsOr;
            a = clean;
        }
        String p = Vars.substitute(ctx, a.param, vars);
        String p2 = Vars.substitute(ctx, a.param2, vars);
        switch (a.type) {
            // ---- v12 part A: Shizuku / privileged / plugin / Wear ----
            case "shizuku_shell": case "privileged_shell":
                return V12Shizuku.executeAction(ctx, a.type, p, p2, vars);
            case "plugin_action":
                return V12PluginWear.executeAction(ctx, a.type, p, p2, vars);
            case "wear_send": {
                String title = x.get("x_title");
                String mode = xGet(x, "x_mode");
                String text = p;
                if (!mode.isEmpty())
                    text = "[" + mode + "] " + p;
                if (xOn(x, "x_vibrate"))
                    text += " [vibrate]";
                int brightness = parseIntOr(x.get("x_brightness"), -1);
                if (brightness >= 0)
                    Vars.set(ctx, "wear_brightness",
                            String.valueOf(brightness));
                String result;
                if (title != null && !title.trim().isEmpty()) {
                    V12PluginWear.postWearNotification(ctx,
                            Vars.substitute(ctx, title, vars), text, p2);
                    int pushed = V12PluginWear.sendToWearClients(text);
                    result = "Wear notification posted"
                            + (pushed > 0 ? ", pushed to " + pushed
                                    + " channel client(s)" : "");
                } else {
                    result = V12PluginWear.executeAction(
                            ctx, a.type, text, p2, vars);
                }
                int timeout = parseIntOr(x.get("x_timeout"), 0);
                String saveVar = xGet(x, "x_save_var");
                if (!saveVar.isEmpty()) {
                    String reply = V12PluginWear.awaitWearReply(
                            ctx, timeout > 0 ? timeout : 30);
                    Vars.set(ctx, saveVar, reply);
                    if (vars != null) vars.put(saveVar, reply);
                    result += "; reply saved to {" + saveVar + "}";
                }
                return result;
            }
            // ---- v12 part C: multi-item scenes + custom widgets ----
            case "scene_show": {
                String t = p.trim();
                if (t.equalsIgnoreCase("off")
                        || t.equalsIgnoreCase("hide")) {
                    int n = V12Scenes.hideScene(ctx, "*");
                    // hideScene("*") matches nothing by design; use all.
                    V12Scenes.hideAllScenes(ctx);
                    return runAction2(ctx, m, a, p, p2, vars, depth)
                            + " (v12 scenes hidden too)";
                }
                if (t.toLowerCase(Locale.US).startsWith("hide:")) {
                    String pattern = t.substring(5).trim();
                    int n = V12Scenes.hideScene(ctx, pattern);
                    if (n > 0) return "Scene hidden: " + pattern
                            + " (" + n + ")";
                    return runAction2(ctx, m, a, "off", p2, vars, depth);
                }
                String name = t, instance = "";
                if (t.toLowerCase(Locale.US).startsWith("scene:"))
                    name = t.substring(6).trim();
                int bar = name.indexOf('|');
                if (bar > 0) {
                    String head = name.substring(0, bar).trim();
                    String rest = name.substring(bar + 1).trim();
                    if (V12Scenes.byIdOrName(ctx, head) != null
                            && !rest.contains("|")) {
                        name = head; instance = rest;
                    }
                }
                if (V12Scenes.byIdOrName(ctx, name) != null) {
                    String key = V12Scenes.showScene(ctx, name, instance);
                    return key == null ? "Scene not found: " + name
                            : "Scene shown: " + key;
                }
                // Legacy single-card scene (title|text|buttons).
                return runAction2(ctx, m, a, p, p2, vars, depth);
            }
            case "widget_refresh": {
                String t = p.trim();
                if (!t.isEmpty()
                        && V12Widgets.byIdOrName(ctx, t) != null) {
                    V12Widgets.refreshDefinition(ctx,
                            V12Widgets.byIdOrName(ctx, t)
                                    .optString("id"));
                    Extras.refreshWidgets(ctx);
                    return "Custom widget refreshed: " + t;
                }
                if (!t.isEmpty()) Extras.setWidgetMacro(ctx, t);
                Extras.refreshWidgets(ctx);
                V12Widgets.refreshAll(ctx);
                return "Widgets refreshed";
            }
            case "ui_click": {
                MDAutoAccessibilityService svc =
                        MDAutoAccessibilityService.get();
                if (svc == null) return "UI click needs Accessibility service enabled (Settings tab)";
                String result;
                if (x.isEmpty()) {
                    result = svc.click(p);
                } else {
                    int timeout = parseIntOr(x.get("x_timeout"), 0);
                    long deadline = System.currentTimeMillis()
                            + Math.max(0, Math.min(120, timeout)) * 1000L;
                    do {
                        result = svc.clickEx(p,
                                x.getOrDefault("x_match", ""),
                                "on".equals(x.get("x_ignore_case")),
                                parseIntOr(x.get("x_index"), 0),
                                "on".equals(x.get("x_long_press")),
                                "on".equals(x.get("x_scroll_first")));
                        if (!result.startsWith("UI element not found")
                                || System.currentTimeMillis() >= deadline)
                            break;
                        Thread.sleep(400);
                    } while (true);
                    String save = x.get("x_save_var");
                    if (save != null && !save.trim().isEmpty()) {
                        String v = result.startsWith("Clicked")
                                || result.startsWith("Long-pressed")
                                ? "true" : "false";
                        Vars.set(ctx, save.trim(), v);
                        if (vars != null) vars.put(save.trim(), v);
                    }
                }
                return result;
            }
            case "toast":
                MAIN.post(() -> Toast.makeText(ctx, p, Toast.LENGTH_LONG).show());
                return "Message shown";
            case "vibrate": {
                long ms = parseLong(p, 500);
                Vibrator v = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
                if (v != null) {
                    if (Build.VERSION.SDK_INT >= 26)
                        v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
                    else v.vibrate(ms);
                }
                return "Vibrated " + ms + "ms";
            }
            case "flashlight": {
                CameraManager cm = (CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE);
                boolean on = p.trim().equalsIgnoreCase("on")
                        || (!torchOn && p.trim().isEmpty());
                String camId = null;
                for (String id : cm.getCameraIdList()) {
                    Boolean flash = cm.getCameraCharacteristics(id)
                            .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE);
                    if (Boolean.TRUE.equals(flash)) { camId = id; break; }
                }
                if (camId == null) return "No camera flash on this device";
                cm.setTorchMode(camId, on);
                torchOn = on;
                return "Flashlight " + (on ? "on" : "off");
            }
            case "open_app": {
                Intent i = ctx.getPackageManager().getLaunchIntentForPackage(p.trim());
                if (i == null) return "App not found: " + p;
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
                return "Opened " + p;
            }
            case "open_activity": {
                String comp = p.trim();
                int slash = comp.indexOf('/');
                if (slash < 0) return "Use package/class format, e.g. com.android.settings/.Settings";
                String pkg = comp.substring(0, slash), cls = comp.substring(slash + 1);
                if (cls.startsWith(".")) cls = pkg + cls;
                Intent i = new Intent();
                i.setComponent(new ComponentName(pkg, cls));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { ctx.startActivity(i); return "Opened " + comp; }
                catch (Exception e) {
                    return "Could not open " + comp + " (not exported or missing): "
                            + e.getMessage();
                }
            }
            case "open_url": {
                String url = p.trim();
                if (!url.contains("://")) url = "https://" + url;
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
                return "Opened URL";
            }
            case "http_get": {
                String[] r = httpWithExtras(ctx, "GET", p.trim(),
                        null, null, x, vars);
                if (!p2.trim().isEmpty()) Vars.set(ctx, p2.trim(), r[1]);
                return "HTTP " + r[0] + ": " + truncate(r[1], 500);
            }
            case "http_request": {
                String method = "POST", varName = "";
                Map<String, String> headers = new HashMap<>();
                StringBuilder body = new StringBuilder();
                boolean inBody = false;
                String[] lines = p2.split("\n", -1);
                for (int i = 0; i < lines.length; i++) {
                    String line = lines[i];
                    if (inBody) { body.append(line); if (i < lines.length - 1) body.append('\n'); }
                    else if (i == 0 && line.trim().matches("(?i)GET|POST|PUT|PATCH|DELETE|HEAD"))
                        method = line.trim().toUpperCase(Locale.US);
                    else if (line.trim().startsWith("var="))
                        varName = line.trim().substring(4).trim();
                    else if (line.trim().isEmpty()) inBody = true;
                    else {
                        int colon = line.indexOf(':');
                        if (colon > 0) headers.put(line.substring(0, colon).trim(),
                                line.substring(colon + 1).trim());
                    }
                }
                String xm = x.get("x_method");
                if (xm != null && !xm.trim().isEmpty())
                    method = xm.trim().toUpperCase(Locale.US);
                String[] r = httpWithExtras(ctx, method, p.trim(),
                        headers,
                        body.length() == 0 ? null : body.toString(),
                        x, vars);
                if (!varName.isEmpty()) Vars.set(ctx, varName, r[1]);
                return "HTTP " + method + " " + r[0] + ": " + truncate(r[1], 500)
                        + (varName.isEmpty() ? "" : " (saved to {" + varName + "})");
            }
            case "shell": {
                String[] r = runShellCapture(ctx, p);
                if (!p2.trim().isEmpty()) Vars.set(ctx, p2.trim(), r[1]);
                return "exit " + r[0] + (r[1].isEmpty() ? "" : ": " + truncate(r[1], 800));
            }
            case "python": {
                File python = new File(ctx.getFilesDir(), "usr/bin/python");
                if (!python.exists()) {
                    MAIN.post(() -> Toast.makeText(ctx,
                            "Python not installed. Open Termux tab and run: pkg install python",
                            Toast.LENGTH_LONG).show());
                    return "Python not installed (pkg install python)";
                }
                String[] r = runShellCapture(ctx, "python -c " + shellQuote(p));
                if (!p2.trim().isEmpty()) Vars.set(ctx, p2.trim(), r[1]);
                return "exit " + r[0] + (r[1].isEmpty() ? "" : ": " + truncate(r[1], 800));
            }
            case "volume": {
                AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                int pct = clampPct((int) parseLong(p, 50));
                am.setStreamVolume(AudioManager.STREAM_MUSIC, max * pct / 100, 0);
                return "Volume " + pct + "%";
            }
            case "notification":
                if (x.isEmpty()) notify(ctx, m.name, p);
                else notifyExtras(ctx, m, p, x, vars);
                return "Notification sent";
            case "wait": {
                double sec = parseDouble(p, 1);
                Thread.sleep((long) (Math.max(0, Math.min(3600, sec)) * 1000));
                return "Waited " + sec + "s";
            }
            case "clipboard":
                MAIN.post(() -> {
                    ClipboardManager cb = (ClipboardManager)
                            ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cb != null) cb.setPrimaryClip(ClipData.newPlainText("MDAuto", p));
                });
                return "Copied to clipboard";
            case "clipboard_get": {
                String name = p.trim().isEmpty() ? "clipboard" : p.trim();
                String[] holder = {""};
                CountDownLatch latch = new CountDownLatch(1);
                MAIN.post(() -> {
                    try {
                        ClipboardManager cb = (ClipboardManager)
                                ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cb != null && cb.hasPrimaryClip()
                                && cb.getPrimaryClip().getItemCount() > 0) {
                            CharSequence t = cb.getPrimaryClip().getItemAt(0)
                                    .coerceToText(ctx);
                            holder[0] = t == null ? "" : t.toString();
                        }
                    } catch (Exception ignored) {}
                    latch.countDown();
                });
                latch.await(3, TimeUnit.SECONDS);
                Vars.set(ctx, name, holder[0]);
                return holder[0].isEmpty()
                        ? "Clipboard empty or blocked (Android 10+ only lets the foreground app read it); {" + name + "} set empty"
                        : "{" + name + "} = " + truncate(holder[0], 200);
            }
            case "tts":
                MAIN.post(() -> speak(ctx, p));
                return "Speaking";
            case "set_var": {
                String name = a.param.trim(), value = p2;
                if (value.isEmpty() && p.contains("=")) {
                    int eq = p.indexOf('=');
                    name = p.substring(0, eq).trim();
                    value = p.substring(eq + 1);
                }
                if (name.isEmpty()) return "Variable name is empty";
                // v12 deepened extras: prompt / expression / random /
                // increment / type conversion / local / log masking.
                if ("on".equals(x.get("x_prompt"))) {
                    String entered = HelperActivities.InputActivity
                            .showAndWait(ctx, m.name,
                                    "Value for {" + name + "}", value);
                    if (entered == null)
                        return "Set variable cancelled at prompt";
                    value = entered;
                }
                String expr = x.get("x_expression");
                if (expr != null && !expr.trim().isEmpty()) {
                    double v = new MathParser(Vars.substitute(ctx,
                            expr, vars)).parse();
                    value = (v == Math.floor(v) && !Double.isInfinite(v))
                            ? String.valueOf((long) v)
                            : String.valueOf(v);
                }
                if (x.containsKey("x_random_min")
                        || x.containsKey("x_random_max")) {
                    long lo = parseLong(x.getOrDefault(
                            "x_random_min", "0"), 0);
                    long hi = parseLong(x.getOrDefault(
                            "x_random_max", "100"), 100);
                    if (hi < lo) { long t = lo; lo = hi; hi = t; }
                    value = String.valueOf(lo + (long) (new Random()
                            .nextDouble() * (hi - lo + 1)));
                }
                if (x.containsKey("x_increment")) {
                    double cur = parseDouble(lookupVar(ctx, name, vars), 0);
                    double nv = cur + parseDouble(x.get("x_increment"), 0);
                    value = (nv == Math.floor(nv))
                            ? String.valueOf((long) nv)
                            : String.valueOf(nv);
                }
                String xtype = x.getOrDefault("x_type", "");
                if ("int".equals(xtype))
                    value = String.valueOf((long) parseDouble(value, 0));
                else if ("decimal".equals(xtype))
                    value = String.valueOf(parseDouble(value, 0));
                else if ("boolean".equals(xtype))
                    value = String.valueOf(!value.trim().isEmpty()
                            && !value.trim().equalsIgnoreCase("false")
                            && !value.trim().equals("0"));
                boolean maskLog = "on".equals(x.get("x_exclude_log"));
                // v12 locals: a declared local name (or local:/lv:
                // prefix) writes the per-run scope, never the global
                // store. global:/v: forces the global even when a
                // local of the same name is declared.
                boolean forceLocal = name.startsWith("local:")
                        || name.startsWith("lv:")
                        || "on".equals(x.get("x_local"));
                boolean forceGlobal = name.startsWith("global:")
                        || name.startsWith("v:");
                if (forceLocal) name = name.substring(name.indexOf(':') + 1).trim();
                if (forceGlobal) name = name.substring(name.indexOf(':') + 1).trim();
                if (name.isEmpty()) return "Variable name is empty";
                V12Engine.LocalScope scope =
                        vars instanceof V12Engine.LocalScope
                                ? (V12Engine.LocalScope) vars : null;
                if (!forceGlobal && forceLocal && scope == null) {
                    if (vars != null) vars.put(name, value);
                    return "{lv=" + name + "} = "
                            + (maskLog ? "***" : truncate(value, 200))
                            + " (local, run scope only)";
                }
                if (!forceGlobal && scope != null
                        && (forceLocal || scope.isLocal(name))) {
                    scope.localNames.add(V12Engine.rootName(name));
                    scope.setLocal(name, value);
                    return "{lv=" + name + "} = "
                            + (maskLog ? "***" : truncate(value, 200))
                            + " (local)";
                }
                Vars.set(ctx, name, value);
                if (vars != null && !scopeIsLocal(scope, name)) {
                    // Keep a same-named scope extra from shadowing the
                    // fresh global on later {name} reads.
                    String root = V12Engine.rootName(name);
                    if (root.equals(name)) vars.put(name, value);
                    else vars.remove(root);
                }
                return "{" + name + "} = "
                        + (maskLog ? "***" : truncate(value, 200));
            }
            case "delete_var": case "clear_variables": {
                // v12: declared locals are deleted/cleared in scope;
                // remaining names delegate to the global handler.
                V12Engine.LocalScope scope =
                        vars instanceof V12Engine.LocalScope
                                ? (V12Engine.LocalScope) vars : null;
                if (scope == null || scope.localNames.isEmpty())
                    return runAction2(ctx, m, a, p, p2, vars, depth);
                boolean clear = "clear_variables".equals(a.type);
                String spec = p.trim();
                if (spec.isEmpty() && clear) {
                    for (String n : new ArrayList<>(scope.localNames))
                        scope.put(n, "");
                    return runAction2(ctx, m, a, p, p2, vars, depth)
                            + " (locals cleared too)";
                }
                if (spec.startsWith("pattern:") || spec.startsWith("regex:"))
                    return runAction2(ctx, m, a, p, p2, vars, depth);
                List<String> remaining = new ArrayList<>();
                int localHits = 0;
                for (String part : spec.split(",")) {
                    String n = part.trim();
                    if (n.isEmpty()) continue;
                    if (scope.isLocal(n)) {
                        if (clear) scope.setLocal(n, "");
                        else scope.removeLocal(n);
                        localHits++;
                    } else remaining.add(n);
                }
                if (localHits == 0)
                    return runAction2(ctx, m, a, p, p2, vars, depth);
                if (remaining.isEmpty())
                    return (clear ? "Cleared " : "Deleted ") + localHits
                            + " local variable(s)";
                Macro.ActionItem rest = new Macro.ActionItem(a.type,
                        String.join(",", remaining), a.param2);
                return runAction2(ctx, m, rest, rest.param, p2, vars, depth)
                        + " (+" + localHits + " local)";
            }
            case "dialog": {
                String name = p2.trim().isEmpty() ? "dialog_result" : p2.trim();
                String answer = HelperActivities.DialogActivity.showAndWait(ctx, m.name, p);
                Vars.set(ctx, name, answer);
                if (vars != null) vars.put(name, answer);
                return "Dialog answer: " + answer + " ({" + name + "})"
                        + ("timeout".equals(answer)
                           ? " - dialog may have been blocked in background" : "");
            }
            case "run_macro": {
                Macro target = Store.byNameOrId(ctx, p);
                if (target == null) return "Macro not found: " + p;
                if (target.id.equals(m.id)) return "Refusing to run itself";
                return "Ran '" + target.name + "':\n"
                        + runMacroSync(ctx, target, vars, depth + 1);
            }
            case "enable_macro": case "disable_macro": {
                Macro target = Store.byNameOrId(ctx, p);
                if (target == null) return "Macro not found: " + p;
                target.enabled = "enable_macro".equals(a.type);
                Store.update(ctx, target);
                scheduleAlarms(ctx);
                return (target.enabled ? "Enabled " : "Disabled ") + target.name;
            }
            case "run_block":
                return runBlock(ctx, m, a, p, vars, depth);
            case "var_op": {
                String target = a.param.trim();
                if (target.isEmpty()) return "Variable name is empty";
                String spec = p2;
                String saveVar = "";
                int pipe = spec.lastIndexOf('|');
                if (pipe > 0) {
                    String tail = spec.substring(pipe + 1).trim();
                    if (tail.matches("[A-Za-z0-9_.\\[\\]]+")) {
                        saveVar = tail;
                        spec = spec.substring(0, pipe);
                    }
                }
                V12Engine.LocalScope scope =
                        vars instanceof V12Engine.LocalScope
                                ? (V12Engine.LocalScope) vars : null;
                String result;
                if (scope != null && scope.isLocal(target))
                    result = V12Engine.localVarOp(scope, target, spec);
                else
                    result = Vars.op(ctx, target, spec);
                if (!saveVar.isEmpty()) {
                    int sep = result.indexOf(": ");
                    String value = sep >= 0 ? result.substring(sep + 2) : result;
                    if (scope != null && scope.isLocal(saveVar)) {
                        scope.setLocal(saveVar, value);
                    } else {
                        Vars.set(ctx, saveVar, value);
                        if (vars != null) vars.put(saveVar, value);
                    }
                    result += " (saved to {" + saveVar + "})";
                }
                return result;
            }
            case "scene_dialog": {
                String title = m.name, text = p;
                int pipe = p.indexOf('|');
                if (pipe > 0 && pipe < 80) {
                    title = p.substring(0, pipe).trim();
                    text = p.substring(pipe + 1);
                }
                String[] buttons = {"OK", "Cancel"};
                String varName = "scene_result";
                String spec = a.param2 == null ? "" : a.param2.trim();
                if (!spec.isEmpty()) {
                    int bar = spec.lastIndexOf('|');
                    if (bar >= 0) {
                        buttons = splitButtons(spec.substring(0, bar));
                        String v = spec.substring(bar + 1).trim();
                        if (!v.isEmpty()) varName = v;
                    } else if (spec.contains(",")) {
                        buttons = splitButtons(spec);
                    } else {
                        varName = spec;
                    }
                }
                String answer = x.isEmpty()
                        ? Extras.SceneActivity.showAndWait(
                                ctx, title, text, buttons)
                        : Extras.SceneActivity.showAndWaitEx(ctx, title,
                                text, buttons,
                                parseIntOr(x.get("x_width"), 90),
                                parseIntOr(x.get("x_height"), 60),
                                !xOff(x, "x_dim"),
                                !xOff(x, "x_cancelable"),
                                xGet(x, "x_color"), xGet(x, "x_font"),
                                parseIntOr(x.get("x_timeout"), 0));
                String timeoutVar = xGet(x, "x_timeout_var");
                if (!timeoutVar.isEmpty()) {
                    String flag = "timeout".equals(answer)
                            ? "true" : "false";
                    Vars.set(ctx, timeoutVar, flag);
                    if (vars != null) vars.put(timeoutVar, flag);
                }
                Vars.set(ctx, varName, answer);
                if (vars != null) vars.put(varName, answer);
                return "Scene answer: " + answer + " ({" + varName + "})"
                        + ("timeout".equals(answer)
                           ? " - dialog may have been blocked in background" : "");
            }
            case "floating_button":
                return Extras.OverlayService.toggle(ctx, p, p2);
            // ---- v13 action extras intercepts ----
            case "floating_text": {
                if (x.isEmpty())
                    return runAction2(ctx, m, a, p, p2, vars, depth);
                V4.showFloatingEx(ctx, p.isEmpty() ? "MDAuto" : p, p2,
                        parseIntOr(x.get("x_size"), 16),
                        xGet(x, "x_color"), xGet(x, "x_bg"),
                        xGet(x, "x_position"), xGet(x, "x_font"),
                        parseIntOr(x.get("x_alpha"), 100),
                        parseIntOr(x.get("x_duration"), 0));
                return "Floating text shown (styled; tap or "
                        + "hide_floating removes it)";
            }
            case "wifi_toggle": case "bluetooth_toggle": {
                if (x.isEmpty())
                    return runAction2(ctx, m, a, p, p2, vars, depth);
                boolean wifi = "wifi_toggle".equals(a.type);
                boolean on = isOn(p);
                String mech = xGet(x, "x_mechanism");
                String result;
                if ("root".equals(mech) || "shizuku".equals(mech)
                        || "adb".equals(mech)) {
                    String cmd = wifi
                            ? "svc wifi " + (on ? "enable" : "disable")
                            : "svc bluetooth "
                                    + (on ? "enable" : "disable");
                    String[] r = V12Shizuku.runPrivileged(ctx, cmd, 15);
                    result = (wifi ? "Wi-Fi " : "Bluetooth ")
                            + (on ? "on" : "off") + " via " + mech
                            + " (exit " + r[0] + ", " + r[2] + ")";
                } else if ("panel".equals(mech)) {
                    Intent panel = new Intent(wifi
                            ? Settings.Panel.ACTION_WIFI
                            : Settings.ACTION_BLUETOOTH_SETTINGS);
                    panel.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try { ctx.startActivity(panel); }
                    catch (Exception ignored) {}
                    result = (wifi ? "Wi-Fi" : "Bluetooth")
                            + " panel opened";
                } else {
                    result = runAction2(ctx, m, a, p, p2, vars, depth);
                }
                if (xOn(x, "x_wait")) {
                    long deadline = System.currentTimeMillis() + 15000;
                    while (System.currentTimeMillis() < deadline) {
                        boolean state = wifi ? wifiConnected(ctx)
                                || wifiEnabled(ctx) : bluetoothOn();
                        if (state == on) break;
                        Thread.sleep(400);
                    }
                    result += " (waited for state)";
                }
                String ssid = xGet(x, "x_ssid");
                if (wifi && on && !ssid.isEmpty())
                    result += "; connect to SSID '" + ssid
                            + "' needs the Wi-Fi panel on Android 10+";
                String device = xGet(x, "x_device");
                String address = xGet(x, "x_address");
                if (!wifi && (!device.isEmpty() || !address.isEmpty()))
                    result += "; device filter "
                            + (device.isEmpty() ? address : device)
                            + " noted (pairing is system-controlled)";
                return result;
            }
            case "set_hotspot": {
                if (x.isEmpty())
                    return runAction2(ctx, m, a, p, p2, vars, depth);
                boolean on = isOn(p) || "local".equalsIgnoreCase(p.trim());
                if (on && xOn(x, "x_turn_wifi_on")) {
                    try {
                        WifiManager wm = (WifiManager) ctx
                                .getApplicationContext().getSystemService(
                                        Context.WIFI_SERVICE);
                        if (wm != null && !wm.isWifiEnabled())
                            wm.setWifiEnabled(true);
                    } catch (Exception ignored) {}
                }
                String mech = xGet(x, "x_mechanism");
                String band = xGet(x, "x_band");
                String result;
                if ("legacy".equals(mech)) {
                    result = V5.run(ctx, m, new Macro.ActionItem(
                            "set_hotspot", "local", p2), vars);
                } else if ("root".equals(mech)
                        || "shizuku".equals(mech)) {
                    String cmd = on
                            ? "cmd wifi start-softap MDAutoHotspot wpa2 "
                                    + "mdauto12345"
                                    + ("5".equals(band) ? " -b 5"
                                            : "2.4".equals(band)
                                                    ? " -b 2" : "")
                            : "cmd wifi stop-softap";
                    String[] r = V12Shizuku.runPrivileged(ctx, cmd, 15);
                    result = "Hotspot " + (on ? "on" : "off")
                            + " via " + mech + " (exit " + r[0]
                            + ", " + r[2] + ")";
                } else {
                    result = runAction2(ctx, m, a, p, p2, vars, depth);
                }
                if (!band.isEmpty())
                    result += " [band " + band + "]";
                return result;
            }
            case "disable_app": case "clear_app_data_privileged": {
                if (x.isEmpty())
                    return runAction2(ctx, m, a, p, p2, vars, depth);
                boolean clear = "clear_app_data_privileged"
                        .equals(a.type);
                java.util.List<String> pkgs = new ArrayList<>();
                String first = p.split("\\|", 2)[0].trim();
                if (!first.isEmpty()) pkgs.add(first);
                for (String extra : xGet(x, "x_apps").split(",")) {
                    String pkg = extra.trim();
                    if (!pkg.isEmpty() && !pkgs.contains(pkg))
                        pkgs.add(pkg);
                }
                StringBuilder out = new StringBuilder();
                for (String pkg : pkgs) {
                    String target = pkg;
                    if (!xOn(x, "x_by_package")
                            && !pkg.contains(".")) {
                        String resolved = packageForLabel(ctx, pkg);
                        if (resolved != null) target = resolved;
                    }
                    if (clear && xOn(x, "x_also_cache")) {
                        String[] rc = V12Shizuku.runPrivileged(ctx,
                                "pm clear --cache-only " + target, 15);
                        out.append("Cache clear ").append(target)
                                .append(" exit ").append(rc[0])
                                .append("; ");
                    }
                    String param = clear ? target
                            : target + (p.contains("|enable")
                                    ? "|enable" : "|disable");
                    String r = V5.run(ctx, m, new Macro.ActionItem(
                            a.type, param, p2), vars);
                    if (out.length() > 0) out.append(" | ");
                    out.append(r);
                }
                String mech = xGet(x, "x_mechanism");
                if (!mech.isEmpty())
                    out.append(" [mechanism ").append(mech).append("]");
                return out.toString();
            }
            case "restore_notifications": {
                if (x.isEmpty())
                    return runAction2(ctx, m, a, p, p2, vars, depth);
                return V6.restoreNotificationsEx(ctx, p,
                        xGet(x, "x_apps"), xOn(x, "x_exclude"),
                        parseIntOr(x.get("x_max_age"), 0));
            }
            case "cancel_active_macro": case "terminate_running": {
                if (x.isEmpty())
                    return runAction2(ctx, m, a, p, p2, vars, depth);
                int waitMs = parseIntOr(x.get("x_wait_ms"), 0);
                if (waitMs > 0)
                    Thread.sleep(Math.min(60000, waitMs));
                String target = p.trim();
                if (xOn(x, "x_by_name") && !target.isEmpty()) {
                    Macro t = Store.byNameOrId(ctx, target);
                    if (t != null) target = t.id;
                }
                if (xOn(x, "x_exclude_current")
                        && (target.isEmpty()
                                || target.equals(m.id)
                                || target.equals(m.name))) {
                    if ("cancel_active_macro".equals(a.type))
                        return "Excluded current instance; nothing "
                                + "cancelled";
                    target = ""; // terminate all others
                }
                return V6.run(ctx, m, new Macro.ActionItem(
                        a.type, target, p2), vars);
            }
            case "pin_unlock": {
                if (x.isEmpty())
                    return runAction2(ctx, m, a, p, p2, vars, depth);
                return V5.pinUnlockEx(ctx, p.trim(),
                        xOn(x, "x_wake_first"),
                        parseIntOr(x.get("x_swipe_delay"), 0),
                        parseIntOr(x.get("x_digit_delay"), 0));
            }
            case "mcp_respond": {
                String result = runAction2(ctx, m, a, p, p2, vars, depth);
                if (!x.isEmpty()) {
                    String type = xGet(x, "x_content_type");
                    Vars.set(ctx, "mcp_response_type",
                            type.isEmpty() ? "text" : type);
                    Vars.set(ctx, "mcp_response_is_error",
                            xOn(x, "x_is_error") ? "true" : "false");
                    result += " [type "
                            + (type.isEmpty() ? "text" : type)
                            + (xOn(x, "x_is_error") ? ", error" : "")
                            + "]";
                }
                return result;
            }
            case "samsung_routine": {
                if (x.isEmpty())
                    return runAction2(ctx, m, a, p, p2, vars, depth);
                String mode = xGet(x, "x_mode");
                String uuid = xGet(x, "x_uuid");
                String target = !uuid.isEmpty() ? uuid : p;
                String result = V5.run(ctx, m, new Macro.ActionItem(
                        "samsung_routine", target, p2), vars);
                return result + " [mode "
                        + (mode.isEmpty() ? "start" : mode)
                        + (xOn(x, "x_end_previous")
                                ? ", end previous first" : "") + "]";
            }
            case "launch_shortcut": {
                if (x.isEmpty())
                    return runAction2(ctx, m, a, p, p2, vars, depth);
                String app = xGet(x, "x_app");
                String name = xGet(x, "x_name");
                String target = p.trim();
                if (!app.isEmpty() && !target.contains("|"))
                    target = app + "|" + target;
                if (target.isEmpty() && !name.isEmpty())
                    target = name;
                String result = V5.run(ctx, m, new Macro.ActionItem(
                        "launch_shortcut", target, p2), vars);
                if (xOn(x, "x_wait")) {
                    Thread.sleep(800);
                    result += " (waited for it to open)";
                }
                return result;
            }
            default:
                return runAction2(ctx, m, a, p, p2, vars, depth);
        }
    }

    private static String[] splitButtons(String spec) {
        List<String> out = new ArrayList<>();
        for (String b : spec.split(","))
            if (!b.trim().isEmpty()) out.add(b.trim());
        return out.isEmpty() ? new String[]{"OK", "Cancel"}
                : out.toArray(new String[0]);
    }

    /** Run a reusable action block (Macro kind="block"; a plain macro is
     *  accepted as a fallback). param = block name/id. param2 (raw, values
     *  substituted in the caller): "in1=value, in2={x}; out: target=outVar"
     *  - both halves optional. Declared block inputs not supplied take the
     *  caller's same-named variable; declared outputs are copied back to
     *  the caller's variables (and globals) under their own name unless an
     *  out: mapping renames them. Inputs shadow globals inside the block
     *  for substitution/conditions; set_var inside a block still writes
     *  globals, which is how outputs normally get their values. */
    private static String runBlock(Context ctx, Macro caller, Macro.ActionItem a,
                                   String p, Map<String, String> vars,
                                   int depth) {
        Macro block = Store.byNameOrId(ctx, p);
        if (block == null) return "Action block not found: " + p;
        Map<String, String> child = vars == null
                ? new HashMap<>() : new HashMap<>(vars);
        Map<String, String> outMap = new HashMap<>(); // blockVar -> callerVar
        String spec = a.param2 == null ? "" : a.param2.trim();
        for (String segment : spec.split(";")) {
            String seg = segment.trim();
            if (seg.isEmpty()) continue;
            boolean outputs = seg.toLowerCase(Locale.US).startsWith("out:");
            if (outputs) seg = seg.substring(4).trim();
            for (String pair : seg.split("[,\n]")) {
                String kv = pair.trim();
                if (kv.isEmpty()) continue;
                int eq = kv.indexOf('=');
                if (outputs) {
                    if (eq > 0) outMap.put(kv.substring(eq + 1).trim(),
                            kv.substring(0, eq).trim());
                    else outMap.put(kv, kv);
                } else if (eq > 0) {
                    child.put(kv.substring(0, eq).trim(),
                            Vars.substitute(ctx, kv.substring(eq + 1), vars));
                }
            }
        }
        for (String input : block.blockInputs.split(",")) {
            String name = input.trim();
            if (!name.isEmpty() && !child.containsKey(name)) {
                String v = lookupVar(ctx, name, vars);
                if (!v.isEmpty()) child.put(name, v);
            }
        }
        // Snapshot output globals so a set_var inside the block (which
        // writes globals) wins over the stale copied-in local value.
        Set<String> outNames = new java.util.HashSet<>(outMap.keySet());
        for (String output : block.blockOutputs.split(","))
            if (!output.trim().isEmpty()) outNames.add(output.trim());
        Map<String, String> beforeGlobals = new HashMap<>();
        for (String name : outNames) beforeGlobals.put(name, Vars.get(ctx, name));
        String result = runMacroSync(ctx, block, child, depth + 1);
        StringBuilder copied = new StringBuilder();
        for (String name : outNames) {
            String target = outMap.containsKey(name) ? outMap.get(name) : name;
            String globalNow = Vars.get(ctx, name);
            // v12: a declared local output was written back into child
            // by runMacroSync and wins; otherwise a set_var inside the
            // block (global write) wins over the copied-in value.
            boolean localOutput = block.localVar(name) != null
                    && child.containsKey(name);
            String value = localOutput ? child.get(name)
                    : !globalNow.equals(beforeGlobals.get(name))
                            ? globalNow
                            : (child.containsKey(name)
                                    ? child.get(name) : globalNow);
            V12Engine.LocalScope callerScope =
                    vars instanceof V12Engine.LocalScope
                            ? (V12Engine.LocalScope) vars : null;
            if (callerScope != null && callerScope.isLocal(target)) {
                callerScope.setLocal(target, value);
            } else {
                if (vars != null) vars.put(target, value);
                Vars.set(ctx, target, value);
            }
            if (copied.length() > 0) copied.append(", ");
            copied.append("{").append(target).append("}=")
                    .append(truncate(value, 60));
        }
        return "Ran block '" + block.name + "'"
                + ("block".equals(block.kind) ? "" : " (plain macro)")
                + (copied.length() == 0 ? "" : ", outputs: " + copied)
                + ":\n" + result;
    }

    private static String runAction2(Context ctx, Macro m, Macro.ActionItem a,
                                     String p, String p2, Map<String, String> vars,
                                     int depth) throws Exception {
        switch (a.type) {
            case "send_sms": {
                if (!hasPerm(ctx, Manifest.permission.SEND_SMS))
                    return needPerm("Send SMS");
                if (p.trim().isEmpty()) return "Phone number is empty";
                SmsManager sms = SmsManager.getDefault();
                ArrayList<String> parts = sms.divideMessage(p2);
                sms.sendMultipartTextMessage(p.trim(), null, parts, null, null);
                return "SMS sent to " + p.trim();
            }
            case "make_call": {
                if (p.trim().isEmpty()) return "Phone number is empty";
                Uri uri = Uri.parse("tel:" + p.trim());
                if (hasPerm(ctx, Manifest.permission.CALL_PHONE)) {
                    Intent i = new Intent(Intent.ACTION_CALL, uri);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(i);
                    return "Calling " + p.trim();
                }
                Intent i = new Intent(Intent.ACTION_DIAL, uri);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
                return "Call permission not granted; opened dialer for " + p.trim();
            }
            case "wifi_toggle": {
                boolean on = isOn(p);
                WifiManager wm = (WifiManager) ctx.getApplicationContext()
                        .getSystemService(Context.WIFI_SERVICE);
                boolean ok = false;
                try { ok = wm.setWifiEnabled(on); } catch (Exception ignored) {}
                if (ok && wm.isWifiEnabled() == on)
                    return "Wi-Fi " + (on ? "on" : "off");
                // Android 10+ blocks apps from toggling Wi-Fi directly.
                if (Build.VERSION.SDK_INT >= 29) {
                    Intent panel = new Intent(Settings.Panel.ACTION_WIFI);
                    panel.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try { ctx.startActivity(panel); } catch (Exception ignored) {}
                    return "Android 10+ does not let apps toggle Wi-Fi; opened Wi-Fi panel"
                            + " - tap to turn " + (on ? "on" : "off");
                }
                return "Could not toggle Wi-Fi (system refused)";
            }
            case "bluetooth_toggle": {
                boolean on = isOn(p);
                BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
                if (bt == null) return "No Bluetooth on this device";
                if (Build.VERSION.SDK_INT >= 31
                        && !hasPerm(ctx, "android.permission.BLUETOOTH_CONNECT"))
                    return needPerm("Nearby devices (Bluetooth connect)");
                boolean ok;
                try { ok = on ? bt.enable() : bt.disable(); }
                catch (Exception e) { ok = false; }
                if (ok) return "Bluetooth turning " + (on ? "on" : "off")
                        + " (Android 13+ may refuse for non-system apps)";
                Intent i = new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { ctx.startActivity(i); } catch (Exception ignored) {}
                return "System refused Bluetooth toggle; opened Bluetooth settings";
            }
            case "brightness": {
                if (!Settings.System.canWrite(ctx))
                    return "Needs 'Modify system settings' access (Settings tab)";
                int pct = clampPct((int) parseLong(p, 50));
                Settings.System.putInt(ctx.getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
                Settings.System.putInt(ctx.getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS, Math.max(1, 255 * pct / 100));
                return "Brightness " + pct + "%";
            }
            case "screen_timeout": {
                if (!Settings.System.canWrite(ctx))
                    return "Needs 'Modify system settings' access (Settings tab)";
                long sec = Math.max(5, parseLong(p, 60));
                Settings.System.putInt(ctx.getContentResolver(),
                        Settings.System.SCREEN_OFF_TIMEOUT, (int) (sec * 1000));
                return "Screen timeout " + sec + "s";
            }
            case "lock_screen": {
                MDAutoAccessibilityService svc = MDAutoAccessibilityService.get();
                if (svc != null) return svc.global("lock");
                DevicePolicyManager dpm = (DevicePolicyManager)
                        ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
                ComponentName admin = new ComponentName(ctx,
                        HelperActivities.AdminReceiver.class);
                if (dpm != null && dpm.isAdminActive(admin)) {
                    dpm.lockNow();
                    return "Screen locked (device admin)";
                }
                return "Lock needs Accessibility service enabled, or MDAuto as device"
                        + " admin (both in Settings tab)";
            }
            case "screenshot": {
                MDAutoAccessibilityService svc = MDAutoAccessibilityService.get();
                if (svc == null)
                    return "Screenshot needs Accessibility service enabled (Settings tab)";
                return svc.global("screenshot")
                        + " (saved by system to Pictures/Screenshots)";
            }
            case "ui_click": {
                MDAutoAccessibilityService svc = MDAutoAccessibilityService.get();
                if (svc == null) return "UI click needs Accessibility service enabled (Settings tab)";
                return svc.click(p);
            }
            case "ui_set_text": {
                MDAutoAccessibilityService svc = MDAutoAccessibilityService.get();
                if (svc == null) return "UI set text needs Accessibility service enabled (Settings tab)";
                return svc.setText(p, p2);
            }
            case "ui_paste": {
                MDAutoAccessibilityService svc = MDAutoAccessibilityService.get();
                if (svc == null) return "UI paste needs Accessibility service enabled (Settings tab)";
                return svc.paste(p);
            }
            case "global_action": {
                MDAutoAccessibilityService svc = MDAutoAccessibilityService.get();
                if (svc == null) return "Global action needs Accessibility service enabled (Settings tab)";
                return svc.global(p);
            }
            case "set_wallpaper": {
                WallpaperManager wm = WallpaperManager.getInstance(ctx);
                InputStream in;
                if (p.trim().startsWith("http://") || p.trim().startsWith("https://")) {
                    HttpURLConnection conn = (HttpURLConnection) new URL(p.trim()).openConnection();
                    conn.setConnectTimeout(10000); conn.setReadTimeout(15000);
                    in = conn.getInputStream();
                } else {
                    File f = resolveFile(ctx, p);
                    if (!f.exists()) return "Image file not found: " + f.getAbsolutePath();
                    in = new FileInputStream(f);
                }
                try (InputStream stream = in) { wm.setStream(stream); }
                return "Wallpaper set";
            }
            case "record_audio": {
                if (!hasPerm(ctx, Manifest.permission.RECORD_AUDIO))
                    return needPerm("Microphone");
                long sec = Math.max(1, Math.min(300, parseLong(p, 10)));
                File out = p2.trim().isEmpty()
                        ? new File(downloadDir(ctx), "recording-" + System.currentTimeMillis() + ".m4a")
                        : resolveFile(ctx, p2);
                if (out.getParentFile() != null) out.getParentFile().mkdirs();
                MediaRecorder rec = new MediaRecorder();
                try {
                    rec.setAudioSource(MediaRecorder.AudioSource.MIC);
                    rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
                    rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
                    rec.setOutputFile(out.getAbsolutePath());
                    rec.prepare();
                    rec.start();
                    Thread.sleep(sec * 1000);
                    rec.stop();
                } finally { rec.release(); }
                Vars.set(ctx, "last_recording", out.getAbsolutePath());
                return "Recorded " + sec + "s to " + out.getAbsolutePath()
                        + " (note: Android may mute mic recording started from background)";
            }
            case "take_photo":
                return HelperActivities.PhotoActivity.captureAndWait(ctx)
                        + " (camera app confirmation required; silent capture not allowed)";
            case "email": {
                String[] parts = p2.split("\\|", 2);
                Intent i = new Intent(Intent.ACTION_SENDTO,
                        Uri.parse("mailto:" + p.trim()));
                if (parts.length > 0) i.putExtra(Intent.EXTRA_SUBJECT, parts[0]);
                if (parts.length > 1) i.putExtra(Intent.EXTRA_TEXT, parts[1]);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    ctx.startActivity(i);
                    if (V12Settings.emailNotifySuccess(ctx))
                        notify(ctx, m.name, "Email composer opened");
                    return "Email composer opened";
                } catch (Exception e) {
                    if (V12Settings.emailNotifyFailure(ctx))
                        notify(ctx, m.name, "No email app found");
                    return "No email app found";
                }
            }
            case "calendar_add": {
                String[] parts = p2.split("\\|", 2);
                long begin;
                try {
                    begin = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                            .parse(parts[0].trim()).getTime();
                } catch (Exception e) {
                    return "Bad date; use yyyy-MM-dd HH:mm|durationMinutes";
                }
                long durMin = parts.length > 1 ? parseLong(parts[1], 60) : 60;
                if (hasPerm(ctx, Manifest.permission.WRITE_CALENDAR)) {
                    long calId = firstCalendarId(ctx);
                    if (calId >= 0) {
                        ContentValues v = new ContentValues();
                        v.put(CalendarContract.Events.CALENDAR_ID, calId);
                        v.put(CalendarContract.Events.TITLE, p);
                        v.put(CalendarContract.Events.DTSTART, begin);
                        v.put(CalendarContract.Events.DTEND, begin + durMin * 60000);
                        v.put(CalendarContract.Events.EVENT_TIMEZONE,
                                java.util.TimeZone.getDefault().getID());
                        Uri uri = ctx.getContentResolver()
                                .insert(CalendarContract.Events.CONTENT_URI, v);
                        return uri != null ? "Calendar event added: " + p
                                : "Calendar insert failed";
                    }
                }
                Intent i = new Intent(Intent.ACTION_INSERT)
                        .setData(CalendarContract.Events.CONTENT_URI)
                        .putExtra(CalendarContract.Events.TITLE, p)
                        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
                        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, begin + durMin * 60000);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
                return "Calendar editor opened (grant Calendar permission for direct insert)";
            }
            case "contacts_lookup": {
                if (!hasPerm(ctx, Manifest.permission.READ_CONTACTS))
                    return needPerm("Contacts");
                String name = p2.trim().isEmpty() ? "contact_result" : p2.trim();
                String found = "";
                try (Cursor cur = ctx.getContentResolver().query(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        new String[]{ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                                ContactsContract.CommonDataKinds.Phone.NUMBER},
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?",
                        new String[]{"%" + p.trim() + "%"}, null)) {
                    if (cur != null && cur.moveToFirst())
                        found = cur.getString(0) + " " + cur.getString(1);
                }
                Vars.set(ctx, name, found);
                return found.isEmpty() ? "No contact matching: " + p
                        : "{" + name + "} = " + found;
            }
            case "file_write": {
                boolean append = p.startsWith("append:");
                File f = resolveFile(ctx, append ? p.substring(7) : p);
                if (f.getParentFile() != null) f.getParentFile().mkdirs();
                try (FileOutputStream out = new FileOutputStream(f, append)) {
                    out.write(p2.getBytes(StandardCharsets.UTF_8));
                }
                return (append ? "Appended to " : "Wrote ") + f.getAbsolutePath();
            }
            case "file_read": {
                File f = resolveFile(ctx, p);
                if (!f.exists()) return "File not found: " + f.getAbsolutePath();
                String name = p2.trim().isEmpty() ? "file_content" : p2.trim();
                String text = Vars.readAll(f);
                Vars.set(ctx, name, text);
                return "{" + name + "} = " + truncate(text, 200);
            }
            case "file_delete": {
                File f = resolveFile(ctx, p);
                if (!f.exists()) return "File not found: " + f.getAbsolutePath();
                return deleteRecursive(f) ? "Deleted " + f.getAbsolutePath()
                        : "Delete failed: " + f.getAbsolutePath();
            }
            case "file_copy": {
                String[] parts = p.split("\\|", 2);
                if (parts.length < 2) return "Use source|destination";
                File src = resolveFile(ctx, parts[0]), dst = resolveFile(ctx, parts[1]);
                if (!src.exists()) return "Source not found: " + src.getAbsolutePath();
                copyRecursive(src, dst);
                return "Copied to " + dst.getAbsolutePath();
            }
            case "zip": {
                String[] parts = p.split("\\|", 2);
                if (parts.length < 2) return "Use source|destination.zip";
                File src = resolveFile(ctx, parts[0]), dst = resolveFile(ctx, parts[1]);
                if (!src.exists()) return "Source not found: " + src.getAbsolutePath();
                if (dst.getParentFile() != null) dst.getParentFile().mkdirs();
                try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(dst))) {
                    zipInto(zos, src, src.isDirectory() ? src : src.getParentFile());
                }
                return "Zipped to " + dst.getAbsolutePath();
            }
            case "unzip": {
                String[] parts = p.split("\\|", 2);
                if (parts.length < 2) return "Use zip|destinationFolder";
                File src = resolveFile(ctx, parts[0]), dstDir = resolveFile(ctx, parts[1]);
                if (!src.exists()) return "Zip not found: " + src.getAbsolutePath();
                dstDir.mkdirs();
                int count = 0;
                try (ZipInputStream zis = new ZipInputStream(new FileInputStream(src))) {
                    ZipEntry e;
                    byte[] buf = new byte[8192];
                    while ((e = zis.getNextEntry()) != null) {
                        File out = new File(dstDir, e.getName());
                        if (!out.getCanonicalPath().startsWith(dstDir.getCanonicalPath()))
                            continue; // zip-slip guard
                        if (e.isDirectory()) { out.mkdirs(); continue; }
                        if (out.getParentFile() != null) out.getParentFile().mkdirs();
                        try (FileOutputStream fos = new FileOutputStream(out)) {
                            int n; while ((n = zis.read(buf)) > 0) fos.write(buf, 0, n);
                        }
                        count++;
                    }
                }
                return "Unzipped " + count + " files to " + dstDir.getAbsolutePath();
            }
            case "json_parse": {
                String[] parts = p2.split("\\|", 2);
                if (parts.length < 2) return "Second field: path|variable";
                Object cur = p.trim().startsWith("[")
                        ? new JSONArray(p) : new JSONObject(p);
                for (String key : parts[0].trim().split("\\.")) {
                    if (key.isEmpty()) continue;
                    if (cur instanceof JSONObject) cur = ((JSONObject) cur).opt(key);
                    else if (cur instanceof JSONArray)
                        cur = ((JSONArray) cur).opt(Integer.parseInt(key));
                    else { cur = null; break; }
                    if (cur == null) break;
                }
                String value = cur == null ? "" : String.valueOf(cur);
                Vars.set(ctx, parts[1].trim(), value);
                return "{" + parts[1].trim() + "} = " + truncate(value, 200);
            }
            case "regex_replace": {
                String[] lines = p2.split("\n", -1);
                if (lines.length < 2) return "Second field: line1 pattern, line2 replacement, line3 variable";
                String value = Pattern.compile(lines[0]).matcher(p)
                        .replaceAll(lines[1]);
                if (lines.length > 2 && !lines[2].trim().isEmpty())
                    Vars.set(ctx, lines[2].trim(), value);
                return "Result: " + truncate(value, 300);
            }
            case "math": {
                double v = new MathParser(p).parse();
                String name = p2.trim().isEmpty() ? "math_result" : p2.trim();
                String value = (v == Math.floor(v) && !Double.isInfinite(v))
                        ? String.valueOf((long) v) : String.valueOf(v);
                Vars.set(ctx, name, value);
                return "{" + name + "} = " + value;
            }
            case "datetime_format": {
                String pattern = p.trim().isEmpty() ? "yyyy-MM-dd HH:mm:ss" : p.trim();
                String name = p2.trim().isEmpty() ? "datetime" : p2.trim();
                String value;
                try { value = new SimpleDateFormat(pattern, Locale.US).format(new Date()); }
                catch (Exception e) { return "Bad date pattern: " + pattern; }
                Vars.set(ctx, name, value);
                return "{" + name + "} = " + value;
            }
            case "random": {
                String name = p2.trim().isEmpty() ? "random" : p2.trim();
                String value;
                String spec = p.trim();
                java.util.regex.Matcher mm = Pattern.compile("^(-?\\d+)\\s*-\\s*(-?\\d+)$")
                        .matcher(spec);
                if (mm.matches()) {
                    long lo = Long.parseLong(mm.group(1)), hi = Long.parseLong(mm.group(2));
                    if (hi < lo) { long t = lo; lo = hi; hi = t; }
                    value = String.valueOf(lo + (long) (new Random().nextDouble() * (hi - lo + 1)));
                } else if (spec.contains(",")) {
                    String[] items = spec.split(",");
                    value = items[new Random().nextInt(items.length)].trim();
                } else {
                    value = String.valueOf(new Random().nextInt(100) + 1);
                }
                Vars.set(ctx, name, value);
                return "{" + name + "} = " + value;
            }
            case "play_sound": {
                String spec = p.trim().toLowerCase(Locale.US);
                int type = -1;
                if (spec.equals("ringtone")) type = RingtoneManager.TYPE_RINGTONE;
                else if (spec.equals("notification")) type = RingtoneManager.TYPE_NOTIFICATION;
                else if (spec.equals("alarm")) type = RingtoneManager.TYPE_ALARM;
                if (type >= 0) {
                    Uri uri = RingtoneManager.getDefaultUri(type);
                    if (uri == null) return "No default " + spec + " sound set";
                    if (ringtone != null) ringtone.stop();
                    ringtone = RingtoneManager.getRingtone(ctx, uri);
                    if (ringtone == null) return "Could not load " + spec + " sound";
                    ringtone.play();
                    return "Playing " + spec;
                }
                // Bundled MDAuto tones (res/raw) by name, e.g. chime_soft
                // or mdauto_chime_soft; see SettingsExtras.SOUND_NAMES.
                if (SettingsExtras.soundResId(ctx, spec) != 0) {
                    return SettingsExtras.playSound(ctx, spec)
                            ? "Playing bundled sound " + spec
                            : "Could not play bundled sound " + spec;
                }
                File f = resolveFile(ctx, p);
                if (!f.exists()) return "Sound file not found: " + f.getAbsolutePath();
                if (player != null) { player.release(); player = null; }
                player = new MediaPlayer();
                player.setDataSource(f.getAbsolutePath());
                player.prepare();
                player.start();
                return "Playing " + f.getName();
            }
            case "media_control": {
                AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                int code;
                switch (p.trim().toLowerCase(Locale.US)) {
                    case "play": code = KeyEvent.KEYCODE_MEDIA_PLAY; break;
                    case "pause": code = KeyEvent.KEYCODE_MEDIA_PAUSE; break;
                    case "next": code = KeyEvent.KEYCODE_MEDIA_NEXT; break;
                    case "prev": case "previous": code = KeyEvent.KEYCODE_MEDIA_PREVIOUS; break;
                    case "stop": code = KeyEvent.KEYCODE_MEDIA_STOP; break;
                    default: code = KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE; break;
                }
                am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
                am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
                return "Media " + p.trim() + " sent (needs an active media session)";
            }
            case "dnd": {
                NotificationManager nm = (NotificationManager)
                        ctx.getSystemService(Context.NOTIFICATION_SERVICE);
                if (Build.VERSION.SDK_INT >= 23 && !nm.isNotificationPolicyAccessGranted())
                    return "Needs Do Not Disturb access (Settings tab)";
                nm.setInterruptionFilter(isOn(p)
                        ? NotificationManager.INTERRUPTION_FILTER_PRIORITY
                        : NotificationManager.INTERRUPTION_FILTER_ALL);
                return "Do Not Disturb " + (isOn(p) ? "on (priority only)" : "off");
            }
            default:
                if (V9Engine.isV9Action(a.type)) return V9Engine.run(ctx, m, a, vars);
                if (V6.isV6Action(a.type)) return V6.run(ctx, m, a, vars);
                if (V5.isV5Action(a.type)) return V5.run(ctx, m, a, vars);
                if (V4.isV4Action(a.type)) return V4.run(ctx, m, a, vars);
                return "Unknown action: " + a.type;
        }
    }

    // ---------- Helpers ----------
    private static boolean isOn(String p) {
        String s = p == null ? "" : p.trim().toLowerCase(Locale.US);
        return s.equals("on") || s.equals("true") || s.equals("1") || s.equals("enable");
    }
    private static int clampPct(int v) { return Math.max(0, Math.min(100, v)); }
    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) + "..." : s;
    }
    static long parseLong(String s, long fallback) {
        try { return Long.parseLong(s.trim()); } catch (Exception e) {
            try { return (long) Double.parseDouble(s.trim()); }
            catch (Exception e2) { return fallback; }
        }
    }
    private static double parseDouble(String s, double fallback) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return fallback; }
    }
    private static String shellQuote(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }

    static File downloadDir(Context ctx) {
        File d = new File(Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_DOWNLOADS), "MDAuto");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** Absolute paths as-is; relative paths under Download/MDAuto/. */
    static File resolveFile(Context ctx, String path) {
        String t = path == null ? "" : path.trim();
        if (t.startsWith("/")) return new File(t);
        return new File(downloadDir(ctx), t);
    }

    private static boolean deleteRecursive(File f) {
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) deleteRecursive(k);
        }
        return f.delete();
    }

    private static void copyRecursive(File src, File dst) throws Exception {
        if (src.isDirectory()) {
            dst.mkdirs();
            File[] kids = src.listFiles();
            if (kids != null) for (File k : kids)
                copyRecursive(k, new File(dst, k.getName()));
        } else {
            if (dst.getParentFile() != null) dst.getParentFile().mkdirs();
            try (InputStream in = new FileInputStream(src);
                 OutputStream out = new FileOutputStream(dst)) {
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
        }
    }

    private static void zipInto(ZipOutputStream zos, File file, File base) throws Exception {
        if (file.isDirectory()) {
            File[] kids = file.listFiles();
            if (kids != null) for (File k : kids) zipInto(zos, k, base);
        } else {
            String name = base == null ? file.getName()
                    : file.getAbsolutePath().substring(base.getAbsolutePath().length())
                            .replaceFirst("^/", "");
            zos.putNextEntry(new ZipEntry(name));
            try (InputStream in = new FileInputStream(file)) {
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) > 0) zos.write(buf, 0, n);
            }
            zos.closeEntry();
        }
    }

    private static long firstCalendarId(Context ctx) {
        try (Cursor cur = ctx.getContentResolver().query(
                CalendarContract.Calendars.CONTENT_URI,
                new String[]{CalendarContract.Calendars._ID}, null, null, null)) {
            if (cur != null && cur.moveToFirst()) return cur.getLong(0);
        } catch (Exception ignored) {}
        return -1;
    }

    static int parseIntOr(String s, int def) {
        try { return Integer.parseInt(s.trim()); }
        catch (Exception e) { return def; }
    }

    /** HTTP with v12 extras: timeout, retries, redirects, TLS verify,
     *  User-Agent, status/header capture variables. */
    private static String[] httpWithExtras(Context ctx, String method,
            String url, Map<String, String> headers, String body,
            java.util.Map<String, String> x,
            Map<String, String> vars) throws Exception {
        int timeoutSec = Math.max(1, Math.min(600,
                parseIntOr(x.get("x_timeout"), 15)));
        int retries = Math.max(0, Math.min(10,
                parseIntOr(x.get("x_retry"), 0)));
        Exception last = null;
        for (int attempt = 0; attempt <= retries; attempt++) {
            try {
                HttpURLConnection conn = (HttpURLConnection)
                        new URL(url).openConnection();
                conn.setConnectTimeout(timeoutSec * 1000);
                conn.setReadTimeout(timeoutSec * 1000);
                conn.setRequestMethod(method);
                if (x.containsKey("x_follow_redirects"))
                    conn.setInstanceFollowRedirects(
                            "on".equals(x.get("x_follow_redirects")));
                String ua = x.get("x_user_agent");
                if (ua != null && !ua.trim().isEmpty())
                    conn.setRequestProperty("User-Agent",
                            Vars.substitute(ctx, ua, vars));
                if ("off".equals(x.get("x_verify_tls"))
                        && conn instanceof javax.net.ssl.HttpsURLConnection) {
                    // Explicit user opt-out in the action config only.
                    javax.net.ssl.TrustManager[] trustAll = {
                        new javax.net.ssl.X509TrustManager() {
                            public void checkClientTrusted(
                                    java.security.cert.X509Certificate[] c,
                                    String a) {}
                            public void checkServerTrusted(
                                    java.security.cert.X509Certificate[] c,
                                    String a) {}
                            public java.security.cert.X509Certificate[]
                                    getAcceptedIssuers() {
                                return new java.security.cert
                                        .X509Certificate[0];
                            }
                        }};
                    javax.net.ssl.SSLContext sc =
                            javax.net.ssl.SSLContext.getInstance("TLS");
                    sc.init(null, trustAll, new java.security.SecureRandom());
                    javax.net.ssl.HttpsURLConnection https =
                            (javax.net.ssl.HttpsURLConnection) conn;
                    https.setSSLSocketFactory(sc.getSocketFactory());
                    https.setHostnameVerifier((h, sess) -> true);
                }
                if (headers != null)
                    for (Map.Entry<String, String> e : headers.entrySet())
                        conn.setRequestProperty(e.getKey(), e.getValue());
                if (body != null && !method.equals("GET")
                        && !method.equals("HEAD")) {
                    conn.setDoOutput(true);
                    try (OutputStream out = conn.getOutputStream()) {
                        out.write(body.getBytes(StandardCharsets.UTF_8));
                    }
                }
                int code = conn.getResponseCode();
                InputStream stream = code >= 400
                        ? conn.getErrorStream() : conn.getInputStream();
                StringBuilder sb = new StringBuilder();
                if (stream != null) {
                    try (BufferedReader r = new BufferedReader(
                            new InputStreamReader(stream,
                                    StandardCharsets.UTF_8))) {
                        char[] buf = new char[1024]; int n;
                        while ((n = r.read(buf)) > 0
                                && sb.length() < 20000)
                            sb.append(buf, 0, n);
                    }
                }
                String saveStatus = x.get("x_save_status");
                if (saveStatus != null && !saveStatus.trim().isEmpty()) {
                    Vars.set(ctx, saveStatus.trim(), String.valueOf(code));
                    if (vars != null)
                        vars.put(saveStatus.trim(), String.valueOf(code));
                }
                String saveHeaders = x.get("x_save_headers");
                if (saveHeaders != null && !saveHeaders.trim().isEmpty()) {
                    StringBuilder hb = new StringBuilder();
                    for (Map.Entry<String, List<String>> e
                            : conn.getHeaderFields().entrySet()) {
                        if (e.getKey() == null) continue;
                        if (hb.length() > 0) hb.append('\n');
                        hb.append(e.getKey()).append(": ")
                          .append(String.join(", ", e.getValue()));
                    }
                    Vars.set(ctx, saveHeaders.trim(), hb.toString());
                    if (vars != null)
                        vars.put(saveHeaders.trim(), hb.toString());
                }
                if (code >= 500 && attempt < retries) continue;
                return new String[]{String.valueOf(code),
                        sb.toString().trim()};
            } catch (Exception e) {
                last = e;
                if (attempt >= retries) throw e;
            }
        }
        throw last == null ? new Exception("HTTP failed") : last;
    }

    /** Notification action with v12 extras + v12 settings flags. */
    private static void notifyExtras(Context ctx, Macro m, String text,
            java.util.Map<String, String> x, Map<String, String> vars) {
        NotificationManager nm = (NotificationManager)
                ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        String prio = x.getOrDefault("x_priority", "");
        int importance = "max".equals(prio) || "high".equals(prio)
                ? NotificationManager.IMPORTANCE_HIGH
                : "low".equals(prio)
                        ? NotificationManager.IMPORTANCE_LOW
                        : NotificationManager.IMPORTANCE_DEFAULT;
        String channel = x.getOrDefault("x_channel", "").trim();
        if (channel.isEmpty()) channel = "mdauto_v12_" + importance;
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(new NotificationChannel(
                    channel, "MDAuto", importance));
        String title = x.getOrDefault("x_title", "").trim();
        title = title.isEmpty() ? m.name
                : Vars.substitute(ctx, title, vars);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(ctx, channel)
                : new Notification.Builder(ctx);
        int icon = V6.notificationIconRes(ctx);
        switch (x.getOrDefault("x_icon", "")) {
            case "bolt": icon = android.R.drawable.ic_menu_send; break;
            case "bell": icon = android.R.drawable.ic_lock_idle_alarm; break;
            case "star": icon = android.R.drawable.btn_star_big_on; break;
            case "moon": icon = android.R.drawable.ic_lock_idle_lock; break;
            case "sun": icon = android.R.drawable.ic_menu_day; break;
            case "heart": icon = android.R.drawable.ic_menu_myplaces; break;
            case "list": icon = android.R.drawable.ic_menu_agenda; break;
            default: break;
        }
        b.setSmallIcon(icon)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel("on".equals(x.get("x_auto_cancel"))
                        || !x.containsKey("x_auto_cancel"))
                .setOngoing("on".equals(x.get("x_ongoing")));
        if ("max".equals(prio)) b.setPriority(Notification.PRIORITY_MAX);
        else if ("high".equals(prio))
            b.setPriority(Notification.PRIORITY_HIGH);
        else if ("low".equals(prio))
            b.setPriority(Notification.PRIORITY_LOW);
        if (!"off".equals(x.get("x_big_text"))
                && !V12Settings.bool(ctx,
                        "v12_notification_conversation_style", false))
            b.setStyle(new Notification.BigTextStyle().bigText(text));
        if (V12Settings.bool(ctx,
                "v12_notification_conversation_style", false)
                && Build.VERSION.SDK_INT >= 24) {
            try {
                b.setStyle(new Notification.MessagingStyle(title)
                        .addMessage(text, System.currentTimeMillis(),
                                (CharSequence) null));
            } catch (Exception ignored) {}
        }
        if (V12Settings.bool(ctx,
                "v12_notification_prevent_grouping", false))
            b.setGroup(null);
        String color = x.getOrDefault("x_color", "").trim();
        if (!color.isEmpty()) {
            try { b.setColor((int) Long.parseLong(
                    color.replace("#", ""), 16)); }
            catch (Exception ignored) {}
        }
        if ("on".equals(x.get("x_vibrate")))
            b.setVibrate(new long[]{0, 200, 100, 200});
        String sound = x.getOrDefault("x_sound", "");
        if ("default".equals(sound))
            b.setSound(android.media.RingtoneManager.getDefaultUri(
                    android.media.RingtoneManager.TYPE_NOTIFICATION));
        else if ("ringtone".equals(sound))
            b.setSound(android.media.RingtoneManager.getDefaultUri(
                    android.media.RingtoneManager.TYPE_RINGTONE));
        else if ("alarm".equals(sound))
            b.setSound(android.media.RingtoneManager.getDefaultUri(
                    android.media.RingtoneManager.TYPE_ALARM));
        else if (!sound.isEmpty() && !"none".equals(sound))
            SettingsExtras.playSound(ctx, sound);
        int timeout = parseIntOr(x.get("x_timeout"), 0);
        if (timeout > 0 && Build.VERSION.SDK_INT >= 26)
            b.setTimeoutAfter(timeout * 1000L);
        String btnLabel = x.getOrDefault("x_button_label", "").trim();
        String btnMacro = x.getOrDefault("x_button_macro", "").trim();
        if (!btnLabel.isEmpty() && !btnMacro.isEmpty()) {
            Macro target = Store.byNameOrId(ctx, btnMacro);
            if (target != null) {
                Intent run = new Intent(ctx, V11.BarReceiver.class);
                run.setAction(V11.ACTION_BAR_RUN);
                run.putExtra("macro_id", target.id);
                int flags = PendingIntent.FLAG_UPDATE_CURRENT
                        | (Build.VERSION.SDK_INT >= 23
                                ? PendingIntent.FLAG_IMMUTABLE : 0);
                b.addAction(0, btnLabel, PendingIntent.getBroadcast(
                        ctx, 12000 + Math.abs(target.id.hashCode() % 1000),
                        run, flags));
            }
        }
        Intent open = new Intent(ctx, MainActivity.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT
                | (Build.VERSION.SDK_INT >= 23
                        ? PendingIntent.FLAG_IMMUTABLE : 0);
        b.setContentIntent(PendingIntent.getActivity(ctx, 0, open, flags));
        nm.notify((int) (System.currentTimeMillis() % 100000) + 300000,
                b.build());
    }

    private static String ttsEngineUsed = "";
    private static void speak(Context ctx, String text) {
        String engine = V12Settings.ttsEngine(ctx).trim();
        if (tts != null && !engine.equals(ttsEngineUsed)) {
            try { tts.shutdown(); } catch (Exception ignored) {}
            tts = null;
        }
        if (tts == null) {
            ttsEngineUsed = engine;
            TextToSpeech.OnInitListener init = status -> {
                if (status == TextToSpeech.SUCCESS) {
                    tts.setLanguage(Locale.getDefault());
                    tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "mdauto");
                }
            };
            tts = engine.isEmpty()
                    ? new TextToSpeech(ctx.getApplicationContext(), init)
                    : new TextToSpeech(ctx.getApplicationContext(), init,
                            engine);
        } else {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "mdauto");
        }
    }

    /** Returns {statusCode, body}. */
    private static String[] http(Context ctx, String method, String url,
                                 Map<String, String> headers, String body) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(15000);
        conn.setRequestMethod(method);
        if (headers != null) for (Map.Entry<String, String> e : headers.entrySet())
            conn.setRequestProperty(e.getKey(), e.getValue());
        if (body != null && !method.equals("GET") && !method.equals("HEAD")) {
            conn.setDoOutput(true);
            try (OutputStream out = conn.getOutputStream()) {
                out.write(body.getBytes(StandardCharsets.UTF_8));
            }
        }
        int code = conn.getResponseCode();
        InputStream stream = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        StringBuilder sb = new StringBuilder();
        if (stream != null) {
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                char[] buf = new char[1024]; int n;
                while ((n = r.read(buf)) > 0 && sb.length() < 20000) sb.append(buf, 0, n);
            }
        }
        return new String[]{String.valueOf(code), sb.toString().trim()};
    }

    /** Runs a command in the embedded Termux environment if the bootstrap is
     *  extracted, otherwise in Android's /system/bin/sh.
     *  Returns {exitCode, output}. */
    public static String[] runShellCapture(Context ctx, String command) throws Exception {
        File files = ctx.getFilesDir();
        File prefix = new File(files, "usr");
        File bash = new File(prefix, "bin/bash");
        ProcessBuilder pb;
        if (bash.exists()) {
            pb = new ProcessBuilder(bash.getAbsolutePath(), "-c", command);
            pb.environment().put("PREFIX", prefix.getAbsolutePath());
            pb.environment().put("HOME", new File(files, "home").getAbsolutePath());
            pb.environment().put("PATH", prefix.getAbsolutePath() + "/bin:/system/bin");
            pb.environment().put("LD_LIBRARY_PATH", prefix.getAbsolutePath() + "/lib");
            pb.environment().put("PYTHONHOME", prefix.getAbsolutePath());
            pb.environment().put("TMPDIR", new File(prefix, "tmp").getAbsolutePath());
            File preload = new File(prefix, "lib/libtermux-exec-ld-preload.so");
            if (preload.exists())
                pb.environment().put("LD_PRELOAD", preload.getAbsolutePath());
        } else {
            pb = new ProcessBuilder("/system/bin/sh", "-c", command);
        }
        pb.redirectErrorStream(true);
        Process proc = pb.start();
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
            String line;
            while ((line = r.readLine()) != null && sb.length() < 20000)
                sb.append(line).append('\n');
        }
        int exit = proc.waitFor();
        return new String[]{String.valueOf(exit), sb.toString().trim()};
    }

    public static String runShell(Context ctx, String command) throws Exception {
        String[] r = runShellCapture(ctx, command);
        return "exit " + r[0] + (r[1].isEmpty() ? "" : ": " + r[1]);
    }

    public static void notify(Context ctx, String title, String text) {
        NotificationManager nm = (NotificationManager)
                ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        boolean headsUp = V6.headsUpEnabled(ctx);
        String channel = headsUp ? "mdauto" : "mdauto_quiet";
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(
                    channel, "MDAuto", headsUp
                            ? NotificationManager.IMPORTANCE_HIGH
                            : NotificationManager.IMPORTANCE_DEFAULT));
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(ctx, channel)
                : new Notification.Builder(ctx);
        b.setSmallIcon(V6.notificationIconRes(ctx))
                .setPriority(headsUp ? Notification.PRIORITY_HIGH
                        : Notification.PRIORITY_DEFAULT)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setAutoCancel(true);
        nm.notify((int) (System.currentTimeMillis() % 100000), b.build());
    }

    /** (Re)schedules alarms for enabled time / interval / sunrise /
     *  sunset trigger items (v12: one alarm per trigger item, so a
     *  macro can carry several timed triggers). AlarmReceiver fires
     *  the macro and calls this again, so interval triggers repeat
     *  every N minutes from their last fire (saving the macro resets
     *  the countdown) and sunrise/sunset triggers roll to the next
     *  day. Action blocks are never scheduled. Previously scheduled
     *  request codes are remembered in prefs and cancelled first, so
     *  removed/edited trigger items cannot leave stale alarms behind.
     *  The intent carries macroId + triggerId + triggerType extras;
     *  receivers should route through fireTriggerItemById so trigger
     *  constraints and AND-group latching are honoured. */
    public static void scheduleAlarms(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        android.content.SharedPreferences prefs =
                ctx.getSharedPreferences("mdauto_alarms", Context.MODE_PRIVATE);
        java.util.Set<String> oldCodes = prefs.getStringSet("codes",
                java.util.Collections.<String>emptySet());
        for (String code : oldCodes) {
            try {
                Intent i = new Intent(ctx, AlarmReceiver.class);
                PendingIntent pi = PendingIntent.getBroadcast(ctx,
                        Integer.parseInt(code), i,
                        PendingIntent.FLAG_UPDATE_CURRENT
                                | PendingIntent.FLAG_IMMUTABLE);
                am.cancel(pi);
            } catch (Exception ignored) {}
        }
        java.util.Set<String> codes = new java.util.HashSet<>();
        for (Macro m : Store.load(ctx)) {
            // Legacy single-alarm code, cancelled for upgrade safety.
            try {
                Intent li = new Intent(ctx, AlarmReceiver.class);
                li.putExtra("macroId", m.id);
                am.cancel(PendingIntent.getBroadcast(ctx, m.id.hashCode(), li,
                        PendingIntent.FLAG_UPDATE_CURRENT
                                | PendingIntent.FLAG_IMMUTABLE));
            } catch (Exception ignored) {}
            if (!m.enabled || "block".equals(m.kind)) continue;
            for (Macro.TriggerItem t : m.allTriggers()) {
                if (t.disabled) continue;
                long at;
                switch (t.type) {
                    case "time":
                        at = nextTime(t.param);
                        break;
                    case "interval": {
                        long every = parseIntervalMs(t.param);
                        at = every > 0
                                ? System.currentTimeMillis() + every : -1;
                        break;
                    }
                    case "sunrise": case "sunset":
                        at = nextSunEvent(ctx, t.type, t.param);
                        break;
                    default:
                        continue;
                }
                if (at < 0) continue;
                int code = (m.id + ":" + t.id).hashCode();
                Intent i = new Intent(ctx, AlarmReceiver.class);
                i.putExtra("macroId", m.id);
                i.putExtra("triggerId", t.id);
                i.putExtra("triggerType", t.type);
                PendingIntent pi = PendingIntent.getBroadcast(ctx, code, i,
                        PendingIntent.FLAG_UPDATE_CURRENT
                                | PendingIntent.FLAG_IMMUTABLE);
                am.cancel(pi);
                boolean exactOk = Build.VERSION.SDK_INT < 31
                        || am.canScheduleExactAlarms();
                try {
                    if (exactOk && Build.VERSION.SDK_INT >= 23)
                        am.setExactAndAllowWhileIdle(
                                AlarmManager.RTC_WAKEUP, at, pi);
                    else if (Build.VERSION.SDK_INT >= 23)
                        am.setAndAllowWhileIdle(
                                AlarmManager.RTC_WAKEUP, at, pi);
                    else
                        am.setExact(AlarmManager.RTC_WAKEUP, at, pi);
                    codes.add(String.valueOf(code));
                } catch (Exception ignored) {}
            }
        }
        prefs.edit().putStringSet("codes", codes).apply();
    }

    /** "15" = 15 minutes; "30s", "15m", "2h" also work. -1 if invalid. */
    static long parseIntervalMs(String param) {
        if (param == null) return -1;
        String t = param.trim().toLowerCase(Locale.US);
        if (t.isEmpty()) return -1;
        long multiplier = 60000L; // minutes by default
        if (t.endsWith("s")) { multiplier = 1000L; t = t.substring(0, t.length() - 1); }
        else if (t.endsWith("m")) { t = t.substring(0, t.length() - 1); }
        else if (t.endsWith("h")) { multiplier = 3600000L; t = t.substring(0, t.length() - 1); }
        try {
            double n = Double.parseDouble(t.trim());
            long ms = (long) (n * multiplier);
            return ms >= 5000 ? ms : -1;
        } catch (Exception e) { return -1; }
    }

    /** Sunrise/sunset triggerParam: "" (last known location),
     *  "offsetMinutes", "lat,lon" or "lat,lon,offsetMinutes".
     *  -1 when no location is known yet (grant location permission and
     *  let MonitorService record a fix, or put lat,lon in the parameter). */
    static long nextSunEvent(Context ctx, Macro m) {
        return nextSunEvent(ctx, m.trigger, m.triggerParam);
    }

    static long nextSunEvent(Context ctx, String triggerType, String paramRaw) {
        try {
            String param = paramRaw == null ? "" : paramRaw.trim();
            double lat, lon;
            int offset = 0;
            // v13: manual sunrise/sunset location setting.
            if ("manual".equals(V12Settings.str(ctx,
                    "v12_sunrise_location_mode", "auto"))) {
                String[] mll = V12Settings.str(ctx,
                        "v12_sunrise_location", "").trim().split(",");
                if (mll.length >= 2) {
                    lat = Double.parseDouble(mll[0].trim());
                    lon = Double.parseDouble(mll[1].trim());
                    if (!param.isEmpty()
                            && !param.contains(","))
                        offset = Integer.parseInt(param);
                    return Extras.Sun.nextEvent(lat, lon,
                            "sunrise".equals(triggerType),
                            System.currentTimeMillis(), offset);
                }
            }
            if (param.isEmpty()) {
                double[] ll = Vars.lastLatLon(ctx);
                if (ll == null) return -1;
                lat = ll[0]; lon = ll[1];
            } else {
                String[] parts = param.split(",");
                if (parts.length == 1) {
                    offset = Integer.parseInt(parts[0].trim());
                    double[] ll = Vars.lastLatLon(ctx);
                    if (ll == null) return -1;
                    lat = ll[0]; lon = ll[1];
                } else {
                    lat = Double.parseDouble(parts[0].trim());
                    lon = Double.parseDouble(parts[1].trim());
                    if (parts.length > 2)
                        offset = Integer.parseInt(parts[2].trim());
                }
            }
            return Extras.Sun.nextEvent(lat, lon,
                    "sunrise".equals(triggerType),
                    System.currentTimeMillis(), offset);
        } catch (Exception e) { return -1; }
    }

    private static long nextTime(String hhmm) {
        try {
            String[] parts = hhmm.trim().split(":");
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, Integer.parseInt(parts[0]));
            cal.set(Calendar.MINUTE, Integer.parseInt(parts[1]));
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            if (cal.getTimeInMillis() <= System.currentTimeMillis())
                cal.add(Calendar.DAY_OF_YEAR, 1);
            return cal.getTimeInMillis();
        } catch (Exception e) { return -1; }
    }

    /** Tiny arithmetic parser: + - * / % ^ parentheses, sqrt/abs/floor/ceil. */
    static class MathParser {
        private final String s;
        private int pos;
        MathParser(String s) { this.s = s == null ? "" : s; }
        double parse() {
            double v = expr();
            skip();
            if (pos < s.length()) throw new IllegalArgumentException(
                    "Bad math expression near: " + s.substring(pos));
            return v;
        }
        private void skip() { while (pos < s.length() && s.charAt(pos) == ' ') pos++; }
        private boolean eat(char c) {
            skip();
            if (pos < s.length() && s.charAt(pos) == c) { pos++; return true; }
            return false;
        }
        private double expr() {
            double v = term();
            while (true) {
                if (eat('+')) v += term();
                else if (eat('-')) v -= term();
                else return v;
            }
        }
        private double term() {
            double v = factor();
            while (true) {
                if (eat('*')) v *= factor();
                else if (eat('/')) v /= factor();
                else if (eat('%')) v %= factor();
                else return v;
            }
        }
        private double factor() {
            double v = unary();
            if (eat('^')) v = Math.pow(v, factor());
            return v;
        }
        private double unary() {
            if (eat('-')) return -unary();
            if (eat('+')) return unary();
            return primary();
        }
        private double primary() {
            skip();
            if (eat('(')) {
                double v = expr();
                if (!eat(')')) throw new IllegalArgumentException("Missing ) in math");
                return v;
            }
            int start = pos;
            while (pos < s.length() && (Character.isLetter(s.charAt(pos)))) pos++;
            if (pos > start) {
                String fn = s.substring(start, pos).toLowerCase(Locale.US);
                if (!eat('(')) throw new IllegalArgumentException("Unknown name: " + fn);
                double arg = expr();
                if (!eat(')')) throw new IllegalArgumentException("Missing ) in math");
                switch (fn) {
                    case "sqrt": return Math.sqrt(arg);
                    case "abs": return Math.abs(arg);
                    case "floor": return Math.floor(arg);
                    case "ceil": return Math.ceil(arg);
                    case "round": return Math.round(arg);
                    default: throw new IllegalArgumentException("Unknown function: " + fn);
                }
            }
            start = pos;
            while (pos < s.length()
                    && (Character.isDigit(s.charAt(pos)) || s.charAt(pos) == '.')) pos++;
            if (pos == start) throw new IllegalArgumentException("Bad math expression: " + s);
            return Double.parseDouble(s.substring(start, pos));
        }
    }
}
