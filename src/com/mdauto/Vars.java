package com.mdauto;

import android.app.ActivityManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.location.Location;
import android.location.LocationManager;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.PowerManager;
import android.os.StatFs;
import android.os.SystemClock;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.util.DisplayMetrics;
import android.view.WindowManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TimeZone;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Global variables, persisted as JSON (flat name -> string map, v2 format).
 *
 *  v3 typed variables are encoded inside that same string map so v2 files and
 *  the v2 variables UI keep working unchanged:
 *    dictionary  value is a JSON object string   {"key":"value",...}
 *    array       value is a JSON array string    ["a","b",...]
 *    color       value is "#AARRGGBB" (or "#RRGGBB", normalised on set)
 *    boolean / integer / decimal / string are plain strings, detected by shape.
 *  Path syntax works everywhere a variable name is accepted:
 *    user.name   user.tags[0]   items[2]   user.tags.length
 *  Magic text: {name}, {name.key}, {name[0]}, {v=name} (global),
 *  {lv=name} (local/trigger var first), plus the system tokens in
 *  MAGIC_TOKENS. Unknown {names} are left untouched so shell/JSON braces
 *  survive. Original MDAuto code. */
public class Vars {
    private static final Pattern PAT = Pattern.compile(
            "\\{((?:v|lv)=)?([A-Za-z0-9_]+)((?:\\.[A-Za-z0-9_]+|\\[[^\\]]+\\])*)\\}");
    private static final Pattern COLOR = Pattern.compile("#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?");
    private static final Random RANDOM = new Random();

    /** Every system ("magic text") token the resolver understands, without
     *  braces. User variables and trigger variables shadow these names. */
    public static final String[] MAGIC_TOKENS = {
            // date / time (25)
            "date", "time", "datetime", "date_short", "time_short", "now",
            "now_seconds", "year", "month", "month_name", "month_short", "day",
            "day_name", "day_short", "day_of_week", "day_of_year",
            "week_of_year", "hour", "hour12", "minute", "second", "millis",
            "ampm", "timezone", "utc_offset",
            // battery (7) -> 32
            "battery", "battery_charging", "battery_status", "battery_health",
            "battery_temp", "battery_voltage", "battery_plugged",
            // device / app (10) -> 42
            "device_model", "device_manufacturer", "device_brand",
            "device_name", "android_version", "sdk_int", "build_id",
            "package_name", "app_version", "app_version_code",
            // network (9) -> 51
            "wifi_ssid", "wifi_connected", "wifi_ip", "wifi_signal",
            "wifi_speed", "network_type", "ip_address", "airplane_mode",
            "bluetooth_on",
            // location / sun (10) -> 61
            "latitude", "longitude", "location", "location_accuracy",
            "altitude", "speed_mps", "location_time", "sunrise", "sunset",
            "is_day",
            // clipboard / random (7) -> 68
            "clipboard", "clipboard_length", "random", "random_int",
            "random_float", "uuid", "random_color",
            // macro / trigger context (6, supplied via extras) -> 74
            "macro_name", "macro_id", "trigger_type", "loop_index",
            "loop_count", "loop_item",
            // system state (19) -> 93
            "screen_on", "screen_width", "screen_height", "screen_density",
            "brightness", "volume", "volume_max", "ringer_mode", "dnd_on",
            "free_storage_mb", "total_storage_mb", "free_ram_mb",
            "uptime_ms", "uptime_hours", "locale", "language", "country",
            "sim_operator", "foreground_app",
    };

    private static File file(Context c) { return new File(c.getFilesDir(), "variables.json"); }

    // ---------- v11: secure variables (encrypted at rest) ----------
    // Values of secure variables live only in secure-variables.json,
    // AES-GCM encrypted with an Android Keystore key; all()/get() merge
    // them transparently, set() routes writes there, and the plain file
    // never contains them. Export therefore excludes secure values.
    private static File secureFile(Context c) {
        return new File(c.getFilesDir(), "secure-variables.json");
    }
    private static java.util.Map<String, String> secureRaw(Context c) {
        java.util.Map<String, String> out = new java.util.TreeMap<>();
        try {
            File f = secureFile(c);
            if (!f.exists()) return out;
            JSONObject o = new JSONObject(readAll(f));
            java.util.Iterator<String> it = o.keys();
            while (it.hasNext()) { String k = it.next(); out.put(k, o.optString(k, "")); }
        } catch (Exception ignored) {}
        return out;
    }
    private static void secureSave(Context c, java.util.Map<String, String> m) {
        try {
            JSONObject o = new JSONObject();
            for (java.util.Map.Entry<String, String> e : m.entrySet())
                o.put(e.getKey(), e.getValue());
            try (FileOutputStream out = new FileOutputStream(secureFile(c))) {
                out.write(o.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }
    public static synchronized java.util.List<String> secureNames(Context c) {
        return new java.util.ArrayList<>(secureRaw(c).keySet());
    }
    public static synchronized boolean isSecure(Context c, String name) {
        return name != null && secureRaw(c).containsKey(name.trim());
    }
    /** Move a variable into encrypted storage (value preserved). */
    public static synchronized void markSecure(Context c, String name) {
        if (name == null || name.trim().isEmpty() || isPath(name.trim())) return;
        String n = name.trim();
        String value = get(c, n);
        java.util.Map<String, String> plain = plainAll(c);
        plain.remove(n);
        save(c, plain);
        java.util.Map<String, String> sec = secureRaw(c);
        sec.put(n, encryptValue(value));
        secureSave(c, sec);
    }
    public static synchronized void unmarkSecure(Context c, String name) {
        if (name == null) return;
        String n = name.trim();
        String value = get(c, n);
        java.util.Map<String, String> sec = secureRaw(c);
        sec.remove(n);
        secureSave(c, sec);
        java.util.Map<String, String> plain = plainAll(c);
        plain.put(n, value);
        save(c, plain);
    }
    public static synchronized void setSecure(Context c, String name, String value) {
        if (name == null || name.trim().isEmpty()) return;
        String n = name.trim();
        java.util.Map<String, String> plain = plainAll(c);
        if (plain.remove(n) != null) save(c, plain);
        java.util.Map<String, String> sec = secureRaw(c);
        sec.put(n, encryptValue(normalise(value)));
        secureSave(c, sec);
    }
    private static javax.crypto.SecretKey secureKey() throws Exception {
        java.security.KeyStore ks = java.security.KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias("mdauto_secure_vars")) {
            return ((java.security.KeyStore.SecretKeyEntry)
                    ks.getEntry("mdauto_secure_vars", null)).getSecretKey();
        }
        javax.crypto.KeyGenerator kg = javax.crypto.KeyGenerator.getInstance(
                android.security.keystore.KeyProperties.KEY_ALGORITHM_AES,
                "AndroidKeyStore");
        kg.init(new android.security.keystore.KeyGenParameterSpec.Builder(
                "mdauto_secure_vars",
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT
                        | android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(
                        android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                .build());
        return kg.generateKey();
    }
    private static String encryptValue(String plain) {
        try {
            javax.crypto.Cipher cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, secureKey());
            byte[] iv = cipher.getIV();
            byte[] ct = cipher.doFinal((plain == null ? "" : plain)
                    .getBytes(StandardCharsets.UTF_8));
            return android.util.Base64.encodeToString(iv, android.util.Base64.NO_WRAP)
                    + ":" + android.util.Base64.encodeToString(ct,
                            android.util.Base64.NO_WRAP);
        } catch (Exception e) {
            return "";
        }
    }
    private static String decryptValue(String stored) {
        try {
            int colon = stored.indexOf(':');
            if (colon < 0) return "";
            byte[] iv = android.util.Base64.decode(stored.substring(0, colon),
                    android.util.Base64.NO_WRAP);
            byte[] ct = android.util.Base64.decode(stored.substring(colon + 1),
                    android.util.Base64.NO_WRAP);
            javax.crypto.Cipher cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(javax.crypto.Cipher.DECRYPT_MODE, secureKey(),
                    new javax.crypto.spec.GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(ct), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    // ---------- v11: magic-text alias table (reference token names) ----------
    // Maps imported/reference token names to MDAuto tokens or trigger
    // extras, so macros using {not_title}, {sms_message}, {vol_music},
    // {watch_battery} etc. resolve instead of rendering literally.
    // "extra:a|b" = first present trigger-extra key; "" = known token
    // with no value on this device (e.g. no watch companion).
    public static final java.util.Map<String, String> MAGIC_ALIASES = buildAliases();
    private static java.util.Map<String, String> buildAliases() {
        java.util.Map<String, String> m = new java.util.HashMap<>();
        // date/time variants
        m.put("dayofmonth", "day"); m.put("day_of_month", "day");
        m.put("am_pm", "ampm"); m.put("hour_12", "hour12");
        m.put("epoch", "now_seconds"); m.put("epoch_ms", "now");
        m.put("timestamp", "now"); m.put("date_time", "datetime");
        m.put("next_sunrise_time", "sunrise"); m.put("next_sunset_time", "sunset");
        m.put("sunrise_time", "sunrise"); m.put("sunset_time", "sunset");
        // battery extras
        m.put("battery_level", "battery"); m.put("battery_percentage", "battery");
        m.put("battery_temperature", "battery_temp");
        m.put("battery_current_now", "battery_current_now");
        m.put("battery_current_average", "battery_current_average");
        m.put("battery_power", "battery_power");
        m.put("battery_charging_wattage", "battery_power");
        m.put("battery_cycle_count", "");
        m.put("charge_time_remaining", "");
        // network / device
        m.put("ssid", "wifi_ssid"); m.put("ip", "ip_address");
        m.put("wifi_ip_address", "wifi_ip");
        m.put("fg_app_package", "extra:launched_app|foreground_package|app_package");
        m.put("fg_app_name", "foreground_app");
        m.put("foreground_app_package", "extra:launched_app|foreground_package");
        m.put("device", "device_model");
        m.put("screen_brightness", "brightness");
        m.put("screen_timeout", "screen_timeout");
        // per-stream volumes (percent)
        m.put("vol_music", "vol_music"); m.put("vol_ring", "vol_ring");
        m.put("vol_alarm", "vol_alarm"); m.put("vol_notification", "vol_notification");
        m.put("vol_call", "vol_call"); m.put("vol_system", "vol_system");
        m.put("vol_voice", "vol_call");
        // macro meta
        m.put("macro_count", "macro_count");
        m.put("enabled_macro_count", "enabled_macro_count");
        m.put("global_variable_count", "global_variable_count");
        m.put("previous_macro", "extra:previous_macro|finished_macro");
        // trigger extras under reference names
        m.put("not_title", "extra:not_title|notification_title");
        m.put("not_text", "extra:not_text|notification_text");
        m.put("not_package", "extra:not_package|notification_package");
        m.put("not_id", "extra:not_id|notification_id");
        m.put("notification_title", "extra:notification_title|not_title");
        m.put("notification_text", "extra:notification_text|not_text");
        m.put("sms_message", "extra:sms_body|sms_message|sms_text");
        m.put("sms_text", "extra:sms_body|sms_message");
        m.put("sms_number", "extra:sms_sender|sms_number|call_number");
        m.put("sms_sender", "extra:sms_sender|sms_number");
        m.put("call_number", "extra:call_number");
        m.put("call_name", "extra:call_name|contact_name");
        m.put("calendar_title", "extra:calendar_title|event_title");
        m.put("calendar_description", "extra:calendar_description");
        m.put("calendar_location", "extra:calendar_location");
        m.put("bt_device_name", "extra:bt_device_name|bluetooth_device|device_name_extra");
        m.put("bluetooth_device_name", "extra:bt_device_name|bluetooth_device");
        m.put("app_name", "extra:app_name|launched_app");
        m.put("app_package", "extra:app_package|launched_app");
        m.put("file_path", "extra:file_path|opened_file");
        m.put("file_name", "extra:file_name");
        m.put("shared_text", "extra:shared_text|share_text");
        m.put("shared_file", "extra:shared_file");
        m.put("opened_link", "extra:opened_link|link_url|url");
        m.put("webhook_query_params", "extra:webhook_query|webhook_body");
        m.put("webhook_body", "extra:webhook_body");
        m.put("iterator_value", "extra:loop_item|iterator_value");
        m.put("iterator_index", "extra:loop_index|iterator_index");
        m.put("loop_value", "extra:loop_value|loop_item");
        m.put("scene_instance_id", "extra:scene_instance_id|scene_id");
        m.put("macro_error", "extra:macro_error_text|macro_result");
        m.put("cell_id", "extra:cell_id");
        m.put("network_transport", "extra:network_transport|network_type");
        // watch: no companion app, known-but-empty rather than literal
        for (String w : new String[]{"watch_battery", "watch_charging",
                "watch_on_wrist", "watch_steps", "watch_calories",
                "watch_distance", "watch_floors", "watch_activity",
                "watch_name", "watch_heart_rate"})
            m.put(w, "");
        return m;
    }
    static String aliasResolve(Context c, String name,
                               java.util.Map<String, String> extras,
                               java.util.Map<String, String> globals) {
        if (!MAGIC_ALIASES.containsKey(name)) return null;
        String target = MAGIC_ALIASES.get(name);
        if (target == null || target.isEmpty()) return "";
        if (target.startsWith("extra:")) {
            if (extras == null) return "";
            for (String key : target.substring(6).split("\\|"))
                if (extras.containsKey(key)) return extras.get(key);
            return "";
        }
        if (extras != null && extras.containsKey(target))
            return extras.get(target);
        String v = magic(c, target, extras, globals);
        return v == null ? "" : v;
    }

    static synchronized Map<String, String> plainAll(Context c) {
        Map<String, String> out = new TreeMap<>();
        try {
            File f = file(c);
            if (!f.exists()) return out;
            JSONObject o = new JSONObject(readAll(f));
            Iterator<String> it = o.keys();
            while (it.hasNext()) { String k = it.next(); out.put(k, o.optString(k, "")); }
        } catch (Exception ignored) {}
        return out;
    }

    /** All variables, secure ones decrypted and merged in. */
    public static synchronized Map<String, String> all(Context c) {
        Map<String, String> out = plainAll(c);
        for (Map.Entry<String, String> e : secureRaw(c).entrySet())
            out.put(e.getKey(), decryptValue(e.getValue()));
        return out;
    }

    public static synchronized String get(Context c, String name) {
        if (name == null) return "";
        if (isPath(name)) return getPath(c, name);
        String v = all(c).get(name.trim());
        return v == null ? "" : v;
    }

    public static synchronized void set(Context c, String name, String value) {
        if (name == null || name.trim().isEmpty()) return;
        String n = name.trim();
        if (isPath(n)) { setPath(c, n, value); return; }
        if (isSecure(c, n)) {
            String oldSec = get(c, n);
            setSecure(c, n, value);
            if (!normalise(value).equals(oldSec)) fireVarChanged(c, n, normalise(value));
            return;
        }
        Map<String, String> m = plainAll(c);
        String old = m.get(n);
        String nv = normalise(value);
        m.put(n, nv);
        save(c, m);
        if (!nv.equals(old)) fireVarChanged(c, n, nv);
    }
    private static volatile boolean firingVarEvent;
    private static void fireVarChanged(Context c, String name, String value) {
        // v12: custom widgets + showing scenes bound to this variable.
        try { V12Widgets.onVariableChanged(c, name); }
        catch (Exception ignored) {}
        try { V12Scenes.refreshShowing(c); }
        catch (Exception ignored) {}
        if (firingVarEvent) return;
        firingVarEvent = true;
        try {
            java.util.Map<String,String> ev = new java.util.HashMap<>();
            ev.put("changed_variable", name);
            ev.put("variable_value", value);
            ev.put("var_changed_name", name);
            ev.put("var_changed_value", value);
            Engine.fireText(c, "variable_changed", name + "=" + value, ev);
            int dot = name.indexOf('.');
            int bracket = name.indexOf('[');
            int cut = dot < 0 ? bracket : (bracket < 0 ? dot : Math.min(dot, bracket));
            if (cut > 0) {
                String rootName = name.substring(0, cut);
                ev.put("changed_variable", rootName);
                ev.put("var_changed_name", rootName);
                ev.put("var_changed_keys", name.substring(cut));
                Engine.fireText(c, "variable_changed",
                        rootName + "=" + get(c, rootName), ev);
            }
        } catch (Exception ignored) {
        } finally { firingVarEvent = false; }
    }

    public static synchronized void remove(Context c, String name) {
        if (name == null) return;
        if (isPath(name)) { removePath(c, name); return; }
        Map<String, String> sec = secureRaw(c);
        if (sec.remove(name.trim()) != null) secureSave(c, sec);
        Map<String, String> m = plainAll(c);
        m.remove(name.trim());
        save(c, m);
    }

    private static void save(Context c, Map<String, String> m) {
        try {
            // v11 guard: secure values must never land in the plain file,
            // even when a caller built its map from all().
            java.util.Set<String> secure = secureRaw(c).keySet();
            JSONObject o = new JSONObject();
            for (Map.Entry<String, String> e : m.entrySet())
                if (!secure.contains(e.getKey())) o.put(e.getKey(), e.getValue());
            try (FileOutputStream out = new FileOutputStream(file(c))) {
                out.write(o.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }

    static String readAll(File f) throws Exception {
        byte[] buf = new byte[(int) f.length()];
        try (FileInputStream in = new FileInputStream(f)) {
            int read = 0;
            while (read < buf.length) {
                int n = in.read(buf, read, buf.length - read);
                if (n < 0) break;
                read += n;
            }
        }
        return new String(buf, StandardCharsets.UTF_8);
    }

    // ---------- Typed variables: dictionary / array / color ----------
    /** "dictionary", "array", "color", "boolean", "integer", "decimal", "string". */
    public static String typeOf(String value) {
        if (value == null) return "string";
        String v = value.trim();
        if (v.startsWith("{") && v.endsWith("}")) return "dictionary";
        if (v.startsWith("[") && v.endsWith("]")) return "array";
        if (COLOR.matcher(v).matches()) return "color";
        if (v.equalsIgnoreCase("true") || v.equalsIgnoreCase("false")) return "boolean";
        if (v.matches("-?\\d+")) return "integer";
        if (v.matches("-?\\d*\\.\\d+")) return "decimal";
        return "string";
    }

    /** Canonical storage form. Only explicit type prefixes are rewritten
     *  (dict:{...} array:[...] color:#RRGGBB); plain values pass through so
     *  v2 behaviour is unchanged. A bare #RRGGBB set via a color: prefix
     *  gains an alpha channel. */
    static String normalise(String value) {
        if (value == null) return "";
        String t = value.trim();
        if (t.startsWith("dict:")) t = t.substring(5).trim();
        else if (t.startsWith("array:")) t = t.substring(6).trim();
        else if (t.startsWith("color:")) t = t.substring(6).trim();
        else return value;
        if (COLOR.matcher(t).matches())
            return t.length() == 7 ? "#FF" + t.substring(1).toUpperCase(Locale.US)
                    : "#" + t.substring(1).toUpperCase(Locale.US);
        try {
            if (t.startsWith("{")) return new JSONObject(t).toString();
            if (t.startsWith("[")) return new JSONArray(t).toString();
        } catch (Exception ignored) {}
        return t;
    }

    static boolean isPath(String name) {
        String n = name.trim();
        return n.contains(".") || n.contains("[");
    }

    /** Split "user.tags[0].name" into ["user","tags","0","name"]. */
    static List<String> pathParts(String path) {
        List<String> parts = new ArrayList<>();
        String p = path.trim();
        int i = 0;
        while (i < p.length()) {
            char ch = p.charAt(i);
            if (ch == '.') { i++; continue; }
            if (ch == '[') {
                int end = p.indexOf(']', i);
                if (end < 0) break;
                String inside = p.substring(i + 1, end).trim()
                        .replaceAll("^['\"]|['\"]$", "");
                parts.add(inside);
                i = end + 1;
            } else {
                int start = i;
                while (i < p.length() && p.charAt(i) != '.' && p.charAt(i) != '[') i++;
                parts.add(p.substring(start, i));
            }
        }
        return parts;
    }

    private static Object parseContainer(String value) {
        if (value == null) return null;
        String v = value.trim();
        try {
            if (v.startsWith("{")) return new JSONObject(v);
            if (v.startsWith("[")) return new JSONArray(v);
        } catch (Exception ignored) {}
        return null;
    }

    private static String stringify(Object o) {
        if (o == null || o == JSONObject.NULL) return "";
        return String.valueOf(o);
    }

    /** Read user.name / items[2] / items.length from a dict/array variable. */
    public static synchronized String getPath(Context c, String path) {
        List<String> parts = pathParts(path);
        if (parts.isEmpty()) return "";
        String root = all(c).get(parts.get(0));
        if (parts.size() == 1) return root == null ? "" : root;
        return walk(parseContainer(root), parts);
    }

    private static String walk(Object cur, List<String> parts) {
        for (int i = 1; i < parts.size(); i++) {
            String key = parts.get(i);
            if (key.equals("length") || key.equals("size") || key.equals("count")) {
                if (cur instanceof JSONArray) return String.valueOf(((JSONArray) cur).length());
                if (cur instanceof JSONObject) return String.valueOf(((JSONObject) cur).length());
                return "0";
            }
            if (key.equals("keys") && cur instanceof JSONObject) {
                List<String> keys = new ArrayList<>();
                Iterator<String> it = ((JSONObject) cur).keys();
                while (it.hasNext()) keys.add(it.next());
                Collections.sort(keys);
                return String.join(",", keys);
            }
            if (cur instanceof JSONObject) cur = ((JSONObject) cur).opt(key);
            else if (cur instanceof JSONArray) {
                try {
                    JSONArray arr = (JSONArray) cur;
                    int idx = Integer.parseInt(key);
                    if (idx < 0) idx = arr.length() + idx; // -1 = last
                    cur = (idx >= 0 && idx < arr.length()) ? arr.opt(idx) : null;
                } catch (NumberFormatException e) { return ""; }
            } else return "";
            if (cur == null) return "";
            if (cur instanceof String && i < parts.size() - 1) {
                Object nested = parseContainer((String) cur);
                if (nested != null) cur = nested;
            }
        }
        return stringify(cur);
    }

    /** Write user.name / items[2]; creates the dict/array (and any missing
     *  intermediate containers) if needed. Index == length appends. */
    public static synchronized void setPath(Context c, String path, String value) {
        List<String> parts = pathParts(path);
        if (parts.isEmpty()) return;
        if (parts.size() == 1) { set(c, parts.get(0), value); return; }
        Map<String, String> m = all(c);
        Object root = parseContainer(m.get(parts.get(0)));
        if (root == null)
            root = isIndex(parts.get(1)) ? new JSONArray() : new JSONObject();
        String oldValue = getPath(c, path);
        try {
            setInto(root, parts, 1, normalise(value));
            m.put(parts.get(0), root.toString());
            save(c, m);
            String newValue = getPath(c, path);
            if (!newValue.equals(oldValue)) fireVarChanged(c, path, newValue);
        } catch (Exception ignored) {}
    }

    private static boolean isIndex(String s) { return s.matches("-?\\d+"); }

    private static void setInto(Object container, List<String> parts, int i,
                                String value) throws Exception {
        String key = parts.get(i);
        boolean last = i == parts.size() - 1;
        if (container instanceof JSONObject) {
            JSONObject obj = (JSONObject) container;
            if (last) { obj.put(key, coerce(value)); return; }
            Object child = obj.opt(key);
            if (!(child instanceof JSONObject) && !(child instanceof JSONArray)) {
                Object parsed = child instanceof String
                        ? parseContainer((String) child) : null;
                child = parsed != null ? parsed
                        : (isIndex(parts.get(i + 1)) ? new JSONArray() : new JSONObject());
                obj.put(key, child);
            }
            setInto(child, parts, i + 1, value);
        } else if (container instanceof JSONArray) {
            JSONArray arr = (JSONArray) container;
            int idx = Integer.parseInt(key);
            if (idx < 0) idx = Math.max(0, arr.length() + idx);
            while (arr.length() <= idx) arr.put("");
            if (last) { arr.put(idx, coerce(value)); return; }
            Object child = arr.opt(idx);
            if (!(child instanceof JSONObject) && !(child instanceof JSONArray)) {
                Object parsed = child instanceof String
                        ? parseContainer((String) child) : null;
                child = parsed != null ? parsed
                        : (isIndex(parts.get(i + 1)) ? new JSONArray() : new JSONObject());
                arr.put(idx, child);
            }
            setInto(child, parts, i + 1, value);
        }
    }

    /** Store numbers/booleans/JSON as real JSON values inside containers. */
    private static Object coerce(String value) {
        if (value == null) return "";
        String v = value.trim();
        Object container = parseContainer(v);
        if (container != null) return container;
        if (v.matches("-?\\d+")) {
            try { return Long.parseLong(v); } catch (Exception ignored) {}
        }
        if (v.matches("-?\\d*\\.\\d+")) {
            try { return Double.parseDouble(v); } catch (Exception ignored) {}
        }
        if (v.equalsIgnoreCase("true")) return Boolean.TRUE;
        if (v.equalsIgnoreCase("false")) return Boolean.FALSE;
        return value;
    }

    public static synchronized void removePath(Context c, String path) {
        List<String> parts = pathParts(path);
        if (parts.size() < 2) { remove(c, path); return; }
        Map<String, String> m = all(c);
        Object root = parseContainer(m.get(parts.get(0)));
        if (root == null) return;
        try {
            Object parent = root;
            for (int i = 1; i < parts.size() - 1; i++) {
                String key = parts.get(i);
                if (parent instanceof JSONObject) parent = ((JSONObject) parent).opt(key);
                else if (parent instanceof JSONArray)
                    parent = ((JSONArray) parent).opt(Integer.parseInt(key));
                else return;
                if (parent == null) return;
            }
            String lastKey = parts.get(parts.size() - 1);
            if (parent instanceof JSONObject) ((JSONObject) parent).remove(lastKey);
            else if (parent instanceof JSONArray) {
                JSONArray arr = (JSONArray) parent;
                int idx = Integer.parseInt(lastKey);
                if (idx < 0) idx = arr.length() + idx;
                if (idx >= 0 && idx < arr.length()) arr.remove(idx);
            }
            m.put(parts.get(0), root.toString());
            save(c, m);
        } catch (Exception ignored) {}
    }

    /** Array/dictionary manipulation for the var_op action.
     *  op: push, pop, shift, unshift, remove, clear, sort, reverse,
     *      join:<sep> (returns text, no write), length, keys.
     *  The value of pop/shift/join/length/keys follows the last ": ". */
    public static synchronized String op(Context c, String path, String opSpec) {
        String spec = opSpec == null ? "" : opSpec.trim();
        String op = spec, arg = "";
        int colon = spec.indexOf(':');
        if (colon >= 0) { op = spec.substring(0, colon).trim(); arg = spec.substring(colon + 1); }
        List<String> parts = pathParts(path);
        if (parts.isEmpty()) return "Variable name is empty";
        Map<String, String> m = all(c);
        Object root = parseContainer(m.get(parts.get(0)));
        Object target = root;
        for (int i = 1; i < parts.size() && target != null; i++) {
            String key = parts.get(i);
            if (target instanceof JSONObject) target = ((JSONObject) target).opt(key);
            else if (target instanceof JSONArray) {
                try { target = ((JSONArray) target).opt(Integer.parseInt(key)); }
                catch (Exception e) { target = null; }
            } else target = null;
            if (target instanceof String) {
                Object parsed = parseContainer((String) target);
                if (parsed != null) target = parsed;
            }
        }
        try {
            switch (op.toLowerCase(Locale.US)) {
                case "push": case "append": {
                    JSONArray arr = ensureArray(c, m, parts, target);
                    if (arr == null) return path + " is not an array";
                    arr.put(coerce(arg));
                    persistRoot(c, m, parts, root, arr);
                    return path + " length: " + arr.length();
                }
                case "unshift": {
                    JSONArray arr = ensureArray(c, m, parts, target);
                    if (arr == null) return path + " is not an array";
                    JSONArray next = new JSONArray();
                    next.put(coerce(arg));
                    for (int i = 0; i < arr.length(); i++) next.put(arr.opt(i));
                    replaceTarget(c, parts, next);
                    return path + " length: " + next.length();
                }
                case "pop": case "shift": {
                    if (!(target instanceof JSONArray)) return path + " is not an array";
                    JSONArray arr = (JSONArray) target;
                    if (arr.length() == 0) return path + " is empty: ";
                    int idx = op.equalsIgnoreCase("pop") ? arr.length() - 1 : 0;
                    String val = stringify(arr.opt(idx));
                    arr.remove(idx);
                    persistRoot(c, m, parts, root, arr);
                    return path + " " + op.toLowerCase(Locale.US) + ": " + val;
                }
                case "remove": case "delete": {
                    if (target instanceof JSONObject) {
                        ((JSONObject) target).remove(arg.trim());
                        persistRoot(c, m, parts, root, target);
                        return "Removed " + path + "." + arg.trim();
                    }
                    if (target instanceof JSONArray) {
                        JSONArray arr = (JSONArray) target;
                        int idx = Integer.parseInt(arg.trim());
                        if (idx < 0) idx = arr.length() + idx;
                        if (idx < 0 || idx >= arr.length()) return "Index out of range";
                        arr.remove(idx);
                        persistRoot(c, m, parts, root, arr);
                        return path + " length: " + arr.length();
                    }
                    return path + " is not a dictionary/array";
                }
                case "clear": {
                    Object empty = target instanceof JSONObject
                            ? new JSONObject() : new JSONArray();
                    replaceTarget(c, parts, empty);
                    return "Cleared " + path;
                }
                case "sort": case "reverse": {
                    if (!(target instanceof JSONArray)) return path + " is not an array";
                    JSONArray arr = (JSONArray) target;
                    List<Object> items = new ArrayList<>();
                    for (int i = 0; i < arr.length(); i++) items.add(arr.opt(i));
                    if (op.equalsIgnoreCase("reverse")) Collections.reverse(items);
                    else Collections.sort(items, (a, b) -> {
                        Double na = numOrNull(stringify(a)), nb = numOrNull(stringify(b));
                        return (na != null && nb != null)
                                ? Double.compare(na, nb)
                                : stringify(a).compareToIgnoreCase(stringify(b));
                    });
                    JSONArray next = new JSONArray();
                    for (Object o : items) next.put(o);
                    replaceTarget(c, parts, next);
                    return path + " = " + next;
                }
                case "join": {
                    if (!(target instanceof JSONArray)) return path + " is not an array";
                    JSONArray arr = (JSONArray) target;
                    String sep = arg.isEmpty() ? "," : arg;
                    List<String> items = new ArrayList<>();
                    for (int i = 0; i < arr.length(); i++) items.add(stringify(arr.opt(i)));
                    return path + " joined: " + String.join(sep, items);
                }
                case "length": case "size": case "count":
                    return path + " length: " + getPath(c, path + ".length");
                case "keys":
                    return path + " keys: " + getPath(c, path + ".keys");
                default:
                    return "Unknown var_op: " + op
                            + " (push/pop/shift/unshift/remove/clear/sort/reverse/join/length/keys)";
            }
        } catch (Exception e) {
            return "var_op error: " + e.getMessage();
        }
    }

    private static Double numOrNull(String s) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return null; }
    }

    private static JSONArray ensureArray(Context c, Map<String, String> m,
                                         List<String> parts, Object target) {
        if (target instanceof JSONArray) return (JSONArray) target;
        if (target == null && parts.size() == 1) {
            JSONArray arr = new JSONArray();
            m.put(parts.get(0), arr.toString());
            save(c, m);
            return arr;
        }
        return null;
    }

    private static void persistRoot(Context c, Map<String, String> m,
                                    List<String> parts, Object root, Object target) {
        m.put(parts.get(0), (root != null ? root : target).toString());
        save(c, m);
    }

    private static void replaceTarget(Context c, List<String> parts, Object newTarget) {
        if (parts.size() == 1) {
            Map<String, String> m = all(c);
            m.put(parts.get(0), newTarget.toString());
            save(c, m);
        } else {
            StringBuilder sb = new StringBuilder(parts.get(0));
            for (int i = 1; i < parts.size(); i++) sb.append('.').append(parts.get(i));
            setPath(c, sb.toString(), newTarget.toString());
        }
    }

    // ---------- Battery / location helpers ----------
    public static Intent batteryIntent(Context c) {
        try {
            return c.registerReceiver(null,
                    new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        } catch (Exception e) { return null; }
    }

    public static int batteryPercent(Context c) {
        Intent i = batteryIntent(c);
        if (i == null) return -1;
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        return (level < 0 || scale <= 0) ? -1 : level * 100 / scale;
    }

    /** Last known location: live providers first, then the latitude/longitude
     *  variables MonitorService keeps updated. Null if never known. */
    public static double[] lastLatLon(Context c) {
        try {
            LocationManager lm = (LocationManager)
                    c.getSystemService(Context.LOCATION_SERVICE);
            if (lm != null) {
                Location best = null;
                for (String provider : lm.getProviders(true)) {
                    try {
                        Location loc = lm.getLastKnownLocation(provider);
                        if (loc != null && (best == null
                                || loc.getTime() > best.getTime())) best = loc;
                    } catch (SecurityException ignored) {}
                }
                if (best != null)
                    return new double[]{best.getLatitude(), best.getLongitude()};
            }
        } catch (Exception ignored) {}
        try {
            Map<String, String> g = all(c);
            if (g.containsKey("latitude") && g.containsKey("longitude"))
                return new double[]{Double.parseDouble(g.get("latitude")),
                        Double.parseDouble(g.get("longitude"))};
        } catch (Exception ignored) {}
        return null;
    }

    // ---------- Magic-text substitution ----------
    /** Substitute {var} from extras (local/trigger) first, then globals,
     *  then magic tokens. {v=name} forces global, {lv=name} forces local. */
    public static String substitute(Context c, String text, Map<String, String> extras) {
        if (text == null) return "";
        // v13: magic-brackets setting: "[]" / "[[]]" forms are
        // translated to the canonical {name} form before resolving.
        try {
            String brackets = V12Settings.magicBrackets(c);
            if ("[]".equals(brackets) && text.contains("["))
                text = text.replaceAll(
                        "\\[((?:v|lv)=)?([A-Za-z0-9_]+"
                                + "(?:\\.[A-Za-z0-9_]+"
                                + "|\\[[^\\]]+\\])*)\\]",
                        "{$1$2}");
            else if ("[[]]".equals(brackets)
                    && text.contains("[["))
                text = text.replaceAll(
                        "\\[\\[((?:v|lv)=)?([A-Za-z0-9_]+"
                                + "(?:\\.[A-Za-z0-9_]+)*)\\]\\]",
                        "{$1$2}");
        } catch (Exception ignored) {}
        if (!text.contains("{")) return text;
        Map<String, String> globals = all(c);
        Matcher m = PAT.matcher(text);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String prefix = m.group(1);
            String name = m.group(2);
            String suffix = m.group(3) == null ? "" : m.group(3);
            String val = null;
            if ("lv=".equals(prefix)) {
                if (extras != null) val = lookup(extras, name, suffix);
            } else if ("v=".equals(prefix)) {
                val = lookup(globals, name, suffix);
            } else {
                if (extras != null) val = lookup(extras, name, suffix);
                if (val == null) val = lookup(globals, name, suffix);
                if (val == null && suffix.isEmpty()) val = magic(c, name, extras, globals);
                if (val == null && suffix.isEmpty())
                    val = aliasResolve(c, name, extras, globals);
            }
            m.appendReplacement(sb,
                    Matcher.quoteReplacement(val == null ? m.group(0) : val));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String lookup(Map<String, String> map, String name, String suffix) {
        if (!map.containsKey(name)) return null;
        if (suffix.isEmpty()) return map.get(name);
        Object cur = parseContainer(map.get(name));
        if (cur == null) return "";
        return walk(cur, pathParts(name + suffix));
    }

    private static String fmt(String pattern) {
        return new SimpleDateFormat(pattern, Locale.US).format(new Date());
    }

    /** One magic token, or null if the name is not a magic token. */
    static String magic(Context c, String name, Map<String, String> extras,
                        Map<String, String> globals) {
        try {
            Calendar cal = Calendar.getInstance();
            switch (name) {
                case "date": return fmt("yyyy-MM-dd");
                case "time": return fmt("HH:mm:ss");
                case "datetime": return fmt("yyyy-MM-dd HH:mm:ss");
                case "date_short": return fmt("dd/MM/yyyy");
                case "time_short": return fmt("HH:mm");
                case "now": return String.valueOf(System.currentTimeMillis());
                case "now_seconds": return String.valueOf(System.currentTimeMillis() / 1000);
                case "year": return String.valueOf(cal.get(Calendar.YEAR));
                case "month": return String.valueOf(cal.get(Calendar.MONTH) + 1);
                case "month_name": return fmt("MMMM");
                case "month_short": return fmt("MMM");
                case "day": return String.valueOf(cal.get(Calendar.DAY_OF_MONTH));
                case "day_name": return fmt("EEEE");
                case "day_short": return fmt("EEE");
                case "day_of_week": return String.valueOf(cal.get(Calendar.DAY_OF_WEEK));
                case "day_of_year": return String.valueOf(cal.get(Calendar.DAY_OF_YEAR));
                case "week_of_year": return String.valueOf(cal.get(Calendar.WEEK_OF_YEAR));
                case "hour": return String.valueOf(cal.get(Calendar.HOUR_OF_DAY));
                case "hour12": {
                    int h = cal.get(Calendar.HOUR);
                    return String.valueOf(h == 0 ? 12 : h);
                }
                case "minute": return String.valueOf(cal.get(Calendar.MINUTE));
                case "second": return String.valueOf(cal.get(Calendar.SECOND));
                case "millis": return String.valueOf(cal.get(Calendar.MILLISECOND));
                case "ampm": return fmt("a");
                case "timezone": return TimeZone.getDefault().getID();
                case "utc_offset": {
                    int mins = TimeZone.getDefault()
                            .getOffset(System.currentTimeMillis()) / 60000;
                    return String.format(Locale.US, "%+03d:%02d",
                            mins / 60, Math.abs(mins % 60));
                }
                case "battery": return String.valueOf(batteryPercent(c));
                case "battery_charging": {
                    Intent i = batteryIntent(c);
                    int s = i == null ? -1 : i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                    return String.valueOf(s == BatteryManager.BATTERY_STATUS_CHARGING
                            || s == BatteryManager.BATTERY_STATUS_FULL);
                }
                case "battery_status": {
                    Intent i = batteryIntent(c);
                    int s = i == null ? -1 : i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                    switch (s) {
                        case BatteryManager.BATTERY_STATUS_CHARGING: return "charging";
                        case BatteryManager.BATTERY_STATUS_DISCHARGING: return "discharging";
                        case BatteryManager.BATTERY_STATUS_FULL: return "full";
                        case BatteryManager.BATTERY_STATUS_NOT_CHARGING: return "not_charging";
                        default: return "unknown";
                    }
                }
                case "battery_health": {
                    Intent i = batteryIntent(c);
                    int h = i == null ? -1 : i.getIntExtra(BatteryManager.EXTRA_HEALTH, -1);
                    switch (h) {
                        case BatteryManager.BATTERY_HEALTH_GOOD: return "good";
                        case BatteryManager.BATTERY_HEALTH_OVERHEAT: return "overheat";
                        case BatteryManager.BATTERY_HEALTH_DEAD: return "dead";
                        case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE: return "over_voltage";
                        case BatteryManager.BATTERY_HEALTH_COLD: return "cold";
                        default: return "unknown";
                    }
                }
                case "battery_temp": {
                    Intent i = batteryIntent(c);
                    int t = i == null ? 0 : i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
                    return String.valueOf(t / 10.0);
                }
                case "battery_voltage": {
                    Intent i = batteryIntent(c);
                    int v = i == null ? 0 : i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
                    return String.valueOf(v / 1000.0);
                }
                case "battery_plugged": {
                    Intent i = batteryIntent(c);
                    int p = i == null ? 0 : i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
                    switch (p) {
                        case BatteryManager.BATTERY_PLUGGED_AC: return "ac";
                        case BatteryManager.BATTERY_PLUGGED_USB: return "usb";
                        case BatteryManager.BATTERY_PLUGGED_WIRELESS: return "wireless";
                        default: return "none";
                    }
                }
                case "device_model": return Build.MODEL;
                case "device_manufacturer": return Build.MANUFACTURER;
                case "device_brand": return Build.BRAND;
                case "device_name": {
                    String n = Settings.Global.getString(
                            c.getContentResolver(), Settings.Global.DEVICE_NAME);
                    return n == null ? Build.MODEL : n;
                }
                case "android_version": return Build.VERSION.RELEASE;
                case "sdk_int": return String.valueOf(Build.VERSION.SDK_INT);
                case "build_id": return Build.ID;
                case "package_name": return c.getPackageName();
                case "app_version": case "app_version_code": {
                    PackageInfo pi = c.getPackageManager()
                            .getPackageInfo(c.getPackageName(), 0);
                    return name.equals("app_version") ? pi.versionName
                            : String.valueOf(pi.versionCode);
                }
                case "wifi_ssid": {
                    WifiInfo info = wifiInfo(c);
                    String ssid = info == null ? "" : info.getSSID();
                    return ssid == null ? "" : ssid.replace("\"", "");
                }
                case "wifi_connected": return String.valueOf(Engine.wifiConnected(c));
                case "wifi_ip": {
                    WifiInfo info = wifiInfo(c);
                    int ip = info == null ? 0 : info.getIpAddress();
                    return ip == 0 ? "" : String.format(Locale.US, "%d.%d.%d.%d",
                            ip & 0xFF, (ip >> 8) & 0xFF, (ip >> 16) & 0xFF,
                            (ip >> 24) & 0xFF);
                }
                case "wifi_signal": {
                    WifiInfo info = wifiInfo(c);
                    return info == null ? "" : String.valueOf(info.getRssi());
                }
                case "wifi_speed": {
                    WifiInfo info = wifiInfo(c);
                    return info == null ? "" : String.valueOf(info.getLinkSpeed());
                }
                case "network_type": {
                    ConnectivityManager cm = (ConnectivityManager)
                            c.getSystemService(Context.CONNECTIVITY_SERVICE);
                    Network n = cm == null ? null : cm.getActiveNetwork();
                    if (n == null) return "none";
                    NetworkCapabilities caps = cm.getNetworkCapabilities(n);
                    if (caps == null) return "none";
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "wifi";
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "mobile";
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return "ethernet";
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return "vpn";
                    return "other";
                }
                case "ip_address": {
                    Enumeration<NetworkInterface> ifs =
                            NetworkInterface.getNetworkInterfaces();
                    while (ifs != null && ifs.hasMoreElements()) {
                        NetworkInterface ni = ifs.nextElement();
                        if (!ni.isUp() || ni.isLoopback()) continue;
                        Enumeration<InetAddress> addrs = ni.getInetAddresses();
                        while (addrs.hasMoreElements()) {
                            InetAddress a = addrs.nextElement();
                            if (a instanceof Inet4Address && !a.isLoopbackAddress())
                                return a.getHostAddress();
                        }
                    }
                    return "";
                }
                case "airplane_mode":
                    return String.valueOf(Settings.Global.getInt(c.getContentResolver(),
                            Settings.Global.AIRPLANE_MODE_ON, 0) != 0);
                case "bluetooth_on": {
                    android.bluetooth.BluetoothAdapter bt =
                            android.bluetooth.BluetoothAdapter.getDefaultAdapter();
                    return String.valueOf(bt != null && bt.isEnabled());
                }
                case "latitude": case "longitude": case "location": {
                    double[] ll = lastLatLon(c);
                    if (ll == null) return "";
                    if (name.equals("latitude")) return String.valueOf(ll[0]);
                    if (name.equals("longitude")) return String.valueOf(ll[1]);
                    return ll[0] + "," + ll[1];
                }
                case "location_accuracy": return orEmpty(globals.get("location_accuracy"));
                case "altitude": return orEmpty(globals.get("altitude"));
                case "speed_mps": return orEmpty(globals.get("speed_mps"));
                case "location_time": return orEmpty(globals.get("location_time"));
                case "sunrise": case "sunset": case "is_day": {
                    double[] ll = lastLatLon(c);
                    if (ll == null) return name.equals("is_day") ? "false" : "";
                    long[] times = Extras.Sun.timesForDay(ll[0], ll[1],
                            System.currentTimeMillis());
                    if (times == null) return name.equals("is_day") ? "false" : "";
                    if (name.equals("is_day")) {
                        long nowMs = System.currentTimeMillis();
                        return String.valueOf(nowMs >= times[0] && nowMs < times[1]);
                    }
                    long at = name.equals("sunrise") ? times[0] : times[1];
                    return new SimpleDateFormat("HH:mm", Locale.US).format(new Date(at));
                }
                case "clipboard": return clipboardText(c);
                case "clipboard_length": return String.valueOf(clipboardText(c).length());
                case "random": case "random_int":
                    return String.valueOf(RANDOM.nextInt(100) + 1);
                case "random_float": return String.valueOf(RANDOM.nextDouble());
                case "uuid": return UUID.randomUUID().toString();
                case "random_color":
                    return String.format(Locale.US, "#FF%06X", RANDOM.nextInt(0x1000000));
                case "macro_name": case "macro_id": case "trigger_type":
                case "loop_index": case "loop_count": case "loop_item":
                    return extras != null && extras.containsKey(name)
                            ? extras.get(name) : "";
                case "screen_on": {
                    PowerManager pm = (PowerManager)
                            c.getSystemService(Context.POWER_SERVICE);
                    return String.valueOf(pm != null && pm.isInteractive());
                }
                case "screen_width": case "screen_height": case "screen_density": {
                    WindowManager wm = (WindowManager)
                            c.getSystemService(Context.WINDOW_SERVICE);
                    DisplayMetrics dm = new DisplayMetrics();
                    if (wm != null) wm.getDefaultDisplay().getRealMetrics(dm);
                    if (name.equals("screen_width")) return String.valueOf(dm.widthPixels);
                    if (name.equals("screen_height")) return String.valueOf(dm.heightPixels);
                    return String.valueOf(dm.density);
                }
                case "brightness": {
                    int v = Settings.System.getInt(c.getContentResolver(),
                            Settings.System.SCREEN_BRIGHTNESS, -1);
                    return v < 0 ? "" : String.valueOf(v * 100 / 255);
                }
                case "volume": case "volume_max": {
                    AudioManager am = (AudioManager)
                            c.getSystemService(Context.AUDIO_SERVICE);
                    if (am == null) return "";
                    int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                    if (name.equals("volume_max")) return String.valueOf(max);
                    return max == 0 ? "0" : String.valueOf(
                            am.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max);
                }
                case "ringer_mode": {
                    AudioManager am = (AudioManager)
                            c.getSystemService(Context.AUDIO_SERVICE);
                    if (am == null) return "";
                    switch (am.getRingerMode()) {
                        case AudioManager.RINGER_MODE_SILENT: return "silent";
                        case AudioManager.RINGER_MODE_VIBRATE: return "vibrate";
                        default: return "normal";
                    }
                }
                case "dnd_on": {
                    android.app.NotificationManager nm =
                            (android.app.NotificationManager)
                                    c.getSystemService(Context.NOTIFICATION_SERVICE);
                    return String.valueOf(nm != null && Build.VERSION.SDK_INT >= 23
                            && nm.getCurrentInterruptionFilter()
                            != android.app.NotificationManager.INTERRUPTION_FILTER_ALL);
                }
                case "free_storage_mb": case "total_storage_mb": {
                    StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
                    long bytes = name.equals("free_storage_mb")
                            ? fs.getAvailableBytes() : fs.getTotalBytes();
                    return String.valueOf(bytes / (1024 * 1024));
                }
                case "free_ram_mb": {
                    ActivityManager am = (ActivityManager)
                            c.getSystemService(Context.ACTIVITY_SERVICE);
                    if (am == null) return "";
                    ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                    am.getMemoryInfo(mi);
                    return String.valueOf(mi.availMem / (1024 * 1024));
                }
                case "uptime_ms": return String.valueOf(SystemClock.elapsedRealtime());
                case "uptime_hours":
                    return String.valueOf(SystemClock.elapsedRealtime() / 3600000);
                case "locale": return Locale.getDefault().toString();
                case "language": return Locale.getDefault().getLanguage();
                case "country": return Locale.getDefault().getCountry();
                case "sim_operator": {
                    TelephonyManager tm = (TelephonyManager)
                            c.getSystemService(Context.TELEPHONY_SERVICE);
                    String op = tm == null ? null : tm.getNetworkOperatorName();
                    return op == null ? "" : op;
                }
                case "foreground_app": return orEmpty(globals.get("launched_app"));
                case "vol_music": case "vol_ring": case "vol_alarm":
                case "vol_notification": case "vol_call": case "vol_system": {
                    AudioManager am = (AudioManager)
                            c.getSystemService(Context.AUDIO_SERVICE);
                    if (am == null) return "";
                    int stream = name.equals("vol_ring") ? AudioManager.STREAM_RING
                            : name.equals("vol_alarm") ? AudioManager.STREAM_ALARM
                            : name.equals("vol_notification")
                                    ? AudioManager.STREAM_NOTIFICATION
                            : name.equals("vol_call") ? AudioManager.STREAM_VOICE_CALL
                            : name.equals("vol_system") ? AudioManager.STREAM_SYSTEM
                            : AudioManager.STREAM_MUSIC;
                    int max = am.getStreamMaxVolume(stream);
                    return max == 0 ? "0" : String.valueOf(
                            am.getStreamVolume(stream) * 100 / max);
                }
                case "battery_current_now": case "battery_current_average": {
                    BatteryManager bm = (BatteryManager)
                            c.getSystemService(Context.BATTERY_SERVICE);
                    if (bm == null) return "";
                    int prop = name.equals("battery_current_now")
                            ? BatteryManager.BATTERY_PROPERTY_CURRENT_NOW
                            : BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE;
                    return String.valueOf(bm.getIntProperty(prop));
                }
                case "battery_power": {
                    BatteryManager bm = (BatteryManager)
                            c.getSystemService(Context.BATTERY_SERVICE);
                    if (bm == null) return "";
                    long ua = bm.getIntProperty(
                            BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
                    Intent bi = c.registerReceiver(null,
                            new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                    int mv = bi == null ? 0
                            : bi.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
                    double watts = Math.abs(ua) / 1000000.0 * (mv / 1000.0);
                    return String.format(Locale.US, "%.2f", watts);
                }
                case "screen_timeout": {
                    int v = Settings.System.getInt(c.getContentResolver(),
                            Settings.System.SCREEN_OFF_TIMEOUT, -1);
                    return v < 0 ? "" : String.valueOf(v / 1000);
                }
                case "macro_count": case "enabled_macro_count": {
                    int total = 0, enabled = 0;
                    for (Macro mm : Store.load(c)) {
                        if (!"macro".equals(mm.kind)) continue;
                        total++;
                        if (mm.enabled) enabled++;
                    }
                    return String.valueOf(name.equals("macro_count")
                            ? total : enabled);
                }
                case "global_variable_count":
                    return String.valueOf(globals.size());
                default: return null;
            }
        } catch (Exception e) {
            return "";
        }
    }

    private static String orEmpty(String s) { return s == null ? "" : s; }

    private static WifiInfo wifiInfo(Context c) {
        try {
            WifiManager wm = (WifiManager) c.getApplicationContext()
                    .getSystemService(Context.WIFI_SERVICE);
            return wm == null ? null : wm.getConnectionInfo();
        } catch (Exception e) { return null; }
    }

    /** Best-effort clipboard read. Android 10+ only lets the foreground app
     *  (or the default IME) read it, so from a background macro this is
     *  usually empty; the clipboard_get action reports that case. */
    static String clipboardText(Context c) {
        try {
            ClipboardManager cb = (ClipboardManager)
                    c.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cb != null && cb.hasPrimaryClip()
                    && cb.getPrimaryClip().getItemCount() > 0) {
                ClipData.Item item = cb.getPrimaryClip().getItemAt(0);
                CharSequence t = item.getText();
                if (t == null) t = item.coerceToText(c);
                return t == null ? "" : t.toString();
            }
        } catch (Exception ignored) {}
        return "";
    }
}
