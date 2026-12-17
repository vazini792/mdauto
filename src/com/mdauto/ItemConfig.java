package com.mdauto;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MDAuto v7 module A: typed per-item configuration schema.
 *
 * Pure logic, no Android imports, so it can be unit-tested on a JVM and
 * reused by any editor UI. Original MDAuto code; the generic
 * trigger/action/constraint configuration pattern was studied, nothing
 * is copied.
 *
 * Param encoding (inspected in Macro.java / Engine.java / V5.java /
 * V6.java, unchanged by this module):
 *   - A trigger stores ONE string:  Macro.triggerParam.
 *   - An action stores TWO strings: ActionItem.param + param2.
 *   - A constraint stores ONE string: Constraint.param.
 *   - Sub-fields inside those strings are joined, per item, with "|"
 *     (most common), "," (lists, lat,lon,radius, days), "\n"
 *     (regex_replace param2), " " (calendar date + time), "-" (time
 *     ranges, random min-max) or "" (a unit suffix, e.g. interval
 *     "30s"). The exact joiner for every field is declared in the
 *     schema below and mirrors the existing Macro.*ParamHint texts and
 *     the Engine split() calls, so encode() output is byte-compatible
 *     with what the current engine already parses, and decode() can
 *     pre-fill an editor from any existing macro.
 *   - Empty trailing sub-fields are dropped on encode (the engine
 *     treats a missing trailing segment and an empty one the same);
 *     empty leading/middle segments are preserved ("|text" for an
 *     SMS trigger with no sender filter).
 *   - The last sub-field of a string keeps any separator characters
 *     verbatim on decode, so free text containing "|" round-trips.
 */
public final class ItemConfig {
    private ItemConfig() {}

    // Item kinds; values match MainActivity's picker kinds.
    public static final int TRIGGER = 0;
    public static final int ACTION = 1;
    public static final int CONSTRAINT = 2;

    // Which stored string a field lands in.
    public static final int PARAM = 0;
    public static final int PARAM2 = 1;

    /** Editor widget / value type for one sub-field. */
    public enum FieldType {
        TEXT, MULTILINE, PASSWORD, EMAIL, URL,
        NUMBER, DECIMAL, SLIDER, TOGGLE,
        SINGLE_PICKER, MULTI_PICKER,
        APP_PICKER, CONTACT_PICKER, FILE_PICKER, COLOR_PICKER,
        TIME_PICKER, DATE_PICKER,
        VARIABLE, MACRO_PICKER
    }

    /** One typed sub-field of an item's param / param2 string. */
    public static final class Field {
        public final String key;
        public final FieldType type;
        public final int target;            // PARAM or PARAM2
        public final String labelEn;
        public final String labelFa;
        public String hintEn = "";
        public String joiner;               // separator before this field
        public String prefix = "";          // e.g. "days=" when non-empty
        public String defaultValue = "";
        public String emptyLabelEn = "(any / none)";
        public String emptyLabelFa = "(هر / هیچ‌کدام)";
        public boolean required = false;
        public boolean editable = false;    // picker + free text allowed
        public boolean multi = false;       // app/contact: comma list
        public boolean contactReturnsName = false;
        public double min = 0, max = 100, step = 1;
        public String unit = "";
        public String[] options = new String[0];
        public String trueValue = "on", falseValue = "off";

        Field(String key, FieldType type, int target, String labelEn) {
            this.key = key; this.type = type; this.target = target;
            this.labelEn = labelEn;
            String fa = FA_FIELD_LABELS.get(key);
            this.labelFa = fa != null ? fa : labelEn;
        }
        public String label(boolean fa) { return fa ? labelFa : labelEn; }
        public Field j(String joiner) { this.joiner = joiner; return this; }
        public Field pre(String prefix) { this.prefix = prefix; return this; }
        public Field def(String v) { this.defaultValue = v; return this; }
        public Field req() { this.required = true; return this; }
        public Field edit() { this.editable = true; return this; }
        public Field multi() { this.multi = true; return this; }
        public Field byName() { this.contactReturnsName = true; return this; }
        public Field hint(String h) { this.hintEn = h; return this; }
        public Field empty(String en, String fa) {
            this.emptyLabelEn = en; this.emptyLabelFa = fa; return this;
        }
        public Field unit(String u) { this.unit = u; return this; }
        public Field range(double min, double max, double step) {
            this.min = min; this.max = max; this.step = step; return this;
        }
        public Field opts(String... o) { this.options = o; return this; }
        public Field toggleValues(String on, String off) {
            this.trueValue = on; this.falseValue = off; return this;
        }
    }

    /** Typed schema for one trigger/action/constraint id. */
    public static final class Schema {
        public final int kind;
        public final String id;
        public final List<Field> fields;
        public final boolean explicit;      // false = generic fallback

        Schema(int kind, String id, boolean explicit, Field... fs) {
            this.kind = kind; this.id = id; this.explicit = explicit;
            this.fields = new ArrayList<>(Arrays.asList(fs));
            boolean[] seen = new boolean[2];
            for (Field f : fields) {
                if (f.joiner == null)
                    f.joiner = seen[f.target] ? "|" : "";
                seen[f.target] = true;
            }
        }

        public boolean hasParam2() {
            for (Field f : fields) if (f.target == PARAM2) return true;
            return false;
        }

        /** Field values -> {param, param2} in engine format. */
        public String[] encode(Map<String, String> values) {
            String[] out = new String[]{"", ""};
            for (int target = 0; target < 2; target++) {
                List<Field> fs = new ArrayList<>();
                for (Field f : fields) if (f.target == target) fs.add(f);
                int last = -1;
                String[] segs = new String[fs.size()];
                for (int i = 0; i < fs.size(); i++) {
                    String v = values == null ? null
                            : values.get(fs.get(i).key);
                    v = v == null ? "" : v;
                    if (!v.isEmpty() && !fs.get(i).prefix.isEmpty()
                            && !v.startsWith(fs.get(i).prefix))
                        v = fs.get(i).prefix + v;
                    segs[i] = v;
                    if (!v.isEmpty()) last = i;
                }
                if (last < 0) { out[target] = ""; continue; }
                StringBuilder sb = new StringBuilder(segs[0]);
                for (int i = 1; i <= last; i++)
                    sb.append(fs.get(i).joiner).append(segs[i]);
                out[target] = sb.toString();
            }
            return out;
        }

        /** Existing {param, param2} -> field values for pre-filling. */
        public Map<String, String> decode(String param, String param2) {
            Map<String, String> out = new LinkedHashMap<>();
            String[] raw = new String[]{param == null ? "" : param,
                    param2 == null ? "" : param2};
            for (int target = 0; target < 2; target++) {
                List<Field> fs = new ArrayList<>();
                for (Field f : fields) if (f.target == target) fs.add(f);
                String rest = raw[target];
                for (int i = 0; i < fs.size(); i++) {
                    Field f = fs.get(i);
                    String value;
                    if (i == fs.size() - 1) {
                        value = rest; rest = "";
                    } else {
                        Field next = fs.get(i + 1);
                        if (next.joiner.isEmpty()) {
                            // Suffix field (e.g. interval unit "s"):
                            // peel the longest matching option.
                            String suffix = "";
                            for (String o : next.options)
                                if (!o.isEmpty() && rest.endsWith(o)
                                        && o.length() > suffix.length())
                                    suffix = o;
                            value = rest.substring(0,
                                    rest.length() - suffix.length());
                            rest = suffix;
                        } else {
                            int at = rest.indexOf(next.joiner);
                            if (at < 0) { value = rest; rest = ""; }
                            else {
                                value = rest.substring(0, at);
                                rest = rest.substring(at
                                        + next.joiner.length());
                            }
                        }
                    }
                    if (!f.prefix.isEmpty()
                            && value.startsWith(f.prefix))
                        value = value.substring(f.prefix.length());
                    out.put(f.key, value);
                }
            }
            return out;
        }

        /** Human-readable validation errors (empty list = valid). */
        public List<String> validate(Map<String, String> values,
                                     boolean fa) {
            List<String> errors = new ArrayList<>();
            for (Field f : fields) {
                String v = values == null ? "" : values.get(f.key);
                v = v == null ? "" : v.trim();
                String name = f.label(fa);
                if (v.isEmpty()) {
                    if (f.required) errors.add(fa
                            ? name + " لازم است" : name + " is required");
                    continue;
                }
                switch (f.type) {
                    case NUMBER: case SLIDER: {
                        Double n = tryNum(v);
                        if (n == null) errors.add(fa
                                ? name + " باید عدد باشد"
                                : name + " must be a number");
                        else if (f.type == FieldType.SLIDER
                                && (n < f.min || n > f.max))
                            errors.add(name + " " + trimNum(f.min)
                                    + "-" + trimNum(f.max));
                        break;
                    }
                    case DECIMAL:
                        if (tryNum(v) == null) errors.add(fa
                                ? name + " باید عدد باشد"
                                : name + " must be a number");
                        break;
                    case TIME_PICKER:
                        if (!v.matches("\\d{1,2}:\\d{2}")
                                && !f.editable)
                            errors.add(name + " HH:MM");
                        break;
                    case DATE_PICKER:
                        if (!v.matches("\\d{4}-\\d{2}-\\d{2}"))
                            errors.add(name + " yyyy-MM-dd");
                        break;
                    case COLOR_PICKER:
                        if (!v.matches("#[0-9a-fA-F]{6}"))
                            errors.add(name + " #RRGGBB");
                        break;
                    case URL:
                        if (!v.startsWith("http://")
                                && !v.startsWith("https://")
                                && !v.contains("{"))
                            errors.add(fa ? name + " باید با http شروع شود"
                                    : name + " should start with http");
                        break;
                    case SINGLE_PICKER:
                        if (!f.editable && f.options.length > 0
                                && !Arrays.asList(f.options).contains(v))
                            errors.add(fa ? name + " نامعتبر است"
                                    : name + " is not a valid choice");
                        break;
                    default: break;
                }
            }
            return errors;
        }
    }

    static Double tryNum(String s) {
        try { return Double.parseDouble(s.trim()); }
        catch (Exception e) { return null; }
    }
    static String trimNum(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d)
                : String.valueOf(d);
    }

    // ---- Persian labels for common field keys (own wording) ----
    private static final Map<String, String> FA_FIELD_LABELS =
            new HashMap<>();
    static {
        String[][] fa = {
            {"text","متن"},{"message","پیام"},{"value","مقدار"},
            {"var","متغیر"},{"var2","متغیر نتیجه"},{"pkg","برنامه"},
            {"phone","شماره تلفن"},{"path","مسیر فایل"},{"url","نشانی وب"},
            {"percent","درصد"},{"seconds","ثانیه"},{"minutes","دقیقه"},
            {"title","عنوان"},{"name","نام"},{"op","عملگر مقایسه"},
            {"mode","حالت"},{"state","وضعیت"},{"host","میزبان"},
            {"port","پورت"},{"token","توکن"},{"code","کد"},
            {"pattern","الگو"},{"sender","فرستنده"},{"subject","موضوع"},
            {"body","متن پیام"},{"date","تاریخ"},{"time","ساعت"},
            {"days","روزها"},{"color","رنگ"},{"label","برچسب"},
            {"category","دسته"},{"macro","ماکرو"},{"sensor","حسگر"},
            {"threshold","آستانه"},{"duration","مدت"},{"count","تعداد"},
            {"lat","عرض جغرافیایی"},{"lon","طول جغرافیایی"},
            {"radius","شعاع (متر)"},{"ssid","نام شبکه Wi-Fi"},
            {"device","دستگاه"},{"key","کلید"},{"input","ورودی"},
            {"output","خروجی"},{"source","مبدأ"},{"dest","مقصد"},
            {"email","ایمیل"},{"contact","مخاطب"},{"file","فایل"},
            {"stream","کانال صدا"},{"direction","جهت"},
            {"condition","شرط"},{"timeout","مهلت (ثانیه)"},
            {"language","زبان"},{"sound","صدا"},{"action","عمل"},
            {"extra","اطلاعات اضافی"},{"headers","سربرگ‌ها و بدنه"},
            {"expression","عبارت"},{"min","کمینه"},{"max","بیشینه"},
            {"unit","واحد"},{"repeat","تکرار"},{"show","نمایش پنجره"},
            {"tolerance","تلرانس"},{"x","مختصات X"},{"y","مختصات Y"},
            {"entity","موجودیت"},{"service","سرویس"},{"topic","موضوع MQTT"},
            {"payload","داده"},{"user","نام کاربری"},
            {"password","گذرواژه"},{"pin","PIN"},{"level","سطح"},
            {"amount","مقدار"},{"age","سن (دقیقه)"},{"which","کدام"},
            {"events","رویدادها"},{"buttons","دکمه‌ها"},
            {"component","کامپوننت"},{"query","جستجو"},
            {"replacement","جایگزین"},{"jsonpath","مسیر JSON"},
            {"format","قالب"},{"choice","انتخاب"},{"edge","لبه"},
            {"style","سبک"},{"step","گام"},{"poll","فاصله بررسی (میلی‌ثانیه)"},
            {"offset","اختلاف (دقیقه)"},{"weather","آب‌وهوا"},
            {"all","همه برنامه‌ها"},{"result","نتیجه"},
        };
        for (String[] p : fa) FA_FIELD_LABELS.put(p[0], p[1]);
    }

    /** Persian label for common picker option values. */
    public static String optionLabel(String value, boolean fa) {
        if (!fa || value == null) return value == null ? "" : value;
        switch (value) {
            case "on": return "روشن";
            case "off": return "خاموش";
            case "toggle": return "تغییر وضعیت";
            case "up": return "بالا";
            case "down": return "پایین";
            case "above": return "بالاتر از";
            case "below": return "پایین‌تر از";
            case "range": return "بین";
            case "inside": return "داخل";
            case "outside": return "خارج";
            case "day": return "روز";
            case "night": return "شب";
            case "normal": return "معمولی";
            case "vibrate": return "لرزش";
            case "silent": return "بی‌صدا";
            case "playing": return "در حال پخش";
            case "paused": return "متوقف";
            case "opened": return "باز شد";
            case "closed": return "بسته شد";
            case "shown": return "نمایش داده شد";
            case "hidden": return "پنهان شد";
            case "entered": return "ورود";
            case "exited": return "خروج";
            case "repeat": return "تکرار شود";
            case "show": return "نمایش داده شود";
            case "all": return "همه";
            case "left": return "چپ";
            case "right": return "راست";
            case "top": return "بالا";
            case "bottom": return "پایین";
            case "portrait": return "عمودی";
            case "landscape": return "افقی";
            case "near": return "نزدیک";
            case "far": return "دور";
            case "contains": return "شامل";
            default: return value;
        }
    }

    // ---- compact field factories (target = param unless suffix 2) ----
    private static Field tx(String k, String l) {
        return new Field(k, FieldType.TEXT, PARAM, l); }
    private static Field tx2(String k, String l) {
        return new Field(k, FieldType.TEXT, PARAM2, l); }
    private static Field ml(String k, String l) {
        return new Field(k, FieldType.MULTILINE, PARAM, l); }
    private static Field ml2(String k, String l) {
        return new Field(k, FieldType.MULTILINE, PARAM2, l); }
    private static Field num(String k, String l, double lo, double hi) {
        return new Field(k, FieldType.NUMBER, PARAM, l).range(lo, hi, 1); }
    private static Field num2(String k, String l, double lo, double hi) {
        return new Field(k, FieldType.NUMBER, PARAM2, l).range(lo, hi, 1); }
    private static Field dec(String k, String l) {
        return new Field(k, FieldType.DECIMAL, PARAM, l); }
    private static Field sld(String k, String l, double lo, double hi) {
        return new Field(k, FieldType.SLIDER, PARAM, l).range(lo, hi, 1); }
    private static Field sld2(String k, String l, double lo, double hi) {
        return new Field(k, FieldType.SLIDER, PARAM2, l).range(lo, hi, 1); }
    private static Field tog(String k, String l, String on, String off) {
        return new Field(k, FieldType.TOGGLE, PARAM, l)
                .toggleValues(on, off); }
    private static Field tog2(String k, String l, String on, String off) {
        return new Field(k, FieldType.TOGGLE, PARAM2, l)
                .toggleValues(on, off); }
    private static Field one(String k, String l, String... o) {
        return new Field(k, FieldType.SINGLE_PICKER, PARAM, l).opts(o); }
    private static Field one2(String k, String l, String... o) {
        return new Field(k, FieldType.SINGLE_PICKER, PARAM2, l).opts(o); }
    private static Field many(String k, String l, String... o) {
        return new Field(k, FieldType.MULTI_PICKER, PARAM, l).opts(o); }
    private static Field many2(String k, String l, String... o) {
        return new Field(k, FieldType.MULTI_PICKER, PARAM2, l).opts(o); }
    private static Field app(String k, String l) {
        return new Field(k, FieldType.APP_PICKER, PARAM, l); }
    private static Field app2(String k, String l) {
        return new Field(k, FieldType.APP_PICKER, PARAM2, l); }
    private static Field contact(String k, String l) {
        return new Field(k, FieldType.CONTACT_PICKER, PARAM, l); }
    private static Field file(String k, String l) {
        return new Field(k, FieldType.FILE_PICKER, PARAM, l); }
    private static Field file2(String k, String l) {
        return new Field(k, FieldType.FILE_PICKER, PARAM2, l); }
    private static Field color(String k, String l) {
        return new Field(k, FieldType.COLOR_PICKER, PARAM, l); }
    private static Field color2(String k, String l) {
        return new Field(k, FieldType.COLOR_PICKER, PARAM2, l); }
    private static Field time(String k, String l) {
        return new Field(k, FieldType.TIME_PICKER, PARAM, l); }
    private static Field time2(String k, String l) {
        return new Field(k, FieldType.TIME_PICKER, PARAM2, l); }
    private static Field date2(String k, String l) {
        return new Field(k, FieldType.DATE_PICKER, PARAM2, l); }
    private static Field var(String k, String l) {
        return new Field(k, FieldType.VARIABLE, PARAM, l); }
    private static Field var2(String k, String l) {
        return new Field(k, FieldType.VARIABLE, PARAM2, l); }
    private static Field pwd(String k, String l) {
        return new Field(k, FieldType.PASSWORD, PARAM, l); }
    private static Field url(String k, String l) {
        return new Field(k, FieldType.URL, PARAM, l); }
    private static Field macro(String k, String l) {
        return new Field(k, FieldType.MACRO_PICKER, PARAM, l); }
    private static Field macro2(String k, String l) {
        return new Field(k, FieldType.MACRO_PICKER, PARAM2, l); }
    private static Field contact2(String k, String l) {
        return new Field(k, FieldType.CONTACT_PICKER, PARAM2, l); }
    private static Field pwd2(String k, String l) {
        return new Field(k, FieldType.PASSWORD, PARAM2, l); }

    // ---- shared option sets (engine tokens, from Macro hints) ----
    private static final String[] ON_OFF = {"on", "off"};
    private static final String[] ON_OFF_ANY = {"on", "off", ""};
    private static final String[] ON_OFF_TOGGLE = {"on", "off", ""};
    private static final String[] OPS =
            {"==", "!=", "contains", ">", "<", ">=", "<="};
    private static final String[] DAYS =
            {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
    private static final String[] MONTHS = {"1","2","3","4","5","6","7",
            "8","9","10","11","12"};
    private static final String[] SENSORS = {"light", "proximity",
            "accelerometer", "gyroscope", "magnetic", "pressure",
            "humidity", "temperature", "step", "gravity", "rotation"};
    private static final String[] STREAMS = {"media", "ring", "alarm",
            "notification", "call", "system"};
    private static final String[] WEATHER = {"clear", "cloudy", "rain",
            "snow", "storm", "fog"};

    private static final Map<String, Schema> REGISTRY =
            new LinkedHashMap<>();
    private static void T(String id, Field... fs) {
        REGISTRY.put(TRIGGER + ":" + id, new Schema(TRIGGER, id, true, fs));
    }
    private static void A(String id, Field... fs) {
        REGISTRY.put(ACTION + ":" + id, new Schema(ACTION, id, true, fs));
    }
    private static void C(String id, Field... fs) {
        REGISTRY.put(CONSTRAINT + ":" + id,
                new Schema(CONSTRAINT, id, true, fs));
    }

    static {
        // ================= TRIGGERS (explicit) =================
        T("manual"); T("charger_on"); T("charger_off"); T("wifi_off");
        T("screen_on"); T("screen_off"); T("headset_plugged");
        T("headset_unplugged"); T("proximity_near"); T("proximity_far");
        T("airplane_on"); T("airplane_off"); T("device_boot");
        T("widget_tapped"); T("tile_tapped"); T("floating_button");
        T("battery_saver_on"); T("battery_saver_off");
        T("device_unlocked"); T("nfc_on"); T("nfc_off"); T("gps_on");
        T("gps_off"); T("usb_connected"); T("usb_disconnected");
        T("dark_theme_on"); T("dark_theme_off"); T("auto_rotate_on");
        T("auto_rotate_off"); T("ringer_silent"); T("ringer_vibrate");
        T("ringer_normal"); T("ringer_not_silent"); T("dock_disconnected");
        T("mobile_data_on"); T("mobile_data_off"); T("vpn_on");
        T("vpn_off"); T("flip_face_up"); T("flip_face_down");
        T("orientation_portrait"); T("orientation_landscape");
        T("torch_on"); T("torch_off"); T("data_on"); T("data_off");
        T("app_initialized"); T("assistant_activated"); T("photo_taken");
        T("ip_address_changed");
        T("time", time("time", "Time of day").req());
        T("battery_low", sld("percent", "Battery below", 0, 100)
                .unit("%").def("20"));
        T("battery_high", sld("percent", "Battery above", 0, 100)
                .unit("%").def("80"));
        T("battery_temp_above", num("threshold", "Temperature above °C",
                -20, 80).def("40"));
        T("battery_temp_below", num("threshold", "Temperature below °C",
                -20, 80).def("10"));
        T("battery_temp_changed", var("var", "Variable for temperature"));
        T("wifi_on", tx("ssid", "SSID contains (optional)"));
        T("sms_received", contact("sender", "Sender contains (optional)"),
                tx("text", "Text contains (optional)"));
        T("call_incoming", contact("phone", "Number contains (optional)"));
        T("call_outgoing", contact("phone", "Number contains (optional)"));
        T("call_ended", contact("phone", "Number contains (optional)"));
        T("call_active", contact("phone", "Number contains (optional)"));
        T("call_missed", contact("phone", "Number contains (optional)"));
        T("notification_posted", app("pkg", "App (optional)"),
                tx("text", "Text contains (optional)"));
        T("notification_removed", app("pkg", "App (optional)"),
                tx("text", "Text contains (optional)"));
        T("app_launched", app("pkg", "App").req());
        T("activity_launched", tx("component",
                "Package or class contains").req());
        T("app_installed", app("pkg", "Apps (optional)").multi());
        T("app_removed", app("pkg", "Apps (optional)").multi());
        T("app_updated", app("pkg", "Apps (optional)").multi());
        T("app_enabled_changed", app("pkg", "App (optional)"),
                one("state", "State", "enabled", "disabled", ""));
        T("bluetooth_connected", tx("device",
                "Device name contains (optional)"));
        T("bluetooth_disconnected", tx("device",
                "Device name contains (optional)"));
        T("shake", num("threshold", "Strength threshold", 1, 60)
                .def("18"));
        T("light_above", num("threshold", "Lux above", 0, 100000)
                .def("100"));
        T("light_below", num("threshold", "Lux below", 0, 100000)
                .def("100"));
        T("location_enter", dec("lat", "Latitude").req(),
                dec("lon", "Longitude").j(",").req(),
                num("radius", "Radius", 10, 100000).j(",")
                        .unit("m").def("200"));
        T("location_exit", dec("lat", "Latitude").req(),
                dec("lon", "Longitude").j(",").req(),
                num("radius", "Radius", 10, 100000).j(",")
                        .unit("m").def("200"));
        T("calendar_soon", num("minutes", "Minutes before", 0, 10080)
                .def("15"), tx("text", "Title contains (optional)"));
        T("calendar_event_ended", tx("text", "Title contains (optional)"));
        T("nfc_tag", tx("text", "Tag id or text contains (optional)"));
        T("interval", num("count", "Every", 1, 100000).def("15"),
                one("unit", "Unit", "", "s", "m", "h").j("")
                        .empty("minutes", "دقیقه"));
        T("sunrise", tx("value", "lat,lon[,offsetMinutes] or offset only")
                .hint("Empty uses last known location"));
        T("sunset", tx("value", "lat,lon[,offsetMinutes] or offset only")
                .hint("Empty uses last known location"));
        T("webhook", num("port", "Port", 1024, 65535).def("8765"),
                tx("path", "Path").def("/hook"),
                pwd("token", "Token (recommended)"));
        T("file_changed", file("path", "File or folder").req(),
                many("events", "Events", "create", "modify", "delete",
                        "move"));
        T("file_opened", file("path", "File").req());
        T("dock_connected", one("mode", "Dock type", "", "desk", "car",
                "any"));
        T("sensor_threshold", one("sensor", "Sensor", SENSORS).edit(),
                one("op", "Comparison", "above", "below", "range"),
                dec("value", "Value"),
                dec("max", "Range max / component index"));
        T("variable_changed", var("var", "Variable"),
                one("op", "Comparison", OPS),
                tx("value", "Value"));
        T("macro_finished", macro("macro", "Macro (empty = any other)"));
        T("macro_error", macro("macro", "Macro (empty = any other)"));
        T("macro_enabled_changed", macro("macro", "Macro"),
                one("state", "State", "enabled", "disabled", ""));
        T("intent_received", tx("action", "Broadcast action").req(),
                tx("extra", "Extras key=value,key2=value2 (optional)"));
        T("clipboard_changed", tx("text", "Text contains (optional)"));
        T("automation_toggled", one("state", "State", ON_OFF_ANY));
        T("data_sms_received", num("port", "Port", 0, 65535).req());
        T("sms_sent", tx("text", "Number or text contains (optional)"));
        T("notification_button_pressed", tx("text",
                "Button text contains (optional)"));
        T("toast_shown", tx("text", "Text contains (optional)"));
        T("ble_beacon_seen", tx("device",
                "Name, MAC or service UUID contains").req());
        T("fold_angle_changed", num("threshold", "Degrees crossing",
                0, 180));
        T("signal_changed", one("state", "Signal", "", "on", "off",
                "0", "1", "2", "3", "4").edit()
                .hint("Empty, on/off, or minimum level 0-4"));
        T("roaming_changed", one("state", "Roaming", ON_OFF_ANY));
        T("cell_type_changed", one("mode", "Network type", "", "2g",
                "3g", "4g", "5g"));
        T("cell_tower_changed", tx("value", "Cell id contains (optional)"));
        T("network_transport_changed", one("mode", "Transport", "",
                "wifi", "cellular", "ethernet", "vpn", "none"));
        T("hotspot_changed", one("state", "Hotspot", ON_OFF_ANY));
        T("usb_tethering_changed", one("state", "USB tethering",
                ON_OFF_ANY));
        T("failed_unlock", num("count", "Minimum consecutive failures",
                1, 20));
        T("screen_content", tx("text", "Text contains").req());
        T("ui_clicked", tx("text", "Text or package contains (optional)"));
        T("camera_in_use_changed", one("state", "Camera", ON_OFF_ANY)
                .empty("either", "هر دو"));
        T("mic_in_use_changed", one("state", "Microphone", ON_OFF_ANY)
                .empty("either", "هر دو"));
        T("music_playing_changed", one("state", "Music", "playing",
                "paused", ""));
        T("media_track_changed", tx("text",
                "Title/artist contains (optional)"));
        T("media_button_pressed", one("action", "Button", "", "play",
                "pause", "next", "prev", "stop"));
        T("volume_button_pressed", one("direction", "Direction", "up",
                "down", ""));
        T("volume_long_press", one("direction", "Direction", "up",
                "down", ""));
        T("keyboard_changed", one("state", "Keyboard", "opened",
                "closed", ""));
        T("swipe_gesture", one("edge", "Edge", "left", "right", "top",
                "bottom").req());
        T("drawer_changed", one("state", "Drawer", "opened", "closed",
                ""));
        T("scene_event", tx("label", "Button label contains (optional)"));
        T("share_received", tx("text", "Text contains (optional)"));
        T("link_opened", tx("path", "Host/path contains (optional)"));
        T("process_text_received", tx("text",
                "Text contains (optional)"));
        T("mqtt_message", tx("host", "host:port").req(),
                tx("topic", "Topic").req(), tx("user", "User (optional)"),
                pwd("password", "Password (optional)"));
        T("email_received", tx("text",
                "Sender/subject contains (optional)"));
        T("home_assistant_state_changed", url("url", "Base URL").req(),
                tx("entity", "Entity id").req(), pwd("token", "Token"),
                tx("state", "State (optional)"));
        T("spotify_playback_changed", one("state", "Playback", "playing",
                "paused", "track", ""));
        T("android_auto_changed", one("state", "Car mode", ON_OFF_ANY));
        T("activity_recognition_changed", one("state", "Activity",
                "still", "walking", "driving", ""));
        T("sleep_detected", num("minutes",
                "Minutes still, screen off", 1, 1440).def("60"));
        T("weather_changed", tx("value", "lat,lon").req(),
                one("weather", "Condition", WEATHER));
        T("auto_sync_changed", one("state", "Auto-sync", ON_OFF_ANY));
        T("daydream_changed", one("state", "Screensaver", "started",
                "stopped", ""));
        T("work_profile_changed", one("state", "Work profile",
                ON_OFF_ANY));
        T("system_setting_changed", tx("key",
                "table:key, e.g. system:screen_brightness").req());
        T("logcat_match", tx("pattern", "Text/regex contains").req());
        T("mode_changed", tx("name", "Mode name").req(),
                one("state", "Change", "entered", "exited", ""));
        T("data_usage_threshold", num("amount", "MB today", 1, 1000000)
                .def("500"));
        T("sim_changed", one("state", "SIM", "ready", "absent", ""));
        T("accessibility_state_changed", tx("text",
                "Service/package contains (optional)"));
        T("shizuku_changed", one("state", "Shizuku", "running",
                "stopped", ""));
        T("mcp_request", num("port", "Port", 1024, 65535).def("8766"));
        T("wear_event", tx("text", "Event name contains (optional)"));
        T("run_command_received", pwd("token", "Token (optional)"));
        T("screenshot_content", tx("text", "Text contains").req(),
                num("seconds", "Check interval", 15, 3600).unit("s"),
                num("timeout", "Cooldown", 15, 86400).unit("s"));
        T("day_trigger", many("days", "Days", DAYS),
                time("time", "Time (default 00:00)"),
                tog("repeat", "Catch up missed", "catchup", ""));
        T("timer_elapsed", num("count", "Duration", 1, 1000000).def("90"),
                one("unit", "Unit", "", "s", "m", "h").j("")
                        .empty("seconds", "ثانیه"),
                tog("repeat", "Repeat", "repeat", ""));
        T("stopwatch_elapsed", num("seconds", "Seconds", 1, 86400)
                .def("60"));
        T("floating_text_clicked", tx("text",
                "Floating text contains (optional)"));
        T("floating_text_shown_hidden", one("state", "Floating text",
                "shown", "hidden", ""));
        T("priority_mode_changed", one("mode", "Mode", "", "on", "off",
                "priority", "silence", "alarms"));
        T("shortcut_tapped", tx("text",
                "Macro name or shortcut id contains (optional)"));
        T("icon_shortcut_tapped", tx("text",
                "Shortcut id contains (optional)"));
        T("terminal_storage_changed", one("state", "Shared storage",
                "ready", "not_ready", ""));
        T("wear_message_received", tx("path", "Path (optional)"),
                tx("text", "Data contains (optional)"));

        // ================= ACTIONS (explicit) =================
        A("lock_screen"); A("screenshot"); A("stop_macro");
        A("take_photo"); A("else"); A("endif"); A("end_loop");
        A("break_loop"); A("continue_loop"); A("open_call_log");
        A("expand_notifications"); A("hide_floating"); A("clear_log");
        A("open_log"); A("answer_call"); A("reject_call");
        A("daydream_start");
        A("toast", ml("text", "Message").req()
                .hint("{var} {date} {time} {battery} work"));
        A("notification", ml("text", "Notification text").req());
        A("clipboard", ml("text", "Text to copy").req());
        A("tts", ml("text", "Text to speak").req());
        A("speak_tracked", ml("text", "Text to speak").req());
        A("vibrate", sld("duration", "Vibrate", 50, 5000).unit("ms")
                .range(50, 5000, 50).def("500"));
        A("flashlight", one("state", "Flashlight", ON_OFF_TOGGLE)
                .empty("toggle", "تغییر وضعیت"));
        A("open_app", app("pkg", "App").req());
        A("open_activity", tx("component",
                "Component package/class").req()
                .hint("e.g. com.android.settings/.Settings"));
        A("open_url", url("url", "URL").req());
        A("http_get", url("url", "URL").req(),
                var2("var2", "Variable for response (optional)"));
        A("http_request", url("url", "URL").req(),
                ml2("headers", "Method / headers / body")
                        .hint("Line1: METHOD, optional var=name, "
                                + "Header: value lines, blank line, body"));
        A("shell", ml("code", "Shell command").req(),
                var2("var2", "Variable for output (optional)"));
        A("python", ml("code", "Python code").req(),
                var2("var2", "Variable for output (optional)"));
        A("termux_command", ml("code", "Command").req(),
                tx2("value", "Variable for output, or 'external'"));
        A("root_shell", ml("code", "Command (su)").req(),
                var2("var2", "Variable for output (optional)"));
        A("shizuku_shell", ml("code", "Command (Shizuku)").req(),
                var2("var2", "Variable for output (optional)"));
        A("privileged_shell", ml("code", "Command (privileged)").req(),
                var2("var2", "Variable for output (optional)"));
        A("plugin_action", ml("config",
                "Plugin config (use Choose plugin)").req()
                .hint("Stored plugin configuration; pick a plugin "
                        + "with the button above the fields"),
                var2("var2", "Variable for result (optional)"));
        A("javascript", ml("code", "JavaScript code").req(),
                var2("var2", "Variable for result (optional)"));
        A("java_code", ml("code", "Java code").req(),
                var2("var2", "Variable for output (optional)"));
        A("volume", sld("percent", "Media volume", 0, 100).unit("%")
                .def("50"));
        A("brightness", sld("percent", "Brightness", 0, 100).unit("%")
                .def("50"));
        A("wait", new Field("seconds", FieldType.DECIMAL, PARAM,
                "Wait").def("5").unit("s"));
        A("clipboard_get", var("var", "Variable").req());
        A("send_sms", contact("phone", "Phone number").req(),
                ml2("message", "Message text").req());
        A("forward_sms", contact("phone", "Destination number").req(),
                ml2("message", "Message (empty = last received SMS)"));
        A("send_data_sms", contact("phone", "Phone number").req(),
                num("port", "Port", 0, 65535).req(),
                ml2("message", "Text payload"));
        A("make_call", contact("phone", "Phone number").req());
        A("wifi_toggle", one("state", "Wi-Fi", ON_OFF).req());
        A("bluetooth_toggle", one("state", "Bluetooth", ON_OFF).req());
        A("dnd", one("state", "Do Not Disturb", ON_OFF).req());
        A("screen_timeout", num("seconds", "Screen timeout", 5, 86400)
                .unit("s").def("120"));
        A("ui_click", tx("text", "Visible text, or id:view_id").req());
        A("ui_set_text", tx("text",
                "Field text or id:view_id (empty = focused)"),
                ml2("value", "Text to set"));
        A("ui_paste", ml("text", "Text to paste (empty = clipboard)"));
        A("replace_selected_text", ml("text", "Replacement text").req());
        A("global_action", one("action", "Global action", "back",
                "home", "recents", "notifications", "quicksettings",
                "split").req());
        A("press_system_button", one("action", "Button", "back",
                "home", "recents", "notifications", "quicksettings",
                "split").req());
        A("set_wallpaper", file("path", "Image path or https URL").req()
                .edit());
        A("record_audio", num("seconds", "Record", 1, 3600).unit("s")
                .def("10"), file2("path", "Output file (optional)"));
        A("record_video", num("seconds", "Max duration", 1, 3600)
                .unit("s"), var2("var2", "Variable for result"));
        A("email", new Field("email", FieldType.EMAIL, PARAM,
                "Recipient").req(), tx2("subject", "Subject"),
                ml2("body", "Body"));
        A("calendar_add", tx("title", "Event title").req(),
                date2("date", "Date"), time2("time", "Time").j(" "),
                num2("duration", "Duration", 1, 10080).unit("min")
                        .def("60"));
        A("get_calendar", num("count", "Days ahead", 1, 365).def("7"),
                var2("var2", "Variable for events"));
        A("contacts_lookup", contact("contact", "Contact name contains")
                .byName().req(),
                var2("var2", "Variable for result"));
        A("file_write", file("path", "Path (prefix append: to append)")
                .req(), ml2("text", "Text to write"));
        A("file_read", file("path", "Path").req(),
                var2("var2", "Variable for contents"));
        A("file_delete", file("path", "Path").req());
        A("file_copy", file("source", "Source path").req(),
                file("dest", "Destination path").req());
        A("zip", file("source", "Source file/folder").req(),
                file("dest", "Destination .zip path").req());
        A("unzip", file("source", "Zip path").req(),
                file("dest", "Destination folder").req());
        A("export_macros", file("path", "Export file path").req(),
                var2("var2", "Variable for result"));
        A("import_macros", file("path", "Import file path").req(),
                var2("var2", "Variable for summary"));
        A("ocr_image", file("path", "Image path").req(),
                var2("var2", "Variable for text"));
        A("json_parse", ml("input", "JSON text or {variable}").req(),
                tx2("jsonpath", "Path, e.g. data.items.0.name"),
                var2("var2", "Variable"));
        A("json_output", ml("input", "key=value lines or JSON object")
                .req(), tx2("value", "Variable, or variable|file path"));
        A("regex_replace", ml("input", "Input text").req(),
                tx2("pattern", "Regex pattern"),
                tx2("replacement", "Replacement ($1 ok)").j("\n"),
                var2("var2", "Variable (optional)").j("\n"));
        A("math", tx("expression", "Expression").req()
                .hint("e.g. ({count}+1)*2"),
                var2("var2", "Variable for result"));
        A("datetime_format", tx("format", "Pattern").def("yyyy-MM-dd HH:mm"),
                var2("var2", "Variable"));
        A("random", num("min", "Minimum", -1000000, 1000000).def("1"),
                num("max", "Maximum", -1000000, 1000000).j("-").def("100"),
                var2("var2", "Variable")
                        .hint("Comma-list form: use Advanced raw"));
        A("play_sound", one("sound", "Sound", "ringtone",
                "notification", "alarm", "chime_soft", "chime_bright",
                "bell_gentle", "alarm_rise", "alarm_pulse", "notify_pop",
                "notify_two_tone", "success", "warning", "morning",
                "tick", "done").edit()
                .hint("Or type an audio file path"));
        A("media_control", one("action", "Media", "play", "pause",
                "toggle", "next", "prev", "stop").req());
        A("set_var", var("var", "Variable name or path").req(),
                ml2("value", "Value"));
        A("dialog", ml("message", "Message").req(),
                var2("var2", "Variable for ok/cancel"));
        A("confirm_next", ml("message", "Confirmation message").req(),
                var2("var2", "Variable for ok/cancel"));
        A("if_confirmed", ml("message", "Confirmation message").req(),
                var2("var2", "Variable for ok/cancel"));
        A("else_if_confirmed", ml("message", "Confirmation message")
                .req(), var2("var2", "Variable for ok/cancel"));
        A("repeat_previous", num("count", "Repeat previous action",
                1, 100).def("1"));
        A("if_condition", var("var", "Variable"),
                one("op", "Comparison", OPS), tx("value", "Value"));
        A("if", var("var", "Variable / condition"),
                one("op", "Comparison", OPS), tx("value", "Value")
                        .hint("Or a condition like battery_gte:50 "
                                + "(Advanced raw)"));
        A("loop", tx("value", "Count, while:name|op|value, "
                + "or foreach:item|arrayVar").req().def("5"));
        A("run_macro", macro("macro", "Macro").req());
        A("enable_macro", macro("macro", "Macro").req());
        A("disable_macro", macro("macro", "Macro").req());
        A("cancel_active_macro", macro("macro",
                "Macro (empty = this macro)"));
        A("terminate_running", macro("macro",
                "Macro (empty = all other running)"));
        A("create_shortcut", macro("macro", "Macro").req());
        A("configure_widget_button", macro("macro", "Macro").req(),
                tx2("value", "Widget id (empty = all)"));
        A("run_block", macro("macro", "Action block").req(),
                tx2("input", "Inputs a=1,b={x}; outputs after ';'"));
        A("var_op", var("var", "Variable or path").req(),
                tx2("value", "Operation, e.g. push:value, pop, sort"));
        A("scene_dialog", ml("text", "Text (title|text also works)").req(),
                tx2("buttons", "Buttons, comma-separated"),
                var2("var2", "Variable for choice"));
        A("floating_button", one("state", "Floating button", "on",
                "off", "toggle"), macro2("macro", "Macro it runs"));
        A("floating_text", ml("text", "Text to show").req(),
                tx2("macro", "Macro to run on tap (optional)"));
        A("say_time", one("mode", "Clock", "", "12h", "24h"));
        A("voice_input", var("var", "Variable for recognized text"),
                one2("language", "Language", "", "fa-IR", "en-US")
                        .edit());
        A("voice_search", one("language", "Language", "", "fa-IR",
                "en-US").edit());
        A("speakerphone", one("state", "Speakerphone", ON_OFF_TOGGLE)
                .empty("toggle", "تغییر وضعیت"));
        A("mute_mic", one("state", "Microphone mute", ON_OFF_TOGGLE)
                .empty("toggle", "تغییر وضعیت"));
        A("clear_variables", tx("value",
                "Names, pattern:*_tmp, regex:... (empty = all)"));
        A("delete_var", tx("value",
                "Name/path, names, pattern:*_tmp or regex:...").req());
        A("enable_category", tx("category", "Category name(s)").req());
        A("disable_category", tx("category", "Category name(s)").req());
        A("auto_rotate", one("state", "Auto-rotate", "on", "off",
                "toggle"));
        A("auto_sync", one("state", "Auto-sync", "on", "off", "toggle"));
        A("screen_wake", tx("seconds", "Seconds, or 'off'").def("10"));
        A("dim_screen", tx("percent", "Dim percent 0-100, or 'off'"));
        A("key_event", one("key", "Key", "back", "home", "recents",
                "notifications", "quicksettings", "volume_up",
                "volume_down", "enter").edit()
                .hint("Or a numeric key code"));
        A("read_screen", var("var", "Variable for screen text"));
        A("check_text_screen", tx("text", "Text to find").req(),
                var2("var2", "Variable for true/false"));
        A("check_text_screenshot", tx("text",
                "Text contains, or re:regex").req(),
                var2("var2", "Variable for true/false"));
        A("check_image_screen", file("path", "Template image path").req(),
                num2("threshold", "Match threshold", 1, 100).unit("%"),
                var2("var2", "Variable"));
        A("check_pixel_color", tx("x", "X (px or %)").req(),
                tx("y", "Y (px or %)").j(",").req(),
                color2("color", "Colour"),
                num2("tolerance", "Tolerance", 0, 255),
                var2("var2", "Variable"));
        A("notification_clear", tx("text",
                "Package or text contains (optional)"));
        A("notification_dismiss", tx("text",
                "Package or text contains (optional)"));
        A("restore_notifications", tx("text",
                "Package or text contains (optional)"));
        A("get_notifications", var("var", "Variable for notifications"),
                tx2("pkg", "Only these packages, comma-separated"));
        A("notification_click", tx("text",
                "Package or text contains (optional)"),
                tx2("value", "Action button text or number"));
        A("notification_reply", tx("text", "Package or text contains")
                .req(), ml2("message", "Reply text").req());
        A("kill_background", app("pkg", "App (empty = all user apps)"));
        A("force_stop_app", app("pkg", "App").req());
        A("clear_app_data_privileged", app("pkg", "App").req());
        A("disable_app", app("pkg", "App").req(),
                one("state", "State", "disable", "enable"));
        A("app_notification_settings", app("pkg", "App").req(),
                one("state", "Notifications", "", "on", "off"));
        A("installed_apps", var("var", "Variable for app list"),
                tog2("all", "Include system apps", "all", ""));
        A("send_intent", ml("value",
                "action|package-or-component|key=value,...").req(),
                one2("mode", "Send as", "broadcast", "activity",
                        "service"));
        A("share_text", ml("text", "Text to share").req(),
                tx2("subject", "Subject (optional)"));
        A("share_location", tx("text", "Text before maps link"),
                app2("pkg", "Share directly with app (optional)"));
        A("open_last_photo", app("pkg", "Viewer app (optional)"));
        A("biometric_auth", var("var", "Variable for result"));
        A("set_alarm", time("time", "Alarm time (or type 'dismiss')")
                .edit(), tx2("label", "Label"),
                many2("days", "Repeat days", DAYS).pre("days="));
        A("stopwatch", one("action", "Stopwatch", "start", "pause",
                "reset", "reset_start").edit()
                .hint("Or a variable name to read elapsed ms"));
        A("sync_now", tx("value", "Sync authority (optional)"));
        A("set_ringtone", file("path",
                "URI, file path or ringtone name").edit());
        A("set_notification_sound", file("path",
                "URI, file path or sound name").edit());
        A("tile_state", macro("macro", "Macro for the tile"),
                one("state", "Tile state", "", "on", "off", "inactive"));
        A("widget_refresh", macro("macro", "Macro (optional)"));
        A("connectivity_check", tx("host", "Host/site (optional)"),
                var2("var2", "Variable for result"));
        A("wifi_scan", var("var", "Variable for networks"));
        A("data_used", var("var", "Variable for usage"),
                num2("count", "Days", 1, 365),
                one2("mode", "Network", "all", "cellular", "wifi"),
                one2("unit", "Unit", "bytes", "kb", "mb", "gb"));
        A("sensor_read", one("sensor", "Sensor", SENSORS).edit(),
                var("var", "Variable (optional)"));
        A("sound_level", var("var", "Variable for dB level"),
                num2("duration", "Capture", 100, 10000).unit("ms"));
        A("force_location", var("var", "Variable for lat,lon"),
                num2("timeout", "Timeout", 1, 120).unit("s"));
        A("encrypt_text", pwd("password", "Passphrase").req(),
                ml("text", "Text to encrypt").req(),
                var2("var2", "Variable for result"));
        A("decrypt_text", pwd("password", "Passphrase").req(),
                ml("text", "Encrypted text").req(),
                var2("var2", "Variable for result"));
        A("udp_send", tx("host", "host:port").req(),
                ml2("message", "Message").req());
        A("mqtt_publish", tx("host", "host:port").req(),
                tx("topic", "Topic").req(),
                ml2("payload", "Payload (optional first line "
                        + "user=... pass=...)"));
        A("home_assistant", url("url", "Base URL").req(),
                tx("service", "domain.service").req(),
                pwd("token", "Token"), ml2("input", "JSON data (optional)"));
        A("contact_via_app", one("mode", "App", "whatsapp", "telegram",
                "signal", "sms").req(),
                contact2("phone", "Phone number"),
                ml2("message", "Message (optional)"));
        A("ringer_mode", one("mode", "Ringer mode", "normal", "vibrate",
                "silent").req());
        A("qr_generate", ml("text", "Text/URL to encode").req(),
                var2("var2", "Variable for PNG path"));
        A("read_qr", var("var", "Variable for result"),
                file2("path", "Image to decode (optional)"));
        A("silent_vibrate", tog("state", "Vibrate mode", "on", "off"));
        A("volume_stream", one("stream", "Stream", STREAMS),
                sld("percent", "Volume", 0, 100).unit("%"),
                tog("show", "Show volume popup", "show", ""));
        A("volume_increment", one("direction", "Direction", "up",
                "down").req(), num2("step", "Steps", 1, 20).def("1"),
                tog2("show", "Show volume popup", "show", ""));
        A("show_volume_popup", one("stream", "Stream", "", "media",
                "ring", "alarm", "notification", "call", "system"));
        A("wait_until", tx("condition",
                "Condition or trigger:triggerId").req(),
                num2("timeout", "Timeout", 0, 3600).unit("s").def("60"),
                num2("poll", "Poll interval", 100, 60000).unit("ms")
                        .def("1000"),
                var2("var2", "Variable for result"));
        A("set_app_icon", one("choice", "App icon", "default", "bolt",
                "dark", "light", "star", "heart", "terminal", "list"),
                var2("var2", "Variable for result"));
        A("set_notification_icon", one("choice", "Notification icon",
                "default", "bolt", "bell", "star", "moon", "sun",
                "heart", "list"), var2("var2", "Variable for result"));
        A("terminal_storage_setup", one("mode", "Setup", "setup",
                "request", "all_files", "status", "remove"),
                var2("var2", "Variable for status"));
        A("wear_bridge_send", tx("path", "Path").def("/mdauto/notify"),
                ml("text", "Data").req(),
                app2("pkg", "Companion package (optional)"));
        A("wear_send", ml("text", "Message for watch").req());
        A("clear_dialog", one("which", "Clear", "", "dialog", "scene",
                "drawer", "floating"));
        A("heads_up_notifications", one("state", "Heads-up", "on",
                "off", "toggle"));
        A("http_response", ml("text", "Response text/JSON"),
                num2("value", "HTTP status code", 100, 599).def("200"));
        A("ai_extended", one("mode", "Mode", "describe_image",
                "generate_image", "transcribe", "summarise_macros"),
                url("url", "Endpoint"), tx("name", "Model"),
                pwd("token", "API key or {var}"),
                ml2("input", "Image/audio path or prompt"));
        A("ai_text", one("mode", "Mode", "query", "rewrite",
                "summarise", "proofread", "translate:fa").edit(),
                url("url", "Endpoint"), tx("name", "Model"),
                pwd("token", "API key or {var}"),
                ml2("input", "Input text"));
        A("log_action", ml("text", "Log text").req(),
                tx2("label", "Level/tag prefix (optional)"));
        A("set_location_update_rate", num("seconds", "Interval", 1,
                3600).unit("s"), num("radius", "Distance", 0, 10000)
                        .unit("m"));
        A("enable_trigger", tx("value",
                "Trigger id, or macro name:trigger id").req());
        A("disable_trigger", tx("value",
                "Trigger id, or macro name:trigger id").req());
        A("set_airplane_mode", one("state", "Airplane mode", ON_OFF)
                .req());
        A("set_mobile_data", one("state", "Mobile data", ON_OFF).req());
        A("set_gps_mode", one("mode", "Location", "on", "off", "high",
                "battery", "device").req());
        A("set_nfc", one("state", "NFC", ON_OFF).req());
        A("set_hotspot", one("state", "Hotspot", "on", "off", "local"),
                tx2("ssid", "Local hotspot SSID"),
                pwd2("password", "Password"));
        A("set_bluetooth_tethering", one("state", "Bluetooth tethering",
                ON_OFF).req());
        A("set_usb_tethering", one("state", "USB tethering", ON_OFF)
                .req());
        A("force_rotation", one("mode", "Rotation", "portrait",
                "landscape", "reverse_portrait", "reverse_landscape",
                "auto").req());
        A("ambient_display_set", one("state", "Ambient display",
                ON_OFF).req());
        A("dark_theme_set", one("state", "Dark theme", "on", "off",
                "auto").req());
        A("immersive_mode", num("seconds", "Fullscreen for", 1, 3600)
                .unit("s").def("30"));
        A("capture_next_tap", var("var", "Variable for x,y"),
                num2("timeout", "Timeout", 1, 300).unit("s"));
        A("block_touches", tog("state", "Block touches", "on", "off"),
                num2("seconds", "Auto-off after", 1, 300).unit("s")
                        .def("30"));
        A("screenshot_ocr", var("var", "Variable for text"));
        A("animation_overlay", ml("text", "Text to animate").req(),
                num2("seconds", "Seconds", 1, 60),
                one2("style", "Style", "bounce", "fade", "pulse"));
        A("app_drawer_overlay", tx("text", "Filter contains (optional)"));
        A("launch_shortcut", tx("value",
                "Shortcut id, or package|shortcut id").req());
        A("upload_file", url("url", "Upload URL").req(),
                file2("path", "File path").req(),
                tx2("name", "Form field name"),
                var2("var2", "Variable"));
        A("pin_unlock", pwd("pin", "PIN digits").req());
        A("reboot_device", one("mode", "Reboot to", "", "recovery",
                "bootloader"));
        A("battery_saver_set", one("state", "Battery saver", ON_OFF)
                .req());
        A("car_mode_set", one("state", "Car mode", ON_OFF).req());
        A("set_keyboard", tx("value", "IME id, or 'picker'").req());
        A("set_language", tx("language", "Language tag, e.g. fa-IR")
                .req(), one2("mode", "Scope", "", "system"));
        A("set_assistant", tx("value", "Package/component, or 'request'")
                .req());
        A("display_density_set", tx("value", "DPI, or 'reset'").req());
        A("font_scale_set", new Field("value", FieldType.DECIMAL,
                PARAM, "Font scale").def("1.15"));
        A("invert_colors_set", one("state", "Invert colours", ON_OFF)
                .req());
        A("secure_setting_write", tx("value",
                "table:key=value, e.g. global:zen_mode=1").req());
        A("accessibility_service_toggle", tx("component", "Component")
                .req(), one("state", "State", "on", "off"));
        A("app_setting", one("value", "Setting", "automation=on",
                "automation=off", "monitor=restart", "open=settings",
                "open=accessibility", "open=notifications",
                "open=usage", "open=overlay", "open=admin").edit());
        A("persistent_notification", tx("title", "Title (or 'off')"),
                ml("text", "Text"));
        A("mcp_respond", ml("text", "Response text/JSON"));
        A("create_chart", one("mode", "Chart type", "bar", "line",
                "pie"), tx("title", "Title"),
                tx("input", "label=value,label2=value2"),
                file2("path", "Output PNG path (optional)"),
                var2("var2", "Variable"));
        A("mutex_lock", tx("name", "Lock name").req(),
                num("timeout", "Timeout", 0, 3600).unit("s"));
        A("mutex_unlock", tx("name", "Lock name").req());
        A("samsung_routine", tx("name", "Routine name/id").req());
        A("disable_camera", tog("state", "Disable camera", "on", "off"));
        A("drawer_show", one("state", "Drawer", "on", "off", "toggle"),
                tx2("category", "Category filter (optional)"));
        A("scene_show", tx("title", "Title"),
                ml("text", "Text"), tx("buttons", "Buttons, comma-separated"),
                var2("var2", "Variable for tapped button"));
        A("edge_light", tx("seconds", "Seconds, or 'off'").def("5"),
                color2("color", "Colour"));
        A("camera_circle", tx("seconds", "Seconds, or 'off'").def("5"),
                color2("color", "Colour"));
        A("set_mode", tx("name", "Mode name").req(),
                one("state", "State", "on", "off", "toggle"));
        A("gesture_swipe", tx("value",
                "x1,y1,x2,y2 or tap:x,y").req(),
                num2("duration", "Duration", 10, 10000).unit("ms"));
        A("ui_scroll", one("direction", "Scroll", "forward",
                "backward", "up", "down", "left", "right").req());
        A("clear_call_log", contact("phone",
                "Number contains (empty = all)"));

        // ================= CONSTRAINTS (explicit) =================
        C("wifi_connected"); C("wifi_disconnected"); C("screen_on");
        C("screen_off"); C("charging"); C("not_charging");
        C("device_locked"); C("device_unlocked");
        C("headphones_connected"); C("headphones_disconnected");
        C("airplane_mode"); C("airplane_off"); C("mobile_data");
        C("mobile_data_off"); C("roaming"); C("not_roaming");
        C("roaming_setting"); C("roaming_setting_off"); C("vpn_active");
        C("vpn_inactive"); C("nfc_on"); C("nfc_off"); C("gps_on");
        C("gps_off"); C("in_call"); C("not_in_call"); C("music_active");
        C("music_inactive"); C("dark_theme"); C("light_theme");
        C("auto_rotate"); C("auto_rotate_off"); C("torch_on");
        C("torch_off"); C("battery_saver"); C("battery_saver_off");
        C("accessibility_on"); C("accessibility_off");
        C("data_available"); C("data_unavailable"); C("auto_brightness");
        C("dnd_off"); C("launcher_foreground"); C("calendar_free");
        C("time_range", time("time", "From").def("22:00"),
                time("time2", "To").j("-").def("07:00"));
        C("battery_gte", sld("percent", "Battery at least", 0, 100)
                .unit("%").def("50"));
        C("battery_lte", sld("percent", "Battery at most", 0, 100)
                .unit("%").def("50"));
        C("volume_gte", sld("percent", "Media volume at least", 0, 100)
                .unit("%"));
        C("volume_lte", sld("percent", "Media volume at most", 0, 100)
                .unit("%"));
        C("volume_eq", sld("percent", "Media volume equals", 0, 100)
                .unit("%"));
        C("brightness_gte", sld("percent", "Brightness at least", 0,
                100).unit("%"));
        C("brightness_lte", sld("percent", "Brightness at most", 0,
                100).unit("%"));
        C("brightness_eq", sld("percent", "Brightness equals", 0, 100)
                .unit("%"));
        C("notification_volume", one("op", "Comparison", "", ">=",
                "<=", "==", ">", "<"),
                sld("percent", "Notification volume", 0, 100).unit("%"));
        C("var_compare", var("var", "Variable"),
                one("op", "Comparison", OPS), tx("value", "Value"));
        C("compare_value", tx("value", "Left value ({var} works)"),
                one("op", "Comparison", OPS),
                tx("extra", "Right value"));
        C("day_of_week", many("days", "Days", DAYS));
        C("day_of_month", many("days", "Days of month",
                "1","2","3","4","5","6","7","8","9","10","11","12","13",
                "14","15","16","17","18","19","20","21","22","23","24",
                "25","26","27","28","29","30","31"));
        C("month", many("days", "Months", MONTHS));
        C("daytime", one("mode", "Daytime", "day", "night").req());
        C("bt_connected", tx("device",
                "Device name contains (optional)"));
        C("bt_disconnected", tx("device",
                "Device name contains (optional)"));
        C("app_installed", app("pkg", "App").req());
        C("app_not_installed", app("pkg", "App").req());
        C("app_enabled", app("pkg", "App").req());
        C("app_disabled", app("pkg", "App").req());
        C("foreground_app", app("pkg", "Foreground app").req());
        C("dnd_on", one("mode", "DND mode", "", "priority", "silence",
                "alarms", "any"));
        C("battery_temp_gte", num("threshold", "Battery temp at least °C",
                -20, 80));
        C("battery_temp_lte", num("threshold", "Battery temp at most °C",
                -20, 80));
        C("battery_temp_eq", num("threshold", "Battery temp equals °C",
                -20, 80));
        C("calendar_busy", tx("text", "Title contains (optional)"));
        C("time_since_boot_gte", num("minutes",
                "Minutes since boot at least", 0, 1000000));
        C("time_since_boot_lte", num("minutes",
                "Minutes since boot at most", 0, 1000000));
        C("macro_enabled", macro("macro", "Macro").req());
        C("macro_disabled", macro("macro", "Macro").req());
        C("system_setting", tx("value",
                "table:key=value or table:key|op|value").req());
        C("ssid_match", tx("ssid", "SSID contains").req());
        C("ip_match", tx("value", "IP address/prefix contains").req());
        C("ringer_mode_is", one("mode", "Ringer mode", "normal",
                "vibrate", "silent").req());
        C("logic", ml("condition", "Logic expression").req()
                .hint("e.g. wifi_connected AND NOT screen_off"));
        C("cell_tower_match", tx("value", "Cell id contains").req());
        C("geofence_state", dec("lat", "Latitude").req(),
                dec("lon", "Longitude").j(",").req(),
                num("radius", "Radius", 10, 100000).j(",").unit("m"),
                one("state", "Position", "inside", "outside"));
        C("light_level", one("op", "Comparison", ">", "<", ">=", "<=",
                "=="), num("threshold", "Lux", 0, 100000));
        C("proximity_state", one("state", "Proximity", "near", "far")
                .req());
        C("sensor_value", one("sensor", "Sensor", SENSORS).edit(),
                one("op", "Comparison", OPS), dec("value", "Value"),
                num("count", "Component index (optional)", 0, 10));
        C("device_orientation_is", one("mode", "Orientation",
                "face_up", "face_down", "portrait", "landscape").req());
        C("fold_angle_is", one("op", "Comparison", ">", "<", ">=",
                "<="), num("threshold", "Degrees", 0, 180));
        C("camera_in_use", tog("state", "Camera in use", "", "off"));
        C("mic_in_use", tog("state", "Microphone in use", "", "off"));
        C("clipboard_match", tx("text", "Clipboard contains").req());
        C("notification_present", app("pkg", "App (optional)"),
                tx("text", "Text contains (optional)"));
        C("ambient_display_on", tog("state", "Ambient display", "",
                "off"));
        C("keyboard_showing", tog("state", "Keyboard showing", "",
                "off"));
        C("android_auto_connected", tog("state", "Car mode", "",
                "off"));
        C("work_profile_on", tog("state", "Work profile", "", "off"));
        C("usb_device_connected", tx("device",
                "Device name/vendor contains (optional)"));
        C("usb_tethering_on", tog("state", "USB tethering", "", "off"));
        C("hotspot_on", tog("state", "Hotspot", "", "off"));
        C("data_used_amount", num("count", "Days", 1, 365).def("1"),
                one("op", "Comparison", OPS),
                num("amount", "MB", 0, 1000000));
        C("stopwatch_state", one("state", "Stopwatch", "running",
                "stopped").edit()
                .hint("Or >=seconds / <=seconds"));
        C("last_run_age", macro("macro", "Macro").req(),
                one("op", "Comparison", OPS),
                num("age", "Minutes", 0, 1000000));
        C("invocation_is", tx("value",
                "Trigger id(s), comma-separated").req());
        C("mode_active", tx("name", "Mode name").req(),
                tog("state", "Mode active", "", "off"));
        C("overlay_showing", one("which", "Overlay", "drawer",
                "scene", "edge_light", "camera_circle", "floating",
                "animation", "block_touches"),
                tog("state", "Showing", "", "off"));
        C("tile_state_is", one("state", "Tile state", "on", "off",
                "inactive").edit().hint("Or label contains"));
        C("speaking", tog("state", "TTS speaking", "", "off"));
        C("is_rooted", tog("state", "Device rooted", "", "off"));
        C("adb_hacked", tog("state", "ADB secure settings", "", "off"));
        C("shizuku_state", one("state", "Shizuku", "running",
                "installed", "stopped").req());
        C("home_assistant_state_is", url("url", "Base URL").req(),
                tx("entity", "Entity id").req(), pwd("token", "Token"),
                tx("state", "Expected state"));
        C("mqtt_topic_value_is", tx("host", "host:port").req(),
                tx("topic", "Topic").req(), tx("value", "Expected value"),
                tx("user", "User (optional)"),
                pwd("password", "Password (optional)"));
        C("wear_connected", tx("device",
                "Device name contains (optional)"));
        C("plugin_condition", ml("config",
                "Plugin config (use Choose plugin)").req()
                .hint("Stored plugin configuration; pick a plugin "
                        + "with the button above the fields"));
        C("signal_level", one("op", "Comparison", ">=", "<=", "==",
                ">", "<"), sld("level", "Signal level", 0, 4));
        C("network_transport_is", one("mode", "Transport", "wifi",
                "cellular", "ethernet", "vpn", "none").req());
        C("sim_ready", tog("state", "SIM ready", "", "off"));
        C("activity_is", one("state", "Activity", "still", "walking",
                "driving").req());
        C("weather_is", tx("value", "lat,lon").req(),
                one("weather", "Condition", WEATHER));
        C("automation_enabled", tog("state", "Automation enabled", "",
                "off"));
        C("trigger_enabled", tx("value",
                "Trigger id or macro name:trigger id").req(),
                tog("state", "Trigger enabled", "", "off"));
        C("macro_running", macro("macro", "Macro").req(),
                tog("state", "Macro running", "", "off"));
        C("category_enabled", tx("category", "Category").req(),
                tog("state", "Category enabled", "", "off"));
        C("auto_sync_on", tog("state", "Auto-sync", "", "off"));
        C("speakerphone_on", tog("state", "Speakerphone", "", "off"));
        C("shared_storage_ready", tog("state", "Shared storage ready",
                "", "off"));
        C("wear_bridge_connected", tx("value",
                "Heartbeat minutes or companion package (optional)"));
        C("floating_text_showing", tog("state", "Floating text", "",
                "off"));
        C("floating_button_showing", tog("state", "Floating button",
                "", "off"));
    }

    // ================= lookup + generic typed fallback =================

    /** Explicit schema if one exists, else a typed generic schema
     *  inferred from the existing Macro param hints. Never null. */
    public static Schema schemaFor(int kind, String id) {
        String clean = baseType(id);
        Schema s = REGISTRY.get(kind + ":" + clean);
        return s != null ? s : genericSchema(kind, clean);
    }

    public static boolean hasExplicit(int kind, String id) {
        return REGISTRY.containsKey(kind + ":" + baseType(id));
    }

    public static int explicitCount() { return REGISTRY.size(); }

    public static int explicitCount(int kind) {
        int n = 0;
        for (Schema s : REGISTRY.values()) if (s.kind == kind) n++;
        return n;
    }

    public static List<String> explicitIds(int kind) {
        List<String> out = new ArrayList<>();
        for (Schema s : REGISTRY.values())
            if (s.kind == kind) out.add(s.id);
        return out;
    }

    /** "explicit/total" coverage against the live Macro id lists. */
    public static String coverage(int kind) {
        String[] ids = kind == TRIGGER ? Macro.TRIGGERS
                : kind == ACTION ? Macro.ACTIONS : Macro.CONSTRAINTS;
        int n = 0;
        for (String id : ids) if (hasExplicit(kind, id)) n++;
        return n + "/" + ids.length;
    }

    private static Schema genericSchema(int kind, String id) {
        String hint1, hint2 = "";
        if (kind == TRIGGER) hint1 = Macro.triggerParamHint(id);
        else if (kind == CONSTRAINT) hint1 = Macro.constraintParamHint(id);
        else {
            String[] h = Macro.actionParamHints(id);
            hint1 = h[0]; hint2 = h[1];
        }
        List<Field> fs = new ArrayList<>();
        Field f1 = inferField("value", hint1, PARAM);
        if (f1 != null) fs.add(f1);
        if (kind == ACTION) {
            Field f2 = inferField("value2", hint2, PARAM2);
            if (f2 != null) fs.add(f2);
        }
        // Unknown id with no hints at all: keep both raw text fields so
        // nothing is lost in the editor.
        if (fs.isEmpty() && !isKnown(kind, id)) {
            fs.add(tx("value", "Value"));
            if (kind == ACTION) fs.add(tx2("value2", "Value 2"));
        }
        return new Schema(kind, id, false,
                fs.toArray(new Field[0]));
    }

    private static boolean isKnown(int kind, String id) {
        String[] ids = kind == TRIGGER ? Macro.TRIGGERS
                : kind == ACTION ? Macro.ACTIONS : Macro.CONSTRAINTS;
        for (String s : ids) if (s.equals(id)) return true;
        return false;
    }

    /** Infer a typed field from an existing English param hint. */
    static Field inferField(String key, String hint, int target) {
        if (hint == null || hint.trim().isEmpty()) return null;
        String h = hint.toLowerCase(java.util.Locale.US);
        if (h.startsWith("no parameter")) return null;
        Field f;
        if (h.contains("percent") || h.contains("0-100"))
            f = new Field(key, FieldType.SLIDER, target, "Percent")
                    .range(0, 100, 1).unit("%");
        else if (h.contains("on or off") || h.contains("on, off"))
            f = new Field(key, FieldType.SINGLE_PICKER, target, "State")
                    .opts("on", "off", "");
        else if (h.contains("package"))
            f = new Field(key, FieldType.APP_PICKER, target, "App");
        else if (h.contains("phone number"))
            f = new Field(key, FieldType.CONTACT_PICKER, target,
                    "Phone number");
        else if (h.contains("#rrggbb") || h.contains("colour")
                || h.contains("color"))
            f = new Field(key, FieldType.COLOR_PICKER, target, "Colour");
        else if (h.contains("hh:mm"))
            f = new Field(key, FieldType.TIME_PICKER, target, "Time");
        else if (h.contains("path") || h.contains("file"))
            f = new Field(key, FieldType.FILE_PICKER, target, "File");
        else if (h.contains("variable"))
            f = new Field(key, FieldType.VARIABLE, target, "Variable");
        else if (h.contains("https://") || h.contains("url"))
            f = new Field(key, FieldType.URL, target, "URL");
        else if (h.contains("password") || h.contains("passphrase")
                || h.contains("token"))
            f = new Field(key, FieldType.PASSWORD, target, "Secret");
        else if (h.contains("seconds") || h.contains("minutes")
                || h.contains("lux") || h.contains("degrees")
                || h.contains("port") || h.contains("number")
                || h.contains("days") || h.contains("count"))
            f = new Field(key, FieldType.NUMBER, target, "Number")
                    .range(0, 1000000, 1);
        else if (h.contains("code") || h.contains("json")
                || h.contains("body") || h.contains("text"))
            f = new Field(key, FieldType.MULTILINE, target, "Text");
        else
            f = new Field(key, FieldType.TEXT, target, "Value");
        f.hintEn = hint;
        return f;
    }

    // ================= labels + summary sentences =================

    /** Optional label source so MainActivity can pass its own fa
     *  labels: (kind, id, fa) -> label. */
    public interface LabelProvider {
        String label(int kind, String id, boolean fa);
    }

    public static String label(int kind, String id, boolean fa) {
        String clean = baseType(id);
        if (fa) {
            String v6 = V6.labelFa(kind, clean);
            if (v6 != null) return v6;
            String v5 = V5.labelFa(kind, clean);
            if (v5 != null) return v5;
            String own = FA_ITEM_LABELS.get(kind + ":" + clean);
            if (own != null) return own;
        }
        return kind == TRIGGER ? Macro.triggerLabel(clean)
                : kind == ACTION ? Macro.actionLabel(clean)
                : Macro.constraintLabel(clean);
    }

    private static final Map<String, String> FA_ITEM_LABELS =
            new HashMap<>();
    static {
        String[][] fa = {
            {"0:manual","اجرای دستی"},{"0:time","ساعت روز"},
            {"0:battery_low","باتری کمتر از درصد"},
            {"0:battery_high","باتری بیشتر از درصد"},
            {"0:charger_on","شارژر وصل شد"},
            {"0:charger_off","شارژر جدا شد"},
            {"0:wifi_on","وای‌فای وصل شد"},{"0:wifi_off","وای‌فای قطع شد"},
            {"0:screen_on","صفحه روشن شد"},{"0:screen_off","صفحه خاموش شد"},
            {"0:sms_received","پیامک رسید"},{"0:call_incoming","تماس ورودی"},
            {"0:notification_posted","اعلان منتشر شد"},
            {"0:app_launched","برنامه باز شد"},{"0:shake","تکان دادن دستگاه"},
            {"0:location_enter","ورود به محدوده مکان"},
            {"0:location_exit","خروج از محدوده مکان"},
            {"0:calendar_soon","رویداد تقویم نزدیک است"},
            {"0:nfc_tag","اسکن برچسب NFC"},{"0:device_boot","راه‌اندازی دستگاه"},
            {"0:interval","هر چند دقیقه"},{"0:sunrise","طلوع خورشید"},
            {"0:sunset","غروب خورشید"},{"0:webhook","دریافت وب‌هوک"},
            {"1:toast","نمایش پیام"},{"1:vibrate","لرزش"},
            {"1:flashlight","چراغ‌قوه"},{"1:open_app","باز کردن برنامه"},
            {"1:open_url","باز کردن نشانی وب"},{"1:http_get","درخواست HTTP"},
            {"1:shell","فرمان شل"},{"1:python","اسکریپت پایتون"},
            {"1:volume","تنظیم صدا"},{"1:notification","اعلان"},
            {"1:wait","صبر"},{"1:clipboard","کپی در حافظه موقت"},
            {"1:tts","خواندن متن"},{"1:send_sms","ارسال پیامک"},
            {"1:make_call","برقراری تماس"},{"1:wifi_toggle","روشن/خاموش وای‌فای"},
            {"1:brightness","روشنایی صفحه"},{"1:lock_screen","قفل صفحه"},
            {"1:screenshot","اسکرین‌شات"},{"1:ui_click","کلیک روی عنصر"},
            {"1:set_wallpaper","تنظیم پس‌زمینه"},{"1:email","نوشتن ایمیل"},
            {"1:file_write","نوشتن فایل"},{"1:file_read","خواندن فایل"},
            {"1:math","عبارت ریاضی"},{"1:play_sound","پخش صدا"},
            {"1:media_control","کنترل رسانه"},{"1:dnd","مزاحم نشوید"},
            {"1:set_var","تنظیم متغیر"},{"1:dialog","نمایش گفتگو"},
            {"1:stop_macro","توقف ماکرو"},{"1:run_macro","اجرای ماکروی دیگر"},
            {"1:if","اگر"},{"1:else","وگرنه"},{"1:endif","پایان اگر"},
            {"1:loop","حلقه"},{"1:end_loop","پایان حلقه"},
            {"2:time_range","بین ساعت‌ها"},{"2:battery_gte","باتری حداقل"},
            {"2:battery_lte","باتری حداکثر"},
            {"2:wifi_connected","وای‌فای متصل است"},
            {"2:wifi_disconnected","وای‌فای متصل نیست"},
            {"2:screen_on","صفحه روشن است"},{"2:screen_off","صفحه خاموش است"},
            {"2:charging","در حال شارژ"},{"2:not_charging","در حال شارژ نیست"},
            {"2:var_compare","مقایسه متغیر"},{"2:day_of_week","روز هفته"},
        };
        for (String[] p : fa) FA_ITEM_LABELS.put(p[0], p[1]);
    }

    private static String clip(String s, int max) {
        s = s.replace('\n', ' ').trim();
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    /** One-line readable description of a single configured item. */
    public static String itemSummary(int kind, String id, String param,
                                     String param2, boolean fa) {
        return itemSummary(kind, id, param, param2, fa, null);
    }

    public static String itemSummary(int kind, String id, String param,
                                     String param2, boolean fa,
                                     LabelProvider labels) {
        boolean disabled = isDisabledType(id);
        String name = labels != null ? labels.label(kind, baseType(id), fa)
                : label(kind, id, fa);
        StringBuilder sb = new StringBuilder();
        if (disabled) sb.append(fa ? "[غیرفعال] " : "[disabled] ");
        sb.append(name);
        Schema s = schemaFor(kind, id);
        Map<String, String> values = s.decode(param, param2);
        List<String> parts = new ArrayList<>();
        for (Field f : s.fields) {
            String v = values.get(f.key);
            if (v == null || v.trim().isEmpty()) continue;
            v = v.trim();
            if (f.type == FieldType.SINGLE_PICKER
                    || f.type == FieldType.MULTI_PICKER
                    || f.type == FieldType.TOGGLE)
                v = optionLabel(v, fa);
            if (f.type == FieldType.PASSWORD) v = "•••";
            parts.add(f.label(fa) + ": " + clip(v, 48)
                    + (f.unit.isEmpty() ? "" : " " + f.unit));
        }
        if (!parts.isEmpty()) {
            sb.append(" (");
            for (int i = 0; i < parts.size(); i++) {
                if (i > 0) sb.append(fa ? "، " : ", ");
                sb.append(parts.get(i));
            }
            sb.append(")");
        } else if (param != null && !param.trim().isEmpty()) {
            sb.append(": ").append(clip(param, 48));
        }
        return sb.toString();
    }

    /** Whole-macro sentence, English or Persian.
     *  en: "When Time of day (Time: 08:30), then Show message
     *       (Message: Hi); Vibrate (Vibrate: 500 ms).
     *       Only if Wi-Fi connected."
     *  fa: same structure with Persian frame and labels where known. */
    public static String summarize(Macro m, boolean fa) {
        return summarize(m, fa, null);
    }

    public static String summarize(Macro m, boolean fa,
                                   LabelProvider labels) {
        if (m == null) return "";
        StringBuilder sb = new StringBuilder();
        if ("block".equals(m.kind)) {
            sb.append(fa ? "بلوک عملیاتی: " : "Action block: ");
        } else if ("manual".equals(m.trigger)) {
            sb.append(fa ? "اجرای دستی، آنگاه " : "Run manually, then ");
        } else {
            sb.append(fa ? "وقتی " : "When ");
            sb.append(itemSummary(TRIGGER, m.trigger, m.triggerParam,
                    "", fa, labels));
            sb.append(fa ? "، آنگاه " : ", then ");
        }
        if (m.actions.isEmpty()) {
            sb.append(fa ? "هیچ عملی" : "no actions");
        } else {
            for (int i = 0; i < m.actions.size(); i++) {
                if (i > 0) sb.append("; ");
                Macro.ActionItem a = m.actions.get(i);
                sb.append(itemSummary(ACTION, a.type, a.param, a.param2,
                        fa, labels));
            }
        }
        sb.append(".");
        if (!m.constraints.isEmpty()) {
            sb.append(fa ? " فقط اگر " : " Only if ");
            for (int i = 0; i < m.constraints.size(); i++) {
                if (i > 0) sb.append(fa ? " و " : " and ");
                Macro.Constraint c = m.constraints.get(i);
                sb.append(itemSummary(CONSTRAINT, c.type, c.param, "",
                        fa, labels));
            }
            sb.append(".");
        }
        if (!m.enabled) sb.append(fa ? " (ماکرو غیرفعال است)"
                : " (macro disabled)");
        return sb.toString();
    }

    // ================= duplicate / disable / reorder =================
    // The model has no per-item enabled flag (Macro.ActionItem /
    // Constraint have only type+param), so "disabled" is encoded as a
    // "disabled:" type prefix. Verified against the current engine:
    // an unknown action returns "Unknown action: ..." and the macro
    // continues (Engine.runAction2 default), and an unknown constraint
    // passes (Engine.constraintOk default), so a disabled item is
    // inert without any shared-file change. The only visible cost is
    // one "Unknown action" log line per run; if the parent later adds
    // a real enabled flag to Macro, these helpers are the single place
    // to swap the encoding. Flow markers (if/else/loop/...) refuse to
    // disable because the engine matches them by type.

    public static final String DISABLED_PREFIX = "disabled:";

    public static boolean isDisabledType(String type) {
        return type != null && type.startsWith(DISABLED_PREFIX);
    }

    public static String baseType(String type) {
        if (type == null) return "";
        return isDisabledType(type)
                ? type.substring(DISABLED_PREFIX.length()) : type;
    }

    private static boolean isFlowMarker(String type) {
        switch (baseType(type)) {
            case "if": case "else": case "endif": case "loop":
            case "end_loop": case "break_loop": case "continue_loop":
            case "if_confirmed": case "else_if_confirmed":
                return true;
            default: return false;
        }
    }

    /** Toggle disabled state; returns false if refused (flow marker
     *  or bad index). */
    public static boolean setActionDisabled(List<Macro.ActionItem> list,
                                            int index, boolean disabled) {
        if (list == null || index < 0 || index >= list.size())
            return false;
        Macro.ActionItem a = list.get(index);
        if (disabled && isFlowMarker(a.type)) return false;
        a.type = disabled ? DISABLED_PREFIX + baseType(a.type)
                : baseType(a.type);
        return true;
    }

    public static boolean setConstraintDisabled(
            List<Macro.Constraint> list, int index, boolean disabled) {
        if (list == null || index < 0 || index >= list.size())
            return false;
        Macro.Constraint c = list.get(index);
        c.type = disabled ? DISABLED_PREFIX + baseType(c.type)
                : baseType(c.type);
        return true;
    }

    /** Insert a copy after index; returns the new index or -1. */
    public static int duplicateAction(List<Macro.ActionItem> list,
                                      int index) {
        if (list == null || index < 0 || index >= list.size()) return -1;
        Macro.ActionItem a = list.get(index);
        list.add(index + 1,
                new Macro.ActionItem(a.type, a.param, a.param2));
        return index + 1;
    }

    public static int duplicateConstraint(List<Macro.Constraint> list,
                                          int index) {
        if (list == null || index < 0 || index >= list.size()) return -1;
        Macro.Constraint c = list.get(index);
        list.add(index + 1, new Macro.Constraint(c.type, c.param));
        return index + 1;
    }

    /** Move an item; returns the clamped destination index or -1. */
    public static <T> int move(List<T> list, int from, int to) {
        if (list == null || from < 0 || from >= list.size()) return -1;
        int dest = Math.max(0, Math.min(to, list.size() - 1));
        if (dest == from) return dest;
        T item = list.remove(from);
        list.add(dest, item);
        return dest;
    }

    public static boolean swap(List<?> list, int i, int j) {
        if (list == null || i < 0 || j < 0 || i >= list.size()
                || j >= list.size()) return false;
        @SuppressWarnings({"rawtypes", "unchecked"})
        List raw = list;
        Object t = raw.get(i);
        raw.set(i, raw.get(j));
        raw.set(j, t);
        return true;
    }
}
