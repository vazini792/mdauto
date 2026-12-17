package com.mdauto;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RemoteViews;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * MDAuto v12 custom-widget builder (gap-closure part C). Original MDAuto
 * code, text and layout; only the generic pattern (one highly customisable
 * widget definition made of layout rows of macro/variable/text/image items,
 * offered at several grid sizes, refreshed on events) was studied from the
 * reference audit. Nothing is copied.
 *
 * <p>A widget <em>definition</em> is rows of items. Item types:
 * {@code text, button, icon, variable, toggle, progress, divider, spacer}.
 * Each item has text (magic text), an optional bound variable, colours,
 * font size/bold, alignment, weight, and a tap action spec using the same
 * grammar as scenes ({@code macro:name, togglevar:v, incvar:v, setvar:v=1,
 * scene:id, event:label, open:package, url:..., refresh, none}).
 * Definitions persist in {@code v12_widgets.json}; every placed widget
 * instance stores its definition id (plus optional title override) in the
 * {@code v12widgets} preferences, so instances are independent.
 *
 * <p>Rendering uses {@link RemoteViews} built from the existing v7/v9
 * widget layouts (no new layout files in this part): the root is
 * {@code widget9_text_layout} emptied and refilled with one child
 * RemoteViews per row, each row holding one child per item, each item
 * carrying its own tap PendingIntent. Three provider classes
 * ({@link CustomWidget}, {@link CustomWidgetSmall},
 * {@link CustomWidgetLarge}) give 2x2 / 1x1 / 4x2 fixed-size entries in
 * the launcher picker, all resizable.
 *
 * <p>Update triggers: {@link #refreshAll(Context)},
 * {@link #refreshDefinition(Context, String)},
 * {@link #onVariableChanged(Context, String)} (call from variable writes),
 * the {@code com.mdauto.V12_WIDGET_REFRESH} broadcast, boot/package-replace
 * via {@link RefreshReceiver}, a periodic alarm
 * ({@link #scheduleRefresh(Context)}), and the provider-info
 * updatePeriodMillis. Manifest entries are in
 * {@code libs/V12C-MANIFEST-SNIPPET.xml}; provider info in
 * {@code res/xml/v12_widget_custom*_info.xml}.
 */
public final class V12Widgets {
    private V12Widgets() {}

    public static final String FILE = "v12_widgets.json";
    public static final String PREFS = "v12widgets";
    public static final String ACTION_TAP = "com.mdauto.V12_WIDGET_TAP";
    public static final String ACTION_REFRESH =
            "com.mdauto.V12_WIDGET_REFRESH";
    public static final String[] ITEM_TYPES = {
            "text", "button", "icon", "variable", "toggle", "progress",
            "divider", "spacer"};

    static String t(Context c, String en, String fa) {
        return V11.t(c, en, fa);
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    // ==================================================================
    // Model + persistence
    // ==================================================================

    public static JSONObject newDefinition(Context ctx, String name) {
        JSONObject d = new JSONObject();
        try {
            d.put("id", UUID.randomUUID().toString());
            d.put("name", name == null || name.isEmpty()
                    ? t(ctx, "Custom widget", "ویجت سفارشی") : name);
            d.put("bgColor", 0xFF182028);
            d.put("fgColor", 0xFFEDF2F4);
            d.put("paddingDp", 8);
            d.put("refreshMin", 30);     // periodic refresh, 0 = off
            d.put("rows", new JSONArray());
        } catch (Exception ignored) {}
        return d;
    }

    public static JSONObject newRow() {
        JSONObject r = new JSONObject();
        try {
            r.put("id", UUID.randomUUID().toString());
            r.put("heightDp", 0);        // 0 = wrap content
            r.put("items", new JSONArray());
        } catch (Exception ignored) {}
        return r;
    }

    public static JSONObject newItem(String type) {
        JSONObject it = new JSONObject();
        try {
            it.put("id", UUID.randomUUID().toString());
            it.put("type", type);
            it.put("text", defaultText(type));
            it.put("icon", "ic_launcher");
            it.put("variable", "");
            it.put("tapAction", "button".equals(type)
                    || "icon".equals(type) ? "event:" : "none");
            it.put("textColor", 0);      // 0 = inherit definition fg
            it.put("bgColor", 0);        // 0 = transparent
            it.put("fontSize", "button".equals(type) ? 15 : 14);
            it.put("bold", "button".equals(type));
            it.put("align", "center");   // start | center | end
            it.put("weight", 1);
            it.put("min", 0);
            it.put("max", 100);
        } catch (Exception ignored) {}
        return it;
    }

    static String defaultText(String type) {
        switch (type) {
            case "button": return "Run";
            case "variable": return "";
            case "toggle": return "Toggle";
            case "text": return "Text";
            default: return "";
        }
    }

    static File file(Context ctx) {
        return new File(ctx.getFilesDir(), FILE);
    }

    public static synchronized List<JSONObject> load(Context ctx) {
        List<JSONObject> out = new ArrayList<>();
        try {
            File f = file(ctx);
            if (f.exists()) {
                JSONObject root = new JSONObject(new String(
                        V12Scenes.readAll(f), StandardCharsets.UTF_8));
                JSONArray arr = root.optJSONArray("definitions");
                if (arr != null)
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o != null) out.add(o);
                    }
            }
        } catch (Exception ignored) {}
        return out;
    }

    public static synchronized void save(Context ctx,
                                         List<JSONObject> defs) {
        try {
            JSONObject root = new JSONObject();
            root.put("version", 1);
            JSONArray arr = new JSONArray();
            for (JSONObject d : defs) arr.put(d);
            root.put("definitions", arr);
            try (FileOutputStream out = new FileOutputStream(file(ctx))) {
                out.write(root.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }

    public static synchronized String saveDefinition(Context ctx,
                                                     JSONObject def) {
        List<JSONObject> all = load(ctx);
        String id = def.optString("id");
        if (id.isEmpty()) {
            id = UUID.randomUUID().toString();
            try { def.put("id", id); } catch (Exception ignored) {}
        }
        boolean replaced = false;
        for (int i = 0; i < all.size(); i++)
            if (id.equals(all.get(i).optString("id"))) {
                all.set(i, def); replaced = true;
            }
        if (!replaced) all.add(def);
        save(ctx, all);
        return id;
    }

    public static synchronized boolean deleteDefinition(Context ctx,
                                                        String id) {
        List<JSONObject> all = load(ctx);
        boolean removed = all.removeIf(
                d -> id != null && id.equals(d.optString("id")));
        if (removed) save(ctx, all);
        return removed;
    }

    public static JSONObject byIdOrName(Context ctx, String key) {
        if (key == null) return null;
        JSONObject byName = null;
        for (JSONObject d : load(ctx)) {
            if (key.equals(d.optString("id"))) return d;
            if (key.equals(d.optString("name"))) byName = d;
        }
        return byName;
    }

    static JSONArray rows(JSONObject def) {
        JSONArray a = def.optJSONArray("rows");
        if (a == null) {
            a = new JSONArray();
            try { def.put("rows", a); } catch (Exception ignored) {}
        }
        return a;
    }

    static JSONArray rowItems(JSONObject row) {
        JSONArray a = row.optJSONArray("items");
        if (a == null) {
            a = new JSONArray();
            try { row.put("items", a); } catch (Exception ignored) {}
        }
        return a;
    }

    // ---- per-instance config ----

    static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static void bindInstance(Context ctx, int appWidgetId,
                                    String definitionId, String title) {
        prefs(ctx).edit()
                .putString("def_" + appWidgetId, definitionId)
                .putString("title_" + appWidgetId,
                        title == null ? "" : title)
                .apply();
    }

    public static String instanceDefinitionId(Context ctx, int appWidgetId) {
        return prefs(ctx).getString("def_" + appWidgetId, "");
    }

    public static String instanceTitle(Context ctx, int appWidgetId) {
        return prefs(ctx).getString("title_" + appWidgetId, "");
    }

    static void unbindInstances(Context ctx, int[] ids) {
        SharedPreferences.Editor e = prefs(ctx).edit();
        for (int id : ids) {
            e.remove("def_" + id);
            e.remove("title_" + id);
        }
        e.apply();
    }

    /** Definition for an instance, falling back to the first definition
     *  (or a starter definition) so a fresh widget never renders blank. */
    static JSONObject definitionFor(Context ctx, int appWidgetId) {
        String defId = instanceDefinitionId(ctx, appWidgetId);
        JSONObject def = defId.isEmpty() ? null : byIdOrName(ctx, defId);
        if (def != null) return def;
        List<JSONObject> all = load(ctx);
        if (!all.isEmpty()) return all.get(0);
        JSONObject starter = starterDefinition(ctx);
        saveDefinition(ctx, starter);
        return starter;
    }

    static JSONObject starterDefinition(Context ctx) {
        JSONObject d = newDefinition(ctx,
                t(ctx, "Custom widget", "ویجت سفارشی"));
        try {
            JSONArray rs = rows(d);
            JSONObject r1 = newRow();
            JSONObject title = newItem("text");
            title.put("text", "MDAuto · {time}");
            title.put("bold", true);
            title.put("fontSize", 16);
            rowItems(r1).put(title);
            rs.put(r1);
            JSONObject r2 = newRow();
            JSONObject batt = newItem("variable");
            batt.put("text", t(ctx, "Battery", "باتری") + " {battery}%");
            rowItems(r2).put(batt);
            JSONObject btn = newItem("button");
            btn.put("text", t(ctx, "Open", "باز کن"));
            btn.put("tapAction", "open:" + ctx.getPackageName());
            rowItems(r2).put(btn);
            rs.put(r2);
        } catch (Exception ignored) {}
        return d;
    }

    // ==================================================================
    // RemoteViews rendering (existing layouts only)
    // ==================================================================

    static int resId(Context ctx, String type, String name) {
        return ctx.getResources().getIdentifier(
                name, type, ctx.getPackageName());
    }

    static Class<?>[] providerClasses() {
        return new Class<?>[]{CustomWidget.class,
                CustomWidgetSmall.class, CustomWidgetLarge.class};
    }

    public static RemoteViews buildViews(Context ctx, int appWidgetId) {
        JSONObject def = definitionFor(ctx, appWidgetId);
        String pkg = ctx.getPackageName();
        int rootLayout = resId(ctx, "layout", "widget9_text_layout");
        RemoteViews root = new RemoteViews(pkg, rootLayout);
        int bgId = resId(ctx, "id", "v9w_bg");
        int bg = V12Scenes.parseColor(def.opt("bgColor"), 0xFF182028);
        if (bgId != 0) {
            root.setInt(bgId, "setBackgroundColor", bg);
            root.removeAllViews(bgId);
        }
        String titleOverride = instanceTitle(ctx, appWidgetId);
        JSONArray rs = rows(def);
        boolean any = false;
        if (!titleOverride.isEmpty()) {
            root.addView(bgId, itemViews(ctx, appWidgetId, def,
                    titleItem(titleOverride), -1, -1));
            any = true;
        }
        for (int r = 0; r < rs.length(); r++) {
            JSONObject row = rs.optJSONObject(r);
            if (row == null) continue;
            JSONArray its = rowItems(row);
            if (its.length() == 0) continue;
            // Row container: reuse the horizontal list-item layout and
            // refill it with item children.
            int rowLayout = resId(ctx, "layout", "widget_list_item_layout");
            RemoteViews rowViews = new RemoteViews(pkg, rowLayout);
            int rowRoot = resId(ctx, "id", "widget_item_root");
            if (rowRoot != 0) {
                rowViews.removeAllViews(rowRoot);
                rowViews.setInt(rowRoot, "setBackgroundColor",
                        Color.TRANSPARENT);
            }
            for (int i = 0; i < its.length(); i++) {
                JSONObject it = its.optJSONObject(i);
                if (it == null) continue;
                rowViews.addView(rowRoot,
                        itemViews(ctx, appWidgetId, def, it, r, i));
            }
            if (bgId != 0) root.addView(bgId, rowViews);
            any = true;
        }
        if (!any && bgId != 0) {
            JSONObject empty = newItem("text");
            try {
                empty.put("text", def.optString("name", "MDAuto"));
            } catch (Exception ignored) {}
            root.addView(bgId, itemViews(ctx, appWidgetId, def, empty,
                    -1, -1));
        }
        return root;
    }

    static JSONObject titleItem(String title) {
        JSONObject it = newItem("text");
        try {
            it.put("text", title);
            it.put("bold", true);
            it.put("fontSize", 16);
        } catch (Exception ignored) {}
        return it;
    }

    static String itemText(Context ctx, JSONObject it) {
        String type = it.optString("type", "text");
        String var = it.optString("variable", "");
        String text = it.optString("text", "");
        Map<String, String> extras = new HashMap<>();
        if (!var.isEmpty()) extras.put("widget_value",
                Vars.getPath(ctx, var));
        String out = Vars.substitute(ctx, text, extras);
        if ("variable".equals(type) && text.isEmpty() && !var.isEmpty())
            out = Vars.getPath(ctx, var);
        if ("toggle".equals(type)) {
            boolean on = !var.isEmpty()
                    && V12Scenes.truthy(Vars.getPath(ctx, var));
            out = (out.isEmpty() ? var : out) + (on ? " ●" : " ○");
        }
        return out;
    }

    static RemoteViews itemViews(Context ctx, int appWidgetId,
                                 JSONObject def, JSONObject it,
                                 int rowIdx, int itemIdx) {
        String pkg = ctx.getPackageName();
        String type = it.optString("type", "text");
        int fg = V12Scenes.parseColor(it.opt("textColor"), 0);
        if (fg == 0)
            fg = V12Scenes.parseColor(def.opt("fgColor"), 0xFFEDF2F4);
        int bg = V12Scenes.parseColor(it.opt("bgColor"), 0);
        RemoteViews views;
        int clickTarget;
        if ("icon".equals(type)) {
            views = new RemoteViews(pkg,
                    resId(ctx, "layout", "widget9_image_layout"));
            int iv = resId(ctx, "id", "v9w_image");
            int label = resId(ctx, "id", "v9w_label");
            int rootId = resId(ctx, "id", "v9w_bg");
            if (rootId != 0)
                views.setInt(rootId, "setBackgroundColor",
                        bg != 0 ? bg : Color.TRANSPARENT);
            int iconRes = resId(ctx, "drawable",
                    it.optString("icon", "ic_launcher"));
            if (iconRes == 0) iconRes = resId(ctx, "drawable", "ic_launcher");
            if (iv != 0 && iconRes != 0)
                views.setImageViewResource(iv, iconRes);
            String text = itemText(ctx, it);
            if (label != 0) {
                views.setTextViewText(label, text);
                views.setTextColor(label, fg);
                views.setViewVisibility(label, text.isEmpty()
                        ? View.GONE : View.VISIBLE);
            }
            clickTarget = rootId;
        } else if ("progress".equals(type)) {
            views = new RemoteViews(pkg,
                    resId(ctx, "layout", "widget9_progress_layout"));
            int rootId = resId(ctx, "id", "v9w_bg");
            int label = resId(ctx, "id", "v9w_label");
            int bar = resId(ctx, "id", "v9w_bar");
            if (rootId != 0)
                views.setInt(rootId, "setBackgroundColor",
                        bg != 0 ? bg : Color.TRANSPARENT);
            String var = it.optString("variable", "");
            double min = it.optDouble("min", 0);
            double max = it.optDouble("max", 100);
            double cur = var.isEmpty() ? min
                    : V12Scenes.parseDouble(Vars.getPath(ctx, var), min);
            if (bar != 0)
                views.setProgressBar(bar, 1000, max <= min ? 0
                        : (int) Math.round(1000 * (cur - min) / (max - min)),
                        false);
            if (label != 0) {
                String text = itemText(ctx, it);
                views.setTextViewText(label, text.isEmpty()
                        ? V12Scenes.trimNum(cur) : text);
                views.setTextColor(label, fg);
            }
            clickTarget = rootId;
        } else {
            // text / button / variable / toggle / divider / spacer all
            // ride on the single-label row layout.
            views = new RemoteViews(pkg,
                    resId(ctx, "layout", "widget_list_item_layout"));
            int rootId = resId(ctx, "id", "widget_item_root");
            int label = resId(ctx, "id", "widget_item_label");
            if (rootId != 0) {
                int fill = bg;
                if (fill == 0 && "button".equals(type))
                    fill = SettingsExtras.palette(ctx).accent;
                if (fill == 0 && "divider".equals(type)) fill = fg;
                views.setInt(rootId, "setBackgroundColor",
                        fill != 0 ? fill : Color.TRANSPARENT);
            }
            if (label != 0) {
                String text = "divider".equals(type)
                        || "spacer".equals(type) ? " " : itemText(ctx, it);
                views.setTextViewText(label, text);
                int color = fg;
                if ("button".equals(type) && bg == 0
                        && V12Scenes.parseColor(it.opt("textColor"), 0) == 0)
                    color = SettingsExtras.palette(ctx).onAccent();
                views.setTextColor(label, color);
                views.setFloat(label, "setTextSize",
                        it.optInt("fontSize", 14));
                String align = it.optString("align", "center");
                views.setInt(label, "setGravity",
                        "start".equals(align) ? Gravity.START
                                | Gravity.CENTER_VERTICAL
                                : "end".equals(align) ? Gravity.END
                                        | Gravity.CENTER_VERTICAL
                                : Gravity.CENTER);
            }
            clickTarget = rootId;
        }
        String spec = it.optString("tapAction", "none");
        if (clickTarget != 0 && spec != null && !spec.isEmpty()
                && !"none".equals(spec)) {
            Intent tap = new Intent(ctx, CustomWidget.class);
            tap.setAction(ACTION_TAP);
            tap.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
            tap.putExtra("v12_def_id", def.optString("id"));
            tap.putExtra("v12_item_id", it.optString("id"));
            tap.putExtra("v12_row", rowIdx);
            tap.putExtra("v12_item", itemIdx);
            tap.setData(Uri.parse("mdauto://v12widget/" + appWidgetId
                    + "/" + rowIdx + "/" + itemIdx + "/"
                    + it.optString("id")));
            PendingIntent pi = PendingIntent.getBroadcast(ctx,
                    appWidgetId * 131 + rowIdx * 17 + itemIdx + 7, tap,
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | PendingIntent.FLAG_IMMUTABLE);
            views.setOnClickPendingIntent(clickTarget, pi);
        }
        return views;
    }

    // ==================================================================
    // Provider + refresh plumbing
    // ==================================================================

    public static class CustomWidget extends AppWidgetProvider {
        @Override public void onUpdate(Context ctx, AppWidgetManager mgr,
                                       int[] ids) {
            for (int id : ids) updateInstance(ctx, mgr, id);
            scheduleRefresh(ctx);
        }

        @Override public void onDeleted(Context ctx, int[] ids) {
            unbindInstances(ctx, ids);
        }

        @Override public void onAppWidgetOptionsChanged(Context ctx,
                AppWidgetManager mgr, int id, Bundle newOptions) {
            updateInstance(ctx, mgr, id);
        }

        @Override public void onReceive(Context ctx, Intent intent) {
            super.onReceive(ctx, intent);
            if (ACTION_TAP.equals(intent.getAction())) {
                handleTap(ctx, intent);
            } else if (ACTION_REFRESH.equals(intent.getAction())) {
                refreshAll(ctx);
            }
        }
    }

    /** 1x1 entry in the launcher picker (same rendering, resizable). */
    public static class CustomWidgetSmall extends CustomWidget {}
    /** 4x2 entry in the launcher picker (same rendering, resizable). */
    public static class CustomWidgetLarge extends CustomWidget {}

    static void handleTap(Context ctx, Intent intent) {
        int appWidgetId = intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID);
        String defId = intent.getStringExtra("v12_def_id");
        String itemId = intent.getStringExtra("v12_item_id");
        JSONObject def = defId == null ? null : byIdOrName(ctx, defId);
        if (def == null && appWidgetId
                != AppWidgetManager.INVALID_APPWIDGET_ID)
            def = definitionFor(ctx, appWidgetId);
        JSONObject item = null;
        if (def != null && itemId != null) {
            JSONArray rs = rows(def);
            outer:
            for (int r = 0; r < rs.length(); r++) {
                JSONObject row = rs.optJSONObject(r);
                if (row == null) continue;
                JSONArray its = rowItems(row);
                for (int i = 0; i < its.length(); i++) {
                    JSONObject it = its.optJSONObject(i);
                    if (it != null && itemId.equals(it.optString("id"))) {
                        item = it;
                        break outer;
                    }
                }
            }
        }
        if (item == null) { refreshAll(ctx); return; }
        String spec = item.optString("tapAction", "none");
        String type = item.optString("type", "text");
        String var = item.optString("variable", "");
        // Toggle items flip their variable even with a plain event spec.
        if ("toggle".equals(type) && !var.isEmpty()
                && (spec.startsWith("event:") || "none".equals(spec))) {
            boolean cur = V12Scenes.truthy(Vars.getPath(ctx, var));
            Vars.setPath(ctx, var, cur ? "false" : "true");
        }
        if ("refresh".equals(spec)) {
            refreshAll(ctx);
            return;
        }
        Map<String, String> vars = new HashMap<>();
        vars.put("widget_id", String.valueOf(appWidgetId));
        vars.put("widget_definition",
                def == null ? "" : def.optString("name"));
        vars.put("widget_item", item.optString("text"));
        vars.put("widget_value",
                var.isEmpty() ? "" : Vars.getPath(ctx, var));
        if (spec.startsWith("event:") || "none".equals(spec)) {
            String label = spec.startsWith("event:")
                    && spec.length() > 6 ? spec.substring(6)
                    : itemText(ctx, item);
            Engine.fireText(ctx, "widget_tapped", label, vars);
            Engine.fireText(ctx, "widget_pressed", label, vars);
        } else {
            // Reuse the scene action grammar (macro:/setvar:/scene:/...).
            V12Scenes.runAction(ctx, null, item, spec,
                    vars.get("widget_value"));
            Engine.fireText(ctx, "widget_tapped",
                    itemText(ctx, item), vars);
        }
        refreshAll(ctx);
    }

    public static void updateInstance(Context ctx, AppWidgetManager mgr,
                                      int appWidgetId) {
        try {
            mgr.updateAppWidget(appWidgetId, buildViews(ctx, appWidgetId));
        } catch (Exception ignored) {}
    }

    public static void refreshAll(Context ctx) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            for (Class<?> cls : providerClasses()) {
                int[] ids = mgr.getAppWidgetIds(
                        new ComponentName(ctx, cls));
                for (int id : ids) updateInstance(ctx, mgr, id);
            }
        } catch (Exception ignored) {}
    }

    /** Refresh only instances bound to one definition (empty = all). */
    public static void refreshDefinition(Context ctx, String definitionId) {
        if (definitionId == null || definitionId.isEmpty()) {
            refreshAll(ctx);
            return;
        }
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            for (Class<?> cls : providerClasses()) {
                int[] ids = mgr.getAppWidgetIds(
                        new ComponentName(ctx, cls));
                for (int id : ids)
                    if (definitionId.equals(
                            instanceDefinitionId(ctx, id)))
                        updateInstance(ctx, mgr, id);
            }
        } catch (Exception ignored) {}
    }

    /** Variable-change hook: refresh if any definition binds the name.
     *  Integrator: call from Vars.set/setPath wrappers or macro end. */
    public static void onVariableChanged(Context ctx, String name) {
        if (name == null || name.isEmpty()) return;
        String root = name.split("[.\\[]", 2)[0];
        for (JSONObject def : load(ctx)) {
            JSONArray rs = rows(def);
            for (int r = 0; r < rs.length(); r++) {
                JSONObject row = rs.optJSONObject(r);
                if (row == null) continue;
                JSONArray its = rowItems(row);
                for (int i = 0; i < its.length(); i++) {
                    JSONObject it = its.optJSONObject(i);
                    if (it == null) continue;
                    String var = it.optString("variable", "");
                    String text = it.optString("text", "");
                    if (root.equals(var.split("[.\\[]", 2)[0])
                            || text.contains("{" + root)
                            || text.contains("{v=" + root)
                            || text.contains("{lv=" + root)) {
                        refreshDefinition(ctx, def.optString("id"));
                        return;
                    }
                }
            }
        }
    }

    /** Periodic refresh alarm at the smallest enabled definition
     *  interval (min 5 minutes; Android may batch it). */
    public static void scheduleRefresh(Context ctx) {
        try {
            int best = 0;
            for (JSONObject def : load(ctx)) {
                int m = def.optInt("refreshMin", 30);
                if (m > 0 && (best == 0 || m < best)) best = m;
            }
            android.app.AlarmManager am = (android.app.AlarmManager)
                    ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent i = new Intent(ctx, RefreshReceiver.class);
            i.setAction(ACTION_REFRESH);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, 12012, i,
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | PendingIntent.FLAG_IMMUTABLE);
            am.cancel(pi);
            if (best <= 0) return;
            long interval = Math.max(5, best) * 60_000L;
            am.setInexactRepeating(android.app.AlarmManager.RTC,
                    System.currentTimeMillis() + interval, interval, pi);
        } catch (Exception ignored) {}
    }

    /** Boot / package-replace / periodic refresh entry point. */
    public static class RefreshReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context ctx, Intent intent) {
            refreshAll(ctx);
            scheduleRefresh(ctx);
        }
    }

    public static Intent designerIntent(Context ctx) {
        return new Intent(ctx, DesignerActivity.class);
    }

    public static Intent designerIntent(Context ctx, String definitionId) {
        Intent i = designerIntent(ctx);
        if (definitionId != null) i.putExtra("v12_def_id", definitionId);
        return i;
    }

    /** Ask the launcher to pin a custom widget (API 26+). */
    public static boolean requestPin(Context ctx) {
        if (Build.VERSION.SDK_INT < 26) return false;
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            if (!mgr.isRequestPinAppWidgetSupported()) return false;
            return mgr.requestPinAppWidget(
                    new ComponentName(ctx, CustomWidget.class), null, null);
        } catch (Exception e) {
            return false;
        }
    }

    // ==================================================================
    // Designer activity: definitions list + row/item editor + preview
    // ==================================================================

    public static class DesignerActivity extends Activity {
        private JSONObject editing;
        private SettingsExtras.Palette pal;

        @Override protected void attachBaseContext(Context base) {
            super.attachBaseContext(SettingsExtras.wrapLocale(base));
        }

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            pal = SettingsExtras.palette(this);
            String id = getIntent().getStringExtra("v12_def_id");
            if (id != null) {
                JSONObject d = byIdOrName(this, id);
                if (d != null) { editing = d; showEditor(); return; }
            }
            showList();
        }

        @Override public void onBackPressed() {
            if (editing != null) {
                editing = null;
                showList();
            } else super.onBackPressed();
        }

        private TextView label(String s, int sp, int color, boolean bold) {
            TextView tv = new TextView(this);
            tv.setText(s);
            tv.setTextSize(sp);
            tv.setTextColor(color);
            if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setIncludeFontPadding(true);
            tv.setPadding(0, dp(this, 3), 0, dp(this, 3));
            return tv;
        }

        private Button btn(String s, boolean primary,
                           View.OnClickListener click) {
            Button b = Ui.fixButton(new Button(this));
            b.setText(s);
            b.setAllCaps(false);
            b.setTextSize(13);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(this, 10));
            g.setColor(primary ? pal.accent : pal.card2);
            b.setBackground(g);
            b.setTextColor(primary ? pal.onAccent() : pal.text);
            b.setOnClickListener(click);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(dp(this, 3), dp(this, 3), dp(this, 3), dp(this, 3));
            b.setLayoutParams(lp);
            return b;
        }

        private LinearLayout scaffold(String title) {
            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setBackgroundColor(pal.bg);
            root.setPadding(dp(this, 12), dp(this, 10),
                    dp(this, 12), dp(this, 10));
            Ui.applyRtl(root);
            root.addView(label(title, 20, pal.text, true));
            ScrollView sv = new ScrollView(this);
            LinearLayout content = new LinearLayout(this);
            content.setOrientation(LinearLayout.VERTICAL);
            sv.addView(content);
            root.addView(sv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            setContentView(root);
            return content;
        }

        private int instanceCount(String defId) {
            int n = 0;
            try {
                AppWidgetManager mgr = AppWidgetManager.getInstance(this);
                for (Class<?> cls : providerClasses())
                    for (int id : mgr.getAppWidgetIds(
                            new ComponentName(this, cls)))
                        if (defId.equals(instanceDefinitionId(this, id)))
                            n++;
            } catch (Exception ignored) {}
            return n;
        }

        private void showList() {
            LinearLayout content = scaffold(t(this,
                    "Custom widgets", "ویجت‌های سفارشی"));
            content.addView(label(t(this,
                    "Design rows of text, buttons, icons and variable "
                            + "values; place the widget from the launcher "
                            + "or pin it, then pick a design per instance.",
                    "ردیف‌هایی از متن، دکمه، آیکن و مقدار متغیر طراحی "
                            + "کنید؛ ویجت را از لانچر بگذارید و برای هر "
                            + "نمونه یک طرح انتخاب کنید."),
                    13, pal.muted, false));
            for (JSONObject d : load(this)) {
                final JSONObject def = d;
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                GradientDrawable g = new GradientDrawable();
                g.setColor(pal.card);
                g.setCornerRadius(dp(this, 12));
                card.setBackground(g);
                card.setPadding(dp(this, 14), dp(this, 12),
                        dp(this, 14), dp(this, 12));
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                clp.setMargins(0, dp(this, 4), 0, dp(this, 4));
                card.setLayoutParams(clp);
                card.addView(label(def.optString("name"), 16,
                        pal.text, true));
                card.addView(label(rows(def).length() + " "
                        + t(this, "rows", "ردیف") + " · "
                        + instanceCount(def.optString("id")) + " "
                        + t(this, "placed", "قرارگرفته"),
                        12, pal.muted, false));
                card.addView(preview(def));
                Ui.ButtonBar row = new Ui.ButtonBar(this);
                row.addView(btn(t(this, "Edit", "ویرایش"), true,
                        v -> { editing = def; showEditor(); }));
                row.addView(btn(t(this, "Duplicate", "کپی"), false,
                        v -> duplicate(def)));
                row.addView(btn(t(this, "Refresh", "تازه‌سازی"), false,
                        v -> {
                            refreshDefinition(this, def.optString("id"));
                            Toast.makeText(this, t(this, "Refreshed",
                                    "تازه شد"), Toast.LENGTH_SHORT).show();
                        }));
                row.addView(btn(t(this, "Delete", "حذف"), false,
                        v -> confirmDelete(def)));
                card.addView(row);
                content.addView(card);
            }
            Ui.ButtonBar row = new Ui.ButtonBar(this);
            row.addView(btn("+ " + t(this, "New design", "طرح جدید"), true,
                    v -> {
                        editing = starterDefinition(this);
                        showEditor();
                    }));
            row.addView(btn(t(this, "Pin widget", "سنجاق‌کردن ویجت"),
                    false, v -> Toast.makeText(this,
                            requestPin(this)
                                    ? t(this, "Follow the launcher prompt",
                                            "راهنمای لانچر را دنبال کنید")
                                    : t(this, "Pinning not supported here; "
                                            + "add it from the launcher "
                                            + "widget picker",
                                            "سنجاق‌کردن پشتیبانی نمی‌شود؛ "
                                            + "از انتخابگر ویجت لانچر "
                                            + "اضافه کنید"),
                            Toast.LENGTH_LONG).show()));
            row.addView(btn(t(this, "Refresh all", "تازه‌سازی همه"), false,
                    v -> refreshAll(this)));
            content.addView(row);
        }

        /** In-app preview with real views (mirrors the RemoteViews). */
        private View preview(JSONObject def) {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable g = new GradientDrawable();
            g.setColor(V12Scenes.parseColor(def.opt("bgColor"),
                    0xFF182028));
            g.setCornerRadius(dp(this, 12));
            box.setBackground(g);
            int pad = dp(this, def.optInt("paddingDp", 8));
            box.setPadding(pad, pad, pad, pad);
            JSONArray rs = rows(def);
            for (int r = 0; r < rs.length(); r++) {
                JSONObject row = rs.optJSONObject(r);
                if (row == null) continue;
                LinearLayout line = new LinearLayout(this);
                line.setOrientation(LinearLayout.HORIZONTAL);
                line.setGravity(Gravity.CENTER_VERTICAL);
                JSONArray its = rowItems(row);
                for (int i = 0; i < its.length(); i++) {
                    JSONObject it = its.optJSONObject(i);
                    if (it == null) continue;
                    line.addView(previewItem(def, it),
                            new LinearLayout.LayoutParams(0,
                                    ViewGroup.LayoutParams.WRAP_CONTENT,
                                    Math.max(1, it.optInt("weight", 1))));
                }
                box.addView(line);
            }
            return box;
        }

        private View previewItem(JSONObject def, JSONObject it) {
            String type = it.optString("type", "text");
            int fg = V12Scenes.parseColor(it.opt("textColor"), 0);
            if (fg == 0) fg = V12Scenes.parseColor(
                    def.opt("fgColor"), 0xFFEDF2F4);
            if ("icon".equals(type)) {
                ImageView iv = new ImageView(this);
                int res = resId(this, "drawable",
                        it.optString("icon", "ic_launcher"));
                iv.setImageResource(res != 0 ? res
                        : android.R.drawable.ic_dialog_info);
                iv.setLayoutParams(new ViewGroup.LayoutParams(
                        dp(this, 40), dp(this, 40)));
                return iv;
            }
            if ("progress".equals(type)) {
                ProgressBar pb = new ProgressBar(this, null,
                        android.R.attr.progressBarStyleHorizontal);
                String var = it.optString("variable", "");
                double min = it.optDouble("min", 0);
                double max = it.optDouble("max", 100);
                double cur = var.isEmpty() ? min : V12Scenes.parseDouble(
                        Vars.getPath(this, var), min);
                pb.setMax(1000);
                pb.setProgress(max <= min ? 0 : (int) Math.round(
                        1000 * (cur - min) / (max - min)));
                return pb;
            }
            TextView tv = new TextView(this);
            tv.setText("divider".equals(type) || "spacer".equals(type)
                    ? " " : itemText(this, it));
            tv.setTextSize(it.optInt("fontSize", 14));
            if (it.optBoolean("bold"))
                tv.setTypeface(Typeface.DEFAULT_BOLD);
            int bg = V12Scenes.parseColor(it.opt("bgColor"), 0);
            if ("button".equals(type)) {
                GradientDrawable g = new GradientDrawable();
                g.setColor(bg != 0 ? bg : pal.accent);
                g.setCornerRadius(dp(this, 10));
                tv.setBackground(g);
                tv.setTextColor(bg != 0 ? fg : pal.onAccent());
                tv.setPadding(dp(this, 10), dp(this, 8),
                        dp(this, 10), dp(this, 8));
            } else {
                tv.setTextColor(fg);
                if (bg != 0) tv.setBackgroundColor(bg);
                if ("divider".equals(type)) tv.setBackgroundColor(fg);
            }
            String align = it.optString("align", "center");
            tv.setGravity("start".equals(align) ? Gravity.START
                    : "end".equals(align) ? Gravity.END : Gravity.CENTER);
            return tv;
        }

        private void duplicate(JSONObject def) {
            try {
                JSONObject copy = new JSONObject(def.toString());
                copy.put("id", UUID.randomUUID().toString());
                copy.put("name", def.optString("name") + " copy");
                saveDefinition(this, copy);
                showList();
            } catch (Exception ignored) {}
        }

        private void confirmDelete(JSONObject def) {
            new AlertDialog.Builder(this)
                    .setTitle(t(this, "Delete design?", "طرح حذف شود؟"))
                    .setMessage(def.optString("name"))
                    .setPositiveButton(t(this, "Delete", "حذف"), (d, w) -> {
                        deleteDefinition(this, def.optString("id"));
                        refreshAll(this);
                        showList();
                    })
                    .setNegativeButton(t(this, "Cancel", "لغو"), null)
                    .show();
        }

        // ---- row/item editor ----

        private void showEditor() {
            LinearLayout content = scaffold(t(this, "Edit widget",
                    "ویرایش ویجت") + " · " + editing.optString("name"));
            content.addView(preview(editing));
            Ui.ButtonBar tools = new Ui.ButtonBar(this);
            android.widget.HorizontalScrollView hsv =
                    new android.widget.HorizontalScrollView(this);
            hsv.addView(tools);
            content.addView(hsv);
            tools.addView(btn("+ " + t(this, "Add row", "افزودن ردیف"),
                    true, v -> {
                        JSONObject row = newRow();
                        rowItems(row).put(newItem("text"));
                        rows(editing).put(row);
                        showEditor();
                    }));
            tools.addView(btn(t(this, "Widget settings", "تنظیمات ویجت"),
                    false, v -> settingsDialog()));
            tools.addView(btn(t(this, "Save", "ذخیره"), true, v -> {
                saveDefinition(this, editing);
                refreshDefinition(this, editing.optString("id"));
                scheduleRefresh(this);
                Toast.makeText(this, t(this, "Widget saved",
                        "ویجت ذخیره شد"), Toast.LENGTH_SHORT).show();
                editing = null;
                showList();
            }));
            tools.addView(btn(t(this, "Back", "بازگشت"), false,
                    v -> onBackPressed()));

            JSONArray rs = rows(editing);
            for (int r = 0; r < rs.length(); r++) {
                JSONObject row = rs.optJSONObject(r);
                if (row == null) continue;
                final int rowIdx = r;
                content.addView(label(t(this, "Row", "ردیف") + " " + (r + 1),
                        14, pal.accent, true));
                JSONArray its = rowItems(row);
                for (int i = 0; i < its.length(); i++) {
                    JSONObject it = its.optJSONObject(i);
                    if (it == null) continue;
                    final int itemIdx = i;
                    final JSONObject item = it;
                    LinearLayout line = new LinearLayout(this);
                    line.setOrientation(LinearLayout.HORIZONTAL);
                    line.setGravity(Gravity.CENTER_VERTICAL);
                    TextView desc = label(typeLabel(it.optString("type"))
                            + " · " + itemText(this, it)
                            + (it.optString("variable", "").isEmpty() ? ""
                                    : " · {" + it.optString("variable")
                                            + "}")
                            + " · " + it.optString("tapAction", "none"),
                            13, pal.text, false);
                    line.addView(desc, new LinearLayout.LayoutParams(0,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    line.addView(btn("↑", false,
                            v -> moveItem(rowIdx, itemIdx, -1)));
                    line.addView(btn("↓", false,
                            v -> moveItem(rowIdx, itemIdx, 1)));
                    line.addView(btn(t(this, "Edit", "ویرایش"), false,
                            v -> itemPropsDialog(item)));
                    line.addView(btn("✕", false,
                            v -> deleteItem(rowIdx, itemIdx)));
                    content.addView(line);
                }
                Ui.ButtonBar rowTools = new Ui.ButtonBar(this);
                rowTools.addView(btn("+ " + t(this, "Add item",
                        "افزودن آیتم"), false, v -> addItemDialog(rowIdx)));
                rowTools.addView(btn("↑ " + t(this, "Row", "ردیف"), false,
                        v -> moveRow(rowIdx, -1)));
                rowTools.addView(btn("↓ " + t(this, "Row", "ردیف"), false,
                        v -> moveRow(rowIdx, 1)));
                rowTools.addView(btn(t(this, "Delete row", "حذف ردیف"),
                        false, v -> {
                            JSONArray next = new JSONArray();
                            JSONArray all = rows(editing);
                            for (int j = 0; j < all.length(); j++)
                                if (j != rowIdx) next.put(all.opt(j));
                            try { editing.put("rows", next); }
                            catch (Exception ignored) {}
                            showEditor();
                        }));
                content.addView(rowTools);
            }
        }

        private String typeLabel(String type) {
            switch (type) {
                case "text": return t(this, "Text", "متن");
                case "button": return t(this, "Button", "دکمه");
                case "icon": return t(this, "Icon", "آیکن");
                case "variable": return t(this, "Variable value",
                        "مقدار متغیر");
                case "toggle": return t(this, "Toggle", "کلید");
                case "progress": return t(this, "Progress", "پیشرفت");
                case "divider": return t(this, "Divider", "جداکننده");
                case "spacer": return t(this, "Spacer", "فاصله");
                default: return type;
            }
        }

        private void addItemDialog(final int rowIdx) {
            String[] labels = new String[ITEM_TYPES.length];
            for (int i = 0; i < ITEM_TYPES.length; i++)
                labels[i] = typeLabel(ITEM_TYPES[i]);
            new AlertDialog.Builder(this)
                    .setTitle(t(this, "Add item", "افزودن آیتم"))
                    .setItems(labels, (d, which) -> {
                        JSONObject row = rows(editing).optJSONObject(rowIdx);
                        if (row != null)
                            rowItems(row).put(newItem(ITEM_TYPES[which]));
                        showEditor();
                    })
                    .show();
        }

        private void moveItem(int rowIdx, int itemIdx, int delta) {
            JSONObject row = rows(editing).optJSONObject(rowIdx);
            if (row == null) return;
            JSONArray its = rowItems(row);
            int target = itemIdx + delta;
            if (target < 0 || target >= its.length()) return;
            try {
                Object a = its.opt(itemIdx);
                its.put(itemIdx, its.opt(target));
                its.put(target, a);
            } catch (Exception ignored) {}
            showEditor();
        }

        private void moveRow(int rowIdx, int delta) {
            JSONArray rs = rows(editing);
            int target = rowIdx + delta;
            if (target < 0 || target >= rs.length()) return;
            try {
                Object a = rs.opt(rowIdx);
                rs.put(rowIdx, rs.opt(target));
                rs.put(target, a);
            } catch (Exception ignored) {}
            showEditor();
        }

        private void deleteItem(int rowIdx, int itemIdx) {
            JSONObject row = rows(editing).optJSONObject(rowIdx);
            if (row == null) return;
            JSONArray its = rowItems(row);
            JSONArray next = new JSONArray();
            for (int i = 0; i < its.length(); i++)
                if (i != itemIdx) next.put(its.opt(i));
            try { row.put("items", next); } catch (Exception ignored) {}
            showEditor();
        }

        private EditText formField(LinearLayout box, String label,
                                   String value, boolean numeric) {
            box.addView(label(label, 12, pal.muted, false));
            EditText e = new EditText(this);
            e.setText(value == null ? "" : value);
            e.setTextColor(pal.text);
            e.setTextSize(14);
            if (numeric)
                e.setInputType(InputType.TYPE_CLASS_NUMBER
                        | InputType.TYPE_NUMBER_FLAG_SIGNED
                        | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            GradientDrawable g = new GradientDrawable();
            g.setColor(pal.card);
            g.setCornerRadius(dp(this, 8));
            e.setBackground(g);
            e.setPadding(dp(this, 10), dp(this, 8),
                    dp(this, 10), dp(this, 8));
            box.addView(e);
            return e;
        }

        private LinearLayout formBox() {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(this, 16), dp(this, 8),
                    dp(this, 16), dp(this, 8));
            return box;
        }

        private void itemPropsDialog(final JSONObject it) {
            LinearLayout box = formBox();
            box.addView(label(typeLabel(it.optString("type")), 14,
                    pal.text, true));
            final EditText text = formField(box,
                    t(this, "Text (magic text ok)", "متن (متن جادویی)"),
                    it.optString("text"), false);
            final EditText icon = formField(box,
                    t(this, "Icon drawable name", "نام آیکن"),
                    it.optString("icon"), false);
            final EditText variable = formField(box,
                    t(this, "Bound variable", "متغیر متصل"),
                    it.optString("variable"), false);
            final EditText tap = formField(box,
                    t(this, "Tap action (macro:name, togglevar:v, "
                            + "scene:id, event:label, refresh, ...)",
                            "اکشن لمس"),
                    it.optString("tapAction", "none"), false);
            box.addView(label(t(this, "Tap runs macro:",
                    "لمس، ماکرو اجرا کند:"), 12, pal.muted, false));
            for (Macro m : Store.load(this)) {
                if ("block".equals(m.kind)) continue;
                final Macro macro = m;
                box.addView(btn(m.name, false,
                        v -> tap.setText("macro:" + macro.id)));
            }
            int tc = V12Scenes.parseColor(it.opt("textColor"), 0);
            int bc = V12Scenes.parseColor(it.opt("bgColor"), 0);
            final EditText textColor = formField(box,
                    t(this, "Text colour #AARRGGBB (empty = inherit)",
                            "رنگ متن (خالی = پیش‌فرض)"),
                    tc == 0 ? "" : V12Scenes.colorHex(tc), false);
            final EditText bgColor = formField(box,
                    t(this, "Background #AARRGGBB (empty = default)",
                            "پس‌زمینه (خالی = پیش‌فرض)"),
                    bc == 0 ? "" : V12Scenes.colorHex(bc), false);
            final EditText fontSize = formField(box,
                    t(this, "Font size (sp)", "اندازه قلم"),
                    String.valueOf(it.optInt("fontSize", 14)), true);
            final CheckBox bold = new CheckBox(this);
            bold.setText(t(this, "Bold", "درشت"));
            bold.setTextColor(pal.text);
            bold.setChecked(it.optBoolean("bold"));
            box.addView(bold);
            box.addView(label(t(this, "Alignment", "تراز"), 12,
                    pal.muted, false));
            final Spinner align = new Spinner(this);
            String[] aligns = {"start", "center", "end"};
            align.setAdapter(new ArrayAdapter<>(this,
                    android.R.layout.simple_spinner_item, aligns));
            for (int i = 0; i < aligns.length; i++)
                if (aligns[i].equals(it.optString("align", "center")))
                    align.setSelection(i);
            box.addView(align);
            final EditText weight = formField(box,
                    t(this, "Weight in row", "وزن در ردیف"),
                    String.valueOf(it.optInt("weight", 1)), true);
            final EditText min = formField(box, "min (progress)",
                    V12Scenes.trimNum(it.optDouble("min", 0)), true);
            final EditText max = formField(box, "max (progress)",
                    V12Scenes.trimNum(it.optDouble("max", 100)), true);
            ScrollView sv = new ScrollView(this);
            sv.addView(box);
            new AlertDialog.Builder(this)
                    .setTitle(t(this, "Item properties", "ویژگی‌های آیتم"))
                    .setView(sv)
                    .setPositiveButton(t(this, "Apply", "اعمال"), (d, w) -> {
                        try {
                            it.put("text", text.getText().toString());
                            it.put("icon", icon.getText().toString().trim());
                            it.put("variable",
                                    variable.getText().toString().trim());
                            it.put("tapAction", tap.getText().toString()
                                    .trim().isEmpty() ? "none"
                                    : tap.getText().toString().trim());
                            it.put("textColor", V12Scenes.parseColor(
                                    textColor.getText().toString(), 0));
                            it.put("bgColor", V12Scenes.parseColor(
                                    bgColor.getText().toString(), 0));
                            it.put("fontSize", Math.max(8,
                                    (int) V12Scenes.parseDouble(
                                            fontSize.getText().toString(),
                                            14)));
                            it.put("bold", bold.isChecked());
                            it.put("align",
                                    String.valueOf(align.getSelectedItem()));
                            it.put("weight", Math.max(1,
                                    (int) V12Scenes.parseDouble(
                                            weight.getText().toString(), 1)));
                            it.put("min", V12Scenes.parseDouble(
                                    min.getText().toString(), 0));
                            it.put("max", V12Scenes.parseDouble(
                                    max.getText().toString(), 100));
                        } catch (Exception ignored) {}
                        showEditor();
                    })
                    .setNegativeButton(t(this, "Cancel", "لغو"), null)
                    .show();
        }

        private void settingsDialog() {
            LinearLayout box = formBox();
            final EditText name = formField(box,
                    t(this, "Name", "نام"), editing.optString("name"), false);
            final EditText bg = formField(box,
                    t(this, "Background #AARRGGBB", "پس‌زمینه"),
                    V12Scenes.colorHex(V12Scenes.parseColor(
                            editing.opt("bgColor"), 0xFF182028)), false);
            final EditText fg = formField(box,
                    t(this, "Foreground #AARRGGBB", "پیش‌زمینه"),
                    V12Scenes.colorHex(V12Scenes.parseColor(
                            editing.opt("fgColor"), 0xFFEDF2F4)), false);
            final EditText padding = formField(box,
                    t(this, "Padding (dp)", "حاشیه داخلی"),
                    String.valueOf(editing.optInt("paddingDp", 8)), true);
            final EditText refresh = formField(box,
                    t(this, "Periodic refresh minutes (0 = off)",
                            "تازه‌سازی دوره‌ای (دقیقه، ۰ = خاموش)"),
                    String.valueOf(editing.optInt("refreshMin", 30)), true);
            ScrollView sv = new ScrollView(this);
            sv.addView(box);
            new AlertDialog.Builder(this)
                    .setTitle(t(this, "Widget settings", "تنظیمات ویجت"))
                    .setView(sv)
                    .setPositiveButton(t(this, "Apply", "اعمال"), (d, w) -> {
                        try {
                            editing.put("name", name.getText().toString()
                                    .trim().isEmpty() ? "Widget"
                                    : name.getText().toString().trim());
                            editing.put("bgColor", V12Scenes.parseColor(
                                    bg.getText().toString(), 0xFF182028));
                            editing.put("fgColor", V12Scenes.parseColor(
                                    fg.getText().toString(), 0xFFEDF2F4));
                            editing.put("paddingDp", Math.max(0,
                                    (int) V12Scenes.parseDouble(
                                            padding.getText().toString(), 8)));
                            editing.put("refreshMin", Math.max(0,
                                    (int) V12Scenes.parseDouble(
                                            refresh.getText().toString(),
                                            30)));
                        } catch (Exception ignored) {}
                        showEditor();
                    })
                    .setNegativeButton(t(this, "Cancel", "لغو"), null)
                    .show();
        }
    }

    // ==================================================================
    // Configure activity: pick a design for one placed instance
    // ==================================================================

    public static class ConfigureActivity extends Activity {
        private int appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
        private SettingsExtras.Palette pal;

        @Override protected void attachBaseContext(Context base) {
            super.attachBaseContext(SettingsExtras.wrapLocale(base));
        }

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            setResult(RESULT_CANCELED);
            pal = SettingsExtras.palette(this);
            appWidgetId = getIntent().getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID);
            if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
                finish();
                return;
            }
            show();
        }

        private void show() {
            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setBackgroundColor(pal.bg);
            root.setPadding(dp(this, 16), dp(this, 14),
                    dp(this, 16), dp(this, 14));
            TextView title = new TextView(this);
            title.setText(t(this, "Choose widget design",
                    "طرح ویجت را انتخاب کنید"));
            title.setTextSize(19);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setTextColor(pal.text);
            root.addView(title);
            TextView sub = new TextView(this);
            sub.setText(t(this,
                    "Each placed widget keeps its own design; you can "
                            + "change it later from the designer.",
                    "هر ویجت طرح خودش را نگه می‌دارد؛ بعداً از طراح "
                            + "قابل تغییر است."));
            sub.setTextSize(13);
            sub.setTextColor(pal.muted);
            root.addView(sub);

            final EditText titleOverride = new EditText(this);
            titleOverride.setHint(t(this,
                    "Optional title override (magic text ok)",
                    "عنوان اختیاری (متن جادویی)"));
            titleOverride.setText(instanceTitle(this, appWidgetId));
            titleOverride.setTextColor(pal.text);
            root.addView(titleOverride);

            ScrollView sv = new ScrollView(this);
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            sv.addView(list);
            root.addView(sv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            List<JSONObject> defs = load(this);
            if (defs.isEmpty()) {
                JSONObject starter = starterDefinition(this);
                saveDefinition(this, starter);
                defs = load(this);
            }
            String current = instanceDefinitionId(this, appWidgetId);
            for (JSONObject d : defs) {
                final JSONObject def = d;
                Button b = Ui.fixButton(new Button(this));
                b.setAllCaps(false);
                b.setText((def.optString("id").equals(current) ? "● " : "")
                        + def.optString("name") + " · "
                        + rows(def).length() + " "
                        + t(this, "rows", "ردیف"));
                GradientDrawable g = new GradientDrawable();
                g.setCornerRadius(dp(this, 10));
                g.setColor(pal.card);
                b.setBackground(g);
                b.setTextColor(pal.text);
                b.setOnClickListener(v -> choose(def,
                        titleOverride.getText().toString().trim()));
                list.addView(b);
            }
            Button design = Ui.fixButton(new Button(this));
            design.setAllCaps(false);
            design.setText(t(this, "Open designer", "باز کردن طراح"));
            design.setOnClickListener(v ->
                    startActivity(designerIntent(this)));
            root.addView(design);
            setContentView(root);
        }

        private void choose(JSONObject def, String title) {
            bindInstance(this, appWidgetId, def.optString("id"), title);
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            updateInstance(this, mgr, appWidgetId);
            scheduleRefresh(this);
            Intent result = new Intent();
            result.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
            setResult(RESULT_OK, result);
            finish();
        }
    }
}
