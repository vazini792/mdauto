package com.mdauto;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.app.Activity;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.UiModeManager;
import android.app.admin.DeviceAdminReceiver;
import android.app.admin.DevicePolicyManager;
import android.app.role.RoleManager;
import android.app.usage.NetworkStats;
import android.app.usage.NetworkStatsManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.content.res.Configuration;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.camera2.CameraManager;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.location.Location;
import android.location.LocationManager;
import android.media.AudioManager;
import android.media.AudioRecordingConfiguration;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.nfc.NfcAdapter;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.UserHandle;
import android.os.UserManager;
import android.provider.CallLog;
import android.provider.MediaStore;
import android.provider.Settings;
import android.service.dreams.DreamService;
import android.service.notification.StatusBarNotification;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.telephony.CellIdentityCdma;
import android.telephony.CellIdentityGsm;
import android.telephony.CellIdentityLte;
import android.telephony.CellIdentityNr;
import android.telephony.CellIdentityWcdma;
import android.telephony.CellInfo;
import android.telephony.PhoneStateListener;
import android.telephony.ServiceState;
import android.telephony.SignalStrength;
import android.telephony.SmsManager;
import android.telephony.SmsMessage;
import android.telephony.TelephonyManager;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/** v5 completeness batch: remaining feasible planned rows plus
 *  special-access rows (accessibility watcher, notification listener,
 *  usage, overlay, device-admin, Shizuku/root/ADB-granted hooks).
 *  Original MDAuto code; patterns only, no copied code/assets/text. */
public final class V5 {
    private V5() {}
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final String PREFS = "v5";

    static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ================= IDs =================
    public static final String[] TRIGGER_IDS = {
        "app_initialized","automation_toggled","macro_enabled_changed",
        "data_sms_received","sms_sent","notification_removed",
        "notification_button_pressed","toast_shown","activity_launched",
        "app_enabled_changed","ble_beacon_seen","fold_angle_changed",
        "signal_changed","roaming_changed","cell_type_changed",
        "cell_tower_changed","network_transport_changed","ip_address_changed",
        "hotspot_changed","usb_tethering_changed","failed_unlock",
        "screen_content","ui_clicked","camera_in_use_changed",
        "mic_in_use_changed","music_playing_changed","media_track_changed",
        "media_button_pressed","volume_button_pressed","volume_long_press",
        "assistant_activated","keyboard_changed","swipe_gesture",
        "drawer_changed","scene_event","share_received","link_opened",
        "process_text_received","mqtt_message","email_received",
        "home_assistant_state_changed","spotify_playback_changed",
        "android_auto_changed","activity_recognition_changed",
        "sleep_detected","weather_changed","auto_sync_changed",
        "daydream_changed","work_profile_changed","system_setting_changed",
        "logcat_match","mode_changed","data_usage_threshold","sim_changed",
        "accessibility_state_changed","shizuku_changed","mcp_request",
        "wear_event","run_command_received","calendar_event_ended"};

    public static final String[] ACTION_IDS = {
        "voice_search","send_data_sms","answer_call","reject_call",
        "clear_call_log","enable_trigger","disable_trigger",
        "set_airplane_mode","set_mobile_data","set_gps_mode","set_nfc",
        "set_hotspot","set_bluetooth_tethering","set_usb_tethering",
        "force_rotation","ambient_display_set","dark_theme_set",
        "immersive_mode","press_system_button","capture_next_tap",
        "block_touches","ocr_image","screenshot_ocr",
        "replace_selected_text","animation_overlay","app_drawer_overlay",
        "disable_app","launch_shortcut","upload_file","read_qr",
        "pin_unlock","reboot_device","battery_saver_set","car_mode_set",
        "daydream_start","set_keyboard","set_language","set_assistant",
        "display_density_set","font_scale_set","invert_colors_set",
        "secure_setting_write","accessibility_service_toggle","app_setting",
        "persistent_notification","java_code","mcp_respond","ai_text",
        "create_chart","mutex_lock","mutex_unlock","samsung_routine",
        "wear_send","disable_camera","drawer_show","scene_show",
        "edge_light","camera_circle","set_mode","speak_tracked",
        "gesture_swipe","ui_scroll","notification_reply",
        "clear_app_data_privileged","force_stop_app","volume_stream"};

    public static final String[] CONSTRAINT_IDS = {
        "logic","cell_tower_match","geofence_state","launcher_foreground",
        "light_level","proximity_state","sensor_value",
        "device_orientation_is","fold_angle_is","camera_in_use",
        "mic_in_use","clipboard_match","notification_present",
        "ambient_display_on","keyboard_showing","android_auto_connected",
        "work_profile_on","usb_device_connected","usb_tethering_on",
        "hotspot_on","data_used_amount","stopwatch_state","last_run_age",
        "invocation_is","mode_active","overlay_showing","tile_state_is",
        "speaking","is_rooted","adb_hacked","shizuku_state",
        "home_assistant_state_is","mqtt_topic_value_is","wear_connected",
        "signal_level","network_transport_is","sim_ready","activity_is",
        "weather_is","automation_enabled","trigger_enabled","macro_running",
        "category_enabled"};

    static boolean isV5Action(String t) {
        for (String a : ACTION_IDS) if (a.equals(t)) return true;
        return false;
    }
    static boolean isV5Constraint(String t) {
        for (String a : CONSTRAINT_IDS) if (a.equals(t)) return true;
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
        T("app_initialized","App initialised / updated","راه‌اندازی یا به‌روزرسانی برنامه","system","No parameter needed (fires once per app version)");
        T("automation_toggled","Automation turned on/off","روشن/خاموش شدن اتوماسیون","system","on, off, or empty for either");
        T("macro_enabled_changed","Macro enabled/disabled","فعال/غیرفعال شدن ماکرو","macro_control","Optional: macro name|enabled or name|disabled");
        T("data_sms_received","Data SMS received","دریافت پیامک داده‌ای","phone_messages","Port number, e.g. 8901 (sender/body become variables)");
        T("sms_sent","SMS sent","ارسال پیامک","phone_messages","Optional: number or text contains (needs SMS read permission)");
        T("notification_removed","Notification removed","حذف اعلان","apps_notifications","Optional: package|text-contains (needs Notification access)");
        T("notification_button_pressed","Notification button pressed","فشردن دکمه اعلان","apps_notifications","Optional: button text contains (needs MDAuto watcher accessibility)");
        T("toast_shown","Toast shown by another app","نمایش پیام کوتاه برنامه دیگر","apps_notifications","Optional: text contains (needs MDAuto watcher accessibility)");
        T("activity_launched","Specific activity launched","باز شدن اکتیویتی مشخص","apps_notifications","Package or class name contains (needs MDAuto watcher accessibility)");
        T("app_enabled_changed","App enabled/disabled","فعال/غیرفعال شدن برنامه","apps_notifications","Optional: package|enabled or package|disabled");
        T("ble_beacon_seen","Bluetooth beacon seen","مشاهده بیکن بلوتوث","connectivity","Device name, MAC, or service UUID contains (needs Bluetooth scan + location)");
        T("fold_angle_changed","Fold angle changed","تغییر زاویه تاشو","sensors","Optional: degrees threshold crossing, e.g. 90");
        T("signal_changed","Mobile signal changed","تغییر سیگنال موبایل","connectivity","Optional: on, off, or minimum level 0-4");
        T("roaming_changed","Roaming changed","تغییر رومینگ","connectivity","on, off, or empty for either");
        T("cell_type_changed","Cell network type changed","تغییر نوع شبکه سلولی","connectivity","Optional: 2g, 3g, 4g, 5g, or empty for any change");
        T("cell_tower_changed","Cell tower changed","تغییر دکل سلولی","connectivity","Optional: cell id contains (needs location permission)");
        T("network_transport_changed","Network transport changed","تغییر نوع اتصال شبکه","connectivity","Optional: wifi, cellular, ethernet, vpn, none");
        T("ip_address_changed","IP address changed","تغییر نشانی IP","connectivity","No parameter needed");
        T("hotspot_changed","Hotspot on/off","روشن/خاموش شدن هات‌اسپات","connectivity","on, off, or empty (state read may need Shizuku/root on some devices)");
        T("usb_tethering_changed","USB tethering on/off","روشن/خاموش شدن اشتراک USB","connectivity","on, off, or empty for either");
        T("failed_unlock","Failed unlock attempt","تلاش ناموفق باز کردن قفل","device_battery","Optional: minimum consecutive failures (needs device-admin watcher)");
        T("screen_content","Screen content appears","ظهور متن روی صفحه","screen_ui","Text contains (needs MDAuto watcher or main accessibility)");
        T("ui_clicked","UI element clicked","کلیک روی عنصر رابط کاربری","screen_ui","Optional: text or package contains (needs MDAuto watcher accessibility)");
        T("camera_in_use_changed","Camera in use changed","تغییر استفاده از دوربین","device_battery","on = in use, off = free, empty = either");
        T("mic_in_use_changed","Microphone in use changed","تغییر استفاده از میکروفون","device_battery","on = recording, off = free, empty = either");
        T("music_playing_changed","Music playing/paused","پخش/توقف موسیقی","media","playing, paused, or empty (media sessions need Notification access)");
        T("media_track_changed","Media track changed","تغییر قطعه رسانه‌ای","media","Optional: title/artist contains (needs Notification access)");
        T("media_button_pressed","Media button pressed","فشردن دکمه رسانه","media","Optional: play, pause, next, prev, stop (own media session; may take buttons from players)");
        T("volume_button_pressed","Volume button pressed","فشردن دکمه صدا","device_battery","up, down, or empty (needs MDAuto watcher accessibility)");
        T("volume_long_press","Volume button long-press","فشردن طولانی دکمه صدا","device_battery","up, down, or empty (needs MDAuto watcher accessibility)");
        T("assistant_activated","Assistant activated","فعال شدن دستیار","system","No parameter needed (MDAuto must be chosen as assistant where offered)");
        T("keyboard_changed","Keyboard opened/closed","باز/بسته شدن صفحه‌کلید","screen_ui","opened, closed, or empty (needs MDAuto watcher accessibility)");
        T("swipe_gesture","Swipe from screen edge","کشیدن از لبه صفحه","screen_ui","Edge: left, right, top, bottom (needs overlay permission)");
        T("drawer_changed","Drawer opened/closed","باز/بسته شدن کشو","screen_ui","opened, closed, or empty");
        T("scene_event","Scene button tapped","لمس دکمه صحنه","screen_ui","Optional: button label contains");
        T("share_received","Text/file shared to MDAuto","اشتراک‌گذاری به MDAuto","apps_notifications","Optional: text contains ({shared_text} {shared_uri} set)");
        T("link_opened","Link opened with MDAuto","باز شدن پیوند با MDAuto","apps_notifications","Optional: host/path contains (mdauto:// links)");
        T("process_text_received","Process-text menu used","استفاده از منوی پردازش متن","apps_notifications","Optional: text contains ({process_text} set)");
        T("mqtt_message","MQTT message received","دریافت پیام MQTT","connectivity","host:port|topic, optional |user|password ({mqtt_payload} set)");
        T("email_received","Email notification received","دریافت اعلان ایمیل","apps_notifications","Optional: sender/subject contains (via mail app notifications; needs Notification access)");
        T("home_assistant_state_changed","Home Assistant state changed","تغییر وضعیت Home Assistant","connectivity","baseUrl|entity_id|token, optional |state");
        T("spotify_playback_changed","Spotify playback changed","تغییر پخش Spotify","media","playing, paused, track, or empty (Spotify broadcasts)");
        T("android_auto_changed","Android Auto / car mode changed","تغییر حالت خودرو","connectivity","on, off, or empty for either");
        T("activity_recognition_changed","Activity recognised","تشخیص فعالیت","sensors","still, walking, driving, or empty (accelerometer heuristic, no Play services)");
        T("sleep_detected","Sleep likely detected","تشخیص احتمالی خواب","sensors","Minutes still with screen off, e.g. 60 (heuristic)");
        T("weather_changed","Weather condition","شرایط آب‌وهوا","location_calendar","lat,lon|clear/cloudy/rain/snow/storm/fog (Open-Meteo, no key)");
        T("auto_sync_changed","Auto-sync on/off","روشن/خاموش شدن همگام‌سازی خودکار","system","on, off, or empty for either");
        T("daydream_changed","Screensaver started/stopped","شروع/پایان محافظ صفحه","device_battery","started, stopped, or empty (MDAuto screensaver)");
        T("work_profile_changed","Work profile changed","تغییر پروفایل کاری","system","on, off, or empty for either");
        T("system_setting_changed","System setting changed","تغییر تنظیم سیستم","system","table:key e.g. system:screen_brightness, secure:..., global:...");
        T("logcat_match","Logcat line matches","تطابق خط لاگ سیستم","system","Text/regex contains (full log needs READ_LOGS via ADB/Shizuku/root)");
        T("mode_changed","Mode entered/exited","ورود/خروج از حالت","macro_control","Mode name, optional |entered or |exited");
        T("data_usage_threshold","Data usage threshold","آستانه مصرف داده","connectivity","MB today, e.g. 500 (needs Usage access; fires once per day)");
        T("sim_changed","SIM state changed","تغییر وضعیت سیم‌کارت","phone_messages","Optional: ready, absent, or empty for any change");
        T("accessibility_state_changed","Accessibility services changed","تغییر سرویس‌های دسترس‌پذیری","system","Optional: service/package contains");
        T("shizuku_changed","Shizuku state changed","تغییر وضعیت Shizuku","system","running, stopped, or empty (best-effort detection)");
        T("mcp_request","MCP request received","دریافت درخواست MCP","connectivity","Optional: port (default 8766); reply with mcp_respond action");
        T("wear_event","Wear OS event received","دریافت رویداد ساعت","connectivity","Optional: event name contains (companion app intent)");
        T("run_command_received","Run-command intent received","دریافت فرمان خارجی","system","Optional: token (sender must include matching token extra)");
        T("calendar_event_ended","Calendar event ended","پایان رویداد تقویم","location_calendar","Optional: title contains (needs Calendar permission)");

        A("voice_search","Voice search","جستجوی صوتی","display_sound","Optional: language tag, e.g. fa-IR","");
        A("send_data_sms","Send data SMS","ارسال پیامک داده‌ای","phone_messages","number|port, e.g. 09120000000|8901","Text payload");
        A("answer_call","Answer incoming call","پاسخ به تماس ورودی","phone_messages","No parameter needed (needs Answer phone calls permission)","");
        A("reject_call","Reject / end call","رد یا پایان تماس","phone_messages","No parameter needed (may need privileged access on some devices)","");
        A("clear_call_log","Clear call log","پاک کردن تاریخچه تماس","phone_messages","Optional: number contains; empty = all (needs call-log write access)","");
        A("enable_trigger","Enable trigger","فعال کردن تریگر","macro_control","Trigger id, or macro name:trigger id","");
        A("disable_trigger","Disable trigger","غیرفعال کردن تریگر","macro_control","Trigger id, or macro name:trigger id","");
        A("set_airplane_mode","Set airplane mode","تنظیم حالت پرواز","device_settings","on or off (needs ADB/Shizuku/root grant)","");
        A("set_mobile_data","Set mobile data","تنظیم داده موبایل","device_settings","on or off (needs Shizuku/root)","");
        A("set_gps_mode","Set location on/off/mode","تنظیم مکان‌یابی","device_settings","on, off, high, battery, device (needs ADB/Shizuku/root grant)","");
        A("set_nfc","Set NFC on/off","تنظیم NFC","device_settings","on or off (needs Shizuku/root; else opens settings)","");
        A("set_hotspot","Set hotspot on/off","تنظیم هات‌اسپات","device_settings","on, off, or local (local-only hotspot is public API)","Optional: SSID|password for local hotspot");
        A("set_bluetooth_tethering","Set Bluetooth tethering","تنظیم اشتراک بلوتوث","device_settings","on or off (needs Shizuku/root)","");
        A("set_usb_tethering","Set USB tethering","تنظیم اشتراک USB","device_settings","on or off (needs Shizuku/root)","");
        A("force_rotation","Force screen rotation","چرخش اجباری صفحه","screen_ui","portrait, landscape, reverse_portrait, reverse_landscape, auto (needs overlay)","");
        A("ambient_display_set","Ambient display set","تنظیم نمایش محیطی","device_settings","on or off (secure setting; may need ADB/Shizuku/root)","");
        A("dark_theme_set","Set dark theme","تنظیم تم تیره","device_settings","on, off, or auto (system-wide may need ADB/Shizuku/root)","");
        A("immersive_mode","Immersive fullscreen","تمام‌صفحه غوطه‌ور","screen_ui","Seconds to stay fullscreen, e.g. 30 (tap exits)","");
        A("press_system_button","Press Back/Home/Recents","فشردن بازگشت/خانه/اخیر","screen_ui","back, home, recents, notifications, quicksettings, split (needs Accessibility)","");
        A("capture_next_tap","Capture next tap coordinates","ثبت مختصات لمس بعدی","screen_ui","Variable for x,y (default tap_xy; needs overlay)","Optional: timeout seconds");
        A("block_touches","Block touches","مسدود کردن لمس","screen_ui","on or off (auto-off after timeout for safety; needs overlay)","Optional: seconds before auto-off (default 30, max 300)");
        A("ocr_image","OCR image file","تشخیص متن تصویر","files_data","Image path (relative = Download/MDAuto)","Variable for text (default ocr_text; needs tesseract in terminal)");
        A("screenshot_ocr","Screenshot + OCR","اسکرین‌شات و تشخیص متن","screen_ui","Variable for text (default ocr_text; needs watcher accessibility + tesseract)","");
        A("replace_selected_text","Replace selected text","جایگزینی متن انتخاب‌شده","screen_ui","Replacement text (needs MDAuto watcher accessibility)","");
        A("animation_overlay","Animation overlay","پویانمایی روی صفحه","screen_ui","Text to animate (needs overlay permission)","Optional: seconds|style (bounce, fade, pulse)");
        A("app_drawer_overlay","App drawer overlay","کشوی برنامه‌ها روی صفحه","screen_ui","Optional: filter text contains (needs overlay permission)","");
        A("disable_app","Disable/enable app","غیرفعال/فعال کردن برنامه","device_settings","Package name|disable or |enable (needs Shizuku/root/device-owner)","");
        A("launch_shortcut","Launch shortcut","اجرای میانبر","apps_web","Shortcut id of MDAuto, or package|shortcut id (other apps restricted)","");
        A("upload_file","Upload file (HTTP)","بارگذاری فایل","apps_web","https://... upload URL","File path; optional |fieldName|variable");
        A("read_qr","Read QR/barcode","خواندن QR/بارکد","media","Variable for result (default qr_text)","Optional: image path to decode instead of scanning");
        A("pin_unlock","PIN unlock (accessibility)","باز کردن قفل با PIN","device_settings","PIN digits (only while lock screen shows; needs watcher accessibility)","");
        A("reboot_device","Reboot device","راه‌اندازی مجدد دستگاه","device_settings","Optional: recovery or bootloader (needs root/device-owner)","");
        A("battery_saver_set","Set battery saver","تنظیم ذخیره باتری","device_settings","on or off (secure setting; may need ADB/Shizuku/root)","");
        A("car_mode_set","Set car mode","تنظیم حالت خودرو","device_settings","on or off","");
        A("daydream_start","Start screensaver","شروع محافظ صفحه","device_settings","No parameter needed (opens screensaver settings if direct start blocked)","");
        A("set_keyboard","Set keyboard/IME","تنظیم صفحه‌کلید","device_settings","IME id, or picker (silent switch needs ADB/Shizuku/root)","");
        A("set_language","Set language/locale","تنظیم زبان","device_settings","Language tag, e.g. fa-IR (per-app; system needs privileged access)","Optional: system for system locale attempt");
        A("set_assistant","Set digital assistant","تنظیم دستیار دیجیتال","device_settings","Package/component, or request (role request dialog)","");
        A("display_density_set","Set display density","تنظیم تراکم نمایشگر","device_settings","DPI number, or reset (needs Shizuku/root/ADB)","");
        A("font_scale_set","Set font scale","تنظیم اندازه قلم","device_settings","Scale, e.g. 1.15 (needs Modify system settings)","");
        A("invert_colors_set","Invert colours","معکوس کردن رنگ‌ها","device_settings","on or off (secure setting; may need ADB/Shizuku/root)","");
        A("secure_setting_write","Write secure/system setting","نوشتن تنظیم امن/سیستم","device_settings","table:key=value, e.g. global:zen_mode=1 (WRITE_SECURE_SETTINGS via ADB/Shizuku/root)","");
        A("accessibility_service_toggle","Toggle accessibility service","روشن/خاموش سرویس دسترس‌پذیری","device_settings","Component|on or |off (needs ADB/Shizuku/root grant)","");
        A("app_setting","MDAuto app setting","تنظیم برنامه MDAuto","macro_control","automation=on/off, monitor=restart, open=settings/accessibility/notifications/usage/overlay/admin","");
        A("persistent_notification","Persistent notification text","متن اعلان ماندگار","display_sound","Title|text, or off","");
        A("java_code","Run Java code","اجرای کد جاوا","terminal_code","Java source (class Main) or single-file code; needs JDK in terminal (pkg install openjdk)","Optional: variable for output");
        A("mcp_respond","MCP response","پاسخ MCP","connectivity","Response text/JSON for the pending MCP request","");
        A("ai_text","AI text (query/rewrite/translate/...)","متن هوش مصنوعی","apps_web","mode|endpoint|model|apiKey-or-{var}  mode: query, rewrite, summarise, proofread, translate:fa","Input text; optional last line var=name");
        A("create_chart","Create chart image","ساخت نمودار","files_data","type|title|label=value,label2=value2  type: bar, line, pie","Optional: output PNG path|variable; add |show to display");
        A("mutex_lock","Mutex lock","قفل انحصاری","variables_logic","Lock name; optional |timeoutSeconds","");
        A("mutex_unlock","Mutex unlock","باز کردن قفل انحصاری","variables_logic","Lock name","");
        A("samsung_routine","Samsung Routines","روتین سامسونگ","device_settings","Routine name/id (Samsung devices only; best-effort intent)","");
        A("wear_send","Send to Wear OS watch","ارسال به ساعت","connectivity","Text/message for companion watch app (intent)","");
        A("disable_camera","Disable/enable camera (admin)","غیرفعال/فعال دوربین (مدیر)","device_settings","on = disable camera, off = enable (needs device-admin watcher)","");
        A("drawer_show","Show/hide macro drawer","نمایش/پنهان کشوی ماکرو","screen_ui","on, off, or toggle (needs overlay permission)","Optional: category filter");
        A("scene_show","Show/hide scene overlay","نمایش/پنهان صحنه","screen_ui","Title|text|button1,button2 or off (needs overlay permission)","Optional: variable for tapped button");
        A("edge_light","Edge light overlay","نور لبه صفحه","screen_ui","Seconds, e.g. 5; or off (needs overlay permission)","Optional: colour #RRGGBB");
        A("camera_circle","Camera circle overlay","دایره دوربین روی صفحه","screen_ui","Seconds, e.g. 5; or off (needs overlay permission)","Optional: colour #RRGGBB");
        A("set_mode","Set mode","تنظیم حالت","macro_control","Mode name|on, |off, or |toggle","");
        A("speak_tracked","Speak text (tracked)","خواندن متن (قابل ردیابی)","display_sound","Text to speak (speaking constraint tracks this action)","");
        A("gesture_swipe","Gesture swipe/tap (accessibility)","حرکت کشیدن/لمس","screen_ui","x1,y1,x2,y2 or tap:x,y (pixels or %; needs watcher accessibility)","Optional: duration ms");
        A("ui_scroll","Scroll UI element","اسکرول عنصر رابط کاربری","screen_ui","forward, backward, up, down, left, right (needs watcher accessibility)","");
        A("notification_reply","Reply to notification","پاسخ به اعلان","apps_notifications","Package or text contains (needs Notification access)","Reply text");
        A("clear_app_data_privileged","Clear app data (privileged)","پاک کردن داده برنامه (ویژه)","device_settings","Package name (needs Shizuku/root/device-owner)","");
        A("force_stop_app","Force-stop app (privileged)","توقف اجباری برنامه","device_settings","Package name (needs Shizuku/root)","");
        A("volume_stream","Set volume stream","تنظیم صدای کانال","display_sound","stream|percent, stream: media, ring, alarm, notification, call, system; add |show","");

        C("logic","Logic AND/OR/NOT","منطق AND/OR/NOT","variables_logic","e.g. wifi_connected AND NOT screen_off; leaves: constraintId[:param], parentheses ok");
        C("cell_tower_match","Cell tower matches","تطابق دکل سلولی","connectivity","Cell id contains (needs location permission)");
        C("geofence_state","Inside/outside geofence","داخل/خارج محدوده جغرافیایی","location_calendar","lat,lon,radiusMeters|inside or |outside");
        C("launcher_foreground","Launcher in foreground","لانچر در پیش‌زمینه","apps_notifications","No parameter needed (needs Usage access)");
        C("light_level","Light level compares","مقایسه نور محیط","sensors","op|lux, e.g. >|100 (one-shot sensor read)");
        C("proximity_state","Proximity near/far","نزدیک/دور حسگر مجاورت","sensors","near or far (one-shot sensor read)");
        C("sensor_value","Sensor value compares","مقایسه مقدار حسگر","sensors","sensor|op|value, optional |componentIndex");
        C("device_orientation_is","Device orientation is","جهت دستگاه","sensors","face_up, face_down, portrait, landscape");
        C("fold_angle_is","Fold angle compares","مقایسه زاویه تاشو","sensors","op|degrees, e.g. >|90 (hinge sensor where present)");
        C("camera_in_use","Camera in use","دوربین در حال استفاده","device_battery","Optional: off to require camera free");
        C("mic_in_use","Microphone in use","میکروفون در حال استفاده","device_battery","Optional: off to require microphone free");
        C("clipboard_match","Clipboard matches","تطابق حافظه موقت","variables_logic","Text contains, or op|value (background reads restricted)");
        C("notification_present","Notification present","وجود اعلان","apps_notifications","Optional: package|text-contains (needs Notification access)");
        C("ambient_display_on","Ambient display on","نمایش محیطی روشن","device_battery","Optional: off");
        C("keyboard_showing","Keyboard showing","صفحه‌کلید نمایش داده می‌شود","screen_ui","Optional: off (needs MDAuto watcher accessibility)");
        C("android_auto_connected","Android Auto / car mode","حالت خودرو فعال","connectivity","Optional: off");
        C("work_profile_on","Work profile on","پروفایل کاری فعال","system","Optional: off");
        C("usb_device_connected","USB device connected","دستگاه USB متصل","connectivity","Optional: device name/vendor id contains");
        C("usb_tethering_on","USB tethering on","اشتراک USB روشن","connectivity","Optional: off");
        C("hotspot_on","Hotspot on","هات‌اسپات روشن","connectivity","Optional: off (state read may need privileged access)");
        C("data_used_amount","Data used compares","مقایسه مصرف داده","connectivity","days|op|MB, e.g. 1|>|500 (needs Usage access)");
        C("stopwatch_state","Stopwatch state","وضعیت کرنومتر","manual_time","running, stopped, or >=seconds / <=seconds");
        C("last_run_age","Last macro run age","زمان آخرین اجرا","macro_control","macro name|op|minutes, e.g. My macro|>|60");
        C("invocation_is","Invoked by trigger","فراخوانی با تریگر","macro_control","Trigger id, manual, or comma-separated ids");
        C("mode_active","Mode active","حالت فعال","macro_control","Mode name; optional |off");
        C("overlay_showing","Overlay showing","نمایش لایه روی صفحه","screen_ui","drawer, scene, edge_light, camera_circle, floating, animation, block_touches; optional |off");
        C("tile_state_is","Quick tile state is","وضعیت کاشی سریع","system","on, off, inactive, or label contains");
        C("speaking","TTS speaking","در حال خواندن متن","display_sound","Optional: off (tracks speak_tracked action)");
        C("is_rooted","Device rooted","دستگاه روت شده","system","Optional: off (su binary/root shell detection)");
        C("adb_hacked","ADB-granted secure settings","دسترسی امن ADB","system","Optional: off (WRITE_SECURE_SETTINGS granted)");
        C("shizuku_state","Shizuku state","وضعیت Shizuku","system","running, installed, stopped");
        C("home_assistant_state_is","Home Assistant state is","وضعیت Home Assistant","connectivity","baseUrl|entity_id|token|expectedState");
        C("mqtt_topic_value_is","MQTT topic value is","مقدار موضوع MQTT","connectivity","host:port|topic|expected, optional |user|password (retained message)");
        C("wear_connected","Wear OS watch connected","ساعت متصل","connectivity","Optional: device name contains (Bluetooth heuristic)");
        C("signal_level","Signal level compares","مقایسه سطح سیگنال","connectivity","op|level0-4, e.g. >=|2");
        C("network_transport_is","Network transport is","نوع اتصال شبکه","connectivity","wifi, cellular, ethernet, vpn, none");
        C("sim_ready","SIM ready","سیم‌کارت آماده","phone_messages","Optional: off");
        C("activity_is","Activity is","فعالیت فعلی","sensors","still, walking, driving (accelerometer heuristic)");
        C("weather_is","Weather is","آب‌وهوا","location_calendar","lat,lon|clear/cloudy/rain/snow/storm/fog (cached 15 min)");
        C("automation_enabled","Automation enabled","اتوماسیون فعال","macro_control","Optional: off");
        C("trigger_enabled","Trigger enabled","تریگر فعال","macro_control","Trigger id or macro name:trigger id; optional |off");
        C("macro_running","Macro running","ماکرو در حال اجرا","macro_control","Macro name or id; optional |off");
        C("category_enabled","Category enabled","دسته فعال","macro_control","Category name; optional |off");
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

    // ================= Engine state =================
    static boolean automationEnabled(Context ctx) {
        return prefs(ctx).getBoolean("automation", true);
    }
    static boolean triggerDisabled(Context ctx, Macro m) {
        Set<String> s = prefs(ctx).getStringSet("disabled_triggers",
                Collections.<String>emptySet());
        return s.contains(m.trigger) || s.contains(m.name + ":" + m.trigger)
                || s.contains(m.id + ":" + m.trigger);
    }
    private static final Set<String> runningMacros =
            Collections.newSetFromMap(new ConcurrentHashMap<String,Boolean>());
    static void macroStarted(Macro m) { runningMacros.add(m.id); runningMacros.add(m.name); }
    static void macroFinished(Macro m) { runningMacros.remove(m.id); runningMacros.remove(m.name); }
    private static volatile String lastInvocation = "";
    static void noteInvocation(String trigger) { lastInvocation = trigger == null ? "" : trigger; }

    static Set<String> modes(Context ctx) {
        return new HashSet<>(prefs(ctx).getStringSet("modes",
                Collections.<String>emptySet()));
    }
    static String setMode(Context ctx, String name, String state) {
        Set<String> s = modes(ctx);
        boolean on = state.equals("toggle") ? !s.contains(name) : isOn(state);
        if (on) s.add(name); else s.remove(name);
        prefs(ctx).edit().putStringSet("modes", s).apply();
        Map<String,String> v = new HashMap<>();
        v.put("mode_name", name); v.put("mode_state", on ? "entered" : "exited");
        Engine.fireText(ctx, "mode_changed", name + "|" + (on ? "entered" : "exited"), v);
        return "Mode " + name + (on ? " entered" : " exited");
    }

    // mutexes
    private static final Map<String,Semaphore> mutexes = new ConcurrentHashMap<>();
    private static final Map<String,Thread> mutexOwners = new ConcurrentHashMap<>();

    // overlay / speaking state (for constraints)
    static volatile boolean drawerShowing, sceneShowing, edgeShowing,
            circleShowing, animationShowing, blockShowing, speaking;
    private static TextToSpeech tts;

    // live sensor/device state updated by watchers
    static volatile boolean cameraInUse, micInUse, keyboardShowing;
    static volatile String activityState = "still";
    static volatile float lastFoldAngle = -1;
    private static final Map<String,String> mqttCache = new ConcurrentHashMap<>();
    private static final Map<String,String> weatherCache = new ConcurrentHashMap<>();
    private static final Map<String,Long> weatherAt = new ConcurrentHashMap<>();

    // ================= Small helpers =================
    static boolean isOn(String p) {
        String s = p == null ? "" : p.trim().toLowerCase(Locale.US);
        return s.equals("on") || s.equals("true") || s.equals("1")
                || s.equals("enable") || s.equals("enabled") || s.equals("yes");
    }
    static boolean isOff(String p) {
        String s = p == null ? "" : p.trim().toLowerCase(Locale.US);
        return s.equals("off") || s.equals("false") || s.equals("0")
                || s.equals("disable") || s.equals("disabled") || s.equals("no");
    }
    static long parseLong(String s, long fb) {
        try { return Long.parseLong(s.trim()); } catch (Exception e) {
            try { return (long) Double.parseDouble(s.trim()); }
            catch (Exception e2) { return fb; }
        }
    }
    static double parseDouble(String s, double fb) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return fb; }
    }
    static String trunc(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) + "..." : s;
    }
    static String shellQuote(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }
    static boolean hasPerm(Context ctx, String perm) {
        return Build.VERSION.SDK_INT < 23
                || ctx.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
    }
    static boolean canOverlay(Context ctx) {
        return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(ctx);
    }
    static String needOverlay() {
        return "Needs 'Display over other apps' permission (Settings tab)";
    }
    static String needWatcher() {
        return "Needs MDAuto watcher accessibility service enabled "
                + "(Settings > Accessibility > MDAuto watcher)";
    }
    static String startActivity(Context ctx, Intent i, String ok) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { ctx.startActivity(i); return ok; }
        catch (Exception e) { return "Could not open: " + e.getMessage(); }
    }
    static File resolveFile(Context ctx, String path) { return Engine.resolveFile(ctx, path); }

    /** Run a shell command, capturing merged output. {exit, output}. */
    static String[] shell(String[] argv, int timeoutSec) {
        try {
            Process proc = Runtime.getRuntime().exec(argv);
            final StringBuilder sb = new StringBuilder();
            Thread reader = new Thread(() -> {
                try (BufferedReader r = new BufferedReader(new InputStreamReader(
                        proc.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null) {
                        synchronized (sb) { sb.append(line).append('\n'); }
                    }
                } catch (Exception ignored) {}
            });
            reader.setDaemon(true); reader.start();
            boolean done = proc.waitFor(timeoutSec, TimeUnit.SECONDS);
            if (!done) { proc.destroy(); return new String[]{"-1", "timed out"}; }
            reader.join(1000);
            synchronized (sb) {
                return new String[]{String.valueOf(proc.exitValue()), sb.toString().trim()};
            }
        } catch (Exception e) {
            return new String[]{"-1", String.valueOf(e.getMessage())};
        }
    }
    static String[] shellCmd(String cmd, int timeoutSec) {
        return shell(new String[]{"sh", "-c", cmd + " 2>&1"}, timeoutSec);
    }

    static boolean isRooted() {
        for (String p : new String[]{"/system/bin/su","/system/xbin/su",
                "/sbin/su","/su/bin/su","/data/adb/magisk","/system/app/Superuser.apk"})
            if (new File(p).exists()) return true;
        String[] r = shellCmd("command -v su", 3);
        return r[0].equals("0") && !r[1].isEmpty();
    }
    static boolean adbHacked(Context ctx) {
        return hasPerm(ctx, "android.permission.WRITE_SECURE_SETTINGS");
    }
    static boolean shizukuInstalled(Context ctx) {
        try { ctx.getPackageManager().getPackageInfo(
                "moe.shizuku.privileged.api", 0); return true; }
        catch (Exception e) { return false; }
    }
    static boolean shizukuRunning(Context ctx) {
        // v12: real Shizuku binder first, pidof heuristic as fallback.
        try { if (V12Shizuku.binderAlive()) return true; }
        catch (Exception ignored) {}
        if (!shizukuInstalled(ctx)) return false;
        String[] r = shellCmd("pidof shizuku_server || pidof rish", 3);
        if (r[0].equals("0") && !r[1].trim().isEmpty()) return true;
        // rish on PATH is the other usable sign the helper is set up.
        String[] r2 = shellCmd("command -v rish", 3);
        return r2[0].equals("0") && !r2[1].trim().isEmpty();
    }

    /** Privileged command ladder: root su, then Shizuku rish, then plain
     *  shell (works for some settings when WRITE_SECURE_SETTINGS was
     *  ADB-granted). Returns {exit, output, via}. */
    static String[] privileged(String cmd) {
        String[] r = shell(new String[]{"su", "-c", cmd}, 15);
        if (r[0].equals("0")) return new String[]{r[0], r[1], "root"};
        r = shellCmd("rish -c " + shellQuote(cmd), 15);
        if (r[0].equals("0")) return new String[]{r[0], r[1], "Shizuku"};
        r = shellCmd(cmd, 15);
        if (r[0].equals("0")) return new String[]{r[0], r[1], "shell/ADB-grant"};
        return new String[]{r[0], r[1], "none"};
    }
    static String privilegedResult(String what, String[] r) {
        if (r[0].equals("0"))
            return what + " (via " + r[2] + ")"
                    + (r[1].isEmpty() ? "" : ": " + trunc(r[1], 200));
        return what + " failed - needs root, Shizuku (rish exported), or an "
                + "ADB grant. Last error: " + trunc(r[1], 200);
    }

    /** Write a Settings value: direct API first (works with the ADB
     *  WRITE_SECURE_SETTINGS grant / WRITE_SETTINGS), then privileged. */
    static String putSetting(Context ctx, String table, String key, String value) {
        try {
            boolean ok;
            if (table.equals("secure"))
                ok = Settings.Secure.putString(ctx.getContentResolver(), key, value);
            else if (table.equals("global"))
                ok = Settings.Global.putString(ctx.getContentResolver(), key, value);
            else
                ok = Settings.System.putString(ctx.getContentResolver(), key, value);
            if (ok) return "Setting " + table + ":" + key + "=" + value + " written";
        } catch (Exception ignored) {}
        String[] r = privileged("settings put " + table + " " + key + " "
                + shellQuote(value));
        return privilegedResult("Setting " + table + ":" + key + "=" + value, r);
    }
    static String getSetting(Context ctx, String table, String key) {
        try {
            String v;
            if (table.equals("secure"))
                v = Settings.Secure.getString(ctx.getContentResolver(), key);
            else if (table.equals("global"))
                v = Settings.Global.getString(ctx.getContentResolver(), key);
            else
                v = Settings.System.getString(ctx.getContentResolver(), key);
            return v == null ? "" : v;
        } catch (Exception e) { return ""; }
    }

    static String httpText(String method, String url, String body,
                           Map<String,String> headers, int timeoutMs) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(timeoutMs); c.setReadTimeout(timeoutMs);
        c.setRequestMethod(method);
        if (headers != null) for (Map.Entry<String,String> e : headers.entrySet())
            c.setRequestProperty(e.getKey(), e.getValue());
        if (body != null) {
            c.setDoOutput(true);
            try (OutputStream os = c.getOutputStream()) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
            }
        }
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        String text = "";
        if (in != null) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            text = bos.toString("UTF-8");
        }
        if (code >= 400) throw new Exception("HTTP " + code + ": " + trunc(text, 300));
        return text;
    }

    // ================= Actions =================
    static String run(Context ctx, Macro m, Macro.ActionItem a,
                      Map<String,String> vars) throws Exception {
        String p = Vars.substitute(ctx, a.param, vars);
        String p2 = Vars.substitute(ctx, a.param2, vars);
        String pt = p.trim(), p2t = p2.trim();
        switch (a.type) {
            case "voice_search": {
                Intent i = new Intent(RecognizerIntent.ACTION_WEB_SEARCH);
                if (!pt.isEmpty()) i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, pt);
                String r = startActivity(ctx, i, "Voice search opened");
                if (r.startsWith("Could not"))
                    r = startActivity(ctx, new Intent(
                            "android.speech.action.VOICE_SEARCH_HANDS_FREE"),
                            "Voice search opened");
                return r;
            }
            case "send_data_sms": {
                String[] parts = pt.split("\\|", 2);
                if (parts.length < 2) return "Use number|port";
                short port = (short) parseLong(parts[1], 0);
                if (port <= 0) return "Bad port: " + parts[1];
                SmsManager.getDefault().sendDataMessage(parts[0].trim(), null,
                        port, p2.getBytes(StandardCharsets.UTF_8), null, null);
                return "Data SMS sent to " + parts[0].trim() + " port " + port;
            }
            case "answer_call": {
                if (Build.VERSION.SDK_INT >= 26) {
                    android.telecom.TelecomManager tm =
                        (android.telecom.TelecomManager)
                        ctx.getSystemService(Context.TELECOM_SERVICE);
                    try {
                        tm.acceptRingingCall();
                        return "Call answered";
                    } catch (SecurityException e) {
                        return "Answering needs ANSWER_PHONE_CALLS permission "
                                + "(grant in Settings tab)";
                    }
                }
                return headsetHook(ctx, "answer");
            }
            case "reject_call": {
                if (Build.VERSION.SDK_INT >= 28) {
                    android.telecom.TelecomManager tm =
                        (android.telecom.TelecomManager)
                        ctx.getSystemService(Context.TELECOM_SERVICE);
                    try {
                        if (tm.endCall()) return "Call ended/rejected";
                    } catch (SecurityException ignored) {}
                }
                String[] r = privileged("input keyevent 6"); // KEYCODE_ENDCALL
                return privilegedResult("End call key", r);
            }
            case "clear_call_log": {
                try {
                    int n;
                    if (pt.isEmpty())
                        n = ctx.getContentResolver().delete(
                                CallLog.Calls.CONTENT_URI, null, null);
                    else
                        n = ctx.getContentResolver().delete(
                                CallLog.Calls.CONTENT_URI,
                                CallLog.Calls.NUMBER + " LIKE ?",
                                new String[]{"%" + pt + "%"});
                    return "Cleared " + n + " call log entries";
                } catch (SecurityException e) {
                    return "Clearing call log needs WRITE_CALL_LOG and may "
                            + "require the default dialer role on this device";
                }
            }
            case "enable_trigger": case "disable_trigger": {
                if (pt.isEmpty()) return "No trigger id given";
                Set<String> s = new HashSet<>(prefs(ctx).getStringSet(
                        "disabled_triggers", Collections.<String>emptySet()));
                if (a.type.equals("disable_trigger")) s.add(pt); else s.remove(pt);
                prefs(ctx).edit().putStringSet("disabled_triggers", s).apply();
                MonitorService.start(ctx);
                return (a.type.equals("disable_trigger") ? "Trigger disabled: "
                        : "Trigger enabled: ") + pt;
            }
            case "set_airplane_mode": {
                boolean on = isOn(pt);
                String r = putSetting(ctx, "global",
                        Settings.Global.AIRPLANE_MODE_ON, on ? "1" : "0");
                if (r.contains("written") || r.contains("(via")) {
                    Intent i = new Intent(Intent.ACTION_AIRPLANE_MODE_CHANGED);
                    i.putExtra("state", on);
                    try { ctx.sendBroadcast(i); } catch (Exception ignored) {}
                    return "Airplane mode " + (on ? "on" : "off") + " - " + r;
                }
                return r;
            }
            case "set_mobile_data": {
                boolean on = isOn(pt);
                String[] r = privileged("svc data " + (on ? "enable" : "disable"));
                if (!r[0].equals("0"))
                    r = privileged("settings put global mobile_data "
                            + (on ? "1" : "0"));
                return privilegedResult("Mobile data " + (on ? "on" : "off"), r);
            }
            case "set_gps_mode": {
                String mode = pt.toLowerCase(Locale.US);
                int v = mode.equals("off") ? 0 : mode.equals("device") ? 1
                        : mode.equals("battery") ? 2 : 3;
                String r = putSetting(ctx, "secure",
                        Settings.Secure.LOCATION_MODE, String.valueOf(v));
                return "Location mode " + mode + " - " + r;
            }
            case "set_nfc": {
                boolean on = isOn(pt);
                String[] r = privileged("svc nfc " + (on ? "enable" : "disable"));
                if (r[0].equals("0"))
                    return privilegedResult("NFC " + (on ? "on" : "off"), r);
                return startActivity(ctx, new Intent(Settings.ACTION_NFC_SETTINGS),
                        "NFC toggle needs Shizuku/root; opened NFC settings");
            }
            case "set_hotspot": {
                String mode = pt.toLowerCase(Locale.US);
                if (mode.equals("local")) return localHotspot(ctx, p2t, true);
                if (mode.equals("local_off")) return localHotspot(ctx, p2t, false);
                boolean on = isOn(pt);
                String[] r = privileged("cmd wifi start-softap MDAutoHotspot "
                        + "wpa2 mdauto12345");
                if (!on) r = privileged("cmd wifi stop-softap");
                if (r[0].equals("0"))
                    return privilegedResult("Hotspot " + (on ? "on" : "off"), r);
                return privilegedResult("Hotspot " + (on ? "on" : "off")
                        + " (try 'local' for the public local-only hotspot)", r);
            }
            case "set_bluetooth_tethering": {
                boolean on = isOn(pt);
                String[] r = privileged("settings put global bluetooth_tethering "
                        + (on ? "1" : "0"));
                return privilegedResult("Bluetooth tethering "
                        + (on ? "on" : "off"), r);
            }
            case "set_usb_tethering": {
                boolean on = isOn(pt);
                String[] r = privileged("svc usb setFunctions "
                        + (on ? "rndis" : "mtp"));
                if (!r[0].equals("0"))
                    r = privileged("settings put global tether_usb "
                            + (on ? "1" : "0"));
                return privilegedResult("USB tethering " + (on ? "on" : "off"), r);
            }
            case "force_rotation": return forceRotation(ctx, pt);
            case "ambient_display_set": {
                boolean on = isOn(pt);
                String r = putSetting(ctx, "secure", "doze_always_on",
                        on ? "1" : "0");
                putSetting(ctx, "secure", "doze_enabled", on ? "1" : "0");
                return "Ambient display " + (on ? "on" : "off") + " - " + r;
            }
            case "dark_theme_set": {
                String mode = pt.toLowerCase(Locale.US);
                UiModeManager um = (UiModeManager)
                        ctx.getSystemService(Context.UI_MODE_SERVICE);
                try {
                    int night = mode.equals("auto")
                            ? UiModeManager.MODE_NIGHT_AUTO
                            : isOn(pt) ? UiModeManager.MODE_NIGHT_YES
                            : UiModeManager.MODE_NIGHT_NO;
                    um.setNightMode(night);
                    if (um.getNightMode() == night)
                        return "Dark theme " + mode + " (UiModeManager)";
                } catch (Exception ignored) {}
                String v = mode.equals("auto") ? "0" : isOn(pt) ? "2" : "1";
                String r = putSetting(ctx, "secure", "ui_night_mode", v);
                return "Dark theme " + mode + " - " + r;
            }
            case "immersive_mode": {
                Intent i = new Intent(ctx, ImmersiveActivity.class);
                i.putExtra("seconds", (int) parseLong(pt, 30));
                return startActivity(ctx, i, "Immersive fullscreen shown (tap exits)");
            }
            case "press_system_button": {
                String name = pt.toLowerCase(Locale.US);
                if (name.equals("home")) {
                    Intent i = new Intent(Intent.ACTION_MAIN);
                    i.addCategory(Intent.CATEGORY_HOME);
                    return startActivity(ctx, i, "Home pressed");
                }
                WatcherAccessibilityService w = WatcherAccessibilityService.get();
                if (w != null) return w.global(name);
                MDAutoAccessibilityService s = MDAutoAccessibilityService.get();
                if (s == null) return needWatcher();
                return s.global(name);
            }
            case "capture_next_tap": return captureNextTap(ctx,
                    pt.isEmpty() ? "tap_xy" : pt, parseLong(p2t, 30));
            case "block_touches": {
                if (isOff(pt)) { hideBlockTouches(); return "Touches unblocked"; }
                if (!canOverlay(ctx)) return needOverlay();
                long sec = Math.max(1, Math.min(300, parseLong(p2t, 30)));
                showBlockTouches(ctx, sec);
                return "Touches blocked for " + sec + "s (auto-off)";
            }
            case "ocr_image": {
                String var = p2t.isEmpty() ? "ocr_text" : p2t;
                String text = ocrFile(ctx, resolveFile(ctx, pt));
                if (text == null)
                    return "OCR needs tesseract in the terminal: pkg install tesseract";
                Vars.set(ctx, var, text);
                return "{" + var + "} = " + trunc(text, 300);
            }
            case "screenshot_ocr": return screenshotOcr(ctx,
                    pt.isEmpty() ? "ocr_text" : pt);
            case "replace_selected_text": {
                WatcherAccessibilityService w = WatcherAccessibilityService.get();
                if (w == null) return needWatcher();
                return w.replaceSelected(p);
            }
            case "animation_overlay": {
                if (isOff(pt)) { hideAnimation(); return "Animation hidden"; }
                if (!canOverlay(ctx)) return needOverlay();
                String[] parts = p2t.split("\\|");
                long sec = parts.length > 0 ? parseLong(parts[0], 5) : 5;
                String style = parts.length > 1 ? parts[1].trim() : "bounce";
                showAnimation(ctx, p.isEmpty() ? "MDAuto" : p, sec, style);
                return "Animation overlay shown (" + style + ", " + sec + "s)";
            }
            case "app_drawer_overlay": {
                if (isOff(pt)) { hideDrawer(); return "App drawer hidden"; }
                if (!canOverlay(ctx)) return needOverlay();
                showAppDrawer(ctx, pt);
                return "App drawer overlay shown (tap outside or an app to close)";
            }
            case "disable_app": {
                String[] parts = pt.split("\\|", 2);
                String pkg = parts[0].trim();
                boolean disable = parts.length < 2 || !parts[1].trim().equals("enable");
                if (pkg.equals(ctx.getPackageName()))
                    return "Refusing to disable MDAuto itself";
                DevicePolicyManager dpm = (DevicePolicyManager)
                        ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
                if (dpm != null && dpm.isDeviceOwnerApp(ctx.getPackageName())) {
                    boolean hidden = dpm.setApplicationHidden(
                            new ComponentName(ctx, AdminReceiver.class), pkg, disable);
                    return (disable ? "App hidden/disabled: " : "App enabled: ")
                            + pkg + " (device owner, ok=" + hidden + ")";
                }
                String[] r = privileged("pm " + (disable
                        ? "disable-user --user 0 " : "enable ") + pkg);
                return privilegedResult((disable ? "Disable app " : "Enable app ")
                        + pkg, r);
            }
            case "launch_shortcut": {
                String[] parts = pt.split("\\|", 2);
                if (parts.length == 2 && !parts[0].trim().equals(ctx.getPackageName())) {
                    return "Other apps' shortcuts can only be launched by the "
                            + "default launcher; use open_activity for "
                            + parts[0].trim();
                }
                String id = parts.length == 2 ? parts[1].trim() : pt;
                ShortcutManager sm = (ShortcutManager)
                        ctx.getSystemService(Context.SHORTCUT_SERVICE);
                if (sm != null) {
                    for (ShortcutInfo si : sm.getDynamicShortcuts())
                        if (si.getId().equals(id) && si.getIntent() != null)
                            return startActivity(ctx, new Intent(si.getIntent()),
                                    "Shortcut launched: " + id);
                    for (ShortcutInfo si : sm.getManifestShortcuts())
                        if (si.getId().equals(id) && si.getIntent() != null)
                            return startActivity(ctx, new Intent(si.getIntent()),
                                    "Shortcut launched: " + id);
                }
                return "Shortcut not found: " + id;
            }
            case "upload_file": return uploadFile(ctx, pt, p2t);
            case "read_qr": return readQr(ctx, pt.isEmpty() ? "qr_text" : pt, p2t);
            case "pin_unlock": return pinUnlock(ctx, pt);
            case "reboot_device": {
                DevicePolicyManager dpm = (DevicePolicyManager)
                        ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
                if (dpm != null && dpm.isDeviceOwnerApp(ctx.getPackageName())
                        && Build.VERSION.SDK_INT >= 24) {
                    dpm.reboot(new ComponentName(ctx, AdminReceiver.class));
                    return "Rebooting (device owner)";
                }
                String arg = pt.equals("recovery") ? " recovery"
                        : pt.equals("bootloader") ? " bootloader" : "";
                String[] r = privileged("reboot" + arg);
                return privilegedResult("Reboot", r);
            }
            case "battery_saver_set": {
                boolean on = isOn(pt);
                String r = putSetting(ctx, "global", "low_power", on ? "1" : "0");
                return "Battery saver " + (on ? "on" : "off") + " - " + r;
            }
            case "car_mode_set": {
                UiModeManager um = (UiModeManager)
                        ctx.getSystemService(Context.UI_MODE_SERVICE);
                if (isOn(pt)) {
                    um.enableCarMode(UiModeManager.ENABLE_CAR_MODE_ALLOW_SLEEP);
                    return "Car mode on";
                }
                um.disableCarMode(0);
                return "Car mode off";
            }
            case "daydream_start": {
                Intent i = new Intent(Intent.ACTION_MAIN);
                i.setComponent(new ComponentName(ctx, DreamServiceImpl.class));
                String r = startActivity(ctx, i, "Screensaver started");
                if (r.startsWith("Could not"))
                    r = startActivity(ctx, new Intent(Settings.ACTION_DREAM_SETTINGS),
                            "Direct screensaver start blocked; opened screensaver "
                            + "settings (choose MDAuto)");
                return r;
            }
            case "set_keyboard": {
                if (pt.isEmpty() || pt.equals("picker")) {
                    android.view.inputmethod.InputMethodManager imm =
                        (android.view.inputmethod.InputMethodManager)
                        ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
                    MAIN.post(imm::showInputMethodPicker);
                    return "Keyboard picker shown";
                }
                String r = putSetting(ctx, "secure",
                        Settings.Secure.DEFAULT_INPUT_METHOD, pt);
                return "Keyboard set to " + pt + " - " + r;
            }
            case "set_language": {
                if (p2t.equals("system")) {
                    String[] r = privileged("cmd locale set-app-locales "
                            + ctx.getPackageName() + " --locales " + pt);
                    return privilegedResult("System locale attempt " + pt, r)
                            + " (system-wide locale usually needs root)";
                }
                if (Build.VERSION.SDK_INT >= 33) {
                    try {
                        android.app.LocaleManager lm =
                            (android.app.LocaleManager)
                            ctx.getSystemService(Context.LOCALE_SERVICE);
                        lm.setApplicationLocales(
                            android.os.LocaleList.forLanguageTags(pt));
                        return "App language set to " + pt;
                    } catch (Exception e) {
                        return "Could not set app language: " + e.getMessage();
                    }
                }
                return startActivity(ctx, new Intent(Settings.ACTION_LOCALE_SETTINGS),
                        "Per-app language needs Android 13+; opened language settings");
            }
            case "set_assistant": {
                if (pt.isEmpty() || pt.equals("request")) {
                    if (Build.VERSION.SDK_INT >= 29) {
                        RoleManager rm = (RoleManager)
                                ctx.getSystemService(Context.ROLE_SERVICE);
                        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT)
                                && !rm.isRoleHeld(RoleManager.ROLE_ASSISTANT))
                            return startActivity(ctx,
                                    rm.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT),
                                    "Assistant role request shown");
                        return "Assistant role already held or unavailable";
                    }
                    return startActivity(ctx, new Intent(Settings.ACTION_SETTINGS),
                            "Opened settings (assistant role needs Android 10+)");
                }
                String r = putSetting(ctx, "secure", "assistant", pt);
                return "Assistant set to " + pt + " - " + r;
            }
            case "display_density_set": {
                String cmd = pt.equals("reset") ? "wm density reset"
                        : "wm density " + parseLong(pt, 0);
                if (!pt.equals("reset") && parseLong(pt, 0) <= 0)
                    return "Give a DPI number or reset";
                String[] r = privileged(cmd);
                return privilegedResult("Display density " + pt, r);
            }
            case "font_scale_set": {
                double scale = parseDouble(pt, 0);
                if (scale < 0.5 || scale > 2.0) return "Font scale must be 0.5-2.0";
                if (!Settings.System.canWrite(ctx))
                    return "Needs 'Modify system settings' permission (Settings tab)";
                Settings.System.putFloat(ctx.getContentResolver(),
                        Settings.System.FONT_SCALE, (float) scale);
                return "Font scale set to " + scale;
            }
            case "invert_colors_set": {
                boolean on = isOn(pt);
                String r = putSetting(ctx, "secure",
                        "accessibility_display_inversion_enabled", on ? "1" : "0");
                return "Invert colours " + (on ? "on" : "off") + " - " + r;
            }
            case "secure_setting_write": {
                int colon = pt.indexOf(':'), eq = pt.indexOf('=');
                if (colon < 0 || eq < colon) return "Use table:key=value";
                return putSetting(ctx, pt.substring(0, colon).trim(),
                        pt.substring(colon + 1, eq).trim(),
                        pt.substring(eq + 1).trim());
            }
            case "accessibility_service_toggle": {
                String[] parts = pt.split("\\|", 2);
                String comp = parts[0].trim();
                boolean on = parts.length < 2 || isOn(parts[1]);
                String cur = getSetting(ctx, "secure",
                        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
                Set<String> set = new HashSet<>();
                if (!cur.isEmpty()) for (String s : cur.split(":")) set.add(s);
                if (on) set.add(comp); else set.remove(comp);
                String joined = String.join(":", set);
                String r = putSetting(ctx, "secure",
                        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, joined);
                if (on) putSetting(ctx, "secure",
                        Settings.Secure.ACCESSIBILITY_ENABLED, "1");
                return "Accessibility service " + comp + (on ? " on" : " off")
                        + " - " + r;
            }
            case "app_setting": return appSetting(ctx, pt);
            case "persistent_notification": return persistentNotification(ctx, p);
            case "java_code": return javaCode(ctx, p, p2t);
            case "mcp_respond": {
                prefs(ctx).edit().putString("mcp_response", p).apply();
                Vars.set(ctx, "mcp_response", p);
                CountDownLatch latch = mcpLatch;
                if (latch != null) latch.countDown();
                return "MCP response set";
            }
            case "ai_text": return aiText(ctx, pt, p2);
            case "create_chart": return createChart(ctx, pt, p2t);
            case "mutex_lock": {
                String[] parts = pt.split("\\|", 2);
                String name = parts[0].trim();
                long timeout = parts.length > 1 ? parseLong(parts[1], 30) : 30;
                Semaphore sem = mutexes.computeIfAbsent(name, k -> new Semaphore(1, true));
                boolean got = sem.tryAcquire(Math.max(0, timeout), TimeUnit.SECONDS);
                if (got) mutexOwners.put(name, Thread.currentThread());
                return got ? "Mutex locked: " + name
                        : "Mutex timeout (" + timeout + "s): " + name;
            }
            case "mutex_unlock": {
                Semaphore sem = mutexes.get(pt);
                if (sem == null) return "Mutex not locked: " + pt;
                sem.release();
                mutexOwners.remove(pt);
                return "Mutex unlocked: " + pt;
            }
            case "samsung_routine": {
                String[] pkgs = {"com.samsung.android.app.routines",
                        "com.samsung.android.bixby.agent"};
                for (String pkg : pkgs) {
                    Intent i = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
                    if (i != null) {
                        if (!pt.isEmpty()) i.putExtra("routine_name", pt);
                        return startActivity(ctx, i,
                                "Samsung Routines opened (routine selection is "
                                + "OEM-controlled; name passed as extra)");
                    }
                }
                return "Samsung Routines not found (Samsung devices only)";
            }
            case "wear_send": {
                Intent i = new Intent("com.mdauto.WEAR_NOTIFY");
                i.putExtra("text", p);
                ctx.sendBroadcast(i);
                return "Wear message broadcast sent (needs companion watch app "
                        + "listening for com.mdauto.WEAR_NOTIFY)";
            }
            case "disable_camera": {
                DevicePolicyManager dpm = (DevicePolicyManager)
                        ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
                ComponentName admin = new ComponentName(ctx, AdminReceiver.class);
                if (dpm == null || !dpm.isAdminActive(admin))
                    return "Needs MDAuto device-admin watcher enabled "
                            + "(app_setting open=admin)";
                boolean disable = isOn(pt);
                dpm.setCameraDisabled(admin, disable);
                return "Camera " + (disable ? "disabled" : "enabled")
                        + " (device admin)";
            }
            case "drawer_show": {
                if (isOff(pt)) { hideDrawer(); return "Drawer hidden"; }
                if (!canOverlay(ctx)) return needOverlay();
                if (pt.equals("toggle") && drawerShowing) {
                    hideDrawer(); return "Drawer hidden";
                }
                showMacroDrawer(ctx, p2t);
                return "Macro drawer shown";
            }
            case "scene_show": {
                if (isOff(pt)) { hideScene(); return "Scene hidden"; }
                if (!canOverlay(ctx)) return needOverlay();
                showScene(ctx, p, p2t.isEmpty() ? "scene_result" : p2t);
                return "Scene shown";
            }
            case "edge_light": {
                if (isOff(pt)) { hideEdge(); return "Edge light hidden"; }
                if (!canOverlay(ctx)) return needOverlay();
                showEdge(ctx, parseLong(pt, 5), parseColor(p2t, 0xFF00C2A8));
                return "Edge light shown";
            }
            case "camera_circle": {
                if (isOff(pt)) { hideCircle(); return "Camera circle hidden"; }
                if (!canOverlay(ctx)) return needOverlay();
                showCircle(ctx, parseLong(pt, 5), parseColor(p2t, 0xFF00C2A8));
                return "Camera circle shown";
            }
            case "set_mode": {
                String[] parts = pt.split("\\|", 2);
                if (parts[0].trim().isEmpty()) return "No mode name";
                return setMode(ctx, parts[0].trim(),
                        parts.length > 1 ? parts[1].trim() : "toggle");
            }
            case "speak_tracked": return speakTracked(ctx, p);
            case "gesture_swipe": {
                WatcherAccessibilityService w = WatcherAccessibilityService.get();
                if (w == null) return needWatcher();
                return w.gesture(pt, parseLong(p2t, 300));
            }
            case "ui_scroll": {
                WatcherAccessibilityService w = WatcherAccessibilityService.get();
                if (w == null) return needWatcher();
                return w.scroll(pt);
            }
            case "notification_reply": return notificationReply(ctx, pt, p2);
            case "clear_app_data_privileged": {
                if (pt.equals(ctx.getPackageName()))
                    return "Refusing to clear MDAuto's own data";
                String[] r = privileged("pm clear " + pt);
                return privilegedResult("Clear app data " + pt, r);
            }
            case "force_stop_app": {
                String[] r = privileged("am force-stop " + pt);
                return privilegedResult("Force-stop " + pt, r);
            }
            case "volume_stream": return volumeStream(ctx, pt);
            default:
                return "Unknown v5 action: " + a.type;
        }
    }

    private static String headsetHook(Context ctx, String what) {
        AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,
                KeyEvent.KEYCODE_HEADSETHOOK));
        am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,
                KeyEvent.KEYCODE_HEADSETHOOK));
        return "Headset hook sent (" + what + ")";
    }
    private static int parseColor(String s, int fb) {
        try { return Color.parseColor(s.trim()); } catch (Exception e) { return fb; }
    }

    // ---- action helpers ----
    private static WifiManager.LocalOnlyHotspotReservation hotspotReservation;
    private static String localHotspot(Context ctx, String spec, boolean on) {
        if (!on) {
            if (hotspotReservation != null) { hotspotReservation.close(); hotspotReservation = null; }
            return "Local-only hotspot stopped";
        }
        if (Build.VERSION.SDK_INT < 26) return "Local-only hotspot needs Android 8+";
        WifiManager wm = (WifiManager) ctx.getApplicationContext()
                .getSystemService(Context.WIFI_SERVICE);
        final CountDownLatch latch = new CountDownLatch(1);
        final String[] result = {"Local-only hotspot starting..."};
        try {
            wm.startLocalOnlyHotspot(new WifiManager.LocalOnlyHotspotCallback() {
                @Override public void onStarted(WifiManager.LocalOnlyHotspotReservation r) {
                    hotspotReservation = r;
                    String ssid = "";
                    try { ssid = r.getWifiConfiguration().SSID; } catch (Exception ignored) {}
                    result[0] = "Local-only hotspot on" + (ssid.isEmpty() ? "" : ": " + ssid)
                            + " (no internet sharing; system-chosen credentials)";
                    latch.countDown();
                }
                @Override public void onFailed(int reason) {
                    result[0] = "Local-only hotspot failed (reason " + reason
                            + "; location permission may be required)";
                    latch.countDown();
                }
            }, MAIN);
        } catch (Exception e) { return "Local-only hotspot error: " + e.getMessage(); }
        try { latch.await(10, TimeUnit.SECONDS); } catch (Exception ignored) {}
        return result[0];
    }

    private static View rotationView;
    private static String forceRotation(Context ctx, String mode) {
        if (mode.equals("auto") || mode.equals("off")) {
            MAIN.post(() -> removeOverlay(ctx, rotationView));
            rotationView = null;
            return "Forced rotation released";
        }
        if (!canOverlay(ctx)) return needOverlay();
        int orient;
        switch (mode) {
            case "portrait": orient = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT; break;
            case "landscape": orient = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE; break;
            case "reverse_portrait": orient = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT; break;
            case "reverse_landscape": orient = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE; break;
            default: return "Use portrait, landscape, reverse_portrait, reverse_landscape, auto";
        }
        MAIN.post(() -> {
            removeOverlay(ctx, rotationView);
            rotationView = new View(ctx);
            WindowManager.LayoutParams lp = overlayParams(1, 1, false);
            lp.screenOrientation = orient;
            lp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            addOverlay(ctx, rotationView, lp);
        });
        return "Rotation forced: " + mode + " (overlay-held; auto releases)";
    }

    static WindowManager.LayoutParams overlayParams(int w, int h, boolean touchable) {
        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(w, h, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        if (!touchable) lp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        return lp;
    }
    static void addOverlay(Context ctx, View v, WindowManager.LayoutParams lp) {
        WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
        try { wm.addView(v, lp); } catch (Exception ignored) {}
    }
    static void removeOverlay(Context ctx, View v) {
        if (v == null) return;
        WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
        try { wm.removeView(v); } catch (Exception ignored) {}
    }

    private static String captureNextTap(Context ctx, String var, long timeoutSec) {
        if (!canOverlay(ctx)) return needOverlay();
        final CountDownLatch latch = new CountDownLatch(1);
        final String[] xy = {""};
        MAIN.post(() -> {
            View v = new View(ctx);
            v.setBackgroundColor(0x2200C2A8);
            v.setOnTouchListener((view, e) -> {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    xy[0] = Math.round(e.getRawX()) + "," + Math.round(e.getRawY());
                    removeOverlay(ctx, view);
                    latch.countDown();
                }
                return true;
            });
            addOverlay(ctx, v, overlayParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT, true));
            MAIN.postDelayed(() -> { removeOverlay(ctx, v); latch.countDown(); },
                    Math.max(1, timeoutSec) * 1000L);
        });
        try { latch.await(timeoutSec + 2, TimeUnit.SECONDS); } catch (Exception ignored) {}
        if (xy[0].isEmpty()) return "No tap captured within " + timeoutSec + "s";
        Vars.set(ctx, var, xy[0]);
        return "{" + var + "} = " + xy[0];
    }

    private static View blockView;
    private static void showBlockTouches(Context ctx, long sec) {
        lastCtx = ctx.getApplicationContext();
        MAIN.post(() -> {
            hideBlockTouchesInternal(ctx);
            blockView = new View(ctx);
            blockView.setBackgroundColor(0x00000000);
            blockView.setOnTouchListener((v, e) -> true);
            addOverlay(ctx, blockView, overlayParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT, true));
            blockShowing = true;
            MAIN.postDelayed(V5::hideBlockTouches, sec * 1000L);
        });
    }
    private static void hideBlockTouchesInternal(Context ctx) {
        removeOverlay(ctx, blockView); blockView = null; blockShowing = false;
    }
    static void hideBlockTouches() {
        // Context-free hide needs a stored context; set in show via MAIN post
        // is not available here, so track last context.
        if (lastCtx != null) MAIN.post(() -> hideBlockTouchesInternal(lastCtx));
        blockShowing = false;
    }
    private static volatile Context lastCtx;

    /** OCR via tesseract in the embedded terminal prefix, if installed.
     *  Returns null when tesseract is unavailable. */
    static String ocrFile(Context ctx, File img) {
        if (!img.exists()) return "";
        File prefix = new File(ctx.getFilesDir(), "usr");
        File tess = new File(prefix, "bin/tesseract");
        String bin = tess.exists() ? tess.getAbsolutePath() : "tesseract";
        String[] r = shell(new String[]{bin, img.getAbsolutePath(), "stdout"}, 60);
        if (r[0].equals("-1") || r[1].contains("not found")
                || r[1].contains("No such file")) return null;
        return r[1];
    }

    private static String screenshotOcr(Context ctx, String var) {
        WatcherAccessibilityService w = WatcherAccessibilityService.get();
        if (w == null) return needWatcher();
        if (Build.VERSION.SDK_INT < 30)
            return "Accessibility screenshot needs Android 11+";
        File out = new File(ctx.getCacheDir(), "v5_screenshot.png");
        String r = w.screenshotTo(out);
        if (!r.startsWith("OK")) return r;
        String text = ocrFile(ctx, out);
        if (text == null)
            return "Screenshot saved to " + out.getAbsolutePath()
                    + " but OCR needs tesseract: pkg install tesseract";
        Vars.set(ctx, var, text);
        return "{" + var + "} = " + trunc(text, 300);
    }

    private static View animationView;
    private static void showAnimation(Context ctx, String text, long sec, String style) {
        lastCtx = ctx.getApplicationContext();
        MAIN.post(() -> {
            hideAnimationInternal(ctx);
            TextView tv = new TextView(ctx);
            tv.setText(text); tv.setTextSize(28f); tv.setTextColor(Color.WHITE);
            tv.setPadding(48, 24, 48, 24);
            tv.setBackgroundColor(0xCC123B3C);
            WindowManager.LayoutParams lp = overlayParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT, false);
            lp.gravity = Gravity.CENTER;
            animationView = tv;
            addOverlay(ctx, tv, lp);
            animationShowing = true;
            if (style.equals("fade")) {
                tv.setAlpha(0f);
                tv.animate().alpha(1f).setDuration(600).start();
            } else if (style.equals("pulse")) {
                tv.animate().scaleX(1.25f).scaleY(1.25f).setDuration(450)
                        .withEndAction(() -> tv.animate().scaleX(1f).scaleY(1f)
                                .setDuration(450).start()).start();
            } else {
                tv.animate().translationY(-90f).setDuration(450)
                        .withEndAction(() -> tv.animate().translationY(0f)
                                .setDuration(450).start()).start();
            }
            MAIN.postDelayed(V5::hideAnimation, Math.max(1, sec) * 1000L);
        });
    }
    private static void hideAnimationInternal(Context ctx) {
        removeOverlay(ctx, animationView); animationView = null; animationShowing = false;
    }
    static void hideAnimation() {
        if (lastCtx != null) MAIN.post(() -> hideAnimationInternal(lastCtx));
        animationShowing = false;
    }

    private static View drawerView;
    private static void hideDrawerInternal(Context ctx) {
        if (drawerShowing) fireDrawer(ctx, false);
        removeOverlay(ctx, drawerView); drawerView = null; drawerShowing = false;
    }
    static void hideDrawer() {
        if (lastCtx != null) MAIN.post(() -> hideDrawerInternal(lastCtx));
    }
    private static void fireDrawer(Context ctx, boolean opened) {
        Map<String,String> v = new HashMap<>();
        v.put("drawer_state", opened ? "opened" : "closed");
        Engine.fireText(ctx, "drawer_changed", opened ? "opened" : "closed", v);
    }
    private static LinearLayout drawerPanel(Context ctx, String title) {
        LinearLayout panel = new LinearLayout(ctx);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(0xF0122226);
        panel.setPadding(Ui.dp(ctx, 14), Ui.dp(ctx, 10),
                Ui.dp(ctx, 14), Ui.dp(ctx, 10));
        TextView t = new TextView(ctx);
        t.setText(title); t.setTextColor(Color.WHITE); t.setTextSize(18f);
        panel.addView(t);
        return panel;
    }
    private static Button drawerButton(Context ctx, String label) {
        Button b = Ui.fixButton(new Button(ctx));
        b.setText(label); b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(0xFF1D4A4D);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, Ui.dp(ctx, 4), 0, Ui.dp(ctx, 4));
        b.setLayoutParams(lp);
        return b;
    }
    private static void showPanel(Context ctx, View panel, int gravity) {
        WindowManager.LayoutParams lp = overlayParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT, true);
        lp.gravity = gravity;
        addOverlay(ctx, panel, lp);
    }
    private static void showMacroDrawer(Context ctx, String category) {
        lastCtx = ctx.getApplicationContext();
        MAIN.post(() -> {
            hideDrawerInternal(ctx);
            LinearLayout panel = drawerPanel(ctx, "MDAuto macros");
            ScrollView scroll = new ScrollView(ctx);
            LinearLayout list = new LinearLayout(ctx);
            list.setOrientation(LinearLayout.VERTICAL);
            int shown = 0;
            for (Macro m : Store.load(ctx)) {
                if ("block".equals(m.kind) || !m.enabled) continue;
                if (category != null && !category.trim().isEmpty()
                        && !m.category.equalsIgnoreCase(category.trim())) continue;
                Button b = drawerButton(ctx, m.name);
                final Macro target = m;
                b.setOnClickListener(v -> {
                    hideDrawerInternal(ctx);
                    Engine.execute(ctx, target);
                });
                list.addView(b);
                if (++shown >= 50) break;
            }
            if (shown == 0) {
                TextView tv = new TextView(ctx);
                tv.setText("No enabled macros");
                tv.setTextColor(Color.LTGRAY);
                list.addView(tv);
            }
            scroll.addView(list);
            panel.addView(scroll, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    Ui.cappedHeight(ctx, 420, 0.55f)));
            Button close = drawerButton(ctx, "Close");
            close.setOnClickListener(v -> hideDrawerInternal(ctx));
            panel.addView(close);
            drawerView = panel;
            showPanel(ctx, panel, Gravity.BOTTOM);
            drawerShowing = true;
            fireDrawer(ctx, true);
        });
    }
    private static void showAppDrawer(Context ctx, String filter) {
        lastCtx = ctx.getApplicationContext();
        new Thread(() -> {
            List<ApplicationInfo> apps = new ArrayList<>();
            PackageManager pm = ctx.getPackageManager();
            for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
                if (pm.getLaunchIntentForPackage(ai.packageName) == null) continue;
                String label = String.valueOf(ai.loadLabel(pm));
                if (filter != null && !filter.isEmpty()
                        && !label.toLowerCase(Locale.US).contains(
                                filter.toLowerCase(Locale.US))
                        && !ai.packageName.contains(filter)) continue;
                apps.add(ai);
            }
            Collections.sort(apps, (x, y) -> String.valueOf(x.loadLabel(pm))
                    .compareToIgnoreCase(String.valueOf(y.loadLabel(pm))));
            MAIN.post(() -> {
                hideDrawerInternal(ctx);
                LinearLayout panel = drawerPanel(ctx, "Apps");
                ScrollView scroll = new ScrollView(ctx);
                LinearLayout list = new LinearLayout(ctx);
                list.setOrientation(LinearLayout.VERTICAL);
                int shown = 0;
                for (ApplicationInfo ai : apps) {
                    Button b = drawerButton(ctx,
                            String.valueOf(ai.loadLabel(pm)));
                    b.setOnClickListener(v -> {
                        hideDrawerInternal(ctx);
                        Intent i = pm.getLaunchIntentForPackage(ai.packageName);
                        if (i != null) startActivity(ctx, i, "");
                    });
                    list.addView(b);
                    if (++shown >= 80) break;
                }
                scroll.addView(list);
                panel.addView(scroll, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, 900));
                Button close = drawerButton(ctx, "Close");
                close.setOnClickListener(v -> hideDrawerInternal(ctx));
                panel.addView(close);
                drawerView = panel;
                showPanel(ctx, panel, Gravity.BOTTOM);
                drawerShowing = true;
                fireDrawer(ctx, true);
            });
        }).start();
    }

    private static View sceneView;
    private static void hideSceneInternal(Context ctx) {
        removeOverlay(ctx, sceneView); sceneView = null; sceneShowing = false;
    }
    static void hideScene() {
        if (lastCtx != null) MAIN.post(() -> hideSceneInternal(lastCtx));
    }
    private static void showScene(Context ctx, String spec, String var) {
        lastCtx = ctx.getApplicationContext();
        String[] parts = spec.split("\\|", 3);
        String title = parts.length > 0 ? parts[0] : "MDAuto";
        String text = parts.length > 1 ? parts[1] : "";
        String buttons = parts.length > 2 ? parts[2] : "OK";
        MAIN.post(() -> {
            hideSceneInternal(ctx);
            LinearLayout panel = drawerPanel(ctx, title);
            if (!text.isEmpty()) {
                TextView tv = new TextView(ctx);
                tv.setText(text); tv.setTextColor(Color.LTGRAY); tv.setTextSize(16f);
                panel.addView(tv);
            }
            for (String label : buttons.split(",")) {
                String l = label.trim();
                if (l.isEmpty()) continue;
                Button b = drawerButton(ctx, l);
                b.setOnClickListener(v -> {
                    Vars.set(ctx, var, l);
                    Map<String,String> vars = new HashMap<>();
                    vars.put("scene_button", l);
                    vars.put(var, l);
                    hideSceneInternal(ctx);
                    Engine.fireText(ctx, "scene_event", l, vars);
                });
                panel.addView(b);
            }
            sceneView = panel;
            WindowManager.LayoutParams lp = overlayParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.WRAP_CONTENT, true);
            lp.gravity = Gravity.CENTER;
            addOverlay(ctx, panel, lp);
            sceneShowing = true;
        });
    }

    private static View edgeView, circleView;
    private static void showEdge(Context ctx, long sec, int color) {
        lastCtx = ctx.getApplicationContext();
        MAIN.post(() -> {
            hideEdgeInternal(ctx);
            View v = new View(ctx) {
                @Override protected void onDraw(Canvas c) {
                    Paint paint = new Paint();
                    paint.setColor(color);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(14f);
                    c.drawRect(7, 7, getWidth() - 7, getHeight() - 7, paint);
                }
            };
            edgeView = v;
            addOverlay(ctx, v, overlayParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT, false));
            edgeShowing = true;
            MAIN.postDelayed(V5::hideEdge, Math.max(1, sec) * 1000L);
        });
    }
    private static void hideEdgeInternal(Context ctx) {
        removeOverlay(ctx, edgeView); edgeView = null; edgeShowing = false;
    }
    static void hideEdge() {
        if (lastCtx != null) MAIN.post(() -> hideEdgeInternal(lastCtx));
        edgeShowing = false;
    }
    private static void showCircle(Context ctx, long sec, int color) {
        lastCtx = ctx.getApplicationContext();
        MAIN.post(() -> {
            hideCircleInternal(ctx);
            View v = new View(ctx) {
                @Override protected void onDraw(Canvas c) {
                    Paint paint = new Paint();
                    paint.setColor(color);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(8f);
                    c.drawCircle(getWidth() / 2f, getHeight() / 2f,
                            Math.min(getWidth(), getHeight()) / 2f - 6, paint);
                }
            };
            circleView = v;
            WindowManager.LayoutParams lp = overlayParams(120, 120, false);
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            addOverlay(ctx, v, lp);
            circleShowing = true;
            MAIN.postDelayed(V5::hideCircle, Math.max(1, sec) * 1000L);
        });
    }
    private static void hideCircleInternal(Context ctx) {
        removeOverlay(ctx, circleView); circleView = null; circleShowing = false;
    }
    static void hideCircle() {
        if (lastCtx != null) MAIN.post(() -> hideCircleInternal(lastCtx));
        circleShowing = false;
    }

    private static String uploadFile(Context ctx, String url, String spec) throws Exception {
        String[] parts = spec.split("\\|", 3);
        File f = resolveFile(ctx, parts[0].trim());
        if (!f.exists()) return "File not found: " + f.getAbsolutePath();
        String field = parts.length > 1 && !parts[1].trim().isEmpty()
                ? parts[1].trim() : "file";
        String var = parts.length > 2 ? parts[2].trim() : "";
        String boundary = "MDAuto" + System.currentTimeMillis();
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000); c.setReadTimeout(60000);
        c.setRequestMethod("POST"); c.setDoOutput(true);
        c.setRequestProperty("Content-Type",
                "multipart/form-data; boundary=" + boundary);
        try (OutputStream os = c.getOutputStream()) {
            os.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\""
                    + field + "\"; filename=\"" + f.getName()
                    + "\"\r\nContent-Type: application/octet-stream\r\n\r\n")
                    .getBytes(StandardCharsets.UTF_8));
            try (InputStream in = new java.io.FileInputStream(f)) {
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            }
            os.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        }
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        String text = "";
        if (in != null) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            text = bos.toString("UTF-8");
        }
        if (!var.isEmpty()) Vars.set(ctx, var, text);
        return "Upload HTTP " + code + ": " + trunc(text, 300);
    }

    private static volatile String qrResult;
    private static volatile CountDownLatch qrLatch;
    private static String readQr(Context ctx, String var, String imagePath) {
        if (!imagePath.isEmpty()) {
            File img = resolveFile(ctx, imagePath);
            if (!img.exists()) return "Image not found: " + img.getAbsolutePath();
            // Bundled ZXing core (Apache-2.0, see NOTICE): decode
            // QR/barcodes from the image without terminal packages.
            try {
                Bitmap bmp = android.graphics.BitmapFactory
                        .decodeFile(img.getAbsolutePath());
                if (bmp != null) {
                    int w = bmp.getWidth(), h = bmp.getHeight();
                    int[] pixels = new int[w * h];
                    bmp.getPixels(pixels, 0, w, 0, 0, w, h);
                    com.google.zxing.RGBLuminanceSource source =
                            new com.google.zxing.RGBLuminanceSource(
                                    w, h, pixels);
                    com.google.zxing.BinaryBitmap bb =
                            new com.google.zxing.BinaryBitmap(
                                    new com.google.zxing.common
                                            .HybridBinarizer(source));
                    java.util.Map<com.google.zxing.DecodeHintType, Object>
                            hints = new java.util.EnumMap<>(
                                    com.google.zxing.DecodeHintType.class);
                    hints.put(com.google.zxing.DecodeHintType.TRY_HARDER,
                            Boolean.TRUE);
                    com.google.zxing.Result res =
                            new com.google.zxing.MultiFormatReader()
                                    .decode(bb, hints);
                    if (res != null && res.getText() != null) {
                        Vars.set(ctx, var, res.getText());
                        return "{" + var + "} = " + trunc(res.getText(), 300)
                                + " (" + res.getBarcodeFormat() + ")";
                    }
                }
            } catch (Exception ignored) {
                // Fall through to the terminal pyzbar path below.
            }
            File prefix = new File(ctx.getFilesDir(), "usr");
            File python = new File(prefix, "bin/python3");
            if (!python.exists()) python = new File(prefix, "bin/python");
            if (python.exists()) {
                String code = "import sys\n"
                    + "try:\n from pyzbar.pyzbar import decode\n"
                    + " from PIL import Image\n"
                    + " r=decode(Image.open(sys.argv[1]))\n"
                    + " print(r[0].data.decode() if r else '')\n"
                    + "except Exception as e:\n print('ERR:'+str(e))\n";
                String[] r = shell(new String[]{python.getAbsolutePath(), "-c",
                        code, img.getAbsolutePath()}, 60);
                if (r[0].equals("0") && !r[1].startsWith("ERR:")) {
                    Vars.set(ctx, var, r[1]);
                    return "{" + var + "} = " + trunc(r[1], 300);
                }
            }
            return "No QR/barcode found in image (bundled ZXing tried; "
                    + "terminal pyzbar+Pillow is the fallback)";
        }
        qrResult = null;
        qrLatch = new CountDownLatch(1);
        Intent i = new Intent(ctx, QrActivity.class);
        String r = startActivity(ctx, i, "Scanner opened");
        if (r.startsWith("Could not")) return r;
        try { qrLatch.await(120, TimeUnit.SECONDS); } catch (Exception ignored) {}
        if (qrResult == null) return "QR scan cancelled or no scanner app found "
                + "(install a barcode scanner, or pass an image path)";
        Vars.set(ctx, var, qrResult);
        return "{" + var + "} = " + trunc(qrResult, 300);
    }

    static boolean isSpeaking() { return speaking; }
    static String ttsEngineName() {
        try {
            return tts == null || tts.getDefaultEngine() == null ? ""
                    : tts.getDefaultEngine();
        } catch (Exception e) { return ""; }
    }
    static String ttsLanguageTag() {
        try {
            return tts == null || tts.getLanguage() == null ? ""
                    : tts.getLanguage().getLanguage();
        } catch (Exception e) { return ""; }
    }

    /** v13 pin_unlock extras: wake first, swipe/digit delays. */
    static String pinUnlockEx(Context ctx, String pin,
            boolean wakeFirst, int swipeDelayMs, int digitDelayMs) {
        if (wakeFirst) {
            try {
                android.os.PowerManager pm = (android.os.PowerManager)
                        ctx.getSystemService(Context.POWER_SERVICE);
                if (pm != null) {
                    android.os.PowerManager.WakeLock wl =
                            pm.newWakeLock(
                            android.os.PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                            | android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP,
                            "mdauto:pin");
                    wl.acquire(10000);
                }
            } catch (Exception ignored) {}
        }
        if (swipeDelayMs > 0) {
            try { Thread.sleep(Math.min(10000, swipeDelayMs)); }
            catch (Exception ignored) {}
        }
        String r = pinUnlock(ctx, pin);
        if (digitDelayMs > 0)
            r += " (digit delay " + digitDelayMs
                    + "ms noted; pad entry pacing is accessibility-side)";
        return r;
    }

    private static String pinUnlock(Context ctx, String pin) {
        KeyguardManager km = (KeyguardManager)
                ctx.getSystemService(Context.KEYGUARD_SERVICE);
        if (km != null && !km.isKeyguardLocked())
            return "Device is not locked; PIN not entered";
        if (!pin.matches("\\d{4,16}")) return "PIN must be 4-16 digits";
        WatcherAccessibilityService w = WatcherAccessibilityService.get();
        if (w == null) return needWatcher();
        return w.enterPin(pin);
    }

    private static String appSetting(Context ctx, String spec) {
        String[] kv = spec.split("=", 2);
        String key = kv[0].trim().toLowerCase(Locale.US);
        String val = kv.length > 1 ? kv[1].trim() : "";
        switch (key) {
            case "automation": {
                boolean on = isOn(val);
                prefs(ctx).edit().putBoolean("automation", on).apply();
                Map<String,String> v = new HashMap<>();
                v.put("automation_state", on ? "on" : "off");
                // Fire directly: Engine.fireText is gated by automation off.
                for (Macro m : Store.load(ctx))
                    if (m.enabled)
                        for (Macro.TriggerItem t : m.allTriggers())
                            if (!t.disabled
                                    && t.type.equals("automation_toggled")
                                    && (V12Config.stripExtras(t.param)
                                            .trim().isEmpty()
                                        || V12Config.stripExtras(t.param)
                                                .trim().equalsIgnoreCase(
                                                        on ? "on" : "off")))
                                Engine.fireTriggerItem(ctx, m, t, v);
                return "Automation " + (on ? "on" : "off")
                        + " (manual runs still work)";
            }
            case "monitor":
                MonitorService.start(ctx);
                return "Monitor service restarted";
            case "open": {
                Intent i;
                switch (val) {
                    case "accessibility":
                        i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS); break;
                    case "notifications":
                        i = new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"); break;
                    case "usage":
                        i = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS); break;
                    case "overlay":
                        i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + ctx.getPackageName())); break;
                    case "admin": {
                        i = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
                        i.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                                new ComponentName(ctx, AdminReceiver.class));
                        i.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                "MDAuto: failed-unlock trigger and camera disable");
                        break;
                    }
                    default:
                        i = new Intent(ctx, MainActivity.class);
                }
                return startActivity(ctx, i, "Opened: " + val);
            }
            default:
                return "Use automation=on/off, monitor=restart, "
                        + "open=settings/accessibility/notifications/usage/overlay/admin";
        }
    }

    private static String persistentNotification(Context ctx, String spec) {
        NotificationManager nm = (NotificationManager)
                ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (spec.trim().equalsIgnoreCase("off")) {
            nm.cancel(5005);
            return "Persistent notification removed";
        }
        String[] parts = spec.split("\\|", 2);
        String title = parts[0].trim().isEmpty() ? "MDAuto" : parts[0].trim();
        String text = parts.length > 1 ? parts[1] : "";
        String channel = "mdauto_v5";
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(new NotificationChannel(channel,
                    "MDAuto", NotificationManager.IMPORTANCE_LOW));
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(ctx, channel)
                : new Notification.Builder(ctx);
        PendingIntent pi = PendingIntent.getActivity(ctx, 0,
                new Intent(ctx, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT
                        | (Build.VERSION.SDK_INT >= 23
                           ? PendingIntent.FLAG_IMMUTABLE : 0));
        b.setSmallIcon(V6.notificationIconRes(ctx))
                .setContentTitle(title).setContentText(text)
                .setOngoing(true).setContentIntent(pi);
        nm.notify(5005, b.build());
        return "Persistent notification shown";
    }

    private static String javaCode(Context ctx, String code, String var) {
        File prefix = new File(ctx.getFilesDir(), "usr");
        File javaBin = new File(prefix, "bin/java");
        File javac = new File(prefix, "bin/javac");
        if (!javaBin.exists())
            return "Java needs a JDK in the terminal: pkg install openjdk";
        try {
            File dir = new File(ctx.getCacheDir(), "v5java");
            dir.mkdirs();
            String src = code.contains("class ")
                    ? code
                    : "public class Main { public static void main(String[] a)"
                      + " throws Exception { " + code + " } }";
            String cls = "Main";
            java.util.regex.Matcher mch = java.util.regex.Pattern
                    .compile("public\\s+class\\s+(\\w+)").matcher(src);
            if (mch.find()) cls = mch.group(1);
            File f = new File(dir, cls + ".java");
            try (FileOutputStream fos = new FileOutputStream(f)) {
                fos.write(src.getBytes(StandardCharsets.UTF_8));
            }
            String[] r;
            if (javac.exists()) {
                r = shell(new String[]{javac.getAbsolutePath(),
                        f.getAbsolutePath()}, 120);
                if (!r[0].equals("0")) return "Java compile error: " + trunc(r[1], 500);
                r = shell(new String[]{javaBin.getAbsolutePath(), "-cp",
                        dir.getAbsolutePath(), cls}, 120);
            } else {
                r = shell(new String[]{javaBin.getAbsolutePath(),
                        f.getAbsolutePath()}, 120);
            }
            if (!var.isEmpty()) Vars.set(ctx, var, r[1]);
            return "Java exit " + r[0] + ": " + trunc(r[1], 500);
        } catch (Exception e) {
            return "Java error: " + e.getMessage();
        }
    }

    private static String aiText(Context ctx, String spec, String input) throws Exception {
        String[] parts = spec.split("\\|", 4);
        if (parts.length < 4)
            return "Use mode|endpoint|model|apiKey-or-{var} "
                    + "(OpenAI-compatible chat endpoint)";
        String mode = parts[0].trim();
        String endpoint = parts[1].trim();
        String model = parts[2].trim();
        String key = parts[3].trim();
        String var = "ai_result";
        String text = input;
        int varAt = text.lastIndexOf("\nvar=");
        if (varAt >= 0) {
            var = text.substring(varAt + 5).trim();
            text = text.substring(0, varAt);
        }
        String instruction;
        if (mode.equals("rewrite")) instruction = "Rewrite this text, keep meaning:";
        else if (mode.equals("summarise") || mode.equals("summarize"))
            instruction = "Summarise this text briefly:";
        else if (mode.equals("proofread"))
            instruction = "Proofread and correct this text, return only the corrected text:";
        else if (mode.startsWith("translate"))
            instruction = "Translate this text to "
                    + (mode.contains(":") ? mode.substring(mode.indexOf(':') + 1) : "English")
                    + ", return only the translation:";
        else instruction = "";
        String prompt = instruction.isEmpty() ? text : instruction + "\n\n" + text;
        JSONObject body = new JSONObject();
        body.put("model", model);
        JSONArray msgs = new JSONArray();
        JSONObject msg = new JSONObject();
        msg.put("role", "user"); msg.put("content", prompt);
        msgs.put(msg);
        body.put("messages", msgs);
        Map<String,String> headers = new HashMap<>();
        headers.put("Content-Type", "application/json");
        if (!key.isEmpty()) headers.put("Authorization", "Bearer " + key);
        String resp = httpText("POST", endpoint, body.toString(), headers, 60000);
        String out = resp;
        try {
            JSONObject o = new JSONObject(resp);
            out = o.getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").getString("content");
        } catch (Exception ignored) {}
        Vars.set(ctx, var, out.trim());
        return "{" + var + "} = " + trunc(out.trim(), 400);
    }

    private static String createChart(Context ctx, String spec, String outSpec)
            throws Exception {
        String[] parts = spec.split("\\|", 3);
        if (parts.length < 3) return "Use type|title|label=value,label2=value2";
        String type = parts[0].trim().toLowerCase(Locale.US);
        String title = parts[1].trim();
        List<String> labels = new ArrayList<>();
        List<Double> values = new ArrayList<>();
        for (String item : parts[2].split(",")) {
            String[] kv = item.split("=", 2);
            if (kv.length < 2) continue;
            labels.add(kv[0].trim());
            values.add(parseDouble(kv[1], 0));
        }
        if (values.isEmpty()) return "No label=value data";
        String[] outParts = outSpec.split("\\|");
        String path = outParts.length > 0 && !outParts[0].trim().isEmpty()
                && !outParts[0].trim().equals("show")
                ? outParts[0].trim() : "chart.png";
        String var = outParts.length > 1 ? outParts[1].trim() : "chart_path";
        boolean show = outSpec.contains("show");
        Bitmap bmp = Bitmap.createBitmap(900, 600, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(Color.WHITE);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.BLACK); paint.setTextSize(36f);
        c.drawText(title, 40, 55, paint);
        double max = 0, sum = 0;
        for (double v : values) { max = Math.max(max, v); sum += v; }
        if (max <= 0) max = 1;
        int[] colors = {0xFF0E7C7B, 0xFFF2A541, 0xFF5B7DB1, 0xFFC75146,
                0xFF7D5BA6, 0xFF4C956C, 0xFFD1495B, 0xFF30638E};
        if (type.equals("pie")) {
            android.graphics.RectF oval = new android.graphics.RectF(120, 90, 560, 530);
            float start = -90f;
            for (int i = 0; i < values.size(); i++) {
                float sweep = sum == 0 ? 0 : (float) (values.get(i) / sum * 360);
                paint.setColor(colors[i % colors.length]);
                c.drawArc(oval, start, sweep, true, paint);
                start += sweep;
                paint.setTextSize(28f);
                c.drawRect(600, 110 + i * 44, 630, 140 + i * 44, paint);
                paint.setColor(Color.BLACK);
                c.drawText(labels.get(i) + " " + trimNum(values.get(i)),
                        645, 138 + i * 44, paint);
            }
        } else if (type.equals("line")) {
            paint.setColor(Color.GRAY); paint.setStrokeWidth(2f);
            c.drawLine(80, 520, 860, 520, paint);
            c.drawLine(80, 90, 80, 520, paint);
            Path pathLine = new Path();
            for (int i = 0; i < values.size(); i++) {
                float x = values.size() == 1 ? 470
                        : 100 + i * (740f / (values.size() - 1));
                float y = 520 - (float) (values.get(i) / max * 400);
                if (i == 0) pathLine.moveTo(x, y); else pathLine.lineTo(x, y);
                paint.setColor(colors[i % colors.length]);
                c.drawCircle(x, y, 9, paint);
                paint.setColor(Color.BLACK); paint.setTextSize(26f);
                c.drawText(labels.get(i), x - 30, 560, paint);
                c.drawText(trimNum(values.get(i)), x - 20, y - 18, paint);
            }
            paint.setColor(colors[0]); paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(5f);
            c.drawPath(pathLine, paint);
            paint.setStyle(Paint.Style.FILL);
        } else {
            float bw = 760f / values.size();
            paint.setColor(Color.GRAY); paint.setStrokeWidth(2f);
            c.drawLine(70, 520, 860, 520, paint);
            for (int i = 0; i < values.size(); i++) {
                float h = (float) (values.get(i) / max * 400);
                paint.setColor(colors[i % colors.length]);
                c.drawRect(90 + i * bw, 520 - h, 90 + (i + 1) * bw - 18, 520, paint);
                paint.setColor(Color.BLACK); paint.setTextSize(26f);
                c.drawText(labels.get(i), 90 + i * bw, 560, paint);
                c.drawText(trimNum(values.get(i)), 90 + i * bw, 505 - h, paint);
            }
        }
        File out = resolveFile(ctx, path);
        if (out.getParentFile() != null) out.getParentFile().mkdirs();
        try (FileOutputStream fos = new FileOutputStream(out)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        }
        Vars.set(ctx, var, out.getAbsolutePath());
        if (show) {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(Uri.fromFile(out), "image/png");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(ctx, i, "");
        }
        return "Chart saved: " + out.getAbsolutePath();
    }
    private static String trimNum(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    private static String speakTracked(Context ctx, String text) {
        final CountDownLatch latch = new CountDownLatch(1);
        MAIN.post(() -> {
            if (tts == null) {
                tts = new TextToSpeech(ctx.getApplicationContext(), status -> {});
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String id) { speaking = true; }
                    @Override public void onDone(String id) {
                        speaking = false; latch.countDown();
                    }
                    @Override public void onError(String id) {
                        speaking = false; latch.countDown();
                    }
                });
            }
            speaking = true;
            int r = tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "v5");
            if (r == TextToSpeech.ERROR) { speaking = false; latch.countDown(); }
        });
        try { latch.await(60, TimeUnit.SECONDS); } catch (Exception ignored) {}
        speaking = false;
        return "Spoken: " + trunc(text, 120);
    }

    private static String notificationReply(Context ctx, String match, String reply) {
        MDAutoNotificationListener listener = MDAutoNotificationListener.get();
        if (listener == null)
            return "Needs Notification access (Settings tab)";
        try {
            for (StatusBarNotification sbn : listener.getActiveNotifications()) {
                Notification n = sbn.getNotification();
                if (n == null || n.actions == null) continue;
                Bundle ex = n.extras;
                String hay = (sbn.getPackageName() + " "
                        + str(ex == null ? null : ex.getCharSequence(Notification.EXTRA_TITLE))
                        + " " + str(ex == null ? null : ex.getCharSequence(Notification.EXTRA_TEXT)))
                        .toLowerCase(Locale.US);
                if (!match.isEmpty()
                        && !hay.contains(match.toLowerCase(Locale.US))) continue;
                for (Notification.Action action : n.actions) {
                    if (action.getRemoteInputs() == null
                            || action.getRemoteInputs().length == 0) continue;
                    Intent intent = new Intent();
                    Bundle results = new Bundle();
                    for (android.app.RemoteInput ri : action.getRemoteInputs())
                        results.putCharSequence(ri.getResultKey(), reply);
                    android.app.RemoteInput.addResultsToIntent(
                            action.getRemoteInputs(), intent, results);
                    action.actionIntent.send(ctx, 0, intent);
                    return "Replied to " + sbn.getPackageName() + ": " + trunc(reply, 100);
                }
            }
        } catch (Exception e) {
            return "Notification reply failed: " + e.getMessage();
        }
        return "No replyable notification matching: " + match;
    }
    private static String str(CharSequence cs) { return cs == null ? "" : cs.toString(); }

    private static String volumeStream(Context ctx, String spec) {
        String[] parts = spec.split("\\|");
        if (parts.length < 2) return "Use stream|percent";
        int stream;
        switch (parts[0].trim().toLowerCase(Locale.US)) {
            case "ring": stream = AudioManager.STREAM_RING; break;
            case "alarm": stream = AudioManager.STREAM_ALARM; break;
            case "notification": stream = AudioManager.STREAM_NOTIFICATION; break;
            case "call": case "voice": stream = AudioManager.STREAM_VOICE_CALL; break;
            case "system": stream = AudioManager.STREAM_SYSTEM; break;
            default: stream = AudioManager.STREAM_MUSIC;
        }
        AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        int max = am.getStreamMaxVolume(stream);
        int pct = (int) Math.max(0, Math.min(100, parseLong(parts[1], 50)));
        int flags = parts.length > 2 && parts[2].trim().equals("show")
                ? AudioManager.FLAG_SHOW_UI : 0;
        try {
            am.setStreamVolume(stream, Math.round(max * pct / 100f), flags);
        } catch (SecurityException e) {
            return "Volume change blocked by Do Not Disturb policy access";
        }
        return "Volume " + parts[0].trim() + " set to " + pct + "%";
    }

    // ================= Constraints =================
    /** Returns null when the type is not a v5 constraint. */
    static Boolean constraint(Context ctx, Macro.Constraint c) {
        if (!isV5Constraint(c.type)) return null;
        String p = c.param == null ? "" : c.param.trim();
        try {
            switch (c.type) {
                case "logic": return evalLogic(ctx, p);
                case "cell_tower_match": {
                    String cell = cellId(ctx);
                    return !cell.isEmpty() && cell.toLowerCase(Locale.US)
                            .contains(p.toLowerCase(Locale.US));
                }
                case "geofence_state": {
                    String[] parts = p.split("\\|", 2);
                    String[] geo = parts[0].split(",");
                    if (geo.length < 3) return false;
                    double[] ll = Vars.lastLatLon(ctx);
                    float[] dist = new float[1];
                    Location.distanceBetween(ll[0], ll[1],
                            parseDouble(geo[0], 0), parseDouble(geo[1], 0), dist);
                    boolean inside = dist[0] <= parseDouble(geo[2], 0);
                    return parts.length > 1
                            && parts[1].trim().equals("outside") ? !inside : inside;
                }
                case "launcher_foreground": {
                    Intent home = new Intent(Intent.ACTION_MAIN);
                    home.addCategory(Intent.CATEGORY_HOME);
                    android.content.pm.ResolveInfo ri = ctx.getPackageManager()
                            .resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
                    String launcher = ri == null || ri.activityInfo == null
                            ? "" : ri.activityInfo.packageName;
                    String fg = foregroundApp(ctx);
                    return !launcher.isEmpty() && launcher.equals(fg);
                }
                case "light_level": {
                    float[] v = readSensor(ctx, Sensor.TYPE_LIGHT, 900);
                    return v != null && compareOp(v[0], p);
                }
                case "proximity_state": {
                    float[] v = readSensor(ctx, Sensor.TYPE_PROXIMITY, 900);
                    if (v == null) return false;
                    boolean near = v[0] < 5f;
                    return p.equals("far") ? !near : near;
                }
                case "sensor_value": {
                    String[] parts = p.split("\\|");
                    if (parts.length < 3) return false;
                    int type = sensorType(parts[0]);
                    if (type <= 0) return false;
                    float[] v = readSensor(ctx, type, 900);
                    if (v == null) return false;
                    int idx = parts.length > 3
                            ? (int) parseLong(parts[3], 0) : 0;
                    if (idx < 0 || idx >= v.length) idx = 0;
                    return Engine.compareValues(String.valueOf(v[idx]),
                            parts[1].trim(), parts[2].trim());
                }
                case "device_orientation_is": {
                    float[] v = readSensor(ctx, Sensor.TYPE_ACCELEROMETER, 900);
                    if (v == null) return false;
                    switch (p) {
                        case "face_up": return v[2] > 7;
                        case "face_down": return v[2] < -7;
                        case "portrait": return Math.abs(v[1]) > Math.abs(v[0]);
                        case "landscape": return Math.abs(v[0]) > Math.abs(v[1]);
                        default: return false;
                    }
                }
                case "fold_angle_is": {
                    float angle = foldAngle(ctx);
                    return angle >= 0 && compareOp(angle, p);
                }
                case "camera_in_use": return wantState(p, cameraInUseNow(ctx));
                case "mic_in_use": return wantState(p, micInUseNow(ctx));
                case "clipboard_match": {
                    String clip = clipboardText(ctx);
                    String[] parts = p.split("\\|", 2);
                    if (parts.length == 2)
                        return Engine.compareValues(clip, parts[0].trim(), parts[1]);
                    return clip.toLowerCase(Locale.US)
                            .contains(p.toLowerCase(Locale.US));
                }
                case "notification_present": {
                    MDAutoNotificationListener l = MDAutoNotificationListener.get();
                    if (l == null) return false;
                    String[] parts = p.split("\\|", 2);
                    String list = l.listActive(parts[0].trim());
                    if (list.isEmpty()) return false;
                    return parts.length < 2 || parts[1].trim().isEmpty()
                            || list.toLowerCase(Locale.US).contains(
                                    parts[1].trim().toLowerCase(Locale.US));
                }
                case "ambient_display_on":
                    return wantState(p, getSetting(ctx, "secure", "doze_always_on")
                            .equals("1"));
                case "keyboard_showing": {
                    WatcherAccessibilityService w = WatcherAccessibilityService.get();
                    boolean showing = w != null ? w.keyboardShowing() : keyboardShowing;
                    return wantState(p, showing);
                }
                case "android_auto_connected":
                    return wantState(p, carMode(ctx));
                case "work_profile_on":
                    return wantState(p, workProfileOn(ctx));
                case "usb_device_connected": {
                    UsbManager um = (UsbManager)
                            ctx.getSystemService(Context.USB_SERVICE);
                    if (um == null) return false;
                    for (UsbDevice d : um.getDeviceList().values()) {
                        if (p.isEmpty()) return true;
                        String hay = (d.getDeviceName() + " "
                                + d.getVendorId() + " " + d.getProductId())
                                .toLowerCase(Locale.US);
                        if (hay.contains(p.toLowerCase(Locale.US))) return true;
                    }
                    return false;
                }
                case "usb_tethering_on": return wantState(p, usbTethering(ctx));
                case "hotspot_on": return wantState(p, hotspotOn(ctx));
                case "data_used_amount": {
                    String[] parts = p.split("\\|", 3);
                    if (parts.length < 3) return false;
                    long days = parseLong(parts[0], 1);
                    double mb = dataUsedBytes(ctx, days) / 1048576.0;
                    return Engine.compareValues(String.valueOf(mb),
                            parts[1].trim(), parts[2].trim());
                }
                case "stopwatch_state": {
                    String before = readStopwatch(ctx);
                    if (p.equals("running") || p.equals("stopped")) {
                        Thread.sleep(250);
                        String after = readStopwatch(ctx);
                        boolean running = !before.equals(after)
                                && parseLong(after, 0) > parseLong(before, 0);
                        return p.equals("running") ? running : !running;
                    }
                    double sec = parseLong(before, 0) / 1000.0;
                    return compareOp(sec, p.replace("s", ""));
                }
                case "last_run_age": {
                    String[] parts = p.split("\\|", 3);
                    if (parts.length < 3) return false;
                    Macro target = Store.byNameOrId(ctx, parts[0].trim());
                    if (target == null || target.lastRun == 0) return false;
                    double minutes = (System.currentTimeMillis() - target.lastRun)
                            / 60000.0;
                    return Engine.compareValues(String.valueOf(minutes),
                            parts[1].trim(), parts[2].trim());
                }
                case "invocation_is": {
                    for (String want : p.split(","))
                        if (want.trim().equalsIgnoreCase(lastInvocation))
                            return true;
                    return false;
                }
                case "mode_active": {
                    String[] parts = p.split("\\|", 2);
                    boolean active = modes(ctx).contains(parts[0].trim());
                    return parts.length > 1 && isOff(parts[1]) ? !active : active;
                }
                case "overlay_showing": {
                    String[] parts = p.split("\\|", 2);
                    boolean showing;
                    switch (parts[0].trim()) {
                        case "drawer": showing = drawerShowing; break;
                        case "scene": showing = sceneShowing; break;
                        case "edge_light": showing = edgeShowing; break;
                        case "camera_circle": showing = circleShowing; break;
                        case "animation": showing = animationShowing; break;
                        case "block_touches": showing = blockShowing; break;
                        case "floating":
                            showing = prefs(ctx).getBoolean("floating_showing", false)
                                    || drawerShowing || sceneShowing;
                            break;
                        default: showing = false;
                    }
                    return parts.length > 1 && isOff(parts[1]) ? !showing : showing;
                }
                case "tile_state_is": {
                    SharedPreferences ex = ctx.getSharedPreferences(
                            "extras", Context.MODE_PRIVATE);
                    String state = ex.getString("tile_state", "inactive");
                    String label = ex.getString("tile_label", "");
                    return p.equalsIgnoreCase(state)
                            || label.toLowerCase(Locale.US).contains(
                                    p.toLowerCase(Locale.US));
                }
                case "speaking": return wantState(p, speaking);
                case "is_rooted": return wantState(p, isRooted());
                case "adb_hacked": return wantState(p, adbHacked(ctx));
                case "shizuku_state": {
                    if (p.equals("installed")) return shizukuInstalled(ctx);
                    if (p.equals("stopped")) return !shizukuRunning(ctx);
                    return shizukuRunning(ctx);
                }
                case "home_assistant_state_is": {
                    String[] parts = p.split("\\|", 4);
                    if (parts.length < 4) return false;
                    String state = haState(parts[0].trim(), parts[1].trim(),
                            parts[2].trim());
                    return state != null && state.equalsIgnoreCase(parts[3].trim());
                }
                case "mqtt_topic_value_is": {
                    String[] parts = p.split("\\|", 5);
                    if (parts.length < 3) return false;
                    String key = parts[0].trim() + "|" + parts[1].trim();
                    String cached = mqttCache.get(key);
                    if (cached == null) {
                        cached = mqttRetained(parts[0].trim(), parts[1].trim(),
                                parts.length > 3 ? parts[3].trim() : "",
                                parts.length > 4 ? parts[4].trim() : "", 4000);
                        if (cached != null) mqttCache.put(key, cached);
                    }
                    return cached != null && cached.equals(parts[2].trim());
                }
                case "wear_connected": {
                    BluetoothManager bm = (BluetoothManager)
                            ctx.getSystemService(Context.BLUETOOTH_SERVICE);
                    BluetoothAdapter ba = bm == null ? null : bm.getAdapter();
                    if (ba == null) return false;
                    try {
                        for (BluetoothDevice d : ba.getBondedDevices()) {
                            String name = d.getName() == null ? "" : d.getName();
                            String want = p.isEmpty() ? "watch" : p;
                            if ((name.toLowerCase(Locale.US).contains(
                                        want.toLowerCase(Locale.US))
                                    || name.toLowerCase(Locale.US).contains("wear"))
                                    && btConnected(ctx, name))
                                return true;
                        }
                    } catch (SecurityException ignored) {}
                    return false;
                }
                case "signal_level": return compareOp(signalLevel(ctx), p);
                case "network_transport_is":
                    return transportName(ctx).equalsIgnoreCase(p);
                case "sim_ready": {
                    TelephonyManager tm = (TelephonyManager)
                            ctx.getSystemService(Context.TELEPHONY_SERVICE);
                    return wantState(p, tm != null && tm.getSimState()
                            == TelephonyManager.SIM_STATE_READY);
                }
                case "activity_is": return activityState.equalsIgnoreCase(p);
                case "weather_is": {
                    String[] parts = p.split("\\|", 2);
                    if (parts.length < 2) return false;
                    String cond = weatherCondition(parts[0].trim(), false);
                    return cond != null && cond.equalsIgnoreCase(parts[1].trim());
                }
                case "automation_enabled":
                    return wantState(p, automationEnabled(ctx));
                case "trigger_enabled": {
                    String[] parts = p.split("\\|", 2);
                    Set<String> s = prefs(ctx).getStringSet("disabled_triggers",
                            Collections.<String>emptySet());
                    boolean enabled = !s.contains(parts[0].trim());
                    return parts.length > 1 && isOff(parts[1]) ? !enabled : enabled;
                }
                case "macro_running": {
                    String[] parts = p.split("\\|", 2);
                    boolean running = runningMacros.contains(parts[0].trim());
                    if (!running) {
                        Macro target = Store.byNameOrId(ctx, parts[0].trim());
                        if (target != null)
                            running = runningMacros.contains(target.id);
                    }
                    return parts.length > 1 && isOff(parts[1]) ? !running : running;
                }
                case "category_enabled": {
                    String[] parts = p.split("\\|", 2);
                    boolean any = false;
                    for (Macro x : Store.load(ctx))
                        if (x.category.equalsIgnoreCase(parts[0].trim())
                                && x.enabled) any = true;
                    return parts.length > 1 && isOff(parts[1]) ? !any : any;
                }
                default: return false;
            }
        } catch (Exception e) {
            return false;
        }
    }
    private static boolean wantState(String p, boolean actual) {
        return isOff(p) ? !actual : actual;
    }
    /** p forms: ">=|5", ">5", "5" (equals). */
    static boolean compareOp(double actual, String p) {
        String s = p.trim();
        String op = "==", val = s;
        if (s.contains("|")) {
            String[] parts = s.split("\\|", 2);
            op = parts[0].trim(); val = parts[1].trim();
        } else {
            for (String cand : new String[]{">=","<=","!=","==",">","<","="})
                if (s.startsWith(cand)) {
                    op = cand; val = s.substring(cand.length()).trim(); break;
                }
        }
        return Engine.compareValues(String.valueOf(actual), op, val);
    }
    private static String readStopwatch(Context ctx) {
        try {
            V4.run(ctx, new Macro(), new Macro.ActionItem(
                    "stopwatch", "stopwatch_ms", ""), null);
        } catch (Exception ignored) {}
        String v = Vars.get(ctx, "stopwatch_ms");
        return v == null ? "0" : v;
    }

    /** Logic tree: AND / OR / NOT, parentheses, leaves constraintId[:param].
     *  Leaf params may not contain spaces or parentheses. */
    static boolean evalLogic(Context ctx, String expr) {
        List<String> tokens = new ArrayList<>();
        int i = 0;
        while (i < expr.length()) {
            char ch = expr.charAt(i);
            if (Character.isWhitespace(ch)) { i++; continue; }
            if (ch == '(' || ch == ')') { tokens.add(String.valueOf(ch)); i++; continue; }
            int j = i;
            while (j < expr.length() && !Character.isWhitespace(expr.charAt(j))
                    && expr.charAt(j) != '(' && expr.charAt(j) != ')') j++;
            tokens.add(expr.substring(i, j));
            i = j;
        }
        int[] pos = {0};
        boolean result = logicOr(ctx, tokens, pos);
        return result;
    }
    private static boolean logicOr(Context ctx, List<String> t, int[] pos) {
        boolean v = logicAnd(ctx, t, pos);
        while (pos[0] < t.size() && t.get(pos[0]).equalsIgnoreCase("OR")) {
            pos[0]++;
            boolean rhs = logicAnd(ctx, t, pos);
            v = v || rhs;
        }
        return v;
    }
    private static boolean logicAnd(Context ctx, List<String> t, int[] pos) {
        boolean v = logicUnary(ctx, t, pos);
        while (pos[0] < t.size() && t.get(pos[0]).equalsIgnoreCase("AND")) {
            pos[0]++;
            boolean rhs = logicUnary(ctx, t, pos);
            v = v && rhs;
        }
        return v;
    }
    private static boolean logicUnary(Context ctx, List<String> t, int[] pos) {
        if (pos[0] >= t.size()) return false;
        String tok = t.get(pos[0]);
        if (tok.equalsIgnoreCase("NOT") || tok.equals("!")) {
            pos[0]++;
            return !logicUnary(ctx, t, pos);
        }
        if (tok.equals("(")) {
            pos[0]++;
            boolean v = logicOr(ctx, t, pos);
            if (pos[0] < t.size() && t.get(pos[0]).equals(")")) pos[0]++;
            return v;
        }
        pos[0]++;
        String id = tok, param = "";
        int colon = tok.indexOf(':');
        if (colon > 0) {
            id = tok.substring(0, colon);
            param = tok.substring(colon + 1);
        }
        if (id.equals("logic")) return false; // no recursion into logic
        try {
            return Engine.evalConstraint(ctx, id, param);
        } catch (Exception e) { return false; }
    }

    // ---- constraint state probes ----
    static int sensorType(String name) {
        switch (name.trim().toLowerCase(Locale.US)) {
            case "light": return Sensor.TYPE_LIGHT;
            case "proximity": return Sensor.TYPE_PROXIMITY;
            case "accelerometer": return Sensor.TYPE_ACCELEROMETER;
            case "gyroscope": return Sensor.TYPE_GYROSCOPE;
            case "magnetic": return Sensor.TYPE_MAGNETIC_FIELD;
            case "pressure": return Sensor.TYPE_PRESSURE;
            case "humidity": return Sensor.TYPE_RELATIVE_HUMIDITY;
            case "temperature": return Sensor.TYPE_AMBIENT_TEMPERATURE;
            case "step": return Sensor.TYPE_STEP_COUNTER;
            case "gravity": return Sensor.TYPE_GRAVITY;
            case "rotation": return Sensor.TYPE_ROTATION_VECTOR;
            case "hinge": case "fold": return 36; // TYPE_HINGE_ANGLE
            default:
                try { return Integer.parseInt(name.trim()); }
                catch (Exception e) { return -1; }
        }
    }
    static float[] readSensor(Context ctx, int type, int timeoutMs) {
        SensorManager sm = (SensorManager)
                ctx.getSystemService(Context.SENSOR_SERVICE);
        if (sm == null) return null;
        Sensor sensor = sm.getDefaultSensor(type);
        if (sensor == null) return null;
        final float[][] box = new float[1][];
        final CountDownLatch latch = new CountDownLatch(1);
        SensorEventListener listener = new SensorEventListener() {
            @Override public void onSensorChanged(SensorEvent e) {
                box[0] = e.values.clone();
                latch.countDown();
            }
            @Override public void onAccuracyChanged(Sensor s, int a) {}
        };
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_FASTEST);
        try { latch.await(timeoutMs, TimeUnit.MILLISECONDS); }
        catch (Exception ignored) {}
        sm.unregisterListener(listener);
        return box[0];
    }
    static float foldAngle(Context ctx) {
        float[] v = readSensor(ctx, 36, 700);
        if (v != null && v.length > 0) lastFoldAngle = v[0];
        return lastFoldAngle;
    }
    static boolean cameraInUseNow(Context ctx) { return cameraInUse; }
    static boolean micInUseNow(Context ctx) {
        AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        if (am != null && Build.VERSION.SDK_INT >= 24) {
            try {
                if (!am.getActiveRecordingConfigurations().isEmpty()) return true;
            } catch (Exception ignored) {}
        }
        return micInUse;
    }
    static String clipboardText(Context ctx) {
        final String[] box = {""};
        final CountDownLatch latch = new CountDownLatch(1);
        MAIN.post(() -> {
            try {
                ClipboardManager cb = (ClipboardManager)
                        ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cb != null && cb.hasPrimaryClip()
                        && cb.getPrimaryClip().getItemCount() > 0) {
                    CharSequence t = cb.getPrimaryClip().getItemAt(0)
                            .coerceToText(ctx);
                    box[0] = t == null ? "" : t.toString();
                }
            } catch (Exception ignored) {}
            latch.countDown();
        });
        try { latch.await(800, TimeUnit.MILLISECONDS); } catch (Exception ignored) {}
        return box[0];
    }
    static boolean carMode(Context ctx) {
        UiModeManager um = (UiModeManager)
                ctx.getSystemService(Context.UI_MODE_SERVICE);
        return um != null && um.getCurrentModeType()
                == Configuration.UI_MODE_TYPE_CAR;
    }
    static boolean workProfileOn(Context ctx) {
        UserManager um = (UserManager) ctx.getSystemService(Context.USER_SERVICE);
        if (um == null) return false;
        try {
            for (UserHandle h : um.getUserProfiles())
                if (!h.equals(android.os.Process.myUserHandle())
                        && um.isQuietModeEnabled(h) == false)
                    return true;
            return um.getUserProfiles().size() > 1;
        } catch (Exception e) { return false; }
    }
    static boolean usbTethering(Context ctx) {
        try {
            ConnectivityManager cm = (ConnectivityManager)
                    ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            java.lang.reflect.Method m = cm.getClass()
                    .getMethod("getTetheredIfaces");
            String[] ifaces = (String[]) m.invoke(cm);
            if (ifaces != null) for (String iface : ifaces)
                if (iface.startsWith("rndis") || iface.startsWith("usb"))
                    return true;
        } catch (Exception ignored) {}
        for (String iface : networkIfaces())
            if (iface.startsWith("rndis")) return true;
        return false;
    }
    static boolean hotspotOn(Context ctx) {
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext()
                    .getSystemService(Context.WIFI_SERVICE);
            java.lang.reflect.Method m = wm.getClass().getMethod("isWifiApEnabled");
            return Boolean.TRUE.equals(m.invoke(wm));
        } catch (Exception ignored) {}
        return hotspotReservation != null;
    }
    static List<String> networkIfaces() {
        List<String> out = new ArrayList<>();
        try {
            java.util.Enumeration<NetworkInterface> en =
                    NetworkInterface.getNetworkInterfaces();
            while (en.hasMoreElements()) {
                NetworkInterface ni = en.nextElement();
                if (ni.isUp()) out.add(ni.getName());
            }
        } catch (Exception ignored) {}
        return out;
    }
    static String localIps() {
        StringBuilder sb = new StringBuilder();
        try {
            java.util.Enumeration<NetworkInterface> en =
                    NetworkInterface.getNetworkInterfaces();
            while (en.hasMoreElements()) {
                NetworkInterface ni = en.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                java.util.Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress a = addrs.nextElement();
                    if (a instanceof Inet4Address) {
                        if (sb.length() > 0) sb.append(',');
                        sb.append(a.getHostAddress());
                    }
                }
            }
        } catch (Exception ignored) {}
        return sb.toString();
    }
    static String transportName(Context ctx) {
        ConnectivityManager cm = (ConnectivityManager)
                ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        Network n = cm == null ? null : cm.getActiveNetwork();
        if (n == null) return "none";
        NetworkCapabilities caps = cm.getNetworkCapabilities(n);
        if (caps == null) return "none";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return "vpn";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "wifi";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "cellular";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return "ethernet";
        return "other";
    }
    static int signalLevel(Context ctx) {
        TelephonyManager tm = (TelephonyManager)
                ctx.getSystemService(Context.TELEPHONY_SERVICE);
        if (tm == null) return 0;
        try {
            SignalStrength ss = tm.getSignalStrength();
            return ss == null ? 0 : ss.getLevel();
        } catch (Exception e) { return 0; }
    }
    static String cellId(Context ctx) {
        TelephonyManager tm = (TelephonyManager)
                ctx.getSystemService(Context.TELEPHONY_SERVICE);
        if (tm == null) return "";
        try {
            List<CellInfo> cells = tm.getAllCellInfo();
            if (cells == null) return "";
            for (CellInfo ci : cells) {
                if (!ci.isRegistered()) continue;
                Object id = ci.getCellIdentity();
                if (id instanceof CellIdentityLte) {
                    CellIdentityLte l = (CellIdentityLte) id;
                    return l.getMccString() + "-" + l.getMncString() + "-" + l.getCi();
                }
                if (id instanceof CellIdentityGsm) {
                    CellIdentityGsm g = (CellIdentityGsm) id;
                    return g.getMccString() + "-" + g.getMncString() + "-" + g.getCid();
                }
                if (id instanceof CellIdentityWcdma) {
                    CellIdentityWcdma w = (CellIdentityWcdma) id;
                    return w.getMccString() + "-" + w.getMncString() + "-" + w.getCid();
                }
                if (id instanceof CellIdentityCdma)
                    return String.valueOf(((CellIdentityCdma) id).getBasestationId());
                if (Build.VERSION.SDK_INT >= 29 && id instanceof CellIdentityNr)
                    return String.valueOf(((CellIdentityNr) id).getNci());
                return String.valueOf(id);
            }
        } catch (Exception ignored) {}
        return "";
    }
    static String foregroundApp(Context ctx) {
        try {
            android.app.usage.UsageStatsManager usm =
                (android.app.usage.UsageStatsManager)
                ctx.getSystemService(Context.USAGE_STATS_SERVICE);
            long now = System.currentTimeMillis();
            android.app.usage.UsageEvents events =
                    usm.queryEvents(now - 60000, now);
            String fg = "";
            android.app.usage.UsageEvents.Event e =
                    new android.app.usage.UsageEvents.Event();
            while (events.hasNextEvent()) {
                events.getNextEvent(e);
                if (e.getEventType() == 1) fg = e.getPackageName(); // ACTIVITY_RESUMED
            }
            return fg;
        } catch (Exception e) { return ""; }
    }
    static boolean btConnected(Context ctx, String name) {
        BluetoothManager bm = (BluetoothManager)
                ctx.getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter ba = bm == null ? null : bm.getAdapter();
        if (ba == null) return false;
        try {
            for (int profile : new int[]{android.bluetooth.BluetoothProfile.HEADSET,
                    android.bluetooth.BluetoothProfile.A2DP,
                    android.bluetooth.BluetoothProfile.GATT}) {
                for (BluetoothDevice d : bm.getConnectedDevices(profile)) {
                    String n = d.getName() == null ? "" : d.getName();
                    if (name.isEmpty() || n.equalsIgnoreCase(name)) return true;
                }
            }
        } catch (Exception ignored) {}
        return false;
    }
    static long dataUsedBytes(Context ctx, long days) {
        try {
            NetworkStatsManager nsm = (NetworkStatsManager)
                    ctx.getSystemService(Context.NETWORK_STATS_SERVICE);
            long end = System.currentTimeMillis();
            long start = end - days * 86400000L;
            long total = 0;
            for (int type : new int[]{ConnectivityManager.TYPE_MOBILE,
                    ConnectivityManager.TYPE_WIFI}) {
                try {
                    NetworkStats.Bucket bucket = nsm.querySummaryForDevice(
                            type, null, start, end);
                    total += bucket.getRxBytes() + bucket.getTxBytes();
                } catch (Exception ignored) {}
            }
            return total;
        } catch (Exception e) { return 0; }
    }
    static String haState(String base, String entity, String token) {
        try {
            Map<String,String> headers = new HashMap<>();
            headers.put("Authorization", "Bearer " + token);
            headers.put("Content-Type", "application/json");
            String url = base.replaceAll("/+$", "") + "/api/states/" + entity;
            String resp = httpText("GET", url, null, headers, 8000);
            return new JSONObject(resp).optString("state", "");
        } catch (Exception e) { return null; }
    }
    /** Open-Meteo current condition bucket; cached 15 min per location. */
    static String weatherCondition(String latLon, boolean force) {
        long now = System.currentTimeMillis();
        Long at = weatherAt.get(latLon);
        if (!force && at != null && now - at < 15 * 60000L)
            return weatherCache.get(latLon);
        try {
            String[] ll = latLon.split(",");
            String url = "https://api.open-meteo.com/v1/forecast?latitude="
                    + ll[0].trim() + "&longitude=" + ll[1].trim()
                    + "&current=weather_code";
            String resp = httpText("GET", url, null, null, 10000);
            int code = new JSONObject(resp).getJSONObject("current")
                    .optInt("weather_code", -1);
            String cond;
            if (code == 0) cond = "clear";
            else if (code <= 3) cond = "cloudy";
            else if (code == 45 || code == 48) cond = "fog";
            else if (code >= 71 && code <= 77 || code == 85 || code == 86) cond = "snow";
            else if (code >= 95) cond = "storm";
            else cond = "rain";
            weatherCache.put(latLon, cond);
            weatherAt.put(latLon, now);
            return cond;
        } catch (Exception e) {
            return weatherCache.get(latLon);
        }
    }

    // ================= Trigger matching =================
    /** Custom param matching for v5 triggers; null = Engine default. */
    static Boolean triggerMatches(Macro m, String event) {
        String p = V12Config.stripExtras(m.triggerParam).trim();
        if (p.isEmpty()) return true;
        String ev = event == null ? "" : event;
        String evL = ev.toLowerCase(Locale.US);
        String pL = p.toLowerCase(Locale.US);
        switch (m.trigger) {
            case "automation_toggled": case "roaming_changed":
            case "hotspot_changed": case "usb_tethering_changed":
            case "android_auto_changed": case "auto_sync_changed":
            case "work_profile_changed": case "keyboard_changed":
            case "drawer_changed": case "daydream_changed":
            case "camera_in_use_changed": case "mic_in_use_changed":
            case "shizuku_changed": case "music_playing_changed":
            case "spotify_playback_changed": case "sim_changed":
            case "activity_recognition_changed": case "weather_changed":
            case "network_transport_changed": case "cell_type_changed":
            case "volume_button_pressed": case "volume_long_press":
            case "media_button_pressed": case "swipe_gesture":
                return evL.equals(pL) || evL.startsWith(pL + "|");
            case "signal_changed": {
                if (pL.equals("on") || pL.equals("off"))
                    return evL.startsWith(pL + "|") || evL.equals(pL);
                int want = (int) parseLong(p, -1);
                String[] parts = ev.split("\\|");
                return parts.length > 1 && parseLong(parts[1], -1) >= want;
            }
            case "macro_enabled_changed": case "app_enabled_changed":
            case "mode_changed": case "notification_removed":
            case "email_received": case "share_received": {
                String[] pp = p.split("\\|", 2);
                String[] ee = ev.split("\\|", 2);
                boolean first = pp[0].trim().isEmpty()
                        || ee[0].toLowerCase(Locale.US).contains(
                                pp[0].trim().toLowerCase(Locale.US));
                boolean second = pp.length < 2 || pp[1].trim().isEmpty()
                        || (ee.length > 1 && ee[1].toLowerCase(Locale.US)
                                .contains(pp[1].trim().toLowerCase(Locale.US)));
                return first && second;
            }
            case "fold_angle_changed": {
                double want = parseDouble(p, -1);
                double angle = parseDouble(ev, -1);
                return want < 0 || angle >= want;
            }
            case "failed_unlock":
                return parseLong(ev, 0) >= parseLong(p, 1);
            case "data_usage_threshold":
                return parseDouble(ev, 0) >= parseDouble(p, Double.MAX_VALUE);
            case "sleep_detected":
                return parseLong(ev, 0) >= parseLong(p, 60);
            case "logcat_match": {
                try {
                    return java.util.regex.Pattern.compile(p,
                            java.util.regex.Pattern.CASE_INSENSITIVE)
                            .matcher(ev).find();
                } catch (Exception e) { return evL.contains(pL); }
            }
            case "home_assistant_state_changed": {
                // param base|entity|token[|state]; event entity|state
                String[] pp = p.split("\\|", 4);
                String[] ee = ev.split("\\|", 2);
                if (pp.length < 2 || ee.length < 2) return false;
                if (!ee[0].equalsIgnoreCase(pp[1].trim())) return false;
                return pp.length < 4 || pp[3].trim().isEmpty()
                        || ee[1].equalsIgnoreCase(pp[3].trim());
            }
            case "mqtt_message": {
                // param host:port|topic...; event topic|payload
                String[] pp = p.split("\\|", 2);
                if (pp.length < 2) return false;
                String topic = pp[1].split("\\|")[0].trim();
                String evTopic = ev.split("\\|", 2)[0];
                return topicMatches(topic, evTopic);
            }
            case "system_setting_changed":
                return evL.equals(pL) || evL.startsWith(pL + "=");
            case "run_command_received":
                return ev.equals(p); // token must match exactly
            default:
                return null;
        }
    }
    static boolean topicMatches(String filter, String topic) {
        if (filter.equals(topic) || filter.equals("#")) return true;
        String[] f = filter.split("/"), t = topic.split("/");
        for (int i = 0; i < f.length; i++) {
            if (f[i].equals("#")) return true;
            if (i >= t.length) return false;
            if (!f[i].equals("+") && !f[i].equals(t[i])) return false;
        }
        return f.length == t.length;
    }
    static void fire(Context ctx, String trigger, String event,
                     Map<String,String> vars) {
        Engine.fireText(ctx, trigger, event, vars);
    }
    private static Map<String,String> vars(String... kv) {
        Map<String,String> v = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) v.put(kv[i], kv[i + 1]);
        return v;
    }

    // ================= MQTT (subscribe) =================
    private static final Map<String,MqttSub> mqttSubs = new ConcurrentHashMap<>();
    private static class MqttSub {
        final String key, host, topic, user, pass;
        final int port;
        volatile boolean stop;
        Socket socket;
        Thread thread;
        MqttSub(String key, String host, int port, String topic,
                String user, String pass) {
            this.key = key; this.host = host; this.port = port;
            this.topic = topic; this.user = user; this.pass = pass;
        }
    }
    private static void mqttWriteUtf(ByteArrayOutputStream out, String s)
            throws Exception {
        byte[] b = s.getBytes(StandardCharsets.UTF_8);
        out.write((b.length >> 8) & 0xFF); out.write(b.length & 0xFF);
        out.write(b);
    }
    private static void mqttWriteVarInt(OutputStream out, int v) throws Exception {
        do {
            int d = v % 128; v /= 128;
            if (v > 0) d |= 0x80;
            out.write(d);
        } while (v > 0);
    }
    private static Socket mqttConnect(String host, int port, String user,
                                      String pass) throws Exception {
        Socket socket = new Socket(host, port);
        socket.setSoTimeout(70000);
        OutputStream out = socket.getOutputStream();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        mqttWriteUtf(body, "MQTT");
        body.write(4); // protocol level 3.1.1
        int flags = 0x02; // clean session
        if (user != null && !user.isEmpty()) flags |= 0x80;
        if (pass != null && !pass.isEmpty()) flags |= 0x40;
        body.write(flags);
        body.write(0); body.write(60); // keepalive 60s
        mqttWriteUtf(body, "mdauto-" + System.currentTimeMillis() % 100000);
        if ((flags & 0x80) != 0) mqttWriteUtf(body, user);
        if ((flags & 0x40) != 0) mqttWriteUtf(body, pass);
        out.write(0x10);
        mqttWriteVarInt(out, body.size());
        out.write(body.toByteArray());
        out.flush();
        InputStream in = socket.getInputStream();
        int type = in.read();
        int len = mqttReadVarInt(in);
        byte[] resp = readFully(in, len);
        if (type != 0x20 || resp.length < 2 || resp[1] != 0)
            throw new Exception("MQTT connect refused");
        return socket;
    }
    private static int mqttReadVarInt(InputStream in) throws Exception {
        int value = 0, shift = 0, b;
        do {
            b = in.read();
            if (b < 0) throw new Exception("MQTT stream closed");
            value |= (b & 0x7F) << shift;
            shift += 7;
        } while ((b & 0x80) != 0);
        return value;
    }
    private static byte[] readFully(InputStream in, int len) throws Exception {
        byte[] buf = new byte[len];
        int off = 0;
        while (off < len) {
            int n = in.read(buf, off, len - off);
            if (n < 0) throw new Exception("stream closed");
            off += n;
        }
        return buf;
    }
    private static void mqttSubscribe(Socket socket, String topic) throws Exception {
        OutputStream out = socket.getOutputStream();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write(0); body.write(1); // packet id
        mqttWriteUtf(body, topic);
        body.write(0); // QoS 0
        out.write(0x82);
        mqttWriteVarInt(out, body.size());
        out.write(body.toByteArray());
        out.flush();
    }
    /** Reads one packet; returns {topic, payload} for PUBLISH, else null. */
    private static String[] mqttReadPublish(InputStream in) throws Exception {
        int header = in.read();
        if (header < 0) throw new Exception("MQTT stream closed");
        int len = mqttReadVarInt(in);
        byte[] body = readFully(in, len);
        if ((header & 0xF0) != 0x30) return null;
        int qos = (header >> 1) & 0x03;
        if (body.length < 2) return null;
        int tlen = ((body[0] & 0xFF) << 8) | (body[1] & 0xFF);
        String topic = new String(body, 2, Math.min(tlen, body.length - 2),
                StandardCharsets.UTF_8);
        int off = 2 + tlen + (qos > 0 ? 2 : 0);
        String payload = off <= body.length
                ? new String(body, off, body.length - off, StandardCharsets.UTF_8)
                : "";
        return new String[]{topic, payload};
    }
    private static String[] parseMqttSpec(String spec) {
        // host:port|topic|user|pass  -> {host, port, topic, user, pass}
        String[] parts = spec.split("\\|", 4);
        String hp = parts[0].trim();
        String host = hp, port = "1883";
        int colon = hp.lastIndexOf(':');
        if (colon > 0) { host = hp.substring(0, colon); port = hp.substring(colon + 1); }
        return new String[]{host, port,
                parts.length > 1 ? parts[1].trim() : "#",
                parts.length > 2 ? parts[2].trim() : "",
                parts.length > 3 ? parts[3].trim() : ""};
    }
    static String mqttRetained(String hostPort, String topic, String user,
                               String pass, int timeoutMs) {
        String[] spec = parseMqttSpec(hostPort + "|" + topic + "|" + user + "|" + pass);
        Socket socket = null;
        try {
            socket = mqttConnect(spec[0], (int) parseLong(spec[1], 1883),
                    spec[3], spec[4]);
            socket.setSoTimeout(timeoutMs);
            mqttSubscribe(socket, spec[2]);
            long deadline = System.currentTimeMillis() + timeoutMs;
            InputStream in = socket.getInputStream();
            while (System.currentTimeMillis() < deadline) {
                String[] pub = mqttReadPublish(in);
                if (pub != null) return pub[1];
            }
        } catch (Exception ignored) {
        } finally {
            if (socket != null) try { socket.close(); } catch (Exception ignored) {}
        }
        return null;
    }
    private static void startMqttSub(Context ctx, String spec) {
        if (mqttSubs.containsKey(spec)) return;
        String[] s = parseMqttSpec(spec);
        MqttSub sub = new MqttSub(spec, s[0], (int) parseLong(s[1], 1883),
                s[2], s[3], s[4]);
        mqttSubs.put(spec, sub);
        sub.thread = new Thread(() -> {
            while (!sub.stop) {
                try {
                    sub.socket = mqttConnect(sub.host, sub.port, sub.user, sub.pass);
                    mqttSubscribe(sub.socket, sub.topic);
                    InputStream in = sub.socket.getInputStream();
                    long lastPing = System.currentTimeMillis();
                    while (!sub.stop) {
                        sub.socket.setSoTimeout(20000);
                        try {
                            String[] pub = mqttReadPublish(in);
                            if (pub != null) {
                                mqttCache.put(sub.host + ":" + sub.port + "|"
                                        + pub[0], pub[1]);
                                Vars.set(ctx, "mqtt_topic", pub[0]);
                                Vars.set(ctx, "mqtt_payload", pub[1]);
                                fire(ctx, "mqtt_message", pub[0] + "|" + pub[1],
                                        vars("mqtt_topic", pub[0],
                                                "mqtt_payload", pub[1]));
                            }
                        } catch (java.net.SocketTimeoutException e) {
                            if (System.currentTimeMillis() - lastPing > 45000) {
                                OutputStream out = sub.socket.getOutputStream();
                                out.write(0xC0); out.write(0); out.flush();
                                lastPing = System.currentTimeMillis();
                            }
                        }
                    }
                } catch (Exception e) {
                    if (!sub.stop) {
                        try { Thread.sleep(15000); } catch (Exception ignored) {}
                    }
                } finally {
                    if (sub.socket != null)
                        try { sub.socket.close(); } catch (Exception ignored) {}
                }
            }
        }, "mdauto-mqtt");
        sub.thread.setDaemon(true);
        sub.thread.start();
    }
    private static void stopMqttSub(String spec) {
        MqttSub sub = mqttSubs.remove(spec);
        if (sub != null) {
            sub.stop = true;
            if (sub.socket != null)
                try { sub.socket.close(); } catch (Exception ignored) {}
        }
    }

    // ================= MCP server =================
    private static volatile CountDownLatch mcpLatch;
    private static ServerSocket mcpSocket;
    private static int mcpPort = -1;
    private static void startMcp(Context ctx, int port) {
        if (mcpSocket != null && mcpPort == port) return;
        stopMcp();
        mcpPort = port;
        Thread t = new Thread(() -> {
            try {
                mcpSocket = new ServerSocket(port);
                while (!mcpSocket.isClosed()) {
                    Socket client = mcpSocket.accept();
                    new Thread(() -> handleMcp(ctx, client)).start();
                }
            } catch (Exception ignored) {}
        }, "mdauto-mcp");
        t.setDaemon(true);
        t.start();
    }
    private static void stopMcp() {
        if (mcpSocket != null) {
            try { mcpSocket.close(); } catch (Exception ignored) {}
            mcpSocket = null; mcpPort = -1;
        }
    }
    private static void handleMcp(Context ctx, Socket client) {
        try {
            client.setSoTimeout(30000);
            InputStream in = client.getInputStream();
            ByteArrayOutputStream head = new ByteArrayOutputStream();
            int matched = 0;
            int b;
            while ((b = in.read()) >= 0) {
                head.write(b);
                if ((matched == 0 || matched == 2) && b == '\r') matched++;
                else if ((matched == 1 || matched == 3) && b == '\n') {
                    matched++;
                    if (matched == 4) break;
                } else matched = 0;
                if (head.size() > 16384) break;
            }
            String headers = head.toString("UTF-8");
            int len = 0;
            for (String line : headers.split("\r\n"))
                if (line.toLowerCase(Locale.US).startsWith("content-length:"))
                    len = (int) parseLong(line.substring(15), 0);
            String body = len > 0
                    ? new String(readFully(in, len), StandardCharsets.UTF_8) : "";
            String method = "", id = "null", params = "{}";
            try {
                JSONObject o = new JSONObject(body);
                method = o.optString("method", "");
                if (o.has("id")) id = o.get("id").toString();
                params = o.optJSONObject("params") == null ? "{}"
                        : o.getJSONObject("params").toString();
            } catch (Exception ignored) {}
            Vars.set(ctx, "mcp_method", method);
            Vars.set(ctx, "mcp_params", params);
            Vars.set(ctx, "mcp_body", body);
            prefs(ctx).edit().remove("mcp_response").apply();
            mcpLatch = new CountDownLatch(1);
            fire(ctx, "mcp_request", method,
                    vars("mcp_method", method, "mcp_params", params,
                            "mcp_body", body));
            mcpLatch.await(10, TimeUnit.SECONDS);
            String response = prefs(ctx).getString("mcp_response", "");
            if (response == null || response.isEmpty())
                response = "MDAuto received MCP request: " + method;
            JSONObject result = new JSONObject();
            JSONArray content = new JSONArray();
            JSONObject item = new JSONObject();
            item.put("type", "text"); item.put("text", response);
            content.put(item);
            result.put("content", content);
            String json = "{\"jsonrpc\":\"2.0\",\"id\":" + id
                    + ",\"result\":" + result + "}";
            OutputStream out = client.getOutputStream();
            byte[] payload = json.getBytes(StandardCharsets.UTF_8);
            out.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n"
                    + "Content-Length: " + payload.length + "\r\n\r\n")
                    .getBytes(StandardCharsets.UTF_8));
            out.write(payload);
            out.flush();
        } catch (Exception ignored) {
        } finally {
            try { client.close(); } catch (Exception ignored) {}
        }
    }

    // ================= Watchers (refresh / poll) =================
    private static boolean watchersRegistered;
    private static String refreshSignature = "";
    private static BroadcastReceiver broadcastReceiver;
    private static final List<BroadcastReceiver> dataSmsReceivers = new ArrayList<>();
    private static final List<ContentObserver> settingObservers = new ArrayList<>();
    private static PhoneStateListener phoneListener;
    private static Object telephonyCallback;
    private static ConnectivityManager.NetworkCallback networkCallback;
    private static MediaSession mediaSession;
    private static BluetoothLeScanner bleScanner;
    private static ScanCallback bleCallback;
    private static Process logcatProcess;
    private static Thread logcatThread;
    private static SensorEventListener accelListener, foldListener;
    private static final List<View> swipeViews = new ArrayList<>();
    private static ContentObserver smsSentObserver;

    // poll diff state (null = no baseline yet)
    private static Map<String,Boolean> macroEnabledWas;
    private static Set<String> notifKeysWas;
    private static String trackWas, transportWas, ipWas, cellWas, a11yWas;
    private static Boolean musicWas, hotspotWas, usbTetherWas, autoSyncWas,
            workProfileWas, carWas, shizukuWas, roamingWas;
    private static long lastCellPoll, lastWeatherPoll, lastDataPoll,
            lastActivityPoll, lastScreenContentPoll;
    private static boolean due(long last, long intervalMs) {
        return System.currentTimeMillis() - last >= intervalMs;
    }
    private static boolean nowCellDue(Context ctx) {
        if (!due(lastCellPoll,
                V12Settings.cellTowerSeconds(ctx) * 1000L)) return false;
        lastCellPoll = System.currentTimeMillis();
        return true;
    }
    private static long lastSlowPoll, lastHaPoll, lastShizukuPoll,
            lastCalendarPoll, stillSince, screenOffSince;
    private static final Map<String,String> haWas = new HashMap<>();
    private static final Map<String,String> weatherWas = new HashMap<>();
    private static final Set<String> calendarEndedFired = new HashSet<>();
    private static final Map<String,Long> bleSeenAt = new HashMap<>();
    private static double accelVariance;
    private static float lastAccelMag = SensorManager.GRAVITY_EARTH;
    private static String activityWas = "still";
    private static boolean sleepFired;

    private static Set<String> neededTriggers(Context ctx) {
        Set<String> needed = new HashSet<>();
        for (Macro m : Store.load(ctx))
            if (m.enabled && !"block".equals(m.kind))
                for (Macro.TriggerItem t : m.allTriggers())
                    if (!t.disabled) needed.add(t.type);
        return needed;
    }
    /** One trigger-view per matching trigger item (v12 multi-trigger);
     *  view.triggerParam is that item's param, extras stripped. */
    private static List<Macro> macrosWith(Context ctx, String trigger) {
        List<Macro> out = new ArrayList<>();
        for (Macro m : Store.load(ctx)) {
            if (!m.enabled || "block".equals(m.kind)) continue;
            for (Macro.TriggerItem t : m.allTriggers()) {
                if (t.disabled || !t.type.equals(trigger)) continue;
                Macro view = m.triggerView(t);
                view.triggerParam = V12Config.stripExtras(t.param);
                out.add(view);
            }
        }
        return out;
    }

    /** Called from MonitorService onCreate/onStartCommand. Idempotent;
     *  diff-managed watchers follow the current macro list. */
    static void refresh(Context ctx) {
        lastCtx = ctx.getApplicationContext();
        try {
            // app_initialized: once per version
            int version = 0;
            try {
                version = ctx.getPackageManager()
                        .getPackageInfo(ctx.getPackageName(), 0).versionCode;
            } catch (Exception ignored) {}
            if (prefs(ctx).getInt("init_version", -1) != version) {
                prefs(ctx).edit().putInt("init_version", version).apply();
                fire(ctx, "app_initialized", String.valueOf(version),
                        vars("app_version", String.valueOf(version)));
            }
            if (!watchersRegistered) {
                watchersRegistered = true;
                registerBroadcasts(ctx);
                registerTelephony(ctx);
                registerNetwork(ctx);
                registerCameraMic(ctx);
                registerSmsSent(ctx);
            }
            StringBuilder sig = new StringBuilder();
            for (Macro m : Store.load(ctx))
                if (m.enabled)
                    for (Macro.TriggerItem t : m.allTriggers())
                        sig.append(t.type).append('=')
                                .append(t.param).append(';');
            if (sig.toString().equals(refreshSignature)) return;
            refreshSignature = sig.toString();
            refreshMqtt(ctx);
            refreshMcp(ctx);
            refreshLogcat(ctx);
            refreshBle(ctx);
            refreshMediaSession(ctx);
            refreshSwipeEdges(ctx);
            refreshSettingObservers(ctx);
            refreshDataSms(ctx);
            refreshSensors(ctx);
        } catch (Exception ignored) {}
    }

    static void shutdown(Context ctx) {
        try {
            if (broadcastReceiver != null) ctx.unregisterReceiver(broadcastReceiver);
        } catch (Exception ignored) {}
        broadcastReceiver = null;
        for (String spec : new ArrayList<>(mqttSubs.keySet())) stopMqttSub(spec);
        stopMcp();
        stopLogcat();
        stopBle(ctx);
        if (mediaSession != null) { mediaSession.release(); mediaSession = null; }
        watchersRegistered = false;
        refreshSignature = "";
    }

    private static void registerBroadcasts(Context ctx) {
        broadcastReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent intent) {
                String a = intent.getAction();
                if (a == null) return;
                switch (a) {
                    case Intent.ACTION_PACKAGE_CHANGED: {
                        Uri data = intent.getData();
                        String pkg = data == null ? "" : data.getSchemeSpecificPart();
                        boolean enabled = false;
                        try {
                            enabled = c.getPackageManager()
                                    .getApplicationInfo(pkg, 0).enabled;
                        } catch (Exception ignored) {}
                        fire(c, "app_enabled_changed",
                                pkg + "|" + (enabled ? "enabled" : "disabled"),
                                vars("package", pkg,
                                        "app_state", enabled ? "enabled" : "disabled"));
                        break;
                    }
                    case "android.intent.action.SIM_STATE_CHANGED": {
                        String state = intent.getStringExtra("ss");
                        TelephonyManager tm = (TelephonyManager)
                                c.getSystemService(Context.TELEPHONY_SERVICE);
                        boolean ready = tm != null && tm.getSimState()
                                == TelephonyManager.SIM_STATE_READY;
                        fire(c, "sim_changed", ready ? "ready" : "absent",
                                vars("sim_state", state == null ? "" : state));
                        break;
                    }
                    case Intent.ACTION_MANAGED_PROFILE_AVAILABLE:
                    case Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE:
                    case Intent.ACTION_MANAGED_PROFILE_ADDED:
                    case Intent.ACTION_MANAGED_PROFILE_REMOVED: {
                        boolean on = workProfileOn(c);
                        workProfileWas = on;
                        fire(c, "work_profile_changed", on ? "on" : "off", null);
                        break;
                    }
                    case "android.app.action.ENTER_CAR_MODE":
                        carWas = true;
                        fire(c, "android_auto_changed", "on", null);
                        break;
                    case "android.app.action.EXIT_CAR_MODE":
                        carWas = false;
                        fire(c, "android_auto_changed", "off", null);
                        break;
                    case "com.spotify.music.playbackstatechanged": {
                        boolean playing = intent.getBooleanExtra("playing", false);
                        fire(c, "spotify_playback_changed",
                                playing ? "playing" : "paused",
                                vars("spotify_playing", String.valueOf(playing)));
                        break;
                    }
                    case "com.spotify.music.metadatachanged": {
                        String track = intent.getStringExtra("track");
                        String artist = intent.getStringExtra("artist");
                        fire(c, "spotify_playback_changed", "track",
                                vars("spotify_track", track == null ? "" : track,
                                        "spotify_artist", artist == null ? "" : artist));
                        break;
                    }
                    case "com.mdauto.WEAR_EVENT": {
                        String event = intent.getStringExtra("event");
                        String dataText = intent.getStringExtra("data");
                        fire(c, "wear_event", event == null ? "" : event,
                                vars("wear_event", event == null ? "" : event,
                                        "wear_data", dataText == null ? "" : dataText));
                        break;
                    }
                    case Intent.ACTION_SCREEN_OFF:
                        screenOffSince = System.currentTimeMillis();
                        sleepFired = false;
                        break;
                    case Intent.ACTION_SCREEN_ON:
                        screenOffSince = 0;
                        sleepFired = false;
                        break;
                }
            }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addAction("android.intent.action.SIM_STATE_CHANGED");
        f.addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE);
        f.addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE);
        f.addAction(Intent.ACTION_MANAGED_PROFILE_ADDED);
        f.addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED);
        f.addAction(UiModeManager.ACTION_ENTER_CAR_MODE);
        f.addAction(UiModeManager.ACTION_EXIT_CAR_MODE);
        f.addAction("com.spotify.music.playbackstatechanged");
        f.addAction("com.spotify.music.metadatachanged");
        f.addAction("com.mdauto.WEAR_EVENT");
        f.addAction(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addDataScheme("package");
        try {
            // PACKAGE_CHANGED needs the package scheme; other actions in the
            // same filter still match (scheme only restricts data intents).
            ctx.registerReceiver(broadcastReceiver, f);
        } catch (Exception ignored) {}
        // Second registration without data scheme for non-package actions.
        try {
            IntentFilter f2 = new IntentFilter();
            for (int i = 0; i < f.countActions(); i++) {
                String act = f.getAction(i);
                // PACKAGE_CHANGED is covered by the scheme filter above;
                // adding it here too would double-fire.
                if (!Intent.ACTION_PACKAGE_CHANGED.equals(act)) f2.addAction(act);
            }
            ctx.registerReceiver(broadcastReceiver, f2);
        } catch (Exception ignored) {}
    }

    private static void onSignal(Context ctx, int level) {
        fire(ctx, "signal_changed", (level > 0 ? "on" : "off") + "|" + level,
                vars("signal_level", String.valueOf(level)));
    }
    private static void onServiceState(Context ctx, ServiceState ss) {
        if (ss == null) return;
        boolean roaming = ss.getRoaming();
        if (roamingWas == null || roamingWas != roaming) {
            roamingWas = roaming;
            fire(ctx, "roaming_changed", roaming ? "on" : "off", null);
        }
        TelephonyManager tm = (TelephonyManager)
                ctx.getSystemService(Context.TELEPHONY_SERVICE);
        int type = 0;
        try { type = tm.getDataNetworkType(); } catch (Exception ignored) {}
        String gen = networkGen(type);
        if (!gen.equals(prefs(ctx).getString("cell_gen", ""))) {
            prefs(ctx).edit().putString("cell_gen", gen).apply();
            fire(ctx, "cell_type_changed", gen,
                    vars("cell_type", gen));
        }
    }
    static String networkGen(int type) {
        switch (type) {
            case TelephonyManager.NETWORK_TYPE_GPRS:
            case TelephonyManager.NETWORK_TYPE_EDGE:
            case TelephonyManager.NETWORK_TYPE_CDMA:
            case TelephonyManager.NETWORK_TYPE_1xRTT:
            case TelephonyManager.NETWORK_TYPE_IDEN: return "2g";
            case TelephonyManager.NETWORK_TYPE_UMTS:
            case TelephonyManager.NETWORK_TYPE_EVDO_0:
            case TelephonyManager.NETWORK_TYPE_EVDO_A:
            case TelephonyManager.NETWORK_TYPE_HSDPA:
            case TelephonyManager.NETWORK_TYPE_HSUPA:
            case TelephonyManager.NETWORK_TYPE_HSPA:
            case TelephonyManager.NETWORK_TYPE_EVDO_B:
            case TelephonyManager.NETWORK_TYPE_EHRPD:
            case TelephonyManager.NETWORK_TYPE_HSPAP: return "3g";
            case TelephonyManager.NETWORK_TYPE_LTE: return "4g";
            case TelephonyManager.NETWORK_TYPE_NR: return "5g";
            default: return "unknown";
        }
    }
    private static void registerTelephony(Context ctx) {
        TelephonyManager tm = (TelephonyManager)
                ctx.getSystemService(Context.TELEPHONY_SERVICE);
        if (tm == null) return;
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                telephonyCallback = new TelephonyCallbackImpl(ctx);
                tm.registerTelephonyCallback(
                        r -> MAIN.post(r),
                        (android.telephony.TelephonyCallback) telephonyCallback);
                return;
            } catch (Exception ignored) {}
        }
        try {
            phoneListener = new PhoneStateListener() {
                @Override public void onSignalStrengthsChanged(SignalStrength ss) {
                    onSignal(ctx, ss == null ? 0 : ss.getLevel());
                }
                @Override public void onServiceStateChanged(ServiceState ss) {
                    onServiceState(ctx, ss);
                }
                @Override public void onDataConnectionStateChanged(int state, int type) {
                    String gen = networkGen(type);
                    if (!gen.equals(prefs(ctx).getString("cell_gen", ""))) {
                        prefs(ctx).edit().putString("cell_gen", gen).apply();
                        fire(ctx, "cell_type_changed", gen, vars("cell_type", gen));
                    }
                }
            };
            tm.listen(phoneListener, PhoneStateListener.LISTEN_SIGNAL_STRENGTHS
                    | PhoneStateListener.LISTEN_SERVICE_STATE
                    | PhoneStateListener.LISTEN_DATA_CONNECTION_STATE);
        } catch (Exception ignored) {}
    }
    /** API 31+ telephony callback; separate class so older devices never load it. */
    public static class TelephonyCallbackImpl
            extends android.telephony.TelephonyCallback
            implements android.telephony.TelephonyCallback.SignalStrengthsListener,
                    android.telephony.TelephonyCallback.ServiceStateListener,
                    android.telephony.TelephonyCallback.DataConnectionStateListener {
        private final Context ctx;
        TelephonyCallbackImpl(Context ctx) { this.ctx = ctx; }
        @Override public void onSignalStrengthsChanged(SignalStrength ss) {
            onSignal(ctx, ss == null ? 0 : ss.getLevel());
        }
        @Override public void onServiceStateChanged(ServiceState ss) {
            onServiceState(ctx, ss);
        }
        @Override public void onDataConnectionStateChanged(int state, int type) {
            String gen = networkGen(type);
            if (!gen.equals(prefs(ctx).getString("cell_gen", ""))) {
                prefs(ctx).edit().putString("cell_gen", gen).apply();
                fire(ctx, "cell_type_changed", gen, vars("cell_type", gen));
            }
        }
    }

    private static void registerNetwork(Context ctx) {
        ConnectivityManager cm = (ConnectivityManager)
                ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return;
        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(Network n) { checkTransport(ctx); }
            @Override public void onLost(Network n) { checkTransport(ctx); }
            @Override public void onCapabilitiesChanged(Network n,
                    NetworkCapabilities caps) { checkTransport(ctx); }
        };
        try { cm.registerDefaultNetworkCallback(networkCallback); }
        catch (Exception ignored) {}
    }
    private static void checkTransport(Context ctx) {
        String transport = transportName(ctx);
        String ip = localIps();
        if (transportWas == null) { transportWas = transport; ipWas = ip; return; }
        if (!transport.equals(transportWas)) {
            transportWas = transport;
            fire(ctx, "network_transport_changed", transport,
                    vars("network_transport", transport));
        }
        if (!ip.equals(ipWas)) {
            ipWas = ip;
            fire(ctx, "ip_address_changed", ip, vars("ip_address", ip));
        }
    }

    private static void registerCameraMic(Context ctx) {
        try {
            CameraManager cm = (CameraManager)
                    ctx.getSystemService(Context.CAMERA_SERVICE);
            if (cm != null) cm.registerAvailabilityCallback(
                    new CameraManager.AvailabilityCallback() {
                        @Override public void onCameraUnavailable(String id) {
                            if (!cameraInUse) {
                                cameraInUse = true;
                                fire(ctx, "camera_in_use_changed", "on",
                                        vars("camera_id", id));
                            }
                        }
                        @Override public void onCameraAvailable(String id) {
                            if (cameraInUse) {
                                cameraInUse = false;
                                fire(ctx, "camera_in_use_changed", "off",
                                        vars("camera_id", id));
                            }
                        }
                    }, MAIN);
        } catch (Exception ignored) {}
        try {
            AudioManager am = (AudioManager)
                    ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am != null && Build.VERSION.SDK_INT >= 24)
                am.registerAudioRecordingCallback(
                        new AudioManager.AudioRecordingCallback() {
                            @Override public void onRecordingConfigChanged(
                                    List<AudioRecordingConfiguration> configs) {
                                boolean recording = configs != null
                                        && !configs.isEmpty();
                                if (recording != micInUse) {
                                    micInUse = recording;
                                    fire(ctx, "mic_in_use_changed",
                                            recording ? "on" : "off", null);
                                }
                            }
                        }, MAIN);
        } catch (Exception ignored) {}
    }

    private static long lastSmsSentId = -1;
    private static void registerSmsSent(Context ctx) {
        smsSentObserver = new ContentObserver(MAIN) {
            @Override public void onChange(boolean self) { checkSmsSent(ctx); }
        };
        try {
            ctx.getContentResolver().registerContentObserver(
                    Uri.parse("content://sms/sent"), true, smsSentObserver);
        } catch (Exception ignored) {}
        checkSmsSentBaseline(ctx);
    }
    private static void checkSmsSentBaseline(Context ctx) {
        try (android.database.Cursor cur = ctx.getContentResolver().query(
                Uri.parse("content://sms/sent"),
                new String[]{"_id"}, null, null, "_id DESC LIMIT 1")) {
            if (cur != null && cur.moveToFirst()) lastSmsSentId = cur.getLong(0);
        } catch (Exception ignored) {}
    }
    private static void checkSmsSent(Context ctx) {
        try (android.database.Cursor cur = ctx.getContentResolver().query(
                Uri.parse("content://sms/sent"),
                new String[]{"_id", "address", "body"}, null, null,
                "_id DESC LIMIT 1")) {
            if (cur == null || !cur.moveToFirst()) return;
            long id = cur.getLong(0);
            if (id == lastSmsSentId) return;
            boolean baseline = lastSmsSentId < 0;
            lastSmsSentId = id;
            if (baseline) return;
            String address = cur.getString(1), body = cur.getString(2);
            fire(ctx, "sms_sent",
                    (address == null ? "" : address) + "|" + (body == null ? "" : body),
                    vars("sms_recipient", address == null ? "" : address,
                            "sms_body", body == null ? "" : body));
        } catch (Exception ignored) {}
    }

    private static void refreshMqtt(Context ctx) {
        Set<String> want = new HashSet<>();
        for (Macro m : macrosWith(ctx, "mqtt_message"))
            if (!m.triggerParam.trim().isEmpty()) want.add(m.triggerParam.trim());
        for (String spec : new ArrayList<>(mqttSubs.keySet()))
            if (!want.contains(spec)) stopMqttSub(spec);
        for (String spec : want) startMqttSub(ctx, spec);
    }
    private static void refreshMcp(Context ctx) {
        List<Macro> macros = macrosWith(ctx, "mcp_request");
        if (macros.isEmpty()) { stopMcp(); return; }
        int port = (int) parseLong(macros.get(0).triggerParam, 8766);
        startMcp(ctx, port <= 0 ? 8766 : port);
    }
    private static void refreshLogcat(Context ctx) {
        List<Macro> macros = macrosWith(ctx, "logcat_match");
        if (macros.isEmpty()) { stopLogcat(); return; }
        if (logcatThread != null && logcatThread.isAlive()) return;
        logcatThread = new Thread(() -> {
            try {
                logcatProcess = Runtime.getRuntime().exec(
                        new String[]{"logcat", "-v", "brief", "-T", "1"});
                try (BufferedReader r = new BufferedReader(new InputStreamReader(
                        logcatProcess.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    long lastFire = 0;
                    while ((line = r.readLine()) != null) {
                        if (System.currentTimeMillis() - lastFire < 1000) continue;
                        for (Macro m : macrosWith(ctx, "logcat_match")) {
                            Boolean match = triggerMatches(m, line);
                            if (Boolean.TRUE.equals(match)) {
                                lastFire = System.currentTimeMillis();
                                fire(ctx, "logcat_match", line,
                                        vars("logcat_line", line));
                                break;
                            }
                        }
                    }
                }
            } catch (Exception ignored) {}
        }, "mdauto-logcat");
        logcatThread.setDaemon(true);
        logcatThread.start();
    }
    private static void stopLogcat() {
        if (logcatProcess != null) { logcatProcess.destroy(); logcatProcess = null; }
        logcatThread = null;
    }
    private static void refreshBle(Context ctx) {
        List<Macro> macros = macrosWith(ctx, "ble_beacon_seen");
        if (macros.isEmpty()) { stopBle(ctx); return; }
        if (bleCallback != null) return;
        try {
            BluetoothManager bm = (BluetoothManager)
                    ctx.getSystemService(Context.BLUETOOTH_SERVICE);
            BluetoothAdapter ba = bm == null ? null : bm.getAdapter();
            if (ba == null || !ba.isEnabled()) return;
            bleScanner = ba.getBluetoothLeScanner();
            if (bleScanner == null) return;
            bleCallback = new ScanCallback() {
                @Override public void onScanResult(int type, ScanResult result) {
                    try {
                        BluetoothDevice d = result.getDevice();
                        String name = d.getName() == null ? "" : d.getName();
                        String mac = d.getAddress() == null ? "" : d.getAddress();
                        String uuids = "";
                        if (result.getScanRecord() != null
                                && result.getScanRecord().getServiceUuids() != null)
                            uuids = result.getScanRecord().getServiceUuids().toString();
                        String hay = (name + " " + mac + " " + uuids)
                                .toLowerCase(Locale.US);
                        long now = System.currentTimeMillis();
                        Long seen = bleSeenAt.get(mac);
                        if (seen != null && now - seen < 30000) return;
                        for (Macro m : macrosWith(ctx, "ble_beacon_seen")) {
                            String want = m.triggerParam.trim().toLowerCase(Locale.US);
                            if (want.isEmpty() || hay.contains(want)) {
                                bleSeenAt.put(mac, now);
                                fire(ctx, "ble_beacon_seen", name + "|" + mac,
                                        vars("beacon_name", name,
                                                "beacon_mac", mac,
                                                "beacon_rssi",
                                                String.valueOf(result.getRssi())));
                                break;
                            }
                        }
                    } catch (Exception ignored) {}
                }
            };
            ScanSettings settings = new ScanSettings.Builder()
                    .setScanMode(ScanSettings.SCAN_MODE_LOW_POWER).build();
            bleScanner.startScan(null, settings, bleCallback);
        } catch (Exception ignored) { bleCallback = null; }
    }
    private static void stopBle(Context ctx) {
        if (bleScanner != null && bleCallback != null) {
            try { bleScanner.stopScan(bleCallback); } catch (Exception ignored) {}
        }
        bleScanner = null; bleCallback = null;
    }
    private static void refreshMediaSession(Context ctx) {
        List<Macro> macros = macrosWith(ctx, "media_button_pressed");
        if (macros.isEmpty()) {
            if (mediaSession != null) { mediaSession.release(); mediaSession = null; }
            return;
        }
        if (mediaSession != null) return;
        try {
            mediaSession = new MediaSession(ctx, "MDAuto");
            mediaSession.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS
                    | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
            mediaSession.setCallback(new MediaSession.Callback() {
                @Override public boolean onMediaButtonEvent(Intent intent) {
                    KeyEvent ke = intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT);
                    if (ke != null && ke.getAction() == KeyEvent.ACTION_DOWN) {
                        String name = mediaKeyName(ke.getKeyCode());
                        fire(ctx, "media_button_pressed", name,
                                vars("media_button", name));
                    }
                    return true;
                }
                @Override public void onPlay() {
                    fire(ctx, "media_button_pressed", "play", null);
                }
                @Override public void onPause() {
                    fire(ctx, "media_button_pressed", "pause", null);
                }
                @Override public void onSkipToNext() {
                    fire(ctx, "media_button_pressed", "next", null);
                }
                @Override public void onSkipToPrevious() {
                    fire(ctx, "media_button_pressed", "prev", null);
                }
                @Override public void onStop() {
                    fire(ctx, "media_button_pressed", "stop", null);
                }
            }, MAIN);
            mediaSession.setPlaybackState(new PlaybackState.Builder()
                    .setState(PlaybackState.STATE_PAUSED, 0, 0f)
                    .setActions(PlaybackState.ACTION_PLAY
                            | PlaybackState.ACTION_PAUSE
                            | PlaybackState.ACTION_SKIP_TO_NEXT
                            | PlaybackState.ACTION_SKIP_TO_PREVIOUS
                            | PlaybackState.ACTION_STOP)
                    .build());
            mediaSession.setActive(true);
        } catch (Exception ignored) { mediaSession = null; }
    }
    private static String mediaKeyName(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_MEDIA_PLAY: return "play";
            case KeyEvent.KEYCODE_MEDIA_PAUSE: return "pause";
            case KeyEvent.KEYCODE_MEDIA_NEXT: return "next";
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS: return "prev";
            case KeyEvent.KEYCODE_MEDIA_STOP: return "stop";
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: return "play_pause";
            case KeyEvent.KEYCODE_HEADSETHOOK: return "headset";
            default: return "key_" + code;
        }
    }
    private static void refreshSwipeEdges(Context ctx) {
        MAIN.post(() -> {
            for (View v : swipeViews) removeOverlay(ctx, v);
            swipeViews.clear();
            List<Macro> macros = macrosWith(ctx, "swipe_gesture");
            if (macros.isEmpty() || !canOverlay(ctx)) return;
            Set<String> edges = new HashSet<>();
            for (Macro m : macros) {
                String edge = m.triggerParam.trim().toLowerCase(Locale.US);
                edges.add(edge.isEmpty() ? "left" : edge);
            }
            for (String edge : edges) {
                View v = new View(ctx);
                final float[] down = new float[2];
                v.setOnTouchListener((view, e) -> {
                    if (e.getAction() == MotionEvent.ACTION_DOWN) {
                        down[0] = e.getRawX(); down[1] = e.getRawY();
                    } else if (e.getAction() == MotionEvent.ACTION_UP) {
                        float dx = e.getRawX() - down[0];
                        float dy = e.getRawY() - down[1];
                        boolean ok = (edge.equals("left") && dx > 80)
                                || (edge.equals("right") && dx < -80)
                                || (edge.equals("top") && dy > 80)
                                || (edge.equals("bottom") && dy < -80);
                        if (ok) fire(ctx, "swipe_gesture", edge,
                                vars("swipe_edge", edge));
                    }
                    return true;
                });
                int w = edge.equals("left") || edge.equals("right") ? 36
                        : WindowManager.LayoutParams.MATCH_PARENT;
                int h = edge.equals("top") || edge.equals("bottom") ? 36
                        : WindowManager.LayoutParams.MATCH_PARENT;
                WindowManager.LayoutParams lp = overlayParams(w, h, true);
                lp.gravity = edge.equals("left") ? Gravity.START
                        : edge.equals("right") ? Gravity.END
                        : edge.equals("top") ? Gravity.TOP : Gravity.BOTTOM;
                addOverlay(ctx, v, lp);
                swipeViews.add(v);
            }
        });
    }
    private static void refreshSettingObservers(Context ctx) {
        for (ContentObserver o : settingObservers)
            try { ctx.getContentResolver().unregisterContentObserver(o); }
            catch (Exception ignored) {}
        settingObservers.clear();
        for (Macro m : macrosWith(ctx, "system_setting_changed")) {
            String spec = m.triggerParam.trim();
            String[] parts = spec.split(":", 2);
            if (parts.length < 2) continue;
            Uri uri;
            try {
                if (parts[0].equals("secure"))
                    uri = Settings.Secure.getUriFor(parts[1].trim());
                else if (parts[0].equals("global"))
                    uri = Settings.Global.getUriFor(parts[1].trim());
                else
                    uri = Settings.System.getUriFor(parts[1].trim());
            } catch (Exception e) { continue; }
            ContentObserver observer = new ContentObserver(MAIN) {
                @Override public void onChange(boolean self) {
                    String value = getSetting(ctx, parts[0].trim(), parts[1].trim());
                    fire(ctx, "system_setting_changed", spec + "=" + value,
                            vars("setting_key", spec, "setting_value", value));
                }
            };
            try {
                ctx.getContentResolver().registerContentObserver(uri, false, observer);
                settingObservers.add(observer);
            } catch (Exception ignored) {}
        }
    }
    private static void refreshDataSms(Context ctx) {
        for (BroadcastReceiver r : dataSmsReceivers)
            try { ctx.unregisterReceiver(r); } catch (Exception ignored) {}
        dataSmsReceivers.clear();
        Set<String> ports = new HashSet<>();
        for (Macro m : macrosWith(ctx, "data_sms_received"))
            if (!m.triggerParam.trim().isEmpty()) ports.add(m.triggerParam.trim());
        for (String port : ports) {
            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent intent) {
                    try {
                        SmsMessage[] msgs = android.provider.Telephony.Sms.Intents
                                .getMessagesFromIntent(intent);
                        if (msgs == null || msgs.length == 0) return;
                        String sender = msgs[0].getOriginatingAddress();
                        StringBuilder body = new StringBuilder();
                        for (SmsMessage msg : msgs) {
                            byte[] data = msg.getUserData();
                            if (data != null)
                                body.append(new String(data, StandardCharsets.UTF_8));
                            else if (msg.getMessageBody() != null)
                                body.append(msg.getMessageBody());
                        }
                        fire(c, "data_sms_received",
                                (sender == null ? "" : sender) + "|" + body,
                                vars("sms_sender", sender == null ? "" : sender,
                                        "sms_body", body.toString(),
                                        "sms_port", port));
                    } catch (Exception ignored) {}
                }
            };
            IntentFilter f = new IntentFilter(
                    "android.provider.Telephony.DATA_SMS_RECEIVED");
            f.addDataScheme("sms");
            try {
                f.addDataAuthority("*", port);
                ctx.registerReceiver(receiver, f);
                dataSmsReceivers.add(receiver);
            } catch (Exception ignored) {}
        }
    }
    private static void refreshSensors(Context ctx) {
        SensorManager sm = (SensorManager)
                ctx.getSystemService(Context.SENSOR_SERVICE);
        if (sm == null) return;
        Set<String> needed = neededTriggers(ctx);
        boolean wantAccel = needed.contains("activity_recognition_changed")
                || needed.contains("sleep_detected");
        if (wantAccel && accelListener == null) {
            Sensor accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if (accel != null) {
                accelListener = new SensorEventListener() {
                    @Override public void onSensorChanged(SensorEvent e) {
                        float mag = (float) Math.sqrt(e.values[0] * e.values[0]
                                + e.values[1] * e.values[1]
                                + e.values[2] * e.values[2]);
                        double delta = Math.abs(mag - lastAccelMag);
                        lastAccelMag = mag;
                        accelVariance = accelVariance * 0.92 + delta * 0.08;
                    }
                    @Override public void onAccuracyChanged(Sensor s, int a) {}
                };
                sm.registerListener(accelListener, accel,
                        SensorManager.SENSOR_DELAY_NORMAL);
            }
        } else if (!wantAccel && accelListener != null) {
            sm.unregisterListener(accelListener);
            accelListener = null;
        }
        boolean wantFold = needed.contains("fold_angle_changed");
        if (wantFold && foldListener == null) {
            Sensor hinge = sm.getDefaultSensor(36);
            if (hinge != null) {
                foldListener = new SensorEventListener() {
                    private float lastFired = -1;
                    @Override public void onSensorChanged(SensorEvent e) {
                        lastFoldAngle = e.values[0];
                        if (lastFired < 0
                                || Math.abs(e.values[0] - lastFired) >= 5) {
                            lastFired = e.values[0];
                            fire(ctx, "fold_angle_changed",
                                    String.valueOf(Math.round(e.values[0])),
                                    vars("fold_angle",
                                            String.valueOf(Math.round(e.values[0]))));
                        }
                    }
                    @Override public void onAccuracyChanged(Sensor s, int a) {}
                };
                sm.registerListener(foldListener, hinge,
                        SensorManager.SENSOR_DELAY_NORMAL);
            }
        } else if (!wantFold && foldListener != null) {
            sm.unregisterListener(foldListener);
            foldListener = null;
        }
    }

    /** Called every ~5s from MonitorService's poll loop. */
    static void poll(Context ctx) {
        lastCtx = ctx.getApplicationContext();
        try {
            Set<String> needed = neededTriggers(ctx);
            pollMacroEnabled(ctx, needed);
            if (needed.contains("notification_removed")
                    || needed.contains("email_received"))
                pollNotifications(ctx, needed);
            if (needed.contains("music_playing_changed")
                    || needed.contains("media_track_changed"))
                pollMedia(ctx);
            checkTransport(ctx);
            pollWifiScan(ctx, needed);
            Boolean hotspot = hotspotOn(ctx);
            if (hotspotWas == null) hotspotWas = hotspot;
            else if (!hotspotWas.equals(hotspot)) {
                hotspotWas = hotspot;
                fire(ctx, "hotspot_changed", hotspot ? "on" : "off", null);
            }
            Boolean usbT = usbTethering(ctx);
            if (usbTetherWas == null) usbTetherWas = usbT;
            else if (!usbTetherWas.equals(usbT)) {
                usbTetherWas = usbT;
                fire(ctx, "usb_tethering_changed", usbT ? "on" : "off", null);
            }
            Boolean sync = ContentResolver.getMasterSyncAutomatically();
            if (autoSyncWas == null) autoSyncWas = sync;
            else if (!autoSyncWas.equals(sync)) {
                autoSyncWas = sync;
                fire(ctx, "auto_sync_changed", sync ? "on" : "off", null);
            }
            Boolean work = workProfileOn(ctx);
            if (workProfileWas == null) workProfileWas = work;
            else if (!workProfileWas.equals(work)) {
                workProfileWas = work;
                fire(ctx, "work_profile_changed", work ? "on" : "off", null);
            }
            Boolean car = carMode(ctx);
            if (carWas == null) carWas = car;
            else if (!carWas.equals(car)) {
                carWas = car;
                fire(ctx, "android_auto_changed", car ? "on" : "off", null);
            }
            String a11y = getSetting(ctx, "secure",
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (a11yWas == null) a11yWas = a11y;
            else if (!a11yWas.equals(a11y)) {
                a11yWas = a11y;
                fire(ctx, "accessibility_state_changed", a11y,
                        vars("accessibility_services", a11y));
            }
            if (needed.contains("cell_tower_changed")
                    && nowCellDue(ctx)) {
                String cell = cellId(ctx);
                if (cellWas == null) cellWas = cell;
                else if (!cell.isEmpty() && !cell.equals(cellWas)) {
                    cellWas = cell;
                    fire(ctx, "cell_tower_changed", cell,
                            vars("cell_id", cell));
                }
            }
            if (needed.contains("screen_content")
                    && due(lastScreenContentPoll,
                            V12Settings.screenContentSeconds(ctx) * 1000L)
                    && WatcherAccessibilityService.get() == null
                    && !(V12Settings.bool(ctx,
                            "v12_dont_read_screen_fg", false)
                            && ctx.getPackageName().equals(
                                    V4.foregroundApp(ctx)))) {
                lastScreenContentPoll = System.currentTimeMillis();
                MDAutoAccessibilityService s = MDAutoAccessibilityService.get();
                if (s != null) {
                    String text = s.readScreenText();
                    for (Macro m : macrosWith(ctx, "screen_content")) {
                        String want = m.triggerParam.trim().toLowerCase(Locale.US);
                        boolean present = !want.isEmpty() && text
                                .toLowerCase(Locale.US).contains(want);
                        String key = "screen_content_" + m.id;
                        boolean was = prefs(ctx).getBoolean(key, false);
                        if (present && !was)
                            fire(ctx, "screen_content", text,
                                    vars("screen_text", trunc(text, 1000)));
                        prefs(ctx).edit().putBoolean(key, present).apply();
                    }
                }
            }
            long now = System.currentTimeMillis();
            if (now - lastShizukuPoll > 15000) {
                lastShizukuPoll = now;
                if (needed.contains("shizuku_changed")) {
                    Boolean running = shizukuRunning(ctx);
                    if (shizukuWas == null) shizukuWas = running;
                    else if (!shizukuWas.equals(running)) {
                        shizukuWas = running;
                        fire(ctx, "shizuku_changed",
                                running ? "running" : "stopped", null);
                    }
                }
            }
            if (now - lastHaPoll > 30000) {
                lastHaPoll = now;
                pollHomeAssistant(ctx);
            }
            if (due(lastWeatherPoll,
                    V12Settings.weatherPollMinutes(ctx) * 60000L)) {
                lastWeatherPoll = now;
                pollWeather(ctx);
            }
            if (due(lastDataPoll,
                    V12Settings.dataUsedPollMinutes(ctx) * 60000L)) {
                lastDataPoll = now;
                pollDataUsage(ctx);
            }
            // v13: alarm flags schedule a wake-up so cell/data
            // polling also runs while the device sleeps.
            if (V12Settings.cellUseAlarm(ctx)
                    || V12Settings.dataUsedUseAlarm(ctx))
                schedulePollWake(ctx);
            if (now - lastCalendarPoll > 60000) {
                lastCalendarPoll = now;
                if (needed.contains("calendar_event_ended"))
                    pollCalendarEnded(ctx);
            }
            if (due(lastActivityPoll,
                    V12Settings.activityRecognitionSeconds(ctx) * 1000L)) {
                lastActivityPoll = now;
                pollActivitySleep(ctx, needed);
            }
        } catch (Exception ignored) {}
    }

    private static long lastPollWakeScheduled;
    private static void schedulePollWake(Context ctx) {
        try {
            long now = System.currentTimeMillis();
            if (now - lastPollWakeScheduled < 60000) return;
            lastPollWakeScheduled = now;
            long interval = Long.MAX_VALUE;
            if (V12Settings.cellUseAlarm(ctx))
                interval = Math.min(interval,
                        Math.max(5, V12Settings.cellTowerSeconds(ctx))
                                * 1000L);
            if (V12Settings.dataUsedUseAlarm(ctx))
                interval = Math.min(interval,
                        Math.max(1, V12Settings
                                .dataUsedPollMinutes(ctx)) * 60000L);
            if (interval == Long.MAX_VALUE) return;
            android.app.AlarmManager am =
                    (android.app.AlarmManager) ctx.getSystemService(
                            Context.ALARM_SERVICE);
            if (am == null) return;
            android.content.Intent intent = new android.content.Intent(
                    ctx, MonitorService.class);
            android.app.PendingIntent pi =
                    android.app.PendingIntent.getService(ctx, 9137,
                            intent,
                            android.app.PendingIntent.FLAG_UPDATE_CURRENT
                                    | android.app.PendingIntent
                                            .FLAG_IMMUTABLE);
            am.setAndAllowWhileIdle(
                    android.app.AlarmManager.RTC_WAKEUP,
                    now + interval, pi);
        } catch (Exception ignored) {}
    }

    private static long lastWifiScanPoll;
    private static String wifiScanWas;
    /** v13: Wi-Fi scan polling at the configured rate; publishes the
     *  visible SSIDs to {wifi_networks} and fires wifi_on with the
     *  strongest SSID when the visible set changes. Only runs when a
     *  macro listens for wifi_on/off. */
    private static void pollWifiScan(Context ctx, Set<String> needed) {
        try {
            if (!needed.contains("wifi_on")
                    && !needed.contains("wifi_off")) return;
            if (!due(lastWifiScanPoll,
                    Math.max(2, V12Settings.wifiScanSeconds(ctx))
                            * 1000L)) return;
            lastWifiScanPoll = System.currentTimeMillis();
            android.net.wifi.WifiManager wm =
                    (android.net.wifi.WifiManager)
                    ctx.getApplicationContext().getSystemService(
                            Context.WIFI_SERVICE);
            if (wm == null || !wm.isWifiEnabled()) return;
            try { wm.startScan(); } catch (Exception ignored) {}
            java.util.TreeSet<String> ssids = new java.util.TreeSet<>();
            String strongest = "";
            int best = Integer.MIN_VALUE;
            try {
                for (android.net.wifi.ScanResult r
                        : wm.getScanResults()) {
                    if (r.SSID == null || r.SSID.isEmpty()) continue;
                    ssids.add(r.SSID);
                    if (r.level > best) { best = r.level; strongest = r.SSID; }
                }
            } catch (Exception ignored) { return; }
            String joined = String.join(",", ssids);
            Vars.set(ctx, "wifi_networks", joined);
            if (wifiScanWas == null) { wifiScanWas = joined; return; }
            if (!joined.equals(wifiScanWas)) {
                wifiScanWas = joined;
                if (!strongest.isEmpty())
                    fire(ctx, "wifi_on", strongest,
                            vars("wifi_ssid", strongest,
                                    "wifi_networks", joined));
            }
        } catch (Exception ignored) {}
    }

    private static void pollMacroEnabled(Context ctx, Set<String> needed) {
        Map<String,Boolean> current = new HashMap<>();
        Map<String,String> names = new HashMap<>();
        for (Macro m : Store.load(ctx)) {
            current.put(m.id, m.enabled);
            names.put(m.id, m.name);
        }
        if (macroEnabledWas != null && needed.contains("macro_enabled_changed")) {
            for (Map.Entry<String,Boolean> e : current.entrySet()) {
                Boolean was = macroEnabledWas.get(e.getKey());
                if (was != null && !was.equals(e.getValue())) {
                    String name = names.get(e.getKey());
                    fire(ctx, "macro_enabled_changed",
                            name + "|" + (e.getValue() ? "enabled" : "disabled"),
                            vars("macro_name_changed", name,
                                    "macro_state",
                                    e.getValue() ? "enabled" : "disabled"));
                }
            }
        }
        macroEnabledWas = current;
    }

    private static final String[] MAIL_PACKAGES = {
            "com.google.android.gm", "com.microsoft.office.outlook",
            "com.yahoo.mobile.client.android.mail", "org.thunderbird.android",
            "com.fsck.k9", "com.samsung.android.email.provider",
            "com.android.email", "ch.protonmail.android",
            "ru.yandex.mail", "com.my.mail"};
    private static void pollNotifications(Context ctx, Set<String> needed) {
        MDAutoNotificationListener listener = MDAutoNotificationListener.get();
        if (listener == null) return;
        Set<String> keys = new HashSet<>();
        Map<String,String> descriptions = new HashMap<>();
        try {
            for (StatusBarNotification sbn : listener.getActiveNotifications()) {
                if (sbn.getPackageName().equals(ctx.getPackageName())) continue;
                Notification n = sbn.getNotification();
                Bundle ex = n == null ? null : n.extras;
                String title = ex == null ? ""
                        : str(ex.getCharSequence(Notification.EXTRA_TITLE));
                String text = ex == null ? ""
                        : str(ex.getCharSequence(Notification.EXTRA_TEXT));
                keys.add(sbn.getKey());
                descriptions.put(sbn.getKey(),
                        sbn.getPackageName() + "|" + title + " " + text);
            }
        } catch (Exception e) { return; }
        if (notifKeysWas != null) {
            if (needed.contains("notification_removed"))
                for (String key : notifKeysWas)
                    if (!keys.contains(key)) {
                        String desc = prefs(ctx).getString("notif_" + key.hashCode(), key);
                        fire(ctx, "notification_removed", desc,
                                vars("notification_package",
                                        desc.split("\\|")[0]));
                    }
            if (needed.contains("email_received"))
                for (String key : keys)
                    if (!notifKeysWas.contains(key)) {
                        String desc = descriptions.get(key);
                        String pkg = desc.split("\\|")[0];
                        boolean mail = false;
                        for (String mp : MAIL_PACKAGES)
                            if (mp.equals(pkg)) mail = true;
                        if (mail)
                            fire(ctx, "email_received", desc,
                                    vars("email_package", pkg,
                                            "email_text", desc));
                    }
        }
        SharedPreferences.Editor editor = prefs(ctx).edit();
        for (Map.Entry<String,String> e : descriptions.entrySet())
            editor.putString("notif_" + e.getKey().hashCode(), e.getValue());
        editor.apply();
        notifKeysWas = keys;
    }

    private static void pollMedia(Context ctx) {
        boolean playing = false;
        String track = "";
        try {
            MediaSessionManager msm = (MediaSessionManager)
                    ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            List<MediaController> controllers = msm.getActiveSessions(
                    new ComponentName(ctx, MDAutoNotificationListener.class));
            for (MediaController c : controllers) {
                PlaybackState state = c.getPlaybackState();
                if (state != null
                        && state.getState() == PlaybackState.STATE_PLAYING)
                    playing = true;
                MediaMetadata md = c.getMetadata();
                if (md != null) {
                    String title = md.getString(MediaMetadata.METADATA_KEY_TITLE);
                    String artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST);
                    if (title != null)
                        track = title + (artist == null ? "" : " - " + artist);
                }
            }
        } catch (Exception e) {
            AudioManager am = (AudioManager)
                    ctx.getSystemService(Context.AUDIO_SERVICE);
            playing = am != null && am.isMusicActive();
        }
        if (musicWas == null) musicWas = playing;
        else if (musicWas != playing) {
            musicWas = playing;
            fire(ctx, "music_playing_changed", playing ? "playing" : "paused",
                    vars("music_playing", String.valueOf(playing),
                            "media_track", track));
        }
        if (!track.isEmpty()) {
            if (trackWas == null) trackWas = track;
            else if (!track.equals(trackWas)) {
                trackWas = track;
                fire(ctx, "media_track_changed", track,
                        vars("media_track", track));
            }
        }
    }

    private static void pollHomeAssistant(Context ctx) {
        for (Macro m : macrosWith(ctx, "home_assistant_state_changed")) {
            String[] parts = m.triggerParam.trim().split("\\|", 4);
            if (parts.length < 3) continue;
            String entity = parts[1].trim();
            new Thread(() -> {
                String state = haState(parts[0].trim(), entity, parts[2].trim());
                if (state == null) return;
                String was = haWas.get(entity);
                haWas.put(entity, state);
                if (was != null && !was.equals(state))
                    fire(ctx, "home_assistant_state_changed",
                            entity + "|" + state,
                            vars("ha_entity", entity, "ha_state", state,
                                    "ha_previous", was));
            }).start();
        }
    }
    private static void pollWeather(Context ctx) {
        // v13: manual weather location overrides the trigger param.
        String manual = "manual".equals(V12Settings.str(ctx,
                "v12_weather_location_mode", "auto"))
                ? V12Settings.str(ctx, "v12_weather_location", "")
                        .trim() : "";
        for (Macro m : macrosWith(ctx, "weather_changed")) {
            String[] parts = V12Config.stripExtras(m.triggerParam)
                    .trim().split("\\|", 2);
            if (parts.length < 2 && manual.isEmpty()) continue;
            final String latLon = !manual.isEmpty() ? manual
                    : parts[0].trim();
            new Thread(() -> {
                String cond = weatherCondition(latLon, false);
                if (cond == null) return;
                String was = weatherWas.get(latLon);
                weatherWas.put(latLon, cond);
                if (was == null || !was.equals(cond))
                    fire(ctx, "weather_changed", cond,
                            vars("weather_condition", cond));
            }).start();
        }
    }
    private static void pollDataUsage(Context ctx) {
        List<Macro> macros = macrosWith(ctx, "data_usage_threshold");
        if (macros.isEmpty()) return;
        double mbToday = dataUsedBytes(ctx, 1) / 1048576.0;
        String today = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US)
                .format(new java.util.Date());
        for (Macro m : macros) {
            double threshold = parseDouble(m.triggerParam, -1);
            if (threshold < 0 || mbToday < threshold) continue;
            String key = "data_usage_" + m.id;
            if (today.equals(prefs(ctx).getString(key, ""))) continue;
            prefs(ctx).edit().putString(key, today).apply();
            fire(ctx, "data_usage_threshold", String.valueOf(Math.round(mbToday)),
                    vars("data_used_mb", String.valueOf(Math.round(mbToday))));
        }
    }
    private static void pollCalendarEnded(Context ctx) {
        if (!hasPerm(ctx, "android.permission.READ_CALENDAR")) return;
        long now = System.currentTimeMillis();
        try (android.database.Cursor cur = ctx.getContentResolver().query(
                android.provider.CalendarContract.Events.CONTENT_URI,
                new String[]{"_id", "title", "dtend"},
                "dtend BETWEEN ? AND ?",
                new String[]{String.valueOf(now - 180000),
                        String.valueOf(now)},
                "dtend DESC")) {
            if (cur == null) return;
            while (cur.moveToNext()) {
                String id = cur.getString(0) + "@" + cur.getLong(2);
                if (calendarEndedFired.contains(id)) continue;
                calendarEndedFired.add(id);
                String title = cur.getString(1);
                fire(ctx, "calendar_event_ended", title == null ? "" : title,
                        vars("calendar_title", title == null ? "" : title));
            }
        } catch (Exception ignored) {}
    }
    private static void pollActivitySleep(Context ctx, Set<String> needed) {
        if (!needed.contains("activity_recognition_changed")
                && !needed.contains("sleep_detected")) return;
        // Accelerometer variance heuristic: still / walking / driving.
        String state = accelVariance < 0.04 ? "still"
                : accelVariance < 0.9 ? "walking" : "driving";
        activityState = state;
        if (!state.equals(activityWas)) {
            activityWas = state;
            if (needed.contains("activity_recognition_changed"))
                fire(ctx, "activity_recognition_changed", state,
                        vars("activity", state));
        }
        long now = System.currentTimeMillis();
        if (state.equals("still")) {
            if (stillSince == 0) stillSince = now;
        } else stillSince = 0;
        if (needed.contains("sleep_detected") && !sleepFired
                && stillSince > 0 && screenOffSince > 0) {
            long stillMin = (now - Math.max(stillSince, screenOffSince)) / 60000;
            for (Macro m : macrosWith(ctx, "sleep_detected")) {
                long want = parseLong(m.triggerParam, 60);
                if (stillMin >= want) {
                    sleepFired = true;
                    fire(ctx, "sleep_detected", String.valueOf(stillMin),
                            vars("sleep_still_minutes",
                                    String.valueOf(stillMin)));
                    break;
                }
            }
        }
    }

    // ================= Nested components =================
    /** Second accessibility service, for event watching (toast, clicks,
     *  screen content, keyboard, volume keys) and gestures. The main
     *  MDAuto service keeps doing UI actions; user enables this one too
     *  for the v5 special-access triggers. Original MDAuto code. */
    public static class WatcherAccessibilityService extends AccessibilityService {
        private static volatile WatcherAccessibilityService instance;
        public static WatcherAccessibilityService get() { return instance; }
        private long lastContentCheck;
        private final Map<String,Boolean> contentPresent = new HashMap<>();
        private long volumeDownAt, volumeUpAt;
        private boolean volumeLongFired;

        @Override protected void onServiceConnected() { instance = this; }
        @Override public boolean onUnbind(Intent intent) {
            if (instance == this) instance = null;
            return super.onUnbind(intent);
        }
        @Override public void onDestroy() {
            if (instance == this) instance = null;
            super.onDestroy();
        }
        @Override public void onInterrupt() {}

        @Override public void onAccessibilityEvent(AccessibilityEvent event) {
            try {
                int type = event.getEventType();
                String pkg = event.getPackageName() == null ? ""
                        : event.getPackageName().toString();
                String className = event.getClassName() == null ? ""
                        : event.getClassName().toString();
                String text = eventText(event);
                if (type == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED
                        && className.contains("Toast")) {
                    fire(this, "toast_shown", pkg + "|" + text,
                            vars("toast_package", pkg, "toast_text", text));
                } else if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                    if (!pkg.equals(getPackageName()) && className.contains(".")) {
                        fire(this, "activity_launched", pkg + "|" + className,
                                vars("activity_package", pkg,
                                        "activity_class", className));
                    }
                    checkKeyboard();
                    checkScreenContent();
                } else if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
                    checkScreenContent();
                } else if (type == AccessibilityEvent.TYPE_VIEW_CLICKED) {
                    if (!pkg.equals(getPackageName())) {
                        fire(this, "ui_clicked", pkg + "|" + text,
                                vars("ui_package", pkg, "ui_text", text,
                                        "ui_class", className));
                        if (pkg.equals("com.android.systemui")
                                && !text.isEmpty())
                            fire(this, "notification_button_pressed", text,
                                    vars("notification_button", text));
                    }
                }
            } catch (Exception ignored) {}
        }
        private String eventText(AccessibilityEvent event) {
            StringBuilder sb = new StringBuilder();
            if (event.getText() != null)
                for (CharSequence t : event.getText())
                    if (t != null && t.length() > 0) {
                        if (sb.length() > 0) sb.append(' ');
                        sb.append(t);
                    }
            if (sb.length() == 0 && event.getContentDescription() != null)
                sb.append(event.getContentDescription());
            return sb.toString();
        }
        boolean keyboardShowing() {
            try {
                for (AccessibilityWindowInfo w : getWindows())
                    if (w.getType() == AccessibilityWindowInfo.TYPE_INPUT_METHOD)
                        return true;
            } catch (Exception ignored) {}
            return false;
        }
        private void checkKeyboard() {
            boolean showing = keyboardShowing();
            if (showing != keyboardShowing) {
                keyboardShowing = showing;
                fire(this, "keyboard_changed", showing ? "opened" : "closed", null);
            }
        }
        private void checkScreenContent() {
            long now = System.currentTimeMillis();
            if (now - lastContentCheck < 1500) return;
            List<Macro> macros = macrosWith(this, "screen_content");
            if (macros.isEmpty()) return;
            lastContentCheck = now;
            String text = readScreenText();
            String lower = text.toLowerCase(Locale.US);
            for (Macro m : macros) {
                String want = m.triggerParam.trim().toLowerCase(Locale.US);
                boolean present = !want.isEmpty() && lower.contains(want);
                Boolean was = contentPresent.get(m.id);
                contentPresent.put(m.id, present);
                if (present && !Boolean.TRUE.equals(was))
                    fire(this, "screen_content", text,
                            vars("screen_text", trunc(text, 1000)));
            }
        }
        String readScreenText() {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) return "";
            StringBuilder sb = new StringBuilder();
            collectText(root, sb);
            return sb.toString().trim();
        }
        private void collectText(AccessibilityNodeInfo node, StringBuilder sb) {
            if (node == null) return;
            CharSequence t = node.getText();
            if (t != null && t.length() > 0) sb.append(t).append('\n');
            CharSequence cd = node.getContentDescription();
            if (cd != null && cd.length() > 0
                    && (t == null || !cd.toString().equals(t.toString())))
                sb.append(cd).append('\n');
            for (int i = 0; i < node.getChildCount(); i++)
                collectText(node.getChild(i), sb);
        }
        @Override protected boolean onKeyEvent(KeyEvent event) {
            int code = event.getKeyCode();
            if (code != KeyEvent.KEYCODE_VOLUME_UP
                    && code != KeyEvent.KEYCODE_VOLUME_DOWN)
                return false;
            String dir = code == KeyEvent.KEYCODE_VOLUME_UP ? "up" : "down";
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                if (event.getRepeatCount() == 0) {
                    if (dir.equals("up")) volumeUpAt = System.currentTimeMillis();
                    else volumeDownAt = System.currentTimeMillis();
                    volumeLongFired = false;
                    fire(this, "volume_button_pressed", dir,
                            vars("volume_button", dir));
                } else {
                    long downAt = dir.equals("up") ? volumeUpAt : volumeDownAt;
                    if (!volumeLongFired && downAt > 0
                            && System.currentTimeMillis() - downAt >= 600) {
                        volumeLongFired = true;
                        fire(this, "volume_long_press", dir,
                                vars("volume_button", dir));
                    }
                }
            }
            return false; // never consume: volume still changes
        }
        public String global(String name) {
            int action;
            switch (name) {
                case "back": action = GLOBAL_ACTION_BACK; break;
                case "home": action = GLOBAL_ACTION_HOME; break;
                case "recents": action = GLOBAL_ACTION_RECENTS; break;
                case "notifications": action = GLOBAL_ACTION_NOTIFICATIONS; break;
                case "quicksettings": action = GLOBAL_ACTION_QUICK_SETTINGS; break;
                case "split": action = GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN; break;
                default: return "Unknown global action: " + name;
            }
            return performGlobalAction(action)
                    ? "Global action done: " + name
                    : "Global action failed: " + name;
        }
        String replaceSelected(String replacement) {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) return "No active window";
            AccessibilityNodeInfo node = root.findFocus(
                    AccessibilityNodeInfo.FOCUS_INPUT);
            if (node == null) return "No editable field focused";
            CharSequence current = node.getText();
            String text = current == null ? "" : current.toString();
            int start = node.getTextSelectionStart();
            int end = node.getTextSelectionEnd();
            String updated;
            if (start >= 0 && end > start && end <= text.length())
                updated = text.substring(0, start) + replacement
                        + text.substring(end);
            else
                updated = text + replacement;
            Bundle args = new Bundle();
            args.putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    updated);
            boolean ok = node.performAction(
                    AccessibilityNodeInfo.ACTION_SET_TEXT, args);
            return ok ? "Selected text replaced"
                    : "Replace failed (field may not be editable)";
        }
        String gesture(String spec, long durationMs) {
            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            String s = spec.trim().toLowerCase(Locale.US);
            Path path = new Path();
            if (s.startsWith("tap:")) {
                float[] xy = parsePoint(s.substring(4), dm);
                if (xy == null) return "Use tap:x,y";
                path.moveTo(xy[0], xy[1]);
                durationMs = Math.min(durationMs, 120);
            } else {
                String[] pts = s.split(",");
                if (pts.length < 4) return "Use x1,y1,x2,y2 or tap:x,y";
                float[] from = parsePoint(pts[0] + "," + pts[1], dm);
                float[] to = parsePoint(pts[2] + "," + pts[3], dm);
                if (from == null || to == null) return "Bad coordinates";
                path.moveTo(from[0], from[1]);
                path.lineTo(to[0], to[1]);
            }
            GestureDescription gesture = new GestureDescription.Builder()
                    .addStroke(new GestureDescription.StrokeDescription(
                            path, 0, Math.max(30, durationMs)))
                    .build();
            final CountDownLatch latch = new CountDownLatch(1);
            final boolean[] ok = {false};
            boolean dispatched = dispatchGesture(gesture,
                    new GestureResultCallback() {
                        @Override public void onCompleted(GestureDescription g) {
                            ok[0] = true; latch.countDown();
                        }
                        @Override public void onCancelled(GestureDescription g) {
                            latch.countDown();
                        }
                    }, MAIN);
            if (!dispatched) return "Gesture dispatch failed";
            try { latch.await(5, TimeUnit.SECONDS); } catch (Exception ignored) {}
            return ok[0] ? "Gesture done: " + spec : "Gesture cancelled: " + spec;
        }
        private float[] parsePoint(String spec, android.util.DisplayMetrics dm) {
            String[] parts = spec.split(",");
            if (parts.length < 2) return null;
            return new float[]{coord(parts[0], dm.widthPixels),
                    coord(parts[1], dm.heightPixels)};
        }
        private float coord(String s, int size) {
            s = s.trim();
            if (s.endsWith("%"))
                return (float) (parseDouble(s.replace("%", ""), 50) / 100.0 * size);
            return (float) parseDouble(s, 0);
        }
        String scroll(String direction) {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) return "No active window";
            AccessibilityNodeInfo scrollable = findScrollable(root);
            if (scrollable == null) return "No scrollable element on screen";
            int action;
            switch (direction.trim().toLowerCase(Locale.US)) {
                case "backward": case "up": case "left":
                    action = AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD; break;
                default:
                    action = AccessibilityNodeInfo.ACTION_SCROLL_FORWARD;
            }
            boolean ok = scrollable.performAction(action);
            return ok ? "Scrolled " + direction : "Scroll failed";
        }
        private AccessibilityNodeInfo findScrollable(AccessibilityNodeInfo node) {
            if (node == null) return null;
            if (node.isScrollable()) return node;
            for (int i = 0; i < node.getChildCount(); i++) {
                AccessibilityNodeInfo r = findScrollable(node.getChild(i));
                if (r != null) return r;
            }
            return null;
        }
        String enterPin(String pin) {
            // Wake the keyguard PIN pad if needed.
            performGlobalAction(GLOBAL_ACTION_HOME);
            try { Thread.sleep(600); } catch (Exception ignored) {}
            for (char digit : pin.toCharArray()) {
                if (!clickText(String.valueOf(digit)))
                    return "PIN digit not found on lock screen: " + digit
                            + " (open the PIN pad first)";
                try { Thread.sleep(250); } catch (Exception ignored) {}
            }
            clickText("OK");
            clickText("Enter");
            return "PIN entered (check whether the device unlocked)";
        }
        private boolean clickText(String text) {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) return false;
            List<AccessibilityNodeInfo> nodes =
                    root.findAccessibilityNodeInfosByText(text);
            if (nodes == null) return false;
            for (AccessibilityNodeInfo node : nodes) {
                AccessibilityNodeInfo n = node;
                while (n != null && !n.isClickable()) n = n.getParent();
                if (n != null && n.performAction(
                        AccessibilityNodeInfo.ACTION_CLICK))
                    return true;
            }
            return false;
        }
        /** API 30+ accessibility screenshot to a PNG file. */
        String screenshotTo(File out) {
            if (Build.VERSION.SDK_INT < 30)
                return "Accessibility screenshot needs Android 11+";
            final CountDownLatch latch = new CountDownLatch(1);
            final String[] result = {"Screenshot failed"};
            takeScreenshot(android.view.Display.DEFAULT_DISPLAY,
                    r -> MAIN.post(r),
                    new TakeScreenshotCallback() {
                        @Override public void onSuccess(ScreenshotResult sr) {
                            try {
                                Bitmap bmp = Bitmap.wrapHardwareBuffer(
                                        sr.getHardwareBuffer(), sr.getColorSpace());
                                if (bmp != null) {
                                    Bitmap copy = bmp.copy(
                                            Bitmap.Config.ARGB_8888, false);
                                    try (FileOutputStream fos =
                                                 new FileOutputStream(out)) {
                                        copy.compress(Bitmap.CompressFormat.PNG,
                                                100, fos);
                                    }
                                    result[0] = "OK";
                                }
                            } catch (Exception e) {
                                result[0] = "Screenshot save failed: "
                                        + e.getMessage();
                            }
                            latch.countDown();
                        }
                        @Override public void onFailure(int errorCode) {
                            result[0] = "Screenshot failed (error " + errorCode
                                    + "; secure windows cannot be captured)";
                            latch.countDown();
                        }
                    });
            try { latch.await(10, TimeUnit.SECONDS); } catch (Exception ignored) {}
            return result[0];
        }
    }

    /** Device-admin watcher: failed-unlock trigger + camera disable.
     *  Separate from the existing lock-screen admin so its policies
     *  (watch-login, disable-camera) are explicit. */
    public static class AdminReceiver extends DeviceAdminReceiver {
        @Override public void onPasswordFailed(Context ctx, Intent intent) {
            DevicePolicyManager dpm = (DevicePolicyManager)
                    ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
            int fails = dpm == null ? 1
                    : dpm.getCurrentFailedPasswordAttempts();
            fire(ctx, "failed_unlock", String.valueOf(Math.max(1, fails)),
                    vars("failed_attempts", String.valueOf(Math.max(1, fails))));
        }
        @Override public void onPasswordSucceeded(Context ctx, Intent intent) {}
    }

    /** Receives shared text/files (SEND / SEND_MULTIPLE). */
    public static class ShareActivity extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            Intent i = getIntent();
            String text = i.getStringExtra(Intent.EXTRA_TEXT);
            String subject = i.getStringExtra(Intent.EXTRA_SUBJECT);
            Uri stream = i.getParcelableExtra(Intent.EXTRA_STREAM);
            String sharedText = text == null ? "" : text;
            String sharedUri = stream == null ? "" : stream.toString();
            Vars.set(this, "shared_text", sharedText);
            Vars.set(this, "shared_uri", sharedUri);
            fire(this, "share_received",
                    sharedText + "|" + sharedUri,
                    vars("shared_text", sharedText, "shared_uri", sharedUri,
                            "shared_subject", subject == null ? "" : subject));
            Toast.makeText(this, "MDAuto: shared content received",
                    Toast.LENGTH_SHORT).show();
            finish();
        }
    }
    /** Handles mdauto:// links. */
    public static class LinkActivity extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            Uri data = getIntent().getData();
            String link = data == null ? "" : data.toString();
            Vars.set(this, "opened_link", link);
            Map<String,String> v = vars("opened_link", link);
            if (data != null)
                for (String key : data.getQueryParameterNames())
                    v.put("link_" + key, data.getQueryParameter(key));
            fire(this, "link_opened", link, v);
            finish();
        }
    }
    /** PROCESS_TEXT menu item: fires trigger, returns text unchanged. */
    public static class ProcessTextActivity extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            CharSequence text = getIntent().getCharSequenceExtra(
                    Intent.EXTRA_PROCESS_TEXT);
            String value = text == null ? "" : text.toString();
            Vars.set(this, "process_text", value);
            fire(this, "process_text_received", value,
                    vars("process_text", value));
            Intent result = new Intent();
            result.putExtra(Intent.EXTRA_PROCESS_TEXT, value);
            setResult(RESULT_OK, result);
            finish();
        }
    }
    /** ACTION_ASSIST entry point (offered as assistant on some devices). */
    public static class AssistActivity extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            fire(this, "assistant_activated", "", null);
            Toast.makeText(this, "MDAuto assistant", Toast.LENGTH_SHORT).show();
            finish();
        }
    }
    /** Delegates scanning to an installed barcode app (ZXing protocol). */
    public static class QrActivity extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            Intent i = new Intent("com.google.zxing.client.android.SCAN");
            i.putExtra("SCAN_MODE", "QR_CODE_MODE,PRODUCT_MODE");
            try {
                startActivityForResult(i, 77);
            } catch (Exception e) {
                qrResult = null;
                if (qrLatch != null) qrLatch.countDown();
                finish();
            }
        }
        @Override protected void onActivityResult(int request, int result,
                                                  Intent data) {
            if (request == 77) {
                qrResult = (result == RESULT_OK && data != null)
                        ? data.getStringExtra("SCAN_RESULT") : null;
                if (qrLatch != null) qrLatch.countDown();
            }
            finish();
        }
    }
    /** Fullscreen immersive surface for the immersive_mode action. */
    public static class ImmersiveActivity extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            TextView tv = new TextView(this);
            tv.setBackgroundColor(Color.BLACK);
            tv.setOnClickListener(v -> finish());
            setContentView(tv);
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
            int seconds = getIntent().getIntExtra("seconds", 30);
            MAIN.postDelayed(this::finish, Math.max(1, seconds) * 1000L);
        }
    }
    /** MDAuto screensaver (Daydream). */
    public static class DreamServiceImpl extends DreamService {
        @Override public void onAttachedToWindow() {
            super.onAttachedToWindow();
            setInteractive(false);
            setFullscreen(true);
            TextView tv = new TextView(this);
            tv.setText("MDAuto");
            tv.setTextColor(Color.DKGRAY);
            tv.setTextSize(32f);
            tv.setGravity(Gravity.CENTER);
            tv.setBackgroundColor(Color.BLACK);
            setContentView(tv);
        }
        @Override public void onDreamingStarted() {
            super.onDreamingStarted();
            fire(this, "daydream_changed", "started", null);
        }
        @Override public void onDreamingStopped() {
            fire(this, "daydream_changed", "stopped", null);
            super.onDreamingStopped();
        }
    }
    /** External run-command intent (token-gated by trigger param). */
    public static class RunCommandReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context ctx, Intent intent) {
            String token = intent.getStringExtra("token");
            String command = intent.getStringExtra("command");
            String macro = intent.getStringExtra("macro");
            Map<String,String> v = vars(
                    "run_command", command == null ? "" : command,
                    "run_macro", macro == null ? "" : macro);
            Bundle extras = intent.getExtras();
            if (extras != null)
                for (String key : extras.keySet()) {
                    Object value = extras.get(key);
                    if (value != null) v.put("cmd_" + key, String.valueOf(value));
                }
            fire(ctx, "run_command_received", token == null ? "" : token, v);
        }
    }
}
