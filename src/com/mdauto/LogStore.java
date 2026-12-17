package com.mdauto;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Run history: last 200 entries persisted as JSON, newest first.
 *  Original MDAuto code. */
public class LogStore {
    private static final int MAX = 200;

    public static class Entry {
        public long time;
        public String macro, trigger, result;
    }

    private static File file(Context c) { return new File(c.getFilesDir(), "runlog.json"); }

    public static synchronized List<Entry> list(Context c) {
        List<Entry> out = new ArrayList<>();
        try {
            File f = file(c);
            if (!f.exists()) return out;
            JSONArray arr = new JSONArray(Vars.readAll(f));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Entry e = new Entry();
                e.time = o.optLong("time", 0);
                e.macro = o.optString("macro", "");
                e.trigger = o.optString("trigger", "");
                e.result = o.optString("result", "");
                out.add(e);
            }
        } catch (Exception ignored) {}
        return out;
    }

    public static synchronized void add(Context c, String macro, String trigger, String result) {
        List<Entry> all = list(c);
        Entry e = new Entry();
        e.time = System.currentTimeMillis();
        e.macro = macro; e.trigger = trigger;
        e.result = result == null ? "" : (result.length() > 1000 ? result.substring(0, 1000) : result);
        all.add(0, e);
        while (all.size() > MAX) all.remove(all.size() - 1);
        save(c, all);
    }

    public static synchronized void clear(Context c) { save(c, new ArrayList<>()); }

    private static void save(Context c, List<Entry> all) {
        try {
            JSONArray arr = new JSONArray();
            for (Entry e : all) {
                JSONObject o = new JSONObject();
                o.put("time", e.time); o.put("macro", e.macro);
                o.put("trigger", e.trigger); o.put("result", e.result);
                arr.put(o);
            }
            try (FileOutputStream out = new FileOutputStream(file(c))) {
                out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }
}
