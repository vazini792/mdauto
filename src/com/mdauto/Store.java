package com.mdauto;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Persists macros as JSON in the app's private files dir; import/export.
 *  v12 model fields (trigger list/groups, per-item constraints, local
 *  variables) ride inside each macro's JSON via Macro.toJson/fromJson;
 *  older JSON loads through the same path with defaults, so saved data
 *  is preserved across the upgrade. Local variables are per-macro and
 *  are never flattened into the exported global variables.
 *  Original MDAuto code. */
public class Store {
    private static File file(Context c) { return new File(c.getFilesDir(), "macros.json"); }

    public static synchronized List<Macro> load(Context c) {
        List<Macro> out = new ArrayList<>();
        try {
            File f = file(c);
            if (!f.exists()) return out;
            JSONArray arr = new JSONArray(Vars.readAll(f));
            for (int i = 0; i < arr.length(); i++) out.add(Macro.fromJson(arr.getJSONObject(i)));
        } catch (Exception ignored) {}
        return out;
    }

    public static synchronized void save(Context c, List<Macro> macros) {
        try {
            JSONArray arr = new JSONArray();
            for (Macro m : macros) arr.put(m.toJson());
            // Write-then-rename so a crash mid-save cannot truncate
            // the macro store.
            File tmp = new File(c.getFilesDir(), "macros.json.tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
                out.flush();
            }
            if (!tmp.renameTo(file(c))) {
                try (FileOutputStream out = new FileOutputStream(file(c))) {
                    out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
                }
                tmp.delete();
            }
        } catch (Exception ignored) {}
    }

    /** Enabled macros carrying an enabled trigger item of this type
     *  (any position in the trigger list, v12). Integrator helper for
     *  watchers that used to scan m.trigger directly. */
    public static synchronized List<Macro> macrosWithTrigger(
            Context c, String triggerType) {
        List<Macro> out = new ArrayList<>();
        for (Macro m : load(c))
            if (m.enabled && !"block".equals(m.kind)
                    && m.hasTriggerType(triggerType))
                out.add(m);
        return out;
    }

    public static synchronized void add(Context c, Macro m) {
        List<Macro> all = load(c); all.add(m); save(c, all);
    }

    public static synchronized void update(Context c, Macro m) {
        List<Macro> all = load(c);
        for (int i = 0; i < all.size(); i++)
            if (all.get(i).id.equals(m.id)) { all.set(i, m); save(c, all); return; }
        all.add(m); save(c, all);
    }

    public static synchronized void delete(Context c, String id) {
        List<Macro> all = load(c);
        all.removeIf(m -> m.id.equals(id));
        save(c, all);
    }

    public static synchronized Macro byId(Context c, String id) {
        for (Macro m : load(c)) if (m.id.equals(id)) return m;
        return null;
    }

    public static synchronized Macro byNameOrId(Context c, String key) {
        if (key == null) return null;
        String k = key.trim();
        for (Macro m : load(c)) if (m.id.equals(k)) return m;
        for (Macro m : load(c)) if (m.name.equalsIgnoreCase(k)) return m;
        return null;
    }

    /** Export all macros (+ variables) as pretty JSON. */
    public static String exportJson(Context c) {
        try {
            JSONObject root = new JSONObject();
            root.put("app", "MDAuto");
            // v3: macro JSON may carry trigger lists/groups, per-item
            // constraints and local variables. v2 readers ignore the
            // new keys and see the legacy primary trigger; v3 readers
            // import v2 exports unchanged.
            root.put("version", 3);
            JSONArray arr = new JSONArray();
            for (Macro m : load(c)) arr.put(m.toJson());
            root.put("macros", arr);
            JSONObject vars = new JSONObject();
            for (java.util.Map.Entry<String, String> e : Vars.all(c).entrySet())
                vars.put(e.getKey(), e.getValue());
            root.put("variables", vars);
            return root.toString(2);
        } catch (Exception e) { return "[]"; }
    }

    /** Import macros from export JSON, a bare array, or a single macro object.
     *  Existing macros are kept; id collisions get fresh ids.
     *  Returns number imported, or -1 on parse failure. */
    public static synchronized int importJson(Context c, String text) {
        try {
            JSONArray arr;
            String t = text.trim();
            if (t.startsWith("[")) {
                arr = new JSONArray(t);
            } else {
                JSONObject root = new JSONObject(t);
                arr = root.optJSONArray("macros");
                if (arr == null) { arr = new JSONArray(); arr.put(root); }
                JSONObject vars = root.optJSONObject("variables");
                if (vars != null) {
                    java.util.Iterator<String> it = vars.keys();
                    while (it.hasNext()) {
                        String k = it.next();
                        Vars.set(c, k, vars.optString(k, ""));
                    }
                }
            }
            List<Macro> all = load(c);
            Set<String> ids = new HashSet<>();
            for (Macro m : all) ids.add(m.id);
            int count = 0;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Macro m = Macro.fromJson(o);
                if (ids.contains(m.id)) m.id = UUID.randomUUID().toString();
                ids.add(m.id);
                all.add(m);
                count++;
            }
            save(c, all);
            return count;
        } catch (Exception e) { return -1; }
    }
}
