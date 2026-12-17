package com.mdauto;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * MDAuto v25 app-clone section (original MDAuto code, texts and
 * layout; MDAuto theme via {@link SettingsExtras#palette} and the
 * {@link V8Screens.Base} scaffold, bilingual t(en, fa)).
 *
 * Structure mirrors the reference clone app's structure as inventoried
 * in CLONE-SOURCE-SCAN.md: clone grid with drag-reorder and
 * drag-to-remove, add-clone picker with Hot / More Supported tabs and
 * multi-select, per-clone customization (label, icon
 * hue/saturation/lightness, badge, notification, per-app lock), and
 * settings sections for clone notifications, Privacy Locker
 * (pattern + fingerprint + re-lock interval + recovery contact),
 * customization defaults, auto shortcut, Quick Switch notification,
 * Lite Mode, FAQ, Feedback and About. Ads, VIP/billing and Firebase
 * from the reference are deliberately omitted; there is no clone
 * limit.
 *
 * The cloning mechanism is MDAuto's own in-app virtualization engine
 * ({@link VirtualClone}): the clone is virtual-installed inside
 * MDAuto (its APK is copied into MDAuto's private storage) and runs
 * inside MDAuto in a dedicated slot process with isolated data. It
 * is not installed as a separate system app and there is no system
 * install prompt. Limits are stated in the in-app FAQ.
 */
public final class AppClone {
    private AppClone() {}

    public static final String PREFS = "mdauto_clones";
    public static final String EXTRA_CLONE = "clone_pkg";
    private static final int QUICK_SWITCH_ID = 2401;

    private static final String[] HOT_PACKAGES = {
            "com.whatsapp", "com.instagram.android", "com.facebook.katana",
            "com.facebook.orca", "org.telegram.messenger",
            "org.telegram.messenger.web", "com.twitter.android",
            "com.zhiliaoapp.musically", "com.snapchat.android",
            "jp.naver.line.android", "com.discord", "com.spotify.music",
            "com.google.android.youtube", "com.netflix.mediaclient",
            "com.linkedin.android", "com.pinterest",
            "com.reddit.frontpage", "com.viber.voip",
            "org.thoughtcrime.securesms", "com.google.android.gm",
            "com.microsoft.teams", "us.zoom.videomeetings"};

    public static Intent intent(Context ctx) {
        // Explicit host component: when this is called from a
        // clone slot, ctx presents the guest package and a
        // plain Intent(ctx, ...) would carry that package,
        // which the system rejects as undeclared.
        Intent intent = new Intent();
        intent.setComponent(new android.content.ComponentName(
                "com.mdauto", CloneActivity.class.getName()));
        return intent;
    }

    private static SharedPreferences clonePrefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static boolean fa(Context ctx) {
        return "fa".equals(SettingsExtras.language(ctx));
    }

    private static String t(Context ctx, String en, String faText) {
        return fa(ctx) ? faText : en;
    }

    // ==================================================================
    // Clone records + settings storage
    // ==================================================================

    private static JSONArray loadRecordsRaw(Context ctx) {
        try {
            return new JSONArray(clonePrefs(ctx).getString("records", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    /**
     * Clone records for the list/grid, reconciled with the virtual
     * registry (files/virtual/registry.json) and any clone
     * meta.json on disk. v25's grid read only the SharedPreferences
     * records, so a clone that existed in the virtual space but
     * whose record was missing (lost prefs write, older version)
     * never appeared in the list and could not be run. Reconciling
     * here makes every registered clone show up, and persists the
     * merged list so it survives restarts.
     */
    static synchronized JSONArray loadRecords(Context ctx) {
        // v30: rotate any legacy suffixed clone key to an opaque
        // internal key (data preserved) before reading records, so
        // no package-like clone name can reach the UI.
        VirtualClone.migrateLegacyIdentity(ctx);
        JSONArray raw = loadRecordsRaw(ctx);
        java.util.LinkedHashMap<String, JSONObject> byClone =
                new java.util.LinkedHashMap<String, JSONObject>();
        for (int i = 0; i < raw.length(); i++) {
            JSONObject r = raw.optJSONObject(i);
            if (r == null) continue;
            String clone = r.optString("clone");
            if (clone.isEmpty() || byClone.containsKey(clone))
                continue;
            byClone.put(clone, r);
        }
        boolean changed = byClone.size() != raw.length();
        // Registry entries not in records.
        JSONArray registry = VirtualClone.loadRegistry(ctx);
        for (int i = 0; i < registry.length(); i++) {
            JSONObject reg = registry.optJSONObject(i);
            if (reg == null) continue;
            String clone = reg.optString("clone");
            if (clone.isEmpty() || byClone.containsKey(clone))
                continue;
            byClone.put(clone, recordFromRegistry(reg));
            changed = true;
        }
        // Clone dirs with meta.json but no registry entry.
        try {
            File clonesRoot = new File(
                    VirtualClone.virtualRoot(ctx), "clones");
            File[] dirs = clonesRoot.listFiles();
            if (dirs != null) for (File dir : dirs) {
                File meta = new File(dir, "meta.json");
                if (!meta.exists()
                        || !new File(dir, "apk/base.apk").exists())
                    continue;
                try {
                    JSONObject reg = new JSONObject(new String(
                            java.nio.file.Files.readAllBytes(
                                    meta.toPath()),
                            StandardCharsets.UTF_8));
                    String clone = reg.optString("clone");
                    if (clone.isEmpty()
                            || byClone.containsKey(clone)) continue;
                    byClone.put(clone, recordFromRegistry(reg));
                    changed = true;
                } catch (Exception ignored) {}
            }
        } catch (Throwable ignored) {}
        JSONArray out = new JSONArray();
        for (JSONObject r : byClone.values()) out.put(r);
        if (changed) saveRecords(ctx, out);
        return out;
    }

    private static JSONObject recordFromRegistry(JSONObject reg) {
        JSONObject r = new JSONObject();
        try {
            r.put("orig", reg.optString("orig"));
            r.put("clone", reg.optString("clone"));
            r.put("label", reg.optString("label",
                    reg.optString("orig")));
            r.put("origLabel", reg.optString("label",
                    reg.optString("orig")));
            r.put("hue", 0);
            r.put("sat", 100);
            r.put("light", 100);
            r.put("badge", true);
            r.put("notify", true);
            r.put("lock", false);
            r.put("number", reg.optInt("number", 1));
            r.put("lite", reg.optBoolean("lite", false));
            r.put("slot", reg.optInt("slot", 0));
            r.put("created", reg.optLong("installedAt",
                    System.currentTimeMillis()));
            r.put("installed", true);
            r.put("virtual", true);
            r.put("error", "");
            r.put("versionCode", reg.optInt("versionCode", 0));
        } catch (Exception ignored) {}
        return r;
    }

    /** Number of clones in the list (registry-reconciled). */
    public static int cloneCount(Context ctx) {
        return loadRecords(ctx).length();
    }

    static synchronized void saveRecords(Context ctx, JSONArray records) {
        clonePrefs(ctx).edit().putString("records", records.toString()).apply();
    }

    static JSONObject findRecord(Context ctx, String clonePkg) {
        JSONArray records = loadRecords(ctx);
        for (int i = 0; i < records.length(); i++) {
            JSONObject r = records.optJSONObject(i);
            if (r != null && clonePkg.equals(r.optString("clone")))
                return r;
        }
        return null;
    }

    static synchronized void updateRecord(Context ctx, JSONObject record) {
        JSONArray records = loadRecords(ctx);
        for (int i = 0; i < records.length(); i++) {
            JSONObject r = records.optJSONObject(i);
            if (r != null && record.optString("clone")
                    .equals(r.optString("clone"))) {
                try { records.put(i, record); } catch (Exception ignored) {}
                saveRecords(ctx, records);
                return;
            }
        }
        records.put(record);
        saveRecords(ctx, records);
    }

    static synchronized void removeRecord(Context ctx, String clonePkg) {
        JSONArray records = loadRecords(ctx);
        JSONArray kept = new JSONArray();
        for (int i = 0; i < records.length(); i++) {
            JSONObject r = records.optJSONObject(i);
            if (r != null && !clonePkg.equals(r.optString("clone")))
                kept.put(r);
        }
        saveRecords(ctx, kept);
    }

    static boolean settingBool(Context ctx, String key, boolean def) {
        return clonePrefs(ctx).getBoolean(key, def);
    }

    static void setSettingBool(Context ctx, String key, boolean value) {
        clonePrefs(ctx).edit().putBoolean(key, value).apply();
    }

    static boolean isInstalled(Context ctx, String pkg) {
        try {
            ctx.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** True when the clone is virtual-installed inside MDAuto. */
    static boolean cloneReady(Context ctx, String clonePkg) {
        return VirtualClone.isVirtualInstalled(ctx, clonePkg);
    }

    /** Clone ordinal for badge/label (1st, 2nd, ... clone of the
     *  same app). Stored as a plain number since v30; the internal
     *  key itself is opaque and carries no package name. */
    static int cloneNumber(JSONObject record) {
        return Math.max(1, record.optInt("number", 1));
    }

    // ==================================================================
    // Icon rendering (hue / saturation / lightness + badge)
    // ==================================================================

    static ColorMatrix iconMatrix(int hueDeg, int satPct, int lightPct) {
        ColorMatrix result = new ColorMatrix();
        if (hueDeg != 0) {
            double rad = Math.toRadians(hueDeg);
            double cos = Math.cos(rad), sin = Math.sin(rad);
            // Hue rotation matrix (YIQ approximation).
            float[] hue = {
                    (float) (0.299 + 0.701 * cos + 0.168 * sin),
                    (float) (0.587 - 0.587 * cos + 0.330 * sin),
                    (float) (0.114 - 0.114 * cos - 0.500 * sin), 0, 0,
                    (float) (0.299 - 0.299 * cos - 0.328 * sin),
                    (float) (0.587 + 0.413 * cos + 0.035 * sin),
                    (float) (0.114 - 0.114 * cos + 0.292 * sin), 0, 0,
                    (float) (0.299 - 0.300 * cos + 1.250 * sin),
                    (float) (0.587 - 0.588 * cos - 1.050 * sin),
                    (float) (0.114 + 0.886 * cos - 0.203 * sin), 0, 0,
                    0, 0, 0, 1, 0};
            result.postConcat(new ColorMatrix(hue));
        }
        if (satPct != 100) {
            ColorMatrix sat = new ColorMatrix();
            sat.setSaturation(satPct / 100f);
            result.postConcat(sat);
        }
        if (lightPct != 100) {
            float scale = lightPct < 100 ? lightPct / 100f : 1f;
            float offset = lightPct > 100 ? (lightPct - 100) * 1.28f : 0f;
            result.postConcat(new ColorMatrix(new float[]{
                    scale, 0, 0, 0, offset,
                    0, scale, 0, 0, offset,
                    0, 0, scale, 0, offset,
                    0, 0, 0, 1, 0}));
        }
        return result;
    }

    static Drawable appIcon(Context ctx, String pkg) {
        try {
            return ctx.getPackageManager().getApplicationIcon(pkg);
        } catch (Exception e) {
            return ctx.getPackageManager().getDefaultActivityIcon();
        }
    }

    static Bitmap shortcutBitmap(Context ctx, JSONObject record) {
        int size = 192;
        Bitmap bitmap = Bitmap.createBitmap(size, size,
                Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Drawable icon = appIcon(ctx, record.optString("orig"));
        icon.setBounds(0, 0, size, size);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColorFilter(new ColorMatrixColorFilter(iconMatrix(
                record.optInt("hue", 0), record.optInt("sat", 100),
                record.optInt("light", 100))));
        canvas.saveLayer(null, paint);
        icon.draw(canvas);
        canvas.restore();
        if (record.optBoolean("badge", true)) {
            SettingsExtras.Palette pal = SettingsExtras.palette(ctx);
            int r = size / 5;
            Paint badge = new Paint(Paint.ANTI_ALIAS_FLAG);
            badge.setColor(pal.accent);
            canvas.drawCircle(size - r, size - r, r, badge);
            Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
            text.setColor(pal.onAccent());
            text.setTextSize(r * 1.1f);
            text.setTextAlign(Paint.Align.CENTER);
            text.setFakeBoldText(true);
            String label = cloneNumber(record) > 1
                    ? String.valueOf(cloneNumber(record)) : "+";
            canvas.drawText(label, size - r,
                    size - r + r * 0.38f, text);
        }
        return bitmap;
    }

    // ==================================================================
    // Launch / lock / shortcut / quick switch
    // ==================================================================

    static boolean lockRequired(Context ctx, JSONObject record) {
        if (record == null) return false;
        if (!settingBool(ctx, "locker_enabled", false)) return false;
        if (!record.optBoolean("lock", false)) return false;
        if (clonePrefs(ctx).getString("locker_pattern", "").isEmpty())
            return false;
        int relockMin = clonePrefs(ctx).getInt("locker_relock_min", 0);
        if (relockMin <= 0) return true;
        long last = clonePrefs(ctx).getLong("last_unlock", 0);
        return System.currentTimeMillis() - last > relockMin * 60000L;
    }

    static void launchClone(final Context ctx, final String clonePkg) {
        launchCloneInternal(ctx, clonePkg, false, false);
    }

    /** Launch without the refresh check or the v42 DO-pattern
     *  pre-launch permission flow (used by that flow itself;
     *  launch always continues, granted or denied). */
    static void launchCloneDirect(final Context ctx,
                                  final String clonePkg) {
        launchCloneInternal(ctx, clonePkg, true, true);
    }

    private static void launchCloneInternal(
            final Context ctx, final String clonePkg,
            boolean skipRefresh, boolean skipPrompt) {
        if (!cloneReady(ctx, clonePkg)) {
            Toast.makeText(ctx, t(ctx,
                    "Clone is not in the virtual space yet",
                    "کلون هنوز داخل فضای مجازی نیست"),
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (!skipRefresh && VirtualClone.needsRefresh(ctx, clonePkg)) {
            // Original app was updated: refresh the virtual copy
            // (keeping clone data), then launch.
            Toast.makeText(ctx, t(ctx,
                    "Original app updated; refreshing clone…",
                    "برنامهٔ اصلی به‌روز شده؛ در حال تازه‌سازی کلون…"),
                    Toast.LENGTH_SHORT).show();
            new Thread(() -> {
                JSONObject record = findRecord(ctx, clonePkg);
                String error = null;
                try {
                    if (record != null)
                        virtualInstallRecord(ctx, record, null);
                } catch (Exception e) {
                    error = String.valueOf(e.getMessage());
                }
                final String err = error;
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (err != null)
                        Toast.makeText(ctx, err, Toast.LENGTH_LONG)
                                .show();
                    else launchCloneInternal(ctx, clonePkg,
                            true, skipPrompt);
                });
            }).start();
            return;
        }
        // v42 (reference pattern): pre-launch only for the forced
        // list (READ_PHONE_STATE), the one-time notification
        // request, or a legacy targetSdk<23 clone. A modern clone
        // requests its own permissions inside the clone through
        // the system dialog. Only from a real host activity; a
        // background context launches directly as before.
        if (!skipPrompt && ctx instanceof Activity) {
            try {
                JSONObject record = findRecord(ctx, clonePkg);
                String orig = record == null ? ""
                        : record.optString("orig");
                if (ClonePerms.needsPreLaunch(ctx, clonePkg, orig)) {
                    Intent prompt = new Intent(ctx,
                            ClonePerms.PreLaunchActivity.class);
                    prompt.putExtra(EXTRA_CLONE, clonePkg);
                    ctx.startActivity(prompt);
                    return;
                }
            } catch (Throwable ignored) {
                // Never block a launch on the permission check.
            }
        }
        startCloneActivity(ctx, clonePkg);
    }

    private static void startCloneActivity(Context ctx,
                                           String clonePkg) {
        try {
            VirtualClone.touchLaunch(ctx, clonePkg);
            Intent launch = VirtualClone.launchIntent(ctx, clonePkg);
            ctx.startActivity(launch);
        } catch (Exception e) {
            Toast.makeText(ctx, String.valueOf(e.getMessage()),
                    Toast.LENGTH_LONG).show();
        }
    }

    /** Entry point used by grid, shortcut and Quick Switch. */
    static void openClone(Context ctx, String clonePkg) {
        JSONObject record = findRecord(ctx, clonePkg);
        if (record != null && lockRequired(ctx, record)) {
            Intent lock = new Intent(ctx, LockActivity.class);
            lock.putExtra(EXTRA_CLONE, clonePkg);
            lock.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(lock);
        } else {
            launchClone(ctx, clonePkg);
        }
    }

    static void createShortcut(Context ctx, JSONObject record) {
        String clonePkg = record.optString("clone");
        if (Build.VERSION.SDK_INT < 26) {
            Toast.makeText(ctx, t(ctx,
                    "Pinned shortcuts need Android 8 or newer",
                    "میانبر سنجاق‌شده به اندروید ۸ یا بالاتر نیاز دارد"),
                    Toast.LENGTH_LONG).show();
            return;
        }
        try {
            ShortcutManager sm = ctx.getSystemService(ShortcutManager.class);
            if (sm == null || !sm.isRequestPinShortcutSupported()) {
                Toast.makeText(ctx, t(ctx,
                        "Launcher does not support pinned shortcuts",
                        "لانچر از میانبر سنجاق‌شده پشتیبانی نمی‌کند"),
                        Toast.LENGTH_LONG).show();
                return;
            }
            Intent launch = new Intent(ctx, LaunchActivity.class);
            launch.setAction(Intent.ACTION_VIEW);
            launch.putExtra(EXTRA_CLONE, clonePkg);
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            ShortcutInfo info = new ShortcutInfo.Builder(ctx, clonePkg)
                    .setShortLabel(record.optString("label",
                            record.optString("orig")))
                    .setIcon(Icon.createWithBitmap(
                            shortcutBitmap(ctx, record)))
                    .setIntent(launch)
                    .build();
            sm.requestPinShortcut(info, null);
        } catch (Exception e) {
            Toast.makeText(ctx, String.valueOf(e.getMessage()),
                    Toast.LENGTH_LONG).show();
        }
    }

    static void refreshQuickSwitch(Context ctx) {
        NotificationManager nm = (NotificationManager)
                ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (!settingBool(ctx, "set_quick_switch", false)) {
            nm.cancel(QUICK_SWITCH_ID);
            return;
        }
        String channel = "mdauto_clone_quick";
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(channel,
                    t(ctx, "Clone quick switch", "تعویض سریع کلون"),
                    NotificationManager.IMPORTANCE_LOW));
        }
        Intent open = intent(ctx);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent content = PendingIntent.getActivity(ctx, 2400, open,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(ctx, channel)
                : new Notification.Builder(ctx);
        builder.setSmallIcon(android.R.drawable.sym_def_app_icon)
                .setContentTitle(t(ctx, "Clone quick switch",
                        "تعویض سریع کلون"))
                .setContentText(t(ctx, "Tap to open clones",
                        "برای باز کردن کلون‌ها بزنید"))
                .setOngoing(true)
                .setContentIntent(content);
        JSONArray records = loadRecords(ctx);
        int actions = 0;
        for (int i = 0; i < records.length() && actions < 3; i++) {
            JSONObject r = records.optJSONObject(i);
            if (r == null || !cloneReady(ctx, r.optString("clone")))
                continue;
            Intent act = new Intent(ctx, ActionReceiver.class);
            act.putExtra(EXTRA_CLONE, r.optString("clone"));
            PendingIntent pi = PendingIntent.getBroadcast(ctx,
                    2410 + actions, act,
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | PendingIntent.FLAG_IMMUTABLE);
            builder.addAction(android.R.drawable.sym_def_app_icon,
                    r.optString("label"), pi);
            actions++;
        }
        try {
            nm.notify(QUICK_SWITCH_ID, builder.build());
        } catch (Exception ignored) {}
    }

    /** Legacy hook for the notification listener. Virtual clones
     *  post notifications as MDAuto itself, so per-clone muting
     *  cannot be applied by package; returns false. */
    public static boolean shouldMuteCloneNotification(Context ctx,
                                                      String pkg) {
        return false;
    }

    // ==================================================================
    // Clone creation (virtual install inside MDAuto)
    // ==================================================================

    interface Progress {
        void onProgress(String message);
        void onDone(String summary);
    }

    /** Internal key for a new clone: opaque slot key (v30), never
     *  derived from the package name, so the clone's package
     *  identity stays exactly the original app's everywhere. */
    private static String nextCloneId(Context ctx, String origPkg) {
        return VirtualClone.newCloneKey();
    }

    /** Next clone ordinal for this original package (badge/label). */
    private static int nextCloneNumber(Context ctx, String origPkg) {
        int max = 0;
        JSONArray records = loadRecords(ctx);
        for (int i = 0; i < records.length(); i++) {
            JSONObject r = records.optJSONObject(i);
            if (r != null && origPkg.equals(r.optString("orig")))
                max = Math.max(max, cloneNumber(r));
        }
        return max + 1;
    }

    /** Virtual-install (or refresh) one clone record: copy the
     *  original APK(s) into MDAuto's virtual space and register the
     *  clone. Clone data is kept on refresh. No system install. */
    static void virtualInstallRecord(Context ctx, JSONObject record,
            final Progress progress) throws Exception {
        int slot = record.optInt("slot", -1);
        if (slot < 0 || slot >= VirtualClone.SLOTS) {
            slot = VirtualClone.assignSlot(ctx, loadRecords(ctx));
            if (slot < 0)
                throw new Exception(t(ctx,
                        "All " + VirtualClone.SLOTS + " clone slots"
                                + " are used. Delete a clone first.",
                        "هر " + VirtualClone.SLOTS + " اسلات کلون پر"
                                + " است. اول یک کلون را حذف کنید."));
            record.put("slot", slot);
        }
        boolean lite = record.has("lite")
                ? record.optBoolean("lite", false)
                : settingBool(ctx, "set_lite", false);
        record.put("lite", lite);
        JSONObject entry = VirtualClone.virtualInstall(ctx,
                record.optString("orig"), record.optString("clone"),
                record.optString("label"), lite, slot,
                progress == null ? null
                        : message -> progress.onProgress(message));
        if (record.has("nativeRedirect")) {
            JSONObject reg = VirtualClone.findRegistry(ctx,
                    record.optString("clone"));
            if (reg != null) {
                reg.put("nativeRedirect",
                        record.optBoolean("nativeRedirect", true));
                VirtualClone.upsertRegistryPublic(ctx, reg);
            }
        }
        record.put("installed", true);
        record.put("virtual", true);
        record.put("updatePending", false);
        record.put("error", "");
        record.put("slot", entry.optInt("slot", slot));
        record.put("versionCode", entry.optInt("versionCode", 0));
        updateRecord(ctx, record);
    }

    /** Create clones for the given original packages on a background
     *  thread by virtual-installing them inside MDAuto. */
    static void createClones(final Activity activity,
            final List<String> origPkgs, final Progress progress) {
        final Context ctx = activity.getApplicationContext();
        new Thread(() -> {
            StringBuilder summary = new StringBuilder();
            int built = 0;
            for (String origPkg : origPkgs) {
                try {
                    PackageManager pm = ctx.getPackageManager();
                    ApplicationInfo ai = pm.getApplicationInfo(origPkg, 0);
                    String origLabel = String.valueOf(
                            pm.getApplicationLabel(ai));
                    String cloneId = nextCloneId(ctx, origPkg);
                    int number = nextCloneNumber(ctx, origPkg);
                    String suffix = clonePrefs(ctx).getString(
                            "set_label_suffix", "+");
                    String label = origLabel + suffix
                            + (number > 1 ? String.valueOf(number) : "");
                    JSONObject record = new JSONObject();
                    record.put("orig", origPkg);
                    record.put("clone", cloneId);
                    record.put("number", number);
                    record.put("label", label);
                    record.put("origLabel", origLabel);
                    record.put("hue", clonePrefs(ctx).getInt("set_hue", 0));
                    record.put("sat", clonePrefs(ctx).getInt("set_sat", 100));
                    record.put("light",
                            clonePrefs(ctx).getInt("set_light", 100));
                    record.put("badge", settingBool(ctx,
                            "set_badge_default", true));
                    record.put("notify", true);
                    record.put("nativeRedirect", true);
                    record.put("lock", false);
                    record.put("lite",
                            settingBool(ctx, "set_lite", false));
                    int newSlot = VirtualClone.assignSlot(ctx,
                            loadRecords(ctx));
                    if (newSlot < 0)
                        throw new Exception(t(ctx,
                                "All " + VirtualClone.SLOTS
                                        + " clone slots are used."
                                        + " Delete a clone first.",
                                "هر " + VirtualClone.SLOTS
                                        + " اسلات کلون پر است. اول"
                                        + " یک کلون را حذف کنید."));
                    record.put("slot", newSlot);
                    record.put("created", System.currentTimeMillis());
                    record.put("installed", false);
                    record.put("virtual", true);
                    record.put("error", "");
                    updateRecord(ctx, record);
                    if (progress != null)
                        progress.onProgress(t(ctx,
                                "Virtual-installing ", "نصب مجازی ")
                                + label + " …");
                    virtualInstallRecord(ctx, record, progress);
                    built++;
                    if (settingBool(ctx, "set_auto_shortcut", false)) {
                        new Handler(Looper.getMainLooper()).post(
                                () -> createShortcut(ctx, record));
                    }
                } catch (Exception e) {
                    summary.append(origPkg).append(": ")
                            .append(e.getMessage()).append('\n');
                }
            }
            final String done = summary.toString();
            final int builtCount = built;
            new Handler(Looper.getMainLooper()).post(() -> {
                refreshQuickSwitch(ctx);
                if (progress != null)
                    progress.onDone(builtCount + " " + t(ctx,
                            "clone(s) created inside MDAuto's virtual "
                                    + "space. No separate app was "
                                    + "installed.",
                            "کلون داخل فضای مجازی MDAuto ساخته شد. "
                                    + "برنامهٔ جداگانه‌ای نصب نشد.")
                            + (done.isEmpty() ? "" : "\n" + done));
            });
        }).start();
    }

    private static void deleteRecursively(File f) {
        VirtualClone.deleteRecursively(f);
    }

    public static class ActionReceiver extends BroadcastReceiver {
        @Override public void onReceive(final Context ctx,
                                        Intent intent) {
            final String clonePkg = intent.getStringExtra(EXTRA_CLONE);
            if (clonePkg == null) return;
            int delay = intent.getIntExtra("relaunch_delay_ms", 0);
            if (delay > 0) {
                // Used by the clone error screen retry: the slot
                // process kills itself, then we relaunch the clone.
                final Context appCtx = ctx.getApplicationContext();
                new Handler(Looper.getMainLooper()).postDelayed(
                        () -> openClone(appCtx, clonePkg), delay);
            } else {
                openClone(ctx, clonePkg);
            }
        }
    }

    /**
     * v38 (DO-alignment): package-change tracking, like the
     * reference engine's PackageChangeReceiver. When an original
     * app is updated, its clones are marked update-pending and the
     * change is written to each clone's general log; the existing
     * launch path then refreshes the virtual copy (keeping data)
     * before starting. When the original is removed, the clone
     * keeps its own virtual copy and the log says so.
     */
    public static class PackageChangeReceiver
            extends BroadcastReceiver {
        @Override public void onReceive(Context ctx, Intent intent) {
            try {
                if (intent == null || intent.getData() == null)
                    return;
                String pkg = intent.getData()
                        .getSchemeSpecificPart();
                if (pkg == null || pkg.equals(ctx.getPackageName()))
                    return;
                boolean replacing = intent.getBooleanExtra(
                        Intent.EXTRA_REPLACING, false);
                String action = intent.getAction();
                JSONArray records = loadRecords(ctx);
                for (int i = 0; i < records.length(); i++) {
                    JSONObject r = records.optJSONObject(i);
                    if (r == null || !pkg.equals(r.optString("orig")))
                        continue;
                    String cloneId = r.optString("clone");
                    if (Intent.ACTION_PACKAGE_REMOVED.equals(action)
                            && !replacing) {
                        CloneLogs.log(ctx, cloneId,
                                CloneLogs.GENERAL,
                                "Original app " + pkg + " was"
                                        + " uninstalled; the clone"
                                        + " keeps its virtual copy"
                                        + " and data inside MDAuto");
                    } else if (Intent.ACTION_PACKAGE_REPLACED
                                    .equals(action)
                            || (Intent.ACTION_PACKAGE_ADDED
                                            .equals(action)
                                    && replacing)) {
                        try {
                            r.put("updatePending", true);
                        } catch (Exception ignored) {}
                        updateRecord(ctx, r);
                        CloneLogs.log(ctx, cloneId,
                                CloneLogs.GENERAL,
                                "Original app " + pkg + " was"
                                        + " updated; the clone will"
                                        + " refresh its virtual copy"
                                        + " (data kept) on next"
                                        + " launch");
                    }
                }
            } catch (Throwable ignored) {}
        }
    }

    public static class LaunchActivity extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            String clonePkg = getIntent().getStringExtra(EXTRA_CLONE);
            if (clonePkg != null) openClone(this, clonePkg);
            finish();
        }
    }

    // ==================================================================
    // Shared UI helpers for clone screens
    // ==================================================================

    abstract static class CloneBase extends V8Screens.Base {
        /** Icon with hue/sat/light filter and optional badge. */
        FrameLayout cloneIcon(JSONObject record, int sizeDp) {
            FrameLayout frame = new FrameLayout(this);
            ImageView iv = new ImageView(this);
            // Prefer the icon saved at virtual-install time so the
            // clone keeps its icon even if the original is removed.
            java.io.File savedIcon = new java.io.File(
                    VirtualClone.cloneDir(this,
                            record.optString("clone")), "icon.png");
            // v27: a missing/corrupt saved icon (decodeFile -> null
            // or throws) falls back to the original app icon, then
            // to the default icon; it must never blank the cell.
            boolean iconSet = false;
            try {
                if (savedIcon.exists()) {
                    android.graphics.Bitmap bmp =
                            android.graphics.BitmapFactory.decodeFile(
                                    savedIcon.getAbsolutePath());
                    if (bmp != null) {
                        iv.setImageBitmap(bmp);
                        iconSet = true;
                    }
                }
            } catch (Throwable ignored) {}
            if (!iconSet) {
                try {
                    iv.setImageDrawable(appIcon(this,
                            record.optString("orig")));
                } catch (Throwable ignored) {
                    try {
                        iv.setImageDrawable(getPackageManager()
                                .getDefaultActivityIcon());
                    } catch (Throwable ignored2) {}
                }
            }
            iv.setColorFilter(new ColorMatrixColorFilter(iconMatrix(
                    record.optInt("hue", 0), record.optInt("sat", 100),
                    record.optInt("light", 100))));
            frame.addView(iv, new FrameLayout.LayoutParams(
                    dp(sizeDp), dp(sizeDp)));
            if (record.optBoolean("badge", true)) {
                TextView badge = text(cloneNumber(record) > 1
                        ? String.valueOf(cloneNumber(record)) : "+",
                        12, pal.onAccent(), true);
                badge.setGravity(Gravity.CENTER);
                badge.setBackground(rounded(pal.accent, 10));
                int badgeSize = dp(Math.max(18, sizeDp / 3));
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                        badgeSize, badgeSize);
                lp.gravity = Gravity.BOTTOM | Gravity.END;
                frame.addView(badge, lp);
            }
            return frame;
        }

        LinearLayout switchRow(String title, String desc, boolean checked,
                final java.util.function.Consumer<Boolean> onChange) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(6), 0, dp(6));
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(text(title, 15, pal.text, false));
            if (desc != null && !desc.isEmpty())
                texts.addView(text(desc, 12, pal.muted, false));
            row.addView(texts, Ui.weighted());
            Switch sw = new Switch(this);
            sw.setChecked(checked);
            sw.setOnCheckedChangeListener((v, isChecked) ->
                    onChange.accept(isChecked));
            row.addView(sw);
            return row;
        }

        LinearLayout navRow(String title, String desc,
                            View.OnClickListener click) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(10), 0, dp(10));
            row.setMinimumHeight(dp(48));
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(text(title, 15, pal.text, false));
            if (desc != null && !desc.isEmpty())
                texts.addView(text(desc, 12, pal.muted, false));
            row.addView(texts, Ui.weighted());
            TextView chevron = text(fa ? "‹" : "›", 22, pal.muted, false);
            row.addView(chevron);
            row.setOnClickListener(click);
            return row;
        }

        /** Slider row; value label updates live. */
        LinearLayout sliderRow(String title, int min, int max, int value,
                final java.util.function.IntConsumer onChange) {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.addView(text(title, 14, pal.text, false), Ui.weighted());
            final TextView valueView = text(String.valueOf(value), 14,
                    pal.accent, true);
            head.addView(valueView);
            box.addView(head);
            SeekBar seek = new SeekBar(this);
            seek.setMax(max - min);
            seek.setProgress(value - min);
            seek.setOnSeekBarChangeListener(
                    new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar s, int p,
                                              boolean fromUser) {
                    int v = min + p;
                    valueView.setText(String.valueOf(v));
                    if (fromUser) onChange.accept(v);
                }
                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
            });
            box.addView(seek);
            return box;
        }

        void editTextDialog(String title, String initial, int inputType,
                final java.util.function.Consumer<String> onSave) {
            EditText edit = new EditText(this);
            edit.setText(initial);
            edit.setInputType(inputType);
            edit.setSelection(edit.getText().length());
            new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setView(edit)
                    .setPositiveButton(t("Save", "ذخیره"),
                            (d, w) -> onSave.accept(
                                    edit.getText().toString()))
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }
    }

    // ==================================================================
    // Clone grid (home)
    // ==================================================================

    public static class CloneActivity extends CloneBase {
        private LinearLayout gridBox;
        private TextView removeBar;
        private TextView infoView;
        private TextView listTitle;

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            scaffold(t("App clone", "کلون برنامه‌ها"));
            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.addView(button(t("＋ Add clone", "＋ افزودن کلون"),
                    true, v -> startActivity(
                            new Intent(this, AddCloneActivity.class))));
            actions.addView(button(t("Settings", "تنظیمات"), false,
                    v -> startActivity(new Intent(this,
                            CloneSettingsActivity.class))));
            content.addView(actions);
            // v26: the cloned-apps list is the first thing on this
            // screen, with its own heading, so existing clones are
            // always visible and tappable to run.
            listTitle = sectionTitle("");
            content.addView(listTitle);
            removeBar = text(t("Drop here to remove", "برای حذف اینجا رها کنید"),
                    15, pal.onAccent(), true);
            removeBar.setGravity(Gravity.CENTER);
            removeBar.setBackground(rounded(pal.danger, 12));
            removeBar.setPadding(dp(12), dp(14), dp(12), dp(14));
            removeBar.setVisibility(View.GONE);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(Ui.CARD_GAP_DP);
            removeBar.setLayoutParams(rlp);
            removeBar.setOnDragListener((v, event) -> {
                if (event.getAction() == DragEvent.ACTION_DRAG_STARTED)
                    return true;
                if (event.getAction() == DragEvent.ACTION_DROP) {
                    String clonePkg = String.valueOf(event.getLocalState());
                    confirmRemove(clonePkg);
                    return true;
                }
                if (event.getAction() == DragEvent.ACTION_DRAG_ENDED)
                    removeBar.setVisibility(View.GONE);
                return true;
            });
            content.addView(removeBar);
            // v27: explicit layout params + visibility, and the grid
            // is added BEFORE the description card so the card can
            // never replace or cover the cloned-apps grid.
            gridBox = new LinearLayout(this);
            gridBox.setOrientation(LinearLayout.VERTICAL);
            gridBox.setVisibility(View.VISIBLE);
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            glp.bottomMargin = dp(Ui.CARD_GAP_DP);
            gridBox.setLayoutParams(glp);
            content.addView(gridBox);
            LinearLayout info = card();
            infoView = text("", 13, pal.muted, false);
            info.addView(infoView);
            content.addView(info);
        }

        @Override protected void onResume() {
            super.onResume();
            refresh();
            // v33: silent clone-process death (native crash /
            // system kill) leaves no Java crash; detect it here
            // from the stage breadcrumb + system exit record and
            // show it instead of a silent return to MDAuto.
            new Thread(() -> {
                final String[] death = VirtualClone
                        .checkCloneProcessDeaths(
                                getApplicationContext());
                if (death == null) return;
                runOnUiThread(() -> {
                    if (isFinishing()) return;
                    new android.app.AlertDialog.Builder(this)
                            .setTitle(death[1])
                            .setMessage(death[2]
                                    + "\n\nFull record is in this "
                                    + "clone's crash log. / "
                                    + "رکورد کامل در لاگ کرش این "
                                    + "کلون است.")
                            .setPositiveButton("OK", null)
                            .show();
                });
            }, "vclone-death-check").start();
        }

        private void refresh() {
            JSONArray records = loadRecords(this);
            listTitle.setText(t("Cloned apps (", "برنامه‌های کلون‌شده (")
                    + records.length() + ")");
            // v27: build the grid first (below), description text
            // last, so nothing in the description can blank the
            // grid; each cell is built in its own try/catch with a
            // visible fallback cell, so one bad icon/record can
            // never hide the whole cloned-apps list.
            gridBox.setVisibility(View.VISIBLE);
            gridBox.removeAllViews();
            if (records.length() == 0) {
                LinearLayout empty = card();
                empty.addView(text(t("No clones yet",
                        "هنوز کلونی نیست"), 16, pal.text, true));
                empty.addView(text(t(
                        "Tap \"Add clone\" and pick an app. You can "
                                + "clone the same app several times; "
                                + "there is no limit.",
                        "«افزودن کلون» را بزنید و یک برنامه انتخاب کنید. "
                                + "یک برنامه را چند بار هم می‌شود کلون کرد؛ "
                                + "محدودیتی نیست."), 13, pal.muted, false));
                empty.addView(button(t("＋ Add clone",
                        "＋ افزودن کلون"), true, v -> startActivity(
                        new Intent(this, AddCloneActivity.class))));
                gridBox.addView(empty);
                infoView.setText(t(
                    records.length() + " clone(s) inside MDAuto's "
                            + "virtual space. Each clone runs inside "
                            + "MDAuto with its own isolated data; no "
                            + "separate app is installed. Tap a clone "
                            + "to run it; long-press (or the ⋮ button) "
                            + "for its menu: logs, internet on/off, "
                            + "customize, shortcut, clear cache/data, "
                            + "delete.",
                    records.length() + " کلون داخل فضای مجازی MDAuto. "
                            + "هر کلون داخل خود MDAuto با داده‌های "
                            + "ایزولهٔ خودش اجرا می‌شود؛ برنامهٔ جداگانه‌ای "
                            + "نصب نمی‌شود. برای اجرا روی کلون بزنید؛ "
                            + "نگه داشتن (یا دکمهٔ ⋮) منوی آن را باز "
                            + "می‌کند: لاگ‌ها، قطع/وصل اینترنت، "
                            + "شخصی‌سازی، میانبر، پاک‌کردن کش/داده، حذف."));
                gridBox.requestLayout();
                return;
            }
            List<View> cells = new ArrayList<View>();
            for (int i = 0; i < records.length(); i++) {
                JSONObject r = records.optJSONObject(i);
                if (r == null) continue;
                try {
                    cells.add(cloneCell(r));
                } catch (Throwable cellError) {
                    // Never let one clone hide the rest of the list.
                    cells.add(fallbackCloneCell(r));
                }
            }
            gridBox.addView(Ui.grid(this, cells,
                    Ui.columnsFor(this, 88), false));
            infoView.setText(t(
                    records.length() + " clone(s) inside MDAuto's "
                            + "virtual space. Each clone runs inside "
                            + "MDAuto with its own isolated data; no "
                            + "separate app is installed. Tap a clone "
                            + "to run it; long-press (or the ⋮ button) "
                            + "for its menu: logs, internet on/off, "
                            + "customize, shortcut, clear cache/data, "
                            + "delete.",
                    records.length() + " کلون داخل فضای مجازی MDAuto. "
                            + "هر کلون داخل خود MDAuto با داده‌های "
                            + "ایزولهٔ خودش اجرا می‌شود؛ برنامهٔ جداگانه‌ای "
                            + "نصب نمی‌شود. برای اجرا روی کلون بزنید؛ "
                            + "نگه داشتن (یا دکمهٔ ⋮) منوی آن را باز "
                            + "می‌کند: لاگ‌ها، قطع/وصل اینترنت، "
                            + "شخصی‌سازی، میانبر، پاک‌کردن کش/داده، حذف."));
            gridBox.requestLayout();
            gridBox.invalidate();
        }

        /** Visible tappable cell used if normal cell building
         *  fails for one record (bad icon, missing fields, ...). */
        private View fallbackCloneCell(final JSONObject record) {
            final String clonePkg = record.optString("clone");
            LinearLayout cell = new LinearLayout(this);
            cell.setTag(clonePkg);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setBackground(rounded(pal.card, 14));
            cell.setPadding(dp(6), dp(10), dp(6), dp(10));
            cell.setMinimumHeight(dp(112));
            String name = record.optString("label");
            if (name.isEmpty()) name = record.optString("orig");
            if (name.isEmpty()) name = clonePkg;
            TextView label = Ui.ellipsize(
                    text(name, 13, pal.text, true), 2);
            label.setGravity(Gravity.CENTER);
            cell.addView(label, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView menu = text("⋮", 20, pal.muted, true);
            menu.setGravity(Gravity.CENTER);
            menu.setPadding(dp(12), dp(4), dp(12), dp(4));
            menu.setOnClickListener(v -> cloneMenu(record));
            cell.addView(menu, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            cell.setOnClickListener(v -> {
                if (cloneReady(this, clonePkg))
                    openClone(this, clonePkg);
                else cloneMenu(record);
            });
            cell.setOnLongClickListener(v -> {
                cloneMenu(record);
                return true;
            });
            return cell;
        }

        private View cloneCell(final JSONObject record) {
            final String clonePkg = record.optString("clone");
            boolean installed = cloneReady(this, clonePkg);
            LinearLayout cell = new LinearLayout(this);
            cell.setTag(clonePkg);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setBackground(rounded(pal.card, 14));
            cell.setPadding(dp(6), dp(10), dp(6), dp(10));
            // v27: a real minimum height + explicit layout params
            // everywhere, so a cell can never measure to 0/1px.
            cell.setMinimumHeight(dp(112));
            cell.setVisibility(View.VISIBLE);
            FrameLayout top = new FrameLayout(this);
            FrameLayout.LayoutParams iconLp =
                    new FrameLayout.LayoutParams(dp(56), dp(56));
            iconLp.gravity = Gravity.CENTER;
            top.addView(cloneIcon(record, 56), iconLp);
            TextView menu = text("⋮", 20, pal.muted, true);
            menu.setGravity(Gravity.CENTER);
            menu.setPadding(dp(8), 0, dp(2), dp(8));
            FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(
                    dp(36), dp(36));
            mlp.gravity = Gravity.TOP | Gravity.END;
            top.addView(menu, mlp);
            menu.setOnClickListener(v -> cloneMenu(record));
            cell.addView(top, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));
            String name = record.optString("label");
            if (name.isEmpty()) name = record.optString("orig");
            if (name.isEmpty()) name = clonePkg;
            TextView label = Ui.ellipsize(
                    text(name, 13, pal.text, false), 1);
            label.setGravity(Gravity.CENTER);
            cell.addView(label, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView net = text(CloneLogs.isInternetEnabled(this,
                            clonePkg)
                    ? t("Internet on", "اینترنت روشن")
                    : t("Internet off", "اینترنت خاموش"),
                    11, CloneLogs.isInternetEnabled(this, clonePkg)
                            ? pal.muted : pal.danger, false);
            net.setGravity(Gravity.CENTER);
            cell.addView(net, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            String error = record.optString("error");
            if (!installed) {
                TextView status = text(error.isEmpty()
                                ? t("Not in virtual space",
                                        "داخل فضای مجازی نیست")
                                : t("Virtual install failed",
                                        "نصب مجازی ناموفق"),
                        11, pal.danger, false);
                status.setGravity(Gravity.CENTER);
                cell.addView(status, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            cell.setOnClickListener(v -> {
                if (cloneReady(this, clonePkg)) {
                    openClone(this, clonePkg);
                } else {
                    new AlertDialog.Builder(this)
                            .setTitle(record.optString("label"))
                            .setMessage(error.isEmpty()
                                    ? t("This clone is not in the "
                                            + "virtual space yet. "
                                            + "Virtual-install it inside "
                                            + "MDAuto now?",
                                            "این کلون هنوز داخل فضای مجازی "
                                                    + "نیست. الان داخل MDAuto "
                                                    + "نصب مجازی شود؟")
                                    : error)
                            .setPositiveButton(t("Virtual install",
                                            "نصب مجازی"),
                                    (d, w) -> rebuild(record))
                            .setNegativeButton(t("Cancel", "لغو"), null)
                            .show();
                }
            });
            // v26: long-press opens the clone menu (same as ⋮);
            // drag-reorder/delete stays available from the menu.
            cell.setOnLongClickListener(v -> {
                cloneMenu(record);
                return true;
            });
            cell.setOnDragListener((v, event) -> {
                if (event.getAction() == DragEvent.ACTION_DRAG_STARTED)
                    return true;
                if (event.getAction() == DragEvent.ACTION_DROP) {
                    String dragged = String.valueOf(event.getLocalState());
                    if (!dragged.equals(clonePkg))
                        reorder(dragged, clonePkg);
                    return true;
                }
                return true;
            });
            return cell;
        }

        private void reorder(String draggedPkg, String targetPkg) {
            JSONArray records = loadRecords(this);
            List<JSONObject> list = new ArrayList<JSONObject>();
            JSONObject dragged = null;
            for (int i = 0; i < records.length(); i++) {
                JSONObject r = records.optJSONObject(i);
                if (r == null) continue;
                if (draggedPkg.equals(r.optString("clone"))) dragged = r;
                else list.add(r);
            }
            if (dragged == null) return;
            int index = list.size();
            for (int i = 0; i < list.size(); i++)
                if (targetPkg.equals(list.get(i).optString("clone")))
                    index = i;
            list.add(index, dragged);
            JSONArray out = new JSONArray();
            for (JSONObject r : list) out.put(r);
            saveRecords(this, out);
            refresh();
            refreshQuickSwitch(this);
        }

        private void cloneMenu(final JSONObject record) {
            final String clonePkg = record.optString("clone");
            boolean internet = CloneLogs.isInternetEnabled(this,
                    clonePkg);
            String[] items = {
                    t("Open", "باز کردن"),
                    t("Logs", "لاگ‌ها"),
                    internet
                            ? t("Turn internet off",
                                    "قطع اینترنت این کلون")
                            : t("Turn internet on",
                                    "وصل اینترنت این کلون"),
                    t("Customize", "شخصی‌سازی"),
                    t("Add shortcut to home screen",
                            "افزودن میانبر به صفحهٔ اصلی"),
                    record.optBoolean("notify", true)
                            ? t("Mute clone notifications",
                                    "بی‌صدا کردن اعلان‌های کلون")
                            : t("Unmute clone notifications",
                                    "فعال کردن اعلان‌های کلون"),
                    record.optBoolean("lock", false)
                            ? t("Remove app lock", "برداشتن قفل برنامه")
                            : t("Lock this clone", "قفل کردن این کلون"),
                    t("Refresh virtual install",
                            "تازه‌سازی نصب مجازی"),
                    t("Clear cache", "پاک‌کردن کش"),
                    t("Clear data", "پاک‌کردن داده‌ها"),
                    t("Move earlier", "جابه‌جایی به جلو"),
                    t("Move later", "جابه‌جایی به عقب"),
                    t("Drag to reorder / delete",
                            "کشیدن برای جابه‌جایی / حذف"),
                    t("Clone details", "جزئیات کلون"),
                    record.optBoolean("nativeRedirect", false)
                            ? t("Native path redirect: ON (tap to turn off)",
                                    "هدایت مسیر نیتیو: روشن (برای خاموش‌کردن بزنید)")
                            : t("Native path redirect: OFF (tap to turn on)",
                                    "هدایت مسیر نیتیو: خاموش (برای روشن‌کردن بزنید)"),
                    CloneLogs.isVerboseEnabled(this, clonePkg)
                            ? t("Verbose detailed log: ON (tap to turn off)",
                                    "لاگ بسیار جزئی: روشن (برای خاموش‌کردن بزنید)")
                            : t("Verbose detailed log: OFF (tap to turn on)",
                                    "لاگ بسیار جزئی: خاموش (برای روشن‌کردن بزنید)"),
                    t("Virtual location", "مکان مجازی"),
                    t("Close clone", "بستن کلون"),
                    t("Delete clone and its data",
                            "حذف کلون و داده‌هایش")};
            new AlertDialog.Builder(this)
                    .setTitle(record.optString("label"))
                    .setItems(items, (d, which) -> {
                        try {
                            switch (which) {
                                case 0:
                                    openClone(this, clonePkg);
                                    break;
                                case 1: {
                                    Intent i = new Intent(this,
                                            CloneLogsActivity.class);
                                    i.putExtra(EXTRA_CLONE, clonePkg);
                                    startActivity(i);
                                    break;
                                }
                                case 2:
                                    CloneLogs.setInternetEnabled(this,
                                            clonePkg, !internet);
                                    toast(!internet
                                            ? t("Internet on for this "
                                                    + "clone",
                                                    "اینترنت این کلون "
                                                            + "وصل شد")
                                            : t("Internet off for this "
                                                    + "clone",
                                                    "اینترنت این کلون "
                                                            + "قطع شد"));
                                    refresh();
                                    break;
                                case 3: {
                                    Intent i = new Intent(this,
                                            CustomizeActivity.class);
                                    i.putExtra(EXTRA_CLONE, clonePkg);
                                    startActivity(i);
                                    break;
                                }
                                case 4:
                                    createShortcut(this, record);
                                    break;
                                case 5:
                                    record.put("notify",
                                            !record.optBoolean("notify",
                                                    true));
                                    updateRecord(this, record);
                                    toast(t("Saved. Clone notifications "
                                            + "are posted as MDAuto; see "
                                            + "clone settings.",
                                            "ذخیره شد. اعلان‌های کلون با نام "
                                                    + "MDAuto منتشر می‌شوند؛ "
                                                    + "تنظیمات کلون را ببینید."));
                                    break;
                                case 6:
                                    record.put("lock",
                                            !record.optBoolean("lock",
                                                    false));
                                    updateRecord(this, record);
                                    if (record.optBoolean("lock", false)
                                            && !settingBool(this,
                                                    "locker_enabled",
                                                    false))
                                        toast(t("Turn on Privacy Locker "
                                                + "in clone settings and "
                                                + "set a pattern.",
                                                "قفل حریم خصوصی را در "
                                                        + "تنظیمات کلون روشن "
                                                        + "کنید و الگو "
                                                        + "بگذارید."));
                                    refresh();
                                    break;
                                case 7:
                                    rebuild(record);
                                    break;
                                case 8:
                                    confirmClear(record, false);
                                    break;
                                case 9:
                                    confirmClear(record, true);
                                    break;
                                case 10:
                                    moveClone(clonePkg, -1);
                                    break;
                                case 11:
                                    moveClone(clonePkg, 1);
                                    break;
                                case 12:
                                    startCloneDrag(clonePkg);
                                    break;
                                case 13:
                                    showDetails(record);
                                    break;
                                case 14: {
                                    boolean on = !record.optBoolean(
                                            "nativeRedirect", false);
                                    record.put("nativeRedirect", on);
                                    updateRecord(this, record);
                                    JSONObject reg = VirtualClone
                                            .findRegistry(this,
                                                    clonePkg);
                                    if (reg != null) {
                                        reg.put("nativeRedirect", on);
                                        VirtualClone
                                                .upsertRegistryPublic(
                                                        this, reg);
                                    }
                                    toast(on
                                            ? t("Native path redirect on. Close and reopen the clone to apply.",
                                                    "هدایت مسیر نیتیو روشن شد. کلون را ببندید و دوباره باز کنید.")
                                            : t("Native path redirect off. Close and reopen the clone to apply.",
                                                    "هدایت مسیر نیتیو خاموش شد. کلون را ببندید و دوباره باز کنید."));
                                    refresh();
                                    break;
                                }
                                case 15: {
                                    boolean on = !CloneLogs
                                            .isVerboseEnabled(
                                                    this, clonePkg);
                                    CloneLogs.setVerboseEnabled(
                                            this, clonePkg, on);
                                    toast(on
                                            ? t("Verbose detailed log on (logs/verbose.log)",
                                                    "لاگ بسیار جزئی روشن شد (logs/verbose.log)")
                                            : t("Verbose detailed log off",
                                                    "لاگ بسیار جزئی خاموش شد"));
                                    refresh();
                                    break;
                                }
                                case 16:
                                    virtualLocationDialog(record);
                                    break;
                                case 17: {
                                    boolean stopped = VirtualClone
                                            .stopCloneProcess(this,
                                                    clonePkg);
                                    toast(stopped
                                            ? t("Clone closed. Its data"
                                                    + " is kept.",
                                                    "کلون بسته شد."
                                                            + " داده‌هایش"
                                                            + " می‌مانند.")
                                            : t("Clone is not running",
                                                    "کلون در حال اجرا"
                                                            + " نیست"));
                                    break;
                                }
                                case 18:
                                    confirmRemove(clonePkg);
                                    break;
                            }
                        } catch (Exception e) {
                            toast(String.valueOf(e.getMessage()));
                        }
                    })
                    .show();
        }

        /** v39: per-clone virtual location (lat,lon) or clear
         *  for real location. Stored in the registry entry. */
        private void virtualLocationDialog(
                final JSONObject record) {
            final String clonePkg = record.optString("clone");
            JSONObject reg = VirtualClone.findRegistry(this,
                    clonePkg);
            String current = reg != null && reg.has("vlocLat")
                    ? reg.optDouble("vlocLat", 0) + ","
                            + reg.optDouble("vlocLon", 0)
                    : "";
            final android.widget.EditText input =
                    new android.widget.EditText(this);
            input.setHint("35.6892,51.3890");
            input.setText(current);
            new AlertDialog.Builder(this)
                    .setTitle(t("Virtual location",
                            "مکان مجازی"))
                    .setMessage(t(
                            "Latitude,longitude for this clone, or empty for real location.",
                            "عرض،طول جغرافیایی برای این کلون، یا خالی برای مکان واقعی."))
                    .setView(input)
                    .setPositiveButton(t("Save", "ذخیره"),
                            (d, w) -> {
                                try {
                                    JSONObject r = VirtualClone
                                            .findRegistry(this,
                                                    clonePkg);
                                    if (r == null) return;
                                    String text = input.getText()
                                            .toString().trim();
                                    if (text.isEmpty()) {
                                        r.remove("vlocLat");
                                        r.remove("vlocLon");
                                    } else {
                                        String[] parts =
                                                text.split(",");
                                        r.put("vlocLat",
                                                Double.parseDouble(
                                                        parts[0]
                                                                .trim()));
                                        r.put("vlocLon",
                                                Double.parseDouble(
                                                        parts[1]
                                                                .trim()));
                                    }
                                    VirtualClone
                                            .upsertRegistryPublic(
                                                    this, r);
                                    toast(t("Saved",
                                            "ذخیره شد"));
                                } catch (Exception e) {
                                    toast(String.valueOf(
                                            e.getMessage()));
                                }
                            })
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }

        private void moveClone(String clonePkg, int delta) {
            JSONArray records = loadRecords(this);
            List<JSONObject> list = new ArrayList<JSONObject>();
            int index = -1;
            for (int i = 0; i < records.length(); i++) {
                JSONObject r = records.optJSONObject(i);
                if (r == null) continue;
                if (clonePkg.equals(r.optString("clone")))
                    index = list.size();
                list.add(r);
            }
            int target = index + delta;
            if (index < 0 || target < 0 || target >= list.size())
                return;
            Collections.swap(list, index, target);
            JSONArray out = new JSONArray();
            for (JSONObject r : list) out.put(r);
            saveRecords(this, out);
            refresh();
            refreshQuickSwitch(this);
        }

        private void startCloneDrag(String clonePkg) {
            // Rebuild the grid, then start the drag from the
            // clone's cell so drop-to-reorder / drop-on-red-bar
            // keeps working as before.
            refresh();
            View cell = findCell(gridBox, clonePkg);
            if (cell == null) return;
            removeBar.setVisibility(View.VISIBLE);
            ClipData data = ClipData.newPlainText("clone", clonePkg);
            cell.startDragAndDrop(data,
                    new View.DragShadowBuilder(cell), clonePkg, 0);
        }

        private View findCell(View view, String clonePkg) {
            if (clonePkg.equals(view.getTag())) return view;
            if (view instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) view;
                for (int i = 0; i < group.getChildCount(); i++) {
                    View found = findCell(group.getChildAt(i),
                            clonePkg);
                    if (found != null) return found;
                }
            }
            return null;
        }

        /** Clear cache (data=false) or all clone data (data=true),
         *  keeping the virtual install and the logs. */
        void confirmClear(final JSONObject record,
                          final boolean data) {
            final String clonePkg = record.optString("clone");
            long bytes = data
                    ? CloneLogs.dataSize(this, clonePkg)
                    : CloneLogs.cacheSize(this, clonePkg);
            new AlertDialog.Builder(this)
                    .setTitle(record.optString("label"))
                    .setMessage((data
                            ? t("Clear all data of this clone (",
                                    "همهٔ داده‌های این کلون پاک شود (")
                            : t("Clear the cache of this clone (",
                                    "کش این کلون پاک شود ("))
                            + (bytes / 1024) + " KB)? "
                            + t("The clone itself and its logs stay. "
                                            + "Close the clone first "
                                            + "if it is running.",
                                    "خود کلون و لاگ‌هایش می‌مانند. اگر "
                                            + "کلون در حال اجراست، اول "
                                            + "ببندیدش."))
                    .setPositiveButton(t("Clear", "پاک کن"),
                            (d, w) -> new Thread(() -> {
                                // v38: clearing data stops the
                                // running clone first (DO lifecycle).
                                if (data) VirtualClone
                                        .stopCloneProcess(
                                                getApplicationContext(),
                                                clonePkg);
                                long freed = data
                                        ? CloneLogs.clearData(this,
                                                clonePkg)
                                        : CloneLogs.clearCache(this,
                                                clonePkg);
                                runOnUiThread(() -> {
                                    toast(t("Freed ", "آزاد شد ")
                                            + (freed / 1024)
                                            + " KB");
                                    refresh();
                                });
                            }).start())
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }
        /** Info dialog (v30): only the original app's own
         *  specifications — package, version, signing-certificate
         *  SHA-256 and data dir exactly as the installed app
         *  presents them. No clone package, no internal key, no
         *  physical storage path. */
        private void showDetails(JSONObject record) {
            String clonePkg = record.optString("clone");
            String orig = record.optString("orig");
            JSONObject reg = VirtualClone.findRegistry(this, clonePkg);
            StringBuilder msg = new StringBuilder();
            msg.append(t("Package: ", "پکیج: ")).append(orig)
                    .append("\n");
            if (reg != null) {
                msg.append(t("Version: ", "نسخه: "))
                        .append(reg.optString("versionName"))
                        .append(" (").append(reg.optInt("versionCode"))
                        .append(")\n");
                String sig = reg.optString("sigSha256", "");
                if (sig.isEmpty()) {
                    // Clone registered before v30: read the hash
                    // from the installed original app itself.
                    try {
                        sig = VirtualClone.signatureSha256(
                                getPackageManager().getPackageInfo(
                                        orig,
                                        PackageManager.GET_SIGNATURES
                                                | (android.os.Build
                                                        .VERSION.SDK_INT
                                                        >= 28
                                                        ? PackageManager
                                                                .GET_SIGNING_CERTIFICATES
                                                        : 0)));
                    } catch (Exception ignored) {}
                }
                if (!sig.isEmpty())
                    msg.append(t("Signature SHA-256: ",
                                    "هش امضا SHA-256: "))
                            .append(sig).append("\n");
                String dataDir = reg.optString("origDataDir", "");
                if (dataDir.isEmpty())
                    dataDir = "/data/user/0/" + orig;
                dataDir = VirtualClone.normalizePath(dataDir);
                msg.append(t("Data dir: ", "پوشهٔ داده: "))
                        .append(dataDir).append("\n");
                msg.append(t("Components: ", "اجزا: "))
                        .append(reg.optInt("activities"))
                        .append(t(" activities, ", " اکتیویتی، "))
                        .append(reg.optInt("services"))
                        .append(t(" services, ", " سرویس، "))
                        .append(reg.optInt("providers"))
                        .append(t(" providers, ", " پرووایدر، "))
                        .append(reg.optInt("receivers"))
                        .append(t(" receivers", " گیرنده"))
                        .append("\n");
            }
            msg.append(t("In virtual space: ", "داخل فضای مجازی: "))
                    .append(cloneReady(this, clonePkg)
                            ? t("yes", "بله") : t("no", "نه"));
            if (!record.optString("error").isEmpty())
                msg.append("\n").append(record.optString("error"));
            new AlertDialog.Builder(this)
                    .setTitle(record.optString("label"))
                    .setMessage(msg.toString())
                    .setPositiveButton(t("OK", "باشه"), null)
                    .show();
        }

        /** Refresh the virtual install from the original app,
         *  keeping clone data. */
        private void rebuild(final JSONObject record) {
            final AlertDialog dialog = progressDialog(
                    record.optString("label"));
            new Thread(() -> {
                String error = null;
                try {
                    virtualInstallRecord(getApplicationContext(),
                            record, progressOf(dialog));
                } catch (Exception e) {
                    error = String.valueOf(e.getMessage());
                }
                final String err = error;
                runOnUiThread(() -> {
                    dialog.dismiss();
                    toast(err != null ? err : t(
                            "Clone refreshed inside the virtual space",
                            "کلون داخل فضای مجازی تازه‌سازی شد"));
                    refresh();
                });
            }).start();
        }

        private void confirmRemove(final String clonePkg) {
            JSONObject record = findRecord(this, clonePkg);
            if (record == null) return;
            new AlertDialog.Builder(this)
                    .setTitle(t("Delete clone?", "کلون حذف شود؟"))
                    .setMessage(t("Delete \"", "«")
                            + record.optString("label")
                            + t("\" and all its data from MDAuto's "
                                    + "virtual space? The original app "
                                    + "is not touched.",
                                    "» و همهٔ داده‌هایش از فضای مجازی "
                                            + "MDAuto حذف شود؟ برنامهٔ اصلی "
                                            + "دست‌نخورده می‌ماند."))
                    .setPositiveButton(t("Delete", "حذف"), (d, w) -> {
                        new Thread(() -> {
                            VirtualClone.deleteClone(
                                    getApplicationContext(), clonePkg);
                            runOnUiThread(() -> {
                                removeRecord(this, clonePkg);
                                refresh();
                                refreshQuickSwitch(this);
                            });
                        }).start();
                    })
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }

        AlertDialog progressDialog(String title) {
            TextView message = text(t("Working…", "در حال انجام…"),
                    14, pal.text, false);
            message.setPadding(dp(20), dp(16), dp(20), dp(16));
            AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setView(message)
                    .setCancelable(false)
                    .show();
            dialog.getWindow().getDecorView().setTag(message);
            return dialog;
        }

        Progress progressOf(final AlertDialog dialog) {
            return new Progress() {
                public void onProgress(final String message) {
                    runOnUiThread(() -> {
                        Object tag = dialog.getWindow().getDecorView()
                                .getTag();
                        if (tag instanceof TextView)
                            ((TextView) tag).setText(message);
                    });
                }
                public void onDone(String summary) {}
            };
        }
    }

    // ==================================================================
    // Add-clone picker (Hot / More Supported, multi-select)
    // ==================================================================

    public static class AddCloneActivity extends CloneBase {
        private static final class AppEntry {
            String pkg;
            String label;
            boolean hot;
        }

        private final List<AppEntry> apps = new ArrayList<AppEntry>();
        private final Set<String> selected = new HashSet<String>();
        private boolean hotTab = true;
        private String query = "";
        private LinearLayout listBox;
        private LinearLayout tabsBox;
        private Button createButton;

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            scaffold(t("Add clone", "افزودن کلون"));
            content.addView(searchField(t("Search apps",
                    "جست‌وجوی برنامه‌ها"), () -> {
                // text read in rebuild via field below
            }));
            // searchField has no text accessor; rebuild reads the
            // EditText we just added.
            final EditText search = (EditText) content.getChildAt(
                    content.getChildCount() - 1);
            search.addTextChangedListener(
                    new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a,
                                              int b, int c) {}
                public void onTextChanged(CharSequence s, int a, int b,
                                          int c) {}
                public void afterTextChanged(android.text.Editable s) {
                    query = s.toString().trim().toLowerCase(Locale.US);
                    rebuildList();
                }
            });
            tabsBox = chipRow();
            createButton = wideButton("", true, v -> createSelected());
            content.addView(createButton);
            listBox = new LinearLayout(this);
            listBox.setOrientation(LinearLayout.VERTICAL);
            content.addView(listBox);
            rebuildTabs();
            updateCreateButton();
            listBox.addView(text(t("Loading apps…",
                    "در حال بارگذاری برنامه‌ها…"), 14, pal.muted, false));
            loadApps();
        }

        private void rebuildTabs() {
            tabsBox.removeAllViews();
            tabsBox.addView(chip(t("Hot cloned", "پُرکلون‌ها"), hotTab,
                    v -> { hotTab = true; rebuildTabs(); rebuildList(); }));
            tabsBox.addView(chip(t("More supported",
                    "برنامه‌های بیشتر"), !hotTab,
                    v -> { hotTab = false; rebuildTabs(); rebuildList(); }));
        }

        private void updateCreateButton() {
            createButton.setText(t("Create clones", "ساخت کلون‌ها")
                    + " (" + selected.size() + ")");
            createButton.setEnabled(!selected.isEmpty());
        }

        private void loadApps() {
            new Thread(() -> {
                PackageManager pm = getPackageManager();
                Set<String> hot = new HashSet<String>();
                Collections.addAll(hot, HOT_PACKAGES);
                Set<String> clonePkgs = new HashSet<String>();
                JSONArray records = loadRecords(this);
                for (int i = 0; i < records.length(); i++) {
                    JSONObject r = records.optJSONObject(i);
                    if (r != null) clonePkgs.add(r.optString("clone"));
                }
                List<AppEntry> loaded = new ArrayList<AppEntry>();
                for (ApplicationInfo ai
                        : pm.getInstalledApplications(0)) {
                    if (ai.packageName.equals(getPackageName())) continue;
                    if (clonePkgs.contains(ai.packageName)) continue;
                    if (pm.getLaunchIntentForPackage(ai.packageName)
                            == null) continue;
                    AppEntry entry = new AppEntry();
                    entry.pkg = ai.packageName;
                    entry.label = String.valueOf(
                            pm.getApplicationLabel(ai));
                    entry.hot = hot.contains(ai.packageName);
                    loaded.add(entry);
                }
                Collections.sort(loaded, Comparator.comparing(
                        (AppEntry e) -> e.label.toLowerCase(Locale.US)));
                runOnUiThread(() -> {
                    apps.clear();
                    apps.addAll(loaded);
                    rebuildList();
                });
            }).start();
        }

        private void rebuildList() {
            listBox.removeAllViews();
            int shown = 0;
            for (final AppEntry entry : apps) {
                if (hotTab && !entry.hot) continue;
                if (!query.isEmpty()
                        && !entry.label.toLowerCase(Locale.US)
                                .contains(query)
                        && !entry.pkg.toLowerCase(Locale.US)
                                .contains(query)) continue;
                shown++;
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(rounded(pal.card, 12));
                row.setPadding(dp(12), dp(8), dp(12), dp(8));
                LinearLayout.LayoutParams lp =
                        new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = dp(Ui.CARD_GAP_DP);
                row.setLayoutParams(lp);
                ImageView icon = new ImageView(this);
                icon.setImageDrawable(appIcon(this, entry.pkg));
                LinearLayout.LayoutParams ilp =
                        new LinearLayout.LayoutParams(dp(42), dp(42));
                ilp.setMarginEnd(dp(12));
                row.addView(icon, ilp);
                LinearLayout texts = new LinearLayout(this);
                texts.setOrientation(LinearLayout.VERTICAL);
                texts.addView(Ui.ellipsize(text(entry.label, 15,
                        pal.text, false), 1));
                texts.addView(Ui.ellipsize(text(entry.pkg, 11,
                        pal.muted, false), 1));
                row.addView(texts, Ui.weighted());
                CheckBox check = new CheckBox(this);
                check.setChecked(selected.contains(entry.pkg));
                check.setOnCheckedChangeListener((v, isChecked) -> {
                    if (isChecked) selected.add(entry.pkg);
                    else selected.remove(entry.pkg);
                    updateCreateButton();
                });
                row.addView(check);
                row.setOnClickListener(v ->
                        check.setChecked(!check.isChecked()));
                listBox.addView(row);
            }
            if (shown == 0) {
                listBox.addView(text(hotTab
                                ? t("None of the popular apps are "
                                        + "installed. See \"More "
                                        + "supported\".",
                                        "هیچ‌کدام از برنامه‌های محبوب نصب "
                                                + "نیستند. «برنامه‌های بیشتر» "
                                                + "را ببینید.")
                                : t("No apps match.", "برنامه‌ای پیدا نشد."),
                        14, pal.muted, false));
            }
        }

        private void createSelected() {
            if (selected.isEmpty()) return;
            final List<String> pkgs = new ArrayList<String>(selected);
            TextView message = text(t(
                    "Virtual-installing clones inside MDAuto…",
                    "نصب مجازی کلون‌ها داخل MDAuto…"), 14, pal.text,
                    false);
            message.setPadding(dp(20), dp(16), dp(20), dp(16));
            final AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle(t("Add clone", "افزودن کلون"))
                    .setView(message)
                    .setCancelable(false)
                    .show();
            createClones(this, pkgs, new Progress() {
                public void onProgress(final String msg) {
                    runOnUiThread(() -> message.setText(msg));
                }
                public void onDone(final String summary) {
                    dialog.dismiss();
                    new AlertDialog.Builder(AddCloneActivity.this)
                            .setTitle(t("Add clone", "افزودن کلون"))
                            .setMessage(summary)
                            .setPositiveButton(t("View cloned apps",
                                            "دیدن کلون‌ها"),
                                    (d, w) -> finish())
                            .show();
                }
            });
        }
    }

    // ==================================================================
    // Per-clone customization
    // ==================================================================

    public static class CustomizeActivity extends CloneBase {
        private JSONObject record;
        private FrameLayout previewBox;
        private EditText labelEdit;

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            String clonePkg = getIntent().getStringExtra(EXTRA_CLONE);
            record = clonePkg == null ? null : findRecord(this, clonePkg);
            scaffold(t("Customize clone", "شخصی‌سازی کلون"));
            if (record == null) {
                content.addView(text(t("Clone not found",
                        "کلون پیدا نشد"), 15, pal.danger, false));
                return;
            }
            LinearLayout card = card();
            previewBox = new FrameLayout(this);
            previewBox.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            card.addView(previewBox);
            refreshPreview();
            card.addView(sectionTitle(t("Label", "نام نمایشی")));
            labelEdit = new EditText(this);
            labelEdit.setText(record.optString("label"));
            labelEdit.setSingleLine(true);
            labelEdit.setTextColor(pal.text);
            labelEdit.setBackground(rounded(pal.card2, 10));
            labelEdit.setPadding(dp(12), dp(10), dp(12), dp(10));
            card.addView(labelEdit);
            card.addView(text(t(
                    "Icon and label changes apply in MDAuto, on "
                            + "shortcuts and in recents. The clone "
                            + "runs inside MDAuto's virtual space; "
                            + "refreshing its virtual install keeps "
                            + "its data.",
                    "تغییر آیکن و نام در MDAuto، میانبرها و برنامه‌های "
                            + "اخیر اعمال می‌شود. کلون داخل فضای مجازی "
                            + "MDAuto اجرا می‌شود؛ تازه‌سازی نصب مجازی "
                            + "داده‌هایش را نگه می‌دارد."), 12, pal.muted,
                    false));
            card.addView(sliderRow(t("Hue", "رنگ (Hue)"), -180, 180,
                    record.optInt("hue", 0), v -> {
                        putInt("hue", v);
                        refreshPreview();
                    }));
            card.addView(sliderRow(t("Saturation", "اشباع رنگ"), 0, 200,
                    record.optInt("sat", 100), v -> {
                        putInt("sat", v);
                        refreshPreview();
                    }));
            card.addView(sliderRow(t("Lightness", "روشنایی"), 50, 150,
                    record.optInt("light", 100), v -> {
                        putInt("light", v);
                        refreshPreview();
                    }));
            card.addView(switchRow(t("Badge", "نشان روی آیکن"), null,
                    record.optBoolean("badge", true), v -> {
                        putBool("badge", v);
                        refreshPreview();
                    }));
            card.addView(switchRow(t("Clone notifications",
                    "اعلان‌های کلون"),
                    t("Clone notifications are posted as MDAuto",
                            "اعلان‌های کلون با نام MDAuto منتشر می‌شوند"),
                    record.optBoolean("notify", true),
                    v -> putBool("notify", v)));
            card.addView(switchRow(t("App lock", "قفل برنامه"),
                    t("Ask for the Privacy Locker pattern before opening",
                            "قبل از باز شدن، الگوی قفل حریم خصوصی "
                                    + "پرسیده شود"),
                    record.optBoolean("lock", false),
                    v -> putBool("lock", v)));
            card.addView(switchRow(t("Internet access",
                    "دسترسی اینترنت"),
                    t("Off refuses the clone's proxy-aware traffic; "
                            + "see Logs for details",
                            "خاموش، ترافیک پروکسی‌پذیر کلون را رد "
                                    + "می‌کند؛ جزئیات در لاگ‌ها"),
                    CloneLogs.isInternetEnabled(this,
                            record.optString("clone")),
                    v -> CloneLogs.setInternetEnabled(this,
                            record.optString("clone"), v)));
            content.addView(card);
            content.addView(wideButton(t("Logs", "لاگ‌ها"), false,
                    v -> {
                        Intent i = new Intent(this,
                                CloneLogsActivity.class);
                        i.putExtra(EXTRA_CLONE,
                                record.optString("clone"));
                        startActivity(i);
                    }));
            content.addView(wideButton(t("Save", "ذخیره"), true, v -> {
                try {
                    record.put("label",
                            labelEdit.getText().toString().trim());
                } catch (Exception ignored) {}
                updateRecord(this, record);
                toast(t("Saved", "ذخیره شد"));
                finish();
            }));
            content.addView(wideButton(t("Refresh virtual install",
                    "تازه‌سازی نصب مجازی"), false, v -> {
                try {
                    record.put("label",
                            labelEdit.getText().toString().trim());
                } catch (Exception ignored) {}
                updateRecord(this, record);
                TextView message = text(t("Refreshing…",
                        "در حال تازه‌سازی…"), 14, pal.text, false);
                message.setPadding(dp(20), dp(16), dp(20), dp(16));
                final AlertDialog dialog = new AlertDialog.Builder(this)
                        .setTitle(record.optString("label"))
                        .setView(message)
                        .setCancelable(false)
                        .show();
                new Thread(() -> {
                    String error = null;
                    try {
                        virtualInstallRecord(getApplicationContext(),
                                record, new Progress() {
                            public void onProgress(final String msg) {
                                runOnUiThread(() ->
                                        message.setText(msg));
                            }
                            public void onDone(String s) {}
                        });
                    } catch (Exception e) {
                        error = String.valueOf(e.getMessage());
                    }
                    final String err = error;
                    runOnUiThread(() -> {
                        dialog.dismiss();
                        toast(err != null ? err : t(
                                "Clone refreshed; data kept",
                                "کلون تازه‌سازی شد؛ داده‌ها ماند"));
                    });
                }).start();
            }));
        }

        private void putInt(String key, int value) {
            try { record.put(key, value); } catch (Exception ignored) {}
        }

        private void putBool(String key, boolean value) {
            try { record.put(key, value); } catch (Exception ignored) {}
        }

        private void refreshPreview() {
            previewBox.removeAllViews();
            FrameLayout icon = cloneIcon(record, 72);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    dp(72), dp(72));
            lp.gravity = Gravity.CENTER;
            previewBox.addView(icon, lp);
        }
    }

    // ==================================================================
    // Per-clone logs (v26): general / network / crash / lifecycle /
    // permission / storage / notification, with filter, search,
    // export and clear; plus internet switch and clear data/cache.
    // ==================================================================

    public static class CloneLogsActivity extends CloneBase {
        private JSONObject record;
        private String clonePkg;
        private String type = CloneLogs.GENERAL;
        private String query = "";
        private LinearLayout chipsBox;
        private TextView logView;
        private TextView metaView;
        // v43 paged log view: only one bounded page is ever
        // loaded/rendered; all file work runs off the UI thread.
        private long pageEndOffset = 0; // 0 = newest (tail)
        private long pageStartOffset = 0;
        private boolean pageHasOlder = false;
        private String displayedText = "";
        private int loadGeneration = 0;
        private final Handler debounce =
                new Handler(Looper.getMainLooper());

        private String typeLabel(String t) {
            switch (t) {
                case CloneLogs.ALL:
                    return t("All logs", "همهٔ لاگ‌ها");
                case CloneLogs.VERBOSE:
                    return t("Verbose", "لاگ جزئی");
                case CloneLogs.NETWORK:
                    return t("Network", "شبکه / اینترنت");
                case CloneLogs.CRASH:
                    return t("Crash", "کرش");
                case CloneLogs.LIFECYCLE:
                    return t("Lifecycle", "چرخهٔ حیات");
                case CloneLogs.PERMISSION:
                    return t("Permissions", "دسترسی‌ها");
                case CloneLogs.STORAGE:
                    return t("Storage", "فایل / ذخیره‌سازی");
                case CloneLogs.NOTIFICATION:
                    return t("Notifications", "اعلان‌ها");
                default:
                    return t("General", "عمومی");
            }
        }

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            clonePkg = getIntent().getStringExtra(EXTRA_CLONE);
            record = clonePkg == null ? null
                    : findRecord(this, clonePkg);
            scaffold(t("Clone logs", "لاگ‌های کلون"));
            if (record == null) {
                content.addView(text(t("Clone not found",
                        "کلون پیدا نشد"), 15, pal.danger, false));
                return;
            }
            LinearLayout head = card();
            head.addView(text(record.optString("label"), 17,
                    pal.text, true));
            head.addView(text(record.optString("orig"),
                    12, pal.muted, false));
            metaView = text("", 12, pal.muted, false);
            head.addView(metaView);
            head.addView(switchRow(t("Internet access",
                    "دسترسی اینترنت"),
                    t("Off = the clone's HttpURLConnection/OkHttp "
                            + "traffic is refused by the local proxy "
                            + "and logged as BLOCKED. Raw sockets, "
                            + "native code and WebView bypass the "
                            + "proxy.",
                            "خاموش = ترافیک HttpURLConnection/OkHttp "
                                    + "کلون توسط پروکسی محلی رد و با "
                                    + "BLOCKED لاگ می‌شود. سوکت خام، "
                                    + "کد نیتیو و WebView از پروکسی رد "
                                    + "می‌شوند."),
                    CloneLogs.isInternetEnabled(this, clonePkg),
                    v -> {
                        CloneLogs.setInternetEnabled(this, clonePkg,
                                v);
                        refreshMeta();
                    }));
            head.addView(switchRow(t("Verbose detailed log",
                            "لاگ بسیار جزئی"),
                    t("Off by default (large). When on, every "
                            + "event at the engine boundary is "
                            + "saved live as JSON lines in "
                            + "logs/verbose.log (16 MB cap): "
                            + "Binder/system-service and provider "
                            + "calls with full arguments and "
                            + "results, activities, services, "
                            + "broadcasts and proxied network "
                            + "requests/responses. For debuggers, "
                            + "developers and API/library "
                            + "engineers.",
                            "پیش‌فرض خاموش است چون حجم زیادی "
                                    + "می‌گیرد. وقتی روشن باشد، "
                                    + "هر رویداد در مرز موتور "
                                    + "به‌صورت لایو و خط‌های "
                                    + "JSON در logs/verbose.log "
                                    + "ذخیره می‌شود (سقف ۱۶ "
                                    + "مگابایت): تماس‌های Binder "
                                    + "و سرویس‌های سیستم و "
                                    + "Provider با همه مقادیر و "
                                    + "نتیجه‌ها، اکتیویتی‌ها، "
                                    + "سرویس‌ها، برودکست‌ها و "
                                    + "درخواست/پاسخ شبکه. برای "
                                    + "دیباگرها، توسعه‌دهنده‌ها و "
                                    + "مهندسان API و کتابخانه."),
                    CloneLogs.isVerboseEnabled(this, clonePkg),
                    v -> {
                        CloneLogs.setVerboseEnabled(this,
                                clonePkg, v);
                        toast(v
                                ? t("Verbose log on",
                                        "لاگ جزئی روشن شد")
                                : t("Verbose log off",
                                        "لاگ جزئی خاموش شد"));
                        refreshMeta();
                    }));
            LinearLayout clearRow = new LinearLayout(this);
            clearRow.setOrientation(LinearLayout.HORIZONTAL);
            clearRow.addView(button(t("Clear cache", "پاک‌کردن کش"),
                    false, v -> confirmClearHere(false)));
            clearRow.addView(button(t("Clear data",
                    "پاک‌کردن داده‌ها"), false,
                    v -> confirmClearHere(true)));
            head.addView(clearRow);
            content.addView(head);

            chipsBox = chipRow();
            content.addView(searchField(t("Search in log",
                    "جستجو در لاگ"), () -> {}));
            final EditText search = (EditText) content.getChildAt(
                    content.getChildCount() - 1);
            search.addTextChangedListener(
                    new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a,
                                              int b, int c) {}
                public void onTextChanged(CharSequence s, int a, int b,
                                          int c) {}
                public void afterTextChanged(android.text.Editable s) {
                    query = s.toString().trim()
                            .toLowerCase(Locale.US);
                    pageEndOffset = 0;
                    debounce.removeCallbacksAndMessages(null);
                    debounce.postDelayed(() -> refreshLog(), 300);
                }
            });
            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.addView(button(t("Refresh", "تازه‌سازی"), true,
                    v -> refreshLog()));
            actions.addView(button(t("Export / share",
                    "خروجی / اشتراک"), false,
                    v -> exportLogsStreamed()));
            actions.addView(button(t("Copy", "کپی"), false, v -> {
                copyToClipboard(displayedText);
                toast(t("Copied", "کپی شد"));
            }));
            content.addView(actions);
            LinearLayout clearLogRow = new LinearLayout(this);
            clearLogRow.setOrientation(LinearLayout.HORIZONTAL);
            clearLogRow.addView(button(t("Clear this log",
                    "پاک‌کردن این لاگ"), false, v -> {
                CloneLogs.clear(this, clonePkg, type);
                pageEndOffset = 0;
                refreshLog();
            }));
            clearLogRow.addView(button(t("Clear all logs",
                    "پاک‌کردن همهٔ لاگ‌ها"), false, v -> {
                CloneLogs.clearAll(this, clonePkg);
                pageEndOffset = 0;
                refreshLog();
            }));
            content.addView(clearLogRow);
            LinearLayout pageRow = new LinearLayout(this);
            pageRow.setOrientation(LinearLayout.HORIZONTAL);
            pageRow.addView(button(t("Older", "قدیمی‌تر"), false,
                    v -> {
                        if (pageHasOlder
                                && pageStartOffset > 0) {
                            pageEndOffset = pageStartOffset;
                            refreshLog();
                        } else {
                            toast(t("No older entries",
                                    "ورودی قدیمی‌تری نیست"));
                        }
                    }));
            pageRow.addView(button(t("Newest", "جدیدترین"),
                    false, v -> {
                        pageEndOffset = 0;
                        refreshLog();
                    }));
            content.addView(pageRow);
            LinearLayout logCard = card();
            logView = text("", 11, pal.text, false);
            logView.setTypeface(android.graphics.Typeface.MONOSPACE);
            logView.setTextIsSelectable(true);
            logView.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            logCard.addView(logView);
            content.addView(logCard);
            content.addView(text(t(
                    "Network log: plain HTTP shows request/response "
                            + "headers and a body preview; HTTPS "
                            + "shows CONNECT host:port and byte "
                            + "counts (payload stays encrypted). "
                            + "Logs are kept inside the clone and "
                            + "survive clear-data.",
                    "لاگ شبکه: HTTP ساده هدرهای درخواست/پاسخ و "
                            + "پیش‌نمایش بدنه را نشان می‌دهد؛ HTTPS "
                            + "فقط CONNECT و میزبان:پورت و حجم "
                            + "بایت‌ها را نشان می‌دهد (بدنه رمزنگاری‌شده "
                            + "می‌ماند). لاگ‌ها داخل خود کلون نگه "
                            + "داشته می‌شوند و با پاک‌کردن داده "
                            + "نمی‌روند."), 12, pal.muted, false));
            refreshMeta();
            // v43: shrink oversized legacy logs off-thread, then
            // show the newest bounded page. Opening this page can
            // no longer hang on a huge log file.
            final String pkg0 = clonePkg;
            new Thread(() -> {
                CloneLogs.sanitizeAll(
                        getApplicationContext(), pkg0);
                runOnUiThread(() -> refreshLog());
            }, "vclone-log-open").start();
            refreshLog();
        }

        private void exportLogsStreamed() {
            final String pkg = clonePkg;
            final String label = record.optString("label")
                    + " (" + record.optString("orig") + ")";
            toast(t("Preparing export...", "آماده‌سازی خروجی..."));
            new Thread(() -> {
                File dir = new File(getCacheDir(), "scan");
                File out = new File(dir,
                        "mdauto-clone-logs.txt");
                long bytes = CloneLogs.exportToFile(
                        getApplicationContext(), pkg, label, out);
                runOnUiThread(() -> {
                    if (bytes < 0) {
                        toast(t("Export failed",
                                "خروجی ناموفق بود"));
                        return;
                    }
                    try {
                        Intent i = new Intent(Intent.ACTION_SEND);
                        i.setType("text/plain");
                        i.putExtra(Intent.EXTRA_SUBJECT,
                                t("Clone logs: ", "لاگ‌های کلون: ")
                                        + record.optString(
                                                "label"));
                        i.putExtra(Intent.EXTRA_STREAM,
                                V7Scan.ScanFileProvider
                                        .uriFor(this, out));
                        i.addFlags(Intent
                                .FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(Intent.createChooser(i,
                                t("Clone logs",
                                        "لاگ‌های کلون")));
                    } catch (Exception e) {
                        copyToClipboard(displayedText);
                        toast(t("Copied to clipboard",
                                "در حافظه کپی شد"));
                    }
                });
            }, "vclone-log-export").start();
        }

        @Override protected void onResume() {
            super.onResume();
            if (record != null) {
                refreshMeta();
                refreshLog();
                // v33: fold any silent clone-process death into
                // the crash log before the user reads/exports it.
                new Thread(() -> {
                    String[] death = VirtualClone
                            .checkCloneProcessDeaths(
                                    getApplicationContext());
                    if (death != null)
                        runOnUiThread(() -> {
                            refreshMeta();
                            refreshLog();
                        });
                }, "vclone-death-check").start();
            }
        }

        private void refreshMeta() {
            if (metaView == null) return;
            final String pkg = clonePkg;
            final boolean internet =
                    CloneLogs.isInternetEnabled(this, pkg);
            // v43: recursive data/cache size walk off the UI
            // thread (a big clone made this page hang too).
            new Thread(() -> {
                long dataKb = CloneLogs.dataSize(
                        getApplicationContext(), pkg) / 1024;
                long cacheKb = CloneLogs.cacheSize(
                        getApplicationContext(), pkg) / 1024;
                runOnUiThread(() -> {
                    if (metaView == null) return;
                    metaView.setText(t("Internet: ", "اینترنت: ")
                            + (internet
                                    ? t("on", "روشن")
                                    : t("off", "خاموش"))
                            + " \u00b7 " + t("Data: ", "داده: ")
                            + dataKb + " KB \u00b7 "
                            + t("Cache: ", "کش: ")
                            + cacheKb + " KB");
                });
            }, "vclone-log-meta").start();
        }

        private void refreshLog() {
            if (chipsBox == null || logView == null) return;
            chipsBox.removeAllViews();
            for (String candidate : CloneLogs.TYPES) {
                final String chosen = candidate;
                long kb = CloneLogs.size(this, clonePkg, chosen)
                        / 1024;
                chipsBox.addView(chip(typeLabel(chosen)
                        + (kb > 0 ? " (" + kb + " KB)" : ""),
                        chosen.equals(type), v -> {
                            type = chosen;
                            pageEndOffset = 0;
                            refreshLog();
                        }));
            }
            // v43: load one bounded page (<=48 KB / 300 lines)
            // or a streamed search off the UI thread; stale
            // results are dropped by generation.
            final int gen = ++loadGeneration;
            final String pkg = clonePkg;
            final String wantedType = type;
            final String wantedQuery = query;
            final long wantedEnd = pageEndOffset;
            if (displayedText.isEmpty())
                logView.setText(t("Loading...",
                        "در حال بارگذاری..."));
            new Thread(() -> {
                CloneLogs.Page page = wantedQuery.isEmpty()
                        ? CloneLogs.readPage(
                                getApplicationContext(), pkg,
                                wantedType, wantedEnd)
                        : CloneLogs.search(
                                getApplicationContext(), pkg,
                                wantedType, wantedQuery);
                runOnUiThread(() -> {
                    if (gen != loadGeneration
                            || logView == null) return;
                    pageStartOffset = page.startOffset;
                    pageHasOlder = page.hasOlder
                            && wantedQuery.isEmpty();
                    displayedText = page.text;
                    logView.setText(page.text.isEmpty()
                            ? t("(no entries yet \u2014 open the"
                                            + " clone and use it,"
                                            + " then refresh)",
                                    "(هنوز ورودی‌ای نیست \u2014"
                                            + " کلون را باز کنید و"
                                            + " استفاده کنید، بعد"
                                            + " تازه‌سازی)")
                            : page.text);
                });
            }, "vclone-log-load").start();
            refreshMeta();
        }

        private void confirmClearHere(final boolean data) {
            long bytes = data
                    ? CloneLogs.dataSize(this, clonePkg)
                    : CloneLogs.cacheSize(this, clonePkg);
            new AlertDialog.Builder(this)
                    .setTitle(record.optString("label"))
                    .setMessage((data
                            ? t("Clear all data of this clone (",
                                    "همهٔ داده‌های این کلون پاک شود (")
                            : t("Clear the cache of this clone (",
                                    "کش این کلون پاک شود ("))
                            + (bytes / 1024) + " KB)? "
                            + t("The clone itself and its logs stay. "
                                            + "Close the clone first "
                                            + "if it is running.",
                                    "خود کلون و لاگ‌هایش می‌مانند. اگر "
                                            + "کلون در حال اجراست، اول "
                                            + "ببندیدش."))
                    .setPositiveButton(t("Clear", "پاک کن"),
                            (d, w) -> new Thread(() -> {
                                // v38: clearing data stops the
                                // running clone first (DO lifecycle).
                                if (data) VirtualClone
                                        .stopCloneProcess(
                                                getApplicationContext(),
                                                clonePkg);
                                long freed = data
                                        ? CloneLogs.clearData(this,
                                                clonePkg)
                                        : CloneLogs.clearCache(this,
                                                clonePkg);
                                runOnUiThread(() -> {
                                    toast(t("Freed ", "آزاد شد ")
                                            + (freed / 1024)
                                            + " KB");
                                    refreshLog();
                                });
                            }).start())
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }
    }

    // ==================================================================
    // Clone settings (sections mirroring the reference structure)
    // ==================================================================

    public static class CloneSettingsActivity extends CloneBase {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            scaffold(t("Clone settings", "تنظیمات کلون"));
            build();
        }

        @Override protected void onResume() {
            super.onResume();
            content.removeAllViews();
            build();
        }

        private void build() {
            // ---- Clone notifications ----
            content.addView(sectionTitle(t("Clone notifications",
                    "اعلان‌های کلون")));
            LinearLayout notifyCard = card();
            notifyCard.addView(switchRow(t("Clone notifications",
                    "اعلان‌های کلون"),
                    t("Master switch for all clones",
                            "کلید اصلی برای همهٔ کلون‌ها"),
                    settingBool(this, "set_notify_global", true),
                    v -> setSettingBool(this, "set_notify_global", v)));
            JSONArray records = loadRecords(this);
            for (int i = 0; i < records.length(); i++) {
                final JSONObject r = records.optJSONObject(i);
                if (r == null) continue;
                notifyCard.addView(switchRow(r.optString("label"), null,
                        r.optBoolean("notify", true), v -> {
                            try { r.put("notify", v); }
                            catch (Exception ignored) {}
                            updateRecord(this, r);
                        }));
            }
            notifyCard.addView(text(t(
                    "Clones run inside MDAuto, so their notifications "
                            + "are posted as MDAuto and use MDAuto's "
                            + "notification settings. The switches are "
                            + "saved per clone; system-level muting per "
                            + "clone is not possible inside the virtual "
                            + "space.",
                    "کلون‌ها داخل MDAuto اجرا می‌شوند، پس اعلان‌هایشان "
                            + "با نام MDAuto و با تنظیمات اعلان MDAuto "
                            + "منتشر می‌شود. کلیدها برای هر کلون ذخیره "
                            + "می‌شوند؛ بی‌صدا کردن سیستمیِ جداگانه برای هر "
                            + "کلون داخل فضای مجازی ممکن نیست."),
                    12, pal.muted, false));
            notifyCard.addView(navRow(t("Notification access settings",
                    "تنظیمات دسترسی اعلان"), null, v -> {
                try {
                    startActivity(new Intent(
                            "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
                } catch (Exception e) {
                    toast(String.valueOf(e.getMessage()));
                }
            }));
            notifyCard.addView(navRow(t("System notification settings",
                    "تنظیمات اعلان سیستم"), null, v -> {
                try {
                    Intent i = new Intent(
                            Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                    i.putExtra(Settings.EXTRA_APP_PACKAGE,
                            getPackageName());
                    startActivity(i);
                } catch (Exception e) {
                    toast(String.valueOf(e.getMessage()));
                }
            }));
            content.addView(notifyCard);

            // ---- Privacy Locker ----
            content.addView(sectionTitle(t("Privacy Locker",
                    "قفل حریم خصوصی")));
            LinearLayout lockerCard = card();
            boolean hasPattern = !clonePrefs(this)
                    .getString("locker_pattern", "").isEmpty();
            lockerCard.addView(switchRow(t("Privacy Locker",
                    "قفل حریم خصوصی"),
                    t("Pattern lock for clones you mark as locked",
                            "قفل الگویی برای کلون‌هایی که قفل‌شان "
                                    + "کرده‌اید"),
                    settingBool(this, "locker_enabled", false), v -> {
                        setSettingBool(this, "locker_enabled", v);
                        if (v && !hasPattern)
                            startActivity(new Intent(this,
                                    PrivacyLockerActivity.class));
                    }));
            lockerCard.addView(navRow(hasPattern
                            ? t("Change pattern", "تغییر الگو")
                            : t("Set pattern", "گذاشتن الگو"),
                    t("At least 4 dots", "حداقل ۴ نقطه"),
                    v -> startActivity(new Intent(this,
                            PrivacyLockerActivity.class))));
            lockerCard.addView(switchRow(t("Fingerprint unlock",
                    "باز کردن با اثر انگشت"),
                    Build.VERSION.SDK_INT >= 28 ? null
                            : t("Needs Android 9 or newer",
                                    "به اندروید ۹ یا بالاتر نیاز دارد"),
                    settingBool(this, "locker_fingerprint", false),
                    v -> setSettingBool(this, "locker_fingerprint", v)));
            int relock = clonePrefs(this).getInt("locker_relock_min", 0);
            lockerCard.addView(navRow(t("Re-lock interval",
                    "فاصلهٔ قفل مجدد"),
                    relock == 0 ? t("Every time", "هر بار")
                            : relock + t(" minutes", " دقیقه"),
                    v -> pickRelock()));
            lockerCard.addView(navRow(t("Recovery contact",
                    "مخاطب بازیابی"),
                    clonePrefs(this).getString("locker_recovery", ""),
                    v -> editTextDialog(t("Recovery contact",
                            "مخاطب بازیابی"),
                            clonePrefs(this).getString("locker_recovery", ""),
                            InputType.TYPE_CLASS_TEXT, value -> {
                                clonePrefs(this).edit().putString(
                                        "locker_recovery", value.trim())
                                        .apply();
                                content.removeAllViews();
                                build();
                            })));
            for (int i = 0; i < records.length(); i++) {
                final JSONObject r = records.optJSONObject(i);
                if (r == null) continue;
                lockerCard.addView(switchRow(
                        t("Lock ", "قفل ") + r.optString("label"), null,
                        r.optBoolean("lock", false), v -> {
                            try { r.put("lock", v); }
                            catch (Exception ignored) {}
                            updateRecord(this, r);
                        }));
            }
            content.addView(lockerCard);

            // ---- Customization defaults ----
            content.addView(sectionTitle(t("Customization",
                    "شخصی‌سازی")));
            LinearLayout customCard = card();
            customCard.addView(navRow(t("Default label suffix",
                    "پسوند پیش‌فرض نام"),
                    clonePrefs(this).getString("set_label_suffix", "+"),
                    v -> editTextDialog(t("Default label suffix",
                            "پسوند پیش‌فرض نام"),
                            clonePrefs(this).getString("set_label_suffix", "+"),
                            InputType.TYPE_CLASS_TEXT, value -> {
                                clonePrefs(this).edit().putString(
                                        "set_label_suffix", value)
                                        .apply();
                                content.removeAllViews();
                                build();
                            })));
            customCard.addView(switchRow(t("Badge on new clones",
                    "نشان روی کلون‌های جدید"), null,
                    settingBool(this, "set_badge_default", true),
                    v -> setSettingBool(this, "set_badge_default", v)));
            customCard.addView(sliderRow(t("Default hue",
                    "رنگ پیش‌فرض (Hue)"), -180, 180,
                    clonePrefs(this).getInt("set_hue", 0),
                    v -> clonePrefs(this).edit().putInt("set_hue", v).apply()));
            customCard.addView(sliderRow(t("Default saturation",
                    "اشباع پیش‌فرض"), 0, 200,
                    clonePrefs(this).getInt("set_sat", 100),
                    v -> clonePrefs(this).edit().putInt("set_sat", v).apply()));
            customCard.addView(sliderRow(t("Default lightness",
                    "روشنایی پیش‌فرض"), 50, 150,
                    clonePrefs(this).getInt("set_light", 100),
                    v -> clonePrefs(this).edit().putInt("set_light", v)
                            .apply()));
            content.addView(customCard);

            // ---- Shortcut / Quick Switch / Lite ----
            content.addView(sectionTitle(t("More", "بیشتر")));
            LinearLayout moreCard = card();
            moreCard.addView(switchRow(t("Auto shortcut",
                    "میانبر خودکار"),
                    t("Add a home-screen shortcut when a clone is "
                            + "created",
                            "وقتی کلون ساخته شد، میانبر صفحهٔ اصلی "
                                    + "اضافه شود"),
                    settingBool(this, "set_auto_shortcut", false),
                    v -> setSettingBool(this, "set_auto_shortcut", v)));
            moreCard.addView(switchRow(t("Quick Switch",
                    "تعویض سریع (Quick Switch)"),
                    t("Ongoing notification to jump between clones",
                            "اعلان ثابت برای پریدن بین کلون‌ها"),
                    settingBool(this, "set_quick_switch", false), v -> {
                        setSettingBool(this, "set_quick_switch", v);
                        refreshQuickSwitch(this);
                    }));
            moreCard.addView(switchRow(t("Lite Mode", "حالت سبک"),
                    t("New clones skip Google Play services / "
                            + "Firebase providers and services inside "
                            + "the virtual space (less background use; "
                            + "some features may stop working)",
                            "کلون‌های جدید داخل فضای مجازی، پرووایدرها و "
                                    + "سرویس‌های Google Play services / "
                                    + "Firebase را رد می‌کنند (مصرف "
                                    + "پس‌زمینه کمتر؛ بعضی قابلیت‌ها ممکن "
                                    + "است کار نکنند)"),
                    settingBool(this, "set_lite", false),
                    v -> setSettingBool(this, "set_lite", v)));
            content.addView(moreCard);

            // ---- FAQ / Feedback / About ----
            LinearLayout aboutCard = card();
            aboutCard.addView(navRow(t("FAQ", "پرسش‌های متداول"), null,
                    v -> startActivity(new Intent(this,
                            FaqActivity.class))));
            aboutCard.addView(navRow(t("Feedback", "بازخورد"), null,
                    v -> startActivity(new Intent(this,
                            FeedbackActivity.class))));
            aboutCard.addView(navRow(t("About", "درباره"), null,
                    v -> startActivity(new Intent(this,
                            AboutActivity.class))));
            content.addView(aboutCard);
        }

        private void pickRelock() {
            final int[] values = {0, 1, 5, 15, 30, 60};
            String[] labels = new String[values.length];
            int current = clonePrefs(this).getInt("locker_relock_min", 0);
            int checked = 0;
            for (int i = 0; i < values.length; i++) {
                labels[i] = values[i] == 0 ? t("Every time", "هر بار")
                        : values[i] + t(" minutes", " دقیقه");
                if (values[i] == current) checked = i;
            }
            new AlertDialog.Builder(this)
                    .setTitle(t("Re-lock interval", "فاصلهٔ قفل مجدد"))
                    .setSingleChoiceItems(labels, checked, (d, which) -> {
                        clonePrefs(this).edit().putInt("locker_relock_min",
                                values[which]).apply();
                        d.dismiss();
                        content.removeAllViews();
                        build();
                    })
                    .show();
        }
    }

    // ==================================================================
    // Privacy Locker: pattern view, set/change, unlock
    // ==================================================================

    static final class PatternView extends View {
        interface Callback {
            void onPattern(List<Integer> pattern);
        }

        private final List<Integer> sequence = new ArrayList<Integer>();
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int dotColor;
        private final int lineColor;
        private float touchX = -1;
        private float touchY = -1;
        Callback callback;

        PatternView(Context ctx, int dotColor, int lineColor) {
            super(ctx);
            this.dotColor = dotColor;
            this.lineColor = lineColor;
            linePaint.setStrokeWidth(Ui.dp(ctx, 4));
            linePaint.setStrokeCap(Paint.Cap.ROUND);
        }

        void reset() {
            sequence.clear();
            touchX = touchY = -1;
            invalidate();
        }

        private float centerX(int index) {
            return getWidth() * (0.2f + 0.3f * (index % 3));
        }

        private float centerY(int index) {
            return getHeight() * (0.2f + 0.3f * (index / 3));
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            linePaint.setColor(lineColor);
            for (int i = 1; i < sequence.size(); i++) {
                canvas.drawLine(centerX(sequence.get(i - 1)),
                        centerY(sequence.get(i - 1)),
                        centerX(sequence.get(i)),
                        centerY(sequence.get(i)), linePaint);
            }
            if (!sequence.isEmpty() && touchX >= 0) {
                int last = sequence.get(sequence.size() - 1);
                canvas.drawLine(centerX(last), centerY(last),
                        touchX, touchY, linePaint);
            }
            float radius = Ui.dp(getContext(), 10);
            for (int i = 0; i < 9; i++) {
                dotPaint.setColor(sequence.contains(i)
                        ? lineColor : dotColor);
                canvas.drawCircle(centerX(i), centerY(i),
                        sequence.contains(i) ? radius * 1.3f : radius,
                        dotPaint);
            }
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX();
            float y = event.getY();
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    sequence.clear();
                    touchX = x;
                    touchY = y;
                    hit(x, y);
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    touchX = x;
                    touchY = y;
                    hit(x, y);
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    touchX = touchY = -1;
                    invalidate();
                    if (callback != null && !sequence.isEmpty())
                        callback.onPattern(
                                new ArrayList<Integer>(sequence));
                    return true;
                default:
                    return super.onTouchEvent(event);
            }
        }

        private void hit(float x, float y) {
            float radius = Math.min(getWidth(), getHeight()) * 0.14f;
            for (int i = 0; i < 9; i++) {
                float dx = x - centerX(i);
                float dy = y - centerY(i);
                if (dx * dx + dy * dy <= radius * radius
                        && !sequence.contains(i))
                    sequence.add(i);
            }
        }
    }

    private static String patternHash(Context ctx, List<Integer> pattern) {
        String salt = clonePrefs(ctx).getString("locker_salt", "");
        if (salt.isEmpty()) {
            byte[] bytes = new byte[16];
            new SecureRandom().nextBytes(bytes);
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) sb.append(String.format("%02x", b));
            salt = sb.toString();
            clonePrefs(ctx).edit().putString("locker_salt", salt).apply();
        }
        StringBuilder joined = new StringBuilder();
        for (int i = 0; i < pattern.size(); i++) {
            if (i > 0) joined.append(',');
            joined.append(pattern.get(i));
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest((salt + ":" + joined)
                    .getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static class PrivacyLockerActivity extends CloneBase {
        private TextView prompt;
        private PatternView patternView;
        private List<Integer> firstEntry;
        private boolean verified;

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            scaffold(t("Privacy Locker", "قفل حریم خصوصی"));
            boolean hasPattern = !clonePrefs(this)
                    .getString("locker_pattern", "").isEmpty();
            verified = !hasPattern;
            prompt = text(hasPattern
                            ? t("Draw your current pattern",
                                    "الگوی فعلی را بکشید")
                            : t("Draw a new pattern (at least 4 dots)",
                                    "الگوی جدید بکشید (حداقل ۴ نقطه)"),
                    15, pal.text, false);
            prompt.setGravity(Gravity.CENTER);
            content.addView(prompt);
            patternView = new PatternView(this, pal.muted, pal.accent);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(300));
            patternView.setLayoutParams(lp);
            patternView.callback = pattern -> onPattern(pattern);
            content.addView(patternView);
        }

        private void onPattern(List<Integer> pattern) {
            if (!verified) {
                if (patternHash(this, pattern).equals(
                        clonePrefs(this).getString("locker_pattern", ""))) {
                    verified = true;
                    prompt.setText(t("Draw a new pattern (at least 4 dots)",
                            "الگوی جدید بکشید (حداقل ۴ نقطه)"));
                } else {
                    toast(t("Wrong pattern", "الگو اشتباه است"));
                }
                patternView.reset();
                return;
            }
            if (pattern.size() < 4) {
                toast(t("Use at least 4 dots", "حداقل ۴ نقطه لازم است"));
                patternView.reset();
                return;
            }
            if (firstEntry == null) {
                firstEntry = pattern;
                prompt.setText(t("Draw it again to confirm",
                        "برای تأیید دوباره بکشید"));
                patternView.reset();
                return;
            }
            if (!firstEntry.equals(pattern)) {
                firstEntry = null;
                prompt.setText(t("Patterns did not match. Draw a new "
                        + "pattern", "الگوها یکی نبودند. الگوی جدید بکشید"));
                patternView.reset();
                return;
            }
            clonePrefs(this).edit()
                    .putString("locker_pattern",
                            patternHash(this, pattern))
                    .putBoolean("locker_enabled", true)
                    .apply();
            toast(t("Pattern saved", "الگو ذخیره شد"));
            finish();
        }
    }

    public static class LockActivity extends CloneBase {
        private String clonePkg;
        private PatternView patternView;

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            clonePkg = getIntent().getStringExtra(EXTRA_CLONE);
            JSONObject record = clonePkg == null ? null
                    : findRecord(this, clonePkg);
            scaffold(record == null ? t("Locked", "قفل است")
                    : record.optString("label"));
            TextView prompt = text(t("Draw your pattern to open",
                    "برای باز کردن، الگو را بکشید"), 15, pal.text, false);
            prompt.setGravity(Gravity.CENTER);
            content.addView(prompt);
            patternView = new PatternView(this, pal.muted, pal.accent);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(300));
            patternView.setLayoutParams(lp);
            patternView.callback = pattern -> {
                if (patternHash(this, pattern).equals(
                        clonePrefs(this).getString("locker_pattern", ""))) {
                    unlock();
                } else {
                    toast(t("Wrong pattern", "الگو اشتباه است"));
                    patternView.reset();
                }
            };
            content.addView(patternView);
            if (settingBool(this, "locker_fingerprint", false)
                    && Build.VERSION.SDK_INT >= 28) {
                content.addView(wideButton(t("Use fingerprint",
                        "استفاده از اثر انگشت"), false,
                        v -> fingerprint()));
                fingerprint();
            }
            String recovery = clonePrefs(this).getString("locker_recovery",
                    "");
            if (!recovery.isEmpty()) {
                content.addView(text(t("Recovery contact: ",
                        "مخاطب بازیابی: ") + recovery, 13, pal.muted,
                        false));
            }
        }

        private void unlock() {
            clonePrefs(this).edit().putLong("last_unlock",
                    System.currentTimeMillis()).apply();
            if (clonePkg != null) launchClone(this, clonePkg);
            finish();
        }

        private void fingerprint() {
            if (Build.VERSION.SDK_INT < 28) return;
            try {
                android.hardware.biometrics.BiometricPrompt prompt =
                        new android.hardware.biometrics.BiometricPrompt
                                .Builder(this)
                                .setTitle(t("Unlock clone",
                                        "باز کردن قفل کلون"))
                                .setNegativeButton(t("Use pattern",
                                                "استفاده از الگو"),
                                        getMainExecutor(),
                                        (dialog, which) -> {})
                                .build();
                prompt.authenticate(new CancellationSignal(),
                        getMainExecutor(),
                        new android.hardware.biometrics.BiometricPrompt
                                .AuthenticationCallback() {
                    @Override public void onAuthenticationSucceeded(
                            android.hardware.biometrics.BiometricPrompt
                                    .AuthenticationResult result) {
                        unlock();
                    }
                });
            } catch (Exception e) {
                toast(String.valueOf(e.getMessage()));
            }
        }
    }

    // ==================================================================
    // FAQ / Feedback / About
    // ==================================================================

    public static class FaqActivity extends CloneBase {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            scaffold(t("FAQ", "پرسش‌های متداول"));
            String[][] faqs = {
                {t("How does cloning work here?",
                        "کلون‌سازی اینجا چطور کار می‌کند؟"),
                 t("MDAuto virtual-installs the app inside itself: "
                         + "it copies the app's APK(s) into MDAuto's "
                         + "private storage, then runs the clone "
                         + "inside MDAuto in its own slot process "
                         + "(:p0..:p99) with isolated data (files, "
                         + "databases, shared preferences, cache and "
                         + "WebView data are separate per clone). "
                         + "No separate app is installed and there is "
                         + "no system install prompt. Split APKs and "
                         + "native libraries are included. There is "
                         + "no clone limit and no ads.",
                         "MDAuto برنامه را داخل خودش نصب مجازی می‌کند: "
                                 + "فایل‌های APK برنامه را به حافظهٔ خصوصی "
                                 + "MDAuto کپی می‌کند و کلون را داخل خود "
                                 + "MDAuto در پروسهٔ اسلات خودش "
                                 + "(:p0..:p99) با داده‌های ایزوله اجرا "
                                 + "می‌کند (فایل‌ها، دیتابیس، تنظیمات، کش و "
                                 + "دادهٔ WebView برای هر کلون جداست). "
                                 + "برنامهٔ جداگانه‌ای نصب نمی‌شود و پیام "
                                 + "نصب سیستمی هم نیست. APKهای چندبخشی و "
                                 + "کتابخانه‌های نیتیو شامل می‌شوند. "
                                 + "محدودیت تعداد و تبلیغات وجود ندارد.")},
                {t("Is this a virtual space?",
                        "این فضای مجازی است؟"),
                 t("Yes. The clone runs inside MDAuto, hosted by "
                         + "predeclared stub activities, services and "
                         + "providers. If MDAuto's clone process is "
                         + "closed, the clone stops too. Its data is "
                         + "fully separate from the original app and "
                         + "from other clones, and deleting the clone "
                         + "deletes that data.",
                         "بله. کلون داخل MDAuto اجرا می‌شود و با اکتیویتی، "
                                 + "سرویس و پرووایدرهای استاب ازپیش‌ثبت‌شده "
                                 + "میزبانی می‌شود. اگر پروسهٔ کلون MDAuto "
                                 + "بسته شود، کلون هم متوقف می‌شود. "
                                 + "داده‌هایش از برنامهٔ اصلی و کلون‌های "
                                 + "دیگر کاملاً جداست و حذف کلون آن داده‌ها "
                                 + "را هم حذف می‌کند.")},
                {t("Why do some clones fail or lose features?",
                        "چرا بعضی کلون‌ها خراب می‌شوند یا قابلیتی را از "
                                + "دست می‌دهند؟"),
                 t("Apps that verify their own signature, package, "
                         + "process or uid environment (many banking "
                         + "and some messaging apps), depend on Google "
                         + "Play services / Firebase identity, hardcode "
                         + "provider authorities (content:// queries "
                         + "still reach the original app), rely on "
                         + "manifest broadcast receivers, alarms or "
                         + "jobs firing while the clone is closed, or "
                         + "load native libraries by absolute system "
                         + "paths may refuse to run, fail to sign in, "
                         + "or lose push notifications inside the "
                         + "virtual space. Simple and moderately "
                         + "complex apps usually launch; failures show "
                         + "an error screen instead of crashing "
                         + "MDAuto.",
                         "برنامه‌هایی که امضا، پکیج، پروسه یا محیط uid "
                                 + "خودشان را بررسی می‌کنند (خیلی از "
                                 + "برنامه‌های بانکی و بعضی پیام‌رسان‌ها)، "
                                 + "به هویت Google Play services / Firebase "
                                 + "وابسته‌اند، authority پرووایدر را ثابت "
                                 + "نوشته‌اند (کوئری‌های content:// هنوز به "
                                 + "برنامهٔ اصلی می‌رسند)، به گیرنده‌های "
                                 + "مانیفست، آلارم یا جاب هنگام بسته بودن "
                                 + "کلون وابسته‌اند، یا کتابخانهٔ نیتیو را با "
                                 + "مسیر مطلق سیستمی بارگذاری می‌کنند، ممکن "
                                 + "است داخل فضای مجازی اجرا نشوند، وارد "
                                 + "حساب نشوند یا اعلان push را از دست "
                                 + "بدهند. برنامه‌های ساده و متوسط معمولاً "
                                 + "اجرا می‌شوند؛ خطاها به‌جای کرش MDAuto، "
                                 + "صفحهٔ خطا نشان می‌دهند.")},
                {t("What about clone notifications?",
                        "اعلان‌های کلون چطور؟"),
                 t("Clones run inside MDAuto, so their notifications "
                         + "are posted as MDAuto and follow MDAuto's "
                         + "notification settings and permissions. "
                         + "Push that depends on Play services identity "
                         + "for the original package may not arrive "
                         + "while the clone is closed.",
                         "کلون‌ها داخل MDAuto اجرا می‌شوند، پس اعلان‌هایشان "
                                 + "با نام MDAuto و طبق تنظیمات و مجوزهای "
                                 + "اعلان MDAuto منتشر می‌شود. Push وابسته به "
                                 + "هویت Play services برای پکیج اصلی ممکن "
                                 + "است وقتی کلون بسته است نرسد.")},
                {t("What do icon hue/saturation/lightness and the badge "
                        + "change?",
                        "رنگ/اشباع/روشنایی آیکن و نشان چه چیزی را تغییر "
                                + "می‌دهند؟"),
                 t("They change how the clone looks in MDAuto's grid "
                         + "and on home-screen shortcuts. The clone's "
                         + "label and icon also appear in recents.",
                         "ظاهر کلون را در شبکهٔ MDAuto و میانبرهای صفحهٔ "
                                 + "اصلی تغییر می‌دهند. نام و آیکن کلون در "
                                 + "برنامه‌های اخیر هم دیده می‌شود.")},
                {t("What is Lite Mode?",
                        "حالت سبک چیست؟"),
                 t("New clones skip Google Play services / Firebase "
                         + "providers and services inside the virtual "
                         + "space, reducing background use. Some "
                         + "features (push, maps, sign-in) may stop "
                         + "working in those clones.",
                         "کلون‌های جدید داخل فضای مجازی، پرووایدرها و "
                                 + "سرویس‌های Google Play services / "
                                 + "Firebase را رد می‌کنند تا مصرف "
                                 + "پس‌زمینه کمتر شود. بعضی قابلیت‌ها "
                                 + "(push، نقشه، ورود) در آن کلون‌ها ممکن "
                                 + "است کار نکنند.")},
                {t("I forgot my pattern. What now?",
                        "الگویم را فراموش کردم. حالا چه؟"),
                 t("Use fingerprint unlock if you enabled it, or ask "
                         + "your recovery contact. The pattern can be "
                         + "changed in clone settings after drawing the "
                         + "current one. Keep the pattern somewhere safe; "
                         + "the lock protects opening clones from "
                         + "MDAuto, shortcuts and Quick Switch.",
                         "اگر اثر انگشت را فعال کرده‌اید از آن استفاده "
                                 + "کنید، یا از مخاطب بازیابی بپرسید. الگو "
                                 + "در تنظیمات کلون بعد از کشیدن الگوی فعلی "
                                 + "قابل تغییر است. الگو را جای امنی نگه "
                                 + "دارید؛ قفل، باز کردن کلون از MDAuto، "
                                 + "میانبر و تعویض سریع را محافظت می‌کند.")},
                {t("How do I delete a clone?",
                        "کلون را چطور حذف کنم؟"),
                 t("Long-press it in the grid and drop it on the red "
                         + "bar, or use \"Delete clone and its data\" "
                         + "in its menu. The clone and all its data "
                         + "are removed from MDAuto's virtual space; "
                         + "the original app is not touched. Clones "
                         + "created by older MDAuto versions as "
                         + "separate installed apps are not used "
                         + "anymore; you can uninstall those from "
                         + "system settings.",
                         "در شبکه رویش نگه دارید و روی نوار قرمز رها کنید، "
                                 + "یا از منویش «حذف کلون و داده‌هایش» را "
                                 + "بزنید. کلون و همهٔ داده‌هایش از فضای "
                                 + "مجازی MDAuto حذف می‌شود؛ برنامهٔ اصلی "
                                 + "دست‌نخورده می‌ماند. کلون‌های نسخه‌های "
                                 + "قدیمی MDAuto که به‌صورت برنامهٔ جدا نصب "
                                 + "شده بودند دیگر استفاده نمی‌شوند؛ "
                                 + "می‌توانید آن‌ها را از تنظیمات سیستم حذف "
                                 + "کنید.")}};
            for (String[] faq : faqs) {
                LinearLayout card = card();
                card.addView(text(faq[0], 15, pal.text, true));
                card.addView(text(faq[1], 13, pal.muted, false));
                content.addView(card);
            }
        }
    }

    public static class FeedbackActivity extends CloneBase {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            scaffold(t("Feedback", "بازخورد"));
            LinearLayout card = card();
            card.addView(text(t(
                    "Tell us what worked and what did not. Feedback is "
                            + "shared through apps you choose; MDAuto "
                            + "has no feedback server.",
                    "بگویید چه چیزی کار کرد و چه چیزی نه. بازخورد از "
                            + "طریق برنامه‌هایی که خودتان انتخاب می‌کنید "
                            + "فرستاده می‌شود؛ MDAuto سرور بازخورد ندارد."),
                    13, pal.muted, false));
            final EditText edit = new EditText(this);
            edit.setHint(t("Your feedback", "بازخورد شما"));
            edit.setMinLines(5);
            edit.setGravity(Gravity.TOP);
            edit.setTextColor(pal.text);
            edit.setHintTextColor(pal.muted);
            edit.setBackground(rounded(pal.card2, 10));
            edit.setPadding(dp(12), dp(10), dp(12), dp(10));
            card.addView(edit);
            content.addView(card);
            content.addView(wideButton(t("Send feedback",
                    "ارسال بازخورد"), true, v -> {
                String body = edit.getText().toString().trim();
                if (body.isEmpty()) {
                    toast(t("Write something first",
                            "اول چیزی بنویسید"));
                    return;
                }
                shareText(t("MDAuto clone feedback",
                        "بازخورد کلون MDAuto"), body);
            }));
            content.addView(wideButton(t("Copy feedback",
                    "کپی بازخورد"), false, v -> {
                copyToClipboard(edit.getText().toString());
                toast(t("Copied", "کپی شد"));
            }));
        }
    }

    public static class AboutActivity extends CloneBase {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            scaffold(t("About app clone", "دربارهٔ کلون برنامه‌ها"));
            LinearLayout card = card();
            card.addView(text(t("MDAuto app clone",
                    "کلون برنامه‌های MDAuto"), 17, pal.text, true));
            card.addView(text(t(
                    "Version 40.0. Clone any installed app into "
                            + "MDAuto's virtual space: it runs inside "
                            + "MDAuto with its own isolated data, "
                            + "label, icon styling and pattern lock. "
                            + "No separate app is installed, no clone "
                            + "limit, no ads, no VIP.\n\nCloning uses "
                            + "MDAuto's own virtualization engine: "
                            + "predeclared stub activities, services "
                            + "and providers in 100 slot processes, "
                            + "DexClassLoader code loading, clone "
                            + "resources and intent redirection.",
                    "نسخهٔ ۴۰٫۰. هر برنامهٔ نصب‌شده را به فضای مجازی "
                            + "MDAuto کلون کنید: داخل خود MDAuto با "
                            + "داده‌های ایزوله، نام، ظاهر آیکن و قفل "
                            + "الگویی خودش اجرا می‌شود. برنامهٔ جداگانه‌ای "
                            + "نصب نمی‌شود، محدودیت تعداد، تبلیغات و VIP "
                            + "وجود ندارد.\n\nکلون‌سازی از موتور "
                            + "مجازی‌سازی خود MDAuto استفاده می‌کند: "
                            + "اکتیویتی، سرویس و پرووایدرهای استاب "
                            + "ازپیش‌ثبت‌شده در ۱۰۰ پروسهٔ اسلات، بارگذاری "
                            + "کد با DexClassLoader، منابع کلون و "
                            + "تغییر مسیر Intent."),
                    13, pal.muted, false));
            content.addView(card);
        }
    }
}
