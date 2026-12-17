package com.mdauto;

import android.Manifest;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.location.Location;
import android.location.LocationManager;
import android.media.AudioManager;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.StatFs;
import android.os.SystemClock;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.system.Os;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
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
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import android.os.FileObserver;

/**
 * v6 completeness batch: the last planned/special catalog rows
 * (wait-until, app/notification icon change, terminal shared storage,
 * Wear OS bridge, screenshot-content trigger) plus the remaining
 * importer-placeholder families that can be implemented honestly
 * (cancel/terminate macro, screenshot checks, dialog/log/widget
 * housekeeping, confirm flow, macro import/export actions, heads-up
 * control, HTTP-server/webhook response, extended AI media modes,
 * JSON output, notification restore, location rate, notification
 * sound, share location, volume popup/increment, and the day / timer /
 * stopwatch / file-opened / floating-text / priority-mode / shortcut
 * triggers and auto-sync / notification-volume / speakerphone /
 * floating-overlay constraints).
 *
 * Original MDAuto code; patterns only, no copied code/assets/text.
 * See V6-ENGINE-NOTES.md for access needs and honest limits (notably:
 * no Play-services Wearable Data Layer is bundled, so Wear is an
 * intent/message bridge a companion app can speak; the three
 * infeasible catalog rows - power button, home long-press, dial code -
 * stay unimplemented because modern Android does not deliver them to
 * normal apps).
 */
public final class V6 {
    private V6() {}
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final String PREFS = "v6";

    static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ================= IDs =================
    public static final String[] TRIGGER_IDS = {
        "screenshot_content","day_trigger","timer_elapsed",
        "stopwatch_elapsed","file_opened","floating_text_clicked",
        "floating_text_shown_hidden","priority_mode_changed",
        "shortcut_tapped","icon_shortcut_tapped",
        "terminal_storage_changed","wear_message_received"};

    public static final String[] ACTION_IDS = {
        "wait_until","set_app_icon","set_notification_icon",
        "terminal_storage_setup","wear_bridge_send",
        "cancel_active_macro","terminate_running",
        "check_image_screen","check_pixel_color","check_text_screenshot",
        "clear_dialog","clear_log","configure_widget_button",
        "confirm_next","if_confirmed","else_if_confirmed",
        "export_macros","import_macros","heads_up_notifications",
        "http_response","ai_extended","json_output","log_action",
        "open_log","restore_notifications","set_location_update_rate",
        "set_notification_sound","share_location","show_volume_popup",
        "volume_increment"};

    public static final String[] CONSTRAINT_IDS = {
        "auto_sync_on","notification_volume","speakerphone_on",
        "shared_storage_ready","wear_bridge_connected",
        "floating_text_showing","floating_button_showing"};

    static boolean isV6Action(String t) {
        for (String a : ACTION_IDS) if (a.equals(t)) return true;
        return false;
    }
    static boolean isV6Constraint(String t) {
        for (String a : CONSTRAINT_IDS) if (a.equals(t)) return true;
        return false;
    }
    static boolean isV6Trigger(String t) {
        for (String a : TRIGGER_IDS) if (a.equals(t)) return true;
        return false;
    }

    // ================= Labels (en + fa), hints, picker categories =================
    // kind: 0 trigger, 1 action, 2 constraint. Category keys match the
    // existing picker groups (cat_* string resources) for the UI layer.
    private static final Map<String,String[]> META = new HashMap<>();
    private static void T(String id,String en,String fa,String cat,String hint){
        META.put("0:"+id,new String[]{en,fa,cat,hint,""}); }
    private static void A(String id,String en,String fa,String cat,String h1,String h2){
        META.put("1:"+id,new String[]{en,fa,cat,h1,h2}); }
    private static void C(String id,String en,String fa,String cat,String hint){
        META.put("2:"+id,new String[]{en,fa,cat,hint,""}); }
    static {
        T("screenshot_content","Screenshot content appears","ظهور متن در اسکرین‌شات","screen_ui","Text contains, optional |intervalSec|cooldownSec (min 15s; needs watcher accessibility + tesseract in terminal; prefix re: for regex)");
        T("day_trigger","Day / date reached","رسیدن روز یا تاریخ","manual_time","Days e.g. Mon,Tue or day-of-month 1,15 or daily; optional |HH:MM (default 00:00), optional |catchup");
        T("timer_elapsed","Timer elapsed","پایان تایمر","manual_time","Duration e.g. 90, 90s, 5m, 1h; optional |repeat (armed when the macro is enabled/saved)");
        T("stopwatch_elapsed","Stopwatch reaches time","رسیدن کرنومتر به زمان","manual_time","Seconds, e.g. 60 (uses the stopwatch action's stopwatch)");
        T("file_opened","File opened","باز شدن فایل","system","Path (relative = Download/MDAuto); only paths MDAuto can watch");
        T("floating_text_clicked","Floating text tapped","لمس متن شناور","screen_ui","Optional: floating text contains (needs overlay permission)");
        T("floating_text_shown_hidden","Floating text shown/hidden","نمایش/پنهان شدن متن شناور","screen_ui","shown, hidden, or empty for either");
        T("priority_mode_changed","Priority / DND mode changed","تغییر حالت اولویت/مزاحم نشوید","device_battery","on, off, priority, silence, alarms, or empty for any change");
        T("shortcut_tapped","Launcher shortcut tapped","لمس میانبر لانچر","system","Optional: macro name or shortcut id contains");
        T("icon_shortcut_tapped","App-icon long-press shortcut","میانبر فشار طولانی آیکون برنامه","system","Optional: shortcut id contains (run, terminal)");
        T("terminal_storage_changed","Terminal shared storage changed","تغییر حافظه مشترک ترمینال","terminal_code","ready, not_ready, or empty for either");
        T("wear_message_received","Wear OS message received","دریافت پیام ساعت","connectivity","Optional: path|data-contains (companion bridge intent)");

        A("wait_until","Wait until condition/trigger","صبر تا شرط یا تریگر","variables_logic","Condition (name|op|value or constraintId:param) or trigger:triggerId[:contains]","Optional: timeoutSec|pollMs|variable (default 60|1000|wait_result; timeout 0 = wait for trigger only up to 1h)");
        A("set_app_icon","Change app icon","تغییر آیکون برنامه","display_sound","default, bolt, dark, light, star, heart, terminal, or list","Optional: variable for current/list result");
        A("set_notification_icon","Change notification icon","تغییر آیکون اعلان","display_sound","default, bolt, bell, star, moon, sun, heart, or list","Optional: variable for current/list result");
        A("terminal_storage_setup","Terminal shared-storage setup","راه‌اندازی حافظه مشترک ترمینال","terminal_code","setup, request (permission), all_files (settings), status, or remove (symlinks only)","Optional: variable for status");
        A("wear_bridge_send","Send Wear OS bridge message","ارسال پیام پل ساعت","connectivity","path|data, e.g. /mdauto/notify|Hello watch; or token:secret to set the incoming-token check","Optional: companion package (explicit broadcast)");
        A("cancel_active_macro","Cancel running macro","لغو ماکروی در حال اجرا","macro_control","Macro name/id; empty = this macro","");
        A("terminate_running","Terminate running macros","پایان دادن به ماکروهای در حال اجرا","macro_control","Macro name/id; empty = all other running macros","");
        A("check_image_screen","Check image on screen","بررسی تصویر روی صفحه","screen_ui","Template image path (relative = Download/MDAuto; needs watcher accessibility)","Optional: thresholdPercent|variable (default 85|image_on_screen)");
        A("check_pixel_color","Check pixel colour","بررسی رنگ پیکسل","screen_ui","x,y in pixels or percent, e.g. 50%,50% (needs watcher accessibility)","Optional: #RRGGBB|tolerance|variable (default tolerance 24, var pixel_match; {pixel_color} set)");
        A("check_text_screenshot","Check text in screenshot","بررسی متن در اسکرین‌شات","screen_ui","Text contains, or re:regex (needs watcher accessibility + tesseract)","Optional: variable for true/false (default text_in_screenshot)");
        A("clear_dialog","Clear dialogs/overlays","پاک کردن گفتگوها و لایه‌ها","screen_ui","Optional: dialog, scene, drawer, floating, or empty for all","");
        A("clear_log","Clear run log","پاک کردن گزارش اجرا","macro_control","No parameter needed","");
        A("configure_widget_button","Configure widget button","پیکربندی دکمه ویجت","system","Macro name/id the widget button runs","Optional: widget id (empty = all widgets)");
        A("confirm_next","Confirm, else skip next","تأیید، وگرنه رد کردن بعدی","variables_logic","Confirmation message","Optional: variable for ok/cancel (default confirm_result)");
        A("if_confirmed","If confirmed (start block)","اگر تأیید شد (شروع بلوک)","variables_logic","Confirmation message; actions until Else/End If run only when confirmed","Optional: variable for ok/cancel");
        A("else_if_confirmed","Else if confirmed","وگرنه اگر تأیید شد","variables_logic","Confirmation message (only asked if no earlier branch ran)","Optional: variable for ok/cancel");
        A("export_macros","Export macros to file","برون‌ریزی ماکروها به فایل","files_data","File path (relative = Download/MDAuto)","Optional: variable for result");
        A("import_macros","Import macros from file","درون‌ریزی ماکروها از فایل","files_data","File path (relative = Download/MDAuto; MDAuto or foreign macro JSON)","Optional: variable for import summary");
        A("heads_up_notifications","Heads-up notifications on/off","اعلان‌های شناور روشن/خاموش","display_sound","on, off, or toggle (applies to MDAuto macro notifications)","");
        A("http_response","HTTP server / webhook response","پاسخ سرور HTTP / وب‌هوک","connectivity","Response text/JSON for the pending webhook/HTTP request","Optional: HTTP status code, e.g. 200");
        A("ai_extended","AI media (image/transcribe/...)","رسانه هوش مصنوعی","apps_web","mode|endpoint|model|apiKey-or-{var}  mode: describe_image, generate_image, transcribe, summarise_macros","Input: image/audio path, prompt, or empty; optional |variable or last line var=name");
        A("json_output","Build JSON output","ساخت خروجی JSON","files_data","key=value lines (numbers/true/false/{...}/[...] typed; {var} works), or a JSON object to re-emit","Optional: variable, or variable|file path");
        A("log_action","Write to run log","نوشتن در گزارش اجرا","macro_control","Log text ({var} works)","Optional: level/tag prefix");
        A("open_log","Open run log","باز کردن گزارش اجرا","macro_control","No parameter needed","");
        A("restore_notifications","Restore dismissed notifications","بازیابی اعلان‌های حذف‌شده","apps_notifications","Optional: package or text contains (re-posts from MDAuto's snapshot; needs Notification access for snapshots)","");
        A("set_location_update_rate","Set location update rate","تنظیم نرخ به‌روزرسانی مکان","location_calendar","Seconds between location updates, e.g. 30; optional |metres","");
        A("set_notification_sound","Set notification sound","تنظیم صدای اعلان","display_sound","content URI, file path, sound name contains, or empty for default (needs Modify system settings)","");
        A("share_location","Share location","اشتراک‌گذاری مکان","location_calendar","Optional: text before the maps link","Optional: app package to share with directly");
        A("show_volume_popup","Show volume popup","نمایش پنجره صدا","display_sound","Optional stream: media, ring, alarm, notification, call, system","");
        A("volume_increment","Volume up/down","افزایش/کاهش صدا","display_sound","up or down; optional stream|up, e.g. notification|up","Optional: steps (default 1); add |show for popup");

        C("auto_sync_on","Auto-sync on","همگام‌سازی خودکار روشن","system","Optional: off");
        C("notification_volume","Notification volume compares","مقایسه صدای اعلان","display_sound","Percent 0-100 (at least), or op|percent e.g. >=|50");
        C("speakerphone_on","Speakerphone on","بلندگو روشن","phone_messages","Optional: off");
        C("shared_storage_ready","Terminal shared storage ready","حافظه مشترک ترمینال آماده","terminal_code","Optional: off");
        C("wear_bridge_connected","Wear bridge connected","پل ساعت متصل","connectivity","Optional: heartbeat freshness minutes (default 10), or companion package name");
        C("floating_text_showing","Floating text showing","متن شناور نمایش داده می‌شود","screen_ui","Optional: off");
        C("floating_button_showing","Floating button showing","دکمه شناور نمایش داده می‌شود","screen_ui","Optional: off");
    }
    public static String label(int kind, String id) {
        String[] m = META.get(kind + ":" + id); return m == null ? null : m[0];
    }
    public static String labelFa(int kind, String id) {
        String[] m = META.get(kind + ":" + id); return m == null ? null : m[1];
    }
    /** Picker category key (matches existing cat_* groups), or null. */
    public static String category(int kind, String id) {
        String[] m = META.get(kind + ":" + id); return m == null ? null : m[2];
    }
    public static String hint(int kind, String id) {
        String[] m = META.get(kind + ":" + id); return m == null ? null : m[3];
    }
    public static String[] actionHints(String id) {
        String[] m = META.get("1:" + id);
        return m == null ? null : new String[]{m[3], m[4]};
    }

    // ================= Small helpers =================
    static boolean isOn(String p) { return V5.isOn(p); }
    static boolean isOff(String p) { return V5.isOff(p); }
    static long parseLong(String s, long fb) { return V5.parseLong(s, fb); }
    static double parseDouble(String s, double fb) { return V5.parseDouble(s, fb); }
    static String trunc(String s, int max) { return V5.trunc(s, max); }
    static boolean hasPerm(Context ctx, String perm) { return V5.hasPerm(ctx, perm); }

    private static Map<String,String> vars(String... kv) {
        Map<String,String> v = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) v.put(kv[i], kv[i + 1]);
        return v;
    }
    private static void fire(Context ctx, String trigger, String event,
                             Map<String,String> vars) {
        Engine.fireText(ctx, trigger, event, vars);
    }
    /** {macro, triggerItem} pairs for one type (v12 multi-trigger). */
    private static java.util.List<Object[]> triggerItems(
            java.util.List<Macro> macros, String type) {
        java.util.List<Object[]> out = new ArrayList<>();
        for (Macro m : macros) {
            if (!m.enabled || "block".equals(m.kind)) continue;
            for (Macro.TriggerItem t : m.allTriggers())
                if (!t.disabled && t.type.equals(type))
                    out.add(new Object[]{m, t});
        }
        return out;
    }
    private static String tp(Macro.TriggerItem t) {
        return V12Config.stripExtras(t.param);
    }
    static String startActivity(Context ctx, Intent i, String ok) {
        return V5.startActivity(ctx, i, ok);
    }

    /** Duration spec: bare number = seconds; suffix s/m/h/d. -1 if bad. */
    static long parseDurationSec(String s) {
        if (s == null) return -1;
        String t = s.trim().toLowerCase(Locale.US);
        if (t.isEmpty()) return -1;
        double mult = 1;
        if (t.endsWith("ms")) { mult = 0.001; t = t.substring(0, t.length() - 2); }
        else if (t.endsWith("s")) t = t.substring(0, t.length() - 1);
        else if (t.endsWith("m")) { mult = 60; t = t.substring(0, t.length() - 1); }
        else if (t.endsWith("h")) { mult = 3600; t = t.substring(0, t.length() - 1); }
        else if (t.endsWith("d")) { mult = 86400; t = t.substring(0, t.length() - 1); }
        double v = parseDouble(t.trim(), -1);
        return v < 0 ? -1 : Math.round(v * mult);
    }

    // ================= Running-macro registry / cancellation =================
    // Engine.runMacroSync registers every (nested) macro run here so the
    // cancel/terminate actions can flag + interrupt it. execRange checks
    // isCancelled between actions; long waits (wait_until) poll it too.
    private static final Map<String,Set<Thread>> runningThreads =
            new ConcurrentHashMap<>();
    private static final Set<String> cancelledKeys =
            Collections.newSetFromMap(new ConcurrentHashMap<String,Boolean>());

    static void noteRunning(Macro m) {
        for (String key : new String[]{m.id, m.name}) {
            Set<Thread> s = runningThreads.get(key);
            if (s == null) {
                s = Collections.newSetFromMap(
                        new ConcurrentHashMap<Thread,Boolean>());
                runningThreads.put(key, s);
            }
            s.add(Thread.currentThread());
        }
    }
    static void noteFinished(Macro m) {
        for (String key : new String[]{m.id, m.name}) {
            Set<Thread> s = runningThreads.get(key);
            if (s != null) {
                s.remove(Thread.currentThread());
                if (s.isEmpty()) {
                    runningThreads.remove(key);
                    cancelledKeys.remove(key);
                }
            }
        }
    }
    static boolean isRunning(Macro m) {
        Set<Thread> s = runningThreads.get(m.id);
        return s != null && !s.isEmpty();
    }
    static boolean isCancelled(Macro m) {
        return cancelledKeys.contains(m.id) || cancelledKeys.contains(m.name);
    }
    /** Flag + interrupt a running macro by id/name. False if not running
     *  (a stale flag is never left behind to poison the next run). */
    static boolean cancelMacro(String key) {
        Set<Thread> s = runningThreads.get(key);
        if (s == null || s.isEmpty()) return false;
        cancelledKeys.add(key);
        for (Thread t : s) if (t != Thread.currentThread()) t.interrupt();
        return true;
    }
    private static String cancelAction(Context ctx, Macro self, String target,
                                       boolean allOthers) {
        String t = target == null ? "" : target.trim();
        if (t.isEmpty() && !allOthers) {
            // Cancel this macro: flag it; execRange stops after this action.
            cancelledKeys.add(self.id);
            return "This macro will stop after the current action";
        }
        if (t.isEmpty()) {
            int n = 0;
            for (String key : new ArrayList<>(runningThreads.keySet())) {
                if (key.equals(self.id) || key.equals(self.name)) continue;
                if (cancelMacro(key)) n++;
            }
            return n == 0 ? "No other macros are running"
                    : "Termination requested for " + n + " running macro(s)";
        }
        Macro targetMacro = Store.byNameOrId(ctx, t);
        String key = targetMacro != null ? targetMacro.id : t;
        if (key.equals(self.id)) {
            cancelledKeys.add(self.id);
            return "This macro will stop after the current action";
        }
        boolean ok = cancelMacro(key)
                || (targetMacro != null && cancelMacro(targetMacro.name));
        return ok ? "Cancellation requested: " + t
                : "Macro is not running: " + t;
    }

    // ================= Trigger event bus (wait_until trigger:...) =================
    private static class Waiter {
        final String trigger, contains;
        final CountDownLatch latch = new CountDownLatch(1);
        volatile String event = "";
        Waiter(String trigger, String contains) {
            this.trigger = trigger; this.contains = contains;
        }
    }
    private static final List<Waiter> waiters =
            Collections.synchronizedList(new ArrayList<Waiter>());

    /** Called by Engine.fire/fireText for every trigger event, before
     *  macro dispatch, so wait_until can wait for a trigger to occur. */
    static void onTriggerEvent(String trigger, String eventText) {
        if (waiters.isEmpty()) return;
        String ev = eventText == null ? "" : eventText;
        synchronized (waiters) {
            for (Waiter w : waiters) {
                if (!w.trigger.equals(trigger)) continue;
                if (!w.contains.isEmpty() && !ev.toLowerCase(Locale.US)
                        .contains(w.contains.toLowerCase(Locale.US))) continue;
                w.event = ev;
                w.latch.countDown();
            }
        }
    }

    // ================= HTTP response (webhook / HTTP server) =================
    // Extras.WebhookServer registers a pending request when the matched
    // macro contains an http_response action, then waits (bounded) for
    // that action to supply status + body. Without the action the old
    // immediate {"ok":true} reply is unchanged.
    public static class PendingHttp {
        public final CountDownLatch latch = new CountDownLatch(1);
        public volatile int status = 200;
        public volatile String body = "";
    }
    private static final java.util.Queue<PendingHttp> pendingHttp =
            new java.util.concurrent.ConcurrentLinkedQueue<>();
    public static PendingHttp beginHttpResponse() {
        PendingHttp p = new PendingHttp();
        pendingHttp.add(p);
        return p;
    }
    public static void endHttpResponse(PendingHttp p) { pendingHttp.remove(p); }
    private static String httpResponse(String body, String statusSpec) {
        PendingHttp p = pendingHttp.poll();
        int status = (int) parseLong(statusSpec, 200);
        if (status < 100 || status > 599) status = 200;
        if (p == null) {
            // No request is waiting (macro run manually, or the request
            // already timed out): keep the body for inspection.
            return "No pending HTTP request; response stored nowhere "
                    + "(run this from a webhook/HTTP-server macro)";
        }
        p.status = status;
        p.body = body == null ? "" : body;
        p.latch.countDown();
        return "HTTP response sent: " + status + " ("
                + p.body.length() + " chars)";
    }

    // ================= Confirm flow (confirm_next / if_confirmed) =================
    static boolean confirm(Context ctx, Macro m, Macro.ActionItem a,
                           Map<String,String> vars) {
        String message = Vars.substitute(ctx, a.param, vars);
        if (message.trim().isEmpty()) message = "Continue?";
        String var = Vars.substitute(ctx, a.param2, vars).trim();
        if (var.isEmpty()) var = "confirm_result";
        String answer = HelperActivities.DialogActivity.showAndWait(
                ctx, m.name, message);
        Vars.set(ctx, var, answer);
        if (vars != null) vars.put(var, answer);
        return "ok".equals(answer);
    }

    // ================= Wait until =================
    private static String waitUntil(Context ctx, Macro m, String spec,
                                    String options, Map<String,String> vars)
            throws Exception {
        String[] opt = options.split("\\|", -1);
        long timeoutSec = opt.length > 0 ? parseLong(opt[0], 60) : 60;
        long pollMs = opt.length > 1 ? parseLong(opt[1], 1000)
                : V11.actionPollMs(ctx);
        String var = opt.length > 2 && !opt[2].trim().isEmpty()
                ? opt[2].trim() : "wait_result";
        if (timeoutSec < 0) timeoutSec = 0;
        if (timeoutSec > 3600) timeoutSec = 3600; // runaway guard
        pollMs = Math.max(250, Math.min(60000, pollMs));
        String s = spec.trim();
        long deadline = SystemClock.elapsedRealtime()
                + (timeoutSec == 0 ? 3600 : timeoutSec) * 1000L;
        boolean ok = false;
        String detail = "";
        if (s.toLowerCase(Locale.US).startsWith("trigger:")) {
            String rest = s.substring(8).trim();
            String trigger = rest, contains = "";
            int colon = rest.indexOf(':');
            if (colon > 0) {
                trigger = rest.substring(0, colon).trim();
                contains = rest.substring(colon + 1).trim();
            }
            Waiter w = new Waiter(trigger, contains);
            waiters.add(w);
            try {
                while (SystemClock.elapsedRealtime() < deadline) {
                    if (isCancelled(m)) { detail = "cancelled"; break; }
                    long remain = deadline - SystemClock.elapsedRealtime();
                    if (w.latch.await(Math.min(remain, 1000),
                            TimeUnit.MILLISECONDS)) {
                        ok = true;
                        detail = "trigger " + trigger + " fired"
                                + (w.event.isEmpty() ? "" : ": " + trunc(w.event, 120));
                        Vars.set(ctx, "wait_event", w.event);
                        if (vars != null) vars.put("wait_event", w.event);
                        break;
                    }
                }
            } catch (InterruptedException e) {
                detail = isCancelled(m) ? "cancelled" : "interrupted";
            } finally {
                waiters.remove(w);
            }
            if (!ok && detail.isEmpty()) detail = "timeout after "
                    + (timeoutSec == 0 ? 3600 : timeoutSec) + "s";
        } else {
            // Condition polling: Engine.evalCondition accepts
            // name|op|value and constraintId:param forms. The raw spec is
            // re-substituted each poll so {var} changes are seen; a spec
            // without {..} is evaluated as-is.
            while (true) {
                if (isCancelled(m)) { detail = "cancelled"; break; }
                String current = Vars.substitute(ctx, s, vars);
                boolean now;
                try { now = Engine.evalCondition(ctx, current, vars); }
                catch (Exception e) { now = false; }
                if (now) { ok = true; detail = "condition met: " + trunc(s, 120); break; }
                long remain = deadline - SystemClock.elapsedRealtime();
                if (remain <= 0) {
                    detail = "timeout after " + timeoutSec + "s: " + trunc(s, 120);
                    break;
                }
                try { Thread.sleep(Math.min(pollMs, remain)); }
                catch (InterruptedException e) {
                    detail = isCancelled(m) ? "cancelled" : "interrupted";
                    break;
                }
            }
        }
        Vars.set(ctx, var, String.valueOf(ok));
        if (vars != null) vars.put(var, String.valueOf(ok));
        return "Wait until " + (ok ? "succeeded" : "did not succeed")
                + " (" + detail + "); {" + var + "}=" + ok;
    }

    // ================= App icon / notification icon / heads-up =================
    // Launcher icon switching uses activity-alias variants declared in
    // the manifest (IconDefault enabled; the rest disabled). MainActivity
    // itself stays enabled and is not the launcher entry, so explicit
    // intents (notifications, pinned shortcuts) keep working whichever
    // alias is showing. Enabling the new alias before disabling the old
    // ones avoids a window with no launcher entry.
    private static final String[][] APP_ICONS = {
        {"default", "IconDefault"}, {"bolt", "IconBolt"},
        {"dark", "IconDark"}, {"light", "IconLight"},
        {"star", "IconStar"}, {"heart", "IconHeart"},
        {"terminal", "IconTerminal"}};

    static String currentAppIcon(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        for (String[] icon : APP_ICONS) {
            int state = pm.getComponentEnabledSetting(new ComponentName(
                    ctx.getPackageName(),
                    ctx.getPackageName() + "." + icon[1]));
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    || (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                        && icon[0].equals("default")))
                return icon[0];
        }
        return "default";
    }
    private static String setAppIcon(Context ctx, String name, String var) {
        String want = name.trim().toLowerCase(Locale.US);
        if (want.isEmpty() || want.equals("list") || want.equals("current")) {
            StringBuilder sb = new StringBuilder();
            for (String[] icon : APP_ICONS) {
                if (sb.length() > 0) sb.append(',');
                sb.append(icon[0]);
            }
            String cur = currentAppIcon(ctx);
            if (!var.isEmpty()) Vars.set(ctx, var,
                    want.equals("list") ? sb.toString() : cur);
            return "App icon: " + cur + " (available: " + sb + ")";
        }
        String alias = null;
        for (String[] icon : APP_ICONS)
            if (icon[0].equals(want)) alias = icon[1];
        if (alias == null)
            return "Unknown app icon '" + want
                    + "' (default, bolt, dark, light, star, heart, terminal)";
        PackageManager pm = ctx.getPackageManager();
        pm.setComponentEnabledSetting(new ComponentName(ctx.getPackageName(),
                        ctx.getPackageName() + "." + alias),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP);
        for (String[] icon : APP_ICONS) {
            if (icon[1].equals(alias)) continue;
            pm.setComponentEnabledSetting(new ComponentName(
                            ctx.getPackageName(),
                            ctx.getPackageName() + "." + icon[1]),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP);
        }
        prefs(ctx).edit().putString("app_icon", want).apply();
        if (!var.isEmpty()) Vars.set(ctx, var, want);
        return "App icon set to " + want
                + " (launcher may take a moment to refresh; existing "
                + "home-screen shortcuts keep their old icon)";
    }

    /** Small-icon resource for MDAuto notifications (macro, persistent,
     *  monitor). Read by Engine.notify / MonitorService / V5. */
    public static int notificationIconRes(Context ctx) {
        String name = prefs(ctx).getString("notification_icon", "default");
        switch (name == null ? "default" : name) {
            case "bolt": return R.drawable.ic_trigger_bolt;
            case "bell": return R.drawable.ic_bell;
            case "star": return R.drawable.ic_star;
            case "moon": return R.drawable.ic_moon;
            case "sun": return R.drawable.ic_sun;
            case "heart": return R.drawable.ic_heart;
            default: return android.R.drawable.ic_dialog_info;
        }
    }
    private static String setNotificationIcon(Context ctx, String name,
                                              String var) {
        String want = name.trim().toLowerCase(Locale.US);
        String available = "default,bolt,bell,star,moon,sun,heart";
        if (want.isEmpty() || want.equals("list") || want.equals("current")) {
            String cur = prefs(ctx).getString("notification_icon", "default");
            if (!var.isEmpty()) Vars.set(ctx, var,
                    want.equals("list") ? available : cur);
            return "Notification icon: " + cur + " (available: " + available + ")";
        }
        if (!("," + available + ",").contains("," + want + ","))
            return "Unknown notification icon '" + want
                    + "' (" + available + ")";
        prefs(ctx).edit().putString("notification_icon", want).apply();
        if (!var.isEmpty()) Vars.set(ctx, var, want);
        return "Notification icon set to " + want
                + " (applies to new macro/persistent notifications; the "
                + "monitor notification updates on next monitor start)";
    }

    public static boolean headsUpEnabled(Context ctx) {
        return prefs(ctx).getBoolean("heads_up", true);
    }
    private static String setHeadsUp(Context ctx, String spec) {
        String s = spec.trim().toLowerCase(Locale.US);
        boolean on = s.equals("toggle") ? !headsUpEnabled(ctx) : isOn(s);
        prefs(ctx).edit().putBoolean("heads_up", on).apply();
        return "Heads-up notifications " + (on ? "on" : "off")
                + " for MDAuto macro notifications";
    }

    // ================= Terminal shared storage =================
    // termux-setup-storage equivalent for the embedded terminal: the
    // terminal home is files/home, so ~/storage/* symlinks point at the
    // shared-storage folders. Read/write access itself still depends on
    // the storage permission (legacy storage on this targetSdk, or
    // all-files access where the user grants it in Settings).
    private static File terminalHome(Context ctx) {
        return new File(ctx.getFilesDir(), "home");
    }
    private static String[][] storageLinks() {
        File shared = Environment.getExternalStorageDirectory();
        return new String[][]{
            {"shared", shared.getAbsolutePath()},
            {"downloads", new File(shared, "Download").getAbsolutePath()},
            {"dcim", new File(shared, "DCIM").getAbsolutePath()},
            {"pictures", new File(shared, "Pictures").getAbsolutePath()},
            {"music", new File(shared, "Music").getAbsolutePath()},
            {"movies", new File(shared, "Movies").getAbsolutePath()},
            {"documents", new File(shared, "Documents").getAbsolutePath()},
            {"mdauto", new File(shared, "Download/MDAuto").getAbsolutePath()}};
    }
    static boolean storagePermissionGranted(Context ctx) {
        if (Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager())
            return true;
        return hasPerm(ctx, Manifest.permission.READ_EXTERNAL_STORAGE)
                || hasPerm(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE);
    }
    private static volatile long storageReadyCheckedAt;
    private static volatile boolean storageReadyCached;
    /** Ready = symlinks in place and shared Download/MDAuto writable.
     *  Probe result cached 10s (poll/constraint callers are frequent). */
    static boolean sharedStorageReady(Context ctx) {
        long nowMs = SystemClock.elapsedRealtime();
        if (nowMs - storageReadyCheckedAt < 10000)
            return storageReadyCached;
        boolean ready = sharedStorageReadyUncached(ctx);
        storageReadyCheckedAt = nowMs;
        storageReadyCached = ready;
        return ready;
    }
    private static boolean sharedStorageReadyUncached(Context ctx) {
        File storage = new File(terminalHome(ctx), "storage");
        if (!new File(storage, "shared").exists()
                && !isSymlink(new File(storage, "shared"))) return false;
        File probeDir = Engine.downloadDir(ctx);
        File probe = new File(probeDir, ".mdauto_probe");
        try (FileOutputStream out = new FileOutputStream(probe)) {
            out.write(1);
        } catch (Exception e) {
            return false;
        }
        probe.delete();
        return true;
    }
    private static boolean isSymlink(File f) {
        try {
            return !f.getAbsolutePath().equals(f.getCanonicalPath());
        } catch (Exception e) { return false; }
    }
    private static String storageStatus(Context ctx) {
        StringBuilder sb = new StringBuilder();
        sb.append("permission=").append(storagePermissionGranted(ctx)
                ? "granted" : "not granted");
        if (Build.VERSION.SDK_INT >= 30)
            sb.append(", all-files=").append(
                    Environment.isExternalStorageManager());
        File storage = new File(terminalHome(ctx), "storage");
        int links = 0;
        for (String[] link : storageLinks())
            if (isSymlink(new File(storage, link[0]))) links++;
        sb.append(", symlinks=").append(links).append('/')
          .append(storageLinks().length);
        sb.append(", ready=").append(sharedStorageReady(ctx));
        sb.append(", home=").append(terminalHome(ctx).getAbsolutePath());
        return sb.toString();
    }
    private static String setupStorage(Context ctx, String mode, String var) {
        String m = mode.trim().toLowerCase(Locale.US);
        if (m.equals("status") || m.equals("check")) {
            String status = storageStatus(ctx);
            if (!var.isEmpty()) Vars.set(ctx, var, status);
            return "Terminal shared storage: " + status;
        }
        if (m.equals("request") || m.equals("permission")) {
            Intent i = new Intent(ctx, StoragePermissionActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            return startActivity(ctx, i,
                    "Storage permission requested (then run setup again)");
        }
        if (m.equals("all_files") || m.equals("all-files")) {
            if (Build.VERSION.SDK_INT < 30)
                return "All-files access needs Android 11+; use request";
            Intent i = new Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + ctx.getPackageName()));
            String r = startActivity(ctx, i,
                    "All-files access settings opened for MDAuto");
            if (r.startsWith("Could not"))
                r = startActivity(ctx, new Intent(
                        Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
                        "All-files access settings opened");
            return r;
        }
        File storage = new File(terminalHome(ctx), "storage");
        if (m.equals("remove") || m.equals("off")) {
            int removed = 0;
            for (String[] link : storageLinks()) {
                File f = new File(storage, link[0]);
                if (isSymlink(f) && f.delete()) removed++;
            }
            checkStorageTransition(ctx);
            return "Removed " + removed + " storage symlinks "
                    + "(real folders/files untouched)";
        }
        // setup (default): create ~/storage symlinks, never replacing a
        // real file/folder the user put there.
        terminalHome(ctx).mkdirs();
        storage.mkdirs();
        Engine.downloadDir(ctx);
        StringBuilder report = new StringBuilder();
        int made = 0;
        for (String[] link : storageLinks()) {
            File target = new File(link[1]);
            File dest = new File(storage, link[0]);
            try {
                if (isSymlink(dest)) {
                    if (dest.getCanonicalPath().equals(
                            target.getCanonicalPath())) { made++; continue; }
                    dest.delete();
                } else if (dest.exists()) {
                    report.append(link[0]).append(" exists (kept); ");
                    continue;
                }
                target.mkdirs();
                Os.symlink(target.getAbsolutePath(), dest.getAbsolutePath());
                made++;
            } catch (Exception e) {
                report.append(link[0]).append(": ")
                      .append(e.getMessage()).append("; ");
            }
        }
        String status = storageStatus(ctx);
        if (!var.isEmpty()) Vars.set(ctx, var, status);
        checkStorageTransition(ctx);
        return "Terminal storage links: " + made + "/"
                + storageLinks().length + " in ~/storage"
                + (report.length() > 0 ? " (" + report + ")" : "")
                + "; " + status
                + (storagePermissionGranted(ctx) ? ""
                   : " - grant storage permission (request) or all-files "
                     + "access for full shared-storage read/write");
    }

    /** Permission-request activity for terminal_storage_setup request. */
    public static class StoragePermissionActivity extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            if (Build.VERSION.SDK_INT >= 23) {
                java.util.List<String> perms = new ArrayList<>();
                perms.add(Manifest.permission.READ_EXTERNAL_STORAGE);
                if (Build.VERSION.SDK_INT <= 28)
                    perms.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
                if (Build.VERSION.SDK_INT >= 33) {
                    perms.add("android.permission.READ_MEDIA_IMAGES");
                    perms.add("android.permission.READ_MEDIA_VIDEO");
                    perms.add("android.permission.READ_MEDIA_AUDIO");
                }
                requestPermissions(perms.toArray(new String[0]), 61);
            } else finish();
        }
        @Override public void onRequestPermissionsResult(int requestCode,
                String[] permissions, int[] grantResults) {
            super.onRequestPermissionsResult(requestCode, permissions,
                    grantResults);
            boolean granted = false;
            for (int r : grantResults)
                if (r == PackageManager.PERMISSION_GRANTED) granted = true;
            Toast.makeText(this, granted
                    ? "MDAuto storage permission granted"
                    : "MDAuto storage permission not granted",
                    Toast.LENGTH_LONG).show();
            // Create the symlinks now that access may exist.
            new Thread(() -> setupStorage(this, "setup", "")).start();
            finish();
        }
    }

    // ================= Screenshot capture / checks / OCR trigger =================
    /** Accessibility screenshot to a cache PNG. Returns error or null. */
    private static String captureScreenshot(Context ctx, File out) {
        V5.WatcherAccessibilityService w =
                V5.WatcherAccessibilityService.get();
        if (w == null) return V5.needWatcher();
        if (Build.VERSION.SDK_INT < 30)
            return "Accessibility screenshot needs Android 11+";
        String r = w.screenshotTo(out);
        return r.startsWith("OK") ? null : r;
    }
    private static Bitmap decodeFile(File f) {
        try { return BitmapFactory.decodeFile(f.getAbsolutePath()); }
        catch (Exception e) { return null; }
    }
    private static int coordPx(String s, int size) {
        String t = s.trim();
        if (t.endsWith("%"))
            return (int) Math.round(parseDouble(
                    t.substring(0, t.length() - 1), 50) / 100.0 * size);
        return (int) Math.round(parseDouble(t, 0));
    }
    private static String checkPixel(Context ctx, String spec, String options,
                                     Map<String,String> vars) {
        String[] xy = spec.split(",");
        if (xy.length < 2) return "Use x,y (pixels or percent)";
        String[] opt = options.split("\\|", -1);
        String expected = opt.length > 0 ? opt[0].trim() : "";
        int tolerance = opt.length > 1
                ? (int) parseLong(opt[1], 24) : 24;
        String var = opt.length > 2 && !opt[2].trim().isEmpty()
                ? opt[2].trim() : "pixel_match";
        File shot = new File(ctx.getCacheDir(), "v6_pixel.png");
        String err = captureScreenshot(ctx, shot);
        if (err != null) return err;
        Bitmap bmp = decodeFile(shot);
        shot.delete();
        if (bmp == null) return "Screenshot could not be decoded";
        int x = Math.max(0, Math.min(bmp.getWidth() - 1,
                coordPx(xy[0], bmp.getWidth())));
        int y = Math.max(0, Math.min(bmp.getHeight() - 1,
                coordPx(xy[1], bmp.getHeight())));
        int pixel = bmp.getPixel(x, y);
        bmp.recycle();
        String hex = String.format(Locale.US, "#%06X", pixel & 0xFFFFFF);
        Vars.set(ctx, "pixel_color", hex);
        if (vars != null) vars.put("pixel_color", hex);
        if (expected.isEmpty()) {
            Vars.set(ctx, var, hex);
            if (vars != null) vars.put(var, hex);
            return "Pixel at " + x + "," + y + " is " + hex
                    + " ({" + var + "})";
        }
        int want;
        try { want = Color.parseColor(expected.startsWith("#")
                ? expected : "#" + expected); }
        catch (Exception e) { return "Bad expected colour: " + expected; }
        int dr = Math.abs(Color.red(pixel) - Color.red(want));
        int dg = Math.abs(Color.green(pixel) - Color.green(want));
        int db = Math.abs(Color.blue(pixel) - Color.blue(want));
        boolean match = dr <= tolerance && dg <= tolerance && db <= tolerance;
        Vars.set(ctx, var, String.valueOf(match));
        if (vars != null) vars.put(var, String.valueOf(match));
        return "Pixel at " + x + "," + y + " is " + hex + ", expected "
                + expected + " (tolerance " + tolerance + "): " + match
                + " ({" + var + "})";
    }
    private static String checkImage(Context ctx, String templatePath,
                                     String options, Map<String,String> vars) {
        String[] opt = options.split("\\|", -1);
        double threshold = opt.length > 0 ? parseDouble(opt[0], 85) : 85;
        String var = opt.length > 1 && !opt[1].trim().isEmpty()
                ? opt[1].trim() : "image_on_screen";
        File templateFile = Engine.resolveFile(ctx, templatePath.trim());
        Bitmap template = decodeFile(templateFile);
        if (template == null)
            return "Template image not found/decodable: " + templatePath;
        File shot = new File(ctx.getCacheDir(), "v6_image.png");
        String err = captureScreenshot(ctx, shot);
        if (err != null) { template.recycle(); return err; }
        Bitmap screen = decodeFile(shot);
        shot.delete();
        if (screen == null) { template.recycle(); return "Screenshot could not be decoded"; }
        // Downscale both by the same factor (screen width <= 540) and
        // slide the template with sampled pixels; score = % of sampled
        // pixels within a per-channel tolerance. Bounded work: step 4,
        // sample stride chosen so each position checks <= ~400 pixels.
        double scale = Math.min(1.0, 540.0 / Math.max(1, screen.getWidth()));
        Bitmap smallScreen = scale < 1.0 ? Bitmap.createScaledBitmap(screen,
                Math.max(1, (int) (screen.getWidth() * scale)),
                Math.max(1, (int) (screen.getHeight() * scale)), true) : screen;
        Bitmap smallTemplate = Bitmap.createScaledBitmap(template,
                Math.max(1, (int) (template.getWidth() * scale)),
                Math.max(1, (int) (template.getHeight() * scale)), true);
        int tw = smallTemplate.getWidth(), th = smallTemplate.getHeight();
        int sw = smallScreen.getWidth(), sh = smallScreen.getHeight();
        double best = 0;
        int bestX = -1, bestY = -1;
        if (tw <= sw && th <= sh) {
            int stride = Math.max(1, (int) Math.sqrt(tw * th / 400.0));
            int[] tPix = new int[tw * th];
            smallTemplate.getPixels(tPix, 0, tw, 0, 0, tw, th);
            int[] sPix = new int[sw * sh];
            smallScreen.getPixels(sPix, 0, sw, 0, 0, sw, sh);
            for (int oy = 0; oy + th <= sh; oy += 4) {
                for (int ox = 0; ox + tw <= sw; ox += 4) {
                    int checked = 0, matched = 0;
                    for (int y = 0; y < th; y += stride) {
                        for (int x = 0; x < tw; x += stride) {
                            int tp = tPix[y * tw + x];
                            if (Color.alpha(tp) < 128) continue;
                            int sp = sPix[(oy + y) * sw + (ox + x)];
                            checked++;
                            if (Math.abs(Color.red(tp) - Color.red(sp)) <= 32
                                    && Math.abs(Color.green(tp) - Color.green(sp)) <= 32
                                    && Math.abs(Color.blue(tp) - Color.blue(sp)) <= 32)
                                matched++;
                        }
                    }
                    if (checked > 0) {
                        double score = matched * 100.0 / checked;
                        if (score > best) { best = score; bestX = ox; bestY = oy; }
                    }
                }
            }
        }
        if (smallScreen != screen) smallScreen.recycle();
        screen.recycle();
        smallTemplate.recycle();
        template.recycle();
        boolean found = best >= threshold;
        Vars.set(ctx, var, String.valueOf(found));
        Vars.set(ctx, "image_match_score",
                String.format(Locale.US, "%.1f", best));
        if (vars != null) {
            vars.put(var, String.valueOf(found));
            vars.put("image_match_score",
                    String.format(Locale.US, "%.1f", best));
        }
        return "Image match score " + String.format(Locale.US, "%.1f", best)
                + "% (threshold " + threshold + "%"
                + (bestX >= 0 ? ", best at ~" + (int) (bestX / scale)
                        + "," + (int) (bestY / scale) : "")
                + "): " + found + " ({" + var + "})";
    }
    private static boolean textMatchesSpec(String text, String spec) {
        String s = spec.trim();
        if (s.toLowerCase(Locale.US).startsWith("re:")) {
            try {
                return Pattern.compile(s.substring(3),
                        Pattern.CASE_INSENSITIVE).matcher(text).find();
            } catch (Exception e) { return false; }
        }
        return text.toLowerCase(Locale.US).contains(s.toLowerCase(Locale.US));
    }
    private static String checkTextScreenshot(Context ctx, String spec,
                                              String var,
                                              Map<String,String> vars) {
        String v = var.trim().isEmpty() ? "text_in_screenshot" : var.trim();
        File shot = new File(ctx.getCacheDir(), "v6_text.png");
        String err = captureScreenshot(ctx, shot);
        if (err != null) return err;
        String text = V5.ocrFile(ctx, shot);
        shot.delete();
        if (text == null)
            return "OCR needs tesseract in the terminal: pkg install tesseract";
        boolean found = textMatchesSpec(text, spec);
        Vars.set(ctx, v, String.valueOf(found));
        Vars.set(ctx, "screenshot_text", trunc(text, 2000));
        if (vars != null) {
            vars.put(v, String.valueOf(found));
            vars.put("screenshot_text", trunc(text, 2000));
        }
        return "Text in screenshot: " + found + " ({" + v + "})";
    }

    // Screenshot-content trigger state, per macro id.
    private static class ShotState {
        long lastCheck, lastFired;
        String lastHash = "";
        boolean present;
    }
    private static final Map<String,ShotState> shotStates =
            new ConcurrentHashMap<>();
    private static volatile boolean shotCheckRunning;

    /** Periodic screenshot+OCR check with safeguards: minimum 15s
     *  interval per macro, screen must be on, unchanged screens (32x32
     *  hash) skip OCR, edge-triggered by default (fires when the text
     *  appears; |repeat re-fires after the cooldown), one check at a
     *  time, temp file deleted. Runs on a background thread. */
    private static void pollScreenshotContent(final Context ctx,
                                              List<Macro> macros) {
        final List<Object[]> due = new ArrayList<>();
        long now = SystemClock.elapsedRealtime();
        for (Object[] pair : triggerItems(macros, "screenshot_content")) {
            Macro m = (Macro) pair[0];
            Macro.TriggerItem item = (Macro.TriggerItem) pair[1];
            String[] parts = tp(item).split("\\|", -1);
            // v13: honour the configured poll rate (min 2s guard).
            long intervalSec = parts.length > 1
                    ? Math.max(2, parseLong(parts[1], 30))
                    : Math.max(2, V12Settings
                            .screenshotContentSeconds(ctx));
            ShotState st = shotStates.get(item.id);
            if (st == null) { st = new ShotState(); shotStates.put(item.id, st); }
            if (now - st.lastCheck >= intervalSec * 1000L) due.add(pair);
        }
        if (due.isEmpty() || shotCheckRunning) return;
        // v13: don't read screenshots while MDAuto is foreground.
        if (V12Settings.bool(ctx, "v12_dont_read_screenshot_fg", false)
                && ctx.getPackageName().equals(V4.foregroundApp(ctx)))
            return;
        PowerManager pm = (PowerManager)
                ctx.getSystemService(Context.POWER_SERVICE);
        if (pm != null && !pm.isInteractive()) return; // screen off: skip
        if (V5.WatcherAccessibilityService.get() == null) return;
        shotCheckRunning = true;
        new Thread(() -> {
            try {
                for (Object[] pair : due)
                    checkScreenshotMacro(ctx, (Macro) pair[0],
                            (Macro.TriggerItem) pair[1]);
            } finally {
                shotCheckRunning = false;
            }
        }, "mdauto-screenshot-trigger").start();
    }
    private static void checkScreenshotMacro(Context ctx, Macro m,
            Macro.TriggerItem item) {
        ShotState st = shotStates.get(item.id);
        if (st == null) return;
        st.lastCheck = SystemClock.elapsedRealtime();
        String[] parts = tp(item).split("\\|", -1);
        String spec = parts[0].trim();
        if (spec.isEmpty()) return;
        long cooldownSec = parts.length > 2
                ? Math.max(30, parseLong(parts[2], 300)) : 300;
        boolean repeat = tp(item).toLowerCase(Locale.US)
                .contains("|repeat");
        File shot = new File(ctx.getCacheDir(), "v6_trigger.png");
        String err = captureScreenshot(ctx, shot);
        if (err != null) { shot.delete(); return; }
        Bitmap bmp = decodeFile(shot);
        if (bmp == null) { shot.delete(); return; }
        // Cheap unchanged-screen hash so OCR only runs on change.
        Bitmap tiny = Bitmap.createScaledBitmap(bmp, 32, 32, true);
        StringBuilder hash = new StringBuilder();
        for (int y = 0; y < 32; y += 2)
            for (int x = 0; x < 32; x += 2) {
                int p = tiny.getPixel(x, y);
                hash.append((Color.red(p) + Color.green(p)
                        + Color.blue(p)) / 48).append(',');
            }
        tiny.recycle();
        bmp.recycle();
        String h = hash.toString();
        if (h.equals(st.lastHash)) { shot.delete(); return; }
        st.lastHash = h;
        String text = V5.ocrFile(ctx, shot);
        shot.delete();
        if (text == null) return; // tesseract missing; stay quiet in poll
        boolean found = textMatchesSpec(text, spec);
        long now = SystemClock.elapsedRealtime();
        boolean cooldownOk = now - st.lastFired >= cooldownSec * 1000L;
        if (found && cooldownOk && (repeat || !st.present)) {
            st.lastFired = now;
            Macro fresh = Store.byId(ctx, m.id);
            if (fresh != null && fresh.enabled) {
                Map<String,String> v = vars(
                        "screenshot_text", trunc(text, 2000),
                        "screenshot_match", spec);
                Vars.set(ctx, "screenshot_text", trunc(text, 2000));
                Macro.TriggerItem freshItem = fresh.findTrigger(item.id);
                Engine.fireTriggerItem(ctx, fresh,
                        freshItem == null ? fresh.primaryTrigger()
                                : freshItem, v);
            }
        }
        st.present = found;
    }

    // ================= Wear OS bridge =================
    // No Play-services Wearable Data Layer is bundled (it needs the
    // wearable support library plus a watch companion app), so the
    // bridge is an intent/message protocol a companion (phone or watch
    // side) can speak, mirroring Data Layer path naming:
    //   Out: broadcast com.mdauto.WEAR_MESSAGE {path, data, text}
    //        (+ com.mdauto.WEAR_NOTIFY {text} for the v5 wear_send form;
    //         explicit package when one is configured/given)
    //   In:  com.mdauto.WEAR_MESSAGE / WEAR_EVENT / WEAR_DATA_CHANGED
    //        {path, data, text, event, token?} -> wear_message_received
    //        (+ wear_event for compatibility)
    //        com.mdauto.WEAR_HEARTBEAT -> wear_bridge_connected freshness
    // If a token was set (wear_bridge_send token:secret), incoming
    // messages must carry a matching "token" extra.
    private static String wearBridgeSend(Context ctx, String spec,
                                         String pkg) {
        String s = spec.trim();
        if (s.toLowerCase(Locale.US).startsWith("token:")) {
            String token = s.substring(6).trim();
            prefs(ctx).edit().putString("wear_token", token).apply();
            return token.isEmpty() ? "Wear bridge token cleared"
                    : "Wear bridge incoming-token check set";
        }
        String path = "/mdauto/message", data = s;
        int pipe = s.indexOf('|');
        if (pipe >= 0) {
            path = s.substring(0, pipe).trim();
            data = s.substring(pipe + 1);
        }
        if (!path.startsWith("/")) path = "/" + path;
        String targetPkg = pkg.trim();
        if (targetPkg.isEmpty())
            targetPkg = prefs(ctx).getString("wear_companion_package", "");
        Intent i = new Intent("com.mdauto.WEAR_MESSAGE");
        i.putExtra("path", path);
        i.putExtra("data", data);
        i.putExtra("text", data);
        if (targetPkg != null && !targetPkg.isEmpty()) i.setPackage(targetPkg);
        ctx.sendBroadcast(i);
        Intent notify = new Intent("com.mdauto.WEAR_NOTIFY");
        notify.putExtra("text", data);
        notify.putExtra("path", path);
        if (targetPkg != null && !targetPkg.isEmpty())
            notify.setPackage(targetPkg);
        ctx.sendBroadcast(notify);
        return "Wear bridge message sent: " + path + " (" + data.length()
                + " chars" + (targetPkg == null || targetPkg.isEmpty()
                        ? ", broadcast" : ", to " + targetPkg)
                + "; needs a companion app speaking the bridge protocol)";
    }
    static boolean wearBridgeConnected(Context ctx, String param) {
        String p = param == null ? "" : param.trim();
        long freshMin = 10;
        if (!p.isEmpty()) {
            long asNum = parseLong(p, -1);
            if (asNum > 0) freshMin = asNum;
            else {
                // Companion package name: installed counts as connected.
                try {
                    ctx.getPackageManager().getPackageInfo(p, 0);
                    return true;
                } catch (Exception e) { return false; }
            }
        }
        long last = prefs(ctx).getLong("wear_heartbeat", 0);
        return last > 0
                && System.currentTimeMillis() - last <= freshMin * 60000L;
    }

    /** Incoming Wear bridge messages/heartbeats from a companion app. */
    public static class WearReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context ctx, Intent intent) {
            String action = intent.getAction();
            if (action == null) return;
            String token = prefs(ctx).getString("wear_token", "");
            if (token != null && !token.isEmpty()
                    && !token.equals(intent.getStringExtra("token"))) {
                LogStore.add(ctx, "MDAuto", "wear_bridge",
                        "Wear bridge message rejected (bad/missing token)");
                return;
            }
            prefs(ctx).edit()
                    .putLong("wear_heartbeat", System.currentTimeMillis())
                    .apply();
            if ("com.mdauto.WEAR_HEARTBEAT".equals(action)) return;
            String path = intent.getStringExtra("path");
            String data = intent.getStringExtra("data");
            if (data == null) data = intent.getStringExtra("text");
            String event = intent.getStringExtra("event");
            if (path == null) path = event == null ? "/mdauto/message" : event;
            if (data == null) data = "";
            Map<String,String> v = vars(
                    "wear_path", path, "wear_data", data,
                    "wear_event", event == null ? path : event,
                    "wear_text", data);
            Vars.set(ctx, "wear_path", path);
            Vars.set(ctx, "wear_data", data);
            fire(ctx, "wear_message_received", path + "|" + data, v);
            fire(ctx, "wear_event", event == null ? path : event, v);
        }
    }

    // ================= Dialog / log / widget housekeeping =================
    private static String clearDialogs(Context ctx, String which) {
        String w = which.trim().toLowerCase(Locale.US);
        java.util.List<String> cleared = new ArrayList<>();
        if (w.isEmpty() || w.equals("dialog") || w.equals("all")) {
            if (HelperActivities.DialogActivity.dismissCurrent())
                cleared.add("dialog");
            if (Extras.SceneActivity.dismissCurrent())
                cleared.add("scene dialog");
        }
        if (w.isEmpty() || w.equals("scene") || w.equals("all")) {
            V5.hideScene();
            V5.hideDrawer();
            V5.hideAnimation();
            cleared.add("scene/drawer/animation overlays");
        }
        if (w.isEmpty() || w.equals("floating") || w.equals("all")) {
            V4.hideFloatingOverlay();
            cleared.add("floating text");
        }
        if (w.equals("drawer")) { V5.hideDrawer(); cleared.add("drawer"); }
        return cleared.isEmpty() ? "No dialog/overlay was showing"
                : "Cleared: " + String.join(", ", cleared)
                  + " (a waiting dialog action resumes as cancel)";
    }

    private static String readFileText(File f) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                new FileInputStream(f), StandardCharsets.UTF_8))) {
            char[] buf = new char[8192];
            int n;
            while ((n = r.read(buf)) > 0) sb.append(buf, 0, n);
        }
        return sb.toString();
    }
    private static void writeFileText(File f, String text) throws Exception {
        if (f.getParentFile() != null) f.getParentFile().mkdirs();
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    // ================= Notification snapshot / restore =================
    // Poll snapshots active notifications (package|title|text) so a
    // later restore can re-post ones that were dismissed. Re-posted
    // copies are MDAuto notifications (original actions/intents cannot
    // be recreated); the original app is named in the text.
    private static volatile boolean snapshotRunning;
    private static volatile long lastSnapshotAt;
    private static void snapshotNotifications(final Context ctx) {
        if (snapshotRunning) return;
        long nowMs = SystemClock.elapsedRealtime();
        if (nowMs - lastSnapshotAt < 30000) return;
        lastSnapshotAt = nowMs;
        final MDAutoNotificationListener listener =
                MDAutoNotificationListener.get();
        if (listener == null) return;
        snapshotRunning = true;
        new Thread(() -> {
            try {
                JSONArray snap = new JSONArray(
                        prefs(ctx).getString("notif_snapshot", "[]"));
                Map<String,JSONObject> byKey = new HashMap<>();
                for (int i = 0; i < snap.length(); i++) {
                    JSONObject o = snap.optJSONObject(i);
                    if (o != null) byKey.put(o.optString("key"), o);
                }
                long now = System.currentTimeMillis();
                for (StatusBarNotification sbn :
                        listener.getActiveNotifications()) {
                    if (ctx.getPackageName().equals(sbn.getPackageName()))
                        continue;
                    Notification n = sbn.getNotification();
                    Bundle ex = n == null ? null : n.extras;
                    String title = ex == null ? "" : str(
                            ex.getCharSequence(Notification.EXTRA_TITLE));
                    String text = ex == null ? "" : str(
                            ex.getCharSequence(Notification.EXTRA_TEXT));
                    String big = ex == null ? "" : str(
                            ex.getCharSequence(Notification.EXTRA_BIG_TEXT));
                    if (!big.isEmpty()) text = big;
                    JSONObject o = new JSONObject();
                    o.put("key", sbn.getKey());
                    o.put("pkg", sbn.getPackageName());
                    o.put("title", title);
                    o.put("text", text);
                    o.put("at", now);
                    byKey.put(sbn.getKey(), o);
                }
                JSONArray out = new JSONArray();
                for (JSONObject o : byKey.values())
                    if (now - o.optLong("at", 0) < 86400000L) out.put(o);
                while (out.length() > 50) out.remove(0);
                prefs(ctx).edit().putString("notif_snapshot",
                        out.toString()).apply();
            } catch (Exception ignored) {
            } finally {
                snapshotRunning = false;
            }
        }, "mdauto-notif-snapshot").start();
    }
    private static String str(CharSequence cs) {
        return cs == null ? "" : cs.toString();
    }
    private static String restoreNotifications(Context ctx, String match) {
        return restoreNotificationsEx(ctx, match, "", false, 0);
    }

    /** v13 restore_notifications extras: app filter (include or
     *  exclude) and maximum snapshot age in minutes. */
    static String restoreNotificationsEx(Context ctx, String match,
            String appsCsv, boolean exclude, int maxAgeMin) {
        String m = match.trim().toLowerCase(Locale.US);
        Set<String> activeKeys = new HashSet<>();
        MDAutoNotificationListener listener = MDAutoNotificationListener.get();
        if (listener != null) {
            try {
                for (StatusBarNotification sbn :
                        listener.getActiveNotifications())
                    activeKeys.add(sbn.getKey());
            } catch (Exception ignored) {}
        }
        JSONArray snap;
        try {
            snap = new JSONArray(prefs(ctx).getString("notif_snapshot", "[]"));
        } catch (Exception e) { snap = new JSONArray(); }
        if (snap.length() == 0)
            return "No notification snapshot yet (needs Notification "
                    + "access; snapshots are taken while the monitor runs)";
        NotificationManager nm = (NotificationManager)
                ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        String channel = "mdauto_restored";
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(new NotificationChannel(channel,
                    "MDAuto restored", NotificationManager.IMPORTANCE_DEFAULT));
        int restored = 0;
        for (int i = 0; i < snap.length(); i++) {
            JSONObject o = snap.optJSONObject(i);
            if (o == null) continue;
            if (activeKeys.contains(o.optString("key"))) continue;
            String hay = (o.optString("pkg") + " " + o.optString("title")
                    + " " + o.optString("text")).toLowerCase(Locale.US);
            if (!m.isEmpty() && !hay.contains(m)) continue;
            if (appsCsv != null && !appsCsv.trim().isEmpty()) {
                boolean in = Engine.csvContains(appsCsv,
                        o.optString("pkg"));
                if (exclude ? in : !in) continue;
            }
            if (maxAgeMin > 0 && o.optLong("at", 0) > 0
                    && System.currentTimeMillis() - o.optLong("at", 0)
                            > maxAgeMin * 60000L) continue;
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(ctx, channel)
                    : new Notification.Builder(ctx);
            String title = o.optString("title");
            if (title.isEmpty()) title = o.optString("pkg");
            String text = o.optString("text");
            b.setSmallIcon(notificationIconRes(ctx))
                    .setContentTitle(title)
                    .setContentText(text)
                    .setStyle(new Notification.BigTextStyle().bigText(
                            text + "\n(restored by MDAuto; originally from "
                            + o.optString("pkg") + ")"))
                    .setAutoCancel(true);
            nm.notify(6000 + restored, b.build());
            restored++;
            if (restored >= 10) break;
        }
        return restored == 0
                ? "No dismissed notifications to restore"
                        + (m.isEmpty() ? "" : " matching '" + match + "'")
                : "Restored " + restored + " notification(s) as MDAuto copies";
    }

    // ================= Volume / sound / location helpers =================
    static int streamFor(String name) {
        switch (name.trim().toLowerCase(Locale.US)) {
            case "ring": case "ringer": return AudioManager.STREAM_RING;
            case "alarm": return AudioManager.STREAM_ALARM;
            case "notification": case "notify":
                return AudioManager.STREAM_NOTIFICATION;
            case "call": case "voice": return AudioManager.STREAM_VOICE_CALL;
            case "system": return AudioManager.STREAM_SYSTEM;
            default: return AudioManager.STREAM_MUSIC;
        }
    }
    private static String volumeIncrement(Context ctx, String spec,
                                          String options) {
        String streamName = "media", direction = spec.trim();
        String[] parts = spec.split("\\|", -1);
        if (parts.length > 1) {
            streamName = parts[0].trim();
            direction = parts[1].trim();
        }
        String[] opt = options.split("\\|", -1);
        int steps = opt.length > 0 ? (int) parseLong(opt[0], 1) : 1;
        boolean show = options.toLowerCase(Locale.US).contains("show");
        steps = Math.max(1, Math.min(25, Math.abs(steps)));
        boolean up = !direction.toLowerCase(Locale.US).startsWith("down")
                && !direction.equals("-") && !direction.equals("dec");
        AudioManager am = (AudioManager)
                ctx.getSystemService(Context.AUDIO_SERVICE);
        int stream = streamFor(streamName);
        try {
            for (int i = 0; i < steps; i++)
                am.adjustStreamVolume(stream,
                        up ? AudioManager.ADJUST_RAISE
                           : AudioManager.ADJUST_LOWER,
                        show && i == steps - 1
                                ? AudioManager.FLAG_SHOW_UI : 0);
        } catch (SecurityException e) {
            return "Volume change blocked by Do Not Disturb policy access";
        }
        int max = am.getStreamMaxVolume(stream);
        int pct = max > 0 ? am.getStreamVolume(stream) * 100 / max : 0;
        return "Volume " + streamName + (up ? " up" : " down") + " "
                + steps + " step(s) to " + pct + "%";
    }
    private static String setNotificationSound(Context ctx, String spec) {
        if (!Settings.System.canWrite(ctx))
            return "Needs 'Modify system settings' permission (Settings tab)";
        String s = spec.trim();
        Uri uri = null;
        if (s.isEmpty() || s.equalsIgnoreCase("default")) {
            uri = RingtoneManager.getDefaultUri(
                    RingtoneManager.TYPE_NOTIFICATION);
        } else if (s.startsWith("content:")) {
            uri = Uri.parse(s);
        } else if (s.startsWith("/")) {
            uri = Uri.fromFile(new File(s));
        } else {
            RingtoneManager rm = new RingtoneManager(ctx);
            rm.setType(RingtoneManager.TYPE_NOTIFICATION);
            Cursor cursor = rm.getCursor();
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    String title = cursor.getString(
                            RingtoneManager.TITLE_COLUMN_INDEX);
                    if (title != null && title.toLowerCase(Locale.US)
                            .contains(s.toLowerCase(Locale.US))) {
                        uri = rm.getRingtoneUri(cursor.getPosition());
                        break;
                    }
                }
                cursor.close();
            }
            if (uri == null) return "Notification sound not found: " + s;
        }
        RingtoneManager.setActualDefaultRingtoneUri(ctx,
                RingtoneManager.TYPE_NOTIFICATION, uri);
        return "Notification sound set" + (s.isEmpty() ? " to default"
                : ": " + s);
    }
    static long locationIntervalMs(Context ctx) {
        return Math.max(1000, prefs(ctx).getLong("location_interval_ms", 30000));
    }
    static float locationDistanceM(Context ctx) {
        return Math.max(0, prefs(ctx).getFloat("location_distance_m", 10f));
    }
    private static String shareLocation(Context ctx, String text, String pkg) {
        double[] ll = Vars.lastLatLon(ctx);
        if (ll[0] == 0 && ll[1] == 0) {
            LocationManager lm = (LocationManager)
                    ctx.getSystemService(Context.LOCATION_SERVICE);
            Location best = null;
            if (lm != null) {
                for (String provider : lm.getProviders(true)) {
                    try {
                        Location l = lm.getLastKnownLocation(provider);
                        if (l != null && (best == null
                                || l.getTime() > best.getTime())) best = l;
                    } catch (SecurityException ignored) {}
                }
            }
            if (best == null)
                return "No location fix yet (grant location permission and "
                        + "let the monitor run, or use force_location first)";
            ll = new double[]{best.getLatitude(), best.getLongitude()};
        }
        String link = "https://maps.google.com/?q=" + ll[0] + "," + ll[1];
        String body = (text.trim().isEmpty() ? "My location: " : text + " ")
                + link;
        Vars.set(ctx, "shared_location", link);
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, body);
        if (!pkg.trim().isEmpty()) i.setPackage(pkg.trim());
        Intent chooser = pkg.trim().isEmpty()
                ? Intent.createChooser(i, "Share location") : i;
        return startActivity(ctx, chooser, "Share location opened: " + link);
    }

    // ================= JSON output =================
    private static Object jsonValue(String raw) {
        String v = raw.trim();
        if (v.equals("true") || v.equals("false")) return Boolean.valueOf(v);
        if (v.equals("null")) return JSONObject.NULL;
        if (v.startsWith("{")) {
            try { return new JSONObject(v); } catch (Exception ignored) {}
        }
        if (v.startsWith("[")) {
            try { return new JSONArray(v); } catch (Exception ignored) {}
        }
        if (v.matches("-?\\d+")) {
            try { return Long.parseLong(v); } catch (Exception ignored) {}
        }
        if (v.matches("-?\\d*\\.\\d+")) {
            try { return Double.parseDouble(v); } catch (Exception ignored) {}
        }
        return v;
    }
    private static String jsonOutput(Context ctx, String spec, String options,
                                     Map<String,String> vars) throws Exception {
        String s = spec.trim();
        JSONObject obj;
        if (s.startsWith("{")) {
            obj = new JSONObject(s);
        } else {
            obj = new JSONObject();
            for (String line : s.split("\n")) {
                String t = line.trim();
                if (t.isEmpty()) continue;
                int eq = t.indexOf('=');
                if (eq < 0) eq = t.indexOf(':');
                if (eq <= 0) continue;
                obj.put(t.substring(0, eq).trim(),
                        jsonValue(t.substring(eq + 1)));
            }
        }
        String json = obj.toString(2);
        String[] opt = options.split("\\|", -1);
        String var = opt.length > 0 && !opt[0].trim().isEmpty()
                ? opt[0].trim() : "json_output";
        Vars.set(ctx, var, json);
        if (vars != null) vars.put(var, json);
        String extra = "";
        if (opt.length > 1 && !opt[1].trim().isEmpty()) {
            File f = Engine.resolveFile(ctx, opt[1].trim());
            writeFileText(f, json);
            extra = ", written to " + f.getAbsolutePath();
        }
        return "JSON built (" + obj.length() + " keys) -> {" + var + "}"
                + extra + ": " + trunc(json.replace("\n", " "), 200);
    }

    // ================= Extended AI (media) =================
    // Same user-supplied OpenAI-compatible endpoint/model/key form as
    // ai_text. Modes: describe_image (vision chat), generate_image
    // (images/generations), transcribe (audio/transcriptions multipart),
    // summarise_macros (chat over a macro inventory).
    private static String aiExtended(Context ctx, String spec, String input,
                                     Map<String,String> vars) throws Exception {
        String[] parts = spec.split("\\|", 4);
        if (parts.length < 4)
            return "Use mode|endpoint|model|apiKey-or-{var} "
                    + "(OpenAI-compatible endpoint)";
        String mode = parts[0].trim().toLowerCase(Locale.US);
        String endpoint = parts[1].trim();
        String model = parts[2].trim();
        String key = parts[3].trim();
        String text = input == null ? "" : input;
        String var = "ai_result";
        int varAt = text.lastIndexOf("\nvar=");
        if (varAt >= 0) {
            var = text.substring(varAt + 5).trim();
            text = text.substring(0, varAt);
        } else {
            int pipe = text.lastIndexOf('|');
            if (pipe > 0) {
                String tail = text.substring(pipe + 1).trim();
                if (tail.matches("[A-Za-z][A-Za-z0-9_]*")) {
                    var = tail;
                    text = text.substring(0, pipe);
                }
            }
        }
        Map<String,String> headers = new HashMap<>();
        headers.put("Content-Type", "application/json");
        if (!key.isEmpty()) headers.put("Authorization", "Bearer " + key);
        String result;
        switch (mode) {
            case "describe_image": case "image_description": {
                String[] in = text.split("\\|", 2);
                File img = Engine.resolveFile(ctx, in[0].trim());
                if (!img.exists()) return "Image not found: " + in[0];
                String prompt = in.length > 1 && !in[1].trim().isEmpty()
                        ? in[1].trim() : "Describe this image.";
                String mime = in[0].toLowerCase(Locale.US).endsWith(".png")
                        ? "image/png" : "image/jpeg";
                String b64 = android.util.Base64.encodeToString(
                        readBytes(img), android.util.Base64.NO_WRAP);
                JSONObject body = new JSONObject();
                body.put("model", model);
                JSONArray content = new JSONArray();
                content.put(new JSONObject().put("type", "text")
                        .put("text", prompt));
                content.put(new JSONObject().put("type", "image_url")
                        .put("image_url", new JSONObject().put("url",
                                "data:" + mime + ";base64," + b64)));
                body.put("messages", new JSONArray().put(new JSONObject()
                        .put("role", "user").put("content", content)));
                result = chatResult(V5.httpText("POST", endpoint,
                        body.toString(), headers, 120000));
                break;
            }
            case "generate_image": case "generate_media": {
                String prompt = text.trim();
                if (prompt.isEmpty()) return "Image prompt is empty";
                String url = endpoint.replace("chat/completions",
                        "images/generations");
                JSONObject body = new JSONObject();
                body.put("model", model);
                body.put("prompt", prompt);
                body.put("n", 1);
                String resp = V5.httpText("POST", url, body.toString(),
                        headers, 180000);
                JSONObject json = new JSONObject(resp);
                JSONObject first = json.optJSONArray("data") == null ? null
                        : json.optJSONArray("data").optJSONObject(0);
                if (first == null) return "AI image: no data in response: "
                        + trunc(resp, 200);
                File out = new File(Engine.downloadDir(ctx),
                        "ai_image_" + System.currentTimeMillis() + ".png");
                String b64 = first.optString("b64_json", "");
                String imgUrl = first.optString("url", "");
                if (!b64.isEmpty()) {
                    try (FileOutputStream fos = new FileOutputStream(out)) {
                        fos.write(android.util.Base64.decode(b64,
                                android.util.Base64.DEFAULT));
                    }
                } else if (!imgUrl.isEmpty()) {
                    try (InputStream in = new URL(imgUrl).openStream();
                         FileOutputStream fos = new FileOutputStream(out)) {
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
                    }
                } else {
                    return "AI image: response had neither b64_json nor url";
                }
                result = out.getAbsolutePath();
                break;
            }
            case "transcribe": case "transcribe_audio": {
                File audio = Engine.resolveFile(ctx, text.trim());
                if (!audio.exists()) return "Audio file not found: " + text;
                String url = endpoint.replace("chat/completions",
                        "audio/transcriptions");
                result = transcribe(url, model, key, audio);
                break;
            }
            case "summarise_macros": case "summarize_macros": {
                StringBuilder inventory = new StringBuilder();
                for (Macro macro : Store.load(ctx)) {
                    inventory.append("- ").append(macro.name)
                            .append(" [").append(macro.category).append("] ")
                            .append(macro.enabled ? "enabled" : "disabled")
                            .append(", trigger ").append(macro.trigger)
                            .append(", actions: ");
                    for (Macro.ActionItem a : macro.actions)
                        inventory.append(a.type).append(' ');
                    inventory.append('\n');
                }
                String prompt = "Summarise these automation macros briefly, "
                        + "grouped by purpose:\n\n" + inventory
                        + (text.trim().isEmpty() ? "" : "\nFocus: " + text);
                JSONObject body = new JSONObject();
                body.put("model", model);
                body.put("messages", new JSONArray().put(new JSONObject()
                        .put("role", "user").put("content", prompt)));
                result = chatResult(V5.httpText("POST", endpoint,
                        body.toString(), headers, 120000));
                break;
            }
            default:
                return "Unknown AI mode '" + mode + "' (describe_image, "
                        + "generate_image, transcribe, summarise_macros; "
                        + "text modes are in ai_text)";
        }
        Vars.set(ctx, var, result);
        if (vars != null) vars.put(var, result);
        return "AI " + mode + " -> {" + var + "}: " + trunc(result, 300);
    }
    private static byte[] readBytes(File f) throws Exception {
        try (InputStream in = new FileInputStream(f);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }
    private static String chatResult(String resp) throws Exception {
        JSONObject json = new JSONObject(resp);
        JSONArray choices = json.optJSONArray("choices");
        if (choices == null || choices.length() == 0)
            return trunc(resp, 500);
        JSONObject msg = choices.optJSONObject(0) == null ? null
                : choices.optJSONObject(0).optJSONObject("message");
        return msg == null ? trunc(resp, 500) : msg.optString("content", "");
    }
    private static String transcribe(String url, String model, String key,
                                     File audio) throws Exception {
        String boundary = "mdauto" + System.currentTimeMillis();
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(30000);
        c.setReadTimeout(180000);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type",
                "multipart/form-data; boundary=" + boundary);
        if (!key.isEmpty())
            c.setRequestProperty("Authorization", "Bearer " + key);
        try (OutputStream out = c.getOutputStream()) {
            String head = "--" + boundary + "\r\n"
                    + "Content-Disposition: form-data; name=\"model\"\r\n\r\n"
                    + model + "\r\n"
                    + "--" + boundary + "\r\n"
                    + "Content-Disposition: form-data; name=\"file\"; "
                    + "filename=\"" + audio.getName() + "\"\r\n"
                    + "Content-Type: application/octet-stream\r\n\r\n";
            out.write(head.getBytes(StandardCharsets.UTF_8));
            out.write(readBytes(audio));
            out.write(("\r\n--" + boundary + "--\r\n")
                    .getBytes(StandardCharsets.UTF_8));
        }
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        String text = "";
        if (in != null) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            text = bos.toString("UTF-8");
        }
        if (code >= 400) throw new Exception("HTTP " + code + ": "
                + trunc(text, 300));
        try {
            String t = new JSONObject(text).optString("text", "");
            return t.isEmpty() ? text : t;
        } catch (Exception e) {
            return text;
        }
    }

    // ================= Actions =================
    static String run(Context ctx, Macro m, Macro.ActionItem a,
                      Map<String,String> vars) throws Exception {
        String p = Vars.substitute(ctx, a.param, vars);
        String p2 = Vars.substitute(ctx, a.param2, vars);
        String pt = p.trim(), p2t = p2.trim();
        switch (a.type) {
            case "wait_until":
                // Raw param: condition re-substituted on each poll.
                return waitUntil(ctx, m, a.param, p2t, vars);
            case "set_app_icon":
                return setAppIcon(ctx, pt, p2t);
            case "set_notification_icon":
                return setNotificationIcon(ctx, pt, p2t);
            case "terminal_storage_setup":
                return setupStorage(ctx, pt.isEmpty() ? "setup" : pt, p2t);
            case "wear_bridge_send":
                return wearBridgeSend(ctx, p, p2t);
            case "cancel_active_macro":
                return cancelAction(ctx, m, pt, false);
            case "terminate_running":
                return cancelAction(ctx, m, pt, true);
            case "check_image_screen":
                return checkImage(ctx, pt, p2t, vars);
            case "check_pixel_color":
                return checkPixel(ctx, pt, p2t, vars);
            case "check_text_screenshot":
                return checkTextScreenshot(ctx, pt, p2t, vars);
            case "clear_dialog":
                return clearDialogs(ctx, pt);
            case "clear_log":
                LogStore.clear(ctx);
                return "Run log cleared";
            case "configure_widget_button": {
                if (pt.isEmpty()) return "Macro name/id is empty";
                if (p2t.isEmpty()) {
                    Extras.setWidgetMacro(ctx, pt);
                } else {
                    Extras.prefs(ctx).edit()
                            .putString("widget_macro_" + p2t, pt).apply();
                    Extras.refreshWidgets(ctx);
                }
                return "Widget button now runs '" + pt + "'"
                        + (p2t.isEmpty() ? "" : " (widget " + p2t + ")");
            }
            case "confirm_next":
            case "if_confirmed":
            case "else_if_confirmed":
                // Flow markers: Engine.execRange handles these; reaching
                // here means a stray marker outside a block.
                return "Stray " + Macro.actionLabel(a.type) + " (ignored)";
            case "export_macros": {
                File f = Engine.resolveFile(ctx,
                        pt.isEmpty() ? "mdauto-export.json" : pt);
                writeFileText(f, Store.exportJson(ctx));
                String result = "Exported " + Store.load(ctx).size()
                        + " macros to " + f.getAbsolutePath();
                if (!p2t.isEmpty()) Vars.set(ctx, p2t, result);
                return result;
            }
            case "import_macros": {
                File f = Engine.resolveFile(ctx, pt);
                if (!f.exists()) return "Import file not found: " + pt;
                Importer.ImportResult r = Importer.importFromJson(ctx,
                        readFileText(f));
                if (!p2t.isEmpty()) Vars.set(ctx, p2t, r.summary());
                MonitorService.start(ctx);
                return "Import: " + r.summary();
            }
            case "heads_up_notifications":
                return setHeadsUp(ctx, pt.isEmpty() ? "toggle" : pt);
            case "http_response":
                return httpResponse(p, p2t);
            case "ai_extended":
                return aiExtended(ctx, pt, p2, vars);
            case "json_output":
                return jsonOutput(ctx, p, p2t, vars);
            case "log_action":
                LogStore.add(ctx, m.name,
                        p2t.isEmpty() ? "log_action" : p2t, p);
                return "Logged: " + trunc(p, 200);
            case "open_log": {
                Intent i = new Intent(ctx, MainActivity.class);
                i.putExtra("open_tab", "log");
                return startActivity(ctx, i, "Run log opened");
            }
            case "restore_notifications":
                return restoreNotifications(ctx, pt);
            case "set_location_update_rate": {
                String[] parts = pt.split("\\|", -1);
                long sec = parseLong(parts[0], -1);
                if (sec < 1) return "Use seconds, e.g. 30 or 30|10 (metres)";
                float metres = parts.length > 1
                        ? (float) parseDouble(parts[1], 10) : 10f;
                prefs(ctx).edit()
                        .putLong("location_interval_ms", sec * 1000L)
                        .putFloat("location_distance_m", metres).apply();
                MonitorService.start(ctx);
                return "Location updates every " + sec + "s / "
                        + metres + "m (monitor re-registered)";
            }
            case "set_notification_sound":
                return setNotificationSound(ctx, pt);
            case "share_location":
                return shareLocation(ctx, p, p2t);
            case "show_volume_popup": {
                AudioManager am = (AudioManager)
                        ctx.getSystemService(Context.AUDIO_SERVICE);
                try {
                    am.adjustStreamVolume(streamFor(pt),
                            AudioManager.ADJUST_SAME,
                            AudioManager.FLAG_SHOW_UI);
                } catch (SecurityException e) {
                    return "Volume popup blocked by Do Not Disturb policy";
                }
                return "Volume popup shown";
            }
            case "volume_increment":
                return volumeIncrement(ctx, pt, p2t);
            default:
                return "Unknown action: " + a.type;
        }
    }

    // ================= Constraints =================
    /** Returns null when the type is not a v6 constraint. */
    static Boolean constraint(Context ctx, Macro.Constraint c) {
        if (!isV6Constraint(c.type)) return null;
        String p = c.param == null ? "" : c.param.trim();
        boolean wantOff = isOff(p) || p.toLowerCase(Locale.US).endsWith("|off");
        try {
            switch (c.type) {
                case "auto_sync_on": {
                    boolean on = ContentResolver.getMasterSyncAutomatically();
                    return wantOff ? !on : on;
                }
                case "notification_volume": {
                    AudioManager am = (AudioManager)
                            ctx.getSystemService(Context.AUDIO_SERVICE);
                    int max = am.getStreamMaxVolume(
                            AudioManager.STREAM_NOTIFICATION);
                    int pct = max > 0 ? am.getStreamVolume(
                            AudioManager.STREAM_NOTIFICATION) * 100 / max : 0;
                    String[] parts = p.split("\\|", 2);
                    if (parts.length == 2)
                        return Engine.compareValues(String.valueOf(pct),
                                parts[0].trim(), parts[1].trim());
                    return pct >= parseLong(p, 0);
                }
                case "speakerphone_on": {
                    AudioManager am = (AudioManager)
                            ctx.getSystemService(Context.AUDIO_SERVICE);
                    boolean on = am != null && am.isSpeakerphoneOn();
                    return wantOff ? !on : on;
                }
                case "shared_storage_ready": {
                    boolean ready = sharedStorageReady(ctx);
                    return wantOff ? !ready : ready;
                }
                case "wear_bridge_connected":
                    return wearBridgeConnected(ctx, p);
                case "floating_text_showing": {
                    boolean showing = V4.floatingShowing();
                    return wantOff ? !showing : showing;
                }
                case "floating_button_showing": {
                    boolean showing = Extras.OverlayService.isRunning();
                    return wantOff ? !showing : showing;
                }
                default:
                    return null;
            }
        } catch (Exception e) {
            return false;
        }
    }

    // ================= Trigger matching =================
    /** Custom param matching for v6 triggers; null = Engine default. */
    static Boolean triggerMatches(Macro m, String event) {
        if (!isV6Trigger(m.trigger)) return null;
        String p = V12Config.stripExtras(m.triggerParam).trim();
        if (p.isEmpty()) return true;
        String ev = event == null ? "" : event;
        String evL = ev.toLowerCase(Locale.US);
        String pL = p.toLowerCase(Locale.US);
        switch (m.trigger) {
            case "priority_mode_changed":
                // event: on|priority, on|silence, on|alarms, off|all
                if (pL.equals("on") || pL.equals("off"))
                    return evL.startsWith(pL + "|") || evL.equals(pL);
                return evL.endsWith("|" + pL) || evL.equals(pL);
            case "floating_text_shown_hidden":
                return evL.equals(pL) || evL.startsWith(pL + "|");
            case "terminal_storage_changed":
                return evL.equals(pL);
            case "wear_message_received": {
                String[] pp = p.split("\\|", 2);
                String[] ee = ev.split("\\|", 2);
                boolean pathOk = pp[0].trim().isEmpty()
                        || ee[0].toLowerCase(Locale.US).contains(
                                pp[0].trim().toLowerCase(Locale.US));
                boolean dataOk = pp.length < 2 || pp[1].trim().isEmpty()
                        || (ee.length > 1 && ee[1].toLowerCase(Locale.US)
                                .contains(pp[1].trim().toLowerCase(Locale.US)));
                return pathOk && dataOk;
            }
            case "screenshot_content":
            case "day_trigger":
            case "timer_elapsed":
            case "stopwatch_elapsed":
            case "file_opened":
                return true; // fired per-macro after its own check
            default:
                return evL.contains(pL);
        }
    }

    // ================= Watchers (refresh / poll) =================
    private static BroadcastReceiver priorityReceiver;
    private static final List<FileObserver> fileOpenObservers =
            new ArrayList<>();
    private static String refreshSignature = "";
    private static int lastInterruptionFilter = -1;
    private static Boolean lastStorageReady;
    private static final Map<String,Long> dayFiredOn = new ConcurrentHashMap<>();
    private static final Map<String,Boolean> stopwatchAbove =
            new ConcurrentHashMap<>();

    static void refresh(Context ctx) {
        try {
            List<Macro> macros = Store.load(ctx);
            StringBuilder sig = new StringBuilder();
            for (Macro m : macros)
                if (m.enabled)
                    for (Macro.TriggerItem t : m.allTriggers())
                        if (isV6Trigger(t.type))
                            sig.append(m.id).append(':').append(t.type)
                               .append(':').append(t.param).append(';');
            if (sig.toString().equals(refreshSignature)
                    && priorityReceiver != null) return;
            refreshSignature = sig.toString();
            refreshPriorityReceiver(ctx);
            refreshFileOpenObservers(ctx, macros);
            // Disabling a timer macro clears its arm, so re-enabling
            // starts a fresh countdown.
            SharedPreferences prefs = prefs(ctx);
            for (Macro m : macros) {
                if (m.enabled || !m.hasTriggerType("timer_elapsed"))
                    continue;
                SharedPreferences.Editor editor = null;
                for (String key : prefs.getAll().keySet()) {
                    if (key.startsWith("timer_arm_" + m.id + "_")) {
                        if (editor == null) editor = prefs.edit();
                        editor.remove(key);
                    }
                }
                if (editor != null) editor.apply();
            }
            // Baseline states so enabling a macro does not fire it for
            // the state the device is already in.
            lastInterruptionFilter = interruptionFilter(ctx);
            lastStorageReady = sharedStorageReady(ctx);
        } catch (Exception ignored) {}
    }
    static void shutdown(Context ctx) {
        if (priorityReceiver != null) {
            try { ctx.unregisterReceiver(priorityReceiver); }
            catch (Exception ignored) {}
            priorityReceiver = null;
        }
        synchronized (fileOpenObservers) {
            for (FileObserver o : fileOpenObservers)
                try { o.stopWatching(); } catch (Exception ignored) {}
            fileOpenObservers.clear();
        }
        refreshSignature = "";
    }

    private static int interruptionFilter(Context ctx) {
        try {
            NotificationManager nm = (NotificationManager)
                    ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            return nm == null ? -1 : nm.getCurrentInterruptionFilter();
        } catch (Exception e) { return -1; }
    }
    private static String interruptionName(int filter) {
        switch (filter) {
            case NotificationManager.INTERRUPTION_FILTER_PRIORITY:
                return "on|priority";
            case NotificationManager.INTERRUPTION_FILTER_NONE:
                return "on|silence";
            case NotificationManager.INTERRUPTION_FILTER_ALARMS:
                return "on|alarms";
            case NotificationManager.INTERRUPTION_FILTER_ALL:
                return "off|all";
            default:
                return "off|unknown";
        }
    }
    private static void checkPriorityTransition(Context ctx) {
        int now = interruptionFilter(ctx);
        if (now < 0) return;
        if (lastInterruptionFilter >= 0 && now != lastInterruptionFilter) {
            String event = interruptionName(now);
            fire(ctx, "priority_mode_changed", event,
                    vars("priority_mode", event));
        }
        lastInterruptionFilter = now;
    }
    private static void refreshPriorityReceiver(Context ctx) {
        if (priorityReceiver != null) return;
        priorityReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent intent) {
                checkPriorityTransition(c);
            }
        };
        try {
            ctx.registerReceiver(priorityReceiver, new IntentFilter(
                    NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED));
        } catch (Exception ignored) {}
    }

    private static void refreshFileOpenObservers(Context ctx,
                                                 List<Macro> macros) {
        synchronized (fileOpenObservers) {
            for (FileObserver o : fileOpenObservers)
                try { o.stopWatching(); } catch (Exception ignored) {}
            fileOpenObservers.clear();
            for (Object[] pair : triggerItems(macros, "file_opened")) {
                final Macro m = (Macro) pair[0];
                final Macro.TriggerItem item = (Macro.TriggerItem) pair[1];
                String path = tp(item).trim();
                if (path.isEmpty()) continue;
                final File target = Engine.resolveFile(ctx, path);
                final boolean isDir = target.isDirectory();
                File watchDir = isDir ? target : target.getParentFile();
                if (watchDir == null) continue;
                if (!watchDir.exists()) watchDir.mkdirs();
                int mask = FileObserver.OPEN | FileObserver.ACCESS;
                final long[] lastFired = {0};
                FileObserver observer;
                java.util.function.BiConsumer<Integer,String> callback = (event, name) -> {
                    if (!isDir && name != null
                            && !name.equals(target.getName())) return;
                    long now = System.currentTimeMillis();
                    if (now - lastFired[0] < 2000) return; // debounce
                    lastFired[0] = now;
                    String openedPath = isDir && name != null
                            ? new File(target, name).getAbsolutePath()
                            : target.getAbsolutePath();
                    Macro fresh = Store.byId(ctx, m.id);
                    if (fresh != null && fresh.enabled) {
                        Vars.set(ctx, "file_path", openedPath);
                        Macro.TriggerItem freshItem =
                                fresh.findTrigger(item.id);
                        Engine.fireTriggerItem(ctx, fresh,
                                freshItem == null
                                        ? fresh.primaryTrigger()
                                        : freshItem, vars(
                                "file_path", openedPath,
                                "file_name", name == null
                                        ? target.getName() : name,
                                "file_event", "opened"));
                    }
                };
                if (Build.VERSION.SDK_INT >= 29) {
                    observer = new FileObserver(watchDir, mask) {
                        @Override public void onEvent(int event, String name) {
                            callback.accept(event, name);
                        }
                    };
                } else {
                    observer = new FileObserver(
                            watchDir.getAbsolutePath(), mask) {
                        @Override public void onEvent(int event, String name) {
                            callback.accept(event, name);
                        }
                    };
                }
                observer.startWatching();
                fileOpenObservers.add(observer);
            }
        }
    }

    static void checkStorageTransition(Context ctx) {
        storageReadyCheckedAt = 0;
        boolean ready = sharedStorageReady(ctx);
        if (lastStorageReady != null && ready != lastStorageReady) {
            fire(ctx, "terminal_storage_changed",
                    ready ? "ready" : "not_ready",
                    vars("storage_ready", String.valueOf(ready)));
        }
        lastStorageReady = ready;
    }

    /** Called from MonitorService's 5s poll. Heavy work (OCR, snapshot)
     *  is handed to background threads inside. */
    static void poll(Context ctx) {
        try {
            List<Macro> macros = Store.load(ctx);
            boolean anyV6 = false;
            for (Macro m : macros)
                if (m.enabled)
                    for (Macro.TriggerItem t : m.allTriggers())
                        if (!t.disabled && isV6Trigger(t.type))
                            anyV6 = true;
            checkPriorityTransition(ctx);
            if (anyV6) {
                pollDay(ctx, macros);
                pollTimer(ctx, macros);
                pollStopwatch(ctx, macros);
                pollScreenshotContent(ctx, macros);
                checkStorageTransition(ctx);
            }
            snapshotNotifications(ctx);
        } catch (Exception ignored) {}
    }

    private static void pollDay(Context ctx, List<Macro> macros) {
        Calendar cal = Calendar.getInstance();
        int dow = cal.get(Calendar.DAY_OF_WEEK); // 1=Sun..7=Sat
        int dom = cal.get(Calendar.DAY_OF_MONTH);
        int minutesNow = cal.get(Calendar.HOUR_OF_DAY) * 60
                + cal.get(Calendar.MINUTE);
        long todayKey = cal.get(Calendar.YEAR) * 1000L
                + cal.get(Calendar.DAY_OF_YEAR);
        String[] dayNames = {"sun","mon","tue","wed","thu","fri","sat"};
        for (Object[] pair : triggerItems(macros, "day_trigger")) {
            Macro m = (Macro) pair[0];
            Macro.TriggerItem item = (Macro.TriggerItem) pair[1];
            String[] parts = tp(item).split("\\|", -1);
            String daysSpec = parts[0].trim().toLowerCase(Locale.US);
            int targetMinutes = 0;
            boolean catchup = false;
            for (int i = 1; i < parts.length; i++) {
                String p = parts[i].trim();
                if (p.equalsIgnoreCase("catchup")) catchup = true;
                else if (p.matches("\\d{1,2}:\\d{2}")) {
                    String[] hm = p.split(":");
                    targetMinutes = Integer.parseInt(hm[0]) * 60
                            + Integer.parseInt(hm[1]);
                }
            }
            boolean dayMatches = daysSpec.isEmpty()
                    || daysSpec.equals("daily") || daysSpec.equals("everyday");
            if (!dayMatches) {
                for (String d : daysSpec.split(",")) {
                    String t = d.trim();
                    if (t.length() >= 3 && dayNames[dow - 1].equals(
                            t.substring(0, 3))) dayMatches = true;
                    else if (t.matches("\\d{1,2}")
                            && Integer.parseInt(t) == dom) dayMatches = true;
                }
            }
            if (!dayMatches || minutesNow < targetMinutes) continue;
            Long fired = dayFiredOn.get(item.id);
            if (fired != null && fired == todayKey) continue;
            if (fired == null && !catchup
                    && minutesNow > targetMinutes + 10) {
                // First seen well after today's time: baseline only, so
                // saving/enabling the macro does not fire it at once.
                dayFiredOn.put(item.id, todayKey);
                continue;
            }
            dayFiredOn.put(item.id, todayKey);
            Engine.fireTriggerItem(ctx, m, item, vars(
                    "day_name", dayNames[dow - 1],
                    "day_of_month", String.valueOf(dom)));
        }
    }

    private static void pollTimer(Context ctx, List<Macro> macros) {
        long now = System.currentTimeMillis();
        SharedPreferences prefs = prefs(ctx);
        for (Object[] pair : triggerItems(macros, "timer_elapsed")) {
            Macro m = (Macro) pair[0];
            Macro.TriggerItem item = (Macro.TriggerItem) pair[1];
            String[] parts = tp(item).split("\\|", -1);
            long durationSec = parseDurationSec(parts[0]);
            if (durationSec <= 0) continue;
            boolean repeat = tp(item).toLowerCase(Locale.US)
                    .contains("|repeat");
            // Arm key includes the spec, so editing the duration re-arms.
            String key = "timer_arm_" + m.id + "_" + item.id + "_"
                    + tp(item).hashCode();
            long armedAt = prefs.getLong(key, 0);
            if (armedAt == 0) {
                prefs.edit().putLong(key, now).apply();
                continue;
            }
            if (now - armedAt >= durationSec * 1000L) {
                if (repeat) prefs.edit().putLong(key, now).apply();
                else prefs.edit().putLong(key, Long.MAX_VALUE / 2).apply();
                Engine.fireTriggerItem(ctx, m, item, vars(
                        "timer_seconds", String.valueOf(durationSec)));
            }
        }
    }

    private static void pollStopwatch(Context ctx, List<Macro> macros) {
        long elapsedMs = V4.stopwatchElapsedMs();
        for (Object[] pair : triggerItems(macros, "stopwatch_elapsed")) {
            Macro m = (Macro) pair[0];
            Macro.TriggerItem item = (Macro.TriggerItem) pair[1];
            long thresholdSec = parseDurationSec(
                    tp(item).split("\\|")[0]);
            if (thresholdSec <= 0) continue;
            boolean above = elapsedMs >= thresholdSec * 1000L;
            Boolean was = stopwatchAbove.get(item.id);
            stopwatchAbove.put(item.id, above);
            if (above && (was == null || !was) && V4.stopwatchRunning())
                Engine.fireTriggerItem(ctx, m, item, vars(
                        "stopwatch_ms", String.valueOf(elapsedMs),
                        "stopwatch_seconds",
                        String.valueOf(elapsedMs / 1000)));
        }
    }

    // ================= Floating-text / shortcut entry points =================
    /** Called by V4's floating text overlay. */
    static void onFloatingTextClicked(Context ctx, String text) {
        fire(ctx, "floating_text_clicked", text == null ? "" : text,
                vars("floating_text", text == null ? "" : text));
    }
    static void onFloatingTextShownHidden(Context ctx, boolean shown,
                                          String text) {
        fire(ctx, "floating_text_shown_hidden",
                (shown ? "shown" : "hidden") + "|"
                        + (text == null ? "" : text),
                vars("floating_text", text == null ? "" : text,
                        "floating_state", shown ? "shown" : "hidden"));
    }
    /** Called by MainActivity when a pinned/launcher shortcut runs a macro. */
    static void onShortcutTapped(Context ctx, Macro target) {
        fire(ctx, "shortcut_tapped", target.name + "|" + target.id,
                vars("shortcut_macro", target.name,
                        "shortcut_id", "macro_" + target.id));
    }

    /** Static app-icon long-press shortcuts (res/xml/shortcuts.xml). */
    public static class ShortcutActivity extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            String shortcutId = getIntent().getStringExtra("shortcut_id");
            if (shortcutId == null) shortcutId = "run";
            String macroRef = getIntent().getStringExtra("macro_id");
            fire(this, "icon_shortcut_tapped",
                    shortcutId + (macroRef == null ? "" : "|" + macroRef),
                    vars("shortcut_id", shortcutId));
            Intent next;
            if ("terminal".equals(shortcutId)) {
                next = new Intent(this, TerminalActivity.class);
            } else {
                next = new Intent(this, MainActivity.class);
                if (macroRef != null) {
                    next.setAction("com.mdauto.RUN_MACRO");
                    next.putExtra("macro_id", macroRef);
                }
            }
            next.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { startActivity(next); } catch (Exception ignored) {}
            finish();
        }
    }
}
