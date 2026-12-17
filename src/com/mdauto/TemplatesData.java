package com.mdauto;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Data-driven template library (MDAuto v5 materials).
 *
 * Templates live in assets/templates.json instead of being hardcoded in the
 * UI. Each entry wraps a macro object in exactly the shape
 * {@link Macro#fromJson(JSONObject)} reads, plus display metadata
 * (description, icon drawable name, permission notes). Adding a template
 * copies it with a fresh id and leaves it disabled, so the user reviews and
 * edits it (several templates contain placeholders such as coordinates or a
 * package name) before switching it on.
 *
 * Coordinator wiring: replace MainActivity.templates() with
 * TemplatesData.load(this), render TemplateEntry fields, and use
 * entry.toMacro() for "Add macro" / "Use and edit". Note the build must
 * package assets/templates.json (and assets/help/*) into the APK; if the
 * asset is missing, load() returns an empty list rather than crashing.
 *
 * Original MDAuto code and content.
 */
public final class TemplatesData {
    private TemplatesData() {}

    public static final String ASSET_PATH = "templates.json";

    /** One template-library entry. */
    public static final class TemplateEntry {
        public final String id;
        public final String name;
        public final String category;
        /** Drawable resource name, e.g. "ic_sun" (see res/drawable). */
        public final String icon;
        public final String description;
        /** Human-readable permission/setup notes, may be empty. */
        public final List<String> needs;
        private final JSONObject macroJson;

        TemplateEntry(String id, String name, String category, String icon,
                      String description, List<String> needs,
                      JSONObject macroJson) {
            this.id = id;
            this.name = name;
            this.category = category;
            this.icon = icon;
            this.description = description;
            this.needs = needs;
            this.macroJson = macroJson;
        }

        public String trigger() { return macroJson.optString("trigger", "manual"); }
        public String triggerParam() { return macroJson.optString("triggerParam", ""); }

        /** Action type ids in run order, for list summaries. */
        public List<String> actionTypes() {
            List<String> out = new ArrayList<>();
            JSONArray aa = macroJson.optJSONArray("actions");
            if (aa != null) {
                for (int i = 0; i < aa.length(); i++) {
                    JSONObject a = aa.optJSONObject(i);
                    if (a != null) out.add(a.optString("type", "toast"));
                }
            }
            return out;
        }

        /** Fresh, disabled copy ready to store or open in the editor. */
        public Macro toMacro() {
            Macro m = Macro.fromJson(macroJson);
            m.id = UUID.randomUUID().toString();
            m.enabled = false;
            m.lastRun = 0;
            m.lastResult = "";
            if (m.name == null || m.name.isEmpty()) m.name = name;
            if (m.category == null || m.category.isEmpty()) m.category = category;
            m.syncLegacy();
            return m;
        }

        /** Drawable resource id for {@link #icon}, or 0 if unknown. */
        public int iconResId(Context ctx) {
            if (icon == null || icon.isEmpty()) return 0;
            return ctx.getResources().getIdentifier(
                    icon, "drawable", ctx.getPackageName());
        }
    }

    private static List<TemplateEntry> cache;

    /** Load (and cache) the bundled template library; empty on any failure. */
    public static synchronized List<TemplateEntry> load(Context ctx) {
        if (cache != null) return cache;
        List<TemplateEntry> out = new ArrayList<>();
        try (InputStream in = ctx.getAssets().open(ASSET_PATH)) {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
            out = parse(new String(buf.toByteArray(), StandardCharsets.UTF_8));
        } catch (Exception ignored) {
            // Missing asset (build not packaging assets yet) -> empty library.
        }
        cache = out;
        return cache;
    }

    /** Parse templates.json text. Malformed entries are skipped. */
    public static List<TemplateEntry> parse(String json) {
        List<TemplateEntry> out = new ArrayList<>();
        try {
            JSONObject root = new JSONObject(json);
            JSONArray arr = root.optJSONArray("templates");
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                JSONObject macro = o.optJSONObject("macro");
                if (macro == null) continue;
                List<String> needs = new ArrayList<>();
                JSONArray na = o.optJSONArray("needs");
                if (na != null) {
                    for (int j = 0; j < na.length(); j++) {
                        String s = na.optString(j, "");
                        if (!s.isEmpty()) needs.add(s);
                    }
                }
                out.add(new TemplateEntry(
                        o.optString("id", "template-" + i),
                        o.optString("name", macro.optString("name", "Template")),
                        o.optString("category", macro.optString("category", "")),
                        o.optString("icon", ""),
                        o.optString("description", ""),
                        needs, macro));
            }
        } catch (Exception ignored) {}
        return out;
    }

    /** Distinct categories in first-seen order, for filter chips. */
    public static List<String> categories(List<TemplateEntry> entries) {
        LinkedHashSet<String> set = new LinkedHashSet<>();
        for (TemplateEntry e : entries) {
            if (e.category != null && !e.category.isEmpty()) set.add(e.category);
        }
        return new ArrayList<>(set);
    }

    /** Filter by category (empty = all) and free-text query. */
    public static List<TemplateEntry> filter(List<TemplateEntry> entries,
                                             String category, String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.US);
        List<TemplateEntry> out = new ArrayList<>();
        for (TemplateEntry e : entries) {
            if (category != null && !category.isEmpty()
                    && !category.equals(e.category)) continue;
            if (!q.isEmpty()
                    && !e.name.toLowerCase(Locale.US).contains(q)
                    && !e.category.toLowerCase(Locale.US).contains(q)
                    && !e.description.toLowerCase(Locale.US).contains(q)
                    && !e.trigger().toLowerCase(Locale.US).contains(q)) continue;
            out.add(e);
        }
        return out;
    }
}
