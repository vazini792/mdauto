package com.mdauto;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.WallpaperManager;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.media.MediaPlayer;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Semaphore;

/**
 * MDAuto v9 detail-parity screens and components. Original MDAuto code,
 * text and layout only (Pepsi/Coca-Cola model: same generic patterns,
 * own implementation). See V9-AUDIT-NOTES.md for the parity table.
 *
 * <ul>
 *   <li>A registry of 151 functional preference keys in 12 sections
 *       ({@link #PREFS_TABLE}); every key is read by a real consumer in
 *       this file or by the pre-existing screen/engine that owns it
 *       (the "usedBy" column names the consumer).</li>
 *   <li>Customisable dashboard, swipe-action macro list, categories
 *       manager, scenes library/editor with overlay preview, generic
 *       materials browser (scans drawables/raw/assets by prefix so new
 *       icons/sounds/wallpapers/fonts appear without code changes),
 *       widgets &amp; tiles hub.</li>
 *   <li>QS tile slots 9-14 (17 tiles total with the v7/v3 tiles),
 *       five new widget types (slider/progress/text/clock/image) with
 *       a configure activity, dynamic/pinned shortcut publishing,
 *       scheduled auto-backup and widget-refresh receivers.</li>
 * </ul>
 */
public final class V9Screens {
    private V9Screens() {}

    public static final String UI_PREFS = "mdauto_ui";
    static final Handler UI = new Handler(Looper.getMainLooper());

    // ==================================================================
    // 1. Preference registry: 151 functional keys, 12 sections.
    // Row: {section, key, type, default, choicesOrRange, en, fa, usedBy}
    // type: b=bool c=choice i=int-slider s=string link=open existing UI
    // Storage: mdauto_ui unless prefFile(key) says otherwise; the
    // pre-existing keys keep their original file and consumer.
    // ==================================================================

    public static final String[] SECTIONS = {
            "appearance", "macro_list", "editor", "dashboard", "engine",
            "notifications", "backup", "widgets_tiles", "scenes",
            "terminal", "privacy", "advanced"};

    public static final String[][] SECTION_TITLES = {
            {"Appearance", "ظاهر"}, {"Macro list", "فهرست ماکروها"},
            {"Editor", "ویرایشگر"}, {"Dashboard", "داشبورد"},
            {"Engine", "موتور اجرا"}, {"Notifications", "اعلان‌ها"},
            {"Backup", "پشتیبان‌گیری"}, {"Widgets & tiles", "ویجت و تایل"},
            {"Scenes & overlays", "صحنه و لایه‌ها"},
            {"Terminal", "ترمینال"}, {"Privacy", "حریم خصوصی"},
            {"Advanced", "پیشرفته"}};

    private static final String SWIPE_ACTIONS =
            "none,run,edit,duplicate,delete,toggle,favourite,share";

    public static final String[][] PREFS_TABLE = {
        // ---- appearance (14) ----
        {"appearance","theme_mode","c","dark","light,dark,system","Theme","پوسته","SettingsExtras.palette (whole app)"},
        {"appearance","accent_color","link","accent","","Accent colour","رنگ تأکید","V8 settings appearance"},
        {"appearance","lang","link","language","","Language","زبان","V8 settings language (36 locales)"},
        {"appearance","v8_font","link","font","","Font","قلم","V8 font picker"},
        {"appearance","v8_pick_icon","link","icon","","Default icon","آیکون پیش‌فرض","V8 icon picker (scans ic_*)"},
        {"appearance","v8_pick_wallpaper","link","wallpaper","","Wallpaper","پس‌زمینه","V8 wallpaper picker (scans wp_*)"},
        {"appearance","v9_ui_density","c","comfortable","compact,comfortable,large","List density","تراکم فهرست","macro list + dashboard padding"},
        {"appearance","v9_ui_corner_radius","i","14","0,28","Card corner radius","گردی گوشه کارت","V9 cards"},
        {"appearance","v9_ui_font_scale","i","100","85,130","Text size %","اندازه متن ٪","V9 screen text"},
        {"appearance","v9_ui_show_icons","b","true","","Show row icons","نمایش آیکون ردیف‌ها","V9 rows"},
        {"appearance","v9_ui_animations","b","true","","Animations","پویانمایی","swipe snap + dashboard fade"},
        {"appearance","v9_ui_haptics","b","true","","Haptic feedback","بازخورد لرزشی","V9 taps and swipes"},
        {"appearance","v9_ui_rtl_force","c","auto","auto,ltr,rtl","Layout direction","جهت چیدمان","V9 screens direction"},
        {"appearance","v9_ui_date_format","c","yyyy-MM-dd HH:mm","yyyy-MM-dd HH:mm,dd/MM/yyyy HH:mm,MM/dd/yyyy hh:mm a,HH:mm","Date format","قالب تاریخ","dashboard + list dates"},
        // ---- macro list (16) ----
        {"macro_list","v9_list_swipe_left","c","delete",SWIPE_ACTIONS,"Swipe left action","عمل کشیدن به چپ","macro list swipe"},
        {"macro_list","v9_list_swipe_right","c","run",SWIPE_ACTIONS,"Swipe right action","عمل کشیدن به راست","macro list swipe"},
        {"macro_list","v9_list_swipe_threshold","i","35","15,70","Swipe threshold %","آستانه کشیدن ٪","macro list swipe"},
        {"macro_list","v9_list_confirm_delete","b","true","","Confirm before delete","تأیید پیش از حذف","list/category/scene delete"},
        {"macro_list","v9_list_confirm_run","b","false","","Confirm before run","تأیید پیش از اجرا","list/dashboard run"},
        {"macro_list","v9_list_sort","c","name","name,recent,enabled,category","Sort order","ترتیب مرتب‌سازی","macro list"},
        {"macro_list","v9_list_show_disabled","b","true","","Show disabled macros","نمایش ماکروهای خاموش","macro list filter"},
        {"macro_list","v9_list_show_category","b","true","","Show category","نمایش دسته","macro list rows"},
        {"macro_list","v9_list_show_last_run","b","true","","Show last run","نمایش آخرین اجرا","macro list rows"},
        {"macro_list","v9_list_show_summary","b","true","","Show trigger summary","نمایش خلاصه تریگر","macro list rows"},
        {"macro_list","v9_list_favourites_first","b","true","","Favourites first","علاقه‌مندی‌ها اول","macro list sort"},
        {"macro_list","v9_list_group_by_category","b","false","","Group by category","گروه‌بندی بر اساس دسته","macro list headers"},
        {"macro_list","v9_list_search_scope","c","all","name,all","Search scope","دامنه جستجو","macro list search"},
        {"macro_list","v9_list_long_press","c","menu","menu,edit,run,favourite","Long-press action","عمل فشار طولانی","macro list rows"},
        {"macro_list","v9_list_multi_select","b","true","","Multi-select mode","حالت چندانتخابی","macro list selection bar"},
        {"macro_list","v9_list_page_size","i","50","10,200","Macros per page","ماکرو در هر صفحه","macro list paging"},
        // ---- editor (14) ----
        {"editor","v9_ed_default_category","s","","","Default category for new macros","دسته پیش‌فرض ماکروی جدید","new macro (dashboard/list)"},
        {"editor","v9_ed_default_trigger","c","manual","manual,time,boot,widget_pressed,tile_tapped","Default trigger","تریگر پیش‌فرض","new macro"},
        {"editor","v9_ed_auto_enable","b","true","","Enable new macros","فعال‌کردن ماکروی جدید","new macro"},
        {"editor","v9_ed_open_after_create","b","true","","Open editor after creating","بازکردن ویرایشگر پس از ساخت","new macro flow"},
        {"editor","v9_ed_name_template","s","Macro {n}","","New macro name template","قالب نام ماکروی جدید","new macro name"},
        {"editor","v9_ed_duplicate_suffix","s"," copy","","Duplicate name suffix","پسوند نام کپی","duplicate action"},
        {"editor","v9_ed_confirm_discard","b","true","","Confirm discarding scene edits","تأیید کنارگذاشتن ویرایش صحنه","scene editor back"},
        {"editor","v9_ed_scene_autosave","b","false","","Auto-save scene edits","ذخیره خودکار صحنه","scene editor"},
        {"editor","v9_ed_category_color_auto","b","true","","Auto colour for new categories","رنگ خودکار دسته جدید","categories manager"},
        {"editor","v9_ed_wrap_text","b","true","","Wrap long text in previews","شکستن متن بلند در پیش‌نمایش","scene preview"},
        {"editor","v9_ed_mono_font","b","false","","Monospace in scene editor","قلم تک‌فاصله در ویرایشگر صحنه","scene editor fields"},
        {"editor","v9_ed_tab_size","i","2","1,8","JSON indent spaces","فاصله تورفتگی JSON","scene/backup export"},
        {"editor","v9_ed_show_ids","b","false","","Show macro ids","نمایش شناسه ماکرو","macro list rows"},
        {"editor","v9_ed_validate_on_save","b","true","","Validate on save","اعتبارسنجی هنگام ذخیره","scene/category save"},
        // ---- dashboard (12) ----
        {"dashboard","v9_dash_show_stats","b","true","","Show stat tiles","نمایش کاشی آمار","dashboard"},
        {"dashboard","v9_dash_show_favourites","b","true","","Show favourites","نمایش علاقه‌مندی‌ها","dashboard + home extras"},
        {"dashboard","v9_dash_show_recent","b","true","","Show recent runs","نمایش اجراهای اخیر","dashboard"},
        {"dashboard","v9_dash_show_categories","b","true","","Show categories","نمایش دسته‌ها","dashboard"},
        {"dashboard","v9_dash_show_quick","b","true","","Show quick actions","نمایش اقدامات سریع","dashboard"},
        {"dashboard","v9_dash_show_battery","b","true","","Show battery tile","نمایش کاشی باتری","dashboard"},
        {"dashboard","v9_dash_show_clock","b","false","","Show clock tile","نمایش کاشی ساعت","dashboard"},
        {"dashboard","v9_dash_columns","i","2","2,4","Quick-action columns","ستون اقدامات سریع","dashboard grid"},
        {"dashboard","v9_dash_recent_count","i","5","1,20","Recent runs shown","تعداد اجراهای اخیر","dashboard"},
        {"dashboard","v9_dash_favourite_count","i","6","1,24","Favourites shown","تعداد علاقه‌مندی‌ها","dashboard + home extras"},
        {"dashboard","v9_dash_greeting","s","","","Custom greeting","خوش‌آمد سفارشی","dashboard header"},
        {"dashboard","v9_dash_refresh_on_open","b","true","","Refresh shortcuts on open","به‌روزرسانی میان‌برها هنگام بازشدن","dashboard open"},
        // ---- engine (16) ----
        {"engine","automation","b","true","","Automation master switch","کلید اصلی خودکارسازی","V5 engine gate + automation tile"},
        {"engine","default_policy","c","stop","stop,continue,retry","Default error policy","سیاست پیش‌فرض خطا","V7Engine error policy"},
        {"engine","profiler_enabled","b","true","","Execution profiler","پروفایلر اجرا","V8Engine profiler"},
        {"engine","breaker_enabled","b","true","","Circuit breaker","قطع‌کننده مدار","V8Engine circuit breaker"},
        {"engine","v9_eng_toast_on_run","b","true","","Toast when a macro runs","پیام هنگام اجرای ماکرو","V9-initiated runs"},
        {"engine","v9_eng_vibrate_on_run","b","false","","Vibrate when a macro runs","لرزش هنگام اجرا","V9-initiated runs"},
        {"engine","v9_eng_sound_on_run","c","none","none,picked","Sound when a macro runs","صدا هنگام اجرا","V9-initiated runs (picked sound)"},
        {"engine","v9_eng_delay_ms","i","0","0,5000","Delay before V9 runs (ms)","تأخیر پیش از اجرا (میلی‌ثانیه)","V9-initiated runs"},
        {"engine","v9_eng_max_parallel","i","3","1,8","Max parallel V9 runs","حداکثر اجرای هم‌زمان","V9 run queue"},
        {"engine","v9_eng_queue_runs","b","true","","Queue runs beyond the limit","صف‌کردن اجراهای اضافه","V9 run queue"},
        {"engine","v9_eng_log_retention","i","200","20,200","Run-log entries kept","تعداد رکوردهای گزارش","log trim on dashboard open"},
        {"engine","v9_eng_log_errors_only","b","false","","Recent list: errors only","فهرست اخیر: فقط خطاها","dashboard recent filter"},
        {"engine","v9_eng_confirm_disable_all","b","true","","Confirm disabling a category","تأیید خاموش‌کردن دسته","categories manager"},
        {"engine","v9_eng_snapshot_vars","b","false","","Snapshot variables before run","تصویر متغیرها پیش از اجرا","V9 runs (v9_last_vars.json)"},
        {"engine","v9_eng_refresh_widgets_after_run","b","true","","Refresh widgets after run","به‌روزرسانی ویجت پس از اجرا","V9 runs"},
        {"engine","v9_eng_publish_shortcuts_after_run","b","false","","Publish shortcuts after run","انتشار میان‌بر پس از اجرا","V9 runs"},
        // ---- notifications (12) ----
        {"notifications","v9_notif_enabled","b","true","","MDAuto v9 notifications","اعلان‌های نسخه ۹","backup/tile/widget notices"},
        {"notifications","v9_notif_importance","c","default","low,default,high","Notification importance","اهمیت اعلان","v9 notification channel"},
        {"notifications","v8_pick_sound","link","sound","","Default sound","صدای پیش‌فرض","V8 sound picker"},
        {"notifications","v9_notif_vibrate","b","false","","Vibrate with notifications","لرزش با اعلان","v9 notifications"},
        {"notifications","heads_up","b","true","","Heads-up notifications","اعلان شناور","V6 macro notifications"},
        {"notifications","v9_notif_on_backup","b","true","","Notify after auto-backup","اعلان پس از پشتیبان خودکار","auto-backup receiver"},
        {"notifications","v9_notif_on_tile","b","false","","Notify on tile tap","اعلان هنگام لمس تایل","tiles 9-14"},
        {"notifications","v9_notif_on_widget","b","false","","Notify on widget tap","اعلان هنگام لمس ویجت","v9 widgets"},
        {"notifications","v9_notif_title_prefix","s","MDAuto","","Notification title prefix","پیشوند عنوان اعلان","v9 notifications"},
        {"notifications","v9_notif_auto_cancel","b","true","","Dismiss notification on tap","حذف اعلان با لمس","v9 notifications"},
        {"notifications","v9_notif_show_macro_name","b","true","","Show macro name in notices","نمایش نام ماکرو در اعلان","tile/widget notices"},
        {"notifications","v9_notif_led_color","c","teal","none,teal,amber,rose,blue","LED colour","رنگ چراغ اعلان","v9 notification channel"},
        // ---- backup (12) ----
        {"backup","v9_backup_auto","b","false","","Automatic backup","پشتیبان‌گیری خودکار","auto-backup alarm"},
        {"backup","v9_backup_interval_h","i","24","1,168","Auto-backup interval (hours)","فاصله پشتیبان خودکار (ساعت)","auto-backup alarm"},
        {"backup","v9_backup_keep","i","7","1,30","Backups kept","تعداد پشتیبان‌های نگه‌داشته","auto-backup rotation"},
        {"backup","v9_backup_include_vars","b","true","","Include variables","شامل متغیرها","v9 backup export"},
        {"backup","v9_backup_include_settings","b","true","","Include settings","شامل تنظیمات","v9 backup export"},
        {"backup","v9_backup_include_scenes","b","true","","Include scenes","شامل صحنه‌ها","v9 backup export"},
        {"backup","v9_backup_include_categories","b","true","","Include category colours","شامل رنگ دسته‌ها","v9 backup export"},
        {"backup","v9_backup_encrypt_default","b","false","","Encrypt exports by default","رمزگذاری پیش‌فرض خروجی","backup export (AES-GCM)"},
        {"backup","v9_backup_name_template","s","mdauto-backup-{date}","","Backup file name template","قالب نام فایل پشتیبان","auto-backup file name"},
        {"backup","v9_backup_on_change","b","false","","Back up after V9 changes","پشتیبان پس از تغییرات نسخه ۹","category/scene/list saves"},
        {"backup","v9_backup_wifi_only","b","false","","Auto-backup on Wi-Fi only","پشتیبان خودکار فقط با وای‌فای","auto-backup receiver"},
        {"backup","v9_backup_format","c","pretty","pretty,compact","Backup JSON format","قالب JSON پشتیبان","v9 backup export"},
        // ---- widgets & tiles (14) ----
        {"widgets_tiles","v9_tile_toast","b","true","","Toast on tile tap","پیام هنگام لمس تایل","tiles 9-14"},
        {"widgets_tiles","v9_tile_vibrate","b","false","","Vibrate on tile tap","لرزش هنگام لمس تایل","tiles 9-14"},
        {"widgets_tiles","v9_tile_confirm","b","false","","Confirm tile runs (open app)","تأیید اجرای تایل (بازکردن برنامه)","tiles 9-14"},
        {"widgets_tiles","v9_tile_label_prefix","s","","","Tile label prefix","پیشوند برچسب تایل","tiles 9-14 labels"},
        {"widgets_tiles","v9_tile_state_sync","b","true","","Mark tile active after run","فعال نشان‌دادن تایل پس از اجرا","tiles 9-14 state"},
        {"widgets_tiles","v9_widget_refresh_min","i","30","5,240","Widget refresh interval (min)","فاصله به‌روزرسانی ویجت (دقیقه)","widget refresh alarm"},
        {"widgets_tiles","v9_widget_text_size","i","100","70,160","Widget text size %","اندازه متن ویجت ٪","v9 widgets"},
        {"widgets_tiles","v9_widget_dark_bg","b","true","","Dark widget background","پس‌زمینه تیره ویجت","v9 widgets"},
        {"widgets_tiles","v9_widget_show_label","b","true","","Show widget labels","نمایش برچسب ویجت","v9 widgets"},
        {"widgets_tiles","v9_widget_tap_action","c","run","run,open,refresh","Widget tap action","عمل لمس ویجت","text/clock/image widgets"},
        {"widgets_tiles","v9_widget_slider_step","i","5","1,50","Default slider step","گام پیش‌فرض لغزنده","slider widget config"},
        {"widgets_tiles","v9_widget_progress_max","i","100","10,1000","Default progress maximum","حداکثر پیش‌فرض پیشرفت","progress widget config"},
        {"widgets_tiles","v9_shortcut_count","i","4","1,8","Dynamic shortcuts published","تعداد میان‌برهای پویا","shortcut publishing"},
        {"widgets_tiles","v9_shortcut_favourites_only","b","true","","Shortcuts from favourites only","میان‌بر فقط از علاقه‌مندی‌ها","shortcut publishing"},
        // ---- scenes (12) ----
        {"scenes","v9_scene_default_var","s","scene_result","","Default result variable","متغیر پیش‌فرض نتیجه","new scenes"},
        {"scenes","v9_scene_dismiss_outside","b","true","","Dismiss scene on outside tap","بستن صحنه با لمس بیرون","scene overlay"},
        {"scenes","v9_scene_dim","i","45","0,90","Background dim %","تیرگی پس‌زمینه ٪","scene overlay"},
        {"scenes","v9_scene_width_pct","i","88","50,100","Scene width %","پهنای صحنه ٪","scene overlay"},
        {"scenes","v9_scene_position","c","center","center,bottom,top","Scene position","جایگاه صحنه","scene overlay"},
        {"scenes","v9_scene_corner","i","18","0,40","Scene corner radius","گردی گوشه صحنه","scene overlay"},
        {"scenes","v9_scene_button_style","c","filled","filled,outline","Scene button style","سبک دکمه صحنه","scene overlay"},
        {"scenes","v9_scene_auto_dismiss_s","i","0","0,120","Auto-dismiss after (s, 0=off)","بستن خودکار پس از (ثانیه)","scene overlay"},
        {"scenes","v9_scene_vibrate_on_tap","b","false","","Vibrate on scene button","لرزش دکمه صحنه","scene overlay"},
        {"scenes","v9_scene_fire_trigger","b","true","","Fire scene_event trigger","فعال‌کردن تریگر صحنه","scene button tap"},
        {"scenes","v9_scene_store_result","b","true","","Store tapped label in variable","ذخیره برچسب لمس‌شده در متغیر","scene button tap"},
        {"scenes","v9_scene_overlay_mode","c","auto","auto,overlay,activity","Scene display mode","حالت نمایش صحنه","scene show"},
        // ---- terminal (10) ----
        {"terminal","v8_terminal_font_sp","i","14","8,32","Terminal font size","اندازه قلم ترمینال","shell-output dialog text size"},
        {"terminal","v8_terminal_scrollback","c","2000","500,2000,5000,10000","Terminal scrollback lines","خطوط اسکرول ترمینال","shell-output lines kept"},
        {"terminal","v8_terminal_bell","b","true","","Terminal bell","زنگ ترمینال","shell-runner completion sound"},
        {"terminal","v8_terminal_vibrate","b","false","","Vibrate on terminal bell","لرزش زنگ ترمینال","shell-runner completion vibrate"},
        {"terminal","v9_term_show_on_dashboard","b","true","","Terminal tile on dashboard","کاشی ترمینال در داشبورد","dashboard quick actions"},
        {"terminal","v9_term_default_command","s","","","Default shell command","فرمان پیش‌فرض پوسته","dashboard shell runner"},
        {"terminal","v9_term_shell","c","bash","bash,sh","Shell for dashboard runner","پوسته اجراکننده داشبورد","dashboard shell runner"},
        {"terminal","v9_term_timeout_s","i","30","5,300","Shell command timeout (s)","مهلت فرمان پوسته (ثانیه)","dashboard shell runner"},
        {"terminal","v9_term_show_output","b","true","","Show command output","نمایش خروجی فرمان","dashboard shell runner"},
        {"terminal","v9_term_copy_output","b","false","","Copy command output","کپی خروجی فرمان","dashboard shell runner"},
        // ---- privacy (10) ----
        {"privacy","v9_priv_confirm_share","b","true","","Confirm before sharing","تأیید پیش از اشتراک‌گذاری","scene/backup share"},
        {"privacy","v9_priv_redact_vars","b","false","","Redact variable values in backups","پنهان‌کردن مقدار متغیرها در پشتیبان","v9 backup export"},
        {"privacy","v9_priv_hide_var_values","b","false","","Hide variable values in pickers","پنهان‌کردن مقدار متغیرها در انتخاب‌گر","widget config picker"},
        {"privacy","v9_priv_confirm_import","b","true","","Confirm scene import","تأیید واردکردن صحنه","scene import"},
        {"privacy","v9_priv_show_permission_badges","b","true","","Permission badges in hub","نشان دسترسی در مرکز ویجت","widgets & tiles hub"},
        {"privacy","v9_priv_clear_clipboard_s","i","0","0,300","Clear clipboard after (s, 0=off)","پاک‌کردن حافظه پس از (ثانیه)","V9 copy actions"},
        {"privacy","v9_priv_mask_phones","b","false","","Mask phone numbers in recent","پنهان‌کردن شماره‌ها در اخیر","dashboard recent"},
        {"privacy","v9_priv_confirm_external","b","true","","Confirm opening system screens","تأیید بازکردن صفحه‌های سیستم","hub/materials links"},
        {"privacy","v9_priv_pin","s","","","PIN for scenes & settings (empty=off)","رمز صحنه و تنظیمات","scene/settings gate"},
        {"privacy","v9_priv_lock_settings","b","false","","Require PIN for all settings","رمز برای همه تنظیمات","settings gate"},
        // ---- advanced (9) ----
        {"advanced","v9_adv_debug_toasts","b","false","","Debug toasts","پیام‌های اشکال‌زدایی","V9 actions"},
        {"advanced","v9_adv_log_verbose","b","false","","Verbose V9 run log","گزارش مفصل اجرا","V9 run log entries"},
        {"advanced","v9_adv_cache_materials","b","true","","Cache materials scan","ذخیره اسکن مواد","materials browser"},
        {"advanced","v9_adv_materials_scan","c","prefixes","prefixes,all","Materials scan scope","دامنه اسکن مواد","materials browser"},
        {"advanced","v9_adv_json_indent","i","2","0,8","Export JSON indent","تورفتگی JSON خروجی","scene export"},
        {"advanced","v9_adv_max_search","i","200","20,1000","Max search results shown","حداکثر نتایج جستجو","materials + list search"},
        {"advanced","v9_adv_alarm_exact","b","false","","Exact alarms for backup/refresh","هشدار دقیق برای پشتیبان/به‌روزرسانی","backup + widget alarms"},
        {"advanced","v9_adv_repair_on_open","b","true","","Validate data on dashboard open","اعتبارسنجی داده هنگام بازشدن داشبورد","dashboard open"},
        {"advanced","v9_adv_fallback_lang","c","en","en,fa","Fallback language for V9 text","زبان جایگزین متن نسخه ۹","V9 screens (non-fa locales)"},
    };

    /** Original pref file for pre-existing keys; mdauto_ui otherwise. */
    static String prefFile(String key) {
        switch (key) {
            case "automation": return "v5";
            case "default_policy": return "v7engine";
            case "profiler_enabled": case "breaker_enabled":
                return "v8engine";
            case "heads_up": return "v6";
            default: return UI_PREFS;
        }
    }

    static SharedPreferences sp(Context ctx, String key) {
        return ctx.getSharedPreferences(prefFile(key), Context.MODE_PRIVATE);
    }

    static String[] prefRow(String key) {
        for (String[] r : PREFS_TABLE) if (r[1].equals(key)) return r;
        return null;
    }

    public static boolean bool(Context ctx, String key) {
        String[] r = prefRow(key);
        boolean def = r != null && "true".equals(r[3]);
        return sp(ctx, key).getBoolean(key, def);
    }

    public static int integer(Context ctx, String key) {
        String[] r = prefRow(key);
        int def = 0;
        try { def = r == null ? 0 : Integer.parseInt(r[3]); }
        catch (Exception ignored) {}
        // scrollback is a choice stored as int by the v8 settings UI
        try { return sp(ctx, key).getInt(key, def); }
        catch (ClassCastException e) {
            try {
                return Integer.parseInt(sp(ctx, key).getString(key, r[3]));
            } catch (Exception e2) { return def; }
        }
    }

    public static String string(Context ctx, String key) {
        String[] r = prefRow(key);
        String def = r == null ? "" : r[3];
        try { return sp(ctx, key).getString(key, def); }
        catch (ClassCastException e) {
            return String.valueOf(sp(ctx, key).getInt(key, 0));
        }
    }

    static void putBool(Context ctx, String key, boolean v) {
        sp(ctx, key).edit().putBoolean(key, v).apply();
        onPrefChanged(ctx, key);
    }

    static void putInt(Context ctx, String key, int v) {
        sp(ctx, key).edit().putInt(key, v).apply();
        onPrefChanged(ctx, key);
    }

    static void putString(Context ctx, String key, String v) {
        sp(ctx, key).edit().putString(key, v).apply();
        onPrefChanged(ctx, key);
    }

    /** Side effects that make a changed key take effect immediately. */
    static void onPrefChanged(Context ctx, String key) {
        switch (key) {
            case "v9_backup_auto": case "v9_backup_interval_h":
            case "v9_adv_alarm_exact":
                scheduleAutoBackup(ctx); scheduleWidgetRefresh(ctx); break;
            case "v9_widget_refresh_min":
                scheduleWidgetRefresh(ctx); break;
            case "v9_widget_text_size": case "v9_widget_dark_bg":
            case "v9_widget_show_label": case "v9_widget_tap_action":
                refreshV9Widgets(ctx); break;
            case "v9_notif_importance": case "v9_notif_led_color":
            case "v9_notif_vibrate":
                resetNotifChannel(ctx); break;
            case "v9_shortcut_count": case "v9_shortcut_favourites_only":
                publishShortcuts(ctx); break;
            case "v9_eng_log_retention":
                trimLog(ctx); break;
            default: break;
        }
    }

    public static int prefCount() { return PREFS_TABLE.length; }

    // ==================================================================
    // 2. Shared helpers: favourites, runs, notices, backup, materials
    // ==================================================================

    static boolean fa(Context ctx) {
        String lang = SettingsExtras.language(ctx);
        if ("fa".equals(lang)) return true;
        // non-fa locales: English unless the fallback pref asks for fa
        return "fa".equals(string(ctx, "v9_adv_fallback_lang"))
                && !"en".equals(lang) && !lang.startsWith("en");
    }

    static String tr(Context ctx, String en, String faText) {
        return fa(ctx) ? faText : en;
    }

    static void debugToast(Context ctx, String msg) {
        if (bool(ctx, "v9_adv_debug_toasts"))
            Toast.makeText(ctx, "v9: " + msg, Toast.LENGTH_SHORT).show();
    }

    static void haptic(View v) {
        if (v != null && bool(v.getContext(), "v9_ui_haptics"))
            v.performHapticFeedback(
                    android.view.HapticFeedbackConstants.KEYBOARD_TAP);
    }

    static void vibrate(Context ctx, long ms) {
        try {
            Vibrator vib = (Vibrator) ctx.getSystemService(
                    Context.VIBRATOR_SERVICE);
            if (vib == null) return;
            if (Build.VERSION.SDK_INT >= 26)
                vib.vibrate(VibrationEffect.createOneShot(ms,
                        VibrationEffect.DEFAULT_AMPLITUDE));
            else vib.vibrate(ms);
        } catch (Exception ignored) {}
    }

    // ---- favourites (ids in mdauto_ui; Macro has no favourite field) --
    static Set<String> favouriteIds(Context ctx) {
        String raw = ctx.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE)
                .getString("v9_favourites", "");
        Set<String> out = new LinkedHashSet<>();
        if (raw != null) for (String id : raw.split(","))
            if (!id.trim().isEmpty()) out.add(id.trim());
        return out;
    }

    static boolean isFavourite(Context ctx, Macro m) {
        return favouriteIds(ctx).contains(m.id)
                || V7Components.isFavourite(m);
    }

    static void setFavourite(Context ctx, Macro m, boolean fav) {
        Set<String> ids = favouriteIds(ctx);
        if (fav) ids.add(m.id); else ids.remove(m.id);
        StringBuilder sb = new StringBuilder();
        for (String id : ids) {
            if (sb.length() > 0) sb.append(',');
            sb.append(id);
        }
        ctx.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).edit()
                .putString("v9_favourites", sb.toString()).apply();
        if (bool(ctx, "v9_dash_refresh_on_open")) publishShortcuts(ctx);
    }

    // ---- V9-initiated macro runs (engine prefs apply here) ------------
    private static volatile Semaphore runGate;
    private static volatile int runGateSize = -1;

    public static void runMacro9(final Context ctx, final Macro m,
                                 final String source) {
        if (m == null) return;
        final Context app = ctx.getApplicationContext();
        Runnable task = () -> {
            int max = Math.max(1, integer(app, "v9_eng_max_parallel"));
            synchronized (V9Screens.class) {
                if (runGate == null || runGateSize != max) {
                    runGate = new Semaphore(max);
                    runGateSize = max;
                }
            }
            boolean acquired = false;
            try {
                if (bool(app, "v9_eng_queue_runs")) {
                    runGate.acquire(); acquired = true;
                } else acquired = runGate.tryAcquire();
                if (!acquired) {
                    UI.post(() -> Toast.makeText(app, tr(app,
                            "Run queue full", "صف اجرا پر است"),
                            Toast.LENGTH_SHORT).show());
                    return;
                }
                int delay = integer(app, "v9_eng_delay_ms");
                if (delay > 0) Thread.sleep(delay);
                if (bool(app, "v9_eng_snapshot_vars")) snapshotVars(app);
                Map<String, String> vars = new HashMap<>();
                vars.put("trigger_source", source);
                vars.put("trigger_type", source);
                Engine.fireMacro(app, m, vars);
                if (bool(app, "v9_adv_log_verbose"))
                    LogStore.add(app, m.name, source,
                            "v9 run via " + source);
                UI.post(() -> {
                    if (bool(app, "v9_eng_toast_on_run"))
                        Toast.makeText(app, "MDAuto: " + m.name,
                                Toast.LENGTH_SHORT).show();
                    if (bool(app, "v9_eng_vibrate_on_run"))
                        vibrate(app, 60);
                    if ("picked".equals(string(app, "v9_eng_sound_on_run"))) {
                        String snd = app.getSharedPreferences(UI_PREFS,
                                Context.MODE_PRIVATE)
                                .getString("v8_pick_sound", "");
                        if (snd != null && !snd.isEmpty())
                            SettingsExtras.playSound(app, snd);
                    }
                });
                if (bool(app, "v9_eng_refresh_widgets_after_run"))
                    refreshV9Widgets(app);
                if (bool(app, "v9_eng_publish_shortcuts_after_run"))
                    publishShortcuts(app);
            } catch (Exception ignored) {
            } finally {
                if (acquired && runGate != null) runGate.release();
            }
        };
        new Thread(task, "mdauto-v9-run").start();
    }

    private static void snapshotVars(Context ctx) {
        try {
            JSONObject o = new JSONObject();
            for (Map.Entry<String, String> e : Vars.all(ctx).entrySet())
                o.put(e.getKey(), e.getValue());
            File f = new File(ctx.getFilesDir(), "v9_last_vars.json");
            try (FileOutputStream out = new FileOutputStream(f)) {
                out.write(o.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }

    static void trimLog(Context ctx) {
        int keep = integer(ctx, "v9_eng_log_retention");
        List<LogStore.Entry> all = LogStore.list(ctx);
        if (all.size() <= keep) return;
        LogStore.clear(ctx);
        // re-add oldest-first so newest-first order is preserved
        List<LogStore.Entry> kept = all.subList(0, keep);
        for (int i = kept.size() - 1; i >= 0; i--) {
            LogStore.Entry e = kept.get(i);
            LogStore.add(ctx, e.macro, e.trigger, e.result);
        }
    }

    // ---- v9 notifications ---------------------------------------------
    static final String CHANNEL_ID = "mdauto_v9";

    static void resetNotifChannel(Context ctx) {
        if (Build.VERSION.SDK_INT < 26) return;
        try {
            NotificationManager nm = (NotificationManager)
                    ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.deleteNotificationChannel(CHANNEL_ID);
        } catch (Exception ignored) {}
        ensureNotifChannel(ctx);
    }

    static void ensureNotifChannel(Context ctx) {
        if (Build.VERSION.SDK_INT < 26) return;
        try {
            NotificationManager nm = (NotificationManager)
                    ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null || nm.getNotificationChannel(CHANNEL_ID) != null)
                return;
            String imp = string(ctx, "v9_notif_importance");
            int importance = "high".equals(imp)
                    ? NotificationManager.IMPORTANCE_HIGH
                    : "low".equals(imp)
                    ? NotificationManager.IMPORTANCE_LOW
                    : NotificationManager.IMPORTANCE_DEFAULT;
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID,
                    "MDAuto", importance);
            ch.enableVibration(bool(ctx, "v9_notif_vibrate"));
            String led = string(ctx, "v9_notif_led_color");
            if (!"none".equals(led)) {
                ch.enableLights(true);
                ch.setLightColor("amber".equals(led) ? 0xFFFFB300
                        : "rose".equals(led) ? 0xFFE76F9B
                        : "blue".equals(led) ? 0xFF6FB3E0 : 0xFF2EC4B6);
            }
            nm.createNotificationChannel(ch);
        } catch (Exception ignored) {}
    }

    static void notify9(Context ctx, String title, String body) {
        if (!bool(ctx, "v9_notif_enabled")) return;
        try {
            ensureNotifChannel(ctx);
            String prefix = string(ctx, "v9_notif_title_prefix");
            String fullTitle = prefix == null || prefix.trim().isEmpty()
                    || title.startsWith(prefix) ? title
                    : prefix.trim() + ": " + title;
            Intent open = new Intent(ctx, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(ctx, 9100, open,
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(ctx, CHANNEL_ID)
                    : new Notification.Builder(ctx);
            int icon = ctx.getResources().getIdentifier("ic_launcher",
                    "drawable", ctx.getPackageName());
            b.setSmallIcon(icon != 0 ? icon
                    : android.R.drawable.ic_dialog_info)
                    .setContentTitle(fullTitle)
                    .setContentText(body)
                    .setContentIntent(pi)
                    .setAutoCancel(bool(ctx, "v9_notif_auto_cancel"));
            if (bool(ctx, "v9_notif_vibrate"))
                b.setVibrate(new long[]{0, 80});
            NotificationManager nm = (NotificationManager)
                    ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(9100 + (int) (System.currentTimeMillis()
                    % 1000), b.build());
        } catch (Exception ignored) {}
    }

    // ---- backup (v9 export honours the backup/privacy prefs) ----------
    static String buildBackup(Context ctx) throws Exception {
        JSONObject root = new JSONObject();
        root.put("app", "MDAuto");
        root.put("kind", "backup");
        root.put("version", 9);
        JSONArray arr = new JSONArray();
        for (Macro m : Store.load(ctx)) arr.put(m.toJson());
        root.put("macros", arr);
        if (bool(ctx, "v9_backup_include_vars")) {
            JSONObject vars = new JSONObject();
            boolean redact = bool(ctx, "v9_priv_redact_vars");
            for (Map.Entry<String, String> e : Vars.all(ctx).entrySet())
                vars.put(e.getKey(), redact ? "***" : e.getValue());
            root.put("variables", vars);
        }
        if (bool(ctx, "v9_backup_include_settings")) {
            JSONObject settings = new JSONObject();
            for (String[] r : PREFS_TABLE) {
                if ("link".equals(r[2])) continue;
                SharedPreferences p = sp(ctx, r[1]);
                if (!p.contains(r[1])) continue;
                Object v = p.getAll().get(r[1]);
                if (v != null) settings.put(r[1], v);
            }
            root.put("settings_v9", settings);
        }
        if (bool(ctx, "v9_backup_include_scenes"))
            root.put("scenes", Scenes.loadJson(ctx));
        if (bool(ctx, "v9_backup_include_categories"))
            root.put("category_colors", Categories.colorsJson(ctx));
        int indent = "compact".equals(string(ctx, "v9_backup_format"))
                ? 0 : Math.max(1, integer(ctx, "v9_ed_tab_size"));
        return indent == 0 ? root.toString() : root.toString(indent);
    }

    static String backupFileName(Context ctx) {
        String tpl = string(ctx, "v9_backup_name_template");
        if (tpl == null || tpl.trim().isEmpty())
            tpl = "mdauto-backup-{date}";
        String date = new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US)
                .format(new Date());
        String name = tpl.replace("{date}", date)
                .replaceAll("[^A-Za-z0-9._-]", "-");
        if (!name.endsWith(".json")) name += ".json";
        return name;
    }

    /** Write a backup into files/backups and rotate old ones. */
    static File writeAutoBackup(Context ctx) {
        try {
            File dir = new File(ctx.getFilesDir(), "backups");
            if (!dir.exists()) dir.mkdirs();
            File out = new File(dir, backupFileName(ctx));
            String text = buildBackup(ctx);
            try (FileOutputStream fos = new FileOutputStream(out)) {
                fos.write(text.getBytes(StandardCharsets.UTF_8));
            }
            File[] files = dir.listFiles((d, n) -> n.endsWith(".json"));
            if (files != null) {
                Arrays.sort(files, (a, b) -> Long.compare(
                        b.lastModified(), a.lastModified()));
                int keep = Math.max(1, integer(ctx, "v9_backup_keep"));
                for (int i = keep; i < files.length; i++) files[i].delete();
            }
            ctx.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).edit()
                    .putLong("v9_last_backup", System.currentTimeMillis())
                    .apply();
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    static void maybeBackupOnChange(Context ctx) {
        if (bool(ctx, "v9_backup_on_change")) {
            final Context app = ctx.getApplicationContext();
            new Thread(() -> writeAutoBackup(app), "mdauto-v9-backup")
                    .start();
        }
    }

    static PendingIntent backupPendingIntent(Context ctx) {
        Intent i = new Intent(ctx, AutoBackupReceiver.class);
        i.setAction("com.mdauto.V9_AUTO_BACKUP");
        return PendingIntent.getBroadcast(ctx, 9200, i,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);
    }

    static void scheduleAutoBackup(Context ctx) {
        try {
            AlarmManager am = (AlarmManager)
                    ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            PendingIntent pi = backupPendingIntent(ctx);
            am.cancel(pi);
            if (!bool(ctx, "v9_backup_auto")) return;
            long interval = Math.max(1, integer(ctx, "v9_backup_interval_h"))
                    * 3600_000L;
            long first = System.currentTimeMillis() + interval;
            if (bool(ctx, "v9_adv_alarm_exact")
                    && Build.VERSION.SDK_INT >= 23) {
                try {
                    am.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP, first, pi);
                    return;
                } catch (Exception ignored) {}
            }
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP, first,
                    interval, pi);
        } catch (Exception ignored) {}
    }

    public static class AutoBackupReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context ctx, Intent intent) {
            if (bool(ctx, "v9_backup_wifi_only")) {
                try {
                    ConnectivityManager cm = (ConnectivityManager)
                            ctx.getSystemService(
                                    Context.CONNECTIVITY_SERVICE);
                    NetworkInfo ni = cm == null ? null
                            : cm.getActiveNetworkInfo();
                    if (ni == null || ni.getType()
                            != ConnectivityManager.TYPE_WIFI) {
                        scheduleAutoBackup(ctx);
                        return;
                    }
                } catch (Exception ignored) {}
            }
            final Context app = ctx.getApplicationContext();
            final PendingResult pending = goAsync();
            new Thread(() -> {
                File f = writeAutoBackup(app);
                if (f != null && bool(app, "v9_notif_on_backup"))
                    notify9(app, tr(app, "Backup saved", "پشتیبان ذخیره شد"),
                            f.getName());
                scheduleAutoBackup(app);
                pending.finish();
            }, "mdauto-v9-autobackup").start();
        }
    }

    // ---- generic materials scan (new resources appear automatically) --
    private static List<String> cachedDrawables, cachedRaw;

    /** Drawable names by prefix via R reflection; prefix "" = all. */
    static List<String> drawableNames(Context ctx, String prefix) {
        List<String> all = allDrawableNames(ctx);
        if (prefix == null || prefix.isEmpty()) return all;
        List<String> out = new ArrayList<>();
        for (String n : all) if (n.startsWith(prefix)) out.add(n);
        return out;
    }

    static List<String> allDrawableNames(Context ctx) {
        if (cachedDrawables != null
                && bool(ctx, "v9_adv_cache_materials"))
            return cachedDrawables;
        List<String> out = new ArrayList<>();
        try {
            Class<?> r = Class.forName(ctx.getPackageName() + ".R$drawable");
            for (Field f : r.getFields()) out.add(f.getName());
        } catch (Exception ignored) {}
        Collections.sort(out);
        cachedDrawables = out;
        return out;
    }

    /** Bundled sound names: every res/raw entry (mdauto_* today, any
     *  future prefix tomorrow) — no hardcoded list. */
    static List<String> soundNames(Context ctx) {
        if (cachedRaw != null && bool(ctx, "v9_adv_cache_materials"))
            return cachedRaw;
        List<String> out = new ArrayList<>();
        try {
            Class<?> r = Class.forName(ctx.getPackageName() + ".R$raw");
            for (Field f : r.getFields()) out.add(f.getName());
        } catch (Exception ignored) {}
        Collections.sort(out);
        cachedRaw = out;
        return out;
    }

    static List<String> assetNames(Context ctx, String dir) {
        List<String> out = new ArrayList<>();
        try {
            String[] names = ctx.getAssets().list(dir);
            if (names != null) out.addAll(Arrays.asList(names));
        } catch (Exception ignored) {}
        Collections.sort(out);
        return out;
    }

    static int resId(Context ctx, String type, String name) {
        return ctx.getResources().getIdentifier(name, type,
                ctx.getPackageName());
    }

    // ---- dynamic shortcuts (favourites first) --------------------------
    public static int publishShortcuts(Context ctx) {
        if (Build.VERSION.SDK_INT < 25) return 0;
        try {
            ShortcutManager sm = ctx.getSystemService(ShortcutManager.class);
            if (sm == null) return 0;
            int max = Math.min(integer(ctx, "v9_shortcut_count"),
                    sm.getMaxShortcutCountPerActivity());
            boolean favOnly = bool(ctx, "v9_shortcut_favourites_only");
            List<Macro> macros = new ArrayList<>();
            for (Macro m : Store.load(ctx))
                if (m.enabled && !"block".equals(m.kind)
                        && (!favOnly || isFavourite(ctx, m)))
                    macros.add(m);
            Collections.sort(macros, (a, b) -> {
                boolean fa = isFavourite(ctx, a), fb = isFavourite(ctx, b);
                if (fa != fb) return fa ? -1 : 1;
                return a.name.compareToIgnoreCase(b.name);
            });
            List<ShortcutInfo> infos = new ArrayList<>();
            int iconRes = resId(ctx, "drawable", "ic_launcher");
            for (Macro m : macros) {
                if (infos.size() >= max) break;
                Intent run = new Intent(ctx,
                        V7Components.ShortcutRunActivity.class);
                run.setAction(Intent.ACTION_VIEW);
                run.putExtra("macro_ref", m.id);
                ShortcutInfo.Builder b = new ShortcutInfo.Builder(ctx,
                        "v9_" + m.id)
                        .setShortLabel(m.name)
                        .setLongLabel(m.name)
                        .setIntent(run);
                if (iconRes != 0)
                    b.setIcon(Icon.createWithResource(ctx, iconRes));
                infos.add(b.build());
            }
            sm.setDynamicShortcuts(infos);
            return infos.size();
        } catch (Exception e) {
            return 0;
        }
    }

    static boolean requestPinnedShortcut(Context ctx, Macro m) {
        if (Build.VERSION.SDK_INT < 26) return false;
        try {
            ShortcutManager sm = ctx.getSystemService(ShortcutManager.class);
            if (sm == null || !sm.isRequestPinShortcutSupported())
                return false;
            Intent run = new Intent(ctx,
                    V7Components.ShortcutRunActivity.class);
            run.setAction(Intent.ACTION_VIEW);
            run.putExtra("macro_ref", m.id);
            ShortcutInfo.Builder b = new ShortcutInfo.Builder(ctx,
                    "v9_pin_" + m.id)
                    .setShortLabel(m.name).setLongLabel(m.name)
                    .setIntent(run);
            int iconRes = resId(ctx, "drawable", "ic_launcher");
            if (iconRes != 0)
                b.setIcon(Icon.createWithResource(ctx, iconRes));
            return sm.requestPinShortcut(b.build(), null);
        } catch (Exception e) {
            return false;
        }
    }

    // ---- intents for MainActivity drawer / dashboard hooks -------------
    public static Intent prefsIntent(Context ctx) {
        return new Intent(ctx, PrefsActivity.class);
    }
    public static Intent dashboardIntent(Context ctx) {
        return new Intent(ctx, DashboardActivity.class);
    }
    public static Intent macroListIntent(Context ctx) {
        return new Intent(ctx, MacroListActivity.class);
    }
    public static Intent categoriesIntent(Context ctx) {
        return new Intent(ctx, CategoriesActivity.class);
    }
    public static Intent scenesIntent(Context ctx) {
        return new Intent(ctx, ScenesActivity.class);
    }
    public static Intent materialsIntent(Context ctx) {
        return new Intent(ctx, MaterialsActivity.class);
    }
    public static Intent widgetsTilesIntent(Context ctx) {
        return new Intent(ctx, WidgetsTilesActivity.class);
    }

    // ==================================================================
    // 3. Shared base (extends the v8 scaffold; honours v9 appearance)
    // ==================================================================

    public abstract static class Base9 extends V8Screens.Base {
        protected float fontScale = 1f;

        @Override protected String t(String en, String faText) {
            return tr(this, en, faText);
        }

        @Override protected LinearLayout scaffold(String title) {
            LinearLayout c = super.scaffold(title);
            fontScale = integer(this, "v9_ui_font_scale") / 100f;
            String dir = string(this, "v9_ui_rtl_force");
            View root = (View) c.getParent().getParent();
            if ("rtl".equals(dir))
                root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            else if ("ltr".equals(dir))
                root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            return c;
        }

        @Override protected TextView text(String s, float size, int color,
                                          boolean bold) {
            return super.text(s, size * fontScale, color, bold);
        }

        @Override protected LinearLayout card() {
            LinearLayout c = super.card();
            c.setBackground(rounded(pal.card,
                    integer(this, "v9_ui_corner_radius")));
            String density = string(this, "v9_ui_density");
            int pad = "compact".equals(density) ? 10
                    : "large".equals(density) ? 16 : 12;
            c.setPadding(dp(pad + 2), dp(pad), dp(pad + 2), dp(pad));
            return c;
        }

        protected LinearLayout navRow(String icon, String title,
                                      String sub, View.OnClickListener go) {
            LinearLayout card = card();
            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            if (bool(this, "v9_ui_show_icons") && icon != null)
                head.addView(iconView(icon, 24));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(Ui.ellipsize(text(title, 16, pal.text, true), 2));
            if (sub != null && !sub.isEmpty())
                col.addView(Ui.ellipsize(
                        text(sub, 12, pal.muted, false), 2));
            LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            colLp.setMarginEnd(dp(8));
            head.addView(col, colLp);
            TextView chevron = text(Ui.isRtl(this) ? "‹" : "›", 22,
                    pal.muted, false);
            chevron.setGravity(Gravity.CENTER);
            chevron.setMinimumWidth(dp(24));
            head.addView(chevron);
            card.addView(head);
            card.setOnClickListener(v -> { haptic(v); go.onClick(v); });
            return card;
        }

        protected void pinGate(Runnable onOk) {
            String pin = string(this, "v9_priv_pin");
            if (pin == null || pin.trim().isEmpty()) { onOk.run(); return; }
            EditText input = new EditText(this);
            input.setInputType(InputType.TYPE_CLASS_NUMBER
                    | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
            input.setHint(t("PIN", "رمز"));
            new AlertDialog.Builder(this)
                    .setTitle(t("Enter PIN", "رمز را وارد کنید"))
                    .setView(input)
                    .setPositiveButton(t("Open", "باز کن"), (d, w) -> {
                        if (pin.equals(input.getText().toString().trim()))
                            onOk.run();
                        else toast(t("Wrong PIN", "رمز نادرست است"));
                    })
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }

        protected void confirmShare(String subject, String body) {
            Runnable share = () -> shareText(subject, body);
            if (bool(this, "v9_priv_confirm_share"))
                confirm(t("Share?", "اشتراک‌گذاری شود؟"), subject, share);
            else share.run();
        }

        protected void copy9(String s) {
            copyToClipboard(s);
            int clear = integer(this, "v9_priv_clear_clipboard_s");
            if (clear > 0) UI.postDelayed(() -> {
                try {
                    android.content.ClipboardManager cm =
                            (android.content.ClipboardManager)
                                    getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(
                            android.content.ClipData.newPlainText("", ""));
                } catch (Exception ignored) {}
            }, clear * 1000L);
            toast(t("Copied", "کپی شد"));
        }

        protected void confirmExternal(String what, Runnable go) {
            if (bool(this, "v9_priv_confirm_external"))
                confirm(t("Open system screen?", "صفحه سیستم باز شود؟"),
                        what, go);
            else go.run();
        }

        protected String fmtDate(long ms) {
            if (ms <= 0) return "—";
            try {
                return new SimpleDateFormat(
                        string(this, "v9_ui_date_format"), Locale.US)
                        .format(new Date(ms));
            } catch (Exception e) {
                return formatTime(ms);
            }
        }
    }

    // ==================================================================
    // 4. All-settings screen: 151 keys, 12 sections, searchable
    // ==================================================================

    public static class PrefsActivity extends Base9 {
        private String section = "";
        private String query = "";

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            String s = getIntent().getStringExtra("v9_section");
            if (s != null) section = s;
            if (bool(this, "v9_priv_lock_settings")) pinGate(this::show);
            else show();
        }

        @Override public void onBackPressed() {
            if (!section.isEmpty() || !query.isEmpty()) {
                section = ""; query = ""; show();
            } else super.onBackPressed();
        }

        private void show() {
            scaffold(t("All settings", "همه تنظیمات") + " · "
                    + PREFS_TABLE.length);
            EditText search = searchField(t("Search settings…",
                    "جستجوی تنظیمات…"), null);
            search.setText(query);
            search.setSelection(query.length());
            search.addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a,
                        int b, int c) {}
                public void onTextChanged(CharSequence s, int a,
                        int b, int c) {}
                public void afterTextChanged(android.text.Editable s) {
                    String q = s.toString();
                    if (!q.equals(query)) { query = q; showList(); }
                }
            });
            content.addView(search);
            listBox = new LinearLayout(this);
            listBox.setOrientation(LinearLayout.VERTICAL);
            content.addView(listBox);
            showList();
        }

        private LinearLayout listBox;

        private void showList() {
            if (listBox == null) return;
            listBox.removeAllViews();
            LinearLayout keep = content;
            content = listBox;
            try {
                if (!query.trim().isEmpty()) showSearch();
                else if (section.isEmpty()) showSections();
                else showSection(section);
            } finally {
                content = keep;
            }
        }

        private void showSections() {
            for (int i = 0; i < SECTIONS.length; i++) {
                int count = 0;
                for (String[] r : PREFS_TABLE)
                    if (r[0].equals(SECTIONS[i])) count++;
                final String key = SECTIONS[i];
                content.addView(navRow(sectionIcon(key),
                        t(SECTION_TITLES[i][0], SECTION_TITLES[i][1]),
                        count + " " + t("settings", "تنظیم"),
                        v -> { section = key; showList(); }));
            }
            content.addView(text(t(
                    "Every key here is read by a real consumer; the "
                            + "subtitle of each row names it.",
                    "هر کلید اینجا مصرف‌کننده واقعی دارد؛ زیرعنوان هر ردیف "
                            + "آن را نام می‌برد."), 12, pal.muted, false));
        }

        private String sectionIcon(String s) {
            switch (s) {
                case "appearance": return "ic_palette";
                case "macro_list": return "ic_cat_macro_control";
                case "editor": return "ic_edit";
                case "dashboard": return "ic_home";
                case "engine": return "ic_v7_wrench";
                case "notifications": return "ic_bell";
                case "backup": return "ic_backup";
                case "widgets_tiles": return "ic_tile";
                case "scenes": return "ic_cat_screen_ui";
                case "terminal": return "ic_cat_terminal";
                case "privacy": return "ic_shield";
                default: return "ic_v7_gear";
            }
        }

        private void showSearch() {
            String q = query.trim().toLowerCase(Locale.US);
            int shown = 0;
            for (String[] r : PREFS_TABLE) {
                String hay = (r[1] + " " + r[5] + " " + r[6])
                        .toLowerCase(Locale.US);
                if (!hay.contains(q)) continue;
                if (++shown > integer(this, "v9_adv_max_search")) break;
                content.addView(prefRow(r));
            }
            if (shown == 0)
                content.addView(text(t("No settings match.",
                        "تنظیمی یافت نشد."), 14, pal.muted, false));
        }

        private void showSection(String sec) {
            int idx = Arrays.asList(SECTIONS).indexOf(sec);
            content.addView(wideButton("‹ " + t("All sections", "همه بخش‌ها"),
                    false, v -> { section = ""; showList(); }));
            if (idx >= 0)
                content.addView(sectionTitle(t(SECTION_TITLES[idx][0],
                        SECTION_TITLES[idx][1])));
            for (String[] r : PREFS_TABLE)
                if (r[0].equals(sec)) content.addView(prefRow(r));
            if ("backup".equals(sec)) backupActions();
            if ("widgets_tiles".equals(sec))
                content.addView(wideButton(t("Open widgets & tiles hub",
                        "مرکز ویجت و تایل"), true,
                        v -> startActivity(widgetsTilesIntent(this))));
            if ("scenes".equals(sec))
                content.addView(wideButton(t("Open scenes library",
                        "کتابخانه صحنه‌ها"), true,
                        v -> startActivity(scenesIntent(this))));
        }

        private void backupActions() {
            long last = getSharedPreferences(UI_PREFS, MODE_PRIVATE)
                    .getLong("v9_last_backup", 0);
            content.addView(text(t("Last auto-backup: ",
                    "آخرین پشتیبان خودکار: ") + fmtDate(last),
                    12, pal.muted, false));
            content.addView(rowOf(
                    button(t("Back up now", "همین حالا پشتیبان بگیر"), true,
                            v -> new Thread(() -> {
                                File f = writeAutoBackup(this);
                                UI.post(() -> {
                                    toast(f == null ? t("Backup failed",
                                            "پشتیبان ناموفق بود")
                                            : f.getName());
                                    showList();
                                });
                            }).start()),
                    button(t("Share backup", "اشتراک پشتیبان"), false,
                            v -> shareBackup())));
        }

        private void shareBackup() {
            try {
                String text = buildBackup(this);
                if (bool(this, "v9_backup_encrypt_default")) {
                    EditText pw = new EditText(this);
                    pw.setInputType(InputType.TYPE_CLASS_TEXT
                            | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                    pw.setHint(t("Backup password", "رمز پشتیبان"));
                    new AlertDialog.Builder(this)
                            .setTitle(t("Encrypt backup",
                                    "رمزگذاری پشتیبان"))
                            .setView(pw)
                            .setPositiveButton(t("Share", "اشتراک"),
                                    (d, w) -> {
                                        try {
                                            String enc = V7Engine
                                                    .BackupCrypto.encrypt(
                                                            text, pw.getText()
                                                                    .toString()
                                                                    .toCharArray());
                                            confirmShare(backupFileName(this),
                                                    enc);
                                        } catch (Exception e) {
                                            toast(t("Encryption failed",
                                                    "رمزگذاری ناموفق بود"));
                                        }
                                    })
                            .setNegativeButton(t("Cancel", "لغو"), null)
                            .show();
                } else confirmShare(backupFileName(this), text);
            } catch (Exception e) {
                toast(t("Backup failed", "پشتیبان ناموفق بود"));
            }
        }

        private View prefRow(final String[] r) {
            LinearLayout card = card();
            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(Ui.ellipsize(text(t(r[5], r[6]), 15,
                    pal.text, true), 2));
            col.addView(Ui.ellipsize(text(r[1] + " · " + r[7], 11,
                    pal.muted, false), 1));
            head.addView(col, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            switch (r[2]) {
                case "b": {
                    Switch sw = new Switch(this);
                    sw.setChecked(bool(this, r[1]));
                    sw.setOnCheckedChangeListener((b, on) -> {
                        putBool(this, r[1], on);
                        haptic(sw);
                        if ("theme_mode".equals(r[1])) recreate();
                    });
                    head.addView(sw);
                    break;
                }
                case "c": {
                    TextView val = Ui.ellipsize(text(string(this, r[1]),
                            14, pal.accent, true), 1);
                    val.setMaxWidth(Ui.dp(this,
                            Ui.screenWidthDp(this) * 2 / 5));
                    head.addView(val);
                    card.setOnClickListener(v -> choiceDialog(r));
                    break;
                }
                case "i": {
                    TextView val = Ui.ellipsize(text(
                            String.valueOf(integer(this, r[1])),
                            14, pal.accent, true), 1);
                    val.setMaxWidth(Ui.dp(this,
                            Ui.screenWidthDp(this) * 2 / 5));
                    head.addView(val);
                    card.setOnClickListener(v -> sliderDialog(r));
                    break;
                }
                case "s": {
                    String v = string(this, r[1]);
                    TextView val = Ui.ellipsize(text(
                            v.isEmpty() ? "—" : v, 13,
                            pal.accent, false), 1);
                    val.setMaxWidth(Ui.dp(this,
                            Ui.screenWidthDp(this) * 2 / 5));
                    head.addView(val);
                    card.setOnClickListener(x -> stringDialog(r));
                    break;
                }
                default: { // link
                    TextView chevron = text(Ui.isRtl(this) ? "‹" : "›",
                            22, pal.muted, false);
                    chevron.setGravity(Gravity.CENTER);
                    chevron.setMinimumWidth(dp(24));
                    head.addView(chevron);
                    card.setOnClickListener(v -> openLink(r[3]));
                    break;
                }
            }
            card.addView(head);
            return card;
        }

        private void openLink(String kind) {
            switch (kind) {
                case "accent": case "language":
                    startActivity(V8Screens.settingsIntent(this)); break;
                case "font": case "icon": case "wallpaper":
                case "sound":
                    startActivity(V8Screens.pickerIntent(this, kind));
                    break;
                default:
                    startActivity(V8Screens.settingsIntent(this)); break;
            }
        }

        private void choiceDialog(final String[] r) {
            final String[] choices = r[4].split(",");
            // scrollback is stored as int by the v8 UI; keep that shape
            new AlertDialog.Builder(this)
                    .setTitle(t(r[5], r[6]))
                    .setItems(choices, (d, which) -> {
                        if ("v8_terminal_scrollback".equals(r[1])) {
                            try {
                                putInt(this, r[1],
                                        Integer.parseInt(choices[which]));
                            } catch (Exception ignored) {}
                        } else putString(this, r[1], choices[which]);
                        if ("theme_mode".equals(r[1])
                                || "v9_ui_rtl_force".equals(r[1])
                                || "v9_adv_fallback_lang".equals(r[1]))
                            recreate();
                        else showList();
                    })
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }

        private void sliderDialog(final String[] r) {
            String[] range = r[4].split(",");
            final int min = Integer.parseInt(range[0]);
            final int max = Integer.parseInt(range[1]);
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(20), dp(10), dp(20), dp(4));
            final TextView val = text(String.valueOf(integer(this, r[1])),
                    18, pal.accent, true);
            val.setGravity(Gravity.CENTER);
            box.addView(val);
            SeekBar seek = new SeekBar(this);
            seek.setMax(max - min);
            seek.setProgress(Math.max(0,
                    Math.min(max - min, integer(this, r[1]) - min)));
            seek.setOnSeekBarChangeListener(
                    new SeekBar.OnSeekBarChangeListener() {
                        public void onProgressChanged(SeekBar s, int p,
                                boolean fromUser) {
                            val.setText(String.valueOf(min + p));
                        }
                        public void onStartTrackingTouch(SeekBar s) {}
                        public void onStopTrackingTouch(SeekBar s) {}
                    });
            box.addView(seek);
            new AlertDialog.Builder(this)
                    .setTitle(t(r[5], r[6]))
                    .setView(box)
                    .setPositiveButton(t("Save", "ذخیره"), (d, w) -> {
                        putInt(this, r[1], min + seek.getProgress());
                        showList();
                    })
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }

        private void stringDialog(final String[] r) {
            EditText input = new EditText(this);
            input.setText(string(this, r[1]));
            if ("v9_priv_pin".equals(r[1]))
                input.setInputType(InputType.TYPE_CLASS_NUMBER
                        | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
            new AlertDialog.Builder(this)
                    .setTitle(t(r[5], r[6]))
                    .setView(input)
                    .setPositiveButton(t("Save", "ذخیره"), (d, w) -> {
                        putString(this, r[1],
                                input.getText().toString().trim());
                        showList();
                    })
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }
    }

    // ==================================================================
    // 5. Dashboard (customisable; also feeds MainActivity home extras)
    // ==================================================================

    public static class DashboardActivity extends Base9 {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            show();
        }

        @Override protected void onResume() {
            super.onResume();
            show();
        }

        private void show() {
            scaffold(t("Dashboard", "داشبورد"));
            if (bool(this, "v9_adv_repair_on_open")) validateData();
            if (bool(this, "v9_dash_refresh_on_open")) publishShortcuts(this);
            trimLog(this);
            String greeting = string(this, "v9_dash_greeting");
            if (greeting != null && !greeting.trim().isEmpty()) {
                TextView g = text(greeting, 20, pal.text, true);
                g.setPadding(0, 0, 0, dp(8));
                content.addView(g);
            }
            List<Macro> macros = new ArrayList<>();
            for (Macro m : Store.load(this))
                if (!"block".equals(m.kind)) macros.add(m);
            // One stat grid: a lone battery tile then spans the full
            // row instead of leaving an empty half-row beside it.
            List<View> statTiles = new ArrayList<>();
            if (bool(this, "v9_dash_show_stats"))
                statTiles.addAll(stats(macros));
            if (bool(this, "v9_dash_show_clock")
                    || bool(this, "v9_dash_show_battery"))
                statTiles.addAll(clockBattery());
            if (!statTiles.isEmpty()) tileRow(statTiles);
            if (bool(this, "v9_dash_show_favourites")) favourites(macros);
            if (bool(this, "v9_dash_show_recent")) recent();
            if (bool(this, "v9_dash_show_categories")) categories(macros);
            if (bool(this, "v9_dash_show_quick")) quick();
            content.addView(navRow("ic_v7_gear",
                    t("Customise dashboard", "سفارشی‌سازی داشبورد"),
                    t("Dashboard settings", "تنظیمات داشبورد"),
                    v -> {
                        Intent i = prefsIntent(this);
                        i.putExtra("v9_section", "dashboard");
                        startActivity(i);
                    }));
            if (bool(this, "v9_ui_animations"))
                content.animate().alpha(1f).setDuration(180).start();
        }

        private void validateData() {
            int problems = 0;
            for (Macro m : Store.load(this))
                if (m.name == null || m.name.trim().isEmpty()
                        || m.actions.isEmpty()) problems++;
            problems += Scenes.validate(this);
            if (problems > 0)
                debugToast(this, problems + " data problem(s)");
        }

        private LinearLayout tile(String value, String label,
                                  View.OnClickListener go) {
            LinearLayout c = card();
            // Centred compact tile: content previously hugged the
            // start edge with the rest of the card empty.
            c.setGravity(Gravity.CENTER);
            c.setPadding(dp(12), dp(10), dp(12), dp(10));
            c.setMinimumHeight(dp(76));
            TextView v = Ui.centered(Ui.ellipsize(
                    text(value, 20, pal.text, true), 1));
            v.setPadding(0, 0, 0, dp(2));
            c.addView(v);
            c.addView(Ui.centered(Ui.ellipsize(
                    text(label, 12, pal.muted, false), 2)));
            if (go != null) c.setOnClickListener(go);
            return c;
        }

        private void tileRow(List<View> tiles) {
            // 2 cols on phones, 3-4 at >=600dp; 8dp gaps both axes,
            // equal widths/heights, lone last tile spans full width.
            int cols = Ui.dashboardColumns(this,
                    integer(this, "v9_dash_columns"));
            LinearLayout grid = Ui.grid(this, tiles, cols, true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(Ui.CARD_GAP_DP);
            content.addView(grid, lp);
        }

        private List<View> stats(List<Macro> macros) {
            long enabled = 0;
            for (Macro m : macros) if (m.enabled) enabled++;
            List<View> tiles = new ArrayList<>();
            tiles.add(tile(String.valueOf(macros.size()),
                    t("Macros", "ماکروها"),
                    v -> startActivity(macroListIntent(this))));
            tiles.add(tile(String.valueOf(enabled),
                    t("Enabled", "فعال"), null));
            tiles.add(tile(String.valueOf(Vars.all(this).size()),
                    t("Variables", "متغیرها"),
                    v -> startActivity(
                            V8Screens.variableInspectorIntent(this))));
            tiles.add(tile(String.valueOf(LogStore.list(this).size()),
                    t("Log entries", "رکورد گزارش"),
                    v -> startActivity(V8Screens.logViewerIntent(this))));
            return tiles;
        }

        private List<View> clockBattery() {
            List<View> tiles = new ArrayList<>();
            if (bool(this, "v9_dash_show_clock"))
                tiles.add(tile(new SimpleDateFormat("HH:mm", Locale.US)
                        .format(new Date()), fmtDate(
                        System.currentTimeMillis()), null));
            if (bool(this, "v9_dash_show_battery")) {
                int pct = Vars.batteryPercent(this);
                tiles.add(tile(pct < 0 ? "—" : pct + "%",
                        t("Battery", "باتری"), null));
            }
            return tiles;
        }

        private void favourites(List<Macro> macros) {
            List<Macro> favs = new ArrayList<>();
            for (Macro m : macros) if (isFavourite(this, m)) favs.add(m);
            content.addView(sectionTitle("★ " + t("Favourites",
                    "علاقه‌مندی‌ها")));
            if (favs.isEmpty()) {
                TextView empty = text(t(
                        "Star a macro in the macro list to pin it here.",
                        "در فهرست ماکروها ستاره بزنید تا اینجا سنجاق شود."),
                        13, pal.muted, false);
                empty.setPadding(0, 0, 0, dp(4));
                content.addView(empty);
                return;
            }
            int limit = integer(this, "v9_dash_favourite_count");
            List<View> tiles = new ArrayList<>();
            for (int i = 0; i < Math.min(limit, favs.size()); i++) {
                final Macro m = favs.get(i);
                tiles.add(tile("▶", m.name,
                        v -> runMacro9(this, m, "dashboard")));
            }
            tileRow(tiles);
        }

        private void recent() {
            content.addView(sectionTitle(t("Recent runs",
                    "اجراهای اخیر")));
            boolean errorsOnly = bool(this, "v9_eng_log_errors_only");
            boolean mask = bool(this, "v9_priv_mask_phones");
            int limit = integer(this, "v9_dash_recent_count");
            int shown = 0;
            for (LogStore.Entry e : LogStore.list(this)) {
                if (shown >= limit) break;
                String result = e.result == null ? "" : e.result;
                if (errorsOnly && !result.toLowerCase(Locale.US)
                        .contains("error")
                        && !result.contains("خطا")) continue;
                if (mask) result = result.replaceAll(
                        "(\\+?\\d[\\d ]{6,}\\d)", "•••");
                LinearLayout c = card();
                c.addView(Ui.ellipsize(text(e.macro + " · " + e.trigger,
                        14, pal.text, true), 2));
                TextView body = text(fmtDate(e.time) + " · " + result,
                        12, pal.muted, false);
                body.setIncludeFontPadding(true);
                body.setLineSpacing(dp(2), 1f);
                body.setPadding(0, dp(4), 0, 0);
                c.addView(body);
                content.addView(c);
                shown++;
            }
            if (shown == 0)
                content.addView(text(t("No runs yet.",
                        "هنوز اجرایی نیست."), 13, pal.muted, false));
        }

        private void categories(List<Macro> macros) {
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (Macro m : macros) {
                String cat = m.category == null || m.category.trim()
                        .isEmpty() ? t("Uncategorised", "بدون دسته")
                        : m.category.trim();
                counts.put(cat, counts.containsKey(cat)
                        ? counts.get(cat) + 1 : 1);
            }
            content.addView(sectionTitle(t("Categories", "دسته‌ها")));
            // No empty chip row: it left a tall void above the
            // manage button when there were no categories yet.
            if (counts.isEmpty()) {
                content.addView(wideButton(t("Manage categories",
                        "مدیریت دسته‌ها"), false,
                        v -> startActivity(categoriesIntent(this))));
                return;
            }
            LinearLayout chips = chipRow();
            for (Map.Entry<String, Integer> e : counts.entrySet()) {
                final String cat = e.getKey();
                chips.addView(chip(cat + " (" + e.getValue() + ")",
                        false, v -> {
                            Intent i = macroListIntent(this);
                            i.putExtra("v9_category", cat);
                            startActivity(i);
                        }));
            }
            content.addView(wideButton(t("Manage categories",
                    "مدیریت دسته‌ها"), false,
                    v -> startActivity(categoriesIntent(this))));
        }

        private void quick() {
            content.addView(sectionTitle(t("Quick actions",
                    "اقدامات سریع")));
            List<View> tiles = new ArrayList<>();
            tiles.add(tile("+", t("New macro", "ماکروی جدید"),
                    v -> newMacro(this)));
            tiles.add(tile("☰", t("Macro list", "فهرست ماکروها"),
                    v -> startActivity(macroListIntent(this))));
            tiles.add(tile("▦", t("Templates", "قالب‌ها"),
                    v -> startActivity(V8Screens.catalogIntent(this))));
            tiles.add(tile("◧", t("Scenes", "صحنه‌ها"),
                    v -> startActivity(scenesIntent(this))));
            tiles.add(tile("▣", t("Widgets & tiles", "ویجت و تایل"),
                    v -> startActivity(widgetsTilesIntent(this))));
            tiles.add(tile("✦", t("Materials", "مواد"),
                    v -> startActivity(materialsIntent(this))));
            if (bool(this, "v9_term_show_on_dashboard")) {
                tiles.add(tile(">_ ", t("Terminal", "ترمینال"),
                        v -> startActivity(new Intent(this,
                                TerminalActivity.class))));
                tiles.add(tile("$", t("Run shell command",
                        "اجرای فرمان پوسته"), v -> shellRunner()));
            }
            tiles.add(tile("⚙", t("All settings", "همه تنظیمات"),
                    v -> startActivity(prefsIntent(this))));
            tileRow(tiles);
        }

        private void shellRunner() {
            EditText input = new EditText(this);
            input.setText(string(this, "v9_term_default_command"));
            input.setHint("echo hello");
            new AlertDialog.Builder(this)
                    .setTitle(t("Shell command", "فرمان پوسته"))
                    .setView(input)
                    .setPositiveButton(t("Run", "اجرا"), (d, w) -> {
                        final String cmd = input.getText().toString();
                        final String shell = string(this, "v9_term_shell");
                        final int timeout = integer(this,
                                "v9_term_timeout_s");
                        new Thread(() -> {
                            String out;
                            try {
                                String[] res = Engine.runShellCapture(this,
                                        shell + " -c " + shellQuote(cmd)
                                                + " # timeout " + timeout);
                                out = (res[0] + res[1]).trim();
                            } catch (Exception e) {
                                out = String.valueOf(e.getMessage());
                            }
                            final String result = out;
                            UI.post(() -> {
                                if (bool(this, "v8_terminal_bell")) {
                                    String snd = getSharedPreferences(
                                            UI_PREFS, MODE_PRIVATE)
                                            .getString("v8_pick_sound", "");
                                    if (snd != null && !snd.isEmpty())
                                        SettingsExtras.playSound(this, snd);
                                }
                                if (bool(this, "v8_terminal_vibrate"))
                                    vibrate(this, 60);
                                if (bool(this, "v9_term_copy_output"))
                                    copy9(result);
                                if (bool(this, "v9_term_show_output")) {
                                    TextView outView = new TextView(this);
                                    outView.setTextSize(integer(this,
                                            "v8_terminal_font_sp"));
                                    String[] lines = result.split("\n");
                                    int keep = Math.min(lines.length,
                                            integer(this,
                                                    "v8_terminal_scrollback"));
                                    StringBuilder shown =
                                            new StringBuilder();
                                    for (int i = lines.length - keep;
                                            i < lines.length; i++)
                                        shown.append(lines[i]).append("\n");
                                    outView.setText(shown.toString().trim()
                                            .isEmpty() ? t("(no output)",
                                                    "(بدون خروجی)")
                                            : shown.toString().trim());
                                    outView.setPadding(dp(20), dp(12),
                                            dp(20), dp(12));
                                    ScrollView outScroll =
                                            new ScrollView(this);
                                    outScroll.addView(outView);
                                    new AlertDialog.Builder(this)
                                            .setTitle(cmd)
                                            .setView(outScroll)
                                            .setPositiveButton("OK", null)
                                            .show();
                                } else toast(t("Command finished",
                                        "فرمان تمام شد"));
                            });
                        }, "mdauto-v9-shell").start();
                    })
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }

        private String shellQuote(String s) {
            return "'" + s.replace("'", "'\\''") + "'";
        }
    }

    /** Create a macro honouring the editor prefs; opens MainActivity's
     *  editor tab when the pref asks for it. */
    static void newMacro(Activity act) {
        Macro m = new Macro();
        String tpl = string(act, "v9_ed_name_template");
        int n = Store.load(act).size() + 1;
        m.name = (tpl == null || tpl.trim().isEmpty()
                ? "Macro {n}" : tpl).replace("{n}", String.valueOf(n));
        m.category = string(act, "v9_ed_default_category");
        m.trigger = string(act, "v9_ed_default_trigger");
        m.enabled = bool(act, "v9_ed_auto_enable");
        Store.add(act, m);
        Engine.scheduleAlarms(act);
        maybeBackupOnChange(act);
        if (bool(act, "v9_ed_open_after_create")) {
            Intent i = new Intent(act, MainActivity.class);
            i.putExtra("open", "editor");
            i.putExtra("macro_id", m.id);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            act.startActivity(i);
        } else {
            Toast.makeText(act, m.name, Toast.LENGTH_SHORT).show();
            if (act instanceof DashboardActivity)
                ((DashboardActivity) act).recreate();
        }
    }

    /**
     * Home-tab extras for MainActivity (minimal hook): favourite
     * quick-run chips + links to the v9 screens, honouring dashboard
     * prefs. Returns null when everything is switched off.
     */
    public static View homeExtras(final Activity act) {
        SettingsExtras.Palette pal = SettingsExtras.palette(act);
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        boolean any = false;
        if (bool(act, "v9_dash_show_favourites")) {
            List<Macro> favs = new ArrayList<>();
            for (Macro m : Store.load(act))
                if (!"block".equals(m.kind) && isFavourite(act, m))
                    favs.add(m);
            if (!favs.isEmpty()) {
                any = true;
                TextView title = new TextView(act);
                title.setText("★ " + tr(act, "Favourites",
                        "علاقه‌مندی‌ها"));
                title.setTextSize(16);
                title.setTypeface(Typeface.DEFAULT_BOLD);
                title.setTextColor(pal.text);
                title.setPadding(0, dp(act, 12), 0, dp(act, 6));
                box.addView(title);
                HorizontalScrollView hsv = new HorizontalScrollView(act);
                hsv.setHorizontalScrollBarEnabled(false);
                LinearLayout row = new LinearLayout(act);
                row.setOrientation(LinearLayout.HORIZONTAL);
                int limit = integer(act, "v9_dash_favourite_count");
                for (int i = 0; i < Math.min(limit, favs.size()); i++) {
                    final Macro m = favs.get(i);
                    Button b = Ui.fixButton(new Button(act));
                    b.setText("▶ " + m.name);
                    b.setAllCaps(false);
                    b.setPadding(dp(act, 14), dp(act, 6),
                            dp(act, 14), dp(act, 6));
                    b.setMinHeight(dp(act, 44));
                    b.setMinimumHeight(dp(act, 44));
                    b.setTextColor(pal.onAccent());
                    GradientDrawable bg = new GradientDrawable();
                    bg.setColor(pal.accent);
                    bg.setCornerRadius(dp(act, 18));
                    b.setBackground(bg);
                    LinearLayout.LayoutParams lp =
                            new LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.WRAP_CONTENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.setMarginEnd(dp(act, 8));
                    b.setLayoutParams(lp);
                    b.setOnClickListener(v -> runMacro9(act, m, "home"));
                    row.addView(b);
                }
                hsv.addView(row);
                box.addView(hsv);
            }
        }
        // 2x2 grid on phones, single row at >=600dp (ButtonBar
        // wraps at 3 per row below 400dp, 4 above; force 2-col by
        // using two bars on narrow screens via per-row override).
        LinearLayout links = new LinearLayout(act);
        links.setOrientation(LinearLayout.VERTICAL);
        Ui.ButtonBar linkBar = new Ui.ButtonBar(act,
                Ui.screenWidthDp(act) < 600 ? 2 : 4);
        links.addView(linkBar);
        String[][] linkDefs = {
                {tr(act, "Dashboard", "داشبورد"), "dashboard"},
                {tr(act, "Scenes", "صحنه‌ها"), "scenes"},
                {tr(act, "Widgets", "ویجت‌ها"), "widgets"},
                {tr(act, "Settings+", "تنظیمات+"), "prefs"}};
        for (String[] def : linkDefs) {
            final String kind = def[1];
            Button b = Ui.fixButton(new Button(act));
            b.setText(def[0]);
            b.setAllCaps(false);
            b.setTextColor(pal.text);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(pal.card2);
            bg.setCornerRadius(dp(act, 14));
            b.setBackground(bg);
            // ButtonBar owns sizing/gaps (8dp, equal widths).
            b.setOnClickListener(v -> act.startActivity(
                    "dashboard".equals(kind) ? dashboardIntent(act)
                    : "scenes".equals(kind) ? scenesIntent(act)
                    : "widgets".equals(kind) ? widgetsTilesIntent(act)
                    : prefsIntent(act)));
            linkBar.addView(b);
        }
        box.addView(links);
        return box;
    }

    static int dp(Context ctx, int v) {
        return (int) (v * ctx.getResources().getDisplayMetrics().density);
    }

    // ==================================================================
    // 6. Macro list with configurable swipe actions + multi-select
    // ==================================================================

    public static class MacroListActivity extends Base9 {
        private String query = "";
        private String category = "";
        private boolean favouritesOnly = false;
        private int page = 1;
        private final Set<String> selected = new LinkedHashSet<>();
        private LinearLayout listBox;

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            String cat = getIntent().getStringExtra("v9_category");
            if (cat != null) category = cat;
            show();
        }

        @Override protected void onResume() {
            super.onResume();
            if (listBox != null) refresh();
        }

        private void show() {
            scaffold(t("Macros", "ماکروها"));
            content.addView(text(t("Swipe left: ", "کشیدن به چپ: ")
                    + string(this, "v9_list_swipe_left")
                    + " · " + t("Swipe right: ", "کشیدن به راست: ")
                    + string(this, "v9_list_swipe_right"),
                    12, pal.muted, false));
            EditText search = searchField(t("Search macros…",
                    "جستجوی ماکرو…"), null);
            search.addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a,
                        int b, int c) {}
                public void onTextChanged(CharSequence s, int a,
                        int b, int c) {}
                public void afterTextChanged(android.text.Editable s) {
                    query = s.toString(); page = 1; refresh();
                }
            });
            content.addView(search);
            LinearLayout chips = chipRow();
            buildChips(chips);
            listBox = new LinearLayout(this);
            listBox.setOrientation(LinearLayout.VERTICAL);
            content.addView(listBox);
            content.addView(rowOf(
                    button("+ " + t("New macro", "ماکروی جدید"), true,
                            v -> newMacro(this)),
                    button(t("Swipe settings", "تنظیمات کشیدن"), false,
                            v -> {
                                Intent i = prefsIntent(this);
                                i.putExtra("v9_section", "macro_list");
                                startActivity(i);
                            })));
            refresh();
        }

        private void buildChips(LinearLayout chips) {
            chips.removeAllViews();
            chips.addView(chip(t("All", "همه"),
                    category.isEmpty() && !favouritesOnly,
                    v -> { category = ""; favouritesOnly = false;
                            buildChips(chips); refresh(); }));
            chips.addView(chip("★", favouritesOnly,
                    v -> { favouritesOnly = true; category = "";
                            buildChips(chips); refresh(); }));
            for (String cat : Categories.names(this)) {
                final String c = cat;
                chips.addView(chip(c, c.equals(category),
                        v -> { category = c; favouritesOnly = false;
                                buildChips(chips); refresh(); }));
            }
        }

        private List<Macro> filtered() {
            List<Macro> out = new ArrayList<>();
            String q = query.trim().toLowerCase(Locale.US);
            boolean scopeAll = "all".equals(
                    string(this, "v9_list_search_scope"));
            for (Macro m : Store.load(this)) {
                if ("block".equals(m.kind)) continue;
                if (!bool(this, "v9_list_show_disabled") && !m.enabled)
                    continue;
                if (favouritesOnly && !isFavourite(this, m)) continue;
                if (!category.isEmpty() && !category.equals(
                        m.category == null ? "" : m.category.trim()))
                    continue;
                if (!q.isEmpty()) {
                    String hay = m.name.toLowerCase(Locale.US);
                    if (scopeAll) hay += " " + (m.category == null ? ""
                            : m.category.toLowerCase(Locale.US))
                            + " " + Macro.triggerLabel(m.trigger)
                                    .toLowerCase(Locale.US);
                    if (!hay.contains(q)) continue;
                }
                out.add(m);
            }
            String sort = string(this, "v9_list_sort");
            Comparator<Macro> cmp;
            switch (sort) {
                case "recent":
                    cmp = (a, b) -> Long.compare(b.lastRun, a.lastRun);
                    break;
                case "enabled":
                    cmp = (a, b) -> a.enabled == b.enabled
                            ? a.name.compareToIgnoreCase(b.name)
                            : a.enabled ? -1 : 1;
                    break;
                case "category":
                    cmp = (a, b) -> {
                        String ca = a.category == null ? "" : a.category;
                        String cb = b.category == null ? "" : b.category;
                        int c = ca.compareToIgnoreCase(cb);
                        return c != 0 ? c
                                : a.name.compareToIgnoreCase(b.name);
                    };
                    break;
                default:
                    cmp = (a, b) -> a.name.compareToIgnoreCase(b.name);
            }
            if (bool(this, "v9_list_favourites_first")) {
                Comparator<Macro> base = cmp;
                cmp = (a, b) -> {
                    boolean fa = isFavourite(this, a);
                    boolean fb = isFavourite(this, b);
                    return fa == fb ? base.compare(a, b) : fa ? -1 : 1;
                };
            }
            Collections.sort(out, cmp);
            int max = integer(this, "v9_adv_max_search");
            if (out.size() > max) out = out.subList(0, max);
            return out;
        }

        private void refresh() {
            if (listBox == null) return;
            listBox.removeAllViews();
            LinearLayout keep = content;
            content = listBox;
            try {
                if (!selected.isEmpty()
                        && bool(this, "v9_list_multi_select"))
                    selectionBar();
                List<Macro> macros = filtered();
                int pageSize = Math.max(5,
                        integer(this, "v9_list_page_size"));
                int limit = Math.min(macros.size(), page * pageSize);
                String lastGroup = null;
                boolean group = bool(this, "v9_list_group_by_category");
                for (int i = 0; i < limit; i++) {
                    Macro m = macros.get(i);
                    if (group) {
                        String g = m.category == null
                                || m.category.trim().isEmpty()
                                ? t("Uncategorised", "بدون دسته")
                                : m.category.trim();
                        if (!g.equals(lastGroup)) {
                            content.addView(sectionTitle(g));
                            lastGroup = g;
                        }
                    }
                    content.addView(swipeCard(m));
                }
                if (macros.isEmpty())
                    content.addView(text(t("No macros match.",
                            "ماکرویی یافت نشد."), 14, pal.muted, false));
                if (limit < macros.size())
                    content.addView(wideButton(t("Show more (",
                            "نمایش بیشتر (") + (macros.size() - limit)
                            + ")", true, v -> { page++; refresh(); }));
            } finally {
                content = keep;
            }
        }

        private void selectionBar() {
            LinearLayout bar = card();
            bar.addView(text(selected.size() + " "
                    + t("selected", "انتخاب‌شده"), 15, pal.text, true));
            bar.addView(rowOf(
                    button(t("Enable", "فعال"), true,
                            v -> bulkSetEnabled(true)),
                    button(t("Disable", "خاموش"), false,
                            v -> bulkSetEnabled(false)),
                    button(t("Delete", "حذف"), false, v -> {
                        Runnable del = () -> {
                            for (String id : selected)
                                Store.delete(this, id);
                            selected.clear();
                            Engine.scheduleAlarms(this);
                            maybeBackupOnChange(this);
                            refresh();
                        };
                        if (bool(this, "v9_list_confirm_delete"))
                            confirm(t("Delete selected?",
                                    "انتخاب‌شده‌ها حذف شوند؟"),
                                    selected.size() + "", del);
                        else del.run();
                    }),
                    button(t("Clear", "پاک"), false,
                            v -> { selected.clear(); refresh(); })));
            content.addView(bar);
        }

        private void bulkSetEnabled(boolean on) {
            for (Macro m : Store.load(this))
                if (selected.contains(m.id)) {
                    m.enabled = on;
                    Store.update(this, m);
                }
            Engine.scheduleAlarms(this);
            refresh();
        }

        /** Card wrapped in a swipe container: drag reveals the action
         *  label; past the threshold the configured action fires. */
        private View swipeCard(final Macro m) {
            android.widget.FrameLayout frame =
                    new android.widget.FrameLayout(this);
            TextView behind = text("", 15, pal.onAccent(), true);
            behind.setGravity(Gravity.CENTER_VERTICAL);
            behind.setPadding(dp(18), 0, dp(18), 0);
            behind.setBackground(rounded(pal.accent,
                    integer(this, "v9_ui_corner_radius")));
            frame.addView(behind, new android.widget.FrameLayout
                    .LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            LinearLayout card = macroCard(m);
            frame.addView(card);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);
            frame.setLayoutParams(lp);
            card.setLayoutParams(new android.widget.FrameLayout
                    .LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));

            final float[] startX = new float[1];
            final boolean[] dragging = new boolean[1];
            card.setOnTouchListener((v, ev) -> {
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startX[0] = ev.getRawX();
                        dragging[0] = false;
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dx = ev.getRawX() - startX[0];
                        if (Math.abs(dx) > dp(12)) {
                            dragging[0] = true;
                            v.getParent().requestDisallowInterceptTouchEvent(
                                    true);
                        }
                        if (dragging[0]) {
                            v.setTranslationX(dx);
                            String action = dx < 0
                                    ? string(this, "v9_list_swipe_left")
                                    : string(this, "v9_list_swipe_right");
                            behind.setText(actionLabel(action));
                            behind.setGravity(Gravity.CENTER_VERTICAL
                                    | (dx < 0 ? Gravity.END
                                            : Gravity.START));
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL: {
                        float dx = ev.getRawX() - startX[0];
                        float width = Math.max(1, v.getWidth());
                        float threshold = width * integer(this,
                                "v9_list_swipe_threshold") / 100f;
                        boolean fire = dragging[0]
                                && Math.abs(dx) >= threshold;
                        String action = dx < 0
                                ? string(this, "v9_list_swipe_left")
                                : string(this, "v9_list_swipe_right");
                        if (bool(this, "v9_ui_animations"))
                            v.animate().translationX(0).setDuration(160)
                                    .start();
                        else v.setTranslationX(0);
                        if (fire && !"none".equals(action)) {
                            haptic(v);
                            doAction(m, action);
                        } else if (!dragging[0]
                                && ev.getActionMasked()
                                        == MotionEvent.ACTION_UP) {
                            v.performClick();
                        }
                        return true;
                    }
                    default:
                        return false;
                }
            });
            return frame;
        }

        private String actionLabel(String action) {
            switch (action) {
                case "run": return "▶ " + t("Run", "اجرا");
                case "edit": return "✎ " + t("Edit", "ویرایش");
                case "duplicate": return "⧉ " + t("Duplicate", "کپی");
                case "delete": return "🗑 " + t("Delete", "حذف");
                case "toggle": return "⏻ " + t("On/off", "روشن/خاموش");
                case "favourite": return "★ " + t("Favourite",
                        "علاقه‌مندی");
                case "share": return "↗ " + t("Share", "اشتراک");
                default: return "";
            }
        }

        private LinearLayout macroCard(final Macro m) {
            LinearLayout card = card();
            // swipe container owns the bottom margin
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams)
                    card.getLayoutParams();
            if (lp != null) lp.bottomMargin = 0;
            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            if (bool(this, "v9_list_multi_select")) {
                android.widget.CheckBox cb = new android.widget.CheckBox(
                        this);
                cb.setChecked(selected.contains(m.id));
                cb.setOnCheckedChangeListener((b, on) -> {
                    if (on) selected.add(m.id);
                    else selected.remove(m.id);
                    refresh();
                });
                head.addView(cb);
            }
            TextView star = text(isFavourite(this, m) ? "★" : "☆", 20,
                    pal.accent, true);
            star.setPadding(dp(4), 0, dp(8), 0);
            star.setOnClickListener(v -> {
                setFavourite(this, m, !isFavourite(this, m));
                refresh();
            });
            head.addView(star);
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(text(m.name, 16, pal.text, true));
            StringBuilder sub = new StringBuilder();
            if (bool(this, "v9_list_show_category")
                    && m.category != null && !m.category.trim().isEmpty())
                sub.append(m.category.trim());
            if (bool(this, "v9_ed_show_ids")) {
                if (sub.length() > 0) sub.append(" · ");
                sub.append(m.id.substring(0, Math.min(8, m.id.length())));
            }
            if (sub.length() > 0)
                col.addView(text(sub.toString(), 12,
                        Categories.color(this, m.category), true));
            head.addView(col, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Switch sw = new Switch(this);
            sw.setChecked(m.enabled);
            sw.setOnCheckedChangeListener((b, on) -> {
                m.enabled = on;
                Store.update(this, m);
                Engine.scheduleAlarms(this);
                MonitorService.start(this);
            });
            head.addView(sw);
            card.addView(head);
            if (bool(this, "v9_list_show_summary"))
                card.addView(text(Macro.triggerLabel(m.trigger)
                        + " → " + m.actions.size() + " "
                        + t("actions", "اکشن"), 13, pal.muted, false));
            if (bool(this, "v9_list_show_last_run") && m.lastRun > 0)
                card.addView(text(t("Last run: ", "آخرین اجرا: ")
                        + fmtDate(m.lastRun) + " · " + m.lastResult,
                        12, pal.muted, false));
            card.addView(rowOf(
                    button("▶ " + t("Run", "اجرا"), true,
                            v -> doAction(m, "run")),
                    button(t("Edit", "ویرایش"), false,
                            v -> doAction(m, "edit")),
                    button("⋯", false, v -> macroMenu(m))));
            card.setOnClickListener(v -> doAction(m, "edit"));
            card.setOnLongClickListener(v -> {
                String action = string(this, "v9_list_long_press");
                if ("menu".equals(action)) macroMenu(m);
                else doAction(m, action);
                return true;
            });
            return card;
        }

        private void macroMenu(final Macro m) {
            String[] items = {t("Run", "اجرا"), t("Edit", "ویرایش"),
                    t("Duplicate", "کپی"), t("Share JSON", "اشتراک JSON"),
                    t("Pin shortcut", "سنجاق میان‌بر"),
                    t("Delete", "حذف")};
            new AlertDialog.Builder(this).setTitle(m.name)
                    .setItems(items, (d, which) -> {
                        switch (which) {
                            case 0: doAction(m, "run"); break;
                            case 1: doAction(m, "edit"); break;
                            case 2: doAction(m, "duplicate"); break;
                            case 3: doAction(m, "share"); break;
                            case 4:
                                toast(requestPinnedShortcut(this, m)
                                        ? t("Shortcut requested",
                                                "میان‌بر درخواست شد")
                                        : t("Pinned shortcuts unsupported",
                                                "میان‌بر سنجاقی پشتیبانی نمی‌شود"));
                                break;
                            default: doAction(m, "delete"); break;
                        }
                    }).show();
        }

        private void doAction(final Macro m, String action) {
            switch (action) {
                case "run": {
                    Runnable run = () -> runMacro9(this, m, "list");
                    if (bool(this, "v9_list_confirm_run"))
                        confirm(t("Run macro?", "ماکرو اجرا شود؟"),
                                m.name, run);
                    else run.run();
                    break;
                }
                case "edit": {
                    Intent i = new Intent(this, MainActivity.class);
                    i.putExtra("open", "editor");
                    i.putExtra("macro_id", m.id);
                    i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                            | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    startActivity(i);
                    break;
                }
                case "duplicate": {
                    Macro copy = Macro.fromJson(m.toJson());
                    copy.id = UUID.randomUUID().toString();
                    copy.name = m.name + string(this,
                            "v9_ed_duplicate_suffix");
                    Store.add(this, copy);
                    Engine.scheduleAlarms(this);
                    maybeBackupOnChange(this);
                    refresh();
                    break;
                }
                case "delete": {
                    Runnable del = () -> {
                        Store.delete(this, m.id);
                        selected.remove(m.id);
                        Engine.scheduleAlarms(this);
                        maybeBackupOnChange(this);
                        refresh();
                    };
                    if (bool(this, "v9_list_confirm_delete"))
                        confirm(t("Delete macro?", "ماکرو حذف شود؟"),
                                m.name, del);
                    else del.run();
                    break;
                }
                case "toggle":
                    m.enabled = !m.enabled;
                    Store.update(this, m);
                    Engine.scheduleAlarms(this);
                    refresh();
                    break;
                case "favourite":
                    setFavourite(this, m, !isFavourite(this, m));
                    refresh();
                    break;
                case "share":
                    try {
                        confirmShare(m.name, m.toJson().toString(
                                Math.max(0, integer(this,
                                        "v9_adv_json_indent"))));
                    } catch (Exception e) {
                        confirmShare(m.name, m.toJson().toString());
                    }
                    break;
                default: break;
            }
        }
    }

    // ==================================================================
    // 7. Categories manager
    // ==================================================================

    static final class Categories {
        private Categories() {}

        static final int[] PALETTE = {0xFF2EC4B6, 0xFFF4A261, 0xFF8ECAE6,
                0xFFE76F9B, 0xFFB8A9E8, 0xFFA7C957, 0xFFFFD166,
                0xFF6FB3E0, 0xFFFF7A72, 0xFF9FB0BC};

        static List<String> names(Context ctx) {
            Set<String> set = new LinkedHashSet<>();
            for (Macro m : Store.load(ctx))
                if (!"block".equals(m.kind) && m.category != null
                        && !m.category.trim().isEmpty())
                    set.add(m.category.trim());
            String extra = ctx.getSharedPreferences(UI_PREFS,
                    Context.MODE_PRIVATE).getString("v9_categories", "");
            if (extra != null) for (String c : extra.split("\n"))
                if (!c.trim().isEmpty()) set.add(c.trim());
            List<String> out = new ArrayList<>(set);
            Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
            return out;
        }

        static void remember(Context ctx, String name) {
            Set<String> set = new LinkedHashSet<>(names(ctx));
            set.add(name.trim());
            StringBuilder sb = new StringBuilder();
            for (String c : set) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(c);
            }
            ctx.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).edit()
                    .putString("v9_categories", sb.toString()).apply();
        }

        static void forget(Context ctx, String name) {
            Set<String> set = new LinkedHashSet<>(names(ctx));
            set.remove(name);
            StringBuilder sb = new StringBuilder();
            for (String c : set) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(c);
            }
            ctx.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).edit()
                    .putString("v9_categories", sb.toString())
                    .remove("v9_cat_color_" + name).apply();
        }

        static int color(Context ctx, String category) {
            String key = category == null ? "" : category.trim();
            int stored = ctx.getSharedPreferences(UI_PREFS,
                    Context.MODE_PRIVATE)
                    .getInt("v9_cat_color_" + key, 0);
            if (stored != 0) return stored;
            return PALETTE[Math.abs(key.hashCode()) % PALETTE.length];
        }

        static void setColor(Context ctx, String category, int color) {
            ctx.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).edit()
                    .putInt("v9_cat_color_" + category.trim(), color)
                    .apply();
        }

        static JSONObject colorsJson(Context ctx) {
            JSONObject o = new JSONObject();
            try {
                for (String c : names(ctx)) o.put(c, color(ctx, c));
            } catch (Exception ignored) {}
            return o;
        }
    }

    public static class CategoriesActivity extends Base9 {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            show();
        }

        @Override protected void onResume() {
            super.onResume();
            show();
        }

        private void show() {
            scaffold(t("Categories", "دسته‌ها"));
            List<Macro> macros = Store.load(this);
            for (String cat : Categories.names(this)) {
                int total = 0, enabled = 0;
                for (Macro m : macros)
                    if (!"block".equals(m.kind) && cat.equals(
                            m.category == null ? "" : m.category.trim())) {
                        total++;
                        if (m.enabled) enabled++;
                    }
                LinearLayout card = card();
                LinearLayout head = new LinearLayout(this);
                head.setOrientation(LinearLayout.HORIZONTAL);
                head.setGravity(Gravity.CENTER_VERTICAL);
                View dot = new View(this);
                GradientDrawable g = new GradientDrawable();
                g.setShape(GradientDrawable.OVAL);
                g.setColor(Categories.color(this, cat));
                dot.setBackground(g);
                LinearLayout.LayoutParams dlp = new LinearLayout
                        .LayoutParams(dp(18), dp(18));
                dlp.setMarginEnd(dp(10));
                head.addView(dot, dlp);
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.addView(text(cat, 16, pal.text, true));
                col.addView(text(total + " " + t("macros", "ماکرو")
                        + " · " + enabled + " " + t("enabled", "فعال"),
                        12, pal.muted, false));
                head.addView(col, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                card.addView(head);
                final String c = cat;
                card.addView(rowOf(
                        button(t("Open", "باز کن"), true, v -> {
                            Intent i = macroListIntent(this);
                            i.putExtra("v9_category", c);
                            startActivity(i);
                        }),
                        button(t("Rename", "تغییر نام"), false,
                                v -> rename(c)),
                        button(t("Colour", "رنگ"), false,
                                v -> pickColor(c))));
                card.addView(rowOf(
                        button(t("Enable all", "فعال‌کردن همه"), false,
                                v -> setAll(c, true)),
                        button(t("Disable all", "خاموش‌کردن همه"), false,
                                v -> setAll(c, false)),
                        button(t("Delete", "حذف"), false,
                                v -> delete(c))));
                content.addView(card);
            }
            content.addView(wideButton("+ " + t("New category", "دسته جدید"),
                    true, v -> create()));
        }

        private void create() {
            EditText input = new EditText(this);
            input.setHint(t("Category name", "نام دسته"));
            new AlertDialog.Builder(this)
                    .setTitle(t("New category", "دسته جدید"))
                    .setView(input)
                    .setPositiveButton(t("Create", "بساز"), (d, w) -> {
                        String name = input.getText().toString().trim();
                        if (name.isEmpty()) return;
                        if (bool(this, "v9_ed_validate_on_save")
                                && Categories.names(this).contains(name)) {
                            toast(t("Category already exists",
                                    "دسته از قبل هست"));
                            return;
                        }
                        Categories.remember(this, name);
                        if (bool(this, "v9_ed_category_color_auto"))
                            Categories.setColor(this, name,
                                    Categories.PALETTE[Math.abs(
                                            name.hashCode())
                                            % Categories.PALETTE.length]);
                        maybeBackupOnChange(this);
                        show();
                    })
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }

        private void rename(final String oldName) {
            EditText input = new EditText(this);
            input.setText(oldName);
            new AlertDialog.Builder(this)
                    .setTitle(t("Rename category", "تغییر نام دسته"))
                    .setView(input)
                    .setPositiveButton(t("Rename", "تغییر نام"), (d, w) -> {
                        String name = input.getText().toString().trim();
                        if (name.isEmpty() || name.equals(oldName)) return;
                        for (Macro m : Store.load(this))
                            if (oldName.equals(m.category == null ? ""
                                    : m.category.trim())) {
                                m.category = name;
                                Store.update(this, m);
                            }
                        int color = Categories.color(this, oldName);
                        Categories.forget(this, oldName);
                        Categories.remember(this, name);
                        Categories.setColor(this, name, color);
                        maybeBackupOnChange(this);
                        show();
                    })
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }

        private void pickColor(final String cat) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(dp(16), dp(16), dp(16), dp(16));
            AlertDialog[] holder = new AlertDialog[1];
            for (int color : Categories.PALETTE) {
                View swatch = new View(this);
                GradientDrawable g = new GradientDrawable();
                g.setShape(GradientDrawable.OVAL);
                g.setColor(color);
                swatch.setBackground(g);
                LinearLayout.LayoutParams lp = new LinearLayout
                        .LayoutParams(dp(34), dp(34));
                lp.setMargins(dp(4), dp(4), dp(4), dp(4));
                swatch.setLayoutParams(lp);
                final int c = color;
                swatch.setOnClickListener(v -> {
                    Categories.setColor(this, cat, c);
                    if (holder[0] != null) holder[0].dismiss();
                    show();
                });
                row.addView(swatch);
            }
            HorizontalScrollView hsv = new HorizontalScrollView(this);
            hsv.addView(row);
            holder[0] = new AlertDialog.Builder(this)
                    .setTitle(cat).setView(hsv)
                    .setNegativeButton(t("Cancel", "لغو"), null).show();
        }

        private void setAll(String cat, boolean on) {
            Runnable apply = () -> {
                for (Macro m : Store.load(this))
                    if (cat.equals(m.category == null ? ""
                            : m.category.trim())) {
                        m.enabled = on;
                        Store.update(this, m);
                    }
                Engine.scheduleAlarms(this);
                show();
            };
            if (!on && bool(this, "v9_eng_confirm_disable_all"))
                confirm(t("Disable category?", "دسته خاموش شود؟"),
                        cat, apply);
            else apply.run();
        }

        private void delete(final String cat) {
            Runnable del = () -> {
                for (Macro m : Store.load(this))
                    if (cat.equals(m.category == null ? ""
                            : m.category.trim())) {
                        m.category = "";
                        Store.update(this, m);
                    }
                Categories.forget(this, cat);
                maybeBackupOnChange(this);
                show();
            };
            if (bool(this, "v9_list_confirm_delete"))
                confirm(t("Delete category?", "دسته حذف شود؟"),
                        t("Macros stay, uncategorised.",
                                "ماکروها می‌مانند، بدون دسته."), del);
            else del.run();
        }
    }

    // ==================================================================
    // 8. Scenes library + editor + overlay preview
    // ==================================================================

    static final class Scenes {
        private Scenes() {}

        static File file(Context ctx) {
            return new File(ctx.getFilesDir(), "v9_scenes.json");
        }

        static JSONArray loadJson(Context ctx) {
            try {
                File f = file(ctx);
                if (f.exists())
                    return new JSONArray(Vars.readAll(f));
            } catch (Exception ignored) {}
            return new JSONArray();
        }

        static List<JSONObject> load(Context ctx) {
            List<JSONObject> out = new ArrayList<>();
            JSONArray arr = loadJson(ctx);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(o);
            }
            return out;
        }

        static void save(Context ctx, List<JSONObject> scenes) {
            try {
                JSONArray arr = new JSONArray();
                for (JSONObject o : scenes) arr.put(o);
                try (FileOutputStream out = new FileOutputStream(
                        file(ctx))) {
                    out.write(arr.toString()
                            .getBytes(StandardCharsets.UTF_8));
                }
            } catch (Exception ignored) {}
        }

        static JSONObject byId(Context ctx, String id) {
            for (JSONObject o : load(ctx))
                if (id.equals(o.optString("id"))) return o;
            return null;
        }

        static int validate(Context ctx) {
            int problems = 0;
            for (JSONObject o : load(ctx))
                if (o.optString("title").trim().isEmpty()
                        && o.optString("text").trim().isEmpty())
                    problems++;
            return problems;
        }

        static JSONObject newScene(Context ctx) {
            JSONObject o = new JSONObject();
            try {
                o.put("id", UUID.randomUUID().toString());
                o.put("title", tr(ctx, "Scene", "صحنه"));
                o.put("text", "");
                o.put("buttons", "OK,Cancel");
                o.put("variable", string(ctx, "v9_scene_default_var"));
                o.put("accent", 0);
            } catch (Exception ignored) {}
            return o;
        }
    }

    public static class ScenesActivity extends Base9 {
        private JSONObject editing;
        private boolean dirty;

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            pinGate(this::showList);
        }

        @Override public void onBackPressed() {
            if (editing != null) {
                if (dirty && bool(this, "v9_ed_confirm_discard")) {
                    confirm(t("Discard scene edits?",
                            "ویرایش صحنه کنار گذاشته شود؟"), "",
                            () -> { editing = null; showList(); });
                    return;
                }
                editing = null;
                showList();
            } else super.onBackPressed();
        }

        private void showList() {
            scaffold(t("Scenes", "صحنه‌ها"));
            content.addView(text(t(
                    "Reusable overlay dialogs. Tapping a button stores "
                            + "its label and fires the scene_event trigger.",
                    "گفتگوهای لایه‌ای قابل استفاده دوباره. لمس دکمه "
                            + "برچسب را ذخیره و تریگر صحنه را فعال می‌کند."),
                    13, pal.muted, false));
            for (JSONObject scene : Scenes.load(this)) {
                LinearLayout card = card();
                card.addView(text(scene.optString("title",
                        t("Scene", "صحنه")), 16, pal.text, true));
                String body = scene.optString("text");
                if (!body.isEmpty())
                    card.addView(text(body, 13, pal.muted, false));
                card.addView(text(t("Buttons: ", "دکمه‌ها: ")
                        + scene.optString("buttons", "OK")
                        + " · {" + scene.optString("variable",
                                "scene_result") + "}",
                        12, pal.muted, false));
                final JSONObject s = scene;
                card.addView(rowOf(
                        button("▶ " + t("Show", "نمایش"), true,
                                v -> showScene(this, s)),
                        button(t("Edit", "ویرایش"), false,
                                v -> { editing = s; dirty = false;
                                        showEditor(); }),
                        button(t("Duplicate", "کپی"), false,
                                v -> duplicate(s))));
                card.addView(rowOf(
                        button(t("Share", "اشتراک"), false, v -> {
                            try {
                                confirmShare(s.optString("title"),
                                        s.toString(Math.max(0, integer(
                                                this, "v9_adv_json_indent"))));
                            } catch (Exception e) {
                                confirmShare(s.optString("title"),
                                        s.toString());
                            }
                        }),
                        button(t("Delete", "حذف"), false,
                                v -> delete(s))));
                content.addView(card);
            }
            content.addView(rowOf(
                    button("+ " + t("New scene", "صحنه جدید"), true,
                            v -> {
                                editing = Scenes.newScene(this);
                                dirty = true;
                                showEditor();
                            }),
                    button(t("Import JSON", "واردکردن JSON"), false,
                            v -> importScene())));
        }

        private void duplicate(JSONObject scene) {
            try {
                JSONObject copy = new JSONObject(scene.toString());
                copy.put("id", UUID.randomUUID().toString());
                copy.put("title", scene.optString("title")
                        + string(this, "v9_ed_duplicate_suffix"));
                List<JSONObject> all = Scenes.load(this);
                all.add(copy);
                Scenes.save(this, all);
                maybeBackupOnChange(this);
                showList();
            } catch (Exception ignored) {}
        }

        private void delete(final JSONObject scene) {
            Runnable del = () -> {
                List<JSONObject> all = Scenes.load(this);
                all.removeIf(o -> scene.optString("id")
                        .equals(o.optString("id")));
                Scenes.save(this, all);
                maybeBackupOnChange(this);
                showList();
            };
            if (bool(this, "v9_list_confirm_delete"))
                confirm(t("Delete scene?", "صحنه حذف شود؟"),
                        scene.optString("title"), del);
            else del.run();
        }

        private void importScene() {
            EditText input = new EditText(this);
            input.setHint("{\"title\":\"…\",\"buttons\":\"Yes,No\"}");
            input.setMinLines(4);
            new AlertDialog.Builder(this)
                    .setTitle(t("Import scene JSON", "واردکردن JSON صحنه"))
                    .setView(input)
                    .setPositiveButton(t("Import", "وارد کن"), (d, w) -> {
                        Runnable apply = () -> {
                            try {
                                JSONObject o = new JSONObject(
                                        input.getText().toString());
                                if (o.optString("id").isEmpty())
                                    o.put("id",
                                            UUID.randomUUID().toString());
                                List<JSONObject> all = Scenes.load(this);
                                all.add(o);
                                Scenes.save(this, all);
                                maybeBackupOnChange(this);
                                showList();
                            } catch (Exception e) {
                                toast(t("Invalid scene JSON",
                                        "JSON صحنه نامعتبر است"));
                            }
                        };
                        if (bool(this, "v9_priv_confirm_import"))
                            confirm(t("Import this scene?",
                                    "این صحنه وارد شود؟"), "", apply);
                        else apply.run();
                    })
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }

        private EditText field(String label, String value) {
            content.addView(sectionTitle(label));
            EditText e = new EditText(this);
            e.setText(value);
            e.setTextColor(pal.text);
            e.setBackground(rounded(pal.card, 10));
            e.setPadding(dp(12), dp(10), dp(12), dp(10));
            if (bool(this, "v9_ed_mono_font"))
                e.setTypeface(Typeface.MONOSPACE);
            e.addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a,
                        int b, int c) {}
                public void onTextChanged(CharSequence s, int a,
                        int b, int c) { dirty = true; }
                public void afterTextChanged(android.text.Editable s) {
                    if (bool(ScenesActivity.this, "v9_ed_scene_autosave"))
                        saveEditor(false);
                }
            });
            content.addView(e);
            return e;
        }

        private EditText titleField, textField, buttonsField, varField;

        private void showEditor() {
            scaffold(t("Edit scene", "ویرایش صحنه"));
            titleField = field(t("Title", "عنوان"),
                    editing.optString("title"));
            textField = field(t("Text", "متن"), editing.optString("text"));
            textField.setMinLines(3);
            buttonsField = field(t("Buttons (comma separated)",
                    "دکمه‌ها (با ویرگول)"),
                    editing.optString("buttons", "OK,Cancel"));
            varField = field(t("Result variable", "متغیر نتیجه"),
                    editing.optString("variable", "scene_result"));
            content.addView(rowOf(
                    button(t("Save", "ذخیره"), true,
                            v -> saveEditor(true)),
                    button("▶ " + t("Preview", "پیش‌نمایش"), false,
                            v -> {
                                collect();
                                showScene(this, editing);
                            }),
                    button(t("Back", "بازگشت"), false,
                            v -> onBackPressed())));
        }

        private void collect() {
            try {
                editing.put("title", titleField.getText().toString());
                editing.put("text", textField.getText().toString());
                editing.put("buttons", buttonsField.getText().toString());
                editing.put("variable", varField.getText().toString()
                        .trim().isEmpty() ? "scene_result"
                        : varField.getText().toString().trim());
            } catch (Exception ignored) {}
        }

        private void saveEditor(boolean announce) {
            collect();
            if (bool(this, "v9_ed_validate_on_save")
                    && editing.optString("title").trim().isEmpty()
                    && editing.optString("text").trim().isEmpty()) {
                if (announce) toast(t("Scene needs a title or text",
                        "صحنه به عنوان یا متن نیاز دارد"));
                return;
            }
            List<JSONObject> all = Scenes.load(this);
            boolean replaced = false;
            for (int i = 0; i < all.size(); i++)
                if (editing.optString("id")
                        .equals(all.get(i).optString("id"))) {
                    all.set(i, editing);
                    replaced = true;
                }
            if (!replaced) all.add(editing);
            Scenes.save(this, all);
            dirty = false;
            maybeBackupOnChange(this);
            if (announce) {
                toast(t("Scene saved", "صحنه ذخیره شد"));
                editing = null;
                showList();
            }
        }
    }

    /** Show a scene as overlay (needs overlay permission) or dialog. */
    static void showScene(final Activity act, final JSONObject scene) {
        String mode = string(act, "v9_scene_overlay_mode");
        boolean canOverlay = Build.VERSION.SDK_INT < 23
                || Settings.canDrawOverlays(act);
        if ("activity".equals(mode) || !canOverlay) {
            showSceneDialog(act, scene);
            return;
        }
        showSceneOverlay(act, scene);
    }

    private static void sceneTapped(Context ctx, JSONObject scene,
                                    String label) {
        if (bool(ctx, "v9_scene_store_result"))
            Vars.set(ctx, scene.optString("variable", "scene_result"),
                    label);
        if (bool(ctx, "v9_scene_vibrate_on_tap")) vibrate(ctx, 40);
        if (bool(ctx, "v9_scene_fire_trigger")) {
            Map<String, String> vars = new HashMap<>();
            vars.put("scene_button", label);
            vars.put("scene_title", scene.optString("title"));
            Engine.fireText(ctx, "scene_event", label, vars);
        }
        Toast.makeText(ctx, label, Toast.LENGTH_SHORT).show();
    }

    private static LinearLayout sceneView(Activity act, JSONObject scene,
                                          Runnable dismiss) {
        SettingsExtras.Palette pal = SettingsExtras.palette(act);
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(pal.card);
        bg.setCornerRadius(dp(act, integer(act, "v9_scene_corner")));
        box.setBackground(bg);
        box.setPadding(dp(act, 20), dp(act, 18), dp(act, 20), dp(act, 14));
        TextView title = new TextView(act);
        title.setText(scene.optString("title"));
        title.setTextSize(19);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(pal.text);
        Ui.ellipsize(title, 2);
        box.addView(title);
        String body = scene.optString("text");
        if (!body.isEmpty()) {
            TextView tv = new TextView(act);
            tv.setText(Vars.substitute(act, body, null));
            tv.setTextSize(15);
            tv.setTextColor(pal.muted);
            if (!bool(act, "v9_ed_wrap_text")) tv.setSingleLine(true);
            String font = act.getSharedPreferences(UI_PREFS,
                    Context.MODE_PRIVATE).getString("v8_font", "");
            if (font != null && font.startsWith("asset:")) {
                try {
                    tv.setTypeface(Typeface.createFromAsset(
                            act.getAssets(),
                            "fonts/" + font.substring(6)));
                } catch (Exception ignored) {}
            }
            tv.setPadding(0, dp(act, 8), 0, dp(act, 8));
            box.addView(tv);
        }
        String[] labels = scene.optString("buttons", "OK").split(",");
        boolean outline = "outline".equals(
                string(act, "v9_scene_button_style"));
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(labels.length > 3
                ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        for (String raw : labels) {
            final String label = raw.trim();
            if (label.isEmpty()) continue;
            Button b = Ui.fixButton(new Button(act));
            b.setText(label);
            b.setAllCaps(false);
            GradientDrawable bb = new GradientDrawable();
            bb.setCornerRadius(dp(act, 12));
            if (outline) {
                bb.setColor(Color.TRANSPARENT);
                bb.setStroke(dp(act, 2), pal.accent);
                b.setTextColor(pal.accent);
            } else {
                bb.setColor(pal.accent);
                b.setTextColor(pal.onAccent());
            }
            b.setBackground(bb);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    labels.length > 3
                            ? ViewGroup.LayoutParams.MATCH_PARENT : 0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(act, 4), dp(act, 8), dp(act, 4), 0);
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> {
                sceneTapped(act, scene, label);
                dismiss.run();
            });
            row.addView(b);
        }
        if (labels.length > 3) {
            ScrollView sv = new ScrollView(act);
            sv.addView(row);
            box.addView(sv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    Ui.cappedHeight(act, 320, 0.45f)));
        } else {
            box.addView(row);
        }
        return box;
    }

    private static void showSceneDialog(Activity act, JSONObject scene) {
        AlertDialog[] holder = new AlertDialog[1];
        LinearLayout view = sceneView(act, scene,
                () -> { if (holder[0] != null) holder[0].dismiss(); });
        holder[0] = new AlertDialog.Builder(act).setView(view)
                .setCancelable(bool(act, "v9_scene_dismiss_outside"))
                .show();
        int auto = integer(act, "v9_scene_auto_dismiss_s");
        if (auto > 0) UI.postDelayed(
                () -> { if (holder[0] != null) holder[0].dismiss(); },
                auto * 1000L);
    }

    private static void showSceneOverlay(Activity act, JSONObject scene) {
        final WindowManager wm = (WindowManager)
                act.getSystemService(Context.WINDOW_SERVICE);
        if (wm == null) { showSceneDialog(act, scene); return; }
        android.widget.FrameLayout scrim = new android.widget.FrameLayout(
                act);
        int dim = integer(act, "v9_scene_dim");
        scrim.setBackgroundColor(Color.argb(dim * 255 / 100, 0, 0, 0));
        final View[] holder = new View[1];
        Runnable dismiss = () -> {
            try { wm.removeView(holder[0]); } catch (Exception ignored) {}
        };
        LinearLayout box = sceneView(act, scene, dismiss);
        int widthPct = integer(act, "v9_scene_width_pct");
        int screenW = act.getResources().getDisplayMetrics().widthPixels;
        android.widget.FrameLayout.LayoutParams blp =
                new android.widget.FrameLayout.LayoutParams(
                        screenW * widthPct / 100,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        String pos = string(act, "v9_scene_position");
        blp.gravity = "bottom".equals(pos) ? Gravity.BOTTOM
                | Gravity.CENTER_HORIZONTAL
                : "top".equals(pos) ? Gravity.TOP
                | Gravity.CENTER_HORIZONTAL : Gravity.CENTER;
        blp.setMargins(0, dp(act, 24), 0, dp(act, 24));
        scrim.addView(box, blp);
        if (bool(act, "v9_scene_dismiss_outside"))
            scrim.setOnClickListener(v -> dismiss.run());
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        holder[0] = scrim;
        try {
            wm.addView(scrim, lp);
        } catch (Exception e) {
            showSceneDialog(act, scene);
            return;
        }
        int auto = integer(act, "v9_scene_auto_dismiss_s");
        if (auto > 0) UI.postDelayed(dismiss, auto * 1000L);
    }

    // ==================================================================
    // 9. Materials browser: generic scans, no hardcoded lists
    // ==================================================================

    public static class MaterialsActivity extends Base9 {
        private String tab = "icons";
        private String query = "";
        private MediaPlayer player;

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            show();
        }

        @Override protected void onDestroy() {
            stopPlayer();
            super.onDestroy();
        }

        private void stopPlayer() {
            if (player != null) {
                try { player.stop(); } catch (Exception ignored) {}
                player.release();
                player = null;
            }
            SettingsExtras.stopSound();
        }

        private void show() {
            scaffold(t("Materials", "مواد"));
            boolean all = "all".equals(string(this,
                    "v9_adv_materials_scan"));
            List<String> icons = all ? allDrawableNames(this)
                    : drawableNames(this, "ic_");
            List<String> walls = drawableNames(this, "wp_");
            List<String> sounds = soundNames(this);
            List<String> fonts = new ArrayList<>();
            for (String f : assetNames(this, "fonts"))
                if (f.endsWith(".ttf") || f.endsWith(".otf")) fonts.add(f);
            int templates = 0;
            try {
                templates = TemplatesData.load(this).size();
            } catch (Exception ignored) {}
            content.addView(text(icons.size() + " " + t("icons", "آیکون")
                    + " · " + walls.size() + " "
                    + t("wallpapers", "پس‌زمینه") + " · " + sounds.size()
                    + " " + t("sounds", "صدا") + " · " + fonts.size()
                    + " " + t("fonts", "قلم") + " · " + templates + " "
                    + t("templates", "قالب"), 13, pal.muted, false));
            EditText search = searchField(t("Search materials…",
                    "جستجوی مواد…"), null);
            search.addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a,
                        int b, int c) {}
                public void onTextChanged(CharSequence s, int a,
                        int b, int c) {}
                public void afterTextChanged(android.text.Editable s) {
                    query = s.toString().toLowerCase(Locale.US);
                    showBody(icons, walls, sounds, fonts);
                }
            });
            content.addView(search);
            LinearLayout chips = chipRow();
            String[][] tabs = {{"icons", t("Icons", "آیکون‌ها")},
                    {"wallpapers", t("Wallpapers", "پس‌زمینه‌ها")},
                    {"sounds", t("Sounds", "صداها")},
                    {"fonts", t("Fonts", "قلم‌ها")},
                    {"templates", t("Templates", "قالب‌ها")}};
            for (String[] def : tabs) {
                final String key = def[0];
                chips.addView(chip(def[1], key.equals(tab),
                        v -> { tab = key; show(); }));
            }
            body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            content.addView(body);
            showBody(icons, walls, sounds, fonts);
        }

        private LinearLayout body;

        private boolean match(String name) {
            return query.isEmpty()
                    || name.toLowerCase(Locale.US).contains(query);
        }

        private void showBody(List<String> icons, List<String> walls,
                              List<String> sounds, List<String> fonts) {
            if (body == null) return;
            body.removeAllViews();
            LinearLayout keep = content;
            content = body;
            try {
                int max = integer(this, "v9_adv_max_search");
                switch (tab) {
                    case "wallpapers": showWallpapers(walls, max); break;
                    case "sounds": showSounds(sounds, max); break;
                    case "fonts": showFonts(fonts); break;
                    case "templates": showTemplates(max); break;
                    default: showIcons(icons, max); break;
                }
            } finally {
                content = keep;
            }
        }

        private void showIcons(List<String> icons, int max) {
            String current = prefs().getString("v8_pick_icon", "");
            int shown = 0;
            List<View> cells = new ArrayList<>();
            int iconCols = Ui.columnsFor(this, 76, 3, 6);
            for (String name : icons) {
                if (!match(name)) continue;
                if (++shown > max) break;
                LinearLayout cell = new LinearLayout(this);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER);
                cell.setPadding(dp(6), dp(10), dp(6), dp(8));
                cell.setMinimumHeight(dp(76));
                cell.setBackground(rounded(name.equals(current)
                        ? pal.accentDark : pal.card, 12));
                ImageView iv = new ImageView(this);
                int id = drawableId(name);
                if (id != 0) iv.setImageResource(id);
                cell.addView(iv, new LinearLayout.LayoutParams(dp(36),
                        dp(36)));
                TextView label = Ui.centered(Ui.ellipsize(
                        text(name, 9, pal.muted, false), 1));
                label.setPadding(0, dp(4), 0, 0);
                cell.addView(label);
                final String n = name;
                cell.setOnClickListener(v -> {
                    prefs().edit().putString("v8_pick_icon", n).apply();
                    toast(n);
                    show();
                });
                cells.add(cell);
            }
            if (!cells.isEmpty())
                content.addView(Ui.grid(this, cells, iconCols, false));
            if (shown == 0) emptyNote();
        }

        private void showWallpapers(List<String> walls, int max) {
            int shown = 0;
            for (String name : walls) {
                if (!match(name)) continue;
                if (++shown > max) break;
                LinearLayout card = card();
                ImageView iv = new ImageView(this);
                int id = drawableId(name);
                if (id != 0) iv.setImageResource(id);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                card.addView(iv, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(120)));
                TextView wpLabel = Ui.ellipsize(
                        text(name, 13, pal.muted, false), 1);
                wpLabel.setPadding(0, dp(6), 0, dp(2));
                card.addView(wpLabel);
                final String n = name;
                card.addView(rowOf(
                        button(t("Apply home", "اعمال خانه"), true,
                                v -> applyWallpaper(n, false)),
                        button(t("Apply lock", "اعمال قفل"), false,
                                v -> applyWallpaper(n, true))));
                content.addView(card);
            }
            if (shown == 0) emptyNote();
        }

        private void applyWallpaper(String name, boolean lock) {
            try {
                Drawable d = getResources().getDrawable(drawableId(name),
                        getTheme());
                WallpaperManager wm = WallpaperManager.getInstance(this);
                int w = Math.max(720, wm.getDesiredMinimumWidth());
                int h = Math.max(1280, wm.getDesiredMinimumHeight());
                Bitmap bmp = Bitmap.createBitmap(w, h,
                        Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bmp);
                d.setBounds(0, 0, w, h);
                d.draw(canvas);
                if (lock && Build.VERSION.SDK_INT >= 24)
                    wm.setBitmap(bmp, null, true,
                            WallpaperManager.FLAG_LOCK);
                else wm.setBitmap(bmp);
                prefs().edit().putString("v8_pick_wallpaper", name)
                        .apply();
                toast(t("Wallpaper applied", "پس‌زمینه اعمال شد"));
            } catch (Exception e) {
                toast(t("Could not apply wallpaper",
                        "اعمال پس‌زمینه ناموفق بود"));
            }
        }

        private void showSounds(List<String> sounds, int max) {
            String current = prefs().getString("v8_pick_sound", "");
            int shown = 0;
            for (String name : sounds) {
                if (!match(name)) continue;
                if (++shown > max) break;
                LinearLayout card = card();
                LinearLayout head = rowOf(iconView("ic_bell", 24));
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.addView(Ui.ellipsize(text(name + (name.equals(current)
                        ? " ✓" : ""), 14, pal.text, true), 1));
                LinearLayout.LayoutParams colLp =
                        new LinearLayout.LayoutParams(0,
                                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                colLp.setMarginEnd(dp(8));
                head.addView(col, colLp);
                final String n = name;
                head.addView(Ui.iconButton(
                        button("▶", true, v -> playSound(n))),
                        new LinearLayout.LayoutParams(dp(48), dp(48)));
                card.addView(head);
                card.setOnClickListener(v -> {
                    prefs().edit().putString("v8_pick_sound", n).apply();
                    toast(n);
                    show();
                });
                content.addView(card);
            }
            content.addView(wideButton(t("Stop", "توقف"), false,
                    v -> stopPlayer()));
            if (shown == 0) emptyNote();
        }

        private void playSound(String name) {
            stopPlayer();
            int id = resId(this, "raw", name);
            if (id == 0) return;
            player = MediaPlayer.create(this, id);
            if (player != null) {
                player.setOnCompletionListener(mp -> stopPlayer());
                player.start();
            }
        }

        private void showFonts(List<String> fonts) {
            String current = prefs().getString(V8Screens.KEY_FONT, "");
            for (String name : fonts) {
                if (!match(name)) continue;
                LinearLayout card = card();
                TextView preview = text("MDAuto · نمونه متن 123", 18,
                        pal.text, false);
                try {
                    preview.setTypeface(Typeface.createFromAsset(
                            getAssets(), "fonts/" + name));
                } catch (Exception ignored) {}
                card.addView(preview);
                card.addView(text(name + (("asset:" + name)
                        .equals(current) ? " ✓" : ""), 12, pal.muted,
                        false));
                final String n = name;
                card.setOnClickListener(v -> {
                    prefs().edit().putString(V8Screens.KEY_FONT,
                            "asset:" + n).apply();
                    toast(n);
                    show();
                });
                content.addView(card);
            }
            if (fonts.isEmpty()) emptyNote();
        }

        private void showTemplates(int max) {
            List<TemplatesData.TemplateEntry> templates;
            try {
                templates = TemplatesData.load(this);
            } catch (Exception e) {
                templates = new ArrayList<>();
            }
            Map<String, Integer> byCategory = new LinkedHashMap<>();
            for (TemplatesData.TemplateEntry tpl : templates)
                byCategory.put(tpl.category,
                        byCategory.containsKey(tpl.category)
                                ? byCategory.get(tpl.category) + 1 : 1);
            content.addView(text(templates.size() + " "
                    + t("bundled templates in ", "قالب همراه در ")
                    + byCategory.size() + " " + t("categories",
                    "دسته"), 14, pal.text, true));
            int shown = 0;
            for (TemplatesData.TemplateEntry tpl : templates) {
                if (!match(tpl.name + " " + tpl.category)) continue;
                if (++shown > max) break;
                LinearLayout card = card();
                card.addView(text(tpl.name, 15, pal.text, true));
                card.addView(text(tpl.category + " · "
                        + Macro.triggerLabel(tpl.trigger()), 12, pal.muted,
                        false));
                content.addView(card);
            }
            content.addView(wideButton(t("Open template catalog",
                    "کاتالوگ قالب‌ها"), true,
                    v -> startActivity(V8Screens.catalogIntent(this))));
        }

        private void emptyNote() {
            content.addView(text(t("Nothing bundled here yet.",
                    "هنوز چیزی اینجا نیست."), 14, pal.muted, false));
        }
    }

    // ==================================================================
    // 10. Widgets & tiles hub (17 tiles, 9 widget types, shortcuts)
    // ==================================================================

    /** Tile slots: 1-8 v7, 9-14 v9, plus automation + terminal + v3
     *  macro tile = 17 quick-settings tiles in the manifest. */
    public static final int TILE_SLOTS_TOTAL = 14;

    static Class<?> tileClass9(int slot) {
        switch (slot) {
            case 9: return Tile9.class;
            case 10: return Tile10.class;
            case 11: return Tile11.class;
            case 12: return Tile12.class;
            case 13: return Tile13.class;
            case 14: return Tile14.class;
            default: return Tile9.class;
        }
    }

    static String tileBound(Context ctx, int slot) {
        if (slot <= 8) return V7Components.tileMacro(ctx, slot);
        return ctx.getSharedPreferences("v7components",
                Context.MODE_PRIVATE).getString("tile_macro_" + slot, "");
    }

    static void setTileBound(Context ctx, int slot, String ref) {
        if (slot <= 8) {
            V7Components.setTileMacro(ctx, slot, ref);
            return;
        }
        ctx.getSharedPreferences("v7components", Context.MODE_PRIVATE)
                .edit().putString("tile_macro_" + slot,
                        ref == null ? "" : ref).apply();
        try {
            TileService.requestListeningState(ctx,
                    new ComponentName(ctx, tileClass9(slot)));
        } catch (Exception ignored) {}
    }

    public static class WidgetsTilesActivity extends Base9 {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            show();
        }

        @Override protected void onResume() {
            super.onResume();
            show();
        }

        private void show() {
            scaffold(t("Widgets & tiles", "ویجت و تایل"));
            if (bool(this, "v9_priv_show_permission_badges"))
                content.addView(text(t("Overlay: ", "لایه شناور: ")
                        + (Build.VERSION.SDK_INT < 23
                                || Settings.canDrawOverlays(this)
                                ? "✓" : "✗")
                        + " · " + t("Notifications: ", "اعلان: ")
                        + (Build.VERSION.SDK_INT < 33
                                || checkSelfPermission(
                                        "android.permission.POST_NOTIFICATIONS")
                                        == android.content.pm.PackageManager
                                                .PERMISSION_GRANTED
                                ? "✓" : "✗"),
                        12, pal.muted, false));
            tilesSection();
            widgetsSection();
            shortcutsSection();
        }

        private void tilesSection() {
            content.addView(sectionTitle(t("Quick-settings tiles (17)",
                    "تایل‌های تنظیمات سریع (۱۷)")));
            content.addView(text(t(
                    "14 macro slots + automation on/off + terminal + "
                            + "legacy macro tile. Bind a macro, then add "
                            + "the tile from the QS edit screen.",
                    "۱۴ جای ماکرو + روشن/خاموش خودکارسازی + ترمینال + "
                            + "تایل قدیمی. ماکرو را وصل کنید و تایل را از "
                            + "ویرایش تنظیمات سریع اضافه کنید."),
                    12, pal.muted, false));
            for (int slot = 1; slot <= TILE_SLOTS_TOTAL; slot++) {
                final int s = slot;
                String bound = tileBound(this, slot);
                LinearLayout card = card();
                LinearLayout head = rowOf(iconView("ic_tile", 24));
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.addView(text(t("Macro tile ", "تایل ماکرو ") + slot,
                        15, pal.text, true));
                col.addView(text(bound == null || bound.trim().isEmpty()
                        ? t("Not configured", "تنظیم نشده") : bound,
                        12, pal.muted, false));
                head.addView(col, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                card.addView(head);
                card.addView(rowOf(
                        button(t("Bind macro", "وصل‌کردن ماکرو"), true,
                                v -> bindTile(s)),
                        button(t("Add to panel", "افزودن به پنل"), false,
                                v -> addTile(s)),
                        button(t("Clear", "پاک"), false,
                                v -> { setTileBound(this, s, ""); show(); })));
                content.addView(card);
            }
            content.addView(navRow("ic_tile",
                    t("Automation on/off tile", "تایل روشن/خاموش خودکارسازی"),
                    bool(this, "automation") ? t("On", "روشن")
                            : t("Off", "خاموش"),
                    v -> {
                        putBool(this, "automation",
                                !bool(this, "automation"));
                        V7Components.refreshAllTiles(this);
                        show();
                    }));
        }

        private void bindTile(final int slot) {
            List<Macro> macros = new ArrayList<>();
            for (Macro m : Store.load(this))
                if (!"block".equals(m.kind)) macros.add(m);
            String[] names = new String[macros.size()];
            for (int i = 0; i < macros.size(); i++)
                names[i] = macros.get(i).name;
            new AlertDialog.Builder(this)
                    .setTitle(t("Macro tile ", "تایل ماکرو ") + slot)
                    .setItems(names, (d, which) -> {
                        setTileBound(this, slot, macros.get(which).id);
                        show();
                    })
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }

        private void addTile(int slot) {
            confirmExternal(t("Add tile to the QS panel?",
                    "تایل به پنل اضافه شود؟"), () -> {
                boolean ok;
                if (slot <= 8) ok = V7Components.requestAddTile(this, slot);
                else ok = requestAddTile9(this, slot);
                toast(ok ? t("Tile request sent", "درخواست تایل فرستاده شد")
                        : t("Add it from the QS edit screen",
                                "از ویرایش تنظیمات سریع اضافه کنید"));
            });
        }

        private void widgetsSection() {
            content.addView(sectionTitle(t("Home-screen widgets (9 types)",
                    "ویجت‌های صفحه اصلی (۹ نوع)")));
            String[][] types = {
                    {"ButtonWidget", t("Button (run macro)",
                            "دکمه (اجرای ماکرو)")},
                    {"ToggleWidget", t("Toggle (macro + state)",
                            "کلید (ماکرو + وضعیت)")},
                    {"ListWidget", t("Macro list", "فهرست ماکروها")},
                    {"SliderWidget", t("Slider (variable ±)",
                            "لغزنده (متغیر ±)")},
                    {"ProgressWidget", t("Progress (variable)",
                            "پیشرفت (متغیر)")},
                    {"TextWidget", t("Text / variable value",
                            "متن / مقدار متغیر")},
                    {"ClockWidget", t("Clock", "ساعت")},
                    {"ImageWidget", t("Image / wallpaper",
                            "تصویر / پس‌زمینه")}};
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            for (String[] type : types) {
                int placed = 0;
                try {
                    Class<?> cls = Class.forName(
                            "com.mdauto." + (type[0].endsWith("Widget")
                                    && isV9Widget(type[0])
                                    ? "V9Screens$" + type[0]
                                    : "V7Components$" + type[0]));
                    placed = mgr.getAppWidgetIds(
                            new ComponentName(this, cls)).length;
                } catch (Exception ignored) {}
                LinearLayout card = card();
                card.addView(text(type[1], 15, pal.text, true));
                card.addView(text(placed + " " + t("placed", "قرارگرفته"),
                        12, pal.muted, false));
                content.addView(card);
            }
            content.addView(text(t(
                    "Plus the legacy macro widget. Long-press the home "
                            + "screen → Widgets → MDAuto to place one; "
                            + "each new widget opens its configure screen.",
                    "به‌علاوه ویجت قدیمی ماکرو. صفحه اصلی را نگه دارید ← "
                            + "ویجت‌ها ← MDAuto؛ هر ویجت جدید صفحه تنظیم "
                            + "خود را باز می‌کند."), 12, pal.muted, false));
            content.addView(rowOf(
                    button(t("Refresh all widgets",
                            "به‌روزرسانی همه ویجت‌ها"), true, v -> {
                        V7Components.refreshWidgets(this);
                        refreshV9Widgets(this);
                        toast(t("Widgets refreshed",
                                "ویجت‌ها به‌روز شدند"));
                    }),
                    button(t("Widget settings", "تنظیمات ویجت"), false,
                            v -> {
                                Intent i = prefsIntent(this);
                                i.putExtra("v9_section", "widgets_tiles");
                                startActivity(i);
                            })));
        }

        private boolean isV9Widget(String name) {
            return name.equals("SliderWidget")
                    || name.equals("ProgressWidget")
                    || name.equals("TextWidget")
                    || name.equals("ClockWidget")
                    || name.equals("ImageWidget");
        }

        private void shortcutsSection() {
            content.addView(sectionTitle(t("App shortcuts",
                    "میان‌برهای برنامه")));
            content.addView(text(t(
                    "3 static shortcuts (macros, terminal, dashboard) + "
                            + "dynamic shortcuts for favourite macros + "
                            + "pinned shortcuts per macro.",
                    "۳ میان‌بر ثابت (ماکروها، ترمینال، داشبورد) + میان‌بر "
                            + "پویا برای علاقه‌مندی‌ها + میان‌بر سنجاقی."),
                    12, pal.muted, false));
            content.addView(rowOf(
                    button(t("Publish dynamic shortcuts",
                            "انتشار میان‌برهای پویا"), true, v -> {
                        int n = publishShortcuts(this);
                        toast(n + " " + t("shortcuts published",
                                "میان‌بر منتشر شد"));
                    }),
                    button(t("Pin a macro…", "سنجاق ماکرو…"), false,
                            v -> pinMacro())));
        }

        private void pinMacro() {
            List<Macro> macros = new ArrayList<>();
            for (Macro m : Store.load(this))
                if (!"block".equals(m.kind)) macros.add(m);
            String[] names = new String[macros.size()];
            for (int i = 0; i < macros.size(); i++)
                names[i] = macros.get(i).name;
            new AlertDialog.Builder(this)
                    .setTitle(t("Pin shortcut", "سنجاق میان‌بر"))
                    .setItems(names, (d, which) -> toast(
                            requestPinnedShortcut(this, macros.get(which))
                                    ? t("Shortcut requested",
                                            "میان‌بر درخواست شد")
                                    : t("Pinned shortcuts unsupported",
                                            "میان‌بر سنجاقی پشتیبانی نمی‌شود")))
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }
    }

    static boolean requestAddTile9(Context ctx, int slot) {
        if (Build.VERSION.SDK_INT < 33) return false;
        try {
            android.app.StatusBarManager sbm =
                    (android.app.StatusBarManager) ctx.getSystemService(
                            Context.STATUS_BAR_SERVICE);
            if (sbm == null) return false;
            String bound = tileBound(ctx, slot);
            CharSequence label = bound == null || bound.trim().isEmpty()
                    ? "MDAuto macro " + slot : bound;
            int iconRes = resId(ctx, "drawable", "ic_tile");
            Icon icon = Icon.createWithResource(ctx, iconRes != 0
                    ? iconRes : android.R.drawable.ic_dialog_info);
            sbm.requestAddTileService(new ComponentName(ctx,
                    tileClass9(slot)), label, icon, r -> r.run(),
                    result -> { });
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // ---- QS tiles 9-14 --------------------------------------------------
    public abstract static class MacroTile9Base extends TileService {
        protected abstract int slot();

        @Override public void onStartListening() {
            super.onStartListening();
            updateUi();
        }

        @Override public void onTileAdded() {
            super.onTileAdded();
            updateUi();
        }

        private void updateUi() {
            Tile tile = getQsTile();
            if (tile == null) return;
            int slot = slot();
            String bound = tileBound(this, slot);
            Macro m = bound == null || bound.trim().isEmpty() ? null
                    : Store.byNameOrId(this, bound);
            String prefix = string(this, "v9_tile_label_prefix");
            String label = (prefix == null ? "" : prefix)
                    + (m != null ? m.name : "MDAuto macro " + slot);
            tile.setLabel(label);
            if (Build.VERSION.SDK_INT >= 29)
                tile.setSubtitle(m == null
                        ? tr(this, "Not configured", "تنظیم نشده")
                        : "MDAuto");
            String state = getSharedPreferences("v7components",
                    Context.MODE_PRIVATE)
                    .getString("tile_state_" + slot, "");
            tile.setState("on".equals(state) ? Tile.STATE_ACTIVE
                    : m == null ? Tile.STATE_UNAVAILABLE
                    : Tile.STATE_INACTIVE);
            tile.updateTile();
        }

        @Override public void onClick() {
            super.onClick();
            int slot = slot();
            if (bool(this, "v9_tile_vibrate")) vibrate(this, 40);
            String bound = tileBound(this, slot);
            Macro m = bound == null || bound.trim().isEmpty() ? null
                    : Store.byNameOrId(this, bound);
            if (bool(this, "v9_tile_confirm") || m == null) {
                Intent i = new Intent(this, WidgetsTilesActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                collapseAndStart(i);
                return;
            }
            runMacro9(this, m, "tile");
            Map<String, String> vars = new HashMap<>();
            vars.put("tile_slot", String.valueOf(slot));
            Engine.fireText(this, "tile_tapped", "tile" + slot, vars);
            if (bool(this, "v9_tile_state_sync")) {
                getSharedPreferences("v7components", Context.MODE_PRIVATE)
                        .edit().putString("tile_state_" + slot, "on")
                        .apply();
                Tile tile = getQsTile();
                if (tile != null) {
                    tile.setState(Tile.STATE_ACTIVE);
                    tile.updateTile();
                }
            }
            if (bool(this, "v9_tile_toast"))
                Toast.makeText(this, "MDAuto: " + m.name,
                        Toast.LENGTH_SHORT).show();
            if (bool(this, "v9_notif_on_tile"))
                notify9(this, tr(this, "Tile tapped", "تایل لمس شد"),
                        bool(this, "v9_notif_show_macro_name")
                                ? m.name : "tile " + slot);
        }

        private void collapseAndStart(Intent i) {
            try {
                if (Build.VERSION.SDK_INT >= 34) {
                    PendingIntent pi = PendingIntent.getActivity(this, 0, i,
                            PendingIntent.FLAG_UPDATE_CURRENT
                                    | PendingIntent.FLAG_IMMUTABLE);
                    startActivityAndCollapse(pi);
                } else startActivityAndCollapse(i);
            } catch (Exception e) {
                try { startActivity(i); } catch (Exception ignored) {}
            }
        }
    }

    public static class Tile9 extends MacroTile9Base {
        @Override protected int slot() { return 9; } }
    public static class Tile10 extends MacroTile9Base {
        @Override protected int slot() { return 10; } }
    public static class Tile11 extends MacroTile9Base {
        @Override protected int slot() { return 11; } }
    public static class Tile12 extends MacroTile9Base {
        @Override protected int slot() { return 12; } }
    public static class Tile13 extends MacroTile9Base {
        @Override protected int slot() { return 13; } }
    public static class Tile14 extends MacroTile9Base {
        @Override protected int slot() { return 14; } }

    // ==================================================================
    // 11. New widgets: slider / progress / text / clock / image
    // ==================================================================

    static final String ACTION_WIDGET9 = "com.mdauto.V9_WIDGET";
    static final String WIDGET_PREFS = "v9widgets";

    static SharedPreferences widgetPrefs(Context ctx) {
        return ctx.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE);
    }

    static String widgetCfg(Context ctx, int id, String key, String def) {
        return widgetPrefs(ctx).getString(key + "_" + id, def);
    }

    public static void refreshV9Widgets(Context ctx) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            Class<?>[] classes = {SliderWidget.class, ProgressWidget.class,
                    TextWidget.class, ClockWidget.class, ImageWidget.class};
            for (Class<?> cls : classes) {
                int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, cls));
                for (int id : ids) updateWidget(ctx, mgr, cls, id);
            }
        } catch (Exception ignored) {}
    }

    static void scheduleWidgetRefresh(Context ctx) {
        try {
            AlarmManager am = (AlarmManager)
                    ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent i = new Intent(ctx, WidgetRefreshReceiver.class);
            i.setAction("com.mdauto.V9_WIDGET_REFRESH");
            PendingIntent pi = PendingIntent.getBroadcast(ctx, 9300, i,
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | PendingIntent.FLAG_IMMUTABLE);
            am.cancel(pi);
            long interval = Math.max(5,
                    integer(ctx, "v9_widget_refresh_min")) * 60_000L;
            long first = System.currentTimeMillis() + interval;
            if (bool(ctx, "v9_adv_alarm_exact")
                    && Build.VERSION.SDK_INT >= 23) {
                try {
                    am.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP, first, pi);
                    return;
                } catch (Exception ignored) {}
            }
            am.setInexactRepeating(AlarmManager.RTC, first, interval, pi);
        } catch (Exception ignored) {}
    }

    public static class WidgetRefreshReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context ctx, Intent intent) {
            refreshV9Widgets(ctx);
            V7Components.refreshWidgets(ctx);
            scheduleWidgetRefresh(ctx);
        }
    }

    private static PendingIntent widgetIntent(Context ctx, Class<?> cls,
                                              int id, String action) {
        Intent i = new Intent(ctx, cls);
        i.setAction(ACTION_WIDGET9);
        i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        i.putExtra("v9_action", action);
        i.setData(Uri.parse("mdauto://v9widget/" + id + "/" + action));
        return PendingIntent.getBroadcast(ctx, id * 37 + action.hashCode(),
                i, PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);
    }

    private static RemoteViews baseViews(Context ctx, String layout) {
        int layoutId = resId(ctx, "layout", layout);
        RemoteViews views = new RemoteViews(ctx.getPackageName(), layoutId);
        int bgId = resId(ctx, "id", "v9w_bg");
        if (bgId != 0)
            views.setInt(bgId, "setBackgroundColor",
                    bool(ctx, "v9_widget_dark_bg")
                            ? 0xFF182028 : 0xFFF2F5F7);
        return views;
    }

    private static void styleText(Context ctx, RemoteViews views,
                                  String idName, float baseSp) {
        int id = resId(ctx, "id", idName);
        if (id == 0) return;
        float scale = integer(ctx, "v9_widget_text_size") / 100f;
        views.setFloat(id, "setTextSize", baseSp * scale);
        views.setTextColor(id, bool(ctx, "v9_widget_dark_bg")
                ? 0xFFEDF2F4 : 0xFF14202A);
    }

    private static void setLabel(Context ctx, RemoteViews views,
                                 String text) {
        int id = resId(ctx, "id", "v9w_label");
        if (id == 0) return;
        views.setViewVisibility(id, bool(ctx, "v9_widget_show_label")
                ? View.VISIBLE : View.GONE);
        views.setTextViewText(id, text);
        styleText(ctx, views, "v9w_label", 12f);
    }

    private static double varNumber(Context ctx, String name, double def) {
        try {
            String v = Vars.get(ctx, name);
            return v == null || v.trim().isEmpty() ? def
                    : Double.parseDouble(v.trim());
        } catch (Exception e) {
            return def;
        }
    }

    static void updateWidget(Context ctx, AppWidgetManager mgr,
                             Class<?> cls, int id) {
        try {
            RemoteViews views;
            if (cls == SliderWidget.class) views = sliderViews(ctx, id);
            else if (cls == ProgressWidget.class)
                views = progressViews(ctx, id);
            else if (cls == TextWidget.class) views = textViews(ctx, id);
            else if (cls == ClockWidget.class) views = clockViews(ctx, id);
            else views = imageViews(ctx, id);
            mgr.updateAppWidget(id, views);
        } catch (Exception ignored) {}
    }

    private static RemoteViews sliderViews(Context ctx, int id) {
        RemoteViews views = baseViews(ctx, "widget9_slider_layout");
        String var = widgetCfg(ctx, id, "var", "level");
        double max = parseCfg(widgetCfg(ctx, id, "max", "100"), 100);
        double value = varNumber(ctx, var, 0);
        setLabel(ctx, views, var + " = " + trimNum(value));
        int bar = resId(ctx, "id", "v9w_bar");
        if (bar != 0) views.setProgressBar(bar, (int) max,
                (int) Math.max(0, Math.min(max, value)), false);
        int minus = resId(ctx, "id", "v9w_minus");
        int plus = resId(ctx, "id", "v9w_plus");
        if (minus != 0) views.setOnClickPendingIntent(minus,
                widgetIntent(ctx, SliderWidget.class, id, "minus"));
        if (plus != 0) views.setOnClickPendingIntent(plus,
                widgetIntent(ctx, SliderWidget.class, id, "plus"));
        return views;
    }

    private static RemoteViews progressViews(Context ctx, int id) {
        RemoteViews views = baseViews(ctx, "widget9_progress_layout");
        String var = widgetCfg(ctx, id, "var", "progress");
        double max = parseCfg(widgetCfg(ctx, id, "max",
                String.valueOf(integer(ctx, "v9_widget_progress_max"))),
                100);
        double value = varNumber(ctx, var, 0);
        int pct = max <= 0 ? 0
                : (int) Math.round(100 * value / max);
        setLabel(ctx, views, var + " · " + pct + "%");
        int bar = resId(ctx, "id", "v9w_bar");
        if (bar != 0) views.setProgressBar(bar, (int) max,
                (int) Math.max(0, Math.min(max, value)), false);
        int root = resId(ctx, "id", "v9w_bg");
        if (root != 0) views.setOnClickPendingIntent(root,
                widgetIntent(ctx, ProgressWidget.class, id, "tap"));
        return views;
    }

    private static RemoteViews textViews(Context ctx, int id) {
        RemoteViews views = baseViews(ctx, "widget9_text_layout");
        String var = widgetCfg(ctx, id, "var", "");
        String text = widgetCfg(ctx, id, "text", "MDAuto");
        String value = var.isEmpty() ? text
                : Vars.substitute(ctx, text.isEmpty()
                        ? "{" + var + "}" : text, null);
        int tv = resId(ctx, "id", "v9w_text");
        if (tv != 0) {
            views.setTextViewText(tv, value);
            styleText(ctx, views, "v9w_text", 18f);
        }
        setLabel(ctx, views, var.isEmpty() ? "MDAuto" : var);
        int root = resId(ctx, "id", "v9w_bg");
        if (root != 0) views.setOnClickPendingIntent(root,
                widgetIntent(ctx, TextWidget.class, id, "tap"));
        return views;
    }

    private static RemoteViews clockViews(Context ctx, int id) {
        RemoteViews views = baseViews(ctx, "widget9_clock_layout");
        String format = widgetCfg(ctx, id, "format", "HH:mm");
        int clock = resId(ctx, "id", "v9w_clock");
        if (clock != 0) {
            views.setCharSequence(clock, "setFormat24Hour", format);
            views.setCharSequence(clock, "setFormat12Hour", format);
            styleText(ctx, views, "v9w_clock", 30f);
        }
        setLabel(ctx, views, new SimpleDateFormat(
                string(ctx, "v9_ui_date_format"), Locale.US)
                .format(new Date()));
        int root = resId(ctx, "id", "v9w_bg");
        if (root != 0) views.setOnClickPendingIntent(root,
                widgetIntent(ctx, ClockWidget.class, id, "tap"));
        return views;
    }

    private static RemoteViews imageViews(Context ctx, int id) {
        RemoteViews views = baseViews(ctx, "widget9_image_layout");
        String image = widgetCfg(ctx, id, "image", "");
        if (image.isEmpty())
            image = ctx.getSharedPreferences(UI_PREFS,
                    Context.MODE_PRIVATE)
                    .getString("v8_pick_wallpaper", "");
        int iv = resId(ctx, "id", "v9w_image");
        int drawable = image == null || image.isEmpty() ? 0
                : resId(ctx, "drawable", image);
        if (iv != 0 && drawable != 0)
            views.setImageViewResource(iv, drawable);
        setLabel(ctx, views, image == null ? "" : image);
        int root = resId(ctx, "id", "v9w_bg");
        if (root != 0) views.setOnClickPendingIntent(root,
                widgetIntent(ctx, ImageWidget.class, id, "tap"));
        return views;
    }

    private static double parseCfg(String s, double def) {
        try { return Double.parseDouble(s.trim()); }
        catch (Exception e) { return def; }
    }

    private static String trimNum(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v)
                : String.valueOf(v);
    }

    /** Shared widget behaviour: tap action, slider steps, cleanup. */
    public abstract static class Widget9Base extends AppWidgetProvider {
        @Override public void onUpdate(Context ctx, AppWidgetManager mgr,
                                       int[] ids) {
            for (int id : ids) updateWidget(ctx, mgr, getClass(), id);
            scheduleWidgetRefresh(ctx);
        }

        @Override public void onDeleted(Context ctx, int[] ids) {
            SharedPreferences.Editor e = widgetPrefs(ctx).edit();
            for (int id : ids)
                for (String key : new String[]{"var", "text", "max",
                        "step", "format", "image", "macro"})
                    e.remove(key + "_" + id);
            e.apply();
        }

        @Override public void onReceive(Context ctx, Intent intent) {
            super.onReceive(ctx, intent);
            if (!ACTION_WIDGET9.equals(intent.getAction())) return;
            int id = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID);
            String action = intent.getStringExtra("v9_action");
            if (id == AppWidgetManager.INVALID_APPWIDGET_ID
                    || action == null) return;
            if ("plus".equals(action) || "minus".equals(action)) {
                String var = widgetCfg(ctx, id, "var", "level");
                double step = parseCfg(widgetCfg(ctx, id, "step",
                        String.valueOf(integer(ctx,
                                "v9_widget_slider_step"))), 5);
                double max = parseCfg(widgetCfg(ctx, id, "max", "100"),
                        100);
                double value = varNumber(ctx, var, 0)
                        + ("plus".equals(action) ? step : -step);
                value = Math.max(0, Math.min(max, value));
                Vars.set(ctx, var, trimNum(value));
                Map<String, String> vars = new HashMap<>();
                vars.put("widget_id", String.valueOf(id));
                vars.put("widget_var", var);
                vars.put("widget_value", trimNum(value));
                Engine.fireText(ctx, "widget_pressed",
                        "slider:" + var, vars);
                refreshV9Widgets(ctx);
                return;
            }
            // tap
            String tap = string(ctx, "v9_widget_tap_action");
            String macroRef = widgetCfg(ctx, id, "macro", "");
            if ("open".equals(tap)) {
                Intent open = new Intent(ctx, MainActivity.class);
                open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(open);
            } else if ("refresh".equals(tap)) {
                refreshV9Widgets(ctx);
            } else {
                Macro m = macroRef.isEmpty() ? null
                        : Store.byNameOrId(ctx, macroRef);
                if (m != null) runMacro9(ctx, m, "widget");
                else {
                    Map<String, String> vars = new HashMap<>();
                    vars.put("widget_id", String.valueOf(id));
                    Engine.fireText(ctx, "widget_pressed",
                            "widget" + id, vars);
                }
            }
            if (bool(ctx, "v9_notif_on_widget"))
                notify9(ctx, tr(ctx, "Widget tapped", "ویجت لمس شد"),
                        bool(ctx, "v9_notif_show_macro_name")
                                && !macroRef.isEmpty() ? macroRef
                                : "widget " + id);
            refreshV9Widgets(ctx);
        }
    }

    public static class SliderWidget extends Widget9Base {}
    public static class ProgressWidget extends Widget9Base {}
    public static class TextWidget extends Widget9Base {}
    public static class ClockWidget extends Widget9Base {}
    public static class ImageWidget extends Widget9Base {}

    /** Configure activity for the five v9 widget types. The widget
     *  type arrives as extra "v9_widget_type" from the provider info
     *  (configure activity is shared; type is inferred from the
     *  provider class of the widget id when possible). */
    public static class WidgetConfigActivity extends Base9 {
        private int widgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
        private String type = "text";

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            setResult(RESULT_CANCELED);
            widgetId = getIntent().getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID);
            String extra = getIntent().getStringExtra("v9_widget_type");
            if (extra != null) type = extra;
            else type = inferType();
            if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
                finish();
                return;
            }
            show();
        }

        private String inferType() {
            try {
                AppWidgetManager mgr = AppWidgetManager.getInstance(this);
                android.appwidget.AppWidgetProviderInfo info =
                        mgr.getAppWidgetInfo(widgetId);
                if (info != null) {
                    String cls = info.provider.getClassName();
                    if (cls.endsWith("SliderWidget")) return "slider";
                    if (cls.endsWith("ProgressWidget")) return "progress";
                    if (cls.endsWith("ClockWidget")) return "clock";
                    if (cls.endsWith("ImageWidget")) return "image";
                }
            } catch (Exception ignored) {}
            return "text";
        }

        private EditText cfgField(String label, String key, String def) {
            content.addView(sectionTitle(label));
            EditText e = new EditText(this);
            e.setText(widgetCfg(this, widgetId, key, def));
            e.setTextColor(pal.text);
            e.setBackground(rounded(pal.card, 10));
            e.setPadding(dp(12), dp(10), dp(12), dp(10));
            e.setTag(key);
            content.addView(e);
            fields.add(e);
            return e;
        }

        private final List<EditText> fields = new ArrayList<>();

        private void show() {
            scaffold(t("Configure widget", "تنظیم ویجت") + " · " + type);
            fields.clear();
            switch (type) {
                case "slider":
                    cfgField(t("Variable", "متغیر"), "var", "level");
                    cfgField(t("Maximum", "حداکثر"), "max", "100");
                    cfgField(t("Step", "گام"), "step",
                            String.valueOf(integer(this,
                                    "v9_widget_slider_step")));
                    break;
                case "progress":
                    cfgField(t("Variable", "متغیر"), "var", "progress");
                    cfgField(t("Maximum", "حداکثر"), "max",
                            String.valueOf(integer(this,
                                    "v9_widget_progress_max")));
                    cfgField(t("Macro on tap (optional)",
                            "ماکرو هنگام لمس (اختیاری)"), "macro", "");
                    break;
                case "clock":
                    cfgField(t("Time format", "قالب ساعت"), "format",
                            "HH:mm");
                    cfgField(t("Macro on tap (optional)",
                            "ماکرو هنگام لمس (اختیاری)"), "macro", "");
                    break;
                case "image":
                    cfgField(t("Image drawable name", "نام تصویر"),
                            "image", "");
                    cfgField(t("Macro on tap (optional)",
                            "ماکرو هنگام لمس (اختیاری)"), "macro", "");
                    imagePicker();
                    break;
                default:
                    cfgField(t("Text (magic text works)",
                            "متن (متن جادویی کار می‌کند)"), "text",
                            "MDAuto");
                    cfgField(t("Variable (optional)", "متغیر (اختیاری)"),
                            "var", "");
                    cfgField(t("Macro on tap (optional)",
                            "ماکرو هنگام لمس (اختیاری)"), "macro", "");
                    break;
            }
            if (!"slider".equals(type)) macroPicker();
            if ("slider".equals(type) || "progress".equals(type)
                    || "text".equals(type)) variablePicker();
            content.addView(wideButton(t("Save widget", "ذخیره ویجت"), true,
                    v -> save()));
        }

        private void imagePicker() {
            content.addView(sectionTitle(t("Pick image (scans wp_* + ic_*)",
                    "انتخاب تصویر")));
            List<String> names = new ArrayList<>();
            names.addAll(drawableNames(this, "wp_"));
            names.addAll(drawableNames(this, "ic_"));
            LinearLayout chips = chipRow();
            int shown = 0;
            for (String name : names) {
                if (++shown > 60) break;
                final String n = name;
                chips.addView(chip(n, false, v -> {
                    for (EditText e : fields)
                        if ("image".equals(e.getTag())) e.setText(n);
                }));
            }
        }

        private void macroPicker() {
            content.addView(sectionTitle(t("Pick macro", "انتخاب ماکرو")));
            LinearLayout chips = chipRow();
            for (Macro m : Store.load(this)) {
                if ("block".equals(m.kind)) continue;
                final Macro macro = m;
                chips.addView(chip(m.name, false, v -> {
                    for (EditText e : fields)
                        if ("macro".equals(e.getTag()))
                            e.setText(macro.id);
                }));
            }
        }

        private void variablePicker() {
            content.addView(sectionTitle(t("Pick variable",
                    "انتخاب متغیر")));
            boolean hide = bool(this, "v9_priv_hide_var_values");
            LinearLayout chips = chipRow();
            for (Map.Entry<String, String> e : Vars.all(this).entrySet()) {
                final String name = e.getKey();
                String label = hide ? name
                        : name + "=" + e.getValue();
                chips.addView(chip(label, false, v -> {
                    for (EditText f : fields)
                        if ("var".equals(f.getTag())) f.setText(name);
                }));
            }
        }

        private void save() {
            SharedPreferences.Editor e = widgetPrefs(this).edit();
            for (EditText f : fields)
                e.putString(f.getTag() + "_" + widgetId,
                        f.getText().toString().trim());
            e.apply();
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            Class<?> cls = "slider".equals(type) ? SliderWidget.class
                    : "progress".equals(type) ? ProgressWidget.class
                    : "clock".equals(type) ? ClockWidget.class
                    : "image".equals(type) ? ImageWidget.class
                    : TextWidget.class;
            updateWidget(this, mgr, cls, widgetId);
            scheduleWidgetRefresh(this);
            Intent result = new Intent();
            result.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
            setResult(RESULT_OK, result);
            finish();
        }
    }
}
