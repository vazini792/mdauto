package com.mdauto;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.admin.DevicePolicyManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.IBinder;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * MDAuto v11 additions (own code, patterned on the deep audit):
 * permission-flow helpers (all-files, background location, ADB grants,
 * Shizuku status, battery dialog, device admin, import checklist),
 * global polling/notify settings, AMOLED/dynamic/per-surface style
 * preferences, overlay edge drawer and notification-bar button bar.
 */
public final class V11 {
    private V11() {}

    public static final String PREFS = "mdauto_ui";
    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
    public static boolean fa(Context c) {
        return "fa".equals(SettingsExtras.language(c));
    }
    public static String t(Context c, String en, String faText) {
        return fa(c) ? faText : en;
    }

    // ---------- global polling / notify settings ----------
    public static int triggerPollSeconds(Context c) {
        return clamp(prefs(c).getInt("v11_poll_seconds", 5), 2, 60);
    }
    public static int calendarPollSeconds(Context c) {
        return clamp(prefs(c).getInt("v11_calendar_poll_seconds", 5), 5, 300);
    }
    public static int actionPollMs(Context c) {
        return clamp(prefs(c).getInt("v11_action_poll_ms", 1000), 250, 10000);
    }
    public static boolean notifyOnRun(Context c) {
        return prefs(c).getBoolean("v11_notify_on_run", false);
    }
    public static boolean notifyOnError(Context c) {
        return prefs(c).getBoolean("v11_notify_on_error", false);
    }
    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    // ---------- theme extras: AMOLED / dynamic / per-surface ----------
    public static boolean amoled(Context c) {
        return prefs(c).getBoolean("v11_amoled", false);
    }
    public static boolean dynamicColor(Context c) {
        return prefs(c).getBoolean("v11_dynamic_color", false);
    }
    /** surface: dashboard|editor|dialog -> compact|comfortable|spacious */
    public static String surfaceStyle(Context c, String surface) {
        String v = prefs(c).getString("v11_style_" + surface, "comfortable");
        if ("compact".equals(v) || "spacious".equals(v)) return v;
        return "comfortable";
    }
    public static int surfacePaddingDp(Context c, String surface) {
        String v = surfaceStyle(c, surface);
        return "compact".equals(v) ? 8 : "spacious".equals(v) ? 20 : 14;
    }

    // ---------- permission status helpers ----------
    public static boolean allFilesGranted(Context c) {
        if (Build.VERSION.SDK_INT < 30) return true;
        try { return Environment.isExternalStorageManager(); }
        catch (Exception e) { return false; }
    }
    public static Intent allFilesIntent(Context c) {
        Intent i = new Intent(
                "android.settings.MANAGE_APP_ALL_FILES_ACCESS_PERMISSION",
                Uri.parse("package:" + c.getPackageName()));
        return i;
    }
    public static boolean bgLocationGranted(Context c) {
        return Build.VERSION.SDK_INT < 29 || c.checkSelfPermission(
                Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }
    public static boolean fineLocationGranted(Context c) {
        return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || c.checkSelfPermission(
                        Manifest.permission.ACCESS_COARSE_LOCATION)
                        == PackageManager.PERMISSION_GRANTED;
    }
    /** Incremental background-location request: foreground first, then
     *  background alone (Android 11+ requires the separate step). */
    public static void requestBgLocation(Activity a, int reqCode) {
        if (!fineLocationGranted(a)) {
            a.requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, reqCode);
            Toast.makeText(a, t(a,
                    "Grant location first, then tap again for background location",
                    "اول مکان‌یابی را فعال کنید، بعد دوباره بزنید تا مکان‌یابی پس‌زمینه فعال شود"),
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= 29 && !bgLocationGranted(a)) {
            try {
                a.requestPermissions(new String[]{
                        Manifest.permission.ACCESS_BACKGROUND_LOCATION},
                        reqCode);
            } catch (Exception e) {
                openAppDetails(a);
            }
        }
    }
    public static void openAppDetails(Context c) {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + c.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Exception ignored) {}
    }
    public static boolean ignoringBattery(Context c) {
        try {
            PowerManager pm = (PowerManager)
                    c.getSystemService(Context.POWER_SERVICE);
            return Build.VERSION.SDK_INT < 23 || (pm != null
                    && pm.isIgnoringBatteryOptimizations(c.getPackageName()));
        } catch (Exception e) { return false; }
    }
    public static Intent batteryIntent(Context c) {
        return new Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:" + c.getPackageName()));
    }
    public static ComponentName adminComponent(Context c) {
        return new ComponentName(c, V5.AdminReceiver.class);
    }
    public static boolean deviceAdminActive(Context c) {
        try {
            DevicePolicyManager dpm = (DevicePolicyManager)
                    c.getSystemService(Context.DEVICE_POLICY_SERVICE);
            return dpm != null && (dpm.isAdminActive(adminComponent(c))
                    || dpm.isAdminActive(new ComponentName(c,
                            HelperActivities.AdminReceiver.class)));
        } catch (Exception e) { return false; }
    }
    public static Intent deviceAdminIntent(Context c) {
        Intent i = new Intent("android.app.action.ADD_DEVICE_ADMIN");
        i.putExtra("android.app.extra.DEVICE_ADMIN", adminComponent(c));
        i.putExtra("android.app.extra.ADD_EXPLANATION", t(c,
                "MDAuto uses device admin only to lock the screen, "
                        + "watch failed logins and optionally disable the "
                        + "camera from your macros.",
                "MDAuto از مدیر دستگاه فقط برای قفل صفحه، پایش ورودهای "
                        + "ناموفق و در صورت نیاز غیرفعال کردن دوربین در "
                        + "ماکروهای شما استفاده می‌کند."));
        return i;
    }

    // ---------- ADB grants ----------
    public static final String[] ADB_PERMS = {
            "android.permission.WRITE_SECURE_SETTINGS",
            "android.permission.READ_LOGS",
            "android.permission.DUMP",
            "android.permission.WRITE_GLOBAL_SETTINGS",
    };
    public static boolean adbGranted(Context c, String perm) {
        return c.checkSelfPermission(perm)
                == PackageManager.PERMISSION_GRANTED;
    }
    public static String adbCommands(Context c) {
        StringBuilder sb = new StringBuilder();
        for (String p : ADB_PERMS)
            sb.append("adb shell pm grant ").append(c.getPackageName())
                    .append(' ').append(p).append('\n');
        return sb.toString().trim();
    }
    public static void showAdbDialog(final Activity a) {
        StringBuilder sb = new StringBuilder();
        sb.append(t(a,
                "Connect the phone to a computer with USB debugging on, "
                        + "then run these commands once. They unlock secure/"
                        + "global settings, full logcat and app-ops dumps "
                        + "without root. Grants survive reboots and updates, "
                        + "but not uninstall.\n\n",
                "گوشی را با اشکال‌زدایی USB به رایانه وصل کنید و این "
                        + "دستورها را یک بار اجرا کنید. تنظیمات امن/سراسری، "
                        + "لاگ کامل و آمار برنامه‌ها بدون روت فعال می‌شود. "
                        + "مجوزها بعد از ری‌استارت و به‌روزرسانی می‌مانند، "
                        + "اما با حذف برنامه از بین می‌روند.\n\n"));
        for (String p : ADB_PERMS) {
            sb.append(adbGranted(a, p) ? "● " : "○ ")
                    .append(p.substring(p.lastIndexOf('.') + 1))
                    .append('\n');
        }
        sb.append('\n').append(adbCommands(a));
        new AlertDialog.Builder(a)
                .setTitle(t(a, "ADB grants", "مجوزهای ADB"))
                .setMessage(sb.toString())
                .setPositiveButton(t(a, "Copy commands", "کپی دستورها"),
                        (d, w) -> copy(a, adbCommands(a)))
                .setNegativeButton(t(a, "Close", "بستن"), null)
                .show();
    }
    public static void copy(Context c, String text) {
        try {
            ClipboardManager cm = (ClipboardManager)
                    c.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(
                    ClipData.newPlainText("mdauto", text));
            Toast.makeText(c, t(c, "Copied", "کپی شد"),
                    Toast.LENGTH_SHORT).show();
        } catch (Exception ignored) {}
    }

    // ---------- Shizuku status (rish path; no API library bundled) ----------
    public static boolean shizukuInstalled(Context c) {
        try {
            c.getPackageManager().getPackageInfo(
                    "moe.shizuku.privileged.api", 0);
            return true;
        } catch (Exception e) { return false; }
    }
    public static boolean rishPresent() {
        String[] paths = {"/data/local/tmp/rish", "/sdcard/rish",
                "/storage/emulated/0/rish"};
        for (String p : paths) if (new File(p).exists()) return true;
        return false;
    }
    public static String shizukuStatus(Context c) {
        boolean inst = shizukuInstalled(c);
        boolean rish = rishPresent();
        if (inst && rish) return t(c,
                "Shizuku installed and rish found — privileged actions can use it",
                "Shizuku نصب است و rish پیدا شد — اکشن‌های ویژه می‌توانند از آن استفاده کنند");
        if (inst) return t(c,
                "Shizuku installed, rish not found — open Shizuku, start it, "
                        + "then export rish (Use Shizuku in terminal apps) "
                        + "to /sdcard/rish",
                "Shizuku نصب است ولی rish پیدا نشد — Shizuku را باز و اجرا "
                        + "کنید، بعد rish را (استفاده از Shizuku در برنامه‌های "
                        + "ترمینال) به /sdcard/rish خروجی بگیرید");
        return t(c,
                "Shizuku not installed — install it and start it via wireless "
                        + "debugging or root, then export rish to /sdcard/rish. "
                        + "MDAuto then uses it for privileged actions without root.",
                "Shizuku نصب نیست — آن را نصب و با اشکال‌زدایی بی‌سیم یا روت "
                        + "اجرا کنید، بعد rish را به /sdcard/rish خروجی بگیرید. "
                        + "MDAuto از آن برای اکشن‌های ویژه بدون روت استفاده می‌کند.");
    }
    public static void showShizukuDialog(final Activity a) {
        new AlertDialog.Builder(a)
                .setTitle("Shizuku")
                .setMessage(shizukuStatus(a))
                .setPositiveButton(t(a, "Open Shizuku", "باز کردن Shizuku"),
                        (d, w) -> {
                            try {
                                Intent i = a.getPackageManager()
                                        .getLaunchIntentForPackage(
                                                "moe.shizuku.privileged.api");
                                if (i != null) a.startActivity(i);
                                else Toast.makeText(a, t(a,
                                        "Shizuku is not installed",
                                        "Shizuku نصب نیست"),
                                        Toast.LENGTH_SHORT).show();
                            } catch (Exception ignored) {}
                        })
                .setNegativeButton(t(a, "Close", "بستن"), null)
                .show();
    }

    // ---------- import-time missing-access checklist ----------
    /** feature id -> [titleEn, titleFa, granted?, settings action or null] */
    public static List<String[]> missingAccess(Context c, List<Macro> macros) {
        Map<String, Boolean> need = new LinkedHashMap<>();
        for (Macro m : macros)
            for (String f : V8Engine.featuresNeededBy(m)) need.put(f, true);
        List<String[]> out = new ArrayList<>();
        for (String f : need.keySet()) {
            String[] row = accessRow(c, f);
            if (row != null && !"1".equals(row[2])) out.add(row);
        }
        return out;
    }
    private static String[] accessRow(Context c, String f) {
        switch (f) {
            case "accessibility":
                return row("Accessibility service", "سرویس دسترس‌پذیری",
                        secureContains(c,
                                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
                        Settings.ACTION_ACCESSIBILITY_SETTINGS);
            case "notification_listener": case "notifications":
                return row("Notification listener", "شنونده اعلان",
                        secureContains(c, "enabled_notification_listeners"),
                        "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS");
            case "overlay":
                return row("Display over other apps", "نمایش روی برنامه‌های دیگر",
                        Build.VERSION.SDK_INT < 23
                                || Settings.canDrawOverlays(c),
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION);
            case "write_settings":
                return row("Modify system settings", "تغییر تنظیمات سیستم",
                        Settings.System.canWrite(c),
                        Settings.ACTION_MANAGE_WRITE_SETTINGS);
            case "usage":
                return row("Usage access", "دسترسی به آمار استفاده",
                        usageGranted(c), Settings.ACTION_USAGE_ACCESS_SETTINGS);
            case "dnd": {
                NotificationManager nm = (NotificationManager)
                        c.getSystemService(Context.NOTIFICATION_SERVICE);
                return row("Do Not Disturb access", "دسترسی «مزاحم نشوید»",
                        nm != null && nm.isNotificationPolicyAccessGranted(),
                        Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
            }
            case "device_admin":
                return row("Device admin", "مدیر دستگاه",
                        deviceAdminActive(c), "mdauto:device_admin");
            case "battery":
                return row("Ignore battery optimisation",
                        "نادیده گرفتن بهینه‌سازی باتری", ignoringBattery(c),
                        "mdauto:battery");
            case "exact_alarm": {
                boolean ok = true;
                if (Build.VERSION.SDK_INT >= 31) {
                    android.app.AlarmManager am = (android.app.AlarmManager)
                            c.getSystemService(Context.ALARM_SERVICE);
                    ok = am != null && am.canScheduleExactAlarms();
                }
                return row("Exact alarms", "زنگ‌های دقیق", ok,
                        "android.settings.REQUEST_SCHEDULE_EXACT_ALARM");
            }
            case "location":
                return row("Location (background)",
                        "مکان‌یابی (پس‌زمینه)", bgLocationGranted(c),
                        "mdauto:bg_location");
            case "storage":
                return row("All-files access", "دسترسی به همه فایل‌ها",
                        allFilesGranted(c), "mdauto:all_files");
            case "sms":
                return runtimeRow(c, "SMS", "پیامک",
                        Manifest.permission.SEND_SMS);
            case "phone":
                return runtimeRow(c, "Phone", "تلفن",
                        Manifest.permission.CALL_PHONE);
            case "camera":
                return runtimeRow(c, "Camera", "دوربین",
                        Manifest.permission.CAMERA);
            case "microphone":
                return runtimeRow(c, "Microphone", "میکروفون",
                        Manifest.permission.RECORD_AUDIO);
            case "calendar":
                return runtimeRow(c, "Calendar", "تقویم",
                        Manifest.permission.READ_CALENDAR);
            case "contacts":
                return runtimeRow(c, "Contacts", "مخاطبین",
                        Manifest.permission.READ_CONTACTS);
            case "bluetooth":
                return Build.VERSION.SDK_INT >= 31
                        ? runtimeRow(c, "Bluetooth", "بلوتوث",
                                Manifest.permission.BLUETOOTH_CONNECT)
                        : null;
            case "sensors":
                return runtimeRow(c, "Body sensors", "حسگرهای بدن",
                        Manifest.permission.BODY_SENSORS);
            default:
                return null;
        }
    }
    private static String[] row(String en, String faText, boolean granted,
                                String action) {
        return new String[]{en, faText, granted ? "1" : "0", action};
    }
    private static String[] runtimeRow(Context c, String en, String faText,
                                       String perm) {
        return row(en, faText,
                c.checkSelfPermission(perm)
                        == PackageManager.PERMISSION_GRANTED,
                "mdauto:app_details");
    }
    private static boolean secureContains(Context c, String key) {
        try {
            String v = Settings.Secure.getString(c.getContentResolver(), key);
            return v != null && v.contains(c.getPackageName());
        } catch (Exception e) { return false; }
    }
    private static boolean usageGranted(Context c) {
        try {
            android.app.AppOpsManager ops = (android.app.AppOpsManager)
                    c.getSystemService(Context.APP_OPS_SERVICE);
            return ops != null && ops.checkOpNoThrow(
                    android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(), c.getPackageName())
                    == android.app.AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) { return false; }
    }
    /** After import: if imported macros need special access that is off,
     *  show a checklist dialog with a deep link per item. */
    public static void showImportChecklist(final Activity a,
                                           List<Macro> imported) {
        if (imported == null || imported.isEmpty()) return;
        final List<String[]> missing = missingAccess(a, imported);
        if (missing.isEmpty()) return;
        String[] labels = new String[missing.size()];
        for (int i = 0; i < missing.size(); i++)
            labels[i] = "○ " + t(a, missing.get(i)[0], missing.get(i)[1]);
        new AlertDialog.Builder(a)
                .setTitle(t(a, "Access needed by imported macros",
                        "دسترسی‌های لازم برای ماکروهای واردشده"))
                .setMessage(t(a,
                        "Tap an item to open its settings page. Macros stay "
                                + "imported either way; features needing "
                                + "missing access will report it when they run.",
                        "برای باز کردن صفحه تنظیمات هر مورد روی آن بزنید. "
                                + "ماکروها در هر حال وارد شده‌اند؛ قابلیت‌هایی "
                                + "که دسترسی ندارند هنگام اجرا گزارش می‌دهند."))
                .setItems(labels, (d, which) ->
                        openAccess(a, missing.get(which)[3]))
                .setPositiveButton(t(a, "Later", "بعداً"), null)
                .show();
    }
    public static void openAccess(Activity a, String action) {
        try {
            if ("mdauto:device_admin".equals(action)) {
                a.startActivity(deviceAdminIntent(a)); return;
            }
            if ("mdauto:battery".equals(action)) {
                a.startActivity(batteryIntent(a)); return;
            }
            if ("mdauto:all_files".equals(action)) {
                a.startActivity(allFilesIntent(a)); return;
            }
            if ("mdauto:bg_location".equals(action)) {
                requestBgLocation(a, 8111); return;
            }
            if ("mdauto:app_details".equals(action)) {
                openAppDetails(a); return;
            }
            Intent i = new Intent(action);
            if (Settings.ACTION_MANAGE_OVERLAY_PERMISSION.equals(action)
                    || Settings.ACTION_MANAGE_WRITE_SETTINGS.equals(action)
                    || "android.settings.REQUEST_SCHEDULE_EXACT_ALARM"
                            .equals(action))
                i.setData(Uri.parse("package:" + a.getPackageName()));
            a.startActivity(i);
        } catch (Exception e) {
            openAppDetails(a);
        }
    }

    // ---------- overlay edge drawer ----------
    public static class EdgeDrawerService extends Service {
        private WindowManager wm;
        private View handle;
        private View panel;
        private static volatile boolean running;
        public static boolean isRunning() { return running; }

        public static String toggle(Context c, boolean on) {
            if (!on) {
                c.stopService(new Intent(c, EdgeDrawerService.class));
                return t(c, "Edge drawer off", "کشوی لبه خاموش شد");
            }
            if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(c))
                return t(c,
                        "Edge drawer needs 'Display over other apps' permission",
                        "کشوی لبه به مجوز «نمایش روی برنامه‌های دیگر» نیاز دارد");
            try {
                c.startService(new Intent(c, EdgeDrawerService.class));
                return t(c, "Edge drawer on — tap the edge handle",
                        "کشوی لبه روشن شد — روی دستگیره لبه بزنید");
            } catch (Exception e) {
                return "Edge drawer: " + e.getMessage();
            }
        }

        @Override public int onStartCommand(Intent intent, int flags,
                                            int startId) {
            if (handle == null) showHandle();
            running = true;
            return START_STICKY;
        }

        private int overlayType() {
            return Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
        }
        private int dp(int v) {
            return (int) (v * getResources().getDisplayMetrics().density);
        }

        private void showHandle() {
            wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            boolean left = "left".equals(prefs(this)
                    .getString("v11_edge_side", "right"));
            TextView h = new TextView(this);
            h.setText(left ? "›" : "‹");
            h.setTextColor(Color.WHITE);
            h.setTextSize(18f);
            h.setGravity(Gravity.CENTER);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xCC0F766E);
            bg.setCornerRadius(dp(8));
            h.setBackground(bg);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    dp(V12Settings.drawerSwipeAreaDp(this)), dp(96),
                    overlayType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.CENTER_VERTICAL
                    | (left ? Gravity.LEFT : Gravity.RIGHT);
            h.setOnClickListener(v -> togglePanel());
            h.setOnLongClickListener(v -> { stopSelf(); return true; });
            final float[] touchStart = new float[2];
            h.setOnTouchListener((v, e) -> {
                if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                    touchStart[0] = e.getRawX();
                    touchStart[1] = e.getRawY();
                } else if (e.getAction()
                        == android.view.MotionEvent.ACTION_UP) {
                    float dx = e.getRawX() - touchStart[0];
                    float dy = e.getRawY() - touchStart[1];
                    boolean open = false;
                    if (V12Settings.drawerSwipeHorizontal(this)
                            && Math.abs(dx) > dp(24)
                            && Math.abs(dx) > Math.abs(dy)) open = true;
                    if (V12Settings.drawerSwipeUp(this) && dy < -dp(24))
                        open = true;
                    if (V12Settings.drawerSwipeDown(this) && dy > dp(24))
                        open = true;
                    if (open && panel == null) togglePanel();
                }
                return false;
            });
            handle = h;
            try { wm.addView(handle, lp); }
            catch (Exception e) { stopSelf(); }
        }

        private void togglePanel() {
            if (panel != null) { hidePanel(); return; }
            boolean left = "left".equals(prefs(this)
                    .getString("v11_edge_side", "right"));
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(10), dp(10), dp(10), dp(10));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(V12Settings.drawerBgColor(this));
            bg.setCornerRadius(dp(14));
            box.setBackground(bg);
            TextView title = new TextView(this);
            title.setText(t(this, "MDAuto macros", "ماکروهای MDAuto"));
            title.setTextColor(V12Settings.drawerHeaderColor(this));
            title.setTextSize(V12Settings.drawerTextSizeSp(this) + 1f);
            V12Settings.applyFont(title, "floating");
            box.addView(title);
            ScrollView scroll = new ScrollView(this);
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            int shown = 0;
            for (final Macro m : Store.load(this)) {
                if (!"macro".equals(m.kind)) continue;
                Button b = com.mdauto.Ui.fixButton(new Button(this));
                b.setText((m.enabled ? "▶ " : "○ ") + m.name);
                b.setTextSize(V12Settings.drawerTextSizeSp(this));
                V12Settings.applyFont(b, "floating");
                b.setAllCaps(false);
                b.setOnClickListener(v -> {
                    Map<String, String> vars = new HashMap<>();
                    vars.put("trigger_source", "edge_drawer");
                    vars.put("trigger_type", "drawer");
                    Engine.fireMacro(this, m, vars);
                    hidePanel();
                });
                list.addView(b);
                shown++;
            }
            if (shown == 0) {
                TextView empty = new TextView(this);
                empty.setText(t(this, "No macros yet", "هنوز ماکرویی نیست"));
                empty.setTextColor(0xFF9FB0BC);
                list.addView(empty);
            }
            scroll.addView(list);
            box.addView(scroll, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    com.mdauto.Ui.cappedHeight(this, 360, 0.55f)));
            Button close = com.mdauto.Ui.fixButton(new Button(this));
            close.setText(t(this, "Close", "بستن"));
            close.setOnClickListener(v -> hidePanel());
            box.addView(close);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    com.mdauto.Ui.cappedWidth(this, 260),
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    overlayType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | (V12Settings.drawerShowOnLock(this)
                                    ? WindowManager.LayoutParams
                                            .FLAG_SHOW_WHEN_LOCKED : 0),
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.CENTER_VERTICAL
                    | (left ? Gravity.LEFT : Gravity.RIGHT);
            lp.x = dp(24);
            panel = box;
            try { wm.addView(panel, lp); }
            catch (Exception e) { panel = null; }
            if (panel != null && V12Settings.drawerAutoClose(this)) {
                final View shownPanel = panel;
                new android.os.Handler(android.os.Looper.getMainLooper())
                        .postDelayed(() -> {
                            if (panel == shownPanel) hidePanel();
                        }, V12Settings.drawerAutoCloseSeconds(this)
                                * 1000L);
            }
        }
        private void hidePanel() {
            if (panel != null && wm != null) {
                try { wm.removeView(panel); } catch (Exception ignored) {}
                panel = null;
            }
        }
        @Override public void onDestroy() {
            running = false;
            hidePanel();
            if (handle != null && wm != null) {
                try { wm.removeView(handle); } catch (Exception ignored) {}
                handle = null;
            }
            super.onDestroy();
        }
        @Override public IBinder onBind(Intent intent) { return null; }
    }

    // ---------- notification-bar button bar ----------
    public static final String ACTION_BAR_RUN = "com.mdauto.V11_BAR_RUN";
    public static final int BAR_NOTIFICATION_ID = 11011;

    public static class BarReceiver extends android.content.BroadcastReceiver {
        @Override public void onReceive(Context c, Intent intent) {
            String id = intent.getStringExtra("macro_id");
            Macro m = id == null ? null : Store.byId(c, id);
            if (m != null) {
                Map<String, String> vars = new HashMap<>();
                vars.put("trigger_source", "notification_bar");
                vars.put("trigger_type", "notification_button");
                Engine.fireMacro(c, m, vars);
            }
            showButtonBar(c); // refresh (keeps it persistent)
        }
    }

    /** Persistent notification with up to 3 macro buttons (Android limit
     *  for actions) plus tap-to-open. First enabled macros are used. */
    public static String showButtonBar(Context c) {
        try {
            NotificationManager nm = (NotificationManager)
                    c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return "No notification manager";
            String barPrio = V12Settings.barPriority(c);
            int importance = "high".equals(barPrio)
                    ? NotificationManager.IMPORTANCE_HIGH
                    : "default".equals(barPrio)
                            ? NotificationManager.IMPORTANCE_DEFAULT
                            : NotificationManager.IMPORTANCE_LOW;
            String channel = "mdauto_bar_" + importance;
            if (Build.VERSION.SDK_INT >= 26)
                nm.createNotificationChannel(new NotificationChannel(channel,
                        "MDAuto button bar", importance));
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(c, channel)
                    : new Notification.Builder(c);
            Intent open = new Intent(c, MainActivity.class);
            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT
                    | (Build.VERSION.SDK_INT >= 23
                            ? PendingIntent.FLAG_IMMUTABLE : 0);
            String barText = t(c, "Tap a button to run its macro",
                    "برای اجرای ماکرو روی دکمه بزنید");
            if (V12Settings.barShowCurrentMode(c)) {
                java.util.Set<String> modes = V5.modes(c);
                barText += " · " + t(c, "Mode: ", "حالت: ")
                        + (modes.isEmpty() ? "—"
                                : String.join(", ", modes));
            }
            if (V12Settings.barListMacros(c)) {
                StringBuilder names = new StringBuilder();
                for (Macro m : Store.load(c)) {
                    if (!m.enabled || !"macro".equals(m.kind)) continue;
                    if (names.length() > 0) names.append(", ");
                    names.append(m.name);
                    if (names.length() > 200) break;
                }
                if (names.length() > 0) barText += "\n" + names;
            }
            b.setSmallIcon(V6.notificationIconRes(c))
                    .setContentTitle(t(c, "MDAuto button bar",
                            "نوار دکمه‌های MDAuto"))
                    .setContentText(barText)
                    .setStyle(new Notification.BigTextStyle()
                            .bigText(barText))
                    .setOngoing(true)
                    .setPriority("high".equals(barPrio)
                            ? Notification.PRIORITY_HIGH
                            : "default".equals(barPrio)
                                    ? Notification.PRIORITY_DEFAULT
                                    : Notification.PRIORITY_LOW)
                    .setVisibility(V12Settings.barHideOnLock(c)
                            ? Notification.VISIBILITY_SECRET
                            : Notification.VISIBILITY_PUBLIC)
                    .setShowWhen(!V12Settings.barForceHideIcon(c))
                    .setContentIntent(PendingIntent.getActivity(
                            c, 0, open, piFlags));
            int added = 0;
            for (Macro m : Store.load(c)) {
                if (added >= 3) break;
                if (!m.enabled || !"macro".equals(m.kind)) continue;
                Intent run = new Intent(c, BarReceiver.class);
                run.setAction(ACTION_BAR_RUN);
                run.putExtra("macro_id", m.id);
                String label = m.name.length() > 18
                        ? m.name.substring(0, 18) : m.name;
                b.addAction(0, label, PendingIntent.getBroadcast(
                        c, 11000 + added, run, piFlags));
                added++;
            }
            nm.notify(BAR_NOTIFICATION_ID, b.build());
            prefs(c).edit().putBoolean("v11_button_bar", true).apply();
            return t(c, "Button bar shown (" + added + " macro buttons)",
                    "نوار دکمه‌ها نمایش داده شد (" + added + " دکمه ماکرو)");
        } catch (Exception e) {
            return "Button bar: " + e.getMessage();
        }
    }
    public static String hideButtonBar(Context c) {
        try {
            NotificationManager nm = (NotificationManager)
                    c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(BAR_NOTIFICATION_ID);
        } catch (Exception ignored) {}
        prefs(c).edit().putBoolean("v11_button_bar", false).apply();
        return t(c, "Button bar hidden", "نوار دکمه‌ها پنهان شد");
    }
    public static boolean buttonBarOn(Context c) {
        return prefs(c).getBoolean("v11_button_bar", false);
    }

    // ---------- settings UI block (used by MainActivity) ----------
    public interface Ui {
        View section(String title);
        View text(String s, int size, int color, boolean bold);
        View button(String label, View.OnClickListener click);
        View choice(String label, boolean selected,
                    View.OnClickListener click);
        void add(View v);
        int muted();
        void recreate();
    }

    public static void buildSettingsBlock(final Activity a, final Ui ui) {
        ui.add(ui.section(t(a, "Polling & notifications (v11)",
                "پایش و اعلان‌ها (نسخه ۱۱)")));
        ui.add(ui.text(t(a,
                "How often the monitor checks triggers, the calendar and "
                        + "wait-until conditions. Longer intervals save battery.",
                "فاصله بررسی تریگرها، تقویم و شرط‌های «صبر تا» توسط پایشگر. "
                        + "فاصله بیشتر یعنی مصرف باتری کمتر."),
                13, ui.muted(), false));
        addChoiceRow(a, ui, t(a, "Trigger check", "بررسی تریگر"),
                new int[]{2, 5, 10, 30, 60}, triggerPollSeconds(a),
                v -> prefs(a).edit()
                        .putInt("v11_poll_seconds", v).apply());
        addChoiceRow(a, ui, t(a, "Calendar check (seconds)",
                        "بررسی تقویم (ثانیه)"),
                new int[]{5, 15, 30, 60, 300}, calendarPollSeconds(a),
                v -> prefs(a).edit()
                        .putInt("v11_calendar_poll_seconds", v).apply());
        addChoiceRow(a, ui, t(a, "Wait-until check (ms)",
                        "بررسی «صبر تا» (میلی‌ثانیه)"),
                new int[]{250, 500, 1000, 2000, 5000}, actionPollMs(a),
                v -> prefs(a).edit()
                        .putInt("v11_action_poll_ms", v).apply());
        ui.add(ui.button(toggleLabel(a, notifyOnRun(a),
                        "Notify when a macro runs",
                        "اعلان هنگام اجرای ماکرو"), v -> {
            prefs(a).edit().putBoolean("v11_notify_on_run",
                    !notifyOnRun(a)).apply();
            ui.recreate();
        }));
        ui.add(ui.button(toggleLabel(a, notifyOnError(a),
                        "Notify when a macro errors",
                        "اعلان هنگام خطای ماکرو"), v -> {
            prefs(a).edit().putBoolean("v11_notify_on_error",
                    !notifyOnError(a)).apply();
            ui.recreate();
        }));

        ui.add(ui.section(t(a, "Appearance extras (v11)",
                "ظاهر بیشتر (نسخه ۱۱)")));
        ui.add(ui.button(toggleLabel(a, amoled(a),
                        "AMOLED true-black theme", "تم AMOLED مشکی خالص"),
                v -> {
                    prefs(a).edit().putBoolean("v11_amoled",
                            !amoled(a)).apply();
                    ui.recreate();
                }));
        ui.add(ui.button(toggleLabel(a, dynamicColor(a),
                        "Dynamic colour from wallpaper (Android 12+)",
                        "رنگ پویا از تصویر پس‌زمینه (اندروید ۱۲+)"), v -> {
            prefs(a).edit().putBoolean("v11_dynamic_color",
                    !dynamicColor(a)).apply();
            ui.recreate();
        }));
        String[][] surfaces = {
                {"dashboard", "Dashboard style", "سبک داشبورد"},
                {"editor", "Editor style", "سبک ویرایشگر"},
                {"dialog", "Dialog style", "سبک گفت‌وگو"}};
        for (String[] s : surfaces) {
            final String surface = s[0];
            ui.add(ui.text(t(a, s[1], s[2]), 13, ui.muted(), true));
            com.mdauto.Ui.ButtonBar row =
                    new com.mdauto.Ui.ButtonBar(a);
            String[][] styles = {
                    {"compact", "Compact", "فشرده"},
                    {"comfortable", "Comfortable", "معمولی"},
                    {"spacious", "Spacious", "باز"}};
            for (String[] st : styles) {
                final String value = st[0];
                View ch = ui.choice(t(a, st[1], st[2]),
                        value.equals(surfaceStyle(a, surface)), v -> {
                            prefs(a).edit().putString(
                                    "v11_style_" + surface, value).apply();
                            ui.recreate();
                        });
                row.addView(ch, new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            }
            ui.add(row);
        }

        ui.add(ui.section(t(a, "Edge drawer & button bar (v11)",
                "کشوی لبه و نوار دکمه‌ها (نسخه ۱۱)")));
        ui.add(ui.button(toggleLabel(a, EdgeDrawerService.isRunning(),
                        "Overlay edge drawer", "کشوی لبه شناور"), v -> {
            String r = EdgeDrawerService.toggle(a,
                    !EdgeDrawerService.isRunning());
            Toast.makeText(a, r, Toast.LENGTH_LONG).show();
            ui.recreate();
        }));
        ui.add(ui.button(t(a, "Edge side: ", "سمت لبه: ")
                + ("left".equals(prefs(a).getString("v11_edge_side",
                        "right")) ? t(a, "left", "چپ")
                        : t(a, "right", "راست")), v -> {
            String cur = prefs(a).getString("v11_edge_side", "right");
            prefs(a).edit().putString("v11_edge_side",
                    "left".equals(cur) ? "right" : "left").apply();
            if (EdgeDrawerService.isRunning()) {
                EdgeDrawerService.toggle(a, false);
                EdgeDrawerService.toggle(a, true);
            }
            ui.recreate();
        }));
        ui.add(ui.button(toggleLabel(a, buttonBarOn(a),
                        "Notification-bar button bar",
                        "نوار دکمه‌ها در اعلان‌ها"), v -> {
            String r = buttonBarOn(a) ? hideButtonBar(a)
                    : showButtonBar(a);
            Toast.makeText(a, r, Toast.LENGTH_LONG).show();
            ui.recreate();
        }));

        ui.add(ui.section(t(a, "Secure variables (v11)",
                "متغیرهای امن (نسخه ۱۱)")));
        List<String> secure = Vars.secureNames(a);
        ui.add(ui.text(secure.isEmpty()
                ? t(a, "No secure variables. Mark one below; its value is "
                        + "stored encrypted (Android Keystore) and removed "
                        + "from the plain variables file.",
                        "متغیر امنی نیست. پایین یکی را مشخص کنید؛ مقدارش "
                        + "رمزگذاری‌شده (Keystore اندروید) ذخیره و از فایل "
                        + "متغیرهای ساده حذف می‌شود.")
                : t(a, "Secure: ", "امن: ") + join(secure),
                13, ui.muted(), false));
        for (final String name : Vars.all(a).keySet()) {
            final boolean isSec = Vars.isSecure(a, name);
            ui.add(ui.button((isSec ? "🔒 " : "○ ") + name + " — "
                    + (isSec ? t(a, "make plain", "ساده شود")
                            : t(a, "make secure", "امن شود")), v -> {
                if (isSec) Vars.unmarkSecure(a, name);
                else Vars.markSecure(a, name);
                ui.recreate();
            }));
        }
    }

    private interface IntSetter { void set(int v); }
    private static void addChoiceRow(final Activity a, final Ui ui,
                                     String label, int[] values, int current,
                                     final IntSetter setter) {
        ui.add(ui.text(label, 13, ui.muted(), true));
        com.mdauto.Ui.ButtonBar row = new com.mdauto.Ui.ButtonBar(a);
        for (final int v : values) {
            View ch = ui.choice(String.valueOf(v), v == current, click -> {
                setter.set(v);
                ui.recreate();
            });
            row.addView(ch, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
        ui.add(row);
    }
    private static String toggleLabel(Context c, boolean on, String en,
                                      String faText) {
        return (on ? "● " : "○ ") + t(c, en, faText);
    }
    private static String join(List<String> items) {
        StringBuilder sb = new StringBuilder();
        for (String s : items) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(s);
        }
        return sb.toString();
    }

    /** Permission-centre extra rows (used by MainActivity). */
    public static void buildPermissionRows(final Activity a, final Ui ui) {
        ui.add(ui.section(t(a, "More access (v11)", "دسترسی‌های بیشتر (نسخه ۱۱)")));
        ui.add(ui.button(statusLabel(a, allFilesGranted(a),
                "All-files access", "دسترسی به همه فایل‌ها"), v -> {
            try { a.startActivity(allFilesIntent(a)); }
            catch (Exception e) { openAppDetails(a); }
        }));
        ui.add(ui.button(statusLabel(a, bgLocationGranted(a),
                "Background location (step-by-step)",
                "مکان‌یابی پس‌زمینه (مرحله‌ای)"),
                v -> requestBgLocation(a, 8111)));
        int adbCount = 0;
        for (String p : ADB_PERMS) if (adbGranted(a, p)) adbCount++;
        ui.add(ui.button((adbCount == ADB_PERMS.length ? "● " : "○ ")
                + t(a, "ADB grants (" + adbCount + "/" + ADB_PERMS.length
                        + ") — commands",
                        "مجوزهای ADB (" + adbCount + "/" + ADB_PERMS.length
                                + ") — دستورها"),
                v -> showAdbDialog(a)));
        ui.add(ui.button((shizukuInstalled(a) ? "● " : "○ ")
                + "Shizuku — " + (rishPresent()
                        ? t(a, "rish found", "rish پیدا شد")
                        : t(a, "status & guidance", "وضعیت و راهنما")),
                v -> showShizukuDialog(a)));
        ui.add(ui.button(statusLabel(a, ignoringBattery(a),
                "Battery optimisation exemption (direct dialog)",
                "معافیت بهینه‌سازی باتری (گفت‌وگوی مستقیم)"), v -> {
            try { a.startActivity(batteryIntent(a)); }
            catch (Exception e) { openAppDetails(a); }
        }));
        ui.add(ui.button(statusLabel(a, deviceAdminActive(a),
                "Device admin (add / status)", "مدیر دستگاه (افزودن / وضعیت)"),
                v -> {
                    try { a.startActivity(deviceAdminIntent(a)); }
                    catch (Exception e) { openAppDetails(a); }
                }));
    }
    private static String statusLabel(Context c, boolean on, String en,
                                      String faText) {
        return (on ? "● " : "○ ") + t(c, en, faText)
                + (on ? "" : t(c, " — tap to grant", " — برای فعال‌سازی بزنید"));
    }

    public static String localeNote() {
        return Locale.getDefault().getLanguage();
    }
}
