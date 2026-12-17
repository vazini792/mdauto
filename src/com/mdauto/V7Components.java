package com.mdauto;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * MDAuto v7 satellite components (module C). Original MDAuto code.
 *
 * <p>Everything here is inert until the integrator adds the manifest
 * snippets + res/xml + res/layout files listed in
 * V7-COMPONENTS-NOTES.md (new files only; shared files untouched).
 *
 * <ul>
 *   <li>8 per-macro quick-settings tile slots (Tile1..Tile8) plus an
 *       automation on/off tile. Each slot binds to a macro by name/id
 *       (prefs), shows the macro name as its label, and fires the
 *       existing {@code tile_tapped} trigger (with tile_slot var) or
 *       runs the bound macro directly. Extends the single v3 tile in
 *       Extras; the scan counted 16 macro tiles + 1 on/off in the
 *       reference app — 8 slots here, the subclass pattern extends
 *       mechanically to 16.</li>
 *   <li>Three widget types: button (one macro), toggle (macro +
 *       on/off state), list (scrollable macro list via
 *       RemoteViewsService). Per-widget macro binding + a configure
 *       activity. Extends the single v3 widget in Extras.</li>
 *   <li>App-shortcuts helper: dynamic shortcuts per favourite macro,
 *       pinned shortcuts, and add-tile requests (API 33+).</li>
 *   <li>Share-target and process-text activities with a macro picker
 *       (the v5 versions fire a trigger only; these also let the user
 *       pick a macro to run, and process-text can return transformed
 *       text produced synchronously by the chosen macro).</li>
 * </ul>
 *
 * Layout/id resources are resolved by name (getIdentifier) so this
 * file compiles before the integrator adds the new res files; the
 * exact resource names are in V7-COMPONENTS-NOTES.md.
 */
public final class V7Components {
    private V7Components() {}

    private static final String PREFS = "v7components";
    public static final int TILE_SLOTS = 8;

    static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static int resId(Context ctx, String type, String name) {
        return ctx.getResources().getIdentifier(name, type,
                ctx.getPackageName());
    }

    // ==================================================================
    // Shared helpers
    // ==================================================================

    /** Enabled, non-block macros, favourites (category "Favourite" or
     *  name prefix ★) first, then alphabetical. Used by widgets,
     *  shortcuts and pickers. */
    public static List<Macro> runnableMacros(Context ctx) {
        List<Macro> out = new ArrayList<>();
        for (Macro m : Store.load(ctx))
            if (m.enabled && !"block".equals(m.kind)) out.add(m);
        Collections.sort(out, (a, b) -> {
            boolean fa = isFavourite(a), fb = isFavourite(b);
            if (fa != fb) return fa ? -1 : 1;
            return a.name.compareToIgnoreCase(b.name);
        });
        return out;
    }

    static boolean isFavourite(Macro m) {
        return m.category != null
                && (m.category.equalsIgnoreCase("Favourite")
                    || m.category.equalsIgnoreCase("Favorites")
                    || m.category.equalsIgnoreCase("علاقه‌مندی‌ها"));
    }

    /** Run a macro by name/id with trigger context vars. Returns the
     *  macro name, or null when not found. */
    public static String runMacroByRef(Context ctx, String ref,
                                       String source,
                                       Map<String, String> extraVars) {
        Macro target = ref == null ? null : Store.byNameOrId(ctx, ref);
        if (target == null) return null;
        Map<String, String> vars = new HashMap<>();
        if (extraVars != null) vars.putAll(extraVars);
        vars.put("trigger_source", source);
        if (!vars.containsKey("trigger_type"))
            vars.put("trigger_type", source);
        Engine.fireMacro(ctx, target, vars);
        return target.name;
    }

    // ==================================================================
    // 1. Per-macro quick-settings tiles (8 slots + on/off)
    // ==================================================================

    /** Bind tile slot 1..8 to a macro (name or id); empty unbinds. */
    public static void setTileMacro(Context ctx, int slot, String nameOrId) {
        if (slot < 1 || slot > TILE_SLOTS) return;
        prefs(ctx).edit().putString("tile_macro_" + slot,
                nameOrId == null ? "" : nameOrId).apply();
        requestTileRefresh(ctx, slot);
    }

    public static String tileMacro(Context ctx, int slot) {
        return prefs(ctx).getString("tile_macro_" + slot, "");
    }

    /** Optional custom label/state per slot ("on"/"off"/"unavailable"). */
    public static void setTileLabelState(Context ctx, int slot,
                                         String label, String state) {
        SharedPreferences.Editor e = prefs(ctx).edit();
        if (label != null) e.putString("tile_label_" + slot, label);
        if (state != null) e.putString("tile_state_" + slot, state);
        e.apply();
        requestTileRefresh(ctx, slot);
    }

    @SuppressWarnings("unchecked")
    private static Class<? extends TileService> tileClass(int slot) {
        switch (slot) {
            case 1: return Tile1.class;
            case 2: return Tile2.class;
            case 3: return Tile3.class;
            case 4: return Tile4.class;
            case 5: return Tile5.class;
            case 6: return Tile6.class;
            case 7: return Tile7.class;
            case 8: return Tile8.class;
            default: return Tile1.class;
        }
    }

    public static void requestTileRefresh(Context ctx, int slot) {
        try {
            TileService.requestListeningState(ctx,
                    new ComponentName(ctx, tileClass(slot)));
        } catch (Exception ignored) {}
    }

    public static void refreshAllTiles(Context ctx) {
        for (int i = 1; i <= TILE_SLOTS; i++) requestTileRefresh(ctx, i);
        try {
            TileService.requestListeningState(ctx,
                    new ComponentName(ctx, AutomationTile.class));
        } catch (Exception ignored) {}
    }

    /**
     * Ask the system to add a tile to the QS panel (API 33+). Returns
     * false on older Android, where the user adds tiles manually from
     * the QS edit screen. Result arrives asynchronously; the optional
     * callback is best-effort via reflection-free executor overload.
     */
    public static boolean requestAddTile(Context ctx, int slot) {
        if (Build.VERSION.SDK_INT < 33) return false;
        try {
            android.app.StatusBarManager sbm = (android.app.StatusBarManager)
                    ctx.getSystemService(Context.STATUS_BAR_SERVICE);
            if (sbm == null) return false;
            String bound = tileMacro(ctx, slot);
            CharSequence label = bound == null || bound.trim().isEmpty()
                    ? "MDAuto macro " + slot : bound;
            int iconRes = resId(ctx, "drawable", "ic_tile");
            Icon icon = iconRes != 0
                    ? Icon.createWithResource(ctx, iconRes)
                    : Icon.createWithResource(ctx,
                            android.R.drawable.ic_dialog_info);
            sbm.requestAddTileService(
                    new ComponentName(ctx, tileClass(slot)), label, icon,
                    r -> r.run(), result -> { /* 0=added,1=already,2=error */ });
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Base for the 8 slot tiles. Subclasses only supply the slot. */
    public static abstract class MacroTileBase extends TileService {
        protected abstract int slot();

        @Override public void onStartListening() {
            super.onStartListening();
            updateTileUi();
        }

        @Override public void onTileAdded() {
            super.onTileAdded();
            updateTileUi();
        }

        private void updateTileUi() {
            Tile tile = getQsTile();
            if (tile == null) return;
            int slot = slot();
            String bound = tileMacro(this, slot);
            String label = prefs(this).getString("tile_label_" + slot, "");
            if (label == null || label.trim().isEmpty())
                label = bound == null || bound.trim().isEmpty()
                        ? "MDAuto macro " + slot : bound;
            tile.setLabel(label);
            if (Build.VERSION.SDK_INT >= 29) {
                tile.setSubtitle(bound == null || bound.trim().isEmpty()
                        ? "Not configured" : "MDAuto");
            }
            String state = prefs(this).getString("tile_state_" + slot, "");
            tile.setState(stateToTile(state,
                    bound != null && !bound.trim().isEmpty()));
            tile.updateTile();
        }

        static int stateToTile(String state, boolean bound) {
            if (state == null) state = "";
            switch (state.trim().toLowerCase(Locale.US)) {
                case "on": case "active": return Tile.STATE_ACTIVE;
                case "unavailable": return Tile.STATE_UNAVAILABLE;
                case "off": case "inactive": return Tile.STATE_INACTIVE;
                default: return bound ? Tile.STATE_INACTIVE
                        : Tile.STATE_UNAVAILABLE;
            }
        }

        @Override public void onClick() {
            super.onClick();
            int slot = slot();
            Map<String, String> vars = new HashMap<>();
            vars.put("tile_slot", String.valueOf(slot));
            vars.put("trigger_type", "tile_tapped");
            String bound = tileMacro(this, slot);
            String ran = null;
            if (bound != null && !bound.trim().isEmpty()) {
                ran = runMacroByRef(this, bound, "tile", vars);
            }
            if (ran == null) {
                // Fall back to tile_tapped-trigger macros (v3 behaviour),
                // matching triggerParam "slot" or empty.
                vars.put("trigger_source", "tile");
                Engine.fireText(this, "tile_tapped",
                        "tile" + slot, vars);
                ran = "tile_tapped";
            }
            Tile tile = getQsTile();
            if (tile != null) {
                tile.setState(Tile.STATE_ACTIVE);
                tile.updateTile();
            }
            Toast.makeText(this, "MDAuto: " + ran, Toast.LENGTH_SHORT).show();
        }

        /** Long-press is delivered by the system as
         *  ACTION_QS_TILE_PREFERENCES to an activity (see notes);
         *  kept as a helper for that activity / in-app use. */
        public void openTileSettings() {
            Intent i = new Intent(this, MainActivity.class);
            i.putExtra("open", "tiles");
            i.putExtra("tile_slot", slot());
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            collapseAndStart(i);
        }

        void collapseAndStart(Intent i) {
            try {
                if (Build.VERSION.SDK_INT >= 34) {
                    PendingIntent pi = PendingIntent.getActivity(this, 0, i,
                            PendingIntent.FLAG_UPDATE_CURRENT
                                    | PendingIntent.FLAG_IMMUTABLE);
                    startActivityAndCollapse(pi);
                } else {
                    startActivityAndCollapse(i);
                }
            } catch (Exception e) {
                try { startActivity(i); } catch (Exception ignored) {}
            }
        }
    }

    public static class Tile1 extends MacroTileBase {
        @Override protected int slot() { return 1; } }
    public static class Tile2 extends MacroTileBase {
        @Override protected int slot() { return 2; } }
    public static class Tile3 extends MacroTileBase {
        @Override protected int slot() { return 3; } }
    public static class Tile4 extends MacroTileBase {
        @Override protected int slot() { return 4; } }
    public static class Tile5 extends MacroTileBase {
        @Override protected int slot() { return 5; } }
    public static class Tile6 extends MacroTileBase {
        @Override protected int slot() { return 6; } }
    public static class Tile7 extends MacroTileBase {
        @Override protected int slot() { return 7; } }
    public static class Tile8 extends MacroTileBase {
        @Override protected int slot() { return 8; } }

    /** Automation master on/off tile. Reads/writes the same "v5"
     *  prefs flag V5.automationEnabled() checks ("automation"). */
    public static class AutomationTile extends TileService {
        static boolean enabled(Context ctx) {
            return ctx.getSharedPreferences("v5", Context.MODE_PRIVATE)
                    .getBoolean("automation", true);
        }
        static void setEnabled(Context ctx, boolean on) {
            ctx.getSharedPreferences("v5", Context.MODE_PRIVATE).edit()
                    .putBoolean("automation", on).apply();
        }

        @Override public void onStartListening() {
            super.onStartListening();
            refresh();
        }

        private void refresh() {
            Tile tile = getQsTile();
            if (tile == null) return;
            boolean on = enabled(this);
            tile.setLabel("MDAuto automation");
            if (Build.VERSION.SDK_INT >= 29)
                tile.setSubtitle(on ? "On" : "Off");
            tile.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
            tile.updateTile();
        }

        @Override public void onClick() {
            super.onClick();
            boolean on = !enabled(this);
            setEnabled(this, on);
            refresh();
            Map<String, String> vars = new HashMap<>();
            vars.put("automation_enabled", String.valueOf(on));
            Engine.fireText(this, "tile_tapped",
                    on ? "automation_on" : "automation_off", vars);
            Toast.makeText(this, "MDAuto automation " + (on ? "on" : "off"),
                    Toast.LENGTH_SHORT).show();
        }
    }

    // ==================================================================
    // 2. Widgets: button / toggle / list
    // ==================================================================

    public static final String ACTION_WIDGET_RUN = "com.mdauto.V7_WIDGET_RUN";
    public static final String ACTION_WIDGET_TOGGLE = "com.mdauto.V7_WIDGET_TOGGLE";

    public static void setWidgetMacro(Context ctx, int widgetId,
                                      String nameOrId) {
        prefs(ctx).edit().putString("widget_macro_" + widgetId,
                nameOrId == null ? "" : nameOrId).apply();
        refreshWidgets(ctx);
    }

    public static String widgetMacro(Context ctx, int widgetId) {
        return prefs(ctx).getString("widget_macro_" + widgetId, "");
    }

    public static void setWidgetToggleState(Context ctx, int widgetId,
                                            boolean on) {
        prefs(ctx).edit().putBoolean("widget_on_" + widgetId, on).apply();
        refreshWidgets(ctx);
    }

    public static boolean widgetToggleState(Context ctx, int widgetId) {
        return prefs(ctx).getBoolean("widget_on_" + widgetId, false);
    }

    public static void refreshWidgets(Context ctx) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            for (Class<?> cls : new Class<?>[]{ButtonWidget.class,
                    ToggleWidget.class, ListWidget.class}) {
                int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, cls));
                for (int id : ids) {
                    if (cls == ButtonWidget.class)
                        ButtonWidget.updateOne(ctx, mgr, id);
                    else if (cls == ToggleWidget.class)
                        ToggleWidget.updateOne(ctx, mgr, id);
                    else ListWidget.updateOne(ctx, mgr, id);
                }
            }
            mgr.notifyAppWidgetViewDataChanged(
                    mgr.getAppWidgetIds(new ComponentName(ctx, ListWidget.class)),
                    resId(ctx, "id", "widget_list"));
        } catch (Exception ignored) {}
    }

    private static PendingIntent widgetPendingIntent(Context ctx,
            Class<?> cls, String action, int widgetId, String macroRef) {
        Intent i = new Intent(ctx, cls);
        i.setAction(action);
        i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        if (macroRef != null) i.putExtra("macro_ref", macroRef);
        // Distinct data URI per widget+action so PendingIntents don't merge.
        i.setData(Uri.parse("mdauto://widget/" + widgetId + "/"
                + action.hashCode() + "/"
                + (macroRef == null ? "" : macroRef.hashCode())));
        return PendingIntent.getBroadcast(ctx,
                widgetId * 31 + action.hashCode(), i,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);
    }

    private static String widgetLabel(Context ctx, int widgetId,
                                      String fallback) {
        String bound = widgetMacro(ctx, widgetId);
        if (bound != null && !bound.trim().isEmpty()) {
            Macro m = Store.byNameOrId(ctx, bound);
            return m != null ? m.name : bound;
        }
        return fallback;
    }

    /** Single-macro button widget (1x1..2x1). */
    public static class ButtonWidget extends AppWidgetProvider {
        @Override public void onUpdate(Context ctx, AppWidgetManager mgr,
                                       int[] ids) {
            for (int id : ids) updateOne(ctx, mgr, id);
        }

        @Override public void onReceive(Context ctx, Intent intent) {
            super.onReceive(ctx, intent);
            if (ACTION_WIDGET_RUN.equals(intent.getAction())) {
                int id = intent.getIntExtra(
                        AppWidgetManager.EXTRA_APPWIDGET_ID,
                        AppWidgetManager.INVALID_APPWIDGET_ID);
                String ref = intent.getStringExtra("macro_ref");
                if (ref == null || ref.trim().isEmpty())
                    ref = widgetMacro(ctx, id);
                Map<String, String> vars = new HashMap<>();
                vars.put("widget_id", String.valueOf(id));
                vars.put("trigger_type", "widget_tapped");
                String ran = runMacroByRef(ctx, ref, "widget", vars);
                if (ran == null) {
                    vars.put("trigger_source", "widget");
                    Engine.fireText(ctx, "widget_tapped", "button", vars);
                }
            }
        }

        @Override public void onDeleted(Context ctx, int[] ids) {
            SharedPreferences.Editor e = prefs(ctx).edit();
            for (int id : ids) e.remove("widget_macro_" + id);
            e.apply();
        }

        static void updateOne(Context ctx, AppWidgetManager mgr, int id) {
            int layout = resId(ctx, "layout", "widget_button_layout");
            if (layout == 0) layout = resId(ctx, "layout", "widget_layout");
            if (layout == 0) return;
            RemoteViews views = new RemoteViews(ctx.getPackageName(), layout);
            int labelId = resId(ctx, "id", "widget_label");
            if (labelId != 0)
                views.setTextViewText(labelId,
                        widgetLabel(ctx, id, "Run macro"));
            int rootId = resId(ctx, "id", "widget_root");
            if (rootId != 0)
                views.setOnClickPendingIntent(rootId, widgetPendingIntent(
                        ctx, ButtonWidget.class, ACTION_WIDGET_RUN, id,
                        widgetMacro(ctx, id)));
            mgr.updateAppWidget(id, views);
        }
    }

    /** Toggle widget: shows on/off, flips state, runs bound macro with
     *  {widget_state} = on/off (and fires widget_tapped). */
    public static class ToggleWidget extends AppWidgetProvider {
        @Override public void onUpdate(Context ctx, AppWidgetManager mgr,
                                       int[] ids) {
            for (int id : ids) updateOne(ctx, mgr, id);
        }

        @Override public void onReceive(Context ctx, Intent intent) {
            super.onReceive(ctx, intent);
            if (ACTION_WIDGET_TOGGLE.equals(intent.getAction())) {
                int id = intent.getIntExtra(
                        AppWidgetManager.EXTRA_APPWIDGET_ID,
                        AppWidgetManager.INVALID_APPWIDGET_ID);
                boolean on = !widgetToggleState(ctx, id);
                prefs(ctx).edit().putBoolean("widget_on_" + id, on).apply();
                Map<String, String> vars = new HashMap<>();
                vars.put("widget_id", String.valueOf(id));
                vars.put("widget_state", on ? "on" : "off");
                vars.put("trigger_type", "widget_tapped");
                String ref = widgetMacro(ctx, id);
                String ran = runMacroByRef(ctx, ref, "widget", vars);
                if (ran == null) {
                    vars.put("trigger_source", "widget");
                    Engine.fireText(ctx, "widget_tapped",
                            on ? "toggle_on" : "toggle_off", vars);
                }
                refreshWidgets(ctx);
            }
        }

        @Override public void onDeleted(Context ctx, int[] ids) {
            SharedPreferences.Editor e = prefs(ctx).edit();
            for (int id : ids) {
                e.remove("widget_macro_" + id);
                e.remove("widget_on_" + id);
            }
            e.apply();
        }

        static void updateOne(Context ctx, AppWidgetManager mgr, int id) {
            int layout = resId(ctx, "layout", "widget_toggle_layout");
            if (layout == 0) layout = resId(ctx, "layout", "widget_layout");
            if (layout == 0) return;
            RemoteViews views = new RemoteViews(ctx.getPackageName(), layout);
            boolean on = widgetToggleState(ctx, id);
            int labelId = resId(ctx, "id", "widget_label");
            if (labelId != 0)
                views.setTextViewText(labelId,
                        widgetLabel(ctx, id, "Toggle macro"));
            int stateId = resId(ctx, "id", "widget_state");
            if (stateId != 0)
                views.setTextViewText(stateId, on ? "ON" : "OFF");
            int rootId = resId(ctx, "id", "widget_root");
            if (rootId != 0)
                views.setOnClickPendingIntent(rootId, widgetPendingIntent(
                        ctx, ToggleWidget.class, ACTION_WIDGET_TOGGLE, id,
                        widgetMacro(ctx, id)));
            mgr.updateAppWidget(id, views);
        }
    }

    /** Scrollable list of runnable macros; tap runs it. */
    public static class ListWidget extends AppWidgetProvider {
        @Override public void onUpdate(Context ctx, AppWidgetManager mgr,
                                       int[] ids) {
            for (int id : ids) updateOne(ctx, mgr, id);
        }

        @Override public void onReceive(Context ctx, Intent intent) {
            super.onReceive(ctx, intent);
            if (ACTION_WIDGET_RUN.equals(intent.getAction())) {
                String ref = intent.getStringExtra("macro_ref");
                Map<String, String> vars = new HashMap<>();
                vars.put("trigger_type", "widget_tapped");
                String ran = runMacroByRef(ctx, ref, "widget", vars);
                if (ran != null)
                    Toast.makeText(ctx, "MDAuto: " + ran,
                            Toast.LENGTH_SHORT).show();
            }
        }

        static void updateOne(Context ctx, AppWidgetManager mgr, int id) {
            int layout = resId(ctx, "layout", "widget_list_layout");
            if (layout == 0) return;
            RemoteViews views = new RemoteViews(ctx.getPackageName(), layout);
            int listId = resId(ctx, "id", "widget_list");
            int emptyId = resId(ctx, "id", "widget_empty");
            if (listId != 0) {
                Intent svc = new Intent(ctx, MacroListService.class);
                svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
                svc.setData(Uri.parse("mdauto://widget-list/" + id));
                views.setRemoteAdapter(listId, svc);
                if (emptyId != 0) views.setEmptyView(listId, emptyId);
                views.setPendingIntentTemplate(listId, widgetPendingIntent(
                        ctx, ListWidget.class, ACTION_WIDGET_RUN, id, null));
            }
            mgr.updateAppWidget(id, views);
        }
    }

    /** RemoteViewsService backing the list widget. */
    public static class MacroListService extends RemoteViewsService {
        @Override public RemoteViewsFactory onGetViewFactory(Intent intent) {
            return new MacroListFactory(getApplicationContext());
        }
    }

    static class MacroListFactory
            implements RemoteViewsService.RemoteViewsFactory {
        private final Context ctx;
        private List<Macro> macros = new ArrayList<>();

        MacroListFactory(Context ctx) { this.ctx = ctx; }

        @Override public void onCreate() { reload(); }
        @Override public void onDataSetChanged() { reload(); }
        @Override public void onDestroy() { macros.clear(); }
        @Override public int getCount() { return macros.size(); }
        @Override public long getItemId(int pos) { return pos; }
        @Override public boolean hasStableIds() { return false; }
        @Override public int getViewTypeCount() { return 1; }
        @Override public RemoteViews getLoadingView() { return null; }

        private void reload() { macros = runnableMacros(ctx); }

        @Override public RemoteViews getViewAt(int pos) {
            if (pos < 0 || pos >= macros.size()) return null;
            Macro m = macros.get(pos);
            int layout = resId(ctx, "layout", "widget_list_item_layout");
            if (layout == 0)
                layout = android.R.layout.simple_list_item_1;
            RemoteViews row = new RemoteViews(ctx.getPackageName(), layout);
            int textId = resId(ctx, "id", "widget_item_label");
            if (textId == 0) textId = android.R.id.text1;
            row.setTextViewText(textId,
                    (isFavourite(m) ? "★ " : "") + m.name);
            Intent fill = new Intent();
            fill.putExtra("macro_ref", m.id);
            row.setOnClickFillInIntent(textId, fill);
            int rootId = resId(ctx, "id", "widget_item_root");
            if (rootId != 0) row.setOnClickFillInIntent(rootId, fill);
            return row;
        }
    }

    /**
     * Configure activity for button/toggle widgets (referenced from
     * their appwidget-provider XML). Lists runnable macros; picking
     * one binds it to this widget instance.
     */
    public static class WidgetConfigActivity extends Activity {
        private int widgetId = AppWidgetManager.INVALID_APPWIDGET_ID;

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            setResult(RESULT_CANCELED);
            Bundle extras = getIntent().getExtras();
            if (extras != null)
                widgetId = extras.getInt(
                        AppWidgetManager.EXTRA_APPWIDGET_ID,
                        AppWidgetManager.INVALID_APPWIDGET_ID);
            if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
                finish();
                return;
            }
            final List<Macro> macros = runnableMacros(this);
            List<String> names = new ArrayList<>();
            for (Macro m : macros) names.add(m.name);
            if (names.isEmpty()) names.add("(no enabled macros yet)");
            ListView list = new ListView(this);
            list.setAdapter(new ArrayAdapter<>(this,
                    android.R.layout.simple_list_item_1, names));
            list.setOnItemClickListener((parent, view, pos, id) -> {
                if (pos < macros.size()) {
                    setWidgetMacro(this, widgetId, macros.get(pos).id);
                    Intent result = new Intent();
                    result.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                            widgetId);
                    setResult(RESULT_OK, result);
                }
                finish();
            });
            setContentView(list);
            setTitle("MDAuto widget macro");
        }
    }

    // ==================================================================
    // 3. App shortcuts helper (dynamic + pinned)
    // ==================================================================

    /**
     * Publish dynamic launcher shortcuts for the top favourite/enabled
     * macros (max 4, the practical launcher limit). Tapping one opens
     * ShortcutRunActivity, which runs the macro. Call after macros
     * change. Returns how many shortcuts were published (0 pre-API 25).
     */
    public static int publishDynamicShortcuts(Context ctx) {
        if (Build.VERSION.SDK_INT < 25) return 0;
        try {
            ShortcutManager sm = ctx.getSystemService(ShortcutManager.class);
            if (sm == null) return 0;
            List<Macro> macros = runnableMacros(ctx);
            int max = Math.min(4, sm.getMaxShortcutCountPerActivity());
            List<ShortcutInfo> infos = new ArrayList<>();
            int iconRes = resId(ctx, "drawable", "ic_launcher");
            for (int i = 0; i < macros.size() && infos.size() < max; i++) {
                Macro m = macros.get(i);
                Intent run = new Intent(ctx, ShortcutRunActivity.class);
                run.setAction(Intent.ACTION_VIEW);
                run.putExtra("macro_id", m.id);
                run.putExtra("shortcut_id", "macro_" + m.id);
                ShortcutInfo.Builder b = new ShortcutInfo.Builder(
                        ctx, "macro_" + m.id)
                        .setShortLabel(shortLabel(m.name))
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

    public static void clearDynamicShortcuts(Context ctx) {
        if (Build.VERSION.SDK_INT < 25) return;
        try {
            ShortcutManager sm = ctx.getSystemService(ShortcutManager.class);
            if (sm != null) sm.removeAllDynamicShortcuts();
        } catch (Exception ignored) {}
    }

    /** Request a pinned home-screen shortcut for one macro (API 26+).
     *  The launcher shows its own confirmation UI. */
    public static boolean requestPinnedShortcut(Context ctx, Macro m) {
        if (Build.VERSION.SDK_INT < 26 || m == null) return false;
        try {
            ShortcutManager sm = ctx.getSystemService(ShortcutManager.class);
            if (sm == null || !sm.isRequestPinShortcutSupported())
                return false;
            Intent run = new Intent(ctx, ShortcutRunActivity.class);
            run.setAction(Intent.ACTION_VIEW);
            run.putExtra("macro_id", m.id);
            run.putExtra("shortcut_id", "pinned_" + m.id);
            int iconRes = resId(ctx, "drawable", "ic_launcher");
            ShortcutInfo.Builder b = new ShortcutInfo.Builder(
                    ctx, "pinned_" + m.id)
                    .setShortLabel(shortLabel(m.name))
                    .setLongLabel(m.name)
                    .setIntent(run);
            if (iconRes != 0)
                b.setIcon(Icon.createWithResource(ctx, iconRes));
            return sm.requestPinShortcut(b.build(), null);
        } catch (Exception e) {
            return false;
        }
    }

    private static String shortLabel(String name) {
        if (name == null || name.trim().isEmpty()) return "MDAuto macro";
        String n = name.trim();
        return n.length() <= 25 ? n : n.substring(0, 25);
    }

    /** Trampoline for dynamic/pinned shortcuts (and static ones that
     *  point here): runs the macro, fires icon_shortcut_tapped, exits. */
    public static class ShortcutRunActivity extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            String macroId = getIntent().getStringExtra("macro_id");
            String shortcutId = getIntent().getStringExtra("shortcut_id");
            Map<String, String> vars = new HashMap<>();
            vars.put("shortcut_id", shortcutId == null ? "" : shortcutId);
            vars.put("trigger_type", "icon_shortcut_tapped");
            String ran = runMacroByRef(this, macroId, "shortcut", vars);
            if (ran == null) {
                vars.put("trigger_source", "shortcut");
                Engine.fireText(this, "icon_shortcut_tapped",
                        shortcutId == null ? "" : shortcutId, vars);
                Intent main = new Intent(this, MainActivity.class);
                main.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { startActivity(main); } catch (Exception ignored) {}
            } else {
                Toast.makeText(this, "MDAuto: " + ran,
                        Toast.LENGTH_SHORT).show();
            }
            finish();
        }
    }

    // ==================================================================
    // 4. Share target + process-text (picker versions)
    // ==================================================================

    /**
     * Share-sheet target: receives SEND / SEND_MULTIPLE (text, image,
     * any file), stores shared_* variables, fires share_received, and
     * offers a picker of macros to run with the shared content. If no
     * macro is picked the trigger alone has still fired (v5 parity).
     * Set pref share_default_macro to skip the picker.
     */
    public static class ShareTargetActivity extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            Intent i = getIntent();
            String action = i.getAction() == null ? "" : i.getAction();
            String type = i.getType() == null ? "" : i.getType();
            String text = i.getStringExtra(Intent.EXTRA_TEXT);
            String subject = i.getStringExtra(Intent.EXTRA_SUBJECT);
            List<String> uris = new ArrayList<>();
            if (Intent.ACTION_SEND_MULTIPLE.equals(action)) {
                ArrayList<Uri> streams =
                        i.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
                if (streams != null)
                    for (Uri u : streams) if (u != null) uris.add(u.toString());
            } else {
                Uri stream = i.getParcelableExtra(Intent.EXTRA_STREAM);
                if (stream != null) uris.add(stream.toString());
            }
            String sharedText = text == null ? "" : text;
            String sharedUri = uris.isEmpty() ? "" : uris.get(0);
            String sharedUris = joinComma(uris);

            Vars.set(this, "shared_text", sharedText);
            Vars.set(this, "shared_uri", sharedUri);
            Vars.set(this, "shared_uris", sharedUris);
            Vars.set(this, "shared_subject", subject == null ? "" : subject);
            Vars.set(this, "shared_type", type);

            Map<String, String> vars = new HashMap<>();
            vars.put("shared_text", sharedText);
            vars.put("shared_uri", sharedUri);
            vars.put("shared_uris", sharedUris);
            vars.put("shared_subject", subject == null ? "" : subject);
            vars.put("shared_type", type);
            vars.put("trigger_type", "share_received");
            vars.put("trigger_source", "share");
            Engine.fireText(this, "share_received",
                    sharedText + "|" + sharedUri, vars);

            String def = prefs(this).getString("share_default_macro", "");
            if (def != null && !def.trim().isEmpty()) {
                runMacroByRef(this, def, "share", vars);
                finish();
                return;
            }
            showMacroPicker("Run macro with shared content", vars, "share");
        }

        private void showMacroPicker(String title,
                                     Map<String, String> vars, String source) {
            final List<Macro> macros = runnableMacros(this);
            if (macros.isEmpty()) {
                Toast.makeText(this, "MDAuto: shared content received",
                        Toast.LENGTH_SHORT).show();
                finish();
                return;
            }
            String[] names = new String[macros.size()];
            for (int k = 0; k < macros.size(); k++) names[k] = macros.get(k).name;
            new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setItems(names, (dialog, which) -> {
                        runMacroByRef(this, macros.get(which).id, source, vars);
                        finish();
                    })
                    .setNegativeButton("Just the trigger",
                            (dialog, which) -> finish())
                    .setOnCancelListener(dialog -> finish())
                    .show();
        }
    }

    /**
     * PROCESS_TEXT target: fires process_text_received, then either
     * returns the text unchanged (default / read-only), or runs the
     * configured macro synchronously and returns the value it leaves
     * in the {@code process_text_result} variable (falling back to
     * {@code process_text}). Configure via pref
     * process_text_macro (name/id). Synchronous run is capped by a
     * worker thread + join timeout so the host app is not hung.
     */
    public static class ProcessTextTargetActivity extends Activity {
        private static final long RUN_TIMEOUT_MS = 15000;

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            CharSequence cs = getIntent().getCharSequenceExtra(
                    Intent.EXTRA_PROCESS_TEXT);
            final String value = cs == null ? "" : cs.toString();
            boolean readOnly = getIntent().getBooleanExtra(
                    Intent.EXTRA_PROCESS_TEXT_READONLY, false);
            Vars.set(this, "process_text", value);
            Vars.set(this, "process_text_result", "");
            Map<String, String> vars = new HashMap<>();
            vars.put("process_text", value);
            vars.put("trigger_type", "process_text_received");
            vars.put("trigger_source", "process_text");
            Engine.fireText(this, "process_text_received", value, vars);

            String macroRef = prefs(this).getString("process_text_macro", "");
            Macro target = macroRef == null || macroRef.trim().isEmpty()
                    ? null : Store.byNameOrId(this, macroRef);
            if (target == null || readOnly) {
                returnText(value);
                return;
            }
            final Macro macro = target;
            final Context app = getApplicationContext();
            Thread worker = new Thread(() -> {
                Map<String, String> local = new HashMap<>(vars);
                Engine.runMacroSync(app, macro, local, 0);
            }, "mdauto-process-text");
            worker.start();
            try { worker.join(RUN_TIMEOUT_MS); }
            catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            String result = Vars.get(this, "process_text_result");
            if (result == null || result.isEmpty())
                result = Vars.get(this, "process_text");
            returnText(result == null || result.isEmpty() ? value : result);
        }

        private void returnText(String text) {
            Intent result = new Intent();
            result.putExtra(Intent.EXTRA_PROCESS_TEXT, text);
            setResult(RESULT_OK, result);
            finish();
        }
    }

    /** Configure the share/process-text defaults from settings UI. */
    public static void setShareDefaultMacro(Context ctx, String nameOrId) {
        prefs(ctx).edit().putString("share_default_macro",
                nameOrId == null ? "" : nameOrId).apply();
    }

    public static void setProcessTextMacro(Context ctx, String nameOrId) {
        prefs(ctx).edit().putString("process_text_macro",
                nameOrId == null ? "" : nameOrId).apply();
    }

    private static String joinComma(List<String> parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (sb.length() > 0) sb.append(',');
            sb.append(p);
        }
        return sb.toString();
    }

    /** Keep View referenced (picker list rows) for shrinkers. */
    @SuppressWarnings("unused")
    private static final Class<?> KEEP = View.class;
}
