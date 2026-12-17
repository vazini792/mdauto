package com.mdauto;

import android.app.Activity;
import android.app.PendingIntent;
import android.app.Service;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.FileObserver;
import android.os.IBinder;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** v3 extras: sunrise/sunset calculation, scene-lite overlay dialog,
 *  home-screen widget, quick-settings tiles, floating overlay button,
 *  local webhook HTTP server and file-observer trigger plumbing.
 *  Original MDAuto code. */
public class Extras {
    private static final String PREFS = "extras";

    static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** UI integrator hooks: choose which macro the widget / tile / overlay
     *  runs (by name or id). Empty = first enabled manual macro. */
    public static void setWidgetMacro(Context ctx, String nameOrId) {
        prefs(ctx).edit().putString("widget_macro", nameOrId).apply();
        refreshWidgets(ctx);
    }
    public static void setTileMacro(Context ctx, String nameOrId) {
        prefs(ctx).edit().putString("tile_macro", nameOrId).apply();
    }
    public static void setTileState(Context ctx, String label, String state) {
        SharedPreferences.Editor e = prefs(ctx).edit();
        if (label != null && !label.isEmpty()) e.putString("tile_label", label);
        if (state != null && !state.isEmpty()) e.putString("tile_state", state);
        e.apply();
    }
    public static void setOverlayMacro(Context ctx, String nameOrId) {
        prefs(ctx).edit().putString("overlay_macro", nameOrId).apply();
    }

    static boolean hasTrigger(Context ctx, String trigger) {
        for (Macro m : Store.load(ctx))
            if (m.enabled && !"block".equals(m.kind)
                    && m.hasTriggerType(trigger))
                return true;
        return false;
    }

    /** Fire macros bound to `trigger`; if none, run the configured macro
     *  (prefs key) or the first enabled manual macro. Returns what ran. */
    static String runConfiguredOrFirst(Context ctx, String prefKey,
                                       String trigger, String source) {
        Map<String, String> vars = new HashMap<>();
        vars.put("trigger_source", source);
        if (hasTrigger(ctx, trigger)) {
            Engine.fireText(ctx, trigger, source, vars);
            return trigger;
        }
        String configured = prefs(ctx).getString(prefKey, "");
        Macro target = configured == null || configured.trim().isEmpty()
                ? null : Store.byNameOrId(ctx, configured);
        if (target == null) {
            for (Macro m : Store.load(ctx)) {
                if (m.enabled && m.hasTriggerType("manual")
                        && !"block".equals(m.kind)) { target = m; break; }
            }
        }
        if (target == null) {
            LogStore.add(ctx, "MDAuto", trigger,
                    "No macro to run from " + source
                            + " (create an enabled manual macro, or a "
                            + trigger + " macro)");
            return null;
        }
        vars.put("trigger_type", trigger);
        Engine.fireMacro(ctx, target, vars);
        return target.name;
    }

    // ==================================================================
    // Sunrise / sunset (NOAA solar calculation, reimplemented)
    // ==================================================================
    public static class Sun {
        /** {sunriseMs, sunsetMs} for the local day containing dayMs, or null
         *  during polar day/night. Accurate to about a minute. */
        public static long[] timesForDay(double lat, double lon, long dayMs) {
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(dayMs);
            int year = cal.get(Calendar.YEAR);
            int doy = cal.get(Calendar.DAY_OF_YEAR);
            double tzHours = TimeZone.getDefault().getOffset(dayMs) / 3600000.0;
            double sunrise = eventHour(year, doy, lat, lon, tzHours, true);
            double sunset = eventHour(year, doy, lat, lon, tzHours, false);
            if (Double.isNaN(sunrise) || Double.isNaN(sunset)) return null;
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            long midnight = cal.getTimeInMillis();
            return new long[]{midnight + (long) (sunrise * 3600000),
                    midnight + (long) (sunset * 3600000)};
        }

        /** Next sunrise (sunrise=true) or sunset strictly after afterMs,
         *  shifted by offsetMinutes (may be negative). -1 if polar. */
        public static long nextEvent(double lat, double lon, boolean sunrise,
                                     long afterMs, int offsetMinutes) {
            for (int d = 0; d < 3; d++) {
                long[] times = timesForDay(lat, lon, afterMs + d * 86400000L);
                if (times == null) continue;
                long at = (sunrise ? times[0] : times[1])
                        + offsetMinutes * 60000L;
                if (at > afterMs) return at;
            }
            return -1;
        }

        private static double eventHour(int year, int doy, double lat,
                                        double lon, double tzHours,
                                        boolean sunrise) {
            double lngHour = lon / 15.0;
            double t = doy + ((sunrise ? 6 : 18) - lngHour) / 24.0;
            double meanAnomaly = (0.9856 * t) - 3.289;
            double trueLong = meanAnomaly
                    + 1.916 * Math.sin(Math.toRadians(meanAnomaly))
                    + 0.020 * Math.sin(Math.toRadians(2 * meanAnomaly))
                    + 282.634;
            trueLong = norm360(trueLong);
            double rightAsc = Math.toDegrees(
                    Math.atan(0.91764 * Math.tan(Math.toRadians(trueLong))));
            rightAsc = norm360(rightAsc);
            rightAsc += (Math.floor(trueLong / 90) * 90
                    - Math.floor(rightAsc / 90) * 90);
            rightAsc /= 15.0;
            double sinDec = 0.39782 * Math.sin(Math.toRadians(trueLong));
            double cosDec = Math.cos(Math.asin(sinDec));
            double zenith = 90.833; // official sunrise/sunset
            double cosH = (Math.cos(Math.toRadians(zenith))
                    - sinDec * Math.sin(Math.toRadians(lat)))
                    / (cosDec * Math.cos(Math.toRadians(lat)));
            if (cosH > 1 || cosH < -1) return Double.NaN; // polar night/day
            double hourAngle = sunrise
                    ? 360 - Math.toDegrees(Math.acos(cosH))
                    : Math.toDegrees(Math.acos(cosH));
            hourAngle /= 15.0;
            double localMeanTime = hourAngle + rightAsc - (0.06571 * t) - 6.622;
            double utc = localMeanTime - lngHour;
            double local = utc + tzHours;
            while (local < 0) local += 24;
            while (local >= 24) local -= 24;
            return local;
        }

        private static double norm360(double v) {
            v %= 360;
            return v < 0 ? v + 360 : v;
        }
    }

    // ==================================================================
    // Scene-lite: overlay dialog with text + buttons -> variable
    // ==================================================================
    public static class SceneActivity extends Activity {
        private static volatile CountDownLatch latch;
        private static volatile String answer = "cancel";
        private static volatile SceneActivity instance;

        /** v6 clear_dialog: dismiss a showing scene dialog as "cancel". */
        public static boolean dismissCurrent() {
            SceneActivity a = instance;
            if (a == null) return false;
            a.runOnUiThread(() -> a.finishWith("cancel"));
            return true;
        }

        /** Blocks the calling background thread until a button is tapped.
         *  Returns the button label, "cancel", or "timeout". */
        public static String showAndWait(Context ctx, String title,
                                         String message, String[] buttons) {
            return showAndWaitEx(ctx, title, message, buttons,
                    0, 0, true, true, "", "", 0);
        }

        /** v13 scene_dialog extras: width/height %, dim, cancelable,
         *  background colour, font, timeout (0 = classic 180s). */
        public static String showAndWaitEx(Context ctx, String title,
                String message, String[] buttons, int widthPct,
                int heightPct, boolean dim, boolean cancelable,
                String color, String font, int timeoutSec) {
            latch = new CountDownLatch(1);
            answer = "cancel";
            Intent i = new Intent(ctx, SceneActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            i.putExtra("title", title);
            i.putExtra("message", message);
            i.putExtra("buttons", buttons);
            i.putExtra("width_pct", widthPct);
            i.putExtra("height_pct", heightPct);
            i.putExtra("dim", dim);
            i.putExtra("cancelable", cancelable);
            i.putExtra("color", color == null ? "" : color);
            i.putExtra("font", font == null ? "" : font);
            try { ctx.startActivity(i); }
            catch (Exception e) { return "error: " + e.getMessage(); }
            try {
                long wait = timeoutSec > 0
                        ? Math.min(3600, timeoutSec) : 180;
                if (!latch.await(wait, TimeUnit.SECONDS))
                    return "timeout";
            } catch (InterruptedException e) { return "cancel"; }
            return answer;
        }

        @Override protected void onCreate(android.os.Bundle b) {
            super.onCreate(b);
            instance = this;
            String title = getIntent().getStringExtra("title");
            String message = getIntent().getStringExtra("message");
            String[] buttons = getIntent().getStringArrayExtra("buttons");
            if (buttons == null || buttons.length == 0)
                buttons = new String[]{"OK", "Cancel"};

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(Ui.dp(this, 20), Ui.dp(this, 16),
                    Ui.dp(this, 20), Ui.dp(this, 14));
            GradientDrawable bg = new GradientDrawable();
            int cardColor = 0xFF1D212B;
            String colorExtra = getIntent().getStringExtra("color");
            try {
                if (colorExtra != null && !colorExtra.trim().isEmpty())
                    cardColor = Color.parseColor(colorExtra.trim());
            } catch (Exception ignored) {}
            bg.setColor(cardColor);
            bg.setCornerRadius(36f);
            card.setBackground(bg);

            if (title != null && !title.isEmpty()) {
                TextView t = new TextView(this);
                t.setText(title);
                t.setTextColor(Color.WHITE);
                t.setTextSize(20f);
                t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                card.addView(t);
            }
            TextView msg = new TextView(this);
            msg.setText(message == null ? "" : message);
            msg.setTextColor(0xFFE8EAF0);
            msg.setTextSize(16f);
            msg.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            ScrollView scroll = new ScrollView(this);
            scroll.addView(msg);
            card.addView(scroll, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));

            for (final String label : buttons) {
                Button btn = Ui.fixButton(new Button(this));
                btn.setText(label);
                btn.setAllCaps(false);
                btn.setTextColor(Color.WHITE);
                GradientDrawable bbg = new GradientDrawable();
                bbg.setColor(0xFF2A6FA1);
                bbg.setCornerRadius(24f);
                btn.setBackground(bbg);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, Ui.dp(this, 6), 0, 0);
                btn.setOnClickListener(v -> finishWith(label));
                card.addView(btn, lp);
            }

            LinearLayout root = new LinearLayout(this);
            root.setGravity(Gravity.CENTER);
            root.setPadding(Ui.dp(this, 16), Ui.dp(this, 16),
                    Ui.dp(this, 16), Ui.dp(this, 16));
            if (getIntent().getBooleanExtra("dim", true))
                root.setBackgroundColor(0x88000000);
            int widthPct = getIntent().getIntExtra("width_pct", 0);
            int heightPct = getIntent().getIntExtra("height_pct", 0);
            int cardW = widthPct > 0
                    ? Math.round(getResources().getDisplayMetrics()
                            .widthPixels
                            * Math.max(30, Math.min(100, widthPct))
                            / 100f)
                    : LinearLayout.LayoutParams.MATCH_PARENT;
            int cardH = heightPct > 0
                    ? Math.round(getResources().getDisplayMetrics()
                            .heightPixels
                            * Math.max(20, Math.min(100, heightPct))
                            / 100f)
                    : LinearLayout.LayoutParams.WRAP_CONTENT;
            String fontExtra = getIntent().getStringExtra("font");
            if (fontExtra != null && !fontExtra.isEmpty()) {
                android.graphics.Typeface tf =
                        "serif".equals(fontExtra)
                                ? android.graphics.Typeface.SERIF
                        : "mono".equals(fontExtra)
                                ? android.graphics.Typeface.MONOSPACE
                        : android.graphics.Typeface.SANS_SERIF;
                for (int k = 0; k < card.getChildCount(); k++)
                    if (card.getChildAt(k) instanceof TextView)
                        ((TextView) card.getChildAt(k)).setTypeface(tf);
            }
            root.addView(card, new LinearLayout.LayoutParams(
                    cardW, cardH));
            setContentView(root);
            setFinishOnTouchOutside(getIntent().getBooleanExtra(
                    "cancelable", true));
        }

        @Override public void onBackPressed() {
            if (getIntent().getBooleanExtra("cancelable", true))
                finishWith("cancel");
        }

        private void finishWith(String a) {
            answer = a;
            if (instance == this) instance = null;
            CountDownLatch l = latch;
            if (l != null) l.countDown();
            finish();
        }
    }

    // ==================================================================
    // Home-screen widget: tap runs a macro
    // ==================================================================
    public static class MacroWidgetProvider extends AppWidgetProvider {
        public static final String ACTION_RUN = "com.mdauto.WIDGET_RUN";

        @Override public void onUpdate(Context ctx, AppWidgetManager mgr,
                                       int[] widgetIds) {
            for (int id : widgetIds) updateOne(ctx, mgr, id);
        }

        @Override public void onReceive(Context ctx, Intent intent) {
            super.onReceive(ctx, intent);
            if (ACTION_RUN.equals(intent.getAction())) {
                // v13: widget vibrate setting.
                if (V12Settings.bool(ctx, "v12_widget_vibrate", false)) {
                    try {
                        android.os.Vibrator vib =
                                (android.os.Vibrator) ctx
                                .getSystemService(
                                        Context.VIBRATOR_SERVICE);
                        if (vib != null) vib.vibrate(50);
                    } catch (Exception ignored) {}
                }
                int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                        AppWidgetManager.INVALID_APPWIDGET_ID);
                String perWidget = prefs(ctx).getString("widget_macro_" + id, "");
                if (perWidget != null && !perWidget.trim().isEmpty()) {
                    Macro target = Store.byNameOrId(ctx, perWidget);
                    if (target != null) {
                        Map<String, String> vars = new HashMap<>();
                        vars.put("trigger_source", "widget");
                        vars.put("trigger_type", "widget_tapped");
                        Engine.fireMacro(ctx, target, vars);
                        return;
                    }
                }
                String ran = runConfiguredOrFirst(ctx, "widget_macro",
                        "widget_tapped", "widget");
                if (ran == null)
                    Toast.makeText(ctx,
                            "MDAuto: no enabled manual macro to run",
                            Toast.LENGTH_LONG).show();
            }
        }

        static void updateOne(Context ctx, AppWidgetManager mgr, int id) {
            RemoteViews views = new RemoteViews(ctx.getPackageName(),
                    R.layout.widget_layout);
            String label = prefs(ctx).getString("widget_macro_" + id, "");
            if (label == null || label.trim().isEmpty())
                label = prefs(ctx).getString("widget_macro", "");
            views.setTextViewText(R.id.widget_label,
                    label == null || label.trim().isEmpty()
                            ? "Run macro" : label);
            Intent run = new Intent(ctx, MacroWidgetProvider.class);
            run.setAction(ACTION_RUN);
            run.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, id, run,
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | PendingIntent.FLAG_IMMUTABLE);
            views.setOnClickPendingIntent(R.id.widget_root, pi);
            mgr.updateAppWidget(id, views);
        }
    }

    public static void refreshWidgets(Context ctx) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(
                    new ComponentName(ctx, MacroWidgetProvider.class));
            for (int id : ids) MacroWidgetProvider.updateOne(ctx, mgr, id);
        } catch (Exception ignored) {}
    }

    // ==================================================================
    // Quick-settings tiles
    // ==================================================================
    public static class MacroTileService extends TileService {
        @Override public void onStartListening() {
            super.onStartListening();
            Tile tile = getQsTile();
            if (tile == null) return;
            String configured = prefs(this).getString("tile_macro", "");
            String label = prefs(this).getString("tile_label", "");
            tile.setLabel(label != null && !label.trim().isEmpty() ? label
                    : configured == null || configured.trim().isEmpty()
                    ? "MDAuto macro" : configured);
            String state = prefs(this).getString("tile_state", "inactive");
            tile.setState("on".equalsIgnoreCase(state)
                    || "active".equalsIgnoreCase(state) ? Tile.STATE_ACTIVE
                    : "unavailable".equalsIgnoreCase(state)
                    ? Tile.STATE_UNAVAILABLE : Tile.STATE_INACTIVE);
            tile.updateTile();
        }

        @Override public void onClick() {
            super.onClick();
            String ran = runConfiguredOrFirst(this, "tile_macro",
                    "tile_tapped", "tile");
            Tile tile = getQsTile();
            if (tile != null) {
                tile.setState(ran == null ? Tile.STATE_UNAVAILABLE
                        : Tile.STATE_ACTIVE);
                tile.updateTile();
            }
            if (ran == null)
                Toast.makeText(this, "MDAuto: no enabled manual macro to run",
                        Toast.LENGTH_LONG).show();
        }
    }

    public static class TerminalTileService extends TileService {
        @Override public void onStartListening() {
            super.onStartListening();
            Tile tile = getQsTile();
            if (tile != null) {
                tile.setLabel("MDAuto terminal");
                tile.setState(Tile.STATE_INACTIVE);
                tile.updateTile();
            }
        }

        @Override public void onClick() {
            super.onClick();
            Intent i = new Intent(this, TerminalActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                if (Build.VERSION.SDK_INT >= 34) {
                    PendingIntent pi = PendingIntent.getActivity(this, 0, i,
                            PendingIntent.FLAG_UPDATE_CURRENT
                                    | PendingIntent.FLAG_IMMUTABLE);
                    startActivityAndCollapse(pi);
                } else {
                    // Deprecated on API 34+, still the route below it.
                    startActivityAndCollapse(i);
                }
            } catch (Exception e) {
                try { startActivity(i); } catch (Exception ignored) {}
            }
        }
    }

    // ==================================================================
    // Floating overlay button
    // ==================================================================
    public static class OverlayService extends Service {
        private WindowManager wm;
        private View button;
        private String macroName = "";

        public static boolean canShow(Context ctx) {
            return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(ctx);
        }

        /** Returns a status line for the floating_button action. */
        public static String toggle(Context ctx, String mode, String macro) {
            String m = mode == null ? "toggle" : mode.trim().toLowerCase(Locale.US);
            boolean running = isRunning;
            boolean wantOn = m.equals("on") || m.equals("show")
                    || (m.equals("toggle") && !running) || m.isEmpty() && !running;
            if (m.equals("off") || m.equals("hide")) wantOn = false;
            if (!wantOn) {
                ctx.stopService(new Intent(ctx, OverlayService.class));
                return "Floating button hidden";
            }
            if (!canShow(ctx))
                return "Floating button needs 'Display over other apps' "
                        + "permission (Settings tab)";
            Intent i = new Intent(ctx, OverlayService.class);
            if (macro != null && !macro.trim().isEmpty()) {
                i.putExtra("macro", macro.trim());
                setOverlayMacro(ctx, macro.trim());
            }
            try { ctx.startService(i); }
            catch (Exception e) { return "Could not start overlay: " + e.getMessage(); }
            return "Floating button shown (tap runs macro, drag to move, "
                    + "long-press hides it)";
        }

        private static volatile boolean isRunning;
        static boolean isRunning() { return isRunning; }
        private static volatile String currentLabel = "";
        static String currentLabel() { return currentLabel; }

        @Override public int onStartCommand(Intent intent, int flags, int startId) {
            if (intent != null && intent.getStringExtra("macro") != null) {
                macroName = intent.getStringExtra("macro");
                currentLabel = macroName;
            }
            if (button == null) showButton();
            isRunning = true;
            return START_STICKY;
        }

        private void showButton() {
            wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            Button b = Ui.fixButton(new Button(this));
            b.setText("▶");
            b.setTextColor(Color.WHITE);
            b.setTextSize(20f);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(0xCC2A6FA1);
            b.setBackground(bg);
            int size = (int) (56 * getResources().getDisplayMetrics().density);
            int type = Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
            final WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    size, size, type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            lp.x = 24;
            lp.y = 240;
            final float[] down = new float[4]; // rawX, rawY, startX, startY
            final boolean[] moved = {false};
            b.setOnTouchListener((v, event) -> {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        down[0] = event.getRawX(); down[1] = event.getRawY();
                        down[2] = lp.x; down[3] = lp.y;
                        moved[0] = false;
                        return false;
                    case MotionEvent.ACTION_MOVE: {
                        int dx = (int) (event.getRawX() - down[0]);
                        int dy = (int) (event.getRawY() - down[1]);
                        if (Math.abs(dx) > 12 || Math.abs(dy) > 12) moved[0] = true;
                        if (moved[0]) {
                            lp.x = (int) down[2] + dx;
                            lp.y = (int) down[3] + dy;
                            try { wm.updateViewLayout(button, lp); }
                            catch (Exception ignored) {}
                        }
                        return moved[0];
                    }
                    default:
                        return moved[0];
                }
            });
            b.setOnClickListener(v -> {
                String ran = macroName.isEmpty()
                        ? runConfiguredOrFirst(this, "overlay_macro",
                                "floating_button", "overlay")
                        : runNamed(macroName);
                if (ran == null)
                    Toast.makeText(this,
                            "MDAuto: no enabled manual macro to run",
                            Toast.LENGTH_LONG).show();
            });
            b.setOnLongClickListener(v -> {
                stopSelf();
                return true;
            });
            button = b;
            try { wm.addView(button, lp); }
            catch (Exception e) { stopSelf(); }
        }

        private String runNamed(String name) {
            Macro target = Store.byNameOrId(this, name);
            if (target == null)
                return runConfiguredOrFirst(this, "overlay_macro",
                        "floating_button", "overlay");
            Map<String, String> vars = new HashMap<>();
            vars.put("trigger_source", "overlay");
            vars.put("trigger_type", "floating_button");
            Engine.fireMacro(this, target, vars);
            return target.name;
        }

        @Override public void onDestroy() {
            isRunning = false;
            if (button != null && wm != null) {
                try { wm.removeView(button); } catch (Exception ignored) {}
                button = null;
            }
            super.onDestroy();
        }

        @Override public IBinder onBind(Intent intent) { return null; }
    }

    // ==================================================================
    // Webhook / local HTTP server trigger
    //   triggerParam: "port|path|token"  e.g. "8765|/hook|secret"
    //   port and path may be omitted (8765, /). Token optional but the
    //   server listens on the LAN, so set one. Query string, form body and
    //   flat JSON body fields become trigger variables (also webhook_<k>).
    // ==================================================================
    public static class WebhookServer {
        private final Context ctx;
        private final Map<Integer, ServerSocket> sockets = new HashMap<>();
        private final Map<Integer, List<Object[]>> routes = new HashMap<>();
        private volatile boolean running;

        public WebhookServer(Context ctx) { this.ctx = ctx.getApplicationContext(); }

        public static class Spec {
            public int port = 8765;
            public String path = "/";
            public String token = "";
        }

        public static Spec parseSpec(String param) {
            Spec s = new Spec();
            if (param == null) return s;
            String[] parts = param.trim().split("\\|", -1);
            for (String part : parts) {
                String p = part.trim();
                if (p.isEmpty()) continue;
                if (p.matches("\\d{2,5}")) {
                    try { s.port = Integer.parseInt(p); } catch (Exception ignored) {}
                } else if (p.startsWith("/")) {
                    s.path = p;
                } else if (p.startsWith("token=")) {
                    s.token = p.substring(6).trim();
                } else if (s.token.isEmpty()) {
                    s.token = p;
                }
            }
            if (s.port < 1024 || s.port > 65535) s.port = 8765;
            return s;
        }

        /** (Re)build listeners from the current webhook macros. */
        public synchronized void refresh(List<Macro> macros) {
            Map<Integer, List<Object[]>> wanted = new HashMap<>();
            for (Macro m : macros) {
                if (!m.enabled || "block".equals(m.kind)) continue;
                for (Macro.TriggerItem t : m.allTriggers()) {
                    if (t.disabled || !"webhook".equals(t.type)) continue;
                    Spec spec = parseSpec(V12Config.stripExtras(t.param));
                    if (t.param == null || t.param.trim().isEmpty())
                        spec.port = V12Settings.httpServerPort(ctx);
                    List<Object[]> list = wanted.get(spec.port);
                    if (list == null) { list = new ArrayList<>(); wanted.put(spec.port, list); }
                    list.add(new Object[]{m, t});
                }
            }
            routes.clear();
            routes.putAll(wanted);
            // Close ports no longer wanted.
            for (Integer port : new ArrayList<>(sockets.keySet())) {
                if (!wanted.containsKey(port)) {
                    try { sockets.get(port).close(); } catch (Exception ignored) {}
                    sockets.remove(port);
                }
            }
            running = true;
            for (final Integer port : wanted.keySet()) {
                if (sockets.containsKey(port)) continue;
                try {
                    final ServerSocket server = new ServerSocket(port);
                    sockets.put(port, server);
                    Thread t = new Thread(() -> acceptLoop(server, port),
                            "mdauto-webhook-" + port);
                    t.setDaemon(true);
                    t.start();
                    LogStore.add(ctx, "MDAuto", "webhook",
                            "Webhook server listening on port " + port);
                } catch (Exception e) {
                    LogStore.add(ctx, "MDAuto", "webhook",
                            "Webhook port " + port + " failed: " + e.getMessage());
                }
            }
        }

        public synchronized void stop() {
            running = false;
            for (ServerSocket s : sockets.values()) {
                try { s.close(); } catch (Exception ignored) {}
            }
            sockets.clear();
            routes.clear();
        }

        private void acceptLoop(ServerSocket server, int port) {
            while (running && !server.isClosed()) {
                try {
                    final Socket client = server.accept();
                    Thread t = new Thread(() -> handle(client, port),
                            "mdauto-webhook-req");
                    t.setDaemon(true);
                    t.start();
                } catch (Exception e) {
                    if (running && !server.isClosed())
                        LogStore.add(ctx, "MDAuto", "webhook",
                                "Webhook accept error: " + e.getMessage());
                    break;
                }
            }
        }

        private void handle(Socket client, int port) {
            try {
                client.setSoTimeout(Math.max(1, V12Settings.integer(ctx, "v12_http_timeout_s", 10)) * 1000);
                BufferedReader in = new BufferedReader(new InputStreamReader(
                        client.getInputStream(), StandardCharsets.UTF_8));
                String requestLine = in.readLine();
                if (requestLine == null) { client.close(); return; }
                String[] rl = requestLine.split(" ");
                String method = rl.length > 0 ? rl[0] : "GET";
                String target = rl.length > 1 ? rl[1] : "/";
                Map<String, String> headers = new HashMap<>();
                String line;
                int contentLength = 0;
                while ((line = in.readLine()) != null && !line.isEmpty()) {
                    int colon = line.indexOf(':');
                    if (colon > 0) {
                        String k = line.substring(0, colon).trim()
                                .toLowerCase(Locale.US);
                        String v = line.substring(colon + 1).trim();
                        headers.put(k, v);
                        if (k.equals("content-length")) {
                            try { contentLength = Integer.parseInt(v); }
                            catch (Exception ignored) {}
                        }
                    }
                }
                StringBuilder body = new StringBuilder();
                int remaining = Math.min(contentLength, 65536);
                char[] buf = new char[4096];
                while (remaining > 0) {
                    int n = in.read(buf, 0, Math.min(buf.length, remaining));
                    if (n < 0) break;
                    body.append(buf, 0, n);
                    remaining -= n;
                }

                String path = target;
                String query = "";
                int q = target.indexOf('?');
                if (q >= 0) {
                    path = target.substring(0, q);
                    query = target.substring(q + 1);
                }
                path = URLDecoder.decode(path, "UTF-8");

                Map<String, String> vars = new HashMap<>();
                parsePairs(query, vars);
                String contentType = headers.getOrDefault("content-type", "");
                String bodyText = body.toString();
                if (contentType.contains("application/json")
                        || bodyText.trim().startsWith("{")) {
                    try {
                        JSONObject json = new JSONObject(bodyText);
                        Iterator<String> keys = json.keys();
                        while (keys.hasNext()) {
                            String k = keys.next();
                            vars.put(k, String.valueOf(json.opt(k)));
                        }
                    } catch (Exception ignored) {}
                } else if (!bodyText.isEmpty()) {
                    parsePairs(bodyText, vars);
                }

                // v13: GET /logs gated by v12_http_allow_logs.
                if ("/logs".equals(path) && "GET".equals(method)) {
                    if (!V12Settings.bool(ctx, "v12_http_allow_logs",
                            false)) {
                        respond(client, 403,
                                "{\"ok\":false,\"error\":"
                                        + "\"logs disabled\"}");
                        return;
                    }
                    StringBuilder sb = new StringBuilder();
                    for (LogStore.Entry e : LogStore.list(ctx))
                        sb.append(e.time).append(' ').append(e.macro)
                                .append(" [").append(e.trigger)
                                .append("] ").append(e.result)
                                .append('\n');
                    respondRaw(client, 200, sb.toString());
                    return;
                }
                List<Object[]> candidates;
                synchronized (this) {
                    candidates = routes.get(port) == null
                            ? new ArrayList<>()
                            : new ArrayList<>(routes.get(port));
                }
                Macro matched = null;
                Macro.TriggerItem matchedItem = null;
                Spec matchedSpec = null;
                for (Object[] pair : candidates) {
                    Macro m = (Macro) pair[0];
                    Macro.TriggerItem t = (Macro.TriggerItem) pair[1];
                    Spec spec = parseSpec(V12Config.stripExtras(t.param));
                    if (spec.path.equals(path) || "/".equals(spec.path)) {
                        // Prefer an exact path over the catch-all "/".
                        if (matched == null || spec.path.equals(path)) {
                            matched = m;
                            matchedItem = t;
                            matchedSpec = spec;
                            if (spec.path.equals(path)) break;
                        }
                    }
                }
                if (matched == null) {
                    respond(client, 404, "{\"ok\":false,\"error\":\"no macro for path\"}");
                    return;
                }
                if (!matchedSpec.token.isEmpty()) {
                    String supplied = headers.get("x-mdauto-token");
                    if (supplied == null) supplied = vars.get("token");
                    if (supplied == null) {
                        String auth = headers.getOrDefault("authorization", "");
                        if (auth.startsWith("Bearer "))
                            supplied = auth.substring(7).trim();
                    }
                    if (!matchedSpec.token.equals(supplied)) {
                        respond(client, 401,
                                "{\"ok\":false,\"error\":\"bad token\"}");
                        return;
                    }
                }
                Map<String, String> triggerVars = new HashMap<>();
                for (Map.Entry<String, String> e : vars.entrySet()) {
                    triggerVars.put(e.getKey(), e.getValue());
                    triggerVars.put("webhook_" + e.getKey(), e.getValue());
                    Vars.set(ctx, "webhook_" + e.getKey(), e.getValue());
                }
                triggerVars.put("webhook_method", method);
                triggerVars.put("webhook_path", path);
                triggerVars.put("webhook_body", bodyText);
                triggerVars.put("webhook_remote",
                        String.valueOf(client.getInetAddress().getHostAddress()));
                triggerVars.put("trigger_type", "webhook");
                Vars.set(ctx, "webhook_body", bodyText);
                // v6: if the macro has an http_response action, wait
                // (bounded) for it to supply status + body.
                boolean wantsResponse = false;
                for (Macro.ActionItem a : matched.actions)
                    if ("http_response".equals(a.type)) wantsResponse = true;
                if (wantsResponse) {
                    V6.PendingHttp pending = V6.beginHttpResponse();
                    try {
                        Engine.fireTriggerItem(ctx, matched, matchedItem, triggerVars);
                        boolean answered = pending.latch.await(30,
                                java.util.concurrent.TimeUnit.SECONDS);
                        if (answered) {
                            respondRaw(client, pending.status, pending.body);
                        } else {
                            respond(client, 504,
                                    "{\"ok\":false,\"error\":\"macro did not respond in 30s\"}");
                        }
                    } finally {
                        V6.endHttpResponse(pending);
                    }
                } else {
                    Engine.fireTriggerItem(ctx, matched, matchedItem, triggerVars);
                    respond(client, 200, "{\"ok\":true,\"macro\":"
                            + JSONObject.quote(matched.name) + "}");
                }
            } catch (Exception ignored) {
            } finally {
                try { client.close(); } catch (Exception ignored) {}
            }
        }

        private static void parsePairs(String text, Map<String, String> out) {
            if (text == null || text.isEmpty()) return;
            for (String pair : text.split("&")) {
                int eq = pair.indexOf('=');
                try {
                    if (eq < 0) {
                        out.put(URLDecoder.decode(pair, "UTF-8"), "");
                    } else {
                        out.put(URLDecoder.decode(pair.substring(0, eq), "UTF-8"),
                                URLDecoder.decode(pair.substring(eq + 1), "UTF-8"));
                    }
                } catch (Exception ignored) {}
            }
        }

        private static void respondRaw(Socket client, int code, String body) {
            try {
                OutputStream out = client.getOutputStream();
                String payload = body == null ? "" : body;
                boolean json = payload.trim().startsWith("{")
                        || payload.trim().startsWith("[");
                String head = "HTTP/1.1 " + code + " "
                        + (code == 200 ? "OK" : "Status") + "\r\n"
                        + "Content-Type: " + (json ? "application/json"
                                : "text/plain; charset=utf-8") + "\r\n"
                        + "Content-Length: "
                        + payload.getBytes(StandardCharsets.UTF_8).length
                        + "\r\nConnection: close\r\n\r\n";
                out.write(head.getBytes(StandardCharsets.UTF_8));
                out.write(payload.getBytes(StandardCharsets.UTF_8));
                out.flush();
            } catch (Exception ignored) {}
        }

        private static void respond(Socket client, int code, String json) {
            try {
                OutputStream out = client.getOutputStream();
                String head = "HTTP/1.1 " + code + " "
                        + (code == 200 ? "OK" : code == 401 ? "Unauthorized" : "Not Found")
                        + "\r\nContent-Type: application/json\r\nContent-Length: "
                        + json.getBytes(StandardCharsets.UTF_8).length
                        + "\r\nConnection: close\r\n\r\n";
                out.write(head.getBytes(StandardCharsets.UTF_8));
                out.write(json.getBytes(StandardCharsets.UTF_8));
                out.flush();
            } catch (Exception ignored) {}
        }
    }

    // ==================================================================
    // File-observer trigger
    //   triggerParam: "path" or "path|create,modify,delete,move"
    //   Relative paths resolve under Download/MDAuto (Engine.resolveFile).
    // ==================================================================
    public static class FileWatchers {
        private final Context ctx;
        private final List<FileObserver> observers = new ArrayList<>();
        private final Map<String, Long> lastFired = new HashMap<>();

        public FileWatchers(Context ctx) { this.ctx = ctx.getApplicationContext(); }

        public synchronized void refresh(List<Macro> macros) {
            stopLocked();
            for (final Macro m : macros) {
                if (!m.enabled || "block".equals(m.kind)) continue;
              for (final Macro.TriggerItem item : m.allTriggers()) {
                if (item.disabled || !"file_changed".equals(item.type))
                    continue;
                String[] parts = V12Config.stripExtras(item.param)
                        .split("\\|", 2);
                String path = parts[0].trim();
                if (path.isEmpty()) continue;
                final Set<String> wanted = new HashSet<>();
                if (parts.length > 1) {
                    for (String e : parts[1].split(","))
                        wanted.add(e.trim().toLowerCase(Locale.US));
                }
                final File target = Engine.resolveFile(ctx, path);
                final boolean isDir = target.isDirectory();
                File watchDir = isDir ? target : target.getParentFile();
                if (watchDir == null) continue;
                if (!watchDir.exists()) watchDir.mkdirs();
                int mask = FileObserver.CREATE | FileObserver.MODIFY
                        | FileObserver.DELETE | FileObserver.MOVED_FROM
                        | FileObserver.MOVED_TO | FileObserver.CLOSE_WRITE
                        | FileObserver.ATTRIB;
                FileObserver observer;
                if (Build.VERSION.SDK_INT >= 29) {
                    observer = new FileObserver(watchDir, mask) {
                        @Override public void onEvent(int event, String name) {
                            onFileEvent(m, item, target, isDir, wanted, event, name);
                        }
                    };
                } else {
                    observer = new FileObserver(watchDir.getAbsolutePath(), mask) {
                        @Override public void onEvent(int event, String name) {
                            onFileEvent(m, item, target, isDir, wanted, event, name);
                        }
                    };
                }
                observer.startWatching();
                observers.add(observer);
              }
            }
        }

        private void onFileEvent(Macro macro, Macro.TriggerItem item,
                File target, boolean isDir,
                                 Set<String> wanted, int event, String name) {
            try {
                if (!isDir && name != null && !name.equals(target.getName()))
                    return;
                String kind;
                int e = event & FileObserver.ALL_EVENTS;
                if ((e & FileObserver.CREATE) != 0) kind = "create";
                else if ((e & (FileObserver.MODIFY | FileObserver.CLOSE_WRITE)) != 0)
                    kind = "modify";
                else if ((e & FileObserver.DELETE) != 0) kind = "delete";
                else if ((e & (FileObserver.MOVED_FROM | FileObserver.MOVED_TO)) != 0)
                    kind = "move";
                else if ((e & FileObserver.ATTRIB) != 0) kind = "attrib";
                else return;
                if (!wanted.isEmpty() && !wanted.contains(kind)
                        && !wanted.contains("all")) return;
                long now = System.currentTimeMillis();
                synchronized (lastFired) {
                    Long last = lastFired.get(item.id + kind);
                    if (last != null && now - last < 700) return; // debounce
                    lastFired.put(item.id + kind, now);
                }
                String changedPath = isDir && name != null
                        ? new File(target, name).getAbsolutePath()
                        : target.getAbsolutePath();
                Map<String, String> vars = new HashMap<>();
                vars.put("file_path", changedPath);
                vars.put("file_name", name == null ? target.getName() : name);
                vars.put("file_event", kind);
                vars.put("trigger_type", "file_changed");
                Vars.set(ctx, "file_path", changedPath);
                Vars.set(ctx, "file_event", kind);
                // Re-read the macro so edits/disable take effect.
                Macro fresh = Store.byId(ctx, macro.id);
                if (fresh != null && fresh.enabled) {
                    Macro.TriggerItem freshItem =
                            fresh.findTrigger(item.id);
                    Engine.fireTriggerItem(ctx, fresh,
                            freshItem == null ? fresh.primaryTrigger()
                                    : freshItem, vars);
                }
            } catch (Exception ignored) {}
        }

        public synchronized void stop() { stopLocked(); }

        private void stopLocked() {
            for (FileObserver o : observers) {
                try { o.stopWatching(); } catch (Exception ignored) {}
            }
            observers.clear();
        }
    }
}
