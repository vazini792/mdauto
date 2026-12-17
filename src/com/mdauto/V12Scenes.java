package com.mdauto;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.WebView;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * MDAuto v12 multi-item scenes (gap-closure part C). Original MDAuto code,
 * text and layout; only the generic pattern (an item tree with per-item
 * config, display options, variable bindings and overlay instances) was
 * studied from the reference app's audit/schema. Nothing is copied.
 *
 * <p>A scene is a free-form canvas (logical dp, default 340x480) of items
 * placed at absolute x/y with w/h. Item types: {@code text, button, image,
 * icon, toggle, checkbox, slider, input, shape, divider, spacer, progress,
 * dropdown, webview}. Every item carries position/size, colours, font
 * size/family/bold/italic, alignment, corner radius, an optional bound
 * variable (two-way for input/toggle/checkbox/slider/dropdown, magic-text
 * for text/button), an optional visibility variable, and tap / long-press
 * action specs:
 * <pre>
 *   none | close | macro:&lt;id-or-name&gt; | block:&lt;id-or-name&gt;
 *   setvar:&lt;var&gt;=&lt;value&gt; | togglevar:&lt;var&gt; | incvar:&lt;var&gt;[:step]
 *   decvar:&lt;var&gt;[:step] | scene:&lt;scene-id-or-name&gt; | hide:&lt;pattern&gt;
 *   toast:&lt;text&gt; | event:&lt;label&gt; | open:&lt;package&gt; | url:&lt;https://...&gt;
 * </pre>
 * Scenes show as a window overlay (needs SYSTEM_ALERT_WINDOW, already
 * declared), as {@link SceneActivity}, or as a dialog. Overlay copies are
 * keyed by {@code name} or {@code name:instanceId}, so several independent
 * copies of one scene can be up at once; the bare name/id matches every
 * copy for hide/isShowing. While a scene is up, bound values are polled and
 * redrawn in place (live redraw), and taps fire the existing
 * {@code scene_event} trigger with scene extras.
 *
 * <p>Persistence: {@code v12_scenes.json} in filesDir,
 * {@code {version:1, scenes:[...]}}. The v9 single-card scenes
 * ({@code v9_scenes.json}) are untouched; {@link #importV9Scenes(Context)}
 * converts them on request.
 *
 * <p>Integrator hooks: {@link #showScene(Context, String)},
 * {@link #showScene(Context, String, String)}, {@link #hideScene},
 * {@link #isShowing}, {@link #refreshShowing}, {@link #editorIntent},
 * {@link #importMacroDroidScene(JSONObject)} /
 * {@link #importAndSave(Context, String)}. Manifest entries needed are in
 * {@code libs/V12C-MANIFEST-SNIPPET.xml}.
 */
public final class V12Scenes {
    private V12Scenes() {}

    public static final String FILE = "v12_scenes.json";
    public static final String[] ITEM_TYPES = {
            "text", "button", "image", "icon", "toggle", "checkbox",
            "slider", "input", "shape", "divider", "spacer", "progress",
            "dropdown", "webview"};
    public static final String EXTRA_SCENE_ID = "v12_scene_id";
    public static final String EXTRA_INSTANCE_ID = "v12_scene_instance";

    static final Handler UI = new Handler(Looper.getMainLooper());

    static String t(Context c, String en, String fa) {
        return V11.t(c, en, fa);
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    // ==================================================================
    // Model + persistence (JSON)
    // ==================================================================

    public static JSONObject newScene(Context ctx, String name) {
        JSONObject s = new JSONObject();
        try {
            s.put("id", UUID.randomUUID().toString());
            s.put("name", name == null || name.isEmpty()
                    ? t(ctx, "Scene", "صحنه") : name);
            s.put("mode", "overlay");        // overlay | activity | dialog
            s.put("widthDp", 340);
            s.put("heightDp", 480);
            s.put("widthPct", 92);           // of screen width when shown
            s.put("xPct", 50);               // overlay centre, % of screen
            s.put("yPct", 50);
            s.put("bgColor", 0xFF182028);
            s.put("fgColor", 0xFFEDF2F4);
            s.put("dim", 45);                // scrim dim %
            s.put("corner", 18);
            s.put("closeOutside", true);
            s.put("autoDismissSec", 0);
            s.put("resultVar", "scene_result");
            s.put("items", new JSONArray());
        } catch (Exception ignored) {}
        return s;
    }

    public static JSONObject newItem(String type, int x, int y) {
        JSONObject it = new JSONObject();
        try {
            it.put("id", UUID.randomUUID().toString());
            it.put("type", type);
            it.put("x", x); it.put("y", y);
            int[] wh = defaultSize(type);
            it.put("w", wh[0]); it.put("h", wh[1]);
            it.put("text", defaultText(type));
            it.put("hint", "");
            it.put("icon", "ic_launcher");
            it.put("imageUri", "");
            it.put("textColor", 0);          // 0 = inherit scene fg
            it.put("bgColor", 0);            // 0 = transparent / default
            it.put("fontSize", 16);
            it.put("fontFamily", "");        // "" | sans | serif | mono | asset:<file>
            it.put("bold", "button".equals(type));
            it.put("italic", false);
            it.put("align", "center");       // start | center | end
            it.put("corner", 10);
            it.put("variable", "");
            it.put("visibilityVar", "");
            it.put("visibilityInvert", false);
            it.put("min", 0); it.put("max", 100); it.put("step", 1);
            it.put("options", "");           // dropdown, comma separated
            it.put("tapAction", "button".equals(type) ? "event:" : "none");
            it.put("longAction", "none");
            it.put("closeOnTap", false);
        } catch (Exception ignored) {}
        return it;
    }

    static int[] defaultSize(String type) {
        switch (type) {
            case "button": return new int[]{140, 48};
            case "image": return new int[]{160, 120};
            case "icon": return new int[]{56, 56};
            case "toggle": case "checkbox": return new int[]{200, 48};
            case "slider": return new int[]{240, 56};
            case "input": return new int[]{240, 52};
            case "shape": return new int[]{120, 80};
            case "divider": return new int[]{280, 6};
            case "spacer": return new int[]{40, 24};
            case "progress": return new int[]{240, 36};
            case "dropdown": return new int[]{220, 52};
            case "webview": return new int[]{300, 200};
            default: return new int[]{220, 40};   // text
        }
    }

    static String defaultText(String type) {
        switch (type) {
            case "button": return "Button";
            case "toggle": case "checkbox": return "Option";
            case "input": return "";
            case "slider": case "progress": return "";
            case "shape": case "divider": case "spacer":
            case "image": case "icon": return "";
            case "webview": return "https://example.org";
            case "dropdown": return "";
            default: return "Text";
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
                String raw = new String(readAll(f), StandardCharsets.UTF_8);
                JSONObject root = new JSONObject(raw);
                JSONArray arr = root.optJSONArray("scenes");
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
                                         List<JSONObject> scenes) {
        try {
            JSONObject root = new JSONObject();
            root.put("version", 1);
            JSONArray arr = new JSONArray();
            for (JSONObject s : scenes) arr.put(s);
            root.put("scenes", arr);
            try (FileOutputStream out = new FileOutputStream(file(ctx))) {
                out.write(root.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }

    /** Insert or replace one scene by id. Returns the scene id. */
    public static synchronized String saveScene(Context ctx, JSONObject scene) {
        List<JSONObject> all = load(ctx);
        String id = scene.optString("id");
        if (id.isEmpty()) {
            id = UUID.randomUUID().toString();
            try { scene.put("id", id); } catch (Exception ignored) {}
        }
        boolean replaced = false;
        for (int i = 0; i < all.size(); i++)
            if (id.equals(all.get(i).optString("id"))) {
                all.set(i, scene); replaced = true;
            }
        if (!replaced) all.add(scene);
        save(ctx, all);
        return id;
    }

    public static synchronized boolean deleteScene(Context ctx, String id) {
        List<JSONObject> all = load(ctx);
        boolean removed = all.removeIf(
                s -> id != null && id.equals(s.optString("id")));
        if (removed) save(ctx, all);
        return removed;
    }

    /** Find by id first, then by exact name. */
    public static JSONObject byIdOrName(Context ctx, String key) {
        if (key == null) return null;
        JSONObject byName = null;
        for (JSONObject s : load(ctx)) {
            if (key.equals(s.optString("id"))) return s;
            if (key.equals(s.optString("name"))) byName = s;
        }
        return byName;
    }

    static byte[] readAll(File f) throws Exception {
        try (FileInputStream in = new FileInputStream(f)) {
            java.io.ByteArrayOutputStream bos =
                    new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toByteArray();
        }
    }

    static JSONArray items(JSONObject scene) {
        JSONArray a = scene.optJSONArray("items");
        if (a == null) {
            a = new JSONArray();
            try { scene.put("items", a); } catch (Exception ignored) {}
        }
        return a;
    }

    /** Convert v9 single-card scenes (title/text/buttons) to v12 scenes.
     *  Returns how many were imported. v9 data is left untouched. */
    public static int importV9Scenes(Context ctx) {
        int count = 0;
        try {
            File f = new File(ctx.getFilesDir(), "v9_scenes.json");
            if (!f.exists()) return 0;
            JSONArray arr = new JSONArray(
                    new String(readAll(f), StandardCharsets.UTF_8));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject old = arr.optJSONObject(i);
                if (old == null) continue;
                JSONObject s = newScene(ctx, old.optString("title", "Scene"));
                s.put("resultVar",
                        old.optString("variable", "scene_result"));
                JSONArray its = items(s);
                int y = 16;
                String title = old.optString("title");
                if (!title.isEmpty()) {
                    JSONObject it = newItem("text", 20, y);
                    it.put("w", 300); it.put("h", 44);
                    it.put("text", title); it.put("fontSize", 20);
                    it.put("bold", true); it.put("align", "start");
                    its.put(it); y += 56;
                }
                String body = old.optString("text");
                if (!body.isEmpty()) {
                    JSONObject it = newItem("text", 20, y);
                    it.put("w", 300); it.put("h", 90);
                    it.put("text", body); it.put("align", "start");
                    its.put(it); y += 102;
                }
                for (String raw : old.optString("buttons", "OK").split(",")) {
                    String label = raw.trim();
                    if (label.isEmpty()) continue;
                    JSONObject it = newItem("button", 20, y);
                    it.put("w", 300); it.put("text", label);
                    it.put("tapAction", "event:" + label);
                    it.put("closeOnTap", true);
                    its.put(it); y += 60;
                }
                s.put("heightDp", Math.max(200, y + 16));
                saveScene(ctx, s);
                count++;
            }
        } catch (Exception ignored) {}
        return count;
    }

    // ==================================================================
    // Runtime registry: showing copies keyed "name" / "name:instance"
    // ==================================================================

    static final class Showing {
        final Context app;
        final JSONObject scene;
        final String key;            // name or name:instanceId
        final String instanceId;
        View root;                   // overlay root, or null for activity
        Activity activity;           // for activity/dialog modes
        AlertDialog dialog;
        SceneCanvas canvas;
        final Map<String, String> snapshot = new HashMap<>();
        boolean closed;
        Showing(Context app, JSONObject scene, String instanceId) {
            this.app = app; this.scene = scene;
            this.instanceId = instanceId == null ? "" : instanceId;
            String name = scene.optString("name", "Scene");
            this.key = this.instanceId.isEmpty()
                    ? name : name + ":" + this.instanceId;
        }
    }

    private static final Map<String, Showing> SHOWING =
            new LinkedHashMap<>();
    private static boolean pollerOn;

    public static List<String> showingKeys() {
        synchronized (SHOWING) {
            return new ArrayList<>(SHOWING.keySet());
        }
    }

    /** True if a copy matches: exact key, bare scene name/id (any copy),
     *  or a regex when {@code pattern} starts with "re:". */
    public static boolean isShowing(String pattern) {
        if (pattern == null || pattern.isEmpty()) return false;
        synchronized (SHOWING) {
            for (Showing sh : SHOWING.values())
                if (matches(sh, pattern)) return true;
        }
        return false;
    }

    static boolean matches(Showing sh, String pattern) {
        if (pattern.startsWith("re:")) {
            try {
                return Pattern.compile(pattern.substring(3))
                        .matcher(sh.key).find();
            } catch (Exception e) { return false; }
        }
        return pattern.equals(sh.key)
                || pattern.equals(sh.scene.optString("name"))
                || pattern.equals(sh.scene.optString("id"));
    }

    /** Hide every copy matching the pattern. Returns how many closed. */
    public static int hideScene(final Context ctx, String pattern) {
        List<Showing> hits = new ArrayList<>();
        synchronized (SHOWING) {
            for (Showing sh : SHOWING.values())
                if (matches(sh, pattern)) hits.add(sh);
        }
        for (Showing sh : hits) closeShowing(sh, true);
        return hits.size();
    }

    public static void hideAllScenes(Context ctx) {
        List<Showing> all;
        synchronized (SHOWING) {
            all = new ArrayList<>(SHOWING.values());
        }
        for (Showing sh : all) closeShowing(sh, true);
    }

    static void closeShowing(final Showing sh, boolean fireEvent) {
        if (sh.closed) return;
        sh.closed = true;
        synchronized (SHOWING) { SHOWING.remove(sh.key); }
        UI.post(() -> {
            try {
                if (sh.root != null) {
                    WindowManager wm = (WindowManager) sh.app
                            .getSystemService(Context.WINDOW_SERVICE);
                    if (wm != null) wm.removeView(sh.root);
                }
            } catch (Exception ignored) {}
            try { if (sh.dialog != null) sh.dialog.dismiss(); }
            catch (Exception ignored) {}
            try {
                if (sh.activity != null && !sh.activity.isFinishing())
                    sh.activity.finish();
            } catch (Exception ignored) {}
        });
        if (fireEvent) fireSceneEvent(sh, "dismissed", null, "");
    }

    static void fireSceneEvent(Showing sh, String label,
                               JSONObject item, String value) {
        Map<String, String> vars = new HashMap<>();
        vars.put("scene_id", sh.scene.optString("id"));
        vars.put("scene_name", sh.scene.optString("name"));
        vars.put("scene_instance_id", sh.instanceId);
        vars.put("scene_button", label == null ? "" : label);
        vars.put("scene_item_id",
                item == null ? "" : item.optString("id"));
        vars.put("scene_value", value == null ? "" : value);
        Engine.fireText(sh.app, "scene_event",
                label == null ? "" : label, vars);
    }

    /** Live redraw: re-read bound variables into every showing copy. */
    public static void refreshShowing(Context ctx) {
        List<Showing> all;
        synchronized (SHOWING) { all = new ArrayList<>(SHOWING.values()); }
        for (Showing sh : all)
            if (sh.canvas != null) {
                Showing s = sh;
                UI.post(() -> { if (!s.closed) s.canvas.refreshBindings(); });
            }
    }

    static void ensurePoller() {
        if (pollerOn) return;
        pollerOn = true;
        UI.postDelayed(new Runnable() {
            @Override public void run() {
                List<Showing> all;
                synchronized (SHOWING) {
                    all = new ArrayList<>(SHOWING.values());
                }
                if (all.isEmpty()) { pollerOn = false; return; }
                for (Showing sh : all)
                    if (!sh.closed && sh.canvas != null
                            && sh.canvas.bindingsChanged())
                        sh.canvas.refreshBindings();
                UI.postDelayed(this, 700);
            }
        }, 700);
    }

    // ==================================================================
    // Show: overlay / activity / dialog
    // ==================================================================

    public static Intent editorIntent(Context ctx) {
        return new Intent(ctx, SceneEditorActivity.class);
    }

    public static Intent editorIntent(Context ctx, String sceneId) {
        Intent i = editorIntent(ctx);
        if (sceneId != null) i.putExtra(EXTRA_SCENE_ID, sceneId);
        return i;
    }

    /** Show a scene by id or name. Returns the showing key, or null. */
    public static String showScene(Context ctx, String idOrName) {
        return showScene(ctx, idOrName, "");
    }

    /** Show one copy; a non-empty instanceId keys it as name:instanceId
     *  and replaces any copy with the same key. The instance id may use
     *  magic text. Returns the showing key, or null if not found. */
    public static String showScene(Context ctx, String idOrName,
                                   String instanceId) {
        JSONObject scene = byIdOrName(ctx, idOrName);
        if (scene == null) return null;
        return showSceneObject(ctx, scene, instanceId);
    }

    public static String showSceneObject(final Context ctx,
                                         final JSONObject scene,
                                         String instanceId) {
        String inst = instanceId == null ? ""
                : Vars.substitute(ctx, instanceId, null).trim();
        final Showing sh = new Showing(
                ctx.getApplicationContext(), scene, inst);
        // Same key replaces the old copy without a dismissed event.
        Showing old;
        synchronized (SHOWING) { old = SHOWING.get(sh.key); }
        if (old != null) closeShowing(old, false);

        String mode = scene.optString("mode", "overlay");
        boolean canOverlay = Build.VERSION.SDK_INT < 23
                || Settings.canDrawOverlays(ctx);
        if ("overlay".equals(mode) && canOverlay) {
            synchronized (SHOWING) { SHOWING.put(sh.key, sh); }
            UI.post(() -> showOverlay(sh));
        } else if ("dialog".equals(mode) && ctx instanceof Activity) {
            synchronized (SHOWING) { SHOWING.put(sh.key, sh); }
            final Activity act = (Activity) ctx;
            UI.post(() -> showDialog(sh, act));
        } else {
            // Activity mode (also the fallback without overlay access).
            synchronized (SHOWING) { SHOWING.put(sh.key, sh); }
            Intent i = new Intent(ctx, SceneActivity.class);
            i.putExtra(EXTRA_SCENE_ID, scene.optString("id"));
            i.putExtra(EXTRA_INSTANCE_ID, inst);
            i.putExtra("v12_scene_json", scene.toString());
            if (!(ctx instanceof Activity))
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { ctx.startActivity(i); }
            catch (Exception e) {
                synchronized (SHOWING) { SHOWING.remove(sh.key); }
                return null;
            }
        }
        ensurePoller();
        fireSceneEvent(sh, "shown", null, "");
        int auto = scene.optInt("autoDismissSec", 0);
        if (auto > 0)
            UI.postDelayed(() -> closeShowing(sh, true), auto * 1000L);
        return sh.key;
    }

    static void showOverlay(final Showing sh) {
        Context ctx = sh.app;
        WindowManager wm = (WindowManager)
                ctx.getSystemService(Context.WINDOW_SERVICE);
        if (wm == null) { closeShowing(sh, false); return; }
        JSONObject scene = sh.scene;
        FrameLayout scrim = new FrameLayout(ctx);
        int dim = Math.max(0, Math.min(90, scene.optInt("dim", 45)));
        scrim.setBackgroundColor(Color.argb(dim * 255 / 100, 0, 0, 0));
        SceneCanvas canvas = new SceneCanvas(ctx, scene, sh, false);
        sh.canvas = canvas;
        int screenW = ctx.getResources().getDisplayMetrics().widthPixels;
        int screenH = ctx.getResources().getDisplayMetrics().heightPixels;
        int widthPx = Math.min(screenW
                * Math.max(30, Math.min(100, scene.optInt("widthPct", 92)))
                / 100, Ui.cappedWidth(ctx, 560));
        int heightPx = Math.round(widthPx
                * (float) scene.optInt("heightDp", 480)
                / Math.max(1, scene.optInt("widthDp", 340)));
        heightPx = Math.min(heightPx, screenH * 92 / 100);
        FrameLayout.LayoutParams clp =
                new FrameLayout.LayoutParams(widthPx, heightPx);
        clp.gravity = Gravity.TOP | Gravity.LEFT;
        int cx = screenW * scene.optInt("xPct", 50) / 100;
        int cy = screenH * scene.optInt("yPct", 50) / 100;
        clp.leftMargin = Math.max(0, Math.min(screenW - widthPx,
                cx - widthPx / 2));
        clp.topMargin = Math.max(0, Math.min(screenH - heightPx,
                cy - heightPx / 2));
        scrim.addView(canvas, clp);
        if (scene.optBoolean("closeOutside", true))
            scrim.setOnClickListener(v -> closeShowing(sh, true));
        canvas.setOnClickListener(v -> { /* swallow: not outside */ });
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT);
        lp.softInputMode = WindowManager.LayoutParams
                .SOFT_INPUT_ADJUST_RESIZE;
        sh.root = scrim;
        try {
            wm.addView(scrim, lp);
        } catch (Exception e) {
            sh.root = null;
            // Overlay refused at runtime: fall back to the activity.
            Intent i = new Intent(ctx, SceneActivity.class);
            i.putExtra(EXTRA_SCENE_ID, scene.optString("id"));
            i.putExtra(EXTRA_INSTANCE_ID, sh.instanceId);
            i.putExtra("v12_scene_json", scene.toString());
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { ctx.startActivity(i); }
            catch (Exception ignored) { closeShowing(sh, false); }
        }
    }

    static void showDialog(final Showing sh, Activity act) {
        sh.activity = act;
        SceneCanvas canvas = new SceneCanvas(act, sh.scene, sh, false);
        sh.canvas = canvas;
        int screenW = act.getResources().getDisplayMetrics().widthPixels;
        int widthPx = Math.min(screenW
                * Math.max(30, Math.min(100,
                        sh.scene.optInt("widthPct", 92))) / 100,
                Ui.cappedWidth(act, 560));
        int heightPx = Math.min(Math.round(widthPx
                * (float) sh.scene.optInt("heightDp", 480)
                / Math.max(1, sh.scene.optInt("widthDp", 340))),
                act.getResources().getDisplayMetrics().heightPixels
                        * 92 / 100);
        canvas.setLayoutParams(new ViewGroup.LayoutParams(widthPx, heightPx));
        sh.dialog = new AlertDialog.Builder(act)
                .setView(canvas)
                .setCancelable(sh.scene.optBoolean("closeOutside", true))
                .setOnDismissListener(d -> {
                    if (!sh.closed) closeShowing(sh, true);
                })
                .show();
    }

    /** Activity host for activity-mode scenes (and overlay fallback). */
    public static class SceneActivity extends Activity {
        private Showing showing;

        @Override protected void attachBaseContext(Context base) {
            super.attachBaseContext(SettingsExtras.wrapLocale(base));
        }

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            String id = getIntent().getStringExtra(EXTRA_SCENE_ID);
            String inst = getIntent().getStringExtra(EXTRA_INSTANCE_ID);
            if (inst == null) inst = "";
            JSONObject scene = null;
            String json = getIntent().getStringExtra("v12_scene_json");
            if (json != null) {
                try { scene = new JSONObject(json); }
                catch (Exception ignored) {}
            }
            if (scene == null) scene = byIdOrName(this, id);
            if (scene == null) { finish(); return; }
            synchronized (SHOWING) {
                for (Showing sh : SHOWING.values())
                    if (sh.scene.optString("id")
                                .equals(scene.optString("id"))
                            && sh.instanceId.equals(inst))
                        showing = sh;
            }
            if (showing == null) {
                showing = new Showing(getApplicationContext(), scene, inst);
                synchronized (SHOWING) {
                    SHOWING.put(showing.key, showing);
                }
                ensurePoller();
            }
            showing.activity = this;
            FrameLayout scrim = new FrameLayout(this);
            int dim = Math.max(0,
                    Math.min(90, scene.optInt("dim", 45)));
            scrim.setBackgroundColor(Color.argb(dim * 255 / 100, 0, 0, 0));
            SceneCanvas canvas =
                    new SceneCanvas(this, scene, showing, false);
            showing.canvas = canvas;
            int screenW = getResources().getDisplayMetrics().widthPixels;
            int widthPx = Math.min(screenW * Math.max(30,
                    Math.min(100, scene.optInt("widthPct", 92))) / 100,
                    Ui.cappedWidth(this, 560));
            int heightPx = Math.min(Math.round(widthPx
                    * (float) scene.optInt("heightDp", 480)
                    / Math.max(1, scene.optInt("widthDp", 340))),
                    getResources().getDisplayMetrics().heightPixels
                            * 92 / 100);
            FrameLayout.LayoutParams clp =
                    new FrameLayout.LayoutParams(widthPx, heightPx);
            clp.gravity = Gravity.CENTER;
            scrim.addView(canvas, clp);
            if (scene.optBoolean("closeOutside", true))
                scrim.setOnClickListener(
                        v -> closeShowing(showing, true));
            canvas.setOnClickListener(v -> {});
            setContentView(scrim);
        }

        @Override protected void onDestroy() {
            if (showing != null && !showing.closed) {
                // Back button / system finish counts as dismissal.
                Showing sh = showing;
                sh.closed = true;
                synchronized (SHOWING) { SHOWING.remove(sh.key); }
                fireSceneEvent(sh, "dismissed", null, "");
            }
            super.onDestroy();
        }
    }

    // ==================================================================
    // Action specs
    // ==================================================================

    /** Run one tap/long-press action spec. Returns true if it closed
     *  (or asked to close) the scene. */
    static boolean runAction(Context ctx, Showing sh, JSONObject item,
                             String spec, String value) {
        if (spec == null) return false;
        spec = spec.trim();
        if (spec.isEmpty() || "none".equals(spec)) return false;
        String label = item == null ? "" : item.optString("text");
        try {
            if ("close".equals(spec)) {
                if (sh != null) closeShowing(sh, true);
                return true;
            }
            int colon = spec.indexOf(':');
            String kind = colon < 0 ? spec : spec.substring(0, colon);
            String arg = colon < 0 ? "" : spec.substring(colon + 1);
            Map<String, String> extras = new HashMap<>();
            if (sh != null) {
                extras.put("scene_instance_id", sh.instanceId);
                extras.put("scene_name", sh.scene.optString("name"));
                extras.put("scene_id", sh.scene.optString("id"));
            }
            extras.put("scene_value", value == null ? "" : value);
            switch (kind) {
                case "macro": case "block": {
                    Macro m = Store.byNameOrId(ctx,
                            Vars.substitute(ctx, arg, extras).trim());
                    if (m != null) Engine.execute(ctx, m);
                    else toast(ctx, t(ctx, "Macro not found: ",
                            "ماکرو پیدا نشد: ") + arg);
                    break;
                }
                case "setvar": {
                    int eq = arg.indexOf('=');
                    if (eq > 0)
                        Vars.setPath(ctx, arg.substring(0, eq).trim(),
                                Vars.substitute(ctx,
                                        arg.substring(eq + 1), extras));
                    break;
                }
                case "togglevar": {
                    String var = arg.trim();
                    boolean cur = truthy(Vars.getPath(ctx, var));
                    Vars.setPath(ctx, var, cur ? "false" : "true");
                    break;
                }
                case "incvar": case "decvar": {
                    String[] parts = arg.split(":", 2);
                    String var = parts[0].trim();
                    double step = parts.length > 1
                            ? parseDouble(parts[1], 1) : 1;
                    if ("decvar".equals(kind)) step = -step;
                    double cur = parseDouble(Vars.getPath(ctx, var), 0);
                    Vars.setPath(ctx, var, trimNum(cur + step));
                    break;
                }
                case "scene":
                    showScene(ctx,
                            Vars.substitute(ctx, arg, extras).trim(),
                            sh == null ? "" : sh.instanceId);
                    break;
                case "hide":
                    hideScene(ctx,
                            Vars.substitute(ctx, arg, extras).trim());
                    break;
                case "toast":
                    toast(ctx, Vars.substitute(ctx, arg, extras));
                    break;
                case "event": {
                    String ev = arg.isEmpty() ? label
                            : Vars.substitute(ctx, arg, extras);
                    if (sh != null) {
                        String rv = sh.scene.optString("resultVar", "");
                        if (!rv.isEmpty()) Vars.set(ctx, rv, ev);
                        fireSceneEvent(sh, ev, item, value);
                    }
                    break;
                }
                case "open": {
                    Intent i = ctx.getPackageManager()
                            .getLaunchIntentForPackage(arg.trim());
                    if (i != null) {
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        ctx.startActivity(i);
                    }
                    break;
                }
                case "url": {
                    Intent i = new Intent(Intent.ACTION_VIEW,
                            Uri.parse(Vars.substitute(ctx, arg, extras)));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(i);
                    break;
                }
                default:
                    toast(ctx, t(ctx, "Unknown scene action: ",
                            "اکشن صحنه ناشناخته: ") + spec);
            }
        } catch (Exception e) {
            toast(ctx, String.valueOf(e.getMessage()));
        }
        if (sh != null) refreshShowing(ctx);
        return false;
    }

    static boolean truthy(String v) {
        if (v == null) return false;
        v = v.trim().toLowerCase(Locale.US);
        return v.equals("true") || v.equals("1") || v.equals("on")
                || v.equals("yes");
    }

    static double parseDouble(String s, double def) {
        try { return Double.parseDouble(s.trim()); }
        catch (Exception e) { return def; }
    }

    static String trimNum(double v) {
        return v == Math.floor(v) && Math.abs(v) < 1e15
                ? String.valueOf((long) v) : String.valueOf(v);
    }

    static void toast(Context ctx, String msg) {
        UI.post(() -> Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show());
    }

    static int parseColor(Object v, int def) {
        if (v instanceof Number) return ((Number) v).intValue();
        if (v instanceof String) {
            String s = ((String) v).trim();
            if (s.isEmpty()) return def;
            try { return Color.parseColor(s); }
            catch (Exception ignored) {}
            try { return (int) Long.parseLong(s); }
            catch (Exception ignored) {}
        }
        return def;
    }

    static String colorHex(int argb) {
        return String.format(Locale.US, "#%08X", argb);
    }

    // ==================================================================
    // Canvas: renders items at absolute logical-dp positions.
    // In editor mode children are inert and the editor handles touches.
    // ==================================================================

    static class SceneCanvas extends FrameLayout {
        final JSONObject scene;
        final Showing showing;       // null in editor preview w/o registry
        final boolean editor;
        final Map<String, View> viewsByItem = new LinkedHashMap<>();
        String selectedId;           // editor only
        private final Paint gridPaint = new Paint();
        private final Paint selPaint = new Paint();

        SceneCanvas(Context ctx, JSONObject scene, Showing showing,
                    boolean editor) {
            super(ctx);
            this.scene = scene;
            this.showing = showing;
            this.editor = editor;
            int bg = parseColor(scene.opt("bgColor"), 0xFF182028);
            GradientDrawable g = new GradientDrawable();
            g.setColor(bg);
            g.setCornerRadius(dp(ctx, scene.optInt("corner", 18)));
            setBackground(g);
            setClipToOutline(false);
            gridPaint.setColor(0x22FFFFFF);
            gridPaint.setStrokeWidth(1f);
            selPaint.setColor(0xFF4FC3F7);
            selPaint.setStyle(Paint.Style.STROKE);
            selPaint.setStrokeWidth(dp(ctx, 2));
            rebuild();
        }

        float scale() {
            int w = getWidth();
            if (w <= 0) w = dp(getContext(), scene.optInt("widthDp", 340));
            return w / (float) Math.max(1, scene.optInt("widthDp", 340));
        }

        /** Item font size scaled with the canvas, clamped 0.8-1.3. */
        float scaledText(int sp) {
            float density = getResources().getDisplayMetrics().density;
            float f = Math.max(0.8f, Math.min(1.3f, scale() / density));
            return sp * f;
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            layoutItems();
        }

        void rebuild() {
            removeAllViews();
            viewsByItem.clear();
            JSONArray its = items(scene);
            for (int i = 0; i < its.length(); i++) {
                JSONObject it = its.optJSONObject(i);
                if (it == null) continue;
                View v = buildItem(it);
                v.setTag(it);
                viewsByItem.put(it.optString("id"), v);
                addView(v);
            }
            layoutItems();
            refreshBindings();
        }

        void layoutItems() {
            // scale() is already px-per-logical-dp (widthPx/widthDp);
            // multiplying by density again made items 2-3.5x too big.
            float k = scale();
            for (Map.Entry<String, View> e : viewsByItem.entrySet()) {
                JSONObject it = (JSONObject) e.getValue().getTag();
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                        Math.max(1, Math.round(it.optInt("w", 100) * k)),
                        Math.max(1, Math.round(it.optInt("h", 40) * k)));
                lp.leftMargin = Math.round(it.optInt("x", 0) * k);
                lp.topMargin = Math.round(it.optInt("y", 0) * k);
                e.getValue().setLayoutParams(lp);
            }
            invalidate();
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            super.dispatchDraw(canvas);
            if (!editor) return;
            float k = scale();
            for (float x = 0; x < getWidth(); x += 20 * k)
                canvas.drawLine(x, 0, x, getHeight(), gridPaint);
            for (float y = 0; y < getHeight(); y += 20 * k)
                canvas.drawLine(0, y, getWidth(), y, gridPaint);
            View sel = selectedId == null ? null
                    : viewsByItem.get(selectedId);
            if (sel != null) {
                canvas.drawRect(sel.getLeft() - 2, sel.getTop() - 2,
                        sel.getRight() + 2, sel.getBottom() + 2, selPaint);
                // resize handle, bottom-right
                float hs = dp(getContext(), 14);
                Paint fill = new Paint();
                fill.setColor(0xFF4FC3F7);
                canvas.drawRect(sel.getRight() - hs, sel.getBottom() - hs,
                        sel.getRight(), sel.getBottom(), fill);
            }
        }

        Map<String, String> extras() {
            Map<String, String> ex = new HashMap<>();
            if (showing != null) {
                ex.put("scene_instance_id", showing.instanceId);
                ex.put("scene_name", scene.optString("name"));
                ex.put("scene_id", scene.optString("id"));
            } else {
                ex.put("scene_instance_id", "");
                ex.put("scene_name", scene.optString("name"));
            }
            return ex;
        }

        String sub(String text) {
            return Vars.substitute(getContext(),
                    text == null ? "" : text, extras());
        }

        int fg(JSONObject it) {
            int c = parseColor(it.opt("textColor"), 0);
            return c != 0 ? c
                    : parseColor(scene.opt("fgColor"), 0xFFEDF2F4);
        }

        Typeface typeface(JSONObject it) {
            String fam = it.optString("fontFamily", "");
            // v13: scene font setting when the item has no own font.
            Typeface base = fam.isEmpty()
                    ? V12Settings.typefaceFor(getContext(), "scene")
                    : Typeface.DEFAULT;
            if ("serif".equals(fam)) base = Typeface.SERIF;
            else if ("mono".equals(fam)) base = Typeface.MONOSPACE;
            else if ("sans".equals(fam)) base = Typeface.SANS_SERIF;
            else if (fam.startsWith("asset:")) {
                try {
                    base = Typeface.createFromAsset(getContext().getAssets(),
                            "fonts/" + fam.substring(6));
                } catch (Exception ignored) {}
            }
            int style = (it.optBoolean("bold") ? Typeface.BOLD : 0)
                    | (it.optBoolean("italic") ? Typeface.ITALIC : 0);
            return Typeface.create(base, style);
        }

        GradientDrawable itemBg(JSONObject it, int defColor) {
            int c = parseColor(it.opt("bgColor"), 0);
            GradientDrawable g = new GradientDrawable();
            g.setColor(c != 0 ? c : defColor);
            g.setCornerRadius(dp(getContext(), it.optInt("corner", 10)));
            return g;
        }

        int gravity(JSONObject it) {
            String a = it.optString("align", "center");
            int h = "start".equals(a) ? Gravity.START
                    : "end".equals(a) ? Gravity.END
                    : Gravity.CENTER_HORIZONTAL;
            return h | Gravity.CENTER_VERTICAL;
        }

        View buildItem(final JSONObject it) {
            Context ctx = getContext();
            String type = it.optString("type", "text");
            View v;
            switch (type) {
                case "button": {
                    Button b = new Button(ctx);
                    b.setMinWidth(0);
                    b.setMinimumWidth(0);
                    b.setMinHeight(0);
                    b.setMinimumHeight(0);
                    b.setAllCaps(false);
                    b.setText(sub(it.optString("text")));
                    b.setTextColor(fg(it));
                    b.setTextSize(scaledText(it.optInt("fontSize", 16)));
                    b.setTypeface(typeface(it));
                    SettingsExtras.Palette pal =
                            SettingsExtras.palette(ctx);
                    b.setBackground(itemBg(it, pal.accent));
                    if (parseColor(it.opt("textColor"), 0) == 0
                            && parseColor(it.opt("bgColor"), 0) == 0)
                        b.setTextColor(pal.onAccent());
                    v = b;
                    break;
                }
                case "input": {
                    EditText e = new EditText(ctx);
                    e.setHint(sub(it.optString("hint")));
                    e.setTextColor(fg(it));
                    e.setHintTextColor(
                            (fg(it) & 0x00FFFFFF) | 0x88000000);
                    e.setTextSize(scaledText(it.optInt("fontSize", 16)));
                    e.setTypeface(typeface(it));
                    e.setBackground(itemBg(it, 0x22FFFFFF));
                    e.setPadding(dp(ctx, 10), dp(ctx, 6),
                            dp(ctx, 10), dp(ctx, 6));
                    String var = it.optString("variable", "");
                    if (!var.isEmpty())
                        e.setText(Vars.getPath(ctx, var));
                    else e.setText(sub(it.optString("text")));
                    if (!editor) {
                        e.addTextChangedListener(new TextWatcher() {
                            public void beforeTextChanged(CharSequence s,
                                    int a, int b, int c) {}
                            public void onTextChanged(CharSequence s,
                                    int a, int b, int c) {}
                            public void afterTextChanged(Editable s) {
                                String var2 = it.optString("variable", "");
                                if (!var2.isEmpty()
                                        && !s.toString().equals(
                                                Vars.getPath(ctx, var2)))
                                    Vars.setPath(ctx, var2, s.toString());
                            }
                        });
                    }
                    v = e;
                    break;
                }
                case "toggle": case "checkbox": {
                    android.widget.CompoundButton cb =
                            "toggle".equals(type)
                                    ? new Switch(ctx) : new CheckBox(ctx);
                    cb.setText(sub(it.optString("text")));
                    cb.setTextColor(fg(it));
                    cb.setTextSize(scaledText(it.optInt("fontSize", 16)));
                    cb.setTypeface(typeface(it));
                    String var = it.optString("variable", "");
                    cb.setChecked(!var.isEmpty()
                            ? truthy(Vars.getPath(ctx, var))
                            : it.optBoolean("checked"));
                    if (!editor) {
                        cb.setOnCheckedChangeListener((btn, checked) -> {
                            String var2 = it.optString("variable", "");
                            if (!var2.isEmpty())
                                Vars.setPath(ctx, var2,
                                        checked ? "true" : "false");
                            itemTapped(it, checked ? "true" : "false");
                        });
                    }
                    v = cb;
                    break;
                }
                case "slider": {
                    LinearLayout box = new LinearLayout(ctx);
                    box.setOrientation(LinearLayout.VERTICAL);
                    TextView label = new TextView(ctx);
                    label.setTextColor(fg(it));
                    label.setTextSize(Math.max(11,
                            it.optInt("fontSize", 16) - 3));
                    label.setGravity(Gravity.CENTER);
                    SeekBar bar = new SeekBar(ctx);
                    double min = it.optDouble("min", 0);
                    double max = it.optDouble("max", 100);
                    double step = Math.max(0.0001, it.optDouble("step", 1));
                    int steps = Math.max(1,
                            (int) Math.round((max - min) / step));
                    bar.setMax(steps);
                    String var = it.optString("variable", "");
                    double cur = !var.isEmpty()
                            ? parseDouble(Vars.getPath(ctx, var), min)
                            : it.optDouble("value", min);
                    bar.setProgress(clampStep(cur, min, step, steps));
                    label.setText(sliderLabel(it, cur));
                    if (!editor) {
                        bar.setOnSeekBarChangeListener(
                                new SeekBar.OnSeekBarChangeListener() {
                            public void onProgressChanged(SeekBar sb,
                                    int p, boolean fromUser) {
                                double val = min + p * step;
                                label.setText(sliderLabel(it, val));
                                String var2 = it.optString("variable", "");
                                if (fromUser && !var2.isEmpty())
                                    Vars.setPath(ctx, var2, trimNum(val));
                            }
                            public void onStartTrackingTouch(SeekBar sb) {}
                            public void onStopTrackingTouch(SeekBar sb) {
                                double val = min + sb.getProgress() * step;
                                itemTapped(it, trimNum(val));
                            }
                        });
                    }
                    box.addView(label, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
                    box.addView(bar, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
                    v = box;
                    break;
                }
                case "progress": {
                    ProgressBar pb = new ProgressBar(ctx, null,
                            android.R.attr.progressBarStyleHorizontal);
                    double min = it.optDouble("min", 0);
                    double max = it.optDouble("max", 100);
                    String var = it.optString("variable", "");
                    double cur = !var.isEmpty()
                            ? parseDouble(Vars.getPath(ctx, var), min)
                            : it.optDouble("value", min);
                    pb.setMax(1000);
                    pb.setProgress(max <= min ? 0 : (int) Math.round(
                            1000 * (cur - min) / (max - min)));
                    v = pb;
                    break;
                }
                case "dropdown": {
                    Spinner sp = new Spinner(ctx);
                    List<String> opts = optionsOf(it);
                    ArrayAdapter<String> ad = new ArrayAdapter<>(ctx,
                            android.R.layout.simple_spinner_item, opts);
                    ad.setDropDownViewResource(
                            android.R.layout.simple_spinner_dropdown_item);
                    sp.setAdapter(ad);
                    String var = it.optString("variable", "");
                    String cur = var.isEmpty() ? ""
                            : Vars.getPath(ctx, var);
                    int idx = opts.indexOf(cur);
                    if (idx >= 0) sp.setSelection(idx);
                    sp.setBackground(itemBg(it, 0x22FFFFFF));
                    if (!editor) {
                        sp.setOnItemSelectedListener(
                                new AdapterView.OnItemSelectedListener() {
                            boolean first = true;
                            public void onItemSelected(AdapterView<?> p,
                                    View view, int pos, long id) {
                                if (first) { first = false; return; }
                                String val = opts.get(pos);
                                String var2 = it.optString("variable", "");
                                if (!var2.isEmpty())
                                    Vars.setPath(ctx, var2, val);
                                itemTapped(it, val);
                            }
                            public void onNothingSelected(AdapterView<?> p) {}
                        });
                    }
                    v = sp;
                    break;
                }
                case "image": case "icon": {
                    ImageView iv = new ImageView(ctx);
                    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    loadImage(iv, it);
                    int tint = parseColor(it.opt("textColor"), 0);
                    if ("icon".equals(type) && tint != 0)
                        iv.setColorFilter(tint);
                    if (parseColor(it.opt("bgColor"), 0) != 0)
                        iv.setBackground(itemBg(it, 0));
                    v = iv;
                    break;
                }
                case "shape": case "divider": {
                    View sv = new View(ctx);
                    SettingsExtras.Palette pal =
                            SettingsExtras.palette(ctx);
                    sv.setBackground(itemBg(it,
                            "divider".equals(type)
                                    ? fg(it) : pal.accent));
                    v = sv;
                    break;
                }
                case "spacer": {
                    v = new View(ctx);
                    break;
                }
                case "webview": {
                    WebView wv = new WebView(ctx);
                    wv.getSettings().setJavaScriptEnabled(true);
                    String url = sub(it.optString("text"));
                    if (url.startsWith("<"))
                        wv.loadDataWithBaseURL(null, url,
                                "text/html", "utf-8", null);
                    else if (!url.isEmpty()) wv.loadUrl(url);
                    v = wv;
                    break;
                }
                default: {   // text
                    TextView tv = new TextView(ctx);
                    tv.setText(sub(it.optString("text")));
                    tv.setTextColor(fg(it));
                    tv.setTextSize(scaledText(it.optInt("fontSize", 16)));
                    tv.setTypeface(typeface(it));
                    tv.setGravity(gravity(it));
                    if (parseColor(it.opt("bgColor"), 0) != 0)
                        tv.setBackground(itemBg(it, 0));
                    tv.setPadding(dp(ctx, 6), dp(ctx, 2),
                            dp(ctx, 6), dp(ctx, 2));
                    v = tv;
                    break;
                }
            }
            applyVisibility(it, v);
            if (editor) {
                v.setClickable(false);
                v.setFocusable(false);
                if (v instanceof ViewGroup) {
                    ViewGroup g = (ViewGroup) v;
                    for (int i = 0; i < g.getChildCount(); i++) {
                        g.getChildAt(i).setClickable(false);
                        g.getChildAt(i).setFocusable(false);
                    }
                }
            } else if (!"input".equals(type) && !"slider".equals(type)
                    && !"toggle".equals(type) && !"checkbox".equals(type)
                    && !"dropdown".equals(type)) {
                v.setOnClickListener(view -> itemTapped(it, ""));
                v.setOnLongClickListener(view -> {
                    String spec = it.optString("longAction", "none");
                    if (spec == null || spec.isEmpty()
                            || "none".equals(spec)) return false;
                    runAction(getContext(), showing, it, spec, "");
                    return true;
                });
            } else if ("input".equals(type)) {
                v.setOnLongClickListener(view -> {
                    String spec = it.optString("longAction", "none");
                    if (spec == null || spec.isEmpty()
                            || "none".equals(spec)) return false;
                    runAction(getContext(), showing, it, spec,
                            ((EditText) view).getText().toString());
                    return true;
                });
            }
            return v;
        }

        int clampStep(double cur, double min, double step, int steps) {
            int p = (int) Math.round((cur - min) / step);
            return Math.max(0, Math.min(steps, p));
        }

        String sliderLabel(JSONObject it, double val) {
            String base = sub(it.optString("text"));
            return (base.isEmpty() ? "" : base + " ") + trimNum(val);
        }

        List<String> optionsOf(JSONObject it) {
            List<String> out = new ArrayList<>();
            String var = it.optString("optionsVar", "");
            if (!var.isEmpty()) {
                String raw = Vars.getPath(getContext(), var);
                try {
                    JSONArray a = new JSONArray(raw);
                    for (int i = 0; i < a.length(); i++)
                        out.add(String.valueOf(a.opt(i)));
                    if (!out.isEmpty()) return out;
                } catch (Exception ignored) {}
                try {
                    JSONObject o = new JSONObject(raw);
                    java.util.Iterator<String> keys = o.keys();
                    while (keys.hasNext()) out.add(keys.next());
                    if (!out.isEmpty()) return out;
                } catch (Exception ignored) {}
            }
            for (String s : it.optString("options", "").split(","))
                if (!s.trim().isEmpty()) out.add(s.trim());
            if (out.isEmpty()) out.add("");
            return out;
        }

        void loadImage(final ImageView iv, JSONObject it) {
            Context ctx = getContext();
            String uri = sub(it.optString("imageUri", ""));
            String icon = it.optString("icon", "");
            if (!uri.isEmpty()) {
                if (uri.startsWith("http://") || uri.startsWith("https://")) {
                    new Thread(() -> {
                        try (InputStream in = new URL(uri).openStream()) {
                            Bitmap bmp = BitmapFactory.decodeStream(in);
                            if (bmp != null)
                                UI.post(() -> iv.setImageBitmap(bmp));
                        } catch (Exception ignored) {}
                    }, "v12-scene-img").start();
                    return;
                }
                try {
                    if (uri.startsWith("content://")
                            || uri.startsWith("file://")) {
                        iv.setImageURI(Uri.parse(uri));
                        return;
                    }
                    Bitmap bmp = BitmapFactory.decodeFile(uri);
                    if (bmp != null) { iv.setImageBitmap(bmp); return; }
                } catch (Exception ignored) {}
            }
            int res = icon.isEmpty() ? 0 : ctx.getResources()
                    .getIdentifier(icon, "drawable", ctx.getPackageName());
            if (res == 0)
                res = ctx.getResources().getIdentifier(
                        "ic_launcher", "drawable", ctx.getPackageName());
            if (res != 0) iv.setImageResource(res);
            else iv.setImageResource(android.R.drawable.ic_dialog_info);
        }

        void applyVisibility(JSONObject it, View v) {
            String var = it.optString("visibilityVar", "");
            if (var.isEmpty() || editor) {
                v.setVisibility(View.VISIBLE);
                return;
            }
            boolean on = truthy(Vars.getPath(getContext(), var));
            if (it.optBoolean("visibilityInvert")) on = !on;
            v.setVisibility(on ? View.VISIBLE : View.GONE);
        }

        void itemTapped(JSONObject it, String value) {
            Context ctx = getContext();
            String spec = it.optString("tapAction", "none");
            boolean closed = runAction(ctx, showing, it, spec, value);
            // Buttons with no explicit event still report the tap, like v9.
            if (!closed && showing != null
                    && (spec == null || spec.isEmpty()
                            || "none".equals(spec))
                    && "button".equals(it.optString("type"))) {
                String label = sub(it.optString("text"));
                String rv = showing.scene.optString("resultVar", "");
                if (!rv.isEmpty()) Vars.set(ctx, rv, label);
                fireSceneEvent(showing, label, it, value);
            }
            if (!closed && it.optBoolean("closeOnTap") && showing != null)
                closeShowing(showing, true);
        }

        /** Snapshot of everything that can change the rendering. */
        Map<String, String> bindingSnapshot() {
            Map<String, String> snap = new HashMap<>();
            JSONArray its = items(scene);
            for (int i = 0; i < its.length(); i++) {
                JSONObject it = its.optJSONObject(i);
                if (it == null) continue;
                String id = it.optString("id");
                String var = it.optString("variable", "");
                if (!var.isEmpty())
                    snap.put(id + ":var", Vars.getPath(getContext(), var));
                String vis = it.optString("visibilityVar", "");
                if (!vis.isEmpty())
                    snap.put(id + ":vis", Vars.getPath(getContext(), vis));
                String text = it.optString("text", "");
                if (text.contains("{"))
                    snap.put(id + ":text", sub(text));
            }
            return snap;
        }

        boolean bindingsChanged() {
            return !bindingSnapshot().equals(lastSnapshot);
        }

        private Map<String, String> lastSnapshot = new HashMap<>();

        /** Redraw bound values in place (keeps input focus where possible). */
        void refreshBindings() {
            lastSnapshot = bindingSnapshot();
            Context ctx = getContext();
            for (View v : viewsByItem.values()) {
                JSONObject it = (JSONObject) v.getTag();
                applyVisibility(it, v);
                String type = it.optString("type", "text");
                String var = it.optString("variable", "");
                switch (type) {
                    case "text": case "button":
                        if (v instanceof TextView)
                            ((TextView) v).setText(
                                    sub(it.optString("text")));
                        break;
                    case "toggle": case "checkbox":
                        if (!var.isEmpty()
                                && v instanceof android.widget.CompoundButton) {
                            android.widget.CompoundButton cb =
                                    (android.widget.CompoundButton) v;
                            boolean want = truthy(Vars.getPath(ctx, var));
                            if (cb.isChecked() != want) {
                                // Avoid re-firing the tap action on redraw.
                                cb.setOnCheckedChangeListener(null);
                                cb.setChecked(want);
                                if (!editor)
                                    cb.setOnCheckedChangeListener(
                                            (btn, checked) -> {
                                        String var2 = it.optString(
                                                "variable", "");
                                        if (!var2.isEmpty())
                                            Vars.setPath(ctx, var2,
                                                    checked ? "true"
                                                            : "false");
                                        itemTapped(it, checked
                                                ? "true" : "false");
                                    });
                            }
                        }
                        break;
                    case "slider":
                        if (!var.isEmpty() && v instanceof LinearLayout) {
                            LinearLayout box = (LinearLayout) v;
                            if (box.getChildCount() == 2
                                    && box.getChildAt(1) instanceof SeekBar
                                    && !box.getChildAt(1).isPressed()) {
                                double min = it.optDouble("min", 0);
                                double max = it.optDouble("max", 100);
                                double step = Math.max(0.0001,
                                        it.optDouble("step", 1));
                                int steps = Math.max(1, (int) Math.round(
                                        (max - min) / step));
                                double cur = parseDouble(
                                        Vars.getPath(ctx, var), min);
                                SeekBar bar = (SeekBar) box.getChildAt(1);
                                bar.setProgress(
                                        clampStep(cur, min, step, steps));
                                ((TextView) box.getChildAt(0)).setText(
                                        sliderLabel(it, cur));
                            }
                        }
                        break;
                    case "progress":
                        if (!var.isEmpty() && v instanceof ProgressBar) {
                            double min = it.optDouble("min", 0);
                            double max = it.optDouble("max", 100);
                            double cur = parseDouble(
                                    Vars.getPath(ctx, var), min);
                            ((ProgressBar) v).setProgress(max <= min ? 0
                                    : (int) Math.round(
                                            1000 * (cur - min) / (max - min)));
                        }
                        break;
                    case "input":
                        if (!var.isEmpty() && v instanceof EditText
                                && !v.hasFocus()) {
                            String want = Vars.getPath(ctx, var);
                            if (!want.equals(
                                    ((EditText) v).getText().toString()))
                                ((EditText) v).setText(want);
                        }
                        break;
                    case "dropdown":
                        if (!var.isEmpty() && v instanceof Spinner) {
                            List<String> opts = optionsOf(it);
                            int idx = opts.indexOf(Vars.getPath(ctx, var));
                            Spinner sp = (Spinner) v;
                            if (idx >= 0
                                    && sp.getSelectedItemPosition() != idx)
                                sp.setSelection(idx);
                        }
                        break;
                    default:
                        break;
                }
            }
        }
    }

    // ==================================================================
    // Editor activity: scene list + canvas editor
    // ==================================================================

    public static class SceneEditorActivity extends Activity {
        private JSONObject editing;
        private SceneCanvas canvas;
        private String selectedId;
        private LinearLayout root;
        private SettingsExtras.Palette pal;

        @Override protected void attachBaseContext(Context base) {
            super.attachBaseContext(SettingsExtras.wrapLocale(base));
        }

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            pal = SettingsExtras.palette(this);
            String id = getIntent().getStringExtra(EXTRA_SCENE_ID);
            if (id != null) {
                JSONObject s = byIdOrName(this, id);
                if (s != null) { editing = s; showEditor(); return; }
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
            root = new LinearLayout(this);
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

        private void showList() {
            LinearLayout content = scaffold(
                    t(this, "Scenes (multi-item)", "صحنه‌ها (چندآیتمی)"));
            content.addView(label(t(this,
                    "Free-form canvas scenes: add text, buttons, inputs, "
                            + "sliders and more, bind them to variables, "
                            + "show as overlay or activity.",
                    "صحنه‌های آزاد: متن، دکمه، ورودی، اسلایدر و بیشتر "
                            + "اضافه کنید، به متغیر وصل کنید و به‌صورت "
                            + "لایه یا صفحه نمایش دهید."),
                    13, pal.muted, false));
            for (JSONObject s : load(this)) {
                final JSONObject scene = s;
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
                card.addView(label(scene.optString("name"), 16,
                        pal.text, true));
                card.addView(label(scene.optString("mode", "overlay")
                        + " · " + items(scene).length() + " "
                        + t(this, "items", "آیتم")
                        + (isShowing(scene.optString("name"))
                                ? " · " + t(this, "showing", "در حال نمایش")
                                : ""),
                        12, pal.muted, false));
                Ui.ButtonBar row = new Ui.ButtonBar(this);
                row.addView(btn("▶ " + t(this, "Show", "نمایش"), true,
                        v -> showScene(this, scene.optString("id"))));
                row.addView(btn(t(this, "Hide", "پنهان"), false,
                        v -> { hideScene(this, scene.optString("name"));
                               showList(); }));
                row.addView(btn(t(this, "Edit", "ویرایش"), false,
                        v -> { editing = scene; showEditor(); }));
                row.addView(btn(t(this, "Duplicate", "کپی"), false,
                        v -> duplicate(scene)));
                row.addView(btn(t(this, "Delete", "حذف"), false,
                        v -> confirmDelete(scene)));
                card.addView(row);
                content.addView(card);
            }
            Ui.ButtonBar row = new Ui.ButtonBar(this);
            row.addView(btn("+ " + t(this, "New scene", "صحنه جدید"), true,
                    v -> {
                        editing = newScene(this, "");
                        seedStarter(editing);
                        showEditor();
                    }));
            row.addView(btn(t(this, "Import v9 scenes", "واردکردن صحنه‌های v9"),
                    false, v -> {
                        int n = importV9Scenes(this);
                        toast(this, n + " " + t(this,
                                "scene(s) imported", "صحنه وارد شد"));
                        showList();
                    }));
            row.addView(btn(t(this, "Import JSON", "واردکردن JSON"), false,
                    v -> importJsonDialog()));
            content.addView(row);
        }

        private void seedStarter(JSONObject s) {
            try {
                JSONArray its = items(s);
                JSONObject title = newItem("text", 20, 16);
                title.put("w", 300); title.put("text",
                        t(this, "My scene", "صحنه من"));
                title.put("fontSize", 22); title.put("bold", true);
                title.put("align", "start");
                its.put(title);
                JSONObject body = newItem("text", 20, 64);
                body.put("w", 300); body.put("h", 70);
                body.put("text", t(this,
                        "Battery {battery}% · {time}",
                        "باتری {battery}٪ · {time}"));
                body.put("align", "start");
                its.put(body);
                JSONObject ok = newItem("button", 20, 150);
                ok.put("w", 300); ok.put("text", t(this, "OK", "باشه"));
                ok.put("tapAction", "event:OK");
                ok.put("closeOnTap", true);
                its.put(ok);
                s.put("heightDp", 230);
            } catch (Exception ignored) {}
        }

        private void duplicate(JSONObject scene) {
            try {
                JSONObject copy = new JSONObject(scene.toString());
                copy.put("id", UUID.randomUUID().toString());
                copy.put("name", scene.optString("name") + " copy");
                JSONArray its = items(copy);
                for (int i = 0; i < its.length(); i++) {
                    JSONObject it = its.optJSONObject(i);
                    if (it != null)
                        it.put("id", UUID.randomUUID().toString());
                }
                saveScene(this, copy);
                showList();
            } catch (Exception ignored) {}
        }

        private void confirmDelete(JSONObject scene) {
            new AlertDialog.Builder(this)
                    .setTitle(t(this, "Delete scene?", "صحنه حذف شود؟"))
                    .setMessage(scene.optString("name"))
                    .setPositiveButton(t(this, "Delete", "حذف"), (d, w) -> {
                        hideScene(this, scene.optString("name"));
                        deleteScene(this, scene.optString("id"));
                        showList();
                    })
                    .setNegativeButton(t(this, "Cancel", "لغو"), null)
                    .show();
        }

        private void importJsonDialog() {
            EditText input = new EditText(this);
            input.setMinLines(5);
            input.setHint(t(this,
                    "Paste a v12 scene JSON or a MacroDroid "
                            + "CustomSceneAction JSON",
                    "JSON صحنه v12 یا اکشن صحنه MacroDroid را بچسبانید"));
            new AlertDialog.Builder(this)
                    .setTitle(t(this, "Import scene", "واردکردن صحنه"))
                    .setView(input)
                    .setPositiveButton(t(this, "Import", "وارد کن"),
                            (d, w) -> {
                                String id = importAndSave(this,
                                        input.getText().toString());
                                toast(this, id == null
                                        ? t(this, "Import failed",
                                                "واردکردن ناموفق بود")
                                        : t(this, "Scene imported",
                                                "صحنه وارد شد"));
                                showList();
                            })
                    .setNegativeButton(t(this, "Cancel", "لغو"), null)
                    .show();
        }

        // ---- canvas editor ----

        private void showEditor() {
            selectedId = null;
            LinearLayout content = scaffold(t(this, "Edit scene",
                    "ویرایش صحنه") + " · " + editing.optString("name"));
            content.addView(label(t(this,
                    "Drag to move · drag the corner to resize · "
                            + "tap to select · long-press for properties",
                    "برای جابه‌جایی بکشید · گوشه را برای تغییر اندازه "
                            + "بکشید · برای انتخاب لمس کنید · برای "
                            + "ویژگی‌ها نگه دارید"),
                    12, pal.muted, false));

            Ui.ButtonBar tools = new Ui.ButtonBar(this);
            android.widget.HorizontalScrollView hsv =
                    new android.widget.HorizontalScrollView(this);
            hsv.addView(tools);
            content.addView(hsv);
            tools.addView(btn("+ " + t(this, "Add item", "افزودن آیتم"),
                    true, v -> addItemDialog()));
            tools.addView(btn(t(this, "Properties", "ویژگی‌ها"), false,
                    v -> {
                        JSONObject it = selectedItem();
                        if (it != null) itemPropsDialog(it);
                        else toast(this, t(this, "Select an item first",
                                "اول یک آیتم انتخاب کنید"));
                    }));
            tools.addView(btn(t(this, "Duplicate", "کپی"), false,
                    v -> duplicateItem()));
            tools.addView(btn(t(this, "Bring to front", "بیاور جلو"), false,
                    v -> bringToFront()));
            tools.addView(btn(t(this, "Delete item", "حذف آیتم"), false,
                    v -> deleteItem()));
            tools.addView(btn(t(this, "Scene settings", "تنظیمات صحنه"),
                    false, v -> sceneSettingsDialog()));
            tools.addView(btn("▶ " + t(this, "Preview", "پیش‌نمایش"),
                    false, v -> {
                        saveScene(this, editing);
                        showSceneObject(this, editing, "");
                    }));
            tools.addView(btn(t(this, "Save", "ذخیره"), true, v -> {
                saveScene(this, editing);
                toast(this, t(this, "Scene saved", "صحنه ذخیره شد"));
                editing = null;
                showList();
            }));
            tools.addView(btn(t(this, "Back", "بازگشت"), false,
                    v -> onBackPressed()));

            int screenW = getResources().getDisplayMetrics().widthPixels;
            int canvasW = Math.min(screenW - dp(this, 24),
                    Ui.cappedWidth(this, 560));
            int canvasH = Math.round(canvasW
                    * (float) editing.optInt("heightDp", 480)
                    / Math.max(1, editing.optInt("widthDp", 340)));
            int maxCanvasH = Ui.cappedHeight(this, 10000, 0.62f);
            if (canvasH > maxCanvasH) {
                canvasH = maxCanvasH;
                canvasW = Math.round(canvasH
                        * (float) editing.optInt("widthDp", 340)
                        / Math.max(1, editing.optInt("heightDp", 480)));
            }
            canvas = new SceneCanvas(this, editing, null, true);
            canvas.setLayoutParams(new LinearLayout.LayoutParams(
                    canvasW, canvasH));
            attachCanvasTouch();
            content.addView(canvas);
            content.addView(label(t(this, "Items (tap to select):",
                    "آیتم‌ها (برای انتخاب لمس کنید):"), 13, pal.muted, false));
            JSONArray its = items(editing);
            for (int i = 0; i < its.length(); i++) {
                JSONObject it = its.optJSONObject(i);
                if (it == null) continue;
                final JSONObject item = it;
                TextView row = label((i + 1) + ". "
                        + it.optString("type") + " · "
                        + it.optString("text")
                        + (it.optString("variable", "").isEmpty() ? ""
                                : " · {" + it.optString("variable") + "}")
                        + " · " + it.optInt("x") + "," + it.optInt("y")
                        + " " + it.optInt("w") + "×" + it.optInt("h"),
                        13, it.optString("id").equals(selectedId)
                                ? pal.accent : pal.text, false);
                row.setOnClickListener(v -> select(item.optString("id")));
                content.addView(row);
            }
        }

        private void select(String id) {
            selectedId = id;
            if (canvas != null) {
                canvas.selectedId = id;
                canvas.invalidate();
            }
        }

        private JSONObject selectedItem() {
            if (selectedId == null) return null;
            JSONArray its = items(editing);
            for (int i = 0; i < its.length(); i++) {
                JSONObject it = its.optJSONObject(i);
                if (it != null && selectedId.equals(it.optString("id")))
                    return it;
            }
            return null;
        }

        private void attachCanvasTouch() {
            final float[] start = new float[4];  // touchX, touchY, itemX, itemY
            final boolean[] resizing = {false};
            final long[] downAt = {0};
            canvas.setOnTouchListener((view, ev) -> {
                float k = canvas.scale(); // already px per logical dp
                float lx = ev.getX() / k;   // logical dp
                float ly = ev.getY() / k;
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN: {
                        downAt[0] = System.currentTimeMillis();
                        JSONObject hit = hitItem(lx, ly);
                        if (hit == null) {
                            select(null);
                            return true;
                        }
                        select(hit.optString("id"));
                        float hx = hit.optInt("x") + hit.optInt("w");
                        float hy = hit.optInt("y") + hit.optInt("h");
                        resizing[0] = Math.abs(lx - hx) < 28
                                && Math.abs(ly - hy) < 28;
                        start[0] = lx; start[1] = ly;
                        start[2] = resizing[0] ? hit.optInt("w")
                                : hit.optInt("x");
                        start[3] = resizing[0] ? hit.optInt("h")
                                : hit.optInt("y");
                        return true;
                    }
                    case MotionEvent.ACTION_MOVE: {
                        JSONObject it = selectedItem();
                        if (it == null) return true;
                        try {
                            if (resizing[0]) {
                                it.put("w", Math.max(16, snap(
                                        start[2] + (lx - start[0]))));
                                it.put("h", Math.max(12, snap(
                                        start[3] + (ly - start[1]))));
                            } else {
                                it.put("x", clamp(snap(
                                        start[2] + (lx - start[0])),
                                        0, editing.optInt("widthDp", 340)
                                                - 16));
                                it.put("y", clamp(snap(
                                        start[3] + (ly - start[1])),
                                        0, editing.optInt("heightDp", 480)
                                                - 12));
                            }
                        } catch (Exception ignored) {}
                        canvas.layoutItems();
                        return true;
                    }
                    case MotionEvent.ACTION_UP: {
                        boolean longPress =
                                System.currentTimeMillis() - downAt[0] > 550
                                        && Math.abs(lx - start[0]) < 8
                                        && Math.abs(ly - start[1]) < 8;
                        JSONObject it = selectedItem();
                        if (longPress && it != null) itemPropsDialog(it);
                        else showEditorKeepSelection();
                        return true;
                    }
                    default:
                        return true;
                }
            });
        }

        private void showEditorKeepSelection() {
            String keep = selectedId;
            showEditor();
            select(keep);
        }

        private int snap(float v) {
            return Math.round(v / 4f) * 4;
        }

        private int clamp(int v, int lo, int hi) {
            return Math.max(lo, Math.min(hi, v));
        }

        private JSONObject hitItem(float lx, float ly) {
            JSONArray its = items(editing);
            for (int i = its.length() - 1; i >= 0; i--) {
                JSONObject it = its.optJSONObject(i);
                if (it == null) continue;
                if (lx >= it.optInt("x") && lx <= it.optInt("x")
                                + it.optInt("w")
                        && ly >= it.optInt("y") && ly <= it.optInt("y")
                                + it.optInt("h"))
                    return it;
            }
            return null;
        }

        private void addItemDialog() {
            String[] labels = new String[ITEM_TYPES.length];
            for (int i = 0; i < ITEM_TYPES.length; i++)
                labels[i] = typeLabel(ITEM_TYPES[i]);
            new AlertDialog.Builder(this)
                    .setTitle(t(this, "Add item", "افزودن آیتم"))
                    .setItems(labels, (d, which) -> {
                        String type = ITEM_TYPES[which];
                        int n = items(editing).length();
                        JSONObject it = newItem(type,
                                20 + (n % 5) * 12, 20 + (n % 8) * 16);
                        try {
                            if ("input".equals(type))
                                it.put("hint", t(this, "Type here",
                                        "اینجا بنویسید"));
                            if ("dropdown".equals(type))
                                it.put("options", "One,Two,Three");
                        } catch (Exception ignored) {}
                        items(editing).put(it);
                        selectedId = it.optString("id");
                        showEditorKeepSelection();
                    })
                    .show();
        }

        private String typeLabel(String type) {
            switch (type) {
                case "text": return t(this, "Text", "متن");
                case "button": return t(this, "Button", "دکمه");
                case "image": return t(this, "Image", "تصویر");
                case "icon": return t(this, "Icon", "آیکن");
                case "toggle": return t(this, "Toggle (switch)", "کلید");
                case "checkbox": return t(this, "Checkbox", "چک‌باکس");
                case "slider": return t(this, "Slider", "اسلایدر");
                case "input": return t(this, "Input field", "ورودی متن");
                case "shape": return t(this, "Shape", "شکل");
                case "divider": return t(this, "Divider", "جداکننده");
                case "spacer": return t(this, "Spacer", "فاصله");
                case "progress": return t(this, "Progress bar", "نوار پیشرفت");
                case "dropdown": return t(this, "Dropdown", "فهرست کشویی");
                case "webview": return t(this, "Web view", "نمایش وب");
                default: return type;
            }
        }

        private void duplicateItem() {
            JSONObject it = selectedItem();
            if (it == null) return;
            try {
                JSONObject copy = new JSONObject(it.toString());
                copy.put("id", UUID.randomUUID().toString());
                copy.put("x", it.optInt("x") + 16);
                copy.put("y", it.optInt("y") + 16);
                items(editing).put(copy);
                selectedId = copy.optString("id");
                showEditorKeepSelection();
            } catch (Exception ignored) {}
        }

        private void bringToFront() {
            JSONObject it = selectedItem();
            if (it == null) return;
            JSONArray its = items(editing);
            JSONArray next = new JSONArray();
            for (int i = 0; i < its.length(); i++) {
                JSONObject o = its.optJSONObject(i);
                if (o != null && o != it) next.put(o);
            }
            next.put(it);
            try { editing.put("items", next); } catch (Exception ignored) {}
            showEditorKeepSelection();
        }

        private void deleteItem() {
            JSONObject it = selectedItem();
            if (it == null) return;
            JSONArray its = items(editing);
            JSONArray next = new JSONArray();
            for (int i = 0; i < its.length(); i++) {
                JSONObject o = its.optJSONObject(i);
                if (o != null && o != it) next.put(o);
            }
            try { editing.put("items", next); } catch (Exception ignored) {}
            selectedId = null;
            showEditor();
        }

        // ---- property forms ----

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

        private CheckBox formCheck(LinearLayout box, String label,
                                   boolean value) {
            CheckBox c = new CheckBox(this);
            c.setText(label);
            c.setTextColor(pal.text);
            c.setChecked(value);
            box.addView(c);
            return c;
        }

        private Spinner formSpinner(LinearLayout box, String label,
                                    String[] values, String current) {
            box.addView(label(label, 12, pal.muted, false));
            Spinner sp = new Spinner(this);
            sp.setAdapter(new ArrayAdapter<>(this,
                    android.R.layout.simple_spinner_item, values));
            for (int i = 0; i < values.length; i++)
                if (values[i].equals(current)) sp.setSelection(i);
            box.addView(sp);
            return sp;
        }

        private LinearLayout formBox() {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(this, 16), dp(this, 8),
                    dp(this, 16), dp(this, 8));
            return box;
        }

        private ScrollView scroll(LinearLayout box) {
            ScrollView sv = new ScrollView(this);
            sv.addView(box);
            return sv;
        }

        private void itemPropsDialog(final JSONObject it) {
            LinearLayout box = formBox();
            box.addView(label(typeLabel(it.optString("type")) + " · "
                    + it.optString("id").substring(0,
                            Math.min(8, it.optString("id").length())),
                    14, pal.text, true));
            final EditText text = formField(box,
                    t(this, "Text (magic text ok)", "متن (متن جادویی)"),
                    it.optString("text"), false);
            final EditText hint = formField(box,
                    t(this, "Hint (input)", "راهنما (ورودی)"),
                    it.optString("hint"), false);
            final EditText icon = formField(box,
                    t(this, "Icon drawable name", "نام آیکن"),
                    it.optString("icon"), false);
            final EditText imageUri = formField(box,
                    t(this, "Image URI / path / URL", "نشانی تصویر"),
                    it.optString("imageUri"), false);
            final EditText variable = formField(box,
                    t(this, "Bound variable", "متغیر متصل"),
                    it.optString("variable"), false);
            final EditText visVar = formField(box,
                    t(this, "Visibility variable", "متغیر نمایش"),
                    it.optString("visibilityVar"), false);
            final CheckBox visInvert = formCheck(box,
                    t(this, "Invert visibility", "برعکس‌کردن نمایش"),
                    it.optBoolean("visibilityInvert"));
            LinearLayout geo = new LinearLayout(this);
            geo.setOrientation(LinearLayout.HORIZONTAL);
            box.addView(geo);
            final EditText fx = formField(geo, "x",
                    String.valueOf(it.optInt("x")), true);
            final EditText fy = formField(geo, "y",
                    String.valueOf(it.optInt("y")), true);
            final EditText fw = formField(geo, "w",
                    String.valueOf(it.optInt("w")), true);
            final EditText fh = formField(geo, "h",
                    String.valueOf(it.optInt("h")), true);
            final EditText fontSize = formField(box,
                    t(this, "Font size (sp)", "اندازه قلم"),
                    String.valueOf(it.optInt("fontSize", 16)), true);
            final Spinner fontFamily = formSpinner(box,
                    t(this, "Font family", "خانواده قلم"),
                    new String[]{"", "sans", "serif", "mono"},
                    it.optString("fontFamily", ""));
            final CheckBox bold = formCheck(box,
                    t(this, "Bold", "درشت"), it.optBoolean("bold"));
            final CheckBox italic = formCheck(box,
                    t(this, "Italic", "کج"), it.optBoolean("italic"));
            final Spinner align = formSpinner(box,
                    t(this, "Alignment", "تراز"),
                    new String[]{"start", "center", "end"},
                    it.optString("align", "center"));
            int tc = parseColor(it.opt("textColor"), 0);
            int bc = parseColor(it.opt("bgColor"), 0);
            final EditText textColor = formField(box,
                    t(this, "Text colour #AARRGGBB (empty = inherit)",
                            "رنگ متن (خالی = پیش‌فرض)"),
                    tc == 0 ? "" : colorHex(tc), false);
            final EditText bgColor = formField(box,
                    t(this, "Background colour #AARRGGBB (empty = default)",
                            "رنگ پس‌زمینه (خالی = پیش‌فرض)"),
                    bc == 0 ? "" : colorHex(bc), false);
            final EditText corner = formField(box,
                    t(this, "Corner radius (dp)", "گردی گوشه"),
                    String.valueOf(it.optInt("corner", 10)), true);
            final EditText min = formField(box, "min",
                    trimNum(it.optDouble("min", 0)), true);
            final EditText max = formField(box, "max",
                    trimNum(it.optDouble("max", 100)), true);
            final EditText step = formField(box, "step",
                    trimNum(it.optDouble("step", 1)), true);
            final EditText options = formField(box,
                    t(this, "Dropdown options (comma separated)",
                            "گزینه‌های کشویی (با ویرگول)"),
                    it.optString("options"), false);
            final EditText tap = formField(box,
                    t(this, "Tap action (macro:name, setvar:v=1, "
                            + "togglevar:v, event:label, close, ...)",
                            "اکشن لمس"),
                    it.optString("tapAction", "none"), false);
            final EditText lng = formField(box,
                    t(this, "Long-press action", "اکشن نگه‌داشتن"),
                    it.optString("longAction", "none"), false);
            final CheckBox closeOnTap = formCheck(box,
                    t(this, "Close scene on tap", "بستن صحنه با لمس"),
                    it.optBoolean("closeOnTap"));
            // Macro picker chips fill the tap action.
            box.addView(label(t(this, "Tap runs macro:",
                    "لمس، ماکرو اجرا کند:"), 12, pal.muted, false));
            LinearLayout chips = new LinearLayout(this);
            chips.setOrientation(LinearLayout.VERTICAL);
            for (Macro m : Store.load(this)) {
                if ("block".equals(m.kind)) continue;
                final Macro macro = m;
                chips.addView(btn(m.name, false,
                        v -> tap.setText("macro:" + macro.id)));
            }
            box.addView(chips);

            new AlertDialog.Builder(this)
                    .setTitle(t(this, "Item properties", "ویژگی‌های آیتم"))
                    .setView(scroll(box))
                    .setPositiveButton(t(this, "Apply", "اعمال"), (d, w) -> {
                        try {
                            it.put("text", text.getText().toString());
                            it.put("hint", hint.getText().toString());
                            it.put("icon", icon.getText().toString().trim());
                            it.put("imageUri",
                                    imageUri.getText().toString().trim());
                            it.put("variable",
                                    variable.getText().toString().trim());
                            it.put("visibilityVar",
                                    visVar.getText().toString().trim());
                            it.put("visibilityInvert", visInvert.isChecked());
                            it.put("x", (int) parseDouble(
                                    fx.getText().toString(), it.optInt("x")));
                            it.put("y", (int) parseDouble(
                                    fy.getText().toString(), it.optInt("y")));
                            it.put("w", Math.max(12, (int) parseDouble(
                                    fw.getText().toString(), it.optInt("w"))));
                            it.put("h", Math.max(8, (int) parseDouble(
                                    fh.getText().toString(), it.optInt("h"))));
                            it.put("fontSize", Math.max(8, (int) parseDouble(
                                    fontSize.getText().toString(), 16)));
                            it.put("fontFamily", String.valueOf(
                                    fontFamily.getSelectedItem()));
                            it.put("bold", bold.isChecked());
                            it.put("italic", italic.isChecked());
                            it.put("align", String.valueOf(
                                    align.getSelectedItem()));
                            it.put("textColor", parseColor(
                                    textColor.getText().toString(), 0));
                            it.put("bgColor", parseColor(
                                    bgColor.getText().toString(), 0));
                            it.put("corner", (int) parseDouble(
                                    corner.getText().toString(), 10));
                            it.put("min", parseDouble(
                                    min.getText().toString(), 0));
                            it.put("max", parseDouble(
                                    max.getText().toString(), 100));
                            it.put("step", parseDouble(
                                    step.getText().toString(), 1));
                            it.put("options", options.getText().toString());
                            it.put("tapAction", tap.getText().toString()
                                    .trim().isEmpty() ? "none"
                                    : tap.getText().toString().trim());
                            it.put("longAction", lng.getText().toString()
                                    .trim().isEmpty() ? "none"
                                    : lng.getText().toString().trim());
                            it.put("closeOnTap", closeOnTap.isChecked());
                        } catch (Exception ignored) {}
                        showEditorKeepSelection();
                    })
                    .setNegativeButton(t(this, "Cancel", "لغو"), null)
                    .show();
        }

        private void sceneSettingsDialog() {
            LinearLayout box = formBox();
            final EditText name = formField(box,
                    t(this, "Name", "نام"), editing.optString("name"), false);
            final Spinner mode = formSpinner(box,
                    t(this, "Display mode", "حالت نمایش"),
                    new String[]{"overlay", "activity", "dialog"},
                    editing.optString("mode", "overlay"));
            final EditText widthDp = formField(box,
                    t(this, "Canvas width (dp)", "پهنای بوم"),
                    String.valueOf(editing.optInt("widthDp", 340)), true);
            final EditText heightDp = formField(box,
                    t(this, "Canvas height (dp)", "بلندی بوم"),
                    String.valueOf(editing.optInt("heightDp", 480)), true);
            final EditText widthPct = formField(box,
                    t(this, "Width % of screen", "پهنا ٪ صفحه"),
                    String.valueOf(editing.optInt("widthPct", 92)), true);
            final EditText xPct = formField(box,
                    t(this, "Centre X % (overlay)", "مرکز X ٪"),
                    String.valueOf(editing.optInt("xPct", 50)), true);
            final EditText yPct = formField(box,
                    t(this, "Centre Y % (overlay)", "مرکز Y ٪"),
                    String.valueOf(editing.optInt("yPct", 50)), true);
            final EditText bg = formField(box,
                    t(this, "Background #AARRGGBB", "پس‌زمینه"),
                    colorHex(parseColor(editing.opt("bgColor"),
                            0xFF182028)), false);
            final EditText fg = formField(box,
                    t(this, "Foreground #AARRGGBB", "پیش‌زمینه"),
                    colorHex(parseColor(editing.opt("fgColor"),
                            0xFFEDF2F4)), false);
            final EditText dim = formField(box,
                    t(this, "Background dim %", "تیرگی پس‌زمینه ٪"),
                    String.valueOf(editing.optInt("dim", 45)), true);
            final EditText corner = formField(box,
                    t(this, "Corner radius (dp)", "گردی گوشه"),
                    String.valueOf(editing.optInt("corner", 18)), true);
            final CheckBox closeOutside = formCheck(box,
                    t(this, "Close on outside tap", "بستن با لمس بیرون"),
                    editing.optBoolean("closeOutside", true));
            final EditText autoDismiss = formField(box,
                    t(this, "Auto-dismiss seconds (0 = off)",
                            "بستن خودکار (ثانیه، ۰ = خاموش)"),
                    String.valueOf(editing.optInt("autoDismissSec", 0)),
                    true);
            final EditText resultVar = formField(box,
                    t(this, "Result variable", "متغیر نتیجه"),
                    editing.optString("resultVar", "scene_result"), false);
            if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this))
                box.addView(btn(t(this,
                        "Grant overlay permission", "دادن مجوز لایه"),
                        false, v -> {
                            try {
                                startActivity(new Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:" + getPackageName())));
                            } catch (Exception ignored) {}
                        }));
            new AlertDialog.Builder(this)
                    .setTitle(t(this, "Scene settings", "تنظیمات صحنه"))
                    .setView(scroll(box))
                    .setPositiveButton(t(this, "Apply", "اعمال"), (d, w) -> {
                        try {
                            editing.put("name",
                                    name.getText().toString().trim()
                                            .isEmpty() ? "Scene"
                                            : name.getText().toString().trim());
                            editing.put("mode", String.valueOf(
                                    mode.getSelectedItem()));
                            editing.put("widthDp", Math.max(120,
                                    (int) parseDouble(
                                            widthDp.getText().toString(),
                                            340)));
                            editing.put("heightDp", Math.max(80,
                                    (int) parseDouble(
                                            heightDp.getText().toString(),
                                            480)));
                            editing.put("widthPct", clamp((int) parseDouble(
                                    widthPct.getText().toString(), 92),
                                    30, 100));
                            editing.put("xPct", clamp((int) parseDouble(
                                    xPct.getText().toString(), 50), 0, 100));
                            editing.put("yPct", clamp((int) parseDouble(
                                    yPct.getText().toString(), 50), 0, 100));
                            editing.put("bgColor", parseColor(
                                    bg.getText().toString(), 0xFF182028));
                            editing.put("fgColor", parseColor(
                                    fg.getText().toString(), 0xFFEDF2F4));
                            editing.put("dim", clamp((int) parseDouble(
                                    dim.getText().toString(), 45), 0, 90));
                            editing.put("corner", (int) parseDouble(
                                    corner.getText().toString(), 18));
                            editing.put("closeOutside",
                                    closeOutside.isChecked());
                            editing.put("autoDismissSec",
                                    Math.max(0, (int) parseDouble(
                                            autoDismiss.getText().toString(),
                                            0)));
                            editing.put("resultVar",
                                    resultVar.getText().toString().trim());
                        } catch (Exception ignored) {}
                        showEditorKeepSelection();
                    })
                    .setNegativeButton(t(this, "Cancel", "لغو"), null)
                    .show();
        }
    }

    // ==================================================================
    // Import mapping: reference scene schema -> v12 canvas scene.
    // Field names below are the interoperability inventory from the audit
    // (sceneDescription/sceneConfig/itemList/items, per-type
    // scene<Type>Config objects, ARGB int colours, variable bindings);
    // the conversion and layout maths are our own. The reference layout
    // is flow-based (vertical list, horizontal/grid/table containers), so
    // items are flattened onto the canvas: top-level items stack
    // vertically, horizontal children share the row width, grid/table
    // children wrap per row. Unsupported types (map, stopwatch, pager,
    // time/date pickers) become labelled text placeholders so nothing is
    // silently dropped. Repeating containers keep their first template
    // copy only (noted in the scene name suffix is avoided; see limits).
    // ==================================================================

    /** Import a v12 scene JSON, a bare scene object, or a reference
     *  CustomSceneAction / sceneDescription object. Saves and returns
     *  the new scene id, or null on failure. */
    public static String importAndSave(Context ctx, String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            JSONObject root = new JSONObject(json.trim());
            JSONObject scene = null;
            if (root.has("scenes")) {
                JSONArray arr = root.optJSONArray("scenes");
                String last = null;
                if (arr != null)
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o != null) last = saveScene(ctx,
                                normaliseOwnScene(ctx, o));
                    }
                return last;
            }
            if (root.has("items") && root.has("name"))
                scene = normaliseOwnScene(ctx, root);
            else
                scene = importMacroDroidScene(ctx, root);
            if (scene == null) return null;
            return saveScene(ctx, scene);
        } catch (Exception e) {
            return null;
        }
    }

    static JSONObject normaliseOwnScene(Context ctx, JSONObject o) {
        JSONObject s = newScene(ctx, o.optString("name", "Scene"));
        try {
            java.util.Iterator<String> keys = o.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                if (!"id".equals(k)) s.put(k, o.opt(k));
            }
            s.put("id", UUID.randomUUID().toString());
            JSONArray its = items(s);
            for (int i = 0; i < its.length(); i++) {
                JSONObject it = its.optJSONObject(i);
                if (it != null && it.optString("id").isEmpty())
                    it.put("id", UUID.randomUUID().toString());
            }
        } catch (Exception ignored) {}
        return s;
    }

    /** Convert a reference CustomSceneAction object (or its
     *  sceneDescription, or a shared-scene link) to a v12 scene.
     *  Returns null when there is no identifiable scene description. */
    public static JSONObject importMacroDroidScene(Context ctx,
                                                   JSONObject action) {
        if (action == null) return null;
        JSONObject desc = action.optJSONObject("sceneDescription");
        if (desc == null && action.has("sceneConfig")) desc = action;
        if (desc == null) {
            // Shared-scene link only: keep a named placeholder scene so
            // the reference is visible/editable instead of vanishing.
            String shared = action.optString("sharedSceneName", "");
            if (!shared.isEmpty()) {
                JSONObject s = newScene(ctx, shared);
                JSONObject it = newItem("text", 20, 20);
                try {
                    it.put("w", 300); it.put("h", 80);
                    it.put("text", t(ctx,
                            "Linked shared scene (not embedded): ",
                            "صحنه اشتراکی پیوندی (جاسازی نشده): ")
                            + shared);
                    it.put("align", "start");
                    items(s).put(it);
                    s.put("heightDp", 140);
                } catch (Exception ignored) {}
                return s;
            }
            return null;
        }
        JSONObject cfg = desc.optJSONObject("sceneConfig");
        if (cfg == null) cfg = new JSONObject();
        JSONObject s = newScene(ctx, cfg.optString("name", "Scene"));
        try {
            if (cfg.has("backgroundColor"))
                s.put("bgColor", parseColor(cfg.opt("backgroundColor"),
                        0xFF182028));
            if (cfg.has("foregroundColor"))
                s.put("fgColor", parseColor(cfg.opt("foregroundColor"),
                        0xFFEDF2F4));
            JSONObject disp = cfg.optJSONObject("displayOption");
            if (disp != null) {
                String kind = (disp.optString("type", "")
                        + " " + disp.optString("displayType", "")
                        + " " + disp.optString("mode", ""))
                        .toLowerCase(Locale.US);
                if (kind.contains("activit")) s.put("mode", "activity");
                else if (kind.contains("dialog")) s.put("mode", "dialog");
                else if (kind.contains("overlay")
                        || disp.has("instanceId")
                        || disp.has("widthValue"))
                    s.put("mode", "overlay");
                double wv = disp.optDouble("widthValue", 0);
                if (wv >= 30 && wv <= 100) s.put("widthPct", (int) wv);
                double xv = disp.optDouble("xValue", -1);
                double yv = disp.optDouble("yValue", -1);
                if (xv >= 0 && xv <= 100) s.put("xPct", (int) xv);
                if (yv >= 0 && yv <= 100) s.put("yPct", (int) yv);
                if (disp.has("instanceId"))
                    s.put("instanceId",
                            disp.optString("instanceId", ""));
            }
            JSONObject itemList = desc.optJSONObject("itemList");
            JSONArray src = itemList == null ? null
                    : itemList.optJSONArray("items");
            int[] cursor = {16};
            if (src != null)
                flattenItems(ctx, src, items(s), 16,
                        s.optInt("widthDp", 340) - 32, cursor);
            s.put("heightDp", Math.max(160, cursor[0] + 16));
        } catch (Exception ignored) {}
        return s;
    }

    /** Flatten flow-layout items onto the canvas. {@code cursor[0]} is
     *  the current y (dp); returns via cursor. */
    static void flattenItems(Context ctx, JSONArray src, JSONArray out,
                             int x, int width, int[] cursor) {
        for (int i = 0; i < src.length(); i++) {
            JSONObject item = src.optJSONObject(i);
            if (item == null) continue;
            String type = item.optString("type", "");
            JSONArray children = item.optJSONArray("children");
            JSONObject c = configOf(item, type);
            switch (type) {
                case "SceneVerticalLayout":
                    if (children != null)
                        flattenItems(ctx, children, out, x, width, cursor);
                    break;
                case "SceneHorizontalLayout": {
                    if (children == null || children.length() == 0) break;
                    int n = children.length();
                    int each = Math.max(40, (width - (n - 1) * 8) / n);
                    int rowTop = cursor[0];
                    int rowBottom = rowTop;
                    for (int j = 0; j < n; j++) {
                        JSONArray single = new JSONArray();
                        single.put(children.opt(j));
                        int[] cur = {rowTop};
                        flattenItems(ctx, single, out,
                                x + j * (each + 8), each, cur);
                        rowBottom = Math.max(rowBottom, cur[0]);
                    }
                    cursor[0] = rowBottom;
                    break;
                }
                case "SceneGridLayout": case "SceneTableLayout": {
                    if (children == null || children.length() == 0) break;
                    int cols = Math.max(1, c.optInt(
                            "SceneGridLayout".equals(type)
                                    ? "itemsPerRow" : "numColumns", 2));
                    int each = Math.max(40,
                            (width - (cols - 1) * 8) / cols);
                    for (int j = 0; j < children.length(); j += cols) {
                        int rowTop = cursor[0];
                        int rowBottom = rowTop;
                        for (int k2 = 0; k2 < cols
                                && j + k2 < children.length(); k2++) {
                            JSONArray single = new JSONArray();
                            single.put(children.opt(j + k2));
                            int[] cur = {rowTop};
                            flattenItems(ctx, single, out,
                                    x + k2 * (each + 8), each, cur);
                            rowBottom = Math.max(rowBottom, cur[0]);
                        }
                        cursor[0] = rowBottom;
                    }
                    break;
                }
                case "SceneHorizontalPager": {
                    JSONArray tabs = c.optJSONArray("tabs");
                    boolean done = false;
                    if (tabs != null)
                        for (int j = 0; j < tabs.length(); j++) {
                            JSONObject tab = tabs.optJSONObject(j);
                            if (tab == null) continue;
                            JSONArray tabKids =
                                    tab.optJSONArray("children");
                            if (tabKids != null && tabKids.length() > 0) {
                                JSONObject head = newItem("text", x,
                                        cursor[0]);
                                try {
                                    head.put("w", width); head.put("h", 32);
                                    head.put("text", tab.optString(
                                            "label", "Tab " + (j + 1)));
                                    head.put("bold", true);
                                    head.put("align", "start");
                                } catch (Exception ignored) {}
                                out.put(head);
                                cursor[0] += 40;
                                flattenItems(ctx, tabKids, out, x,
                                        width, cursor);
                                done = true;
                            }
                        }
                    if (!done) placeholder(out, x, width, cursor, type);
                    break;
                }
                default: {
                    JSONObject it = convertItem(ctx, type, c, x, width,
                            cursor[0]);
                    if (it != null) {
                        out.put(it);
                        cursor[0] += it.optInt("h", 40) + 8;
                    }
                    break;
                }
            }
        }
    }

    static void placeholder(JSONArray out, int x, int width,
                            int[] cursor, String type) {
        JSONObject it = newItem("text", x, cursor[0]);
        try {
            it.put("w", width); it.put("h", 44);
            it.put("text", "[" + type + "]");
            it.put("align", "start");
        } catch (Exception ignored) {}
        out.put(it);
        cursor[0] += 52;
    }

    static JSONObject configOf(JSONObject item, String type) {
        // scene<Type>Config naming, with the known irregular cases.
        String[] candidates = {
                "scene" + type.replaceFirst("^Scene", "") + "Config",
                "config"};
        if ("SceneDropDownSelection".equals(type))
            candidates = new String[]{"sceneDropDownConfig", "config"};
        if ("SceneDatePicker".equals(type))
            candidates = new String[]{"sceneCalendarConfig", "config"};
        for (String key : candidates) {
            JSONObject c = item.optJSONObject(key);
            if (c != null) return c;
        }
        // Fall back to any *Config object on the item.
        java.util.Iterator<String> keys = item.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            if (k.toLowerCase(Locale.US).endsWith("config")) {
                JSONObject c = item.optJSONObject(k);
                if (c != null) return c;
            }
        }
        return new JSONObject();
    }

    static String varNameOf(JSONObject c, String... fields) {
        for (String f : fields) {
            Object v = c.opt(f);
            if (v instanceof JSONObject) {
                String name = ((JSONObject) v).optString("varName", "");
                if (!name.isEmpty()) {
                    JSONArray keys =
                            ((JSONObject) v).optJSONArray("dictionaryKeys");
                    if (keys != null)
                        for (int i = 0; i < keys.length(); i++)
                            name += "." + keys.optString(i);
                    return name;
                }
            } else if (v instanceof String && !((String) v).isEmpty()) {
                return (String) v;
            }
        }
        return "";
    }

    /** buttonClickConfig.runnableItem {name,guid} -> macro:/block: spec.
     *  GUIDs are device-specific, so the name is used when present. */
    static String clickSpec(JSONObject c) {
        JSONObject click = c.optJSONObject("buttonClickConfig");
        if (click != null) {
            JSONObject run = click.optJSONObject("runnableItem");
            if (run != null) {
                String name = run.optString("name", "");
                if (!name.isEmpty())
                    return (run.optBoolean("isActionBlock")
                            ? "block:" : "macro:") + name;
            }
        }
        String var = varNameOf(c, "variableToUpdate");
        JSONObject upd = c.optJSONObject("variableUpdateValue");
        if (!var.isEmpty() && upd != null) {
            String kind = upd.optString("type", "");
            switch (kind) {
                case "IntIncrement": return "incvar:" + var;
                case "IntDecrement": return "decvar:" + var;
                case "BooleanValue":
                    return upd.optBoolean("isToggle")
                            ? "togglevar:" + var
                            : "setvar:" + var + "="
                                    + upd.optBoolean("label");
                case "StringValue": case "IntValue":
                    return "setvar:" + var + "=" + upd.optString("label");
                case "DecimalValue":
                    return "setvar:" + var + "="
                            + trimNum(upd.optDouble("value", 0));
                default:
                    return "event:" + var;
            }
        }
        return null;
    }

    static JSONObject convertItem(Context ctx, String type, JSONObject c,
                                  int x, int width, int y) {
        String own;
        switch (type) {
            case "SceneButton": own = "button"; break;
            case "SceneText": own = "text"; break;
            case "SceneEditText": own = "input"; break;
            case "SceneCheckBox": own = "checkbox"; break;
            case "SceneSwitch": own = "toggle"; break;
            case "SceneSlider": case "SceneVerticalSlider":
                own = "slider"; break;
            case "SceneDropDownSelection": case "SceneOptionSelector":
                own = "dropdown"; break;
            case "SceneImage": own = "image"; break;
            case "SceneIcon": own = "icon"; break;
            case "SceneHorizontalDivider": case "SceneVerticalDivider":
                own = "divider"; break;
            case "SceneSpacer": own = "spacer"; break;
            case "SceneProgressIndicator": own = "progress"; break;
            case "SceneWebView": own = "webview"; break;
            default: {
                // Map / stopwatch / time & date pickers / unknown:
                // labelled placeholder, config text preserved.
                JSONObject it = newItem("text", x, y);
                try {
                    it.put("w", width); it.put("h", 48);
                    String label = c.optString("text", "");
                    it.put("text", "[" + type + "]"
                            + (label.isEmpty() ? "" : " " + label));
                    it.put("align", "start");
                } catch (Exception ignored) {}
                return it;
            }
        }
        JSONObject it = newItem(own, x, y);
        try {
            int h = defaultSize(own)[1];
            if ("image".equals(own))
                h = Math.max(60, width * Math.max(5,
                        Math.min(100, c.optInt("height", 40))) / 100);
            if ("webview".equals(own)) h = 220;
            if ("icon".equals(own)) {
                int size = Math.max(24, Math.min(160,
                        c.optInt("size", 56)));
                it.put("w", Math.min(width, size));
                h = size;
            } else {
                it.put("w", width);
            }
            it.put("h", h);
            String text = c.optString("text", "");
            if ("input".equals(own)) {
                it.put("hint", c.optString("hintText", ""));
                it.put("text", "");
            } else if ("webview".equals(own)) {
                it.put("text", c.optString("url", ""));
            } else {
                it.put("text", text);
            }
            it.put("fontSize", (int) parseDouble(
                    c.optString("textSize",
                            c.optString("textSizeString", "16")), 16));
            if (c.has("textColor"))
                it.put("textColor", parseColor(c.opt("textColor"), 0));
            if (c.has("buttonColor"))
                it.put("bgColor", parseColor(c.opt("buttonColor"), 0));
            if (c.has("dividerColor"))
                it.put("bgColor", parseColor(c.opt("dividerColor"), 0));
            if (c.has("cornerRadius"))
                it.put("corner", c.optInt("cornerRadius", 10));
            it.put("bold", c.optBoolean("isBold", "button".equals(own)));
            it.put("italic", c.optBoolean("isItalic", false));
            String fam = c.optString("fontFamily", "");
            if (!fam.isEmpty()) it.put("fontFamily", fam);
            String align = c.optString("textAlignment",
                    c.optString("alignment", "")).toLowerCase(Locale.US);
            if (align.contains("start") || align.contains("left"))
                it.put("align", "start");
            else if (align.contains("end") || align.contains("right"))
                it.put("align", "end");
            else if (!align.isEmpty()) it.put("align", "center");
            // Variable bindings (two-way where the type supports it).
            String var = varNameOf(c, "stringVariable", "booleanVariable",
                    "numberVariable", "stringOutputVariable",
                    "dictionaryVariable");
            if (!var.isEmpty()) it.put("variable", var);
            String optionsVar = varNameOf(c, "arrayVariable");
            if (!optionsVar.isEmpty()) it.put("optionsVar", optionsVar);
            JSONObject vis = c.optJSONObject("visibilityVariable");
            if (vis != null && !vis.optString("varName", "").isEmpty()) {
                it.put("visibilityVar", vis.optString("varName"));
                it.put("visibilityInvert",
                        vis.optBoolean("inverted", false));
            }
            if ("slider".equals(own) || "progress".equals(own)) {
                it.put("min", parseDouble(c.optString("min", "0"), 0));
                it.put("max", parseDouble(c.optString("max", "100"), 100));
                it.put("step", parseDouble(
                        c.optString("stepSize", "1"), 1));
                it.put("value", parseDouble(
                        c.optString("current", "0"), 0));
            }
            if ("toggle".equals(own) || "checkbox".equals(own))
                it.put("checked", c.optBoolean("isChecked", false));
            if ("image".equals(own) || "icon".equals(own)) {
                JSONObject data = c.optJSONObject("image".equals(own)
                        ? "sceneImageData" : "sceneIconData");
                if (data != null) {
                    it.put("imageUri", data.optString("imageUri", ""));
                    String res = data.optString("imageResourceName", "");
                    if (!res.isEmpty()) it.put("icon", res);
                }
                if (c.has("tintColor"))
                    it.put("textColor", parseColor(c.opt("tintColor"), 0));
            }
            String spec = clickSpec(c);
            if (spec != null) it.put("tapAction", spec);
            else if ("button".equals(own))
                it.put("tapAction", "event:" + text);
            it.put("closeOnTap", c.optBoolean("closeSceneOnPress", false));
        } catch (Exception ignored) {}
        return it;
    }
}
