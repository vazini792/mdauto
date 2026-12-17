package com.mdauto;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * MDAuto v12 module D2: settings depth + permission-wizard additions.
 *
 * Covers the feasible partial/absent settings from the deep audit
 * (audit-part-c-ui-settings-libs.md §3): global polling rates,
 * trigger/action option screens, notification options, the satellite
 * option sets for the edge drawer (12 rows) and notification bar
 * (9 rows), email retry/notify, editor/general partials, a
 * translations page, and per-item font choice. Own keys (v12_*),
 * own wording; the reference pattern (which options exist and their
 * conservative defaults) was studied, nothing copied.
 *
 * Integrator hooks:
 *  - UI: call buildSettingsBlock(activity, ui) from the settings
 *    screen and buildPermissionRows(activity, ui) from the
 *    permission centre / wizard, reusing the existing V11.Ui bridge.
 *  - Engine: read values through the public getters below (polling
 *    rates for MonitorService, notify flags, drawer/bar options for
 *    V11.EdgeDrawerService / showButtonBar, fontFor/applyFont for
 *    per-surface text). Settings are stored immediately; a getter
 *    nobody calls yet is still a real, persisted user setting, but
 *    only wired getters change behaviour — see the delivery report
 *    for which are already read vs awaiting the one-line hook.
 *  - Manifest additions live in libs/V12D-MANIFEST-SNIPPET.xml.
 */
public final class V12Settings {
    private V12Settings() {}

    public static final String PREFS = "mdauto_ui";

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
    private static String t(Context c, String en, String fa) {
        return V11.t(c, en, fa);
    }

    // ================= setting descriptors =================
    // type: 0 bool, 1 int choice, 2 string choice, 3 free text
    public static final class Setting {
        public final String sectionEn, sectionFa, key;
        public final int type;
        public final String def;
        public final String labelEn, labelFa;
        public final String[] options; // choices, or null
        Setting(String sEn, String sFa, String key, int type,
                String def, String en, String fa, String[] options) {
            this.sectionEn = sEn; this.sectionFa = sFa;
            this.key = key; this.type = type; this.def = def;
            this.labelEn = en; this.labelFa = fa;
            this.options = options;
        }
    }

    private static final List<Setting> SETTINGS = new ArrayList<>();
    private static void bool(String sEn, String sFa, String key,
            boolean def, String en, String fa) {
        SETTINGS.add(new Setting(sEn, sFa, key, 0,
                String.valueOf(def), en, fa, null));
    }
    private static void ichoice(String sEn, String sFa, String key,
            int def, String en, String fa, int... values) {
        String[] o = new String[values.length];
        for (int i = 0; i < values.length; i++)
            o[i] = String.valueOf(values[i]);
        SETTINGS.add(new Setting(sEn, sFa, key, 1,
                String.valueOf(def), en, fa, o));
    }
    private static void schoice(String sEn, String sFa, String key,
            String def, String en, String fa, String... values) {
        SETTINGS.add(new Setting(sEn, sFa, key, 2, def, en, fa,
                values));
    }
    private static void text(String sEn, String sFa, String key,
            String def, String en, String fa) {
        SETTINGS.add(new Setting(sEn, sFa, key, 3, def, en, fa,
                null));
    }

    private static final String POLL_EN = "Polling rates (v12)";
    private static final String POLL_FA = "نرخ‌های پایش (نسخه ۱۲)";
    private static final String TRIG_EN = "Trigger options (v12)";
    private static final String TRIG_FA = "گزینه‌های تریگر (نسخه ۱۲)";
    private static final String ACT_EN = "Action options (v12)";
    private static final String ACT_FA = "گزینه‌های اکشن (نسخه ۱۲)";
    private static final String NOTIF_EN = "Notification options (v12)";
    private static final String NOTIF_FA = "گزینه‌های اعلان (نسخه ۱۲)";
    private static final String DRAWER_EN = "Edge drawer options (v12)";
    private static final String DRAWER_FA = "گزینه‌های کشوی لبه (نسخه ۱۲)";
    private static final String BAR_EN = "Notification bar options (v12)";
    private static final String BAR_FA = "گزینه‌های نوار اعلان (نسخه ۱۲)";
    private static final String EMAIL_EN = "Email options (v12)";
    private static final String EMAIL_FA = "گزینه‌های ایمیل (نسخه ۱۲)";
    private static final String GEN_EN = "Editor & general (v12)";
    private static final String GEN_FA = "ویرایشگر و عمومی (نسخه ۱۲)";

    static {
        // ---- global polling rates (largest partial block) ----
        ichoice(POLL_EN, POLL_FA, "v12_poll_location_s", 600,
                "Location update rate (seconds)",
                "نرخ به‌روزرسانی مکان (ثانیه)",
                60, 300, 600, 900, 1800);
        ichoice(POLL_EN, POLL_FA, "v12_poll_weather_min", 30,
                "Weather update rate (minutes)",
                "نرخ به‌روزرسانی آب‌وهوا (دقیقه)", 15, 30, 60, 120);
        ichoice(POLL_EN, POLL_FA, "v12_poll_wifi_scan_s", 2,
                "Wi-Fi background scan rate (seconds)",
                "نرخ اسکن پس‌زمینه Wi-Fi (ثانیه)", 2, 5, 10, 30);
        ichoice(POLL_EN, POLL_FA, "v12_poll_cell_s", 5,
                "Cell tower update rate (seconds)",
                "نرخ به‌روزرسانی دکل سلولی (ثانیه)", 5, 15, 30, 60);
        bool(POLL_EN, POLL_FA, "v12_cell_use_alarm", false,
                "Cell tower check uses an alarm",
                "بررسی دکل سلولی با آلارم انجام شود");
        ichoice(POLL_EN, POLL_FA, "v12_poll_data_used_min", 15,
                "Data-used poll (minutes)",
                "بررسی مصرف داده (دقیقه)", 5, 15, 30, 60);
        bool(POLL_EN, POLL_FA, "v12_data_used_use_alarm", true,
                "Data-used check uses an alarm",
                "بررسی مصرف داده با آلارم انجام شود");
        ichoice(POLL_EN, POLL_FA, "v12_poll_screen_content_s", 2,
                "Read-screen-contents rate (seconds)",
                "نرخ خواندن محتوای صفحه (ثانیه)", 1, 2, 5, 10);
        ichoice(POLL_EN, POLL_FA, "v12_poll_screenshot_content_s", 2,
                "Read-screenshot-contents rate (seconds)",
                "نرخ خواندن محتوای اسکرین‌شات (ثانیه)", 1, 2, 5, 10);
        ichoice(POLL_EN, POLL_FA, "v12_poll_activity_s", 120,
                "Activity recognition rate (seconds)",
                "نرخ تشخیص فعالیت (ثانیه)", 30, 60, 120, 300);
        ichoice(POLL_EN, POLL_FA, "v12_poll_light_bg_s", 0,
                "Light sensor background rate (seconds, 0 = off)",
                "نرخ حسگر نور در پس‌زمینه (ثانیه، ۰ = خاموش)",
                0, 5, 15, 30);

        // ---- trigger option screens ----
        ichoice(TRIG_EN, TRIG_FA, "v12_shake_sensitivity", 3,
                "Shake sensitivity (1-5)", "حساسیت تکان (۱ تا ۵)",
                1, 2, 3, 4, 5);
        schoice(TRIG_EN, TRIG_FA, "v12_shake_frequency", "normal",
                "Shake detection frequency", "فرکانس تشخیص تکان",
                "normal", "fast", "fastest");
        bool(TRIG_EN, TRIG_FA, "v12_shake_screen_off", false,
                "Shake works with screen off",
                "تکان با صفحه خاموش هم کار کند");
        bool(TRIG_EN, TRIG_FA, "v12_shake_vibrate", true,
                "Vibrate when shake is detected",
                "هنگام تشخیص تکان بلرزد");
        bool(TRIG_EN, TRIG_FA, "v12_flip_screen_off", false,
                "Flip-device works with screen off",
                "چرخاندن دستگاه با صفحه خاموش هم کار کند");
        bool(TRIG_EN, TRIG_FA, "v12_flip_vibrate", true,
                "Vibrate when flip is detected",
                "هنگام تشخیص چرخش بلرزد");
        bool(TRIG_EN, TRIG_FA, "v12_proximity_screen_off", false,
                "Proximity works with screen off",
                "حسگر مجاورت با صفحه خاموش هم کار کند");
        ichoice(TRIG_EN, TRIG_FA, "v12_power_button_timeout_ms",
                3500, "Power-button sequence window (ms)",
                "پنجره توالی دکمه پاور (میلی‌ثانیه)",
                1000, 2000, 3500, 5000);
        bool(TRIG_EN, TRIG_FA, "v12_volume_alt_config", false,
                "Volume-button alternative configuration",
                "پیکربندی جایگزین دکمه صدا");
        bool(TRIG_EN, TRIG_FA, "v12_media_button_pass_through",
                true, "Pass unhandled media buttons through",
                "دکمه‌های رسانه‌ای مدیریت‌نشده عبور کنند");
        bool(TRIG_EN, TRIG_FA, "v12_sms_use_inbox", false,
                "SMS trigger reads the inbox",
                "تریگر پیامک صندوق ورودی را بخواند");
        bool(TRIG_EN, TRIG_FA, "v12_widget_vibrate", false,
                "Widget button vibrates on press",
                "دکمه ویجت هنگام فشردن بلرزد");
        bool(TRIG_EN, TRIG_FA, "v12_dont_read_screen_fg", false,
                "Do not read screen while MDAuto is in foreground",
                "وقتی MDAuto جلوست صفحه خوانده نشود");
        bool(TRIG_EN, TRIG_FA, "v12_dont_read_screenshot_fg",
                false,
                "Do not read screenshots while MDAuto is foreground",
                "وقتی MDAuto جلوست اسکرین‌شات خوانده نشود");
        schoice(TRIG_EN, TRIG_FA, "v12_weather_location_mode",
                "auto", "Weather location mode",
                "حالت مکان آب‌وهوا", "auto", "manual");
        text(TRIG_EN, TRIG_FA, "v12_weather_location", "",
                "Weather location (lat,lon)",
                "مکان آب‌وهوا (عرض،طول)");
        schoice(TRIG_EN, TRIG_FA, "v12_sunrise_location_mode",
                "auto", "Sunrise/sunset location mode",
                "حالت مکان طلوع/غروب", "auto", "manual");
        text(TRIG_EN, TRIG_FA, "v12_sunrise_location", "",
                "Sunrise/sunset location (lat,lon)",
                "مکان طلوع/غروب (عرض،طول)");
        bool(TRIG_EN, TRIG_FA, "v12_app_launched_legacy", false,
                "Legacy app-launched detection",
                "تشخیص قدیمی اجرای برنامه");
        bool(TRIG_EN, TRIG_FA, "v12_facing_screen_off", false,
                "Device-facing constraint works with screen off",
                "محدودیت جهت دستگاه با صفحه خاموش هم کار کند");

        // ---- action option screens ----
        schoice(ACT_EN, ACT_FA, "v12_rear_camera_resolution",
                "auto", "Rear camera resolution",
                "وضوح دوربین پشتی", "auto", "max", "1920x1080",
                "1280x720", "640x480");
        schoice(ACT_EN, ACT_FA, "v12_front_camera_resolution",
                "auto", "Front camera resolution",
                "وضوح دوربین جلو", "auto", "max", "1920x1080",
                "1280x720", "640x480");
        ichoice(ACT_EN, ACT_FA, "v12_upload_photo_retry_min", 5,
                "Upload-photo retry period (minutes)",
                "فاصله تلاش دوباره بارگذاری عکس (دقیقه)",
                1, 5, 15, 30);
        bool(ACT_EN, ACT_FA, "v12_upload_photo_notify_success",
                true, "Notify when photo upload succeeds",
                "موفقیت بارگذاری عکس اعلان شود");
        bool(ACT_EN, ACT_FA, "v12_upload_photo_notify_failure",
                true, "Notify when photo upload fails",
                "شکست بارگذاری عکس اعلان شود");
        ichoice(ACT_EN, ACT_FA, "v12_share_location_retry_min", 5,
                "Share-location retry period (minutes)",
                "فاصله تلاش دوباره اشتراک مکان (دقیقه)",
                1, 5, 15, 30);
        bool(ACT_EN, ACT_FA, "v12_share_location_notify_success",
                true, "Notify when location share succeeds",
                "موفقیت اشتراک مکان اعلان شود");
        bool(ACT_EN, ACT_FA, "v12_share_location_notify_failure",
                true, "Notify when location share fails",
                "شکست اشتراک مکان اعلان شود");
        bool(ACT_EN, ACT_FA, "v12_hidden_mic_recording", false,
                "Hidden microphone recording (no UI)",
                "ضبط مخفی میکروفون (بدون رابط)");
        bool(ACT_EN, ACT_FA, "v12_udp_notify_failure", true,
                "Notify when a UDP command fails",
                "شکست دستور UDP اعلان شود");
        text(ACT_EN, ACT_FA, "v12_tts_engine", "",
                "Text-to-speech engine package (empty = default)",
                "پکیج موتور تبدیل متن به گفتار (خالی = پیش‌فرض)");
        bool(ACT_EN, ACT_FA, "v12_notification_prevent_grouping",
                false, "Prevent Android grouping notifications",
                "از گروه‌بندی اعلان‌ها توسط اندروید جلوگیری شود");
        bool(ACT_EN, ACT_FA, "v12_notification_conversation_style",
                false, "Conversation style notifications",
                "اعلان‌ها به سبک گفت‌وگو");

        // ---- notification options ----
        bool(NOTIF_EN, NOTIF_FA, "v12_show_location_warning", true,
                "Warn when location services are off",
                "وقتی سرویس مکان خاموش است هشدار بده");

        // ---- edge drawer satellite options ----
        ichoice(DRAWER_EN, DRAWER_FA, "v12_drawer_swipe_area_dp",
                24, "Swipe area width (dp)",
                "پهنای ناحیه کشیدن (dp)", 16, 24, 32, 48);
        bool(DRAWER_EN, DRAWER_FA, "v12_drawer_swipe_horizontal",
                true, "Swipe horizontally to open",
                "با کشیدن افقی باز شود");
        bool(DRAWER_EN, DRAWER_FA, "v12_drawer_swipe_up", false,
                "Swipe up to open", "با کشیدن به بالا باز شود");
        bool(DRAWER_EN, DRAWER_FA, "v12_drawer_swipe_down", false,
                "Swipe down to open", "با کشیدن به پایین باز شود");
        bool(DRAWER_EN, DRAWER_FA, "v12_drawer_auto_close", false,
                "Auto-close the drawer", "کشو خودکار بسته شود");
        ichoice(DRAWER_EN, DRAWER_FA,
                "v12_drawer_auto_close_timeout_s", 5,
                "Auto-close timeout (seconds)",
                "مهلت بستن خودکار (ثانیه)", 3, 5, 10, 30);
        bool(DRAWER_EN, DRAWER_FA, "v12_drawer_show_on_lock", true,
                "Show drawer on lock screen",
                "کشو روی صفحه قفل نمایش داده شود");
        ichoice(DRAWER_EN, DRAWER_FA, "v12_drawer_text_size_sp",
                14, "Drawer text size (sp)",
                "اندازه متن کشو (sp)", 12, 14, 16, 18);
        schoice(DRAWER_EN, DRAWER_FA, "v12_drawer_bg_color",
                "#F2182028", "Drawer background colour",
                "رنگ پس‌زمینه کشو", "#F2182028", "#F2000000",
                "#F2FFFFFF", "#F20F766E", "#F21D4ED8");
        schoice(DRAWER_EN, DRAWER_FA, "v12_drawer_header_color",
                "#FF2EC4B6", "Drawer header colour",
                "رنگ سربرگ کشو", "#FF2EC4B6", "#FFFFFFFF",
                "#FF0F766E", "#FFF59E0B", "#FFEF4444");

        // ---- notification bar satellite options ----
        bool(BAR_EN, BAR_FA, "v12_bar_show_current_mode", false,
                "Show current mode in the bar",
                "حالت فعلی در نوار نمایش داده شود");
        bool(BAR_EN, BAR_FA, "v12_bar_list_macros", false,
                "List macros in the bar notification",
                "ماکروها در اعلان نوار فهرست شوند");
        bool(BAR_EN, BAR_FA, "v12_bar_hide_on_lock", false,
                "Hide bar on lock screen",
                "نوار روی صفحه قفل پنهان شود");
        bool(BAR_EN, BAR_FA, "v12_bar_force_hide_icon", false,
                "Force-hide the bar icon",
                "آیکن نوار به‌زور پنهان شود");
        schoice(BAR_EN, BAR_FA, "v12_bar_priority", "low",
                "Bar notification priority", "اولویت اعلان نوار",
                "low", "default", "high");

        // ---- email satellite options ----
        ichoice(EMAIL_EN, EMAIL_FA, "v12_email_retry_min", 5,
                "Send-email retry period (minutes)",
                "فاصله تلاش دوباره ارسال ایمیل (دقیقه)",
                1, 5, 15, 30);
        bool(EMAIL_EN, EMAIL_FA, "v12_email_notify_success", true,
                "Notify when email sends",
                "ارسال ایمیل اعلان شود");
        bool(EMAIL_EN, EMAIL_FA, "v12_email_notify_failure", true,
                "Notify when email fails",
                "شکست ایمیل اعلان شود");
        bool(EMAIL_EN, EMAIL_FA, "v12_email_use_password", false,
                "Use a password for the mail account",
                "برای حساب ایمیل گذرواژه استفاده شود");
        text(EMAIL_EN, EMAIL_FA, "v12_imap_pop3_servers", "",
                "IMAP/POP3 servers (host:port, comma-separated)",
                "سرورهای IMAP/POP3 (میزبان:پورت، با کاما)");

        // ---- editor & general partials ----
        schoice(GEN_EN, GEN_FA, "v12_magic_brackets", "{}",
                "Magic-text default brackets",
                "براکت پیش‌فرض متن جادویی", "{}", "[]", "()");
        bool(GEN_EN, GEN_FA, "v12_long_press_configure", true,
                "Long-press an item to configure it",
                "فشردن طولانی آیتم برای پیکربندی");
        bool(GEN_EN, GEN_FA, "v12_new_macro_empty_trigger", false,
                "New macro starts with an empty trigger",
                "ماکروی جدید با تریگر خالی شروع شود");
        bool(GEN_EN, GEN_FA, "v12_new_macro_empty_action", false,
                "New macro starts with an empty action",
                "ماکروی جدید با اکشن خالی شروع شود");
        bool(GEN_EN, GEN_FA, "v12_show_root", true,
                "Show root options", "گزینه‌های روت نمایش داده شوند");
        bool(GEN_EN, GEN_FA, "v12_keep_accessibility_running",
                false, "Keep accessibility service running",
                "سرویس دسترس‌پذیری در حال اجرا نگه داشته شود");
        text(GEN_EN, GEN_FA, "v12_http_server_port", "8080",
                "HTTP server port", "پورت سرور HTTP");
        ichoice(GEN_EN, GEN_FA, "v12_http_timeout_s", 10,
                "HTTP server request/response timeout (seconds)",
                "مهلت درخواست/پاسخ سرور HTTP (ثانیه)", 5, 10, 30);
        bool(GEN_EN, GEN_FA, "v12_http_allow_logs", false,
                "HTTP server may serve logs",
                "سرور HTTP اجازه ارائه گزارش‌ها را داشته باشد");
        bool(GEN_EN, GEN_FA, "v12_auto_translate_templates", true,
                "Auto-translate templates",
                "قالب‌ها خودکار ترجمه شوند");
    }

    public static List<Setting> settings() { return SETTINGS; }
    public static int settingCount() { return SETTINGS.size(); }

    // ================= typed getters (engine-facing) =================
    public static boolean bool(Context c, String key, boolean def) {
        return prefs(c).getBoolean(key, def);
    }
    public static int integer(Context c, String key, int def) {
        return prefs(c).getInt(key, def);
    }
    public static String str(Context c, String key, String def) {
        String v = prefs(c).getString(key, def);
        return v == null ? def : v;
    }

    // Polling rates (MonitorService hooks).
    public static int locationPollSeconds(Context c) {
        return integer(c, "v12_poll_location_s", 600);
    }
    public static int weatherPollMinutes(Context c) {
        return integer(c, "v12_poll_weather_min", 30);
    }
    public static int wifiScanSeconds(Context c) {
        return integer(c, "v12_poll_wifi_scan_s", 2);
    }
    public static int cellTowerSeconds(Context c) {
        return integer(c, "v12_poll_cell_s", 5);
    }
    public static boolean cellUseAlarm(Context c) {
        return bool(c, "v12_cell_use_alarm", false);
    }
    public static int dataUsedPollMinutes(Context c) {
        return integer(c, "v12_poll_data_used_min", 15);
    }
    public static boolean dataUsedUseAlarm(Context c) {
        return bool(c, "v12_data_used_use_alarm", true);
    }
    public static int screenContentSeconds(Context c) {
        return integer(c, "v12_poll_screen_content_s", 2);
    }
    public static int screenshotContentSeconds(Context c) {
        return integer(c, "v12_poll_screenshot_content_s", 2);
    }
    public static int activityRecognitionSeconds(Context c) {
        return integer(c, "v12_poll_activity_s", 120);
    }
    public static int lightSensorBgSeconds(Context c) {
        return integer(c, "v12_poll_light_bg_s", 0);
    }

    // Notification / email / action notify flags.
    public static boolean showLocationWarning(Context c) {
        return bool(c, "v12_show_location_warning", true);
    }
    public static boolean emailNotifySuccess(Context c) {
        return bool(c, "v12_email_notify_success", true);
    }
    public static boolean emailNotifyFailure(Context c) {
        return bool(c, "v12_email_notify_failure", true);
    }
    public static int emailRetryMinutes(Context c) {
        return integer(c, "v12_email_retry_min", 5);
    }
    public static boolean udpNotifyFailure(Context c) {
        return bool(c, "v12_udp_notify_failure", true);
    }
    public static boolean hiddenMicRecording(Context c) {
        return bool(c, "v12_hidden_mic_recording", false);
    }
    public static String ttsEngine(Context c) {
        return str(c, "v12_tts_engine", "");
    }

    // Edge drawer satellite options (V11.EdgeDrawerService hooks).
    public static int drawerSwipeAreaDp(Context c) {
        return integer(c, "v12_drawer_swipe_area_dp", 24);
    }
    public static boolean drawerSwipeHorizontal(Context c) {
        return bool(c, "v12_drawer_swipe_horizontal", true);
    }
    public static boolean drawerSwipeUp(Context c) {
        return bool(c, "v12_drawer_swipe_up", false);
    }
    public static boolean drawerSwipeDown(Context c) {
        return bool(c, "v12_drawer_swipe_down", false);
    }
    public static boolean drawerAutoClose(Context c) {
        return bool(c, "v12_drawer_auto_close", false);
    }
    public static int drawerAutoCloseSeconds(Context c) {
        return integer(c, "v12_drawer_auto_close_timeout_s", 5);
    }
    public static boolean drawerShowOnLock(Context c) {
        return bool(c, "v12_drawer_show_on_lock", true);
    }
    public static int drawerTextSizeSp(Context c) {
        return integer(c, "v12_drawer_text_size_sp", 14);
    }
    public static int drawerBgColor(Context c) {
        return parseColor(str(c, "v12_drawer_bg_color", "#F2182028"),
                0xF2182028);
    }
    public static int drawerHeaderColor(Context c) {
        return parseColor(
                str(c, "v12_drawer_header_color", "#FF2EC4B6"),
                0xFF2EC4B6);
    }

    // Notification bar satellite options (V11.showButtonBar hooks).
    public static boolean barShowCurrentMode(Context c) {
        return bool(c, "v12_bar_show_current_mode", false);
    }
    public static boolean barListMacros(Context c) {
        return bool(c, "v12_bar_list_macros", false);
    }
    public static boolean barHideOnLock(Context c) {
        return bool(c, "v12_bar_hide_on_lock", false);
    }
    public static boolean barForceHideIcon(Context c) {
        return bool(c, "v12_bar_force_hide_icon", false);
    }
    public static String barPriority(Context c) {
        return str(c, "v12_bar_priority", "low");
    }

    public static boolean autoTranslateTemplates(Context c) {
        return bool(c, "v12_auto_translate_templates", true);
    }
    public static String magicBrackets(Context c) {
        return str(c, "v12_magic_brackets", "{}");
    }
    public static int httpServerPort(Context c) {
        try {
            int p = Integer.parseInt(
                    str(c, "v12_http_server_port", "8080").trim());
            return p >= 1024 && p <= 65535 ? p : 8080;
        } catch (Exception e) {
            return 8080;
        }
    }

    private static int parseColor(String s, int def) {
        try {
            return (int) Long.parseLong(
                    s.replace("#", "").trim(), 16);
        } catch (Exception e) {
            return def;
        }
    }

    // ================= per-item fonts =================
    public static final String[] FONT_SURFACES = {
            "dashboard", "editor", "dialog", "scene", "floating",
            "terminal"};
    public static final String[] FONT_CHOICES = {
            "default", "sans", "serif", "mono"};

    /** Font choice for one surface; "default" falls back to the
     *  global v8 font choice. */
    public static String fontFor(Context c, String surface) {
        String v = str(c, "v12_font_" + surface, "default");
        for (String f : FONT_CHOICES) if (f.equals(v)) return v;
        return "default";
    }

    public static Typeface typefaceFor(Context c, String surface) {
        String f = fontFor(c, surface);
        if ("sans".equals(f)) return Typeface.SANS_SERIF;
        if ("serif".equals(f)) return Typeface.SERIF;
        if ("mono".equals(f)) return Typeface.MONOSPACE;
        return Typeface.DEFAULT;
    }

    public static void applyFont(TextView v, String surface) {
        if (v != null) v.setTypeface(
                typefaceFor(v.getContext(), surface));
    }

    // ================= translations page =================
    /** Language rows for the translations page: code, name, and the
     *  honest coverage note (fa/en are the authored languages; the
     *  other 34 are dictionary-based and need native review). */
    public static List<String[]> translationRows(Context c) {
        List<String[]> out = new ArrayList<>();
        for (String[] lang : SettingsExtras.LANGUAGES) {
            boolean authored = "fa".equals(lang[0])
                    || lang[0].startsWith("en");
            out.add(new String[]{lang[0], lang[1], authored
                    ? t(c, "authored", "تألیفی")
                    : t(c, "dictionary-based, needs native review",
                            "واژه‌نامه‌ای، نیازمند بازبینی بومی")});
        }
        return out;
    }

    public static void showTranslations(final Activity a) {
        StringBuilder sb = new StringBuilder();
        sb.append(t(a,
                "MDAuto ships 36 languages with equal key depth. "
                        + "Persian and English are authored; the "
                        + "other translations are dictionary-based "
                        + "and still need native review. New v12 "
                        + "screens are Persian/English text and fall "
                        + "back to those languages.\n\n",
                "MDAuto ‏۳۶ زبان با عمق کلید برابر دارد. فارسی و "
                        + "انگلیسی تألیفی‌اند؛ بقیه واژه‌نامه‌ای و "
                        + "نیازمند بازبینی بومی‌اند. صفحه‌های جدید "
                        + "نسخه ۱۲ فارسی/انگلیسی‌اند و به همین دو "
                        + "زبان برمی‌گردند.\n\n"));
        for (String[] row : translationRows(a))
            sb.append(row[0]).append("  ").append(row[1])
                    .append(" — ").append(row[2]).append('\n');
        new AlertDialog.Builder(a)
                .setTitle(t(a, "Translations", "ترجمه‌ها"))
                .setMessage(sb.toString())
                .setPositiveButton(t(a, "OK", "باشه"), null)
                .show();
    }

    // ================= settings UI block =================
    public static void buildSettingsBlock(final Activity a,
            final V11.Ui ui) {
        String currentSection = null;
        for (final Setting s : SETTINGS) {
            // v13: deprecated/infeasible keys are hidden rather
            // than shown as working switches (Gmail password
            // satellite + hidden microphone recording).
            if ("v12_email_use_password".equals(s.key)
                    || "v12_hidden_mic_recording".equals(s.key))
                continue;
            if (!s.sectionEn.equals(currentSection)) {
                currentSection = s.sectionEn;
                ui.add(ui.section(t(a, s.sectionEn, s.sectionFa)));
            }
            addSettingRow(a, ui, s);
        }

        ui.add(ui.section(t(a, "Translations (v12)",
                "ترجمه‌ها (نسخه ۱۲)")));
        ui.add(ui.button(t(a, "Translation coverage (36 languages)",
                "پوشش ترجمه‌ها (۳۶ زبان)"),
                v -> showTranslations(a)));

        ui.add(ui.section(t(a, "Font per item (v12)",
                "قلم برای هر بخش (نسخه ۱۲)")));
        String[][] surfaces = {
                {"dashboard", "Dashboard font", "قلم داشبورد"},
                {"editor", "Editor font", "قلم ویرایشگر"},
                {"dialog", "Dialog font", "قلم گفت‌وگو"},
                {"scene", "Scene font", "قلم صحنه"},
                {"floating", "Floating text font",
                        "قلم متن شناور"},
                {"terminal", "Terminal font", "قلم ترمینال"}};
        for (String[] sf : surfaces) {
            final String surface = sf[0];
            ui.add(ui.text(t(a, sf[1], sf[2]), 13, ui.muted(),
                    true));
            Ui.ButtonBar row = new Ui.ButtonBar(a);
            for (final String choice : FONT_CHOICES) {
                ViewHolder.addChoice(a, ui, row, choice,
                        choice.equals(fontFor(a, surface)), v -> {
                            prefs(a).edit().putString(
                                    "v12_font_" + surface, choice)
                                    .apply();
                            ui.recreate();
                        });
            }
            ui.add(row);
        }
    }

    /** Small helper so choice rows share V11's layout pattern. */
    private static final class ViewHolder {
        static void addChoice(Activity a, V11.Ui ui,
                Ui.ButtonBar row, String label, boolean selected,
                android.view.View.OnClickListener click) {
            android.view.View ch = ui.choice(label, selected, click);
            row.addView(ch, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
    }

    private static void addSettingRow(final Activity a,
            final V11.Ui ui, final Setting s) {
        String label = t(a, s.labelEn, s.labelFa);
        if (s.type == 0) {
            boolean on = bool(a, s.key,
                    Boolean.parseBoolean(s.def));
            ui.add(ui.button((on ? "● " : "○ ") + label, v -> {
                prefs(a).edit().putBoolean(s.key,
                        !bool(a, s.key,
                                Boolean.parseBoolean(s.def)))
                        .apply();
                ui.recreate();
            }));
        } else if (s.type == 3) {
            final String cur = str(a, s.key, s.def);
            ui.add(ui.button(label + ": "
                    + (cur.isEmpty() ? "—" : cur), v -> {
                final EditText input = new EditText(a);
                input.setText(cur);
                new AlertDialog.Builder(a)
                        .setTitle(label)
                        .setView(input)
                        .setPositiveButton(t(a, "Save", "ذخیره"),
                                (d, w) -> {
                                    prefs(a).edit().putString(
                                            s.key, input.getText()
                                                    .toString()
                                                    .trim())
                                            .apply();
                                    ui.recreate();
                                })
                        .setNegativeButton(
                                t(a, "Cancel", "لغو"), null)
                        .show();
            }));
        } else {
            ui.add(ui.text(label, 13, ui.muted(), true));
            Ui.ButtonBar row = new Ui.ButtonBar(a);
            String cur = s.type == 1
                    ? String.valueOf(integer(a, s.key,
                            Integer.parseInt(s.def)))
                    : str(a, s.key, s.def);
            for (final String opt : s.options) {
                ViewHolder.addChoice(a, ui, row, opt,
                        opt.equals(cur), v -> {
                            if (s.type == 1)
                                prefs(a).edit().putInt(s.key,
                                        Integer.parseInt(opt))
                                        .apply();
                            else
                                prefs(a).edit()
                                        .putString(s.key, opt)
                                        .apply();
                            ui.recreate();
                        });
            }
            ui.add(row);
        }
    }

    // ================= permission wizard additions =================
    // Declared-but-never-requested runtime permissions (audit part A
    // partial pattern) plus feasible special-access rows. Rows the
    // centre already has should be de-duplicated by the integrator.
    private static final String[][] RUNTIME_PERMS = {
            {"android.permission.ANSWER_PHONE_CALLS",
                    "Answer phone calls", "پاسخ به تماس‌ها"},
            {"android.permission.WRITE_CALL_LOG",
                    "Write call log", "نوشتن گزارش تماس"},
            {"android.permission.READ_PHONE_NUMBERS",
                    "Read phone numbers", "خواندن شماره‌های تلفن"},
            {"android.permission.BLUETOOTH_ADVERTISE",
                    "Bluetooth advertise (beacon)",
                    "تبلیغ بلوتوث (بیکن)"},
            {"android.permission.NEARBY_WIFI_DEVICES",
                    "Nearby Wi-Fi devices",
                    "دستگاه‌های Wi-Fi نزدیک"},
            {"android.permission.GET_ACCOUNTS",
                    "Get accounts", "دریافت حساب‌ها"},
            {"android.permission.BODY_SENSORS",
                    "Body sensors", "حسگرهای بدن"},
            {"android.permission.ACTIVITY_RECOGNITION",
                    "Activity recognition", "تشخیص فعالیت"},
            {"android.permission.POST_NOTIFICATIONS",
                    "Post notifications", "ارسال اعلان‌ها"},
            {"android.permission.READ_MEDIA_AUDIO",
                    "Read audio files", "خواندن فایل‌های صوتی"},
            {"android.permission.READ_MEDIA_VIDEO",
                    "Read video files", "خواندن فایل‌های ویدیویی"},
            {"android.permission.READ_MEDIA_IMAGES",
                    "Read image files", "خواندن فایل‌های تصویری"},
    };

    public static int runtimePermCount() {
        return RUNTIME_PERMS.length;
    }

    public static boolean granted(Context c, String perm) {
        return c.checkSelfPermission(perm)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static void buildPermissionRows(final Activity a,
            final V11.Ui ui) {
        ui.add(ui.section(t(a, "More access (v12)",
                "دسترسی‌های بیشتر (نسخه ۱۲)")));
        for (final String[] p : RUNTIME_PERMS) {
            boolean on = granted(a, p[0]);
            ui.add(ui.button(statusLabel(a, on, p[1], p[2]), v -> {
                if (Build.VERSION.SDK_INT >= 23)
                    a.requestPermissions(new String[]{p[0]}, 8212);
                else
                    Toast.makeText(a, t(a,
                            "Granted at install on this Android",
                            "در این اندروید هنگام نصب اعطا شده"),
                            Toast.LENGTH_LONG).show();
            }));
        }
        // Special-access rows not already in the permission centre
        // (exact alarm / DND / usage / notification listener / overlay
        // / write-settings rows live in MainActivity.showPermissions,
        // de-duplicated by the integrator).
        addSpecialRow(a, ui, unknownSourcesGranted(a),
                "Install unknown apps (for install actions)",
                "نصب برنامه‌های ناشناخته (برای اکشن نصب)",
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
    }

    private static void addSpecialRow(final Activity a,
            final V11.Ui ui, boolean on, String en, String fa,
            final String action) {
        ui.add(ui.button(statusLabel(a, on, en, fa), v -> {
            try {
                Intent i = new Intent(action);
                if (Settings.ACTION_MANAGE_OVERLAY_PERMISSION
                        .equals(action)
                        || Settings.ACTION_MANAGE_WRITE_SETTINGS
                                .equals(action)
                        || Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES
                                .equals(action)
                        || "android.settings.REQUEST_SCHEDULE_EXACT_ALARM"
                                .equals(action))
                    i.setData(Uri.parse(
                            "package:" + a.getPackageName()));
                a.startActivity(i);
            } catch (Exception e) {
                V11.openAppDetails(a);
            }
        }));
    }

    private static String statusLabel(Context c, boolean on,
            String en, String fa) {
        return (on ? "● " : "○ ") + t(c, en, fa)
                + (on ? "" : t(c, " — tap to grant",
                        " — برای فعال‌سازی بزنید"));
    }

    public static boolean exactAlarmGranted(Context c) {
        if (Build.VERSION.SDK_INT < 31) return true;
        try {
            android.app.AlarmManager am = (android.app.AlarmManager)
                    c.getSystemService(Context.ALARM_SERVICE);
            return am != null && am.canScheduleExactAlarms();
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean dndAccessGranted(Context c) {
        try {
            NotificationManager nm = (NotificationManager)
                    c.getSystemService(
                            Context.NOTIFICATION_SERVICE);
            return nm != null
                    && nm.isNotificationPolicyAccessGranted();
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean usageAccessGranted(Context c) {
        try {
            android.app.AppOpsManager ops =
                    (android.app.AppOpsManager) c.getSystemService(
                            Context.APP_OPS_SERVICE);
            if (ops == null) return false;
            int mode = ops.checkOpNoThrow(
                    android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(), c.getPackageName());
            return mode == android.app.AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean notificationListenerGranted(Context c) {
        try {
            String enabled = Settings.Secure.getString(
                    c.getContentResolver(),
                    "enabled_notification_listeners");
            return enabled != null && enabled.contains(
                    new ComponentName(c,
                            MDAutoNotificationListener.class)
                            .flattenToString());
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean overlayGranted(Context c) {
        return Build.VERSION.SDK_INT < 23
                || Settings.canDrawOverlays(c);
    }

    public static boolean writeSettingsGranted(Context c) {
        return Build.VERSION.SDK_INT < 23
                || Settings.System.canWrite(c);
    }

    public static boolean unknownSourcesGranted(Context c) {
        if (Build.VERSION.SDK_INT < 26) return true;
        try {
            return c.getPackageManager()
                    .canRequestPackageInstalls();
        } catch (Exception e) {
            return false;
        }
    }
}
