package com.mdauto;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MDAuto v12 module D1: deepened typed configuration for the most
 * compressed partial triggers / actions / constraints.
 *
 * Pattern studied from the deep audit (audit-part-b-capabilities.md,
 * reference config-field names) and the decompiled reference schemas;
 * all labels, option tokens and code here are MDAuto's own. Nothing is
 * copied.
 *
 * How it fits the existing model (ItemConfig / ConfigDialog studied,
 * not edited):
 *  - Every deepened schema starts with the item's existing ItemConfig
 *    fields, unchanged and in the same order, so the positional
 *    param / param2 format the engine already parses is preserved.
 *  - The richer fields are appended as "extra" fields. They encode
 *    into param as a suffix block:  "\n#v12#key=value;key2=value2"
 *    (first extra field joiner = MARKER, later joiners = ";", each
 *    field prefix = "key="). ItemConfig.Schema.encode/decode handle
 *    this directly, so ConfigDialog only needs its schemaFor call
 *    pointed at V12Config.schemaFor (integrator hook 1).
 *  - Empty extras encode to nothing: an item edited without touching
 *    the new fields keeps a byte-identical param (except slider
 *    extras, whose widget always yields their default, which equals
 *    today's behaviour).
 *  - Old macros (no marker) decode with all extras empty.
 *  - INTEGRATOR HOOK 2 (required before shipping): the engine must
 *    strip the suffix before parsing param, and may then honour the
 *    extras via extra()/extras(). One line at each dispatch entry:
 *      param = V12Config.stripExtras(param);
 *    in Engine action dispatch, Engine.evalConstraint and the
 *    MonitorService trigger matcher. Until that hook lands, extras
 *    are stored and editable but the suffix would reach the old
 *    parsers, so do not enable the ConfigDialog hook without it.
 *  - Extra values must not contain ';' or the marker sequence;
 *    selects / sliders / toggles / pickers are safe by construction,
 *    free-text extras carry that note in their hint.
 */
public final class V12Config {
    private V12Config() {}

    public static final String MARKER = "\n#v12#";

    private static final Map<String, ItemConfig.Schema> REGISTRY =
            new LinkedHashMap<>();
    private static final Map<String, List<ItemConfig.Field>> EXTRAS =
            new LinkedHashMap<>();

    // ---- extra-field factories (target always PARAM, see header) ----
    private static ItemConfig.Field x(String key,
            ItemConfig.FieldType type, String label) {
        ItemConfig.Field f = new ItemConfig.Field(key, type,
                ItemConfig.PARAM, label);
        f.hintEn = "Extra option (v12); empty = current behaviour";
        return f;
    }
    private static ItemConfig.Field tx(String k, String l) {
        return x(k, ItemConfig.FieldType.TEXT, l)
                .hint("Extra option (v12); no ';' character");
    }
    private static ItemConfig.Field num(String k, String l,
            double lo, double hi) {
        return x(k, ItemConfig.FieldType.NUMBER, l).range(lo, hi, 1);
    }
    private static ItemConfig.Field sld(String k, String l,
            double lo, double hi, String def) {
        return x(k, ItemConfig.FieldType.SLIDER, l)
                .range(lo, hi, 1).def(def);
    }
    private static ItemConfig.Field tog(String k, String l) {
        return x(k, ItemConfig.FieldType.TOGGLE, l)
                .toggleValues("on", "off");
    }
    private static ItemConfig.Field one(String k, String l,
            String... o) {
        return x(k, ItemConfig.FieldType.SINGLE_PICKER, l).opts(o);
    }
    private static ItemConfig.Field many(String k, String l,
            String... o) {
        return x(k, ItemConfig.FieldType.MULTI_PICKER, l).opts(o);
    }
    private static ItemConfig.Field app(String k, String l) {
        return x(k, ItemConfig.FieldType.APP_PICKER, l);
    }
    private static ItemConfig.Field contact(String k, String l) {
        return x(k, ItemConfig.FieldType.CONTACT_PICKER, l);
    }
    private static ItemConfig.Field file(String k, String l) {
        return x(k, ItemConfig.FieldType.FILE_PICKER, l);
    }
    private static ItemConfig.Field color(String k, String l) {
        return x(k, ItemConfig.FieldType.COLOR_PICKER, l);
    }
    private static ItemConfig.Field var(String k, String l) {
        return x(k, ItemConfig.FieldType.VARIABLE, l);
    }
    private static ItemConfig.Field macro(String k, String l) {
        return x(k, ItemConfig.FieldType.MACRO_PICKER, l);
    }

    private static final String[] MATCH =
            {"", "contains", "exact", "regex"};
    private static final String[] MECH =
            {"", "auto", "root", "shizuku", "adb", "panel"};
    private static final String[] AREA =
            {"", "full", "top", "bottom", "left", "right", "center"};
    private static final String[] FLASH = {"", "auto", "on", "off"};

    private static void reg(int kind, String id,
            ItemConfig.Field... extras) {
        ItemConfig.Schema base = ItemConfig.schemaFor(kind, id);
        List<ItemConfig.Field> all =
                new ArrayList<>(base.fields);
        List<ItemConfig.Field> ex = new ArrayList<>();
        for (int i = 0; i < extras.length; i++) {
            ItemConfig.Field f = extras[i];
            f.joiner = i == 0 ? MARKER : ";";
            f.prefix = f.key + "=";
            ex.add(f);
            all.add(f);
        }
        REGISTRY.put(kind + ":" + id, new ItemConfig.Schema(
                kind, id, true, all.toArray(new ItemConfig.Field[0])));
        EXTRAS.put(kind + ":" + id, ex);
    }
    private static void T(String id, ItemConfig.Field... f) {
        reg(ItemConfig.TRIGGER, id, f);
    }
    private static void A(String id, ItemConfig.Field... f) {
        reg(ItemConfig.ACTION, id, f);
    }
    private static void C(String id, ItemConfig.Field... f) {
        reg(ItemConfig.CONSTRAINT, id, f);
    }

    static {
        // ================= TRIGGERS (18) =================
        T("app_launched",
                tx("x_activity", "Activity class contains"),
                one("x_match", "Match mode", MATCH),
                tog("x_regex", "Use regex"),
                tog("x_ignore_case", "Ignore case"),
                app("x_exclude_apps", "Exclude apps").multi(),
                num("x_cooldown", "Cooldown", 0, 86400).unit("s"));
        T("clipboard_changed",
                one("x_match", "Match mode", MATCH),
                tog("x_regex", "Use regex"),
                tog("x_ignore_case", "Ignore case"),
                var("x_save_var", "Variable for clipboard text"),
                num("x_cooldown", "Cooldown", 0, 86400).unit("s"));
        T("email_received",
                one("x_source", "Mail source",
                        "", "imap", "pop3", "gmail", "poll"),
                contact("x_from", "From contains"),
                tx("x_subject", "Subject contains"),
                tx("x_body", "Body contains"),
                tog("x_regex", "Use regex"),
                tog("x_ignore_case", "Ignore case"),
                tog("x_mark_read", "Mark as read"),
                tog("x_use_alarm", "Wake with alarm"));
        T("file_opened",
                tx("x_types", "File extensions, comma-separated"),
                one("x_match", "Match mode", MATCH),
                tog("x_regex", "Use regex"),
                tog("x_ignore_case", "Ignore case"),
                var("x_save_var", "Variable for file info"),
                num("x_min_size", "Minimum size", 0, 1048576)
                        .unit("KB"));
        T("logcat_match",
                tx("x_component", "Component / tag contains"),
                one("x_level", "Minimum level", "", "verbose",
                        "debug", "info", "warn", "error"),
                tog("x_regex", "Use regex"),
                tog("x_ignore_case", "Ignore case"),
                var("x_save_var", "Variable for matched line"),
                num("x_cooldown", "Cooldown", 0, 86400).unit("s"));
        T("music_playing_changed",
                tog("x_all_streams", "All audio streams"),
                app("x_selected_apps", "Only these apps").multi(),
                tog("x_any_session", "Any media session"),
                var("x_save_var", "Variable for track info"));
        T("media_button_pressed",
                tog("x_cancel_press", "Cancel the press"),
                tog("x_pass_through", "Pass unhandled presses on"),
                num("x_double_press_ms", "Double-press window",
                        0, 5000).unit("ms"),
                var("x_save_var", "Variable for button name"));
        T("notification_button_pressed",
                num("x_id", "Notification id", 0, 1000000),
                app("x_app", "App"),
                one("x_match", "Match mode", MATCH),
                tog("x_collapse", "Collapse notification shade"));
        T("screenshot_content",
                tog("x_regex", "Use regex"),
                tog("x_ignore_case", "Ignore case"),
                tog("x_off_screen", "Also when screen is off"),
                app("x_apps", "Only these apps").multi(),
                tog("x_exclude", "Treat app list as exclusions"),
                tx("x_activity", "Only in activity containing"),
                one("x_area", "Screen area", AREA),
                var("x_save_var", "Variable for matched text"));
        T("activity_recognition_changed",
                sld("x_confidence", "Minimum confidence", 0, 100,
                        "50").unit("%"),
                tog("x_less_than", "Fire below confidence instead"),
                num("x_cooldown", "Cooldown", 0, 86400).unit("s"));
        T("sleep_detected",
                one("x_mode", "Event", "", "sleep", "wake"),
                sld("x_confidence", "Minimum confidence", 0, 100,
                        "50").unit("%"),
                var("x_save_var", "Variable for sleep info"));
        T("spotify_playback_changed",
                tx("x_artist", "Artist contains"),
                tx("x_album", "Album contains"),
                var("x_save_var", "Variable for track info"));
        T("keyboard_changed",
                app("x_app", "Only in app"),
                num("x_cooldown", "Cooldown", 0, 3600).unit("s"));
        T("volume_long_press",
                num("x_min_ms", "Minimum press", 0, 10000)
                        .unit("ms"),
                tog("x_pass_through", "Still change volume"),
                var("x_save_var", "Variable for direction"));
        T("hotspot_changed",
                tx("x_ssid", "Hotspot SSID contains"),
                num("x_client_count", "Minimum clients", 0, 64));
        T("android_auto_changed",
                var("x_save_var", "Variable for car-mode state"),
                num("x_cooldown", "Cooldown", 0, 86400).unit("s"));
        T("mcp_request",
                tx("x_tool", "Tool name"),
                tx("x_description", "Tool description"),
                tx("x_params", "Parameters, comma-separated"),
                tog("x_send_response", "Send a response"),
                tx("x_response", "Response text ({var} works)"));
        T("wear_event",
                tx("x_metric", "Metric name"),
                num("x_threshold", "Metric threshold",
                        -1000000, 1000000),
                sld("x_battery_below", "Watch battery below",
                        0, 100, "20").unit("%"),
                tx("x_resource", "Resource / complication name"));

        // ================= ACTIONS (27) =================
        A("notification",
                tx("x_title", "Title (empty = macro name)"),
                one("x_priority", "Priority", "", "low", "default",
                        "high", "max"),
                tx("x_channel", "Notification channel"),
                one("x_icon", "Icon", "", "default", "bolt", "bell",
                        "star", "moon", "sun", "heart", "list"),
                one("x_sound", "Sound", "", "none", "default",
                        "ringtone", "alarm", "chime_soft",
                        "notify_pop", "success", "warning"),
                tog("x_vibrate", "Vibrate"),
                tog("x_ongoing", "Ongoing (cannot swipe away)"),
                tog("x_auto_cancel", "Dismiss when tapped"),
                tog("x_big_text", "Expandable big text"),
                color("x_color", "Accent colour"),
                tx("x_button_label", "Button label"),
                macro("x_button_macro", "Macro the button runs"),
                num("x_timeout", "Auto-dismiss after", 0, 86400)
                        .unit("s"));
        A("http_request",
                one("x_method", "Method", "", "GET", "POST", "PUT",
                        "PATCH", "DELETE", "HEAD"),
                num("x_timeout", "Timeout", 1, 600).unit("s"),
                num("x_retry", "Retries on failure", 0, 10),
                tog("x_follow_redirects", "Follow redirects"),
                tog("x_verify_tls", "Verify TLS certificate"),
                tx("x_user_agent", "User-Agent"),
                var("x_save_status", "Variable for status code"),
                var("x_save_headers", "Variable for headers"));
        A("ui_click",
                one("x_match", "Match mode", "", "contains",
                        "exact", "regex", "id"),
                tog("x_ignore_case", "Ignore case"),
                num("x_index", "Which match (0 = first)", 0, 100),
                num("x_timeout", "Wait for it up to", 0, 120)
                        .unit("s"),
                tog("x_scroll_first", "Scroll to find it"),
                tog("x_long_press", "Long press instead of tap"),
                app("x_app", "Only in app"),
                var("x_save_var", "Variable for true/false"));
        A("floating_text",
                sld("x_size", "Text size", 10, 40, "16").unit("sp"),
                color("x_color", "Text colour"),
                color("x_bg", "Background colour"),
                one("x_position", "Position", "", "top", "center",
                        "bottom", "left", "right"),
                one("x_font", "Font", "", "default", "sans", "serif",
                        "mono"),
                sld("x_alpha", "Opacity", 10, 100, "100").unit("%"),
                num("x_duration", "Hide after", 0, 86400)
                        .unit("s"));
        A("scene_dialog",
                sld("x_width", "Width", 30, 100, "90").unit("%"),
                sld("x_height", "Height", 20, 100, "60").unit("%"),
                tog("x_dim", "Dim behind the scene"),
                tog("x_cancelable", "Back / outside tap cancels"),
                color("x_color", "Background colour"),
                one("x_font", "Font", "", "default", "sans", "serif",
                        "mono"),
                num("x_timeout", "Timeout", 0, 3600).unit("s"),
                var("x_timeout_var", "Variable for timed-out flag"));
        A("set_var",
                one("x_type", "Value type", "", "string", "int",
                        "decimal", "boolean"),
                tog("x_local", "Local to this macro"),
                tog("x_exclude_log", "Keep value out of the log"),
                tog("x_prompt", "Ask the user for the value"),
                tx("x_expression", "Expression ({var} works)"),
                num("x_random_min", "Random minimum",
                        -1000000, 1000000),
                num("x_random_max", "Random maximum",
                        -1000000, 1000000),
                num("x_increment", "Increment / decrement by",
                        -1000000, 1000000));
        A("ai_text",
                num("x_temperature_x10", "Temperature x10", 0, 20),
                num("x_max_tokens", "Maximum output tokens",
                        1, 100000),
                one("x_language", "Language", "", "fa", "en", "ar",
                        "de", "fr", "es"),
                tx("x_system", "System prompt"),
                num("x_timeout", "Timeout", 1, 600).unit("s"),
                var("x_save_stats", "Variable for usage stats"));
        A("ai_extended",
                one("x_aspect", "Aspect ratio", "", "1:1", "16:9",
                        "9:16", "4:3", "3:4"),
                one("x_image_size", "Image size", "", "512", "1024",
                        "2048"),
                one("x_format", "Output format", "", "png", "jpg",
                        "mp3", "wav", "mp4"),
                tx("x_voice", "Voice name"),
                num("x_duration", "Media duration", 1, 600)
                        .unit("s"),
                tog("x_wait", "Wait for completion"),
                num("x_timeout", "Timeout", 1, 3600).unit("s"),
                file("x_output_file", "Output file"),
                var("x_save_var", "Variable for result"));
        A("java_code",
                tog("x_block", "Block next action until done"),
                tog("x_background", "Run in background thread"),
                num("x_timeout", "Timeout", 1, 3600).unit("s"),
                var("x_save_console", "Variable for console output"));
        A("ocr_image",
                one("x_charset", "Character set", "", "latin",
                        "persian", "both"),
                one("x_flash", "Flash", FLASH),
                tog("x_front_camera", "Use front camera"),
                var("x_save_confidence",
                        "Variable for confidence"));
        A("read_qr",
                one("x_flash", "Flash", FLASH),
                tog("x_front_camera", "Use front camera"),
                tog("x_beep", "Beep on success"),
                num("x_timeout", "Timeout", 1, 600).unit("s"));
        A("check_pixel_color",
                tog("x_use_percent", "Coordinates are percent"),
                num("x_sample_area", "Sample area radius", 0, 100)
                        .unit("px"),
                var("x_save_location",
                        "Variable for matched x,y"));
        A("check_text_screenshot",
                one("x_match", "Match mode", MATCH),
                tog("x_regex", "Use regex"),
                tog("x_ignore_case", "Ignore case"),
                one("x_charset", "Character set", "", "latin",
                        "persian", "both"),
                one("x_area", "Screen area", AREA),
                var("x_save_location",
                        "Variable for text location"));
        A("check_image_screen",
                one("x_area", "Screen area", AREA),
                sld("x_scale", "Template scale", 25, 400, "100")
                        .unit("%"),
                num("x_timeout", "Keep checking up to", 0, 600)
                        .unit("s"),
                var("x_save_location",
                        "Variable for match location"));
        A("wifi_toggle",
                tx("x_ssid", "Connect to SSID"),
                one("x_mechanism", "Mechanism", MECH),
                tog("x_wait", "Wait until state is reached"));
        A("bluetooth_toggle",
                tx("x_device", "Device name contains"),
                tx("x_address", "Device address"),
                one("x_mechanism", "Mechanism", MECH),
                tog("x_wait", "Wait until state is reached"));
        A("set_hotspot",
                tog("x_turn_wifi_on", "Turn Wi-Fi on first"),
                one("x_mechanism", "Mechanism", "", "auto",
                        "legacy", "root", "shizuku"),
                one("x_band", "Band", "", "2.4", "5", "auto"));
        A("disable_app",
                app("x_apps", "More apps").multi(),
                tog("x_by_package", "Match by package name"),
                one("x_mechanism", "Mechanism", MECH));
        A("clear_app_data_privileged",
                app("x_apps", "More apps").multi(),
                tog("x_by_package", "Match by package name"),
                tog("x_also_cache", "Also clear cache only first"),
                one("x_mechanism", "Mechanism", MECH));
        A("restore_notifications",
                app("x_apps", "Only these apps").multi(),
                tog("x_exclude", "Treat app list as exclusions"),
                num("x_max_age", "Maximum age", 0, 10080)
                        .unit("min"));
        A("cancel_active_macro",
                tog("x_by_name", "Match macro by name"),
                tog("x_exclude_current",
                        "Exclude this running instance"));
        A("launch_shortcut",
                app("x_app", "Owning app"),
                tx("x_name", "Shortcut name contains"),
                tog("x_wait", "Wait for it to open"));
        A("pin_unlock",
                num("x_swipe_delay", "Swipe-up delay", 0, 10000)
                        .unit("ms"),
                num("x_digit_delay", "Delay between digits",
                        0, 5000).unit("ms"),
                tog("x_wake_first", "Wake screen first"));
        A("samsung_routine",
                one("x_mode", "Mode", "", "start", "stop",
                        "toggle"),
                tog("x_end_previous",
                        "End previous routine first"),
                tx("x_uuid", "Routine id (optional)"));
        A("mcp_respond",
                tog("x_is_error", "Mark response as error"),
                one("x_content_type", "Content type", "", "text",
                        "json"));
        A("wear_send",
                one("x_mode", "Mode", "", "notify", "prompt",
                        "dashboard", "complication"),
                tx("x_title", "Title"),
                tog("x_vibrate", "Vibrate watch"),
                sld("x_brightness", "Watch brightness", 0, 100,
                        "50").unit("%"),
                num("x_timeout", "Prompt timeout", 0, 3600)
                        .unit("s"),
                var("x_save_var", "Variable for watch reply"));
        A("terminate_running",
                tog("x_exclude_current",
                        "Exclude this running instance"),
                num("x_wait_ms", "Wait before terminating",
                        0, 60000).unit("ms"));

        // ================= CONSTRAINTS (14) =================
        C("clipboard_match",
                one("x_match", "Match mode", MATCH),
                tog("x_regex", "Use regex"),
                tog("x_ignore_case", "Ignore case"));
        C("hotspot_on",
                tog("x_check_clients", "Also check client count"),
                one("x_client_op", "Client count comparison", "",
                        ">=", "<=", "=="),
                num("x_client_count", "Client count", 0, 64));
        C("usb_tethering_on",
                tx("x_interface", "Interface name contains"));
        C("ambient_display_on",
                one("x_setting", "Ambient setting", "", "auto",
                        "always", "never"));
        C("keyboard_showing",
                app("x_app", "Only in app"));
        C("android_auto_connected",
                one("x_mode", "Mode", "", "car", "phone"));
        C("wear_connected",
                one("x_battery_op", "Watch battery comparison",
                        "", ">=", "<=", "=="),
                sld("x_battery", "Watch battery", 0, 100, "50")
                        .unit("%"));
        C("overlay_showing",
                tx("x_identifier", "Overlay identifier contains"),
                one("x_drawer_type", "Drawer type", "", "edge",
                        "app", "custom"));
        C("floating_text_showing",
                tx("x_identifier", "Floating text contains"));
        C("floating_button_showing",
                tx("x_identifier", "Button identifier contains"));
        C("speaking",
                tx("x_engine", "TTS engine contains"),
                one("x_language", "Language", "", "fa", "en", "ar",
                        "de", "fr", "es"));
        C("notification_present",
                tx("x_title", "Title contains"),
                tx("x_message", "Message contains"),
                one("x_match_title", "Title match mode", MATCH),
                one("x_match_message", "Message match mode", MATCH),
                tog("x_exact", "Exact match"),
                tog("x_regex", "Use regex"),
                tog("x_ignore_case", "Ignore case"),
                app("x_exclude_apps", "Exclude apps").multi(),
                tog("x_ignore_ongoing",
                        "Ignore ongoing notifications"));
        C("foreground_app",
                app("x_apps", "More apps").multi(),
                tog("x_by_package", "Match by package name"),
                one("x_mechanism", "Mechanism", "", "usage",
                        "accessibility", "root"),
                tog("x_exclude", "Treat app list as exclusions"));
        C("calendar_busy",
                tx("x_calendar", "Calendar name contains"),
                tx("x_detail", "Details contain"),
                one("x_availability", "Availability", "", "busy",
                        "free", "tentative"),
                tog("x_ignore_all_day", "Ignore all-day events"),
                tog("x_regex", "Use regex"),
                tog("x_ignore_case", "Ignore case"),
                num("x_advance_min", "Look ahead", 0, 10080)
                        .unit("min"));
    }

    // ---- registry access (integrator merges via schemaFor) ----

    /** Deepened schema if one exists, else the existing ItemConfig
     *  schema. Drop-in replacement for ItemConfig.schemaFor. */
    public static ItemConfig.Schema schemaFor(int kind, String id) {
        ItemConfig.Schema s = REGISTRY.get(
                kind + ":" + ItemConfig.baseType(id));
        return s != null ? s : ItemConfig.schemaFor(kind, id);
    }

    public static boolean hasDeep(int kind, String id) {
        return REGISTRY.containsKey(
                kind + ":" + ItemConfig.baseType(id));
    }

    public static int count() { return REGISTRY.size(); }

    public static int count(int kind) {
        int n = 0;
        for (ItemConfig.Schema s : REGISTRY.values())
            if (s.kind == kind) n++;
        return n;
    }

    public static List<String> ids(int kind) {
        List<String> out = new ArrayList<>();
        for (ItemConfig.Schema s : REGISTRY.values())
            if (s.kind == kind) out.add(s.id);
        return out;
    }

    /** Extra (deepened) fields only, empty for non-deepened items. */
    public static List<ItemConfig.Field> extraFields(int kind,
            String id) {
        List<ItemConfig.Field> ex = EXTRAS.get(
                kind + ":" + ItemConfig.baseType(id));
        return ex == null ? new ArrayList<ItemConfig.Field>() : ex;
    }

    public static int extraFieldCount() {
        int n = 0;
        for (List<ItemConfig.Field> ex : EXTRAS.values())
            n += ex.size();
        return n;
    }

    public static String summary() {
        return "V12Config: " + count() + " deepened items ("
                + count(ItemConfig.TRIGGER) + " triggers, "
                + count(ItemConfig.ACTION) + " actions, "
                + count(ItemConfig.CONSTRAINT) + " constraints), "
                + extraFieldCount() + " extra typed fields";
    }

    // ---- extras suffix: strip / read (engine hook) ----

    /** Param with the v12 extras suffix removed; safe on null and
     *  on params without a suffix (returned unchanged). */
    public static String stripExtras(String param) {
        if (param == null) return "";
        int at = param.indexOf(MARKER);
        if (at >= 0) return param.substring(0, at);
        if (param.startsWith("#v12#")) return "";
        return param;
    }

    /** Parsed extras map (empty when there is no suffix). */
    public static Map<String, String> extras(String param) {
        Map<String, String> out = new LinkedHashMap<>();
        if (param == null) return out;
        int at = param.indexOf(MARKER);
        String tail;
        if (at >= 0) tail = param.substring(at + MARKER.length());
        else if (param.startsWith("#v12#"))
            tail = param.substring("#v12#".length());
        else return out;
        for (String seg : tail.split(";", -1)) {
            int eq = seg.indexOf('=');
            if (eq > 0) out.put(seg.substring(0, eq),
                    seg.substring(eq + 1));
        }
        return out;
    }

    /** One extra value, or def when absent/empty. */
    public static String extra(String param, String key, String def) {
        String v = extras(param).get(key);
        return v == null || v.isEmpty() ? def : v;
    }

    public static boolean extraOn(String param, String key) {
        return "on".equals(extras(param).get(key));
    }

    public static int extraInt(String param, String key, int def) {
        try {
            return Integer.parseInt(extra(param, key, "").trim());
        } catch (Exception e) {
            return def;
        }
    }
}
