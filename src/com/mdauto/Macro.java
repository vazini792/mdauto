package com.mdauto;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** One automation rule: one or more triggers (grouped, any/all logic), an
 *  ordered list of actions, constraints at macro / trigger / action level,
 *  and per-macro local variables.
 *
 *  Backward compatibility: the legacy single-trigger fields
 *  ({@link #trigger}/{@link #triggerParam}) and the v1 action fields are
 *  still written to JSON and still honoured on load, so macros saved by
 *  older MDAuto versions (and the current single-trigger editor UI, which
 *  edits the legacy fields) keep working unchanged. {@link #triggers} is
 *  the full model; {@code trigger}/{@code triggerParam} mirror
 *  {@code triggers.get(0)}. Reconciliation (see {@link #reconcileTriggers()})
 *  detects which side was edited since load/last sync.
 *  Original MDAuto code. */
public class Macro {
    public String id = UUID.randomUUID().toString();
    public String name = "New macro";
    public String category = "";
    /** Legacy mirror of triggers.get(0).type. Prefer {@link #triggers} /
     *  {@link #setPrimaryTrigger(String, String)} in new code. */
    public String trigger = "manual";
    /** Legacy mirror of triggers.get(0).param. */
    public String triggerParam = "";
    /** v12: all triggers of this macro (at least one). Grouped by
     *  {@link TriggerItem#group}; see {@link #triggerGroups} and
     *  {@link #triggerLogic}. A single trigger in one "any" group behaves
     *  exactly like the pre-v12 single-trigger model. */
    public List<TriggerItem> triggers = new ArrayList<>();
    /** v12: trigger groups. Each group has its own any/all logic; groups
     *  are combined by {@link #triggerLogic}. Always at least one group. */
    public List<TriggerGroup> triggerGroups = new ArrayList<>();
    /** v12: how trigger GROUPS combine: "any" (default, MacroDroid-style
     *  OR across the whole trigger list) or "all" (every group must be
     *  satisfied). Within a group, {@link TriggerGroup#logic} decides. */
    public String triggerLogic = "any";
    /** v12: for "all" logic, how long a fired trigger stays latched while
     *  waiting for the others, in seconds. 0 = latch until satisfied.
     *  Default 300. Ignored for pure "any" macros. */
    public int triggerWindowSeconds = 300;
    public List<ActionItem> actions = new ArrayList<>();
    /** Macro-level constraints (must hold for the whole macro to run). */
    public List<Constraint> constraints = new ArrayList<>();
    /** v12: macro-level constraints combine with OR instead of AND. */
    public boolean constraintsOr = false;
    /** v12: local variables declared by this macro. They live in the
     *  per-run local scope (see V12Engine.LocalScope), shadow globals of
     *  the same name for {name}/{lv=name}, and are never written to the
     *  global variable store. {v=name} still reads the global. */
    public List<LocalVar> localVars = new ArrayList<>();
    public boolean enabled = true;
    /** "macro" (default) or "block": a reusable action block with no
     *  trigger of its own, invoked by the run_block action. v2 JSON has no
     *  kind field and migrates to "macro". */
    public String kind = "macro";
    /** Action-block interface: comma-separated variable names. Inputs are
     *  set from the caller before the block runs; outputs are copied back
     *  to the caller afterwards. v12 locals flagged input/output are the
     *  typed form of the same interface; both are honoured. */
    public String blockInputs = "";
    public String blockOutputs = "";
    public long lastRun = 0;
    public String lastResult = "";
    // Legacy mirrors of the first action, kept in sync for v1 compatibility.
    public String action = "toast";
    public String actionParam = "";

    /** Last synced primary trigger (type + '\0' + param), used to detect
     *  whether the legacy fields or triggers.get(0) were edited. */
    private transient String syncedPrimary = "manual\0";

    public Macro() {
        actions.add(new ActionItem("toast", "", ""));
        triggers.add(new TriggerItem("manual", ""));
        triggerGroups.add(new TriggerGroup("Group 1", "any"));
    }

    // ------------------------------------------------------------ items

    /** One trigger of a macro, with its own constraints (v12). */
    public static class TriggerItem {
        /** Stable id (UUID, or the source SIGUID for imported macros).
         *  Used by the invocation_is constraint / trigger-that-invoked
         *  branching and by AND-group latching. */
        public String id = UUID.randomUUID().toString();
        public String type, param;
        /** Index into {@link Macro#triggerGroups}. */
        public int group = 0;
        /** Disabled triggers never fire (and do not block "all" groups). */
        public boolean disabled = false;
        /** Trigger-level constraints: checked before this trigger counts
         *  as fired (in addition to macro-level constraints). */
        public List<Constraint> constraints = new ArrayList<>();
        public boolean constraintsOr = false;

        public TriggerItem(String type, String param) {
            this.type = type == null ? "manual" : type;
            this.param = param == null ? "" : param;
        }
        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id); o.put("type", type); o.put("param", param);
                if (group != 0) o.put("group", group);
                if (disabled) o.put("disabled", true);
                if (!constraints.isEmpty()) {
                    o.put("constraints", Constraint.listToJson(constraints));
                    if (constraintsOr) o.put("constraintsOr", true);
                }
            } catch (JSONException ignored) {}
            return o;
        }
        public static TriggerItem fromJson(JSONObject o) {
            TriggerItem t = new TriggerItem(o.optString("type", "manual"),
                    o.optString("param", ""));
            String id = o.optString("id", "");
            if (!id.isEmpty()) t.id = id;
            t.group = Math.max(0, o.optInt("group", 0));
            t.disabled = o.optBoolean("disabled", false);
            t.constraints = Constraint.listFromJson(o.optJSONArray("constraints"));
            t.constraintsOr = o.optBoolean("constraintsOr", false);
            return t;
        }
    }

    /** A group of triggers sharing any/all logic (v12). */
    public static class TriggerGroup {
        public String name;
        /** "any" = one trigger in the group firing satisfies the group
         *  (MacroDroid OR behaviour); "all" = every enabled trigger in
         *  the group must fire within the macro's trigger window. */
        public String logic;
        public TriggerGroup(String name, String logic) {
            this.name = name == null ? "" : name;
            this.logic = "all".equals(logic) ? "all" : "any";
        }
        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try { o.put("name", name); o.put("logic", logic); }
            catch (JSONException ignored) {}
            return o;
        }
        public static TriggerGroup fromJson(JSONObject o) {
            return new TriggerGroup(o.optString("name", ""),
                    o.optString("logic", "any"));
        }
    }

    public static class ActionItem {
        /** Stable id (v12), for editor identity across reordering. */
        public String id = UUID.randomUUID().toString();
        public String type, param, param2;
        /** v11: per-action disabled flag (skipped by the engine) and an
         *  optional label that a goto action can jump to. Both default
         *  off/empty so older JSON loads unchanged. Labels are registered
         *  across the whole macro (incl. inside If/Loop blocks) in v12. */
        public boolean disabled = false;
        public String label = "";
        /** v12: free-text comment (imported from m_comment). */
        public String comment = "";
        /** v12: action-level constraints, checked before this action
         *  runs. For "if"/"else_if" markers they are the branch
         *  condition; for "loop" they are a while-condition checked
         *  before each iteration; for other actions a failed constraint
         *  skips just this action (a failed constraint on an If/Loop
         *  marker via param semantics follows those rules, not skip). */
        public List<Constraint> constraints = new ArrayList<>();
        public boolean constraintsOr = false;

        public ActionItem(String type, String param, String param2) {
            this.type = type == null ? "toast" : type;
            this.param = param == null ? "" : param;
            this.param2 = param2 == null ? "" : param2;
        }
        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id);
                o.put("type", type); o.put("param", param);
                o.put("param2", param2);
                if (disabled) o.put("disabled", true);
                if (label != null && !label.isEmpty()) o.put("label", label);
                if (comment != null && !comment.isEmpty())
                    o.put("comment", comment);
                if (!constraints.isEmpty()) {
                    o.put("constraints", Constraint.listToJson(constraints));
                    if (constraintsOr) o.put("constraintsOr", true);
                }
            } catch (JSONException ignored) {}
            return o;
        }
        public static ActionItem fromJson(JSONObject o) {
            ActionItem a = new ActionItem(o.optString("type", "toast"),
                    o.optString("param", ""), o.optString("param2", ""));
            String id = o.optString("id", "");
            if (!id.isEmpty()) a.id = id;
            a.disabled = o.optBoolean("disabled", false);
            a.label = o.optString("label", "");
            a.comment = o.optString("comment", "");
            a.constraints = Constraint.listFromJson(o.optJSONArray("constraints"));
            a.constraintsOr = o.optBoolean("constraintsOr", false);
            return a;
        }
    }

    public static class Constraint {
        /** Stable id (v12). */
        public String id = UUID.randomUUID().toString();
        public String type, param;
        /** v12: disabled constraints are ignored by the engine. */
        public boolean disabled = false;
        /** v12: NOT - the constraint must NOT hold. A bad parameter
         *  still counts as not satisfied (negation never rescues it). */
        public boolean negate = false;

        public Constraint(String type, String param) {
            this.type = type == null ? "wifi_connected" : type;
            this.param = param == null ? "" : param;
        }
        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id); o.put("type", type); o.put("param", param);
                if (disabled) o.put("disabled", true);
                if (negate) o.put("negate", true);
            } catch (JSONException ignored) {}
            return o;
        }
        public static Constraint fromJson(JSONObject o) {
            Constraint c = new Constraint(o.optString("type", "wifi_connected"),
                    o.optString("param", ""));
            String id = o.optString("id", "");
            if (!id.isEmpty()) c.id = id;
            c.disabled = o.optBoolean("disabled", false);
            c.negate = o.optBoolean("negate", false);
            return c;
        }
        public static JSONArray listToJson(List<Constraint> list) {
            JSONArray arr = new JSONArray();
            if (list != null) for (Constraint c : list) arr.put(c.toJson());
            return arr;
        }
        public static List<Constraint> listFromJson(JSONArray arr) {
            List<Constraint> out = new ArrayList<>();
            if (arr != null) for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(fromJson(o));
            }
            return out;
        }
    }

    /** A per-macro local variable declaration (v12). {@code value} is the
     *  initial value each run starts with (string form, same encoding as
     *  globals: dictionary/array as JSON text, color as #AARRGGBB). */
    public static class LocalVar {
        public String name;
        /** boolean | integer | string | decimal | dictionary | array | color */
        public String type = "string";
        public String value = "";
        /** Action-block interface flags. */
        public boolean input = false, output = false;

        public LocalVar(String name) { this.name = name == null ? "" : name; }
        public LocalVar(String name, String type, String value) {
            this.name = name == null ? "" : name;
            this.type = type == null ? "string" : type;
            this.value = value == null ? "" : value;
        }
        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("name", name); o.put("type", type); o.put("value", value);
                if (input) o.put("input", true);
                if (output) o.put("output", true);
            } catch (JSONException ignored) {}
            return o;
        }
        public static LocalVar fromJson(JSONObject o) {
            LocalVar v = new LocalVar(o.optString("name", ""),
                    o.optString("type", "string"), o.optString("value", ""));
            v.input = o.optBoolean("input", false);
            v.output = o.optBoolean("output", false);
            return v;
        }
    }

    // ------------------------------------------------- trigger model API

    /** Ensure triggers/triggerGroups are non-empty and reconcile the
     *  legacy primary-trigger mirror with triggers.get(0):
     *  - legacy edited since last sync, list untouched -> list follows
     *    legacy (current single-trigger editor UI path);
     *  - list edited, legacy untouched -> legacy follows list;
     *  - both edited differently -> legacy wins for the primary trigger
     *    (documented; use setPrimaryTrigger to avoid ambiguity).
     *  Safe to call repeatedly; called by toJson/fromJson and helpers. */
    public synchronized void reconcileTriggers() {
        if (triggers == null) triggers = new ArrayList<>();
        if (triggerGroups == null) triggerGroups = new ArrayList<>();
        if (triggerGroups.isEmpty())
            triggerGroups.add(new TriggerGroup("Group 1", "any"));
        if (triggers.isEmpty()) {
            triggers.add(new TriggerItem(
                    trigger == null ? "manual" : trigger,
                    triggerParam == null ? "" : triggerParam));
            syncedPrimary = primaryKey();
            return;
        }
        String legacy = (trigger == null ? "manual" : trigger) + "\0"
                + (triggerParam == null ? "" : triggerParam);
        String head = triggers.get(0).type + "\0" + triggers.get(0).param;
        if (!legacy.equals(head)) {
            if (head.equals(syncedPrimary) || !legacy.equals(syncedPrimary)) {
                // Legacy side changed (or both): legacy wins.
                triggers.get(0).type = trigger == null ? "manual" : trigger;
                triggers.get(0).param = triggerParam == null ? "" : triggerParam;
            } else {
                trigger = triggers.get(0).type;
                triggerParam = triggers.get(0).param;
            }
        }
        for (TriggerItem t : triggers)
            if (t.group < 0 || t.group >= triggerGroups.size()) t.group = 0;
        syncedPrimary = primaryKey();
    }

    private String primaryKey() {
        return triggers.get(0).type + "\0" + triggers.get(0).param;
    }

    /** All triggers (reconciled, at least one). Editor/engine entry point. */
    public List<TriggerItem> allTriggers() {
        reconcileTriggers();
        return triggers;
    }

    public TriggerItem primaryTrigger() {
        reconcileTriggers();
        return triggers.get(0);
    }

    /** Set the primary trigger (keeps legacy mirror in sync). */
    public void setPrimaryTrigger(String type, String param) {
        reconcileTriggers();
        triggers.get(0).type = type == null ? "manual" : type;
        triggers.get(0).param = param == null ? "" : param;
        trigger = triggers.get(0).type;
        triggerParam = triggers.get(0).param;
        syncedPrimary = primaryKey();
    }

    /** Append a trigger to a group (created on demand). Returns it. */
    public TriggerItem addTrigger(String type, String param, int group) {
        reconcileTriggers();
        while (triggerGroups.size() <= group)
            triggerGroups.add(new TriggerGroup(
                    "Group " + (triggerGroups.size() + 1), "any"));
        TriggerItem t = new TriggerItem(type, param);
        t.group = Math.max(0, group);
        triggers.add(t);
        return t;
    }

    public TriggerItem findTrigger(String triggerId) {
        if (triggerId == null) return null;
        for (TriggerItem t : allTriggers())
            if (triggerId.equals(t.id)) return t;
        return null;
    }

    /** Remove a trigger by id. The last remaining trigger is kept
     *  (a macro always has at least one; disable it instead). */
    public boolean removeTrigger(String triggerId) {
        reconcileTriggers();
        if (triggers.size() <= 1) return false;
        for (int i = 0; i < triggers.size(); i++) {
            if (triggers.get(i).id.equals(triggerId)) {
                triggers.remove(i);
                trigger = triggers.get(0).type;
                triggerParam = triggers.get(0).param;
                syncedPrimary = primaryKey();
                return true;
            }
        }
        return false;
    }

    public boolean hasTriggerType(String type) {
        for (TriggerItem t : allTriggers())
            if (!t.disabled && t.type.equals(type)) return true;
        return false;
    }

    /** Shallow copy whose legacy trigger fields describe one trigger
     *  item. Lets existing matchers that read m.trigger/m.triggerParam
     *  (V5/V6 trigger matching, disabled-trigger prefs) evaluate a
     *  non-primary trigger unchanged. Shares action/constraint lists. */
    Macro triggerView(TriggerItem t) {
        Macro v = new Macro();
        v.id = id; v.name = name; v.category = category;
        v.trigger = t.type; v.triggerParam = t.param;
        v.triggers = triggers; v.triggerGroups = triggerGroups;
        v.triggerLogic = triggerLogic;
        v.triggerWindowSeconds = triggerWindowSeconds;
        v.actions = actions; v.constraints = constraints;
        v.constraintsOr = constraintsOr; v.localVars = localVars;
        v.enabled = enabled; v.kind = kind;
        v.blockInputs = blockInputs; v.blockOutputs = blockOutputs;
        v.lastRun = lastRun; v.lastResult = lastResult;
        v.syncedPrimary = t.type + "\0" + t.param;
        return v;
    }

    // --------------------------------------------------- local variables

    public LocalVar localVar(String name) {
        if (name == null || localVars == null) return null;
        for (LocalVar v : localVars)
            if (v.name.equals(name.trim())) return v;
        return null;
    }

    public boolean isLocalName(String name) {
        if (name == null) return false;
        String root = name.trim();
        int dot = root.indexOf('.'), bracket = root.indexOf('[');
        int cut = dot < 0 ? bracket : (bracket < 0 ? dot : Math.min(dot, bracket));
        if (cut > 0) root = root.substring(0, cut);
        return localVar(root) != null;
    }

    /** Declare (or return the existing) local variable. */
    public LocalVar declareLocal(String name, String type, String value) {
        LocalVar v = localVar(name);
        if (v == null) {
            v = new LocalVar(name == null ? "" : name.trim(), type, value);
            if (localVars == null) localVars = new ArrayList<>();
            localVars.add(v);
        }
        return v;
    }

    // ------------------------------------------------------------ labels

    /** Label name -> action index, across the whole macro including
     *  inside If/Loop nesting (v12; previously same-block only).
     *  First definition wins. Labels inside a disabled If/Loop block
     *  are excluded (jumping there would run a disabled block).
     *  Both "label" actions (param = name) and any action's label
     *  field count. See V12Engine.duplicateLabels for conflicts. */
    public Map<String, Integer> labelIndex() {
        return V12Engine.labelRegistry(this);
    }

    public void syncLegacy() {
        reconcileTriggers();
        if (!actions.isEmpty()) {
            action = actions.get(0).type;
            actionParam = actions.get(0).param;
        }
    }

    // -------------------------------------------------------- JSON codec

    public JSONObject toJson() {
        syncLegacy();
        JSONObject o = new JSONObject();
        try {
            o.put("id", id); o.put("name", name); o.put("category", category);
            o.put("trigger", trigger); o.put("triggerParam", triggerParam);
            o.put("action", action); o.put("actionParam", actionParam);
            JSONArray tt = new JSONArray();
            for (TriggerItem t : triggers) tt.put(t.toJson());
            o.put("triggers", tt);
            boolean groupsDefault = triggerGroups.size() == 1
                    && "any".equals(triggerGroups.get(0).logic)
                    && "any".equals(triggerLogic);
            if (!groupsDefault) {
                JSONArray gg = new JSONArray();
                for (TriggerGroup g : triggerGroups) gg.put(g.toJson());
                o.put("triggerGroups", gg);
                o.put("triggerLogic", triggerLogic);
            }
            if (triggerWindowSeconds != 300)
                o.put("triggerWindowSeconds", triggerWindowSeconds);
            JSONArray aa = new JSONArray();
            for (ActionItem a : actions) aa.put(a.toJson());
            o.put("actions", aa);
            o.put("constraints", Constraint.listToJson(constraints));
            if (constraintsOr) o.put("constraintsOr", true);
            if (localVars != null && !localVars.isEmpty()) {
                JSONArray ll = new JSONArray();
                for (LocalVar v : localVars) ll.put(v.toJson());
                o.put("localVars", ll);
            }
            o.put("enabled", enabled); o.put("lastRun", lastRun);
            o.put("kind", kind);
            o.put("blockInputs", blockInputs);
            o.put("blockOutputs", blockOutputs);
            o.put("lastResult", lastResult);
        } catch (JSONException ignored) {}
        return o;
    }

    public static Macro fromJson(JSONObject o) {
        Macro m = new Macro();
        m.id = o.optString("id", m.id);
        m.name = o.optString("name", m.name);
        m.category = o.optString("category", "");
        m.trigger = o.optString("trigger", m.trigger);
        m.triggerParam = o.optString("triggerParam", "");
        m.enabled = o.optBoolean("enabled", true);
        m.kind = o.optString("kind", "macro");
        if (!"block".equals(m.kind)) m.kind = "macro";
        m.blockInputs = o.optString("blockInputs", "");
        m.blockOutputs = o.optString("blockOutputs", "");
        m.lastRun = o.optLong("lastRun", 0);
        m.lastResult = o.optString("lastResult", "");
        // v12 trigger list; absent in older JSON -> built from legacy.
        m.triggers.clear();
        JSONArray tt = o.optJSONArray("triggers");
        if (tt != null) for (int i = 0; i < tt.length(); i++) {
            JSONObject to = tt.optJSONObject(i);
            if (to != null) m.triggers.add(TriggerItem.fromJson(to));
        }
        m.triggerGroups.clear();
        JSONArray gg = o.optJSONArray("triggerGroups");
        if (gg != null) for (int i = 0; i < gg.length(); i++) {
            JSONObject go = gg.optJSONObject(i);
            if (go != null) m.triggerGroups.add(TriggerGroup.fromJson(go));
        }
        m.triggerLogic = "all".equals(o.optString("triggerLogic", "any"))
                ? "all" : "any";
        m.triggerWindowSeconds = o.optInt("triggerWindowSeconds", 300);
        m.syncedPrimary = m.trigger + "\0" + m.triggerParam;
        if (!m.triggers.isEmpty()) {
            // Stored list is authoritative; legacy mirror follows it if
            // they disagree (e.g. hand-edited JSON).
            m.trigger = m.triggers.get(0).type;
            m.triggerParam = m.triggers.get(0).param;
            m.syncedPrimary = m.primaryKey();
        }
        m.actions.clear();
        JSONArray aa = o.optJSONArray("actions");
        if (aa != null) for (int i = 0; i < aa.length(); i++) {
            JSONObject ao = aa.optJSONObject(i);
            if (ao != null) m.actions.add(ActionItem.fromJson(ao));
        }
        if (m.actions.isEmpty()) // v1 migration
            m.actions.add(new ActionItem(o.optString("action", "toast"),
                    o.optString("actionParam", ""), ""));
        m.constraints = Constraint.listFromJson(o.optJSONArray("constraints"));
        m.constraintsOr = o.optBoolean("constraintsOr", false);
        m.localVars.clear();
        JSONArray ll = o.optJSONArray("localVars");
        if (ll != null) for (int i = 0; i < ll.length(); i++) {
            JSONObject lo = ll.optJSONObject(i);
            if (lo != null) {
                LocalVar v = LocalVar.fromJson(lo);
                if (!v.name.isEmpty()) m.localVars.add(v);
            }
        }
        m.syncLegacy();
        return m;
    }

    private static String[] concat(String[] a, String[] b) {
        String[] out = new String[a.length + b.length];
        System.arraycopy(a, 0, out, 0, a.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }

    public static final String[] TRIGGERS = concat(concat(new String[]{
            "manual", "time", "battery_low", "battery_high", "charger_on",
            "charger_off", "wifi_on", "wifi_off", "screen_on", "screen_off",
            "sms_received", "call_incoming", "call_outgoing", "call_ended",
            "notification_posted", "app_launched", "bluetooth_connected",
            "bluetooth_disconnected", "headset_plugged", "headset_unplugged",
            "shake", "light_above", "light_below", "proximity_near",
            "proximity_far", "location_enter", "location_exit",
            "calendar_soon", "nfc_tag", "airplane_on", "airplane_off",
            "device_boot",
            // v3
            "interval", "sunrise", "sunset", "webhook", "file_changed",
            "widget_tapped", "tile_tapped", "floating_button",
            // v4
            "battery_temp_above", "battery_temp_below", "battery_saver_on", "battery_saver_off", "device_unlocked", "app_installed", "app_removed", "app_updated", "nfc_on", "nfc_off", "gps_on", "gps_off", "usb_connected", "usb_disconnected", "dark_theme_on", "dark_theme_off", "auto_rotate_on", "auto_rotate_off", "ringer_silent", "ringer_vibrate", "ringer_normal", "dock_connected", "dock_disconnected", "mobile_data_on", "mobile_data_off", "vpn_on", "vpn_off", "flip_face_up", "flip_face_down", "orientation_portrait", "orientation_landscape", "sensor_threshold", "photo_taken", "torch_on", "torch_off", "variable_changed", "macro_finished", "macro_error", "intent_received", "clipboard_changed", "call_active", "call_missed", "data_on", "data_off", "ringer_not_silent", "battery_temp_changed"}, V5.TRIGGER_IDS), V6.TRIGGER_IDS); // v5+v6

    public static final String[] ACTIONS = concat(concat(concat(new String[]{
            "toast", "vibrate", "flashlight", "open_app", "open_activity",
            "open_url", "http_get", "http_request", "shell", "python",
            "volume", "notification", "wait", "clipboard", "clipboard_get",
            "tts", "send_sms", "make_call", "wifi_toggle", "bluetooth_toggle",
            "brightness", "screen_timeout", "lock_screen", "screenshot",
            "ui_click", "ui_set_text", "ui_paste", "global_action",
            "set_wallpaper", "record_audio", "take_photo", "email",
            "calendar_add", "contacts_lookup", "file_write", "file_read",
            "file_delete", "file_copy", "zip", "unzip", "json_parse",
            "regex_replace", "math", "datetime_format", "random",
            "play_sound", "media_control", "dnd", "set_var", "dialog",
            "repeat_previous", "if_condition", "stop_macro", "run_macro",
            "enable_macro", "disable_macro",
            // v3 structured flow + blocks + extras
            "if", "else", "endif", "loop", "end_loop", "break_loop",
            "continue_loop", "run_block", "var_op", "scene_dialog",
            "label", "goto",
            "floating_button",
            // v4
            "say_time", "voice_input", "forward_sms", "speakerphone", "mute_mic", "open_call_log", "clear_variables", "delete_var", "enable_category", "disable_category", "auto_rotate", "auto_sync", "screen_wake", "dim_screen", "expand_notifications", "key_event", "read_screen", "check_text_screen", "notification_clear", "notification_dismiss", "get_notifications", "floating_text", "hide_floating", "kill_background", "app_notification_settings", "installed_apps", "send_intent", "share_text", "open_last_photo", "biometric_auth", "set_alarm", "stopwatch", "sync_now", "set_ringtone", "tile_state", "widget_refresh", "connectivity_check", "wifi_scan", "data_used", "sensor_read", "sound_level", "force_location", "encrypt_text", "decrypt_text", "javascript", "udp_send", "mqtt_publish", "home_assistant", "contact_via_app", "termux_command", "root_shell", "shizuku_shell", "privileged_shell", "plugin_action", "create_shortcut", "record_video", "get_calendar", "ringer_mode", "qr_generate", "notification_click", "silent_vibrate"}, V5.ACTION_IDS), V6.ACTION_IDS), V9Engine.ACTION_IDS); // v5+v6+v9

    public static final String[] CONSTRAINTS = concat(concat(new String[]{
            "time_range", "battery_gte", "battery_lte", "wifi_connected",
            "wifi_disconnected", "screen_on", "screen_off", "charging",
            "not_charging", "var_compare", "day_of_week",
            // v4
            "device_locked", "device_unlocked", "bt_connected", "headphones_connected", "airplane_mode", "mobile_data", "roaming", "vpn_active", "nfc_on", "gps_on", "app_installed", "app_enabled", "in_call", "music_active", "volume_gte", "volume_lte", "brightness_gte", "brightness_lte", "dnd_on", "dark_theme", "auto_rotate", "torch_on", "battery_temp_gte", "battery_saver", "compare_value", "foreground_app", "calendar_busy", "time_since_boot_gte", "macro_enabled", "system_setting", "accessibility_on", "day_of_month", "month", "daytime", "ssid_match", "ip_match", "bt_disconnected", "headphones_disconnected", "airplane_off", "mobile_data_off", "data_available", "data_unavailable", "not_roaming", "roaming_setting", "roaming_setting_off", "vpn_inactive", "nfc_off", "gps_off", "app_not_installed", "app_disabled", "not_in_call", "music_inactive", "volume_eq", "brightness_eq", "auto_brightness", "dnd_off", "light_theme", "auto_rotate_off", "torch_off", "battery_temp_lte", "battery_temp_eq", "battery_saver_off", "calendar_free", "time_since_boot_lte", "macro_disabled", "accessibility_off", "ringer_mode_is", "plugin_condition"}, V5.CONSTRAINT_IDS), V6.CONSTRAINT_IDS); // v5+v6

    public static String triggerLabel(String t) {
        String v6 = V6.label(0, t);
        if (v6 != null) return v6;
        String v5 = V5.label(0, t);
        if (v5 != null) return v5;
        switch (t) {
            case "manual": return "Manual (run button)";
            case "time": return "Time of day";
            case "battery_low": return "Battery below %";
            case "battery_high": return "Battery above %";
            case "charger_on": return "Charger connected";
            case "charger_off": return "Charger disconnected";
            case "wifi_on": return "Wi-Fi connected";
            case "wifi_off": return "Wi-Fi disconnected";
            case "screen_on": return "Screen on";
            case "screen_off": return "Screen off";
            case "sms_received": return "SMS received";
            case "call_incoming": return "Incoming call";
            case "call_outgoing": return "Outgoing call";
            case "call_ended": return "Call ended";
            case "notification_posted": return "Notification posted";
            case "app_launched": return "App launched";
            case "bluetooth_connected": return "Bluetooth device connected";
            case "bluetooth_disconnected": return "Bluetooth device disconnected";
            case "headset_plugged": return "Headphones plugged in";
            case "headset_unplugged": return "Headphones unplugged";
            case "shake": return "Device shaken";
            case "light_above": return "Light above lux";
            case "light_below": return "Light below lux";
            case "proximity_near": return "Proximity near";
            case "proximity_far": return "Proximity far";
            case "location_enter": return "Enter location radius";
            case "location_exit": return "Leave location radius";
            case "calendar_soon": return "Calendar event starting soon";
            case "nfc_tag": return "NFC tag scanned";
            case "airplane_on": return "Airplane mode on";
            case "airplane_off": return "Airplane mode off";
            case "device_boot": return "Device booted";
            case "interval": return "Every N minutes";
            case "sunrise": return "Sunrise";
            case "sunset": return "Sunset";
            case "webhook": return "Webhook / HTTP request received";
            case "file_changed": return "File/folder changed";
            case "widget_tapped": return "Home-screen widget tapped";
            case "tile_tapped": return "Quick-settings tile tapped";
            case "floating_button": return "Floating button tapped";
                        case "battery_temp_above": return "Battery temp above";
            case "battery_temp_below": return "Battery temp below";
            case "battery_saver_on": return "Battery saver on";
            case "battery_saver_off": return "Battery saver off";
            case "device_unlocked": return "Device unlocked";
            case "app_installed": return "App installed";
            case "app_removed": return "App removed";
            case "app_updated": return "App updated";
            case "nfc_on": return "NFC on";
            case "nfc_off": return "NFC off";
            case "gps_on": return "GPS/location on";
            case "gps_off": return "GPS/location off";
            case "usb_connected": return "USB connected";
            case "usb_disconnected": return "USB disconnected";
            case "dark_theme_on": return "Dark theme on";
            case "dark_theme_off": return "Dark theme off";
            case "auto_rotate_on": return "Auto rotate on";
            case "auto_rotate_off": return "Auto rotate off";
            case "ringer_silent": return "Ringer silent";
            case "ringer_vibrate": return "Ringer vibrate";
            case "ringer_normal": return "Ringer normal";
            case "dock_connected": return "Dock connected";
            case "dock_disconnected": return "Dock disconnected";
            case "mobile_data_on": return "Mobile data on";
            case "mobile_data_off": return "Mobile data off";
            case "vpn_on": return "VPN on";
            case "vpn_off": return "VPN off";
            case "flip_face_up": return "Flip face up";
            case "flip_face_down": return "Flip face down";
            case "orientation_portrait": return "Orientation portrait";
            case "orientation_landscape": return "Orientation landscape";
            case "sensor_threshold": return "Sensor threshold";
            case "photo_taken": return "Photo taken";
            case "torch_on": return "Torch on";
            case "torch_off": return "Torch off";
            case "variable_changed": return "Variable changed";
            case "macro_finished": return "Macro finished";
            case "macro_error": return "Macro error";
            case "intent_received": return "Intent received";
            case "clipboard_changed": return "Clipboard changed";
            case "call_active": return "Call active";
            case "call_missed": return "Call missed";
            case "data_on": return "Data connection on";
            case "data_off": return "Data connection off";
            case "ringer_not_silent": return "Ringer not silent";
            case "battery_temp_changed": return "Battery temperature changed";
            default: return t;
        }
    }

    public static String actionLabel(String a) {
        String v9 = V9Engine.label(1, a);
        if (v9 != null) return v9;
        String v6 = V6.label(1, a);
        if (v6 != null) return v6;
        String v5 = V5.label(1, a);
        if (v5 != null) return v5;
        switch (a) {
            case "toast": return "Show message";
            case "vibrate": return "Vibrate";
            case "flashlight": return "Flashlight on/off";
            case "open_app": return "Open app";
            case "open_activity": return "Open app activity";
            case "open_url": return "Open URL";
            case "http_get": return "HTTP GET";
            case "http_request": return "HTTP request (POST/PUT/...)";
            case "shell": return "Shell command";
            case "python": return "Python script";
            case "volume": return "Set media volume %";
            case "notification": return "Notification";
            case "wait": return "Wait (seconds)";
            case "clipboard": return "Copy to clipboard";
            case "clipboard_get": return "Clipboard to variable";
            case "tts": return "Speak text";
            case "send_sms": return "Send SMS";
            case "make_call": return "Make call";
            case "wifi_toggle": return "Wi-Fi on/off";
            case "bluetooth_toggle": return "Bluetooth on/off";
            case "brightness": return "Screen brightness %";
            case "screen_timeout": return "Screen timeout";
            case "lock_screen": return "Lock screen";
            case "screenshot": return "Take screenshot";
            case "ui_click": return "Click UI element";
            case "ui_set_text": return "Set UI text field";
            case "ui_paste": return "Paste into UI field";
            case "global_action": return "Global action (back/home/...)";
            case "set_wallpaper": return "Set wallpaper";
            case "record_audio": return "Record audio";
            case "take_photo": return "Take photo (camera app)";
            case "email": return "Compose email";
            case "calendar_add": return "Add calendar event";
            case "contacts_lookup": return "Look up contact";
            case "file_write": return "Write file";
            case "file_read": return "Read file to variable";
            case "file_delete": return "Delete file";
            case "file_copy": return "Copy file";
            case "zip": return "Zip file/folder";
            case "unzip": return "Unzip archive";
            case "json_parse": return "Parse JSON path";
            case "regex_replace": return "Regex replace";
            case "math": return "Math expression";
            case "datetime_format": return "Date/time to variable";
            case "random": return "Random to variable";
            case "play_sound": return "Play sound";
            case "media_control": return "Media play/pause/next/prev";
            case "dnd": return "Do Not Disturb on/off";
            case "set_var": return "Set variable";
            case "dialog": return "Show dialog (OK/Cancel)";
            case "repeat_previous": return "Repeat previous action";
            case "if_condition": return "If condition, else skip next";
            case "stop_macro": return "Stop macro";
            case "label": return "Label (goto target)";
            case "goto": return "Go to label";
            case "run_macro": return "Run another macro";
            case "enable_macro": return "Enable macro";
            case "disable_macro": return "Disable macro";
            case "if": return "If (start block)";
            case "else": return "Else";
            case "endif": return "End If";
            case "loop": return "Loop (start block)";
            case "end_loop": return "End Loop";
            case "break_loop": return "Break out of loop";
            case "continue_loop": return "Continue loop";
            case "run_block": return "Run action block";
            case "var_op": return "Array/dictionary operation";
            case "scene_dialog": return "Scene dialog (text + buttons)";
            case "floating_button": return "Floating button on/off";
                        case "say_time": return "Say time";
            case "voice_input": return "Voice input";
            case "forward_sms": return "Forward SMS";
            case "speakerphone": return "Speakerphone";
            case "mute_mic": return "Mute mic";
            case "open_call_log": return "Open call log";
            case "clear_variables": return "Clear variables";
            case "delete_var": return "Delete var";
            case "enable_category": return "Enable category";
            case "disable_category": return "Disable category";
            case "auto_rotate": return "Auto rotate";
            case "auto_sync": return "Auto sync";
            case "screen_wake": return "Screen wake";
            case "dim_screen": return "Dim screen";
            case "expand_notifications": return "Expand notifications";
            case "key_event": return "Key event";
            case "read_screen": return "Read screen";
            case "check_text_screen": return "Check text screen";
            case "notification_clear": return "Notification clear";
            case "notification_dismiss": return "Notification dismiss";
            case "get_notifications": return "Get notifications";
            case "floating_text": return "Floating text";
            case "hide_floating": return "Hide floating";
            case "kill_background": return "Kill background";
            case "app_notification_settings": return "App notification settings";
            case "installed_apps": return "Installed apps";
            case "send_intent": return "Send intent";
            case "share_text": return "Share text";
            case "open_last_photo": return "Open last photo";
            case "biometric_auth": return "Biometric auth";
            case "set_alarm": return "Set alarm";
            case "stopwatch": return "Stopwatch";
            case "sync_now": return "Sync now";
            case "set_ringtone": return "Set ringtone";
            case "tile_state": return "Tile state";
            case "widget_refresh": return "Widget refresh";
            case "connectivity_check": return "Connectivity check";
            case "wifi_scan": return "Wi-Fi scan";
            case "data_used": return "Data used";
            case "sensor_read": return "Sensor read";
            case "sound_level": return "Sound level";
            case "force_location": return "Force location";
            case "encrypt_text": return "Encrypt text";
            case "decrypt_text": return "Decrypt text";
            case "javascript": return "Javascript";
            case "udp_send": return "UDP send";
            case "mqtt_publish": return "MQTT publish";
            case "home_assistant": return "Home assistant";
            case "contact_via_app": return "Contact via app";
            case "termux_command": return "Termux command";
            case "root_shell": return "Root shell";
            case "shizuku_shell": return "Shizuku shell";
            case "privileged_shell": return "Privileged shell (Shizuku/root)";
            case "plugin_action": return "Plugin action (Locale/Tasker)";
            case "create_shortcut": return "Create shortcut";
            case "record_video": return "Record video";
            case "get_calendar": return "Get calendar";
            case "ringer_mode": return "Ringer mode";
            case "qr_generate": return "Generate QR code";
            case "notification_click": return "Click notification";
            case "silent_vibrate": return "Silent-mode vibration";
            default: return a;
        }
    }

    public static String constraintLabel(String c) {
        String v6 = V6.label(2, c);
        if (v6 != null) return v6;
        String v5 = V5.label(2, c);
        if (v5 != null) return v5;
        switch (c) {
            case "time_range": return "Time between";
            case "battery_gte": return "Battery at least %";
            case "battery_lte": return "Battery at most %";
            case "wifi_connected": return "Wi-Fi connected";
            case "wifi_disconnected": return "Wi-Fi not connected";
            case "screen_on": return "Screen on";
            case "screen_off": return "Screen off";
            case "charging": return "Charging";
            case "not_charging": return "Not charging";
            case "var_compare": return "Variable compares";
            case "day_of_week": return "Day of week";
                        case "device_locked": return "Device locked";
            case "device_unlocked": return "Device unlocked";
            case "bt_connected": return "Bluetooth connected";
            case "headphones_connected": return "Headphones connected";
            case "airplane_mode": return "Airplane mode";
            case "mobile_data": return "Mobile data";
            case "roaming": return "Roaming";
            case "vpn_active": return "VPN active";
            case "nfc_on": return "NFC on";
            case "gps_on": return "GPS/location on";
            case "app_installed": return "App installed";
            case "app_enabled": return "App enabled";
            case "in_call": return "In call";
            case "music_active": return "Music active";
            case "volume_gte": return "Media volume at least %";
            case "volume_lte": return "Media volume at most %";
            case "brightness_gte": return "Brightness gte";
            case "brightness_lte": return "Brightness at most %";
            case "dnd_on": return "Do Not Disturb on";
            case "dark_theme": return "Dark theme";
            case "auto_rotate": return "Auto rotate";
            case "torch_on": return "Torch on";
            case "battery_temp_gte": return "Battery temp at least °C";
            case "battery_saver": return "Battery saver";
            case "compare_value": return "Compare value";
            case "foreground_app": return "Foreground app";
            case "calendar_busy": return "Calendar busy";
            case "time_since_boot_gte": return "Time since boot at least minutes";
            case "macro_enabled": return "Macro enabled";
            case "system_setting": return "System setting";
            case "accessibility_on": return "Accessibility on";
            case "day_of_month": return "Day of month";
            case "month": return "Month";
            case "daytime": return "Daytime";
            case "ssid_match": return "Wi-Fi SSID matches";
            case "ip_match": return "IP address matches";
            case "bt_disconnected": return "Bluetooth not connected";
            case "headphones_disconnected": return "Headphones not connected";
            case "airplane_off": return "Airplane mode off";
            case "mobile_data_off": return "Mobile data off";
            case "data_available": return "Data connection available";
            case "data_unavailable": return "No data connection";
            case "not_roaming": return "Not roaming";
            case "roaming_setting": return "Data roaming setting on";
            case "roaming_setting_off": return "Data roaming setting off";
            case "vpn_inactive": return "VPN not active";
            case "nfc_off": return "NFC off";
            case "gps_off": return "GPS/location off";
            case "app_not_installed": return "App not installed";
            case "app_disabled": return "App disabled";
            case "not_in_call": return "Not in a call";
            case "music_inactive": return "Music not playing";
            case "volume_eq": return "Media volume equals %";
            case "brightness_eq": return "Brightness equals %";
            case "auto_brightness": return "Auto-brightness on";
            case "dnd_off": return "Do Not Disturb off";
            case "light_theme": return "Light theme on";
            case "auto_rotate_off": return "Auto-rotate off";
            case "torch_off": return "Torch off";
            case "battery_temp_lte": return "Battery temp at most °C";
            case "battery_temp_eq": return "Battery temp equals °C";
            case "battery_saver_off": return "Battery saver off";
            case "calendar_free": return "No calendar event now";
            case "time_since_boot_lte": return "Time since boot at most minutes";
            case "macro_disabled": return "Macro disabled";
            case "accessibility_off": return "Accessibility service off";
            case "ringer_mode_is": return "Ringer mode is";
            case "plugin_condition": return "Plugin condition (Locale/Tasker)";
            default: return c;
        }
    }

    public static String triggerParamHint(String t) {
        String v6 = V6.hint(0, t);
        if (v6 != null) return v6;
        String v5 = V5.hint(0, t);
        if (v5 != null) return v5;
        switch (t) {
            case "time": return "Time HH:MM, e.g. 08:30";
            case "battery_low": case "battery_high": return "Percent, e.g. 20";
            case "wifi_on": return "Optional: SSID contains";
            case "sms_received": return "Optional: sender|text-contains (either may be empty)";
            case "call_incoming": case "call_outgoing": case "call_ended":
                return "Optional: number contains";
            case "notification_posted": return "Optional: package|text-contains";
            case "app_launched": return "Package name, e.g. com.whatsapp (needs Usage access)";
            case "bluetooth_connected": case "bluetooth_disconnected":
                return "Optional: device name contains";
            case "shake": return "Optional: strength threshold, e.g. 18 (default)";
            case "light_above": case "light_below": return "Lux, e.g. 100";
            case "location_enter": case "location_exit":
                return "lat,lon,radiusMeters e.g. 35.6892,51.3890,200";
            case "calendar_soon": return "Minutes before|optional title-contains, e.g. 15";
            case "nfc_tag": return "Optional: tag id or text contains";
            case "interval":
                return "Minutes between runs, e.g. 15 (30s / 2h also work)";
            case "sunrise": case "sunset":
                return "Optional: lat,lon[,offsetMinutes] - empty uses last known location; a single number is offset minutes";
            case "webhook":
                return "port|path|token, e.g. 8765|/hook|secret (token optional but recommended; fields become {webhook_name} variables)";
            case "file_changed":
                return "Path (relative = Download/MDAuto), optional |create,modify,delete,move";
            case "widget_tapped": case "tile_tapped": case "floating_button":
                return "No parameter needed";
            case "battery_temp_above": return "Degrees Celsius, e.g. 40";
            case "battery_temp_below": return "Degrees Celsius, e.g. 10";
            case "battery_temp_changed": return "Optional: variable for temperature";
            case "app_installed": return "Optional: package name(s), comma-separated";
            case "app_removed": return "Optional: package name(s), comma-separated";
            case "app_updated": return "Optional: package name(s), comma-separated";
            case "dock_connected": return "Optional: desk, car, or any";
            case "sensor_threshold": return "sensor|above|value or sensor|below|value or sensor|range|min|max; optional |componentIndex (sensor: light, proximity, accelerometer, gyroscope, magnetic, pressure, humidity, temperature, step, gravity, rotation, or TYPE number)";
            case "variable_changed": return "Optional: name, or name|op|value (op: == != contains > < >= <=)";
            case "macro_finished": return "Optional: macro name (empty = any other macro)";
            case "macro_error": return "Optional: macro name (empty = any other macro)";
            case "intent_received": return "Broadcast action, e.g. com.example.MY_ACTION; optional |extra=value,extra2=value2 (extras become variables)";
            case "clipboard_changed": return "Optional: text contains";
            case "call_active": return "Optional: number contains";
            case "call_missed": return "Optional: number contains";
            default: return "No parameter needed";
        }
    }

    /** Returns {paramHint, param2Hint}; param2Hint "" means unused. */
    public static String[] actionParamHints(String a) {
        String[] v9 = V9Engine.actionHints(a);
        if (v9 != null) return v9;
        String[] v6 = V6.actionHints(a);
        if (v6 != null) return v6;
        String[] v5 = V5.actionHints(a);
        if (v5 != null) return v5;
        switch (a) {
            case "toast": case "notification": case "clipboard": case "tts":
                return new String[]{"Text. {var} {date} {time} {battery} work", ""};
            case "vibrate": return new String[]{"Milliseconds, e.g. 500", ""};
            case "flashlight": return new String[]{"on, off, or empty to toggle", ""};
            case "open_app": return new String[]{"Package name, e.g. com.termux", ""};
            case "open_activity":
                return new String[]{"component package/class, e.g. com.android.settings/.Settings", ""};
            case "open_url": return new String[]{"https://...", ""};
            case "http_get": return new String[]{"https://...", "Optional: variable for response body"};
            case "http_request":
                return new String[]{"https://...",
                    "Line1: METHOD  Line2: var=name (optional)  then Header: value lines, blank line, body"};
            case "shell": return new String[]{"Shell command", "Optional: variable for output"};
            case "python": return new String[]{"Python code", "Optional: variable for output"};
            case "volume": case "brightness": return new String[]{"Percent 0-100", ""};
            case "wait": return new String[]{"Seconds, e.g. 5 (decimals ok)", ""};
            case "clipboard_get": return new String[]{"Variable name", ""};
            case "send_sms": return new String[]{"Phone number", "Message text"};
            case "make_call": return new String[]{"Phone number", ""};
            case "wifi_toggle": case "bluetooth_toggle": case "dnd":
                return new String[]{"on or off", ""};
            case "screen_timeout": return new String[]{"Seconds until screen off, e.g. 120", ""};
            case "lock_screen": case "screenshot": case "stop_macro":
                return new String[]{"No parameter needed", ""};
            case "ui_click":
                return new String[]{"Visible text, or id:view_id (needs Accessibility)", ""};
            case "ui_set_text":
                return new String[]{"Field text or id:view_id; empty = focused field", "Text to set"};
            case "ui_paste":
                return new String[]{"Text to paste; empty = paste clipboard", ""};
            case "global_action":
                return new String[]{"back, home, recents, notifications, quicksettings, split", ""};
            case "set_wallpaper":
                return new String[]{"Image file path (relative = Download/MDAuto) or https URL", ""};
            case "record_audio":
                return new String[]{"Seconds, e.g. 10", "Optional: output file path"};
            case "take_photo":
                return new String[]{"No parameter; opens camera app to confirm", ""};
            case "email": return new String[]{"Recipient address", "subject|body"};
            case "calendar_add":
                return new String[]{"Event title",
                    "yyyy-MM-dd HH:mm|durationMinutes (direct insert if permission granted, else editor opens)"};
            case "contacts_lookup":
                return new String[]{"Contact name contains", "Variable for result (default contact_result)"};
            case "file_write":
                return new String[]{"Path (relative = Download/MDAuto/...); prefix append: to append",
                        "Text to write"};
            case "file_read": return new String[]{"Path", "Variable for contents"};
            case "file_delete": return new String[]{"Path", ""};
            case "file_copy": return new String[]{"source|destination paths", ""};
            case "zip": return new String[]{"source path|destination .zip path", ""};
            case "unzip": return new String[]{"zip path|destination folder", ""};
            case "json_parse":
                return new String[]{"JSON text or {variable}", "path|variable, e.g. data.items.0.name|result"};
            case "regex_replace":
                return new String[]{"Input text",
                        "Line1 pattern, Line2 replacement ($1 ok), Line3 variable (optional)"};
            case "math":
                return new String[]{"Expression, e.g. ({count}+1)*2", "Variable for result (default math_result)"};
            case "datetime_format":
                return new String[]{"Pattern, e.g. yyyy-MM-dd HH:mm", "Variable (default datetime)"};
            case "random":
                return new String[]{"min-max e.g. 1-100, or comma list a,b,c", "Variable (default random)"};
            case "play_sound":
                return new String[]{"ringtone, notification, alarm, bundled tone (chime_soft, chime_bright, bell_gentle, alarm_rise, alarm_pulse, notify_pop, notify_two_tone, success, warning, morning, tick, done), or audio file path", ""};
            case "media_control": return new String[]{"play, pause, toggle, next, prev, stop", ""};
            case "set_var": return new String[]{"Variable name or path: user.name, items[0] (dict:{...} array:[...] color:#RRGGBB for typed values)", "Value ({var} substitution works)"};
            case "dialog":
                return new String[]{"Message", "Variable for ok/cancel (default dialog_result)"};
            case "repeat_previous":
                return new String[]{"Repeat the action above this one N more times (max 100)", ""};
            case "if_condition":
                return new String[]{"name|op|value, op: == != contains > < >= <=",
                        "If false, the next action is skipped"};
            case "run_macro": case "enable_macro": case "disable_macro":
                return new String[]{"Macro name or id", ""};
            case "if":
                return new String[]{"name|op|value (op: == != contains > < >= <=), or a condition like battery_gte:50, wifi_connected, screen_on",
                        "Actions until Else/End If run only when true"};
            case "else": case "endif": case "end_loop":
            case "break_loop": case "continue_loop":
                return new String[]{"No parameter needed", ""};
            case "loop":
                return new String[]{"Count e.g. 5, or while:name|op|value, or foreach:item|arrayVar (also foreach:item in arrayVar)",
                        "{loop_index} {loop_count} {loop_item} are set inside"};
            case "run_block":
                return new String[]{"Action block name or id",
                        "Optional inputs: a=1,b={x} and outputs after ';' e.g. a=1; out: result=answer"};
            case "var_op":
                return new String[]{"Variable or path, e.g. items or user.tags",
                        "push:value, pop, shift, unshift:value, remove:keyOrIndex, clear, sort, reverse, join:, , length, keys - add |variable to save pop/join/length result"};
            case "scene_dialog":
                return new String[]{"Text to show (title|text also works)",
                        "Buttons|variable, e.g. Yes,No,Maybe|choice (default OK,Cancel|scene_result)"};
            case "floating_button":
                return new String[]{"on, off, or toggle",
                        "Optional: macro name/id the button runs"};
            case "say_time": return new String[]{"Optional: 12h or 24h", ""};
            case "voice_input": return new String[]{"Variable for recognized text (default voice_text)", "Optional: language tag, e.g. fa-IR"};
            case "forward_sms": return new String[]{"Destination phone number", "Optional: message (empty = last received SMS body)"};
            case "speakerphone": return new String[]{"on, off, or empty to toggle", ""};
            case "mute_mic": return new String[]{"on = mute, off = unmute, empty = toggle", ""};
            case "open_call_log": return new String[]{"No parameter needed", ""};
            case "clear_variables": return new String[]{"Empty = all variables; or comma-separated names; or pattern:*_tmp / regex:...", ""};
            case "delete_var": return new String[]{"Variable name/path, comma-separated names, or pattern:*_tmp / regex:...", ""};
            case "enable_category": return new String[]{"Category name (comma-separated for several)", ""};
            case "disable_category": return new String[]{"Category name (comma-separated for several)", ""};
            case "auto_rotate": return new String[]{"on, off, or toggle (needs Modify system settings)", ""};
            case "auto_sync": return new String[]{"on, off, or toggle", ""};
            case "screen_wake": return new String[]{"Seconds to keep screen on, e.g. 10; off releases", ""};
            case "dim_screen": return new String[]{"Dim overlay percent 0-100, or off (needs overlay permission)", ""};
            case "expand_notifications": return new String[]{"No parameter needed (needs Accessibility)", ""};
            case "key_event": return new String[]{"Key name (back, home, recents, notifications, quicksettings, volume_up, enter...) or numeric key code", ""};
            case "read_screen": return new String[]{"Variable for screen text (default screen_text; needs Accessibility)", ""};
            case "check_text_screen": return new String[]{"Text to find on screen (needs Accessibility)", "Variable for true/false (default text_on_screen)"};
            case "notification_clear": return new String[]{"Optional: package or text contains; comma-separated packages (needs Notification access)", ""};
            case "notification_dismiss": return new String[]{"Optional: package or text contains (needs Notification access)", ""};
            case "get_notifications": return new String[]{"Variable for notifications (default notifications; needs Notification access)", "Optional: comma-separated packages to include"};
            case "floating_text": return new String[]{"Text to show (needs overlay permission)", "Optional: macro name/id to run on tap"};
            case "hide_floating": return new String[]{"No parameter needed", ""};
            case "kill_background": return new String[]{"Optional: package name; empty = all user apps", ""};
            case "app_notification_settings": return new String[]{"Package name; add |on or |off to try changing it (may need Shizuku/root/ADB), empty state opens settings", ""};
            case "installed_apps": return new String[]{"Variable for app list (default installed_apps)", "Optional: all to include system apps"};
            case "send_intent": return new String[]{"action|package-or-component|key=value,key2=value2; optional segments: data=URI, type=MIME, category=...", "broadcast (default), activity, or service"};
            case "share_text": return new String[]{"Text to share", "Optional: subject"};
            case "open_last_photo": return new String[]{"Optional: package name of viewer app", ""};
            case "biometric_auth": return new String[]{"Variable for authenticated/cancelled (default auth_result)", ""};
            case "set_alarm": return new String[]{"HH:MM, e.g. 07:30; or dismiss", "Optional: label; add |days=Mon,Tue for repeating"};
            case "stopwatch": return new String[]{"start, pause, reset, reset_start, or variable name to read elapsed ms", ""};
            case "sync_now": return new String[]{"Optional: sync authority, e.g. com.android.calendar", ""};
            case "set_ringtone": return new String[]{"content URI, file path, ringtone name contains, or empty for default", ""};
            case "tile_state": return new String[]{"Macro name/id for quick-settings tile; optional |on, |off, |inactive, |label=Text", ""};
            case "widget_refresh": return new String[]{"Optional: macro name/id for widget", ""};
            case "connectivity_check": return new String[]{"Optional: host/site to reach, e.g. www.google.com; empty checks network state", "Variable for result (default connectivity)"};
            case "wifi_scan": return new String[]{"Variable for networks (default wifi_networks; needs location permission)", ""};
            case "data_used": return new String[]{"Variable for usage (default data_used_bytes)", "Optional: days, or days|cellular/wifi/all|bytes/kb/mb/gb"};
            case "sensor_read": return new String[]{"sensor or sensor|variable (light, proximity, accelerometer, gyroscope, magnetic, pressure, humidity, temperature, step, gravity, rotation, or TYPE number)", ""};
            case "sound_level": return new String[]{"Variable for dB level (default sound_level_db; needs microphone permission)", "Optional: capture milliseconds"};
            case "force_location": return new String[]{"Variable for lat,lon (default location)", "Optional: timeout seconds"};
            case "encrypt_text": return new String[]{"passphrase|text", "Variable for result (default encrypted)"};
            case "decrypt_text": return new String[]{"passphrase|encrypted-text", "Variable for result (default decrypted)"};
            case "javascript": return new String[]{"JavaScript code; final expression/return value is the result. setVariable(name,value) is available", "Optional: variable for result"};
            case "udp_send": return new String[]{"host:port", "Message to send"};
            case "mqtt_publish": return new String[]{"host:port|topic", "Payload; optional first line user=... pass=... then payload"};
            case "home_assistant": return new String[]{"baseUrl|domain.service|token", "Optional: JSON data"};
            case "contact_via_app": return new String[]{"whatsapp, telegram, signal, or sms", "phone number|optional message"};
            case "termux_command": return new String[]{"Command for embedded Termux bootstrap", "Optional: external to send to installed Termux; or variable name for output"};
            case "root_shell": return new String[]{"Command to run via su (root)", "Optional: variable for output"};
            case "shizuku_shell": return new String[]{"Command to run via Shizuku (API, then root/rish fallback)", "Optional: variable for output"};
            case "privileged_shell": return new String[]{"Command to run via Shizuku/root privileged ladder", "Optional: variable for output"};
            case "plugin_action": return new String[]{"Plugin config (use Choose plugin in the editor)", "Optional: variable for result"};
            case "create_shortcut": return new String[]{"Macro name or id", ""};
            case "record_video": return new String[]{"Optional: max seconds, e.g. 10", "Optional: variable for result"};
            case "get_calendar": return new String[]{"Optional: days ahead, e.g. 7", "Variable for events (default calendar_events)"};
            case "ringer_mode": return new String[]{"normal, vibrate, or silent", ""};
            case "qr_generate": return new String[]{"Text/URL to encode (needs Python + qrcode package in Termux tab)", "Optional: variable for saved PNG path"};
            case "notification_click": return new String[]{"Optional: package or text contains", "Optional: action button text or number (0 = notification)"};
            case "silent_vibrate": return new String[]{"on = vibrate mode, off = silent mode", ""};
            default: return new String[]{"", ""};
        }
    }

    public static String constraintParamHint(String c) {
        String v6 = V6.hint(2, c);
        if (v6 != null) return v6;
        String v5 = V5.hint(2, c);
        if (v5 != null) return v5;
        switch (c) {
            case "time_range": return "HH:MM-HH:MM, e.g. 22:00-07:00 (overnight ok)";
            case "battery_gte": case "battery_lte": return "Percent, e.g. 50";
            case "var_compare": return "name|op|value, op: == != contains > < >= <=";
            case "day_of_week": return "Days, e.g. Mon,Tue,Wed,Thu,Fri";
            case "bt_connected": return "Optional: device name contains";
            case "headphones_connected": return "No parameter needed";
            case "mobile_data": return "No parameter needed";
            case "roaming": return "No parameter needed";
            case "vpn_active": return "No parameter needed";
            case "nfc_on": return "No parameter needed";
            case "gps_on": return "No parameter needed";
            case "app_installed": return "Package name";
            case "app_enabled": return "Package name";
            case "volume_gte": return "Percent 0-100";
            case "volume_lte": return "Percent 0-100";
            case "brightness_gte": return "Percent 0-100";
            case "brightness_lte": return "Percent 0-100";
            case "dnd_on": return "Optional: priority, silence, alarms, or any";
            case "dark_theme": return "No parameter needed";
            case "auto_rotate": return "No parameter needed";
            case "torch_on": return "No parameter needed";
            case "battery_temp_gte": return "Degrees Celsius";
            case "battery_saver": return "No parameter needed";
            case "compare_value": return "left|op|right; {var} works on both sides";
            case "foreground_app": return "Package name contains (needs Usage access)";
            case "calendar_busy": return "Optional: title contains";
            case "time_since_boot_gte": return "Minutes";
            case "macro_enabled": return "Macro name or id";
            case "system_setting": return "table:key=value or table:key|op|value (table: system, secure, global; op: == != contains > <)";
            case "accessibility_on": return "No parameter needed";
            case "day_of_month": return "Day(s) 1-31, comma-separated";
            case "month": return "Month(s) 1-12, comma-separated";
            case "daytime": return "day or night";
            case "ssid_match": return "SSID contains (needs location permission)";
            case "ip_match": return "IP address or prefix contains";
            case "bt_disconnected": return "Optional: device name contains";
            case "headphones_disconnected": return "No parameter needed";
            case "airplane_off": return "No parameter needed";
            case "mobile_data_off": return "No parameter needed";
            case "data_available": return "No parameter needed";
            case "data_unavailable": return "No parameter needed";
            case "not_roaming": return "No parameter needed";
            case "roaming_setting": return "No parameter needed";
            case "roaming_setting_off": return "No parameter needed";
            case "vpn_inactive": return "No parameter needed";
            case "nfc_off": return "No parameter needed";
            case "gps_off": return "No parameter needed";
            case "app_not_installed": return "Package name";
            case "app_disabled": return "Package name";
            case "not_in_call": return "No parameter needed";
            case "music_inactive": return "No parameter needed";
            case "volume_eq": return "Percent 0-100";
            case "brightness_eq": return "Percent 0-100";
            case "auto_brightness": return "Optional: off";
            case "dnd_off": return "No parameter needed";
            case "light_theme": return "No parameter needed";
            case "auto_rotate_off": return "No parameter needed";
            case "torch_off": return "No parameter needed";
            case "battery_temp_lte": return "Degrees Celsius";
            case "battery_temp_eq": return "Degrees Celsius";
            case "battery_saver_off": return "No parameter needed";
            case "calendar_free": return "Optional: title contains";
            case "time_since_boot_lte": return "Minutes";
            case "macro_disabled": return "Macro name or id";
            case "accessibility_off": return "No parameter needed";
            case "ringer_mode_is": return "normal, vibrate, silent, or vibrate_or_silent";
            default: return "No parameter needed";
        }
    }
}
