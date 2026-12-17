package com.mdauto;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * v12 engine-model depth helpers: multi-trigger group latching,
 * whole-macro label registry, and per-macro local-variable scopes.
 *
 * Patterns studied from the reference model (trigger list with OR
 * semantics, constraints at three levels, action labels, declared
 * locals); all code here is original MDAuto code. The AND/group logic
 * is an MDAuto extension: the reference trigger list is OR-only, so an
 * imported macro always lands in one "any" group and behaves as before.
 */
public final class V12Engine {
    private V12Engine() {}

    // ------------------------------------------------- trigger latching

    private static class Latch {
        long at;
        Map<String, String> vars;
    }

    /** macroId -> triggerId -> latch. In-memory only: latches do not
     *  survive process death (documented limit; a half-satisfied AND
     *  group simply starts over after a restart). */
    private static final Map<String, Map<String, Latch>> LATCHES =
            new HashMap<>();

    /** Outcome of feeding one trigger event into a macro's group logic. */
    public static class TriggerDecision {
        /** True when the macro should run now. */
        public boolean shouldRun;
        /** Trigger items whose firing satisfied the logic (when running). */
        public final List<Macro.TriggerItem> fired = new ArrayList<>();
        /** Merged trigger variables (oldest latch first, current event
         *  last) plus trigger_type / trigger_id / invoked_trigger_ids. */
        public final Map<String, String> vars = new HashMap<>();
        /** Enabled trigger ids still needed before the macro can run. */
        public final List<String> pendingIds = new ArrayList<>();
    }

    /**
     * Record that {@code matched} trigger items of {@code m} fired for
     * one event (their trigger-level constraints already passed) and
     * decide whether the macro runs.
     *
     * Semantics: a group is satisfied when its logic holds over latched
     * firings inside the macro's trigger window ("any": at least one
     * enabled member latched; "all": every enabled member latched).
     * The macro runs when, for triggerLogic "any", a group containing a
     * just-matched trigger is satisfied, or for "all", every group is
     * satisfied. Contributing latches are consumed on a run so the same
     * firings cannot re-trigger the macro.
     */
    public static synchronized TriggerDecision noteTriggersFired(
            Macro m, List<Macro.TriggerItem> matched,
            Map<String, String> eventVars) {
        TriggerDecision d = new TriggerDecision();
        if (eventVars != null) d.vars.putAll(eventVars);
        if (matched == null || matched.isEmpty()) return d;
        long now = System.currentTimeMillis();
        Map<String, Latch> latches = LATCHES.get(m.id);
        if (latches == null) {
            latches = new LinkedHashMap<>();
            LATCHES.put(m.id, latches);
        }
        pruneExpired(m, latches, now);
        for (Macro.TriggerItem t : matched) {
            Latch l = new Latch();
            l.at = now;
            l.vars = eventVars == null ? new HashMap<>()
                    : new HashMap<>(eventVars);
            latches.put(t.id, l);
        }
        List<Macro.TriggerItem> all = m.allTriggers();
        int groupCount = Math.max(1, m.triggerGroups.size());
        boolean[] groupSatisfied = new boolean[groupCount];
        for (int g = 0; g < groupCount; g++)
            groupSatisfied[g] = groupSatisfied(m, all, g, latches);
        Set<Integer> matchedGroups = new HashSet<>();
        for (Macro.TriggerItem t : matched) matchedGroups.add(t.group);
        if ("all".equals(m.triggerLogic)) {
            d.shouldRun = true;
            for (boolean s : groupSatisfied) if (!s) d.shouldRun = false;
        } else {
            for (int g : matchedGroups)
                if (g >= 0 && g < groupCount && groupSatisfied[g])
                    d.shouldRun = true;
        }
        if (d.shouldRun) {
            Set<Integer> contributing = new HashSet<>();
            if ("all".equals(m.triggerLogic)) {
                for (int g = 0; g < groupCount; g++) contributing.add(g);
            } else {
                for (int g : matchedGroups)
                    if (g >= 0 && g < groupCount && groupSatisfied[g])
                        contributing.add(g);
            }
            // Merge latched vars oldest-first; current event wins last.
            List<Map.Entry<String, Latch>> entries =
                    new ArrayList<>(latches.entrySet());
            Collections.sort(entries,
                    (a, b) -> Long.compare(a.getValue().at, b.getValue().at));
            Map<String, String> merged = new HashMap<>();
            for (Map.Entry<String, Latch> e : entries) {
                Macro.TriggerItem t = m.findTrigger(e.getKey());
                if (t == null || !contributing.contains(t.group)) continue;
                merged.putAll(e.getValue().vars);
                d.fired.add(t);
            }
            for (Macro.TriggerItem t : new ArrayList<>(d.fired))
                latches.remove(t.id);
            merged.putAll(d.vars);
            d.vars.clear();
            d.vars.putAll(merged);
            Macro.TriggerItem last = matched.get(matched.size() - 1);
            d.vars.put("trigger_type", last.type);
            d.vars.put("trigger_id", last.id);
            StringBuilder ids = new StringBuilder(), types = new StringBuilder();
            for (Macro.TriggerItem t : d.fired) {
                if (ids.length() > 0) { ids.append(','); types.append(','); }
                ids.append(t.id);
                types.append(t.type);
            }
            d.vars.put("invoked_trigger_ids", ids.toString());
            d.vars.put("invoked_trigger_types", types.toString());
            if (latches.isEmpty()) LATCHES.remove(m.id);
        } else {
            for (Macro.TriggerItem t : all) {
                if (t.disabled || latches.containsKey(t.id)) continue;
                if (t.group >= 0 && t.group < groupCount
                        && !groupSatisfied[t.group])
                    d.pendingIds.add(t.id);
            }
        }
        return d;
    }

    private static boolean groupSatisfied(Macro m,
            List<Macro.TriggerItem> all, int group,
            Map<String, Latch> latches) {
        String logic = group < m.triggerGroups.size()
                ? m.triggerGroups.get(group).logic : "any";
        boolean anyEnabled = false, anyLatched = false, allLatched = true;
        for (Macro.TriggerItem t : all) {
            if (t.group != group || t.disabled) continue;
            anyEnabled = true;
            if (latches.containsKey(t.id)) anyLatched = true;
            else allLatched = false;
        }
        if (!anyEnabled) return false;
        return "all".equals(logic) ? allLatched : anyLatched;
    }

    private static void pruneExpired(Macro m, Map<String, Latch> latches,
                                     long now) {
        if (m.triggerWindowSeconds <= 0) return;
        long maxAge = m.triggerWindowSeconds * 1000L;
        latches.entrySet().removeIf(e -> now - e.getValue().at > maxAge);
    }

    /** Drop latched firings for a macro (e.g. it was disabled/edited). */
    public static synchronized void clearLatches(String macroId) {
        if (macroId != null) LATCHES.remove(macroId);
    }

    /** Trigger ids currently latched and waiting for their group. */
    public static synchronized List<String> latchedTriggerIds(Macro m) {
        Map<String, Latch> latches = LATCHES.get(m.id);
        if (latches == null) return new ArrayList<>();
        pruneExpired(m, latches, System.currentTimeMillis());
        return new ArrayList<>(latches.keySet());
    }

    // ------------------------------------------------------ label registry

    /**
     * Whole-macro label registry: label name -> action index, including
     * labels inside If/Loop nesting and inside action blocks' flat list.
     * First definition wins. Labels strictly inside a disabled If/Loop
     * block are excluded. Both "label" actions and per-action label
     * fields register.
     */
    public static Map<String, Integer> labelRegistry(Macro m) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (m == null || m.actions == null) return out;
        List<int[]> disabledRanges = disabledBlockRanges(m);
        for (int i = 0; i < m.actions.size(); i++) {
            if (insideDisabled(disabledRanges, i)) continue;
            Macro.ActionItem a = m.actions.get(i);
            String name = null;
            if ("label".equals(a.type) && a.param != null
                    && !a.param.trim().isEmpty())
                name = a.param.trim();
            else if (a.label != null && !a.label.trim().isEmpty())
                name = a.label.trim();
            if (name != null && !out.containsKey(name)) out.put(name, i);
        }
        return out;
    }

    /** Label names defined more than once (name -> all indices). */
    public static Map<String, List<Integer>> duplicateLabels(Macro m) {
        Map<String, List<Integer>> all = new LinkedHashMap<>();
        if (m == null || m.actions == null) return all;
        List<int[]> disabledRanges = disabledBlockRanges(m);
        for (int i = 0; i < m.actions.size(); i++) {
            if (insideDisabled(disabledRanges, i)) continue;
            Macro.ActionItem a = m.actions.get(i);
            String name = null;
            if ("label".equals(a.type) && a.param != null
                    && !a.param.trim().isEmpty())
                name = a.param.trim();
            else if (a.label != null && !a.label.trim().isEmpty())
                name = a.label.trim();
            if (name == null) continue;
            List<Integer> list = all.get(name);
            if (list == null) { list = new ArrayList<>(); all.put(name, list); }
            list.add(i);
        }
        all.entrySet().removeIf(e -> e.getValue().size() < 2);
        return all;
    }

    private static boolean insideDisabled(List<int[]> ranges, int i) {
        for (int[] r : ranges) if (i > r[0] && i < r[1]) return true;
        return false;
    }

    /** [opener, closer] index ranges of disabled If/Loop blocks. */
    private static List<int[]> disabledBlockRanges(Macro m) {
        List<int[]> ranges = new ArrayList<>();
        int n = m.actions.size();
        for (int i = 0; i < n; i++) {
            Macro.ActionItem a = m.actions.get(i);
            if (!a.disabled) continue;
            boolean isIf = "if".equals(a.type) || "if_confirmed".equals(a.type);
            boolean isLoop = "loop".equals(a.type);
            if (!isIf && !isLoop) continue;
            int depth = 0, end = n;
            for (int j = i; j < n; j++) {
                String t = m.actions.get(j).type;
                if (isIf && ("if".equals(t) || "if_confirmed".equals(t))) depth++;
                else if (isLoop && "loop".equals(t)) depth++;
                else if (isIf && "endif".equals(t) && --depth == 0) { end = j; break; }
                else if (isLoop && "end_loop".equals(t) && --depth == 0) { end = j; break; }
            }
            ranges.add(new int[]{i, end});
        }
        return ranges;
    }

    // ------------------------------------------------------ local scope

    /**
     * Per-run variable scope passed through the engine as the vars map.
     * It holds trigger extras plus the running macro's declared locals.
     * Magic-text resolution order (Vars.substitute): {lv=name} reads
     * this scope only; {name} reads this scope first (locals and
     * trigger extras shadow globals), then globals, then magic tokens;
     * {v=name} reads globals only.
     */
    public static class LocalScope extends HashMap<String, String> {
        public final String macroId;
        /** Declared local names of the running macro. */
        public final Set<String> localNames = new HashSet<>();

        public LocalScope(String macroId) { this.macroId = macroId; }

        public boolean isLocal(String name) {
            return name != null && localNames.contains(rootName(name));
        }

        /** Write a local (path-aware for dictionary/array locals). */
        public void setLocal(String name, String value) {
            String n = name == null ? "" : name.trim();
            if (n.isEmpty()) return;
            List<String> parts = Vars.pathParts(n);
            if (parts.size() <= 1) {
                put(n, value == null ? "" : value);
                return;
            }
            String root = parts.get(0);
            Object container = parseContainer(get(root));
            if (container == null)
                container = isIndex(parts.get(1))
                        ? new JSONArray() : new JSONObject();
            try {
                setInto(container, parts, 1, value == null ? "" : value);
                put(root, container.toString());
            } catch (Exception ignored) {}
        }

        public void removeLocal(String name) {
            String n = name == null ? "" : name.trim();
            List<String> parts = Vars.pathParts(n);
            if (parts.size() <= 1) { remove(n); return; }
            Object container = parseContainer(get(parts.get(0)));
            if (container == null) return;
            try {
                removeFrom(container, parts, 1);
                put(parts.get(0), container.toString());
            } catch (Exception ignored) {}
        }
    }

    public static String rootName(String name) {
        if (name == null) return "";
        List<String> parts = Vars.pathParts(name.trim());
        return parts.isEmpty() ? name.trim() : parts.get(0);
    }

    /**
     * Build the scope for running {@code target} with caller/trigger
     * variables. The caller's own declared locals do not leak into the
     * callee (unless the callee declares the same name or it is a block
     * input/output). Declared locals start at their initial value,
     * unless the caller/trigger already supplied a value for that name
     * (block inputs and trigger extras seed the local).
     */
    public static LocalScope childScope(Map<String, String> callerVars,
                                        Macro target) {
        LocalScope scope = new LocalScope(target.id);
        Set<String> targetLocals = new HashSet<>();
        if (target.localVars != null)
            for (Macro.LocalVar v : target.localVars) targetLocals.add(v.name);
        scope.localNames.addAll(targetLocals);
        Set<String> blockIo = new HashSet<>();
        for (String s : (target.blockInputs + "," + target.blockOutputs)
                .split(","))
            if (!s.trim().isEmpty()) blockIo.add(s.trim());
        if (callerVars != null) {
            Set<String> callerLocals = callerVars instanceof LocalScope
                    ? ((LocalScope) callerVars).localNames
                    : Collections.<String>emptySet();
            for (Map.Entry<String, String> e : callerVars.entrySet()) {
                String k = e.getKey();
                if (callerLocals.contains(k)
                        && !targetLocals.contains(k)
                        && !blockIo.contains(k))
                    continue; // caller's locals stay in the caller
                scope.put(k, e.getValue());
            }
        }
        if (target.localVars != null) {
            for (Macro.LocalVar v : target.localVars)
                if (!scope.containsKey(v.name))
                    scope.put(v.name, v.value == null ? "" : v.value);
        }
        return scope;
    }

    /**
     * Copy output locals (declared output flag, plus legacy blockOutputs
     * names) from a finished run's scope back into the caller's map.
     * Returns the names written.
     */
    public static List<String> writeBackOutputs(
            Map<String, String> callerVars, Macro target, LocalScope scope) {
        List<String> written = new ArrayList<>();
        if (callerVars == null || scope == null) return written;
        Set<String> outputs = new HashSet<>();
        if (target.localVars != null)
            for (Macro.LocalVar v : target.localVars)
                if (v.output) outputs.add(v.name);
        for (String s : target.blockOutputs.split(","))
            if (!s.trim().isEmpty()) outputs.add(s.trim());
        for (String name : outputs) {
            if (scope.containsKey(name)) {
                callerVars.put(name, scope.get(name));
                written.add(name);
            }
        }
        return written;
    }

    // ------------------------------------------- local dictionary/array ops

    /**
     * var_op against a local variable (same op vocabulary and result
     * strings as Vars.op for globals): push/pop/shift/unshift/remove/
     * clear/sort/reverse/join/length/keys on dictionary/array locals.
     */
    public static String localVarOp(LocalScope scope, String path,
                                    String opSpec) {
        String spec = opSpec == null ? "" : opSpec.trim();
        String op = spec, arg = "";
        int colon = spec.indexOf(':');
        if (colon >= 0) {
            op = spec.substring(0, colon).trim();
            arg = spec.substring(colon + 1);
        }
        List<String> parts = Vars.pathParts(path == null ? "" : path);
        if (parts.isEmpty()) return "Variable name is empty";
        String root = parts.get(0);
        Object rootObj = parseContainer(scope.get(root));
        Object target = rootObj;
        for (int i = 1; i < parts.size() && target != null; i++) {
            String key = parts.get(i);
            if (target instanceof JSONObject)
                target = ((JSONObject) target).opt(key);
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
                case "push": case "append": case "unshift": {
                    JSONArray arr;
                    if (target instanceof JSONArray) arr = (JSONArray) target;
                    else if (target == null && parts.size() == 1) {
                        arr = new JSONArray();
                        rootObj = arr;
                    } else return path + " is not an array";
                    if (op.equalsIgnoreCase("unshift")) {
                        JSONArray next = new JSONArray();
                        next.put(coerce(arg));
                        for (int i = 0; i < arr.length(); i++)
                            next.put(arr.opt(i));
                        arr = next;
                        if (parts.size() == 1) rootObj = arr;
                        else setInto(rootObj, parts, 1, arr);
                    } else {
                        arr.put(coerce(arg));
                    }
                    scope.put(root, rootObj.toString());
                    return path + " length: " + arr.length();
                }
                case "pop": case "shift": {
                    if (!(target instanceof JSONArray))
                        return path + " is not an array";
                    JSONArray arr = (JSONArray) target;
                    if (arr.length() == 0)
                        return path + " is empty: ";
                    int idx = op.equalsIgnoreCase("pop")
                            ? arr.length() - 1 : 0;
                    String val = stringify(arr.opt(idx));
                    arr.remove(idx);
                    scope.put(root, rootObj.toString());
                    return path + " " + op.toLowerCase(Locale.US) + ": " + val;
                }
                case "remove": case "delete": {
                    if (target instanceof JSONObject) {
                        ((JSONObject) target).remove(arg.trim());
                        scope.put(root, rootObj.toString());
                        return "Removed " + path + "." + arg.trim();
                    }
                    if (target instanceof JSONArray) {
                        JSONArray arr = (JSONArray) target;
                        int idx = Integer.parseInt(arg.trim());
                        if (idx < 0) idx = arr.length() + idx;
                        if (idx < 0 || idx >= arr.length())
                            return "Index out of range";
                        arr.remove(idx);
                        scope.put(root, rootObj.toString());
                        return path + " length: " + arr.length();
                    }
                    return path + " is not a dictionary/array";
                }
                case "clear": {
                    Object empty = target instanceof JSONObject
                            ? new JSONObject() : new JSONArray();
                    if (parts.size() == 1) rootObj = empty;
                    else setInto(rootObj, parts, 1, empty);
                    scope.put(root, rootObj.toString());
                    return "Cleared " + path;
                }
                case "sort": case "reverse": {
                    if (!(target instanceof JSONArray))
                        return path + " is not an array";
                    JSONArray arr = (JSONArray) target;
                    List<Object> items = new ArrayList<>();
                    for (int i = 0; i < arr.length(); i++) items.add(arr.opt(i));
                    if (op.equalsIgnoreCase("reverse"))
                        Collections.reverse(items);
                    else Collections.sort(items, (a, b) -> {
                        Double na = numOrNull(stringify(a));
                        Double nb = numOrNull(stringify(b));
                        return (na != null && nb != null)
                                ? Double.compare(na, nb)
                                : stringify(a).compareToIgnoreCase(stringify(b));
                    });
                    JSONArray next = new JSONArray();
                    for (Object o : items) next.put(o);
                    if (parts.size() == 1) rootObj = next;
                    else setInto(rootObj, parts, 1, next);
                    scope.put(root, rootObj.toString());
                    return path + " = " + next;
                }
                case "join": {
                    if (!(target instanceof JSONArray))
                        return path + " is not an array";
                    JSONArray arr = (JSONArray) target;
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < arr.length(); i++) {
                        if (i > 0) sb.append(arg);
                        sb.append(stringify(arr.opt(i)));
                    }
                    return path + " join: " + sb;
                }
                case "length": case "size": case "count": {
                    int len = target instanceof JSONArray
                            ? ((JSONArray) target).length()
                            : target instanceof JSONObject
                                    ? ((JSONObject) target).length() : 0;
                    return path + " length: " + len;
                }
                case "keys": {
                    if (!(target instanceof JSONObject))
                        return path + " is not a dictionary";
                    List<String> keys = new ArrayList<>();
                    java.util.Iterator<String> it =
                            ((JSONObject) target).keys();
                    while (it.hasNext()) keys.add(it.next());
                    Collections.sort(keys);
                    return path + " keys: " + String.join(",", keys);
                }
                default:
                    return "Unknown var_op: " + op;
            }
        } catch (Exception e) {
            return "Error: " + e.getMessage();
        }
    }

    // ---------------------------------------------------------- JSON utils

    static Object parseContainer(String value) {
        if (value == null) return null;
        String v = value.trim();
        try {
            if (v.startsWith("{")) return new JSONObject(v);
            if (v.startsWith("[")) return new JSONArray(v);
        } catch (Exception ignored) {}
        return null;
    }

    private static boolean isIndex(String s) { return s.matches("-?\\d+"); }

    private static Object coerce(String value) {
        if (value == null) return "";
        String v = value.trim();
        if (v.equalsIgnoreCase("true")) return Boolean.TRUE;
        if (v.equalsIgnoreCase("false")) return Boolean.FALSE;
        Object container = parseContainer(v);
        if (container != null) return container;
        try { return Long.parseLong(v); } catch (Exception ignored) {}
        try { return Double.parseDouble(v); } catch (Exception ignored) {}
        return value;
    }

    private static String stringify(Object o) {
        if (o == null || o == JSONObject.NULL) return "";
        return String.valueOf(o);
    }

    private static Double numOrNull(String s) {
        try { return Double.parseDouble(s.trim()); }
        catch (Exception e) { return null; }
    }

    private static void setInto(Object container, List<String> parts,
                                int i, Object value) throws Exception {
        String key = parts.get(i);
        boolean last = i == parts.size() - 1;
        if (container instanceof JSONObject) {
            JSONObject obj = (JSONObject) container;
            if (last) {
                obj.put(key, value instanceof String
                        ? coerce((String) value) : value);
                return;
            }
            Object child = obj.opt(key);
            if (!(child instanceof JSONObject)
                    && !(child instanceof JSONArray)) {
                Object parsed = child instanceof String
                        ? parseContainer((String) child) : null;
                child = parsed != null ? parsed
                        : isIndex(parts.get(i + 1))
                                ? new JSONArray() : new JSONObject();
                obj.put(key, child);
            }
            setInto(child, parts, i + 1, value);
        } else if (container instanceof JSONArray) {
            JSONArray arr = (JSONArray) container;
            int idx = Integer.parseInt(key);
            while (arr.length() <= idx) arr.put(JSONObject.NULL);
            if (last) {
                arr.put(idx, value instanceof String
                        ? coerce((String) value) : value);
                return;
            }
            Object child = arr.opt(idx);
            if (!(child instanceof JSONObject)
                    && !(child instanceof JSONArray)) {
                Object parsed = child instanceof String
                        ? parseContainer((String) child) : null;
                child = parsed != null ? parsed
                        : isIndex(parts.get(i + 1))
                                ? new JSONArray() : new JSONObject();
                arr.put(idx, child);
            }
            setInto(child, parts, i + 1, value);
        }
    }

    private static void removeFrom(Object container, List<String> parts,
                                   int i) throws Exception {
        String key = parts.get(i);
        boolean last = i == parts.size() - 1;
        if (container instanceof JSONObject) {
            JSONObject obj = (JSONObject) container;
            if (last) { obj.remove(key); return; }
            Object child = obj.opt(key);
            if (child instanceof JSONObject || child instanceof JSONArray)
                removeFrom(child, parts, i + 1);
        } else if (container instanceof JSONArray) {
            JSONArray arr = (JSONArray) container;
            int idx = Integer.parseInt(key);
            if (idx < 0 || idx >= arr.length()) return;
            if (last) { arr.remove(idx); return; }
            Object child = arr.opt(idx);
            if (child instanceof JSONObject || child instanceof JSONArray)
                removeFrom(child, parts, i + 1);
        }
    }
}
