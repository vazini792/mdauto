package com.mdauto;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Parcel;
import android.util.Base64;
import android.widget.Toast;

import androidx.core.app.NotificationCompat;
import androidx.core.app.RemoteInput;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * MDAuto v12 part A: Locale/Tasker plugin host + phone-side Wear
 * support (own code; protocol constants are the public
 * com.twofortyfouram.locale plugin protocol).
 *
 * PLUGIN HOST
 * Discovery via EDIT_SETTING / EDIT_CONDITION activities, edit via
 * startActivityForResult, execution via FIRE_SETTING broadcast,
 * condition state via ordered QUERY_CONDITION broadcast
 * (16 satisfied / 17 unsatisfied / 18 unknown). The plugin's
 * store-and-forward Bundle is serialized (Parcel + Base64) into a
 * JSON config string that fits in a macro action param:
 *   action  "plugin_action"    param = config, param2 = out variable
 *   constraint "plugin_condition" param = config
 * Tasker variable replacement: bundle string values containing
 * %name are substituted from macro variables and the replaced keys
 * are announced in the VARIABLE_REPLACE_KEYS extras.
 *
 * WEAR (honest scope)
 * Without Google Play Services there is no Wearable Data Layer, so
 * a real Wear OS companion (watch app, complications, tiles, data
 * sync, fall/activity detection) cannot live in this single phone
 * APK: that needs a separate Wear OS APK + play-services-wearable.
 * What IS real here, phone-side only:
 *  - WearableExtender notifications: actions + RemoteInput voice
 *    reply that surface on a paired watch through the phone's
 *    notification bridging (no Play Services in our process).
 *  - A token-authenticated line-protocol command channel over
 *    Wi-Fi TCP and Bluetooth RFCOMM (WearSocketService) that any
 *    watch/companion/other device can speak: AUTH/EVENT/PING in,
 *    MSG out. Received events fire the existing "wear_event"
 *    trigger; the existing "wear_send" action posts the wearable
 *    notification, keeps the legacy com.mdauto.WEAR_NOTIFY
 *    broadcast, and pushes MSG to connected channel clients.
 */
public final class V12PluginWear {
    private V12PluginWear() {}

    // ---------- Locale/Tasker protocol constants (public spec) ----------
    public static final String ACTION_EDIT_SETTING =
            "com.twofortyfouram.locale.intent.action.EDIT_SETTING";
    public static final String ACTION_EDIT_CONDITION =
            "com.twofortyfouram.locale.intent.action.EDIT_CONDITION";
    public static final String ACTION_FIRE_SETTING =
            "com.twofortyfouram.locale.intent.action.FIRE_SETTING";
    public static final String ACTION_QUERY_CONDITION =
            "com.twofortyfouram.locale.intent.action.QUERY_CONDITION";
    public static final String ACTION_REQUEST_QUERY =
            "com.twofortyfouram.locale.intent.action.REQUEST_QUERY";
    public static final String EXTRA_BUNDLE =
            "com.twofortyfouram.locale.intent.extra.BUNDLE";
    public static final String EXTRA_STRING_BLURB =
            "com.twofortyfouram.locale.intent.extra.BLURB";
    public static final String EXTRA_STRING_BREADCRUMB =
            "com.twofortyfouram.locale.intent.extra.BREADCRUMB";
    public static final String EXTRA_ACTIVITY =
            "com.twofortyfouram.locale.intent.extra.ACTIVITY";
    public static final String EXTRA_VARIABLE_REPLACE_KEYS_TASKER =
            "net.dinglisch.android.tasker.extras.VARIABLE_REPLACE_KEYS";
    public static final int RESULT_CONDITION_SATISFIED = 16;
    public static final int RESULT_CONDITION_UNSATISFIED = 17;
    public static final int RESULT_CONDITION_UNKNOWN = 18;

    public static final String ACTION_PLUGIN = "plugin_action";
    public static final String CONSTRAINT_PLUGIN = "plugin_condition";
    public static final String ACTION_WEAR_SEND = "wear_send";
    public static final String TRIGGER_WEAR = "wear_event";
    public static final String CONSTRAINT_WEAR = "wear_connected";
    public static final String WEAR_ACTION =
            "com.mdauto.WEAR_ACTION";
    public static final String LEGACY_WEAR_NOTIFY = "com.mdauto.WEAR_NOTIFY";

    private static final String PREFS = "mdauto_v12";

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ==================================================================
    // Plugin host
    // ==================================================================

    /** One discovered plugin (setting action or condition). */
    public static final class PluginInfo {
        public String kind;          // "setting" | "condition"
        public String label;
        public String packageName;
        public String activityClass; // EDIT_* activity
        public String receiverClass; // FIRE/QUERY receiver, may be null

        @Override public String toString() {
            return label + " (" + packageName + ")";
        }
    }

    public interface PickerCallback {
        void onPicked(PluginInfo plugin);
    }

    public interface ConditionCallback {
        void onResult(int resultCode); // 16 / 17 / 18
    }

    private static volatile PluginInfo lastPicked = null;

    /** Discover installed Locale/Tasker plugins of the given kind
     *  ("setting" or "condition"). Needs QUERY_ALL_PACKAGES (already
     *  declared) or the <queries> entries in the manifest snippet. */
    public static List<PluginInfo> discoverPlugins(Context ctx, String kind) {
        boolean condition = "condition".equals(kind);
        Intent probe = new Intent(
                condition ? ACTION_EDIT_CONDITION : ACTION_EDIT_SETTING);
        List<PluginInfo> out = new ArrayList<>();
        PackageManager pm = ctx.getPackageManager();
        List<ResolveInfo> found;
        try {
            found = pm.queryIntentActivities(probe, 0);
        } catch (Exception e) {
            return out;
        }
        Set<String> seen = new HashSet<>();
        for (ResolveInfo ri : found) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            String cls = ri.activityInfo.name;
            if (ctx.getPackageName().equals(pkg)) continue; // not ourselves
            if (!seen.add(pkg + "/" + cls)) continue;
            PluginInfo p = new PluginInfo();
            p.kind = condition ? "condition" : "setting";
            CharSequence label = ri.loadLabel(pm);
            p.label = label == null ? pkg : label.toString();
            p.packageName = pkg;
            p.activityClass = cls;
            p.receiverClass = findReceiver(ctx, pkg,
                    condition ? ACTION_QUERY_CONDITION : ACTION_FIRE_SETTING);
            out.add(p);
        }
        Collections.sort(out, (a, b) ->
                a.label.compareToIgnoreCase(b.label));
        return out;
    }

    private static String findReceiver(Context ctx, String pkg, String action) {
        try {
            Intent probe = new Intent(action).setPackage(pkg);
            List<ResolveInfo> rs = ctx.getPackageManager()
                    .queryBroadcastReceivers(probe, 0);
            for (ResolveInfo ri : rs) {
                if (ri.activityInfo != null
                        && pkg.equals(ri.activityInfo.packageName))
                    return ri.activityInfo.name;
            }
        } catch (Exception ignored) {}
        return null;
    }

    /** Launch the plugin's edit activity. Integrator forwards
     *  onActivityResult to handleEditResult(...). */
    public static void launchEdit(Activity a, PluginInfo plugin,
                                  String existingConfig, int requestCode) {
        lastPicked = plugin;
        Intent i = new Intent("condition".equals(plugin.kind)
                ? ACTION_EDIT_CONDITION : ACTION_EDIT_SETTING);
        i.setComponent(new ComponentName(plugin.packageName,
                plugin.activityClass));
        i.putExtra(EXTRA_STRING_BREADCRUMB, "MDAuto");
        Bundle prior = bundleFromConfig(existingConfig);
        if (prior != null) i.putExtra(EXTRA_BUNDLE, prior);
        a.startActivityForResult(i, requestCode);
    }

    /** Convert an edit-activity result into a storable config string
     *  for a macro param. Returns null when cancelled/invalid. */
    public static String handleEditResult(int resultCode, Intent data) {
        return handleEditResult(lastPicked, resultCode, data);
    }

    public static String handleEditResult(PluginInfo plugin, int resultCode,
                                          Intent data) {
        if (plugin == null || resultCode != Activity.RESULT_OK
                || data == null) return null;
        Bundle bundle = data.getBundleExtra(EXTRA_BUNDLE);
        String blurb = data.getStringExtra(EXTRA_STRING_BLURB);
        return encodeConfig(plugin, bundle, blurb);
    }

    /** Serialize plugin identity + store-and-forward bundle into the
     *  JSON string stored in Macro.ActionItem.param. */
    public static String encodeConfig(PluginInfo plugin, Bundle bundle,
                                      String blurb) {
        try {
            JSONObject o = new JSONObject();
            o.put("v", 1);
            o.put("kind", plugin.kind);
            o.put("pkg", plugin.packageName);
            o.put("activity", plugin.activityClass);
            if (plugin.receiverClass != null)
                o.put("receiver", plugin.receiverClass);
            o.put("label", plugin.label == null ? "" : plugin.label);
            o.put("blurb", blurb == null ? "" : blurb);
            o.put("bundle", bundle == null ? "" : bundleToBase64(bundle));
            return o.toString();
        } catch (Exception e) {
            return null;
        }
    }

    public static PluginInfo pluginFromConfig(String config) {
        try {
            JSONObject o = new JSONObject(config);
            PluginInfo p = new PluginInfo();
            p.kind = o.optString("kind", "setting");
            p.packageName = o.optString("pkg", "");
            p.activityClass = o.optString("activity", "");
            p.receiverClass = o.optString("receiver", null);
            p.label = o.optString("label", p.packageName);
            return p.packageName.isEmpty() ? null : p;
        } catch (Exception e) {
            return null;
        }
    }

    public static String blurbFromConfig(String config) {
        try {
            JSONObject o = new JSONObject(config);
            String b = o.optString("blurb", "");
            return b.isEmpty() ? o.optString("label", "") : b;
        } catch (Exception e) {
            return "";
        }
    }

    public static Bundle bundleFromConfig(String config) {
        if (config == null || config.trim().isEmpty()) return null;
        try {
            String b64 = new JSONObject(config).optString("bundle", "");
            return b64.isEmpty() ? null : bundleFromBase64(b64);
        } catch (Exception e) {
            return null;
        }
    }

    static String bundleToBase64(Bundle bundle) {
        Parcel p = Parcel.obtain();
        try {
            bundle.writeToParcel(p, 0);
            byte[] bytes = p.marshall();
            // Locale spec: bundle must stay under 25 KB serialized.
            if (bytes.length > 25 * 1024)
                throw new IllegalArgumentException(
                        "plugin bundle too large: " + bytes.length);
            return Base64.encodeToString(bytes, Base64.NO_WRAP);
        } finally {
            p.recycle();
        }
    }

    static Bundle bundleFromBase64(String b64) {
        byte[] bytes = Base64.decode(b64, Base64.NO_WRAP);
        Parcel p = Parcel.obtain();
        try {
            p.unmarshall(bytes, 0, bytes.length);
            p.setDataPosition(0);
            Bundle b = p.readBundle(V12PluginWear.class.getClassLoader());
            if (b != null) b.setClassLoader(
                    V12PluginWear.class.getClassLoader());
            return b;
        } finally {
            p.recycle();
        }
    }

    /** Copy the stored bundle, substituting %variable references in
     *  string values from macro vars; returns replaced keys. */
    private static List<String> substituteVars(Bundle bundle,
                                               Map<String, String> vars) {
        List<String> replaced = new ArrayList<>();
        if (bundle == null || vars == null || vars.isEmpty())
            return replaced;
        for (String key : new ArrayList<>(bundle.keySet())) {
            Object v;
            try { v = bundle.get(key); } catch (Exception e) { continue; }
            if (!(v instanceof String)) continue;
            String s = (String) v;
            if (!s.contains("%")) continue;
            String out = s;
            for (Map.Entry<String, String> e : vars.entrySet()) {
                if (e.getKey() == null || e.getValue() == null) continue;
                out = out.replace("%" + e.getKey(), e.getValue());
            }
            if (!out.equals(s)) {
                bundle.putString(key, out);
                replaced.add(key);
            }
        }
        return replaced;
    }

    private static Intent pluginIntent(String action, PluginInfo p,
                                       String config,
                                       Map<String, String> vars) {
        Intent i = new Intent(action);
        if (p.receiverClass != null && !p.receiverClass.isEmpty())
            i.setComponent(new ComponentName(p.packageName, p.receiverClass));
        else
            i.setPackage(p.packageName);
        Bundle bundle = bundleFromConfig(config);
        if (bundle == null) bundle = new Bundle();
        List<String> replaced = substituteVars(bundle, vars);
        i.putExtra(EXTRA_BUNDLE, bundle);
        String blurb = blurbFromConfig(config);
        if (!blurb.isEmpty()) i.putExtra(EXTRA_STRING_BLURB, blurb);
        if (!replaced.isEmpty()) {
            String[] keys = replaced.toArray(new String[0]);
            i.putExtra(EXTRA_VARIABLE_REPLACE_KEYS_TASKER, keys);
        }
        return i;
    }

    /**
     * Fire a configured plugin setting (FIRE_SETTING broadcast).
     * Uses an ordered broadcast so Tasker-style plugins can report
     * a result code; waits up to timeoutMs off the calling thread's
     * perspective (call from a background thread). Returns a
     * human-readable result for the macro log.
     */
    public static String fireSetting(Context ctx, String config,
                                     Map<String, String> vars,
                                     int timeoutMs) {
        PluginInfo p = pluginFromConfig(config);
        if (p == null) return "Error: invalid plugin config";
        if (!isPackageInstalled(ctx, p.packageName))
            return "Error: plugin app not installed: " + p.packageName;
        Intent i = pluginIntent(ACTION_FIRE_SETTING, p, config, vars);
        final int[] code = {Integer.MIN_VALUE};
        final String[] data = {null};
        final CountDownLatch latch = new CountDownLatch(1);
        HandlerThread ht = new HandlerThread("mdauto-plugin-fire");
        ht.start();
        BroadcastReceiver result = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent intent) {
                code[0] = getResultCode();
                data[0] = getResultData();
                latch.countDown();
            }
        };
        try {
            ctx.sendOrderedBroadcast(i, null, result,
                    new Handler(ht.getLooper()), Activity.RESULT_OK,
                    null, null);
            boolean done = latch.await(Math.max(500, timeoutMs),
                    TimeUnit.MILLISECONDS);
            String name = p.label + " (" + p.packageName + ")";
            if (!done)
                return "Plugin fired (no result within " + timeoutMs
                        + "ms): " + name;
            // Tasker result codes: 0 ok, 1 pending, 2 canceled, -1 failed.
            if (code[0] == Activity.RESULT_OK || code[0] == 0)
                return "Plugin fired: " + name
                        + (data[0] == null ? "" : " — " + data[0]);
            return "Plugin result code " + code[0] + ": " + name
                    + (data[0] == null ? "" : " — " + data[0]);
        } catch (Exception e) {
            return "Error firing plugin " + p.packageName + ": " + e;
        } finally {
            ht.quitSafely();
        }
    }

    /** Query a plugin condition asynchronously (ordered broadcast). */
    public static void queryConditionAsync(Context ctx, String config,
                                           Map<String, String> vars,
                                           final ConditionCallback cb) {
        PluginInfo p = pluginFromConfig(config);
        if (p == null || !isPackageInstalled(ctx, p.packageName)) {
            if (cb != null) cb.onResult(RESULT_CONDITION_UNKNOWN);
            return;
        }
        Intent i = pluginIntent(ACTION_QUERY_CONDITION, p, config, vars);
        BroadcastReceiver result = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent intent) {
                if (cb != null) cb.onResult(getResultCode());
            }
        };
        try {
            ctx.sendOrderedBroadcast(i, null, result, null,
                    RESULT_CONDITION_UNKNOWN, null, null);
        } catch (Exception e) {
            if (cb != null) cb.onResult(RESULT_CONDITION_UNKNOWN);
        }
    }

    /** Synchronous query for constraint evaluation. Blocking; call
     *  off the UI thread. Returns 16/17/18. */
    public static int queryCondition(Context ctx, String config,
                                     Map<String, String> vars,
                                     int timeoutMs) {
        final int[] code = {RESULT_CONDITION_UNKNOWN};
        final CountDownLatch latch = new CountDownLatch(1);
        HandlerThread ht = new HandlerThread("mdauto-plugin-query");
        ht.start();
        try {
            PluginInfo p = pluginFromConfig(config);
            if (p == null || !isPackageInstalled(ctx, p.packageName))
                return RESULT_CONDITION_UNKNOWN;
            Intent i = pluginIntent(ACTION_QUERY_CONDITION, p, config, vars);
            BroadcastReceiver result = new BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent intent) {
                    code[0] = getResultCode();
                    latch.countDown();
                }
            };
            ctx.sendOrderedBroadcast(i, null, result,
                    new Handler(ht.getLooper()),
                    RESULT_CONDITION_UNKNOWN, null, null);
            latch.await(Math.max(500, timeoutMs), TimeUnit.MILLISECONDS);
            return code[0];
        } catch (Exception e) {
            return RESULT_CONDITION_UNKNOWN;
        } finally {
            ht.quitSafely();
        }
    }

    static boolean isPackageInstalled(Context ctx, String pkg) {
        try {
            ctx.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Receiver for ACTION_REQUEST_QUERY: a condition plugin asking
     * the host to re-query it (spec: EXTRA_ACTIVITY must be present,
     * otherwise ignore). We log it and fire a "plugin_requery"
     * trigger so macros/integrator can re-evaluate; declare exported
     * in the manifest (see snippet). It grants no privileged action,
     * so an unauthenticated sender can at most cause a re-query.
     */
    public static class RequestQueryReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context ctx, Intent intent) {
            if (intent == null
                    || !ACTION_REQUEST_QUERY.equals(intent.getAction()))
                return;
            String activity = intent.getStringExtra(EXTRA_ACTIVITY);
            if (activity == null || activity.isEmpty()) return;
            LogStore.add(ctx, "Plugin", "plugin_requery",
                    "Re-query requested by " + activity);
            Map<String, String> vars = new HashMap<>();
            vars.put("plugin_activity", activity);
            Engine.fireText(ctx, "plugin_requery", activity, vars);
        }
    }

    /** Plugin picker dialog. onPicked receives the chosen plugin;
     *  the integrator then calls launchEdit(...) (or use
     *  showPluginPickerAndEdit for the one-step flow). */
    public static void showPluginPicker(final Activity a, String kind,
                                        final PickerCallback cb) {
        final List<PluginInfo> plugins = discoverPlugins(a, kind);
        if (plugins.isEmpty()) {
            new AlertDialog.Builder(a)
                    .setTitle(V11.t(a, "Plugins", "افزونه‌ها"))
                    .setMessage(V11.t(a,
                        "No Locale/Tasker plugins found. Install a plugin "
                        + "app (it must expose an EDIT_SETTING or "
                        + "EDIT_CONDITION activity), then try again.",
                        "افزونهٔ Locale/Tasker پیدا نشد. یک برنامهٔ افزونه "
                        + "نصب کنید و دوباره تلاش کنید."))
                    .setPositiveButton("OK", null).show();
            return;
        }
        String[] labels = new String[plugins.size()];
        for (int i = 0; i < plugins.size(); i++)
            labels[i] = plugins.get(i).label + "\n"
                    + plugins.get(i).packageName;
        new AlertDialog.Builder(a)
                .setTitle(V11.t(a,
                        "condition".equals(kind)
                                ? "Plugin condition" : "Plugin action",
                        "condition".equals(kind)
                                ? "شرط افزونه" : "اکشن افزونه"))
                .setItems(labels, (d, which) -> {
                    lastPicked = plugins.get(which);
                    if (cb != null) cb.onPicked(plugins.get(which));
                })
                .setNegativeButton(V11.t(a, "Cancel", "لغو"), null)
                .show();
    }

    /** One-step picker + edit launch. Integrator's onActivityResult
     *  (same requestCode) calls handleEditResult(resultCode, data)
     *  and stores the returned config string in the macro param. */
    public static void showPluginPickerAndEdit(final Activity a,
                                               final String kind,
                                               final String existingConfig,
                                               final int requestCode) {
        showPluginPicker(a, kind, plugin -> {
            try {
                launchEdit(a, plugin, existingConfig, requestCode);
            } catch (Exception e) {
                Toast.makeText(a, "Plugin edit failed: " + e.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    // ==================================================================
    // Wear: wearable notifications (no Play Services)
    // ==================================================================

    private static final String WEAR_CHANNEL = "mdauto_wear";
    private static final String KEY_REMOTE_INPUT = "wear_reply";

    /**
     * Post a notification with WearableExtender actions + a
     * RemoteInput reply. On a paired watch these surface through
     * the phone's notification bridging; taps/replies come back to
     * WearActionReceiver and fire the wear_event trigger.
     * actionLabels: comma-separated button labels (may be empty;
     * a Reply action is always added). Returns notification id.
     */
    public static int postWearNotification(Context ctx, String title,
                                           String text,
                                           String actionLabels) {
        NotificationManager nm = (NotificationManager)
                ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return -1;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(
                    WEAR_CHANNEL, "MDAuto Wear",
                    NotificationManager.IMPORTANCE_DEFAULT));
        }
        int id = (int) (System.currentTimeMillis() % 100000) + 700000;
        NotificationCompat.Builder b =
                new NotificationCompat.Builder(ctx, WEAR_CHANNEL)
                        .setSmallIcon(V6.notificationIconRes(ctx))
                        .setContentTitle(title == null ? "MDAuto" : title)
                        .setContentText(text == null ? "" : text)
                        .setStyle(new NotificationCompat.BigTextStyle()
                                .bigText(text == null ? "" : text))
                        .setAutoCancel(true);
        NotificationCompat.WearableExtender extender =
                new NotificationCompat.WearableExtender();
        List<String> labels = new ArrayList<>();
        if (actionLabels != null) {
            for (String s : actionLabels.split(",")) {
                String t = s.trim();
                if (!t.isEmpty() && labels.size() < 3) labels.add(t);
            }
        }
        int idx = 0;
        for (String label : labels) {
            NotificationCompat.Action act = new NotificationCompat.Action(
                    android.R.drawable.ic_menu_send, label,
                    wearPendingIntent(ctx, id, idx++, label, text));
            b.addAction(act);
            extender.addAction(act);
        }
        RemoteInput remoteInput = new RemoteInput.Builder(KEY_REMOTE_INPUT)
                .setLabel(V11.t(ctx, "Reply", "پاسخ")).build();
        NotificationCompat.Action reply = new NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_send,
                V11.t(ctx, "Reply", "پاسخ"),
                wearPendingIntent(ctx, id, 99, "reply", text))
                .addRemoteInput(remoteInput).build();
        b.addAction(reply);
        extender.addAction(reply);
        b.extend(extender);
        nm.notify(id, b.build());
        return id;
    }

    private static PendingIntent wearPendingIntent(Context ctx, int id,
                                                   int idx, String event,
                                                   String data) {
        Intent i = new Intent(ctx, WearActionReceiver.class)
                .setAction(WEAR_ACTION)
                .putExtra("event", event)
                .putExtra("data", data == null ? "" : data)
                .putExtra("notification_id", id);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT
                | (Build.VERSION.SDK_INT >= 23
                        ? PendingIntent.FLAG_IMMUTABLE : 0);
        // RemoteInput replies need a mutable PendingIntent on API 31+.
        if ("reply".equals(event) && Build.VERSION.SDK_INT >= 31)
            flags = PendingIntent.FLAG_UPDATE_CURRENT
                    | PendingIntent.FLAG_MUTABLE;
        return PendingIntent.getBroadcast(ctx, id * 10 + idx, i, flags);
    }

    /** Receives wearable notification action taps / voice replies
     *  and fires wear_event with wear_event/wear_data/wear_reply. */
    public static class WearActionReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context ctx, Intent intent) {
            if (intent == null) return;
            String event = intent.getStringExtra("event");
            String data = intent.getStringExtra("data");
            String reply = "";
            Bundle results = RemoteInput.getResultsFromIntent(intent);
            if (results != null) {
                CharSequence cs = results.getCharSequence(KEY_REMOTE_INPUT);
                if (cs != null) reply = cs.toString();
            }
            int id = intent.getIntExtra("notification_id", -1);
            if (id >= 0) {
                NotificationManager nm = (NotificationManager)
                        ctx.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) nm.cancel(id);
            }
            prefs(ctx).edit()
                    .putString("wear_last_reply",
                            reply.isEmpty()
                                    ? (event == null ? "" : event)
                                    : reply)
                    .putLong("wear_last_reply_at",
                            System.currentTimeMillis()).apply();
            Map<String, String> vars = new HashMap<>();
            vars.put("wear_event", event == null ? "" : event);
            vars.put("wear_data", data == null ? "" : data);
            vars.put("wear_reply", reply);
            Engine.fireText(ctx, TRIGGER_WEAR,
                    event == null ? "" : event, vars);
        }
    }

    // ==================================================================
    // Wear: Wi-Fi TCP + Bluetooth RFCOMM command channel
    // ==================================================================

    public static final int DEFAULT_WEAR_PORT = 38765;
    private static final UUID WEAR_BT_UUID =
            UUID.fromString("6d646175-746f-7765-6172-000000000001");

    /** Wait (blocking, macro thread) for the next watch reply /
     *  action tap after now; returns it or "" on timeout. */
    public static String awaitWearReply(Context ctx, int timeoutSec) {
        long start = System.currentTimeMillis();
        long deadline = start
                + Math.max(1, Math.min(3600, timeoutSec)) * 1000L;
        while (System.currentTimeMillis() < deadline) {
            long at = prefs(ctx).getLong("wear_last_reply_at", 0);
            if (at > start)
                return prefs(ctx).getString("wear_last_reply", "");
            try { Thread.sleep(400); }
            catch (InterruptedException e) { return ""; }
        }
        return "";
    }

    public static int wearPort(Context ctx) {
        return prefs(ctx).getInt("wear_port", DEFAULT_WEAR_PORT);
    }

    /** Shared secret clients must present (AUTH <token>). Generated
     *  once; shown in the Wear dialog for pairing a companion. */
    public static String wearToken(Context ctx) {
        String t = prefs(ctx).getString("wear_token", null);
        if (t == null || t.isEmpty()) {
            t = UUID.randomUUID().toString().replace("-", "")
                    .substring(0, 16);
            prefs(ctx).edit().putString("wear_token", t).apply();
        }
        return t;
    }

    /** Rotate the channel token; connected clients keep their
     *  session, new clients must present the new token. */
    public static String rotateWearToken(Context ctx) {
        String t = UUID.randomUUID().toString().replace("-", "")
                .substring(0, 16);
        prefs(ctx).edit().putString("wear_token", t).apply();
        return t;
    }

    public static void startWearServer(Context ctx) {
        wearToken(ctx); // ensure a token exists before clients connect
        Intent i = new Intent(ctx, WearSocketService.class);
        if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i);
        else ctx.startService(i);
    }

    public static void stopWearServer(Context ctx) {
        ctx.stopService(new Intent(ctx, WearSocketService.class));
    }

    public static boolean wearServerRunning() {
        return WearSocketService.running;
    }

    public static int wearClientCount() {
        return WearSocketService.clientWriters.size();
    }

    /** Push a line to all authenticated channel clients. */
    public static int sendToWearClients(String text) {
        int sent = 0;
        for (PrintWriter w
                : new ArrayList<>(WearSocketService.clientWriters)) {
            try {
                w.println("MSG " + (text == null ? "" : text
                        .replace("\n", " ")));
                w.flush();
                if (w.checkError()) {
                    WearSocketService.clientWriters.remove(w);
                    try { w.close(); } catch (Exception ignored) {}
                } else sent++;
            } catch (Exception ignored) {
                WearSocketService.clientWriters.remove(w);
            }
        }
        return sent;
    }

    /**
     * Foreground service speaking the wear line protocol on Wi-Fi
     * TCP (wearPort) and, best-effort, Bluetooth RFCOMM:
     *   client -> "AUTH <token>"  then "EVENT <name> <data...>",
     *             "PING" (-> "PONG"), "QUIT"
     *   server -> "OK", "ERR ...", "MSG <text>" (wear_send push)
     * EVENT fires the wear_event trigger. Unauthenticated clients
     * are dropped after one line / 10 s. This is a companion
     * channel, not Wear OS Data Layer (see class doc).
     */
    public static class WearSocketService extends Service {
        static volatile boolean running = false;
        static final Set<PrintWriter> clientWriters =
                Collections.synchronizedSet(new HashSet<PrintWriter>());
        static final Set<Runnable> clientClosers =
                Collections.synchronizedSet(new HashSet<Runnable>());
        private static final int MAX_CLIENTS = 8;
        private static final int MAX_LINE = 4096;
        private final java.util.concurrent.atomic.AtomicInteger
                activeClients =
                new java.util.concurrent.atomic.AtomicInteger();
        private ServerSocket serverSocket;
        private BluetoothServerSocket btServerSocket;
        private volatile boolean stop = false;

        @Override public IBinder onBind(Intent intent) { return null; }

        @Override public int onStartCommand(Intent intent, int flags,
                                            int startId) {
            if (running) return START_STICKY;
            stop = false;
            running = true;
            startForeground(700001, foregroundNotification());
            final Context app = getApplicationContext();
            new Thread(() -> tcpLoop(app), "mdauto-wear-tcp").start();
            new Thread(() -> btLoop(app), "mdauto-wear-bt").start();
            return START_STICKY;
        }

        private Notification foregroundNotification() {
            NotificationManager nm = (NotificationManager)
                    getSystemService(Context.NOTIFICATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 26 && nm != null) {
                nm.createNotificationChannel(new NotificationChannel(
                        WEAR_CHANNEL, "MDAuto Wear",
                        NotificationManager.IMPORTANCE_LOW));
            }
            return new NotificationCompat.Builder(this, WEAR_CHANNEL)
                    .setSmallIcon(V6.notificationIconRes(this))
                    .setContentTitle("MDAuto Wear channel")
                    .setContentText("Listening on port " + wearPort(this)
                            + " (token required)")
                    .setOngoing(true)
                    .build();
        }

        private void tcpLoop(Context app) {
            try {
                serverSocket = new ServerSocket(wearPort(app));
                while (!stop) {
                    final Socket s = serverSocket.accept();
                    try { s.setSoTimeout(10000); }
                    catch (Exception ignored) {}
                    new Thread(() -> handleClient(app, s,
                            () -> new BufferedReader(new InputStreamReader(
                                    s.getInputStream(),
                                    StandardCharsets.UTF_8)),
                            () -> new PrintWriter(new OutputStreamWriter(
                                    s.getOutputStream(),
                                    StandardCharsets.UTF_8), true),
                            () -> { try { s.close(); }
                                    catch (Exception ignored) {} }),
                            "mdauto-wear-client").start();
                }
            } catch (Exception e) {
                if (!stop) LogStore.add(app, "Wear", TRIGGER_WEAR,
                        "TCP listener stopped: " + e.getMessage());
            }
        }

        private void btLoop(Context app) {
            for (int attempt = 0; attempt < 5 && !stop; attempt++) {
              try {
                if (Build.VERSION.SDK_INT >= 31
                        && checkSelfPermission(
                                "android.permission.BLUETOOTH_CONNECT")
                                != PackageManager.PERMISSION_GRANTED)
                    return; // TCP still works; BT needs the runtime grant
                BluetoothAdapter adapter =
                        BluetoothAdapter.getDefaultAdapter();
                if (adapter == null || !adapter.isEnabled()) return;
                btServerSocket = adapter
                        .listenUsingRfcommWithServiceRecord(
                                "MDAutoWear", WEAR_BT_UUID);
                while (!stop) {
                    final BluetoothSocket s = btServerSocket.accept();
                    new Thread(() -> handleClient(app, null,
                            () -> new BufferedReader(new InputStreamReader(
                                    s.getInputStream(),
                                    StandardCharsets.UTF_8)),
                            () -> new PrintWriter(new OutputStreamWriter(
                                    s.getOutputStream(),
                                    StandardCharsets.UTF_8), true),
                            () -> { try { s.close(); }
                                    catch (Exception ignored) {} }),
                            "mdauto-wear-bt-client").start();
                }
              } catch (Exception ignored) {
                // Bluetooth unavailable/off: Wi-Fi channel
                // unaffected; retry with backoff (adapter may be
                // switched on later).
                try { Thread.sleep(5000L * (attempt + 1)); }
                catch (InterruptedException e) { return; }
              }
            }
        }

        private interface ReaderFactory {
            BufferedReader open() throws Exception;
        }
        private interface WriterFactory {
            PrintWriter open() throws Exception;
        }

        private String readLineCapped(BufferedReader in)
                throws Exception {
            StringBuilder sb = new StringBuilder();
            int c;
            while ((c = in.read()) != -1) {
                if (c == '\n') return sb.toString();
                if (c != '\r') sb.append((char) c);
                if (sb.length() > MAX_LINE)
                    throw new Exception("line too long");
            }
            return sb.length() == 0 ? null : sb.toString();
        }

        private void handleClient(Context app, Socket tcpSocket,
                ReaderFactory rf, WriterFactory wf, Runnable closer) {
            if (activeClients.incrementAndGet() > MAX_CLIENTS) {
                activeClients.decrementAndGet();
                closer.run();
                return;
            }
            clientClosers.add(closer);
            PrintWriter out = null;
            long lastEventAt = 0;
            int eventsThisMinute = 0;
            long minuteStart = System.currentTimeMillis();
            try {
                BufferedReader in = rf.open();
                out = wf.open();
                String first = readLineCapped(in);
                String expected = "AUTH " + wearToken(app);
                boolean authOk = first != null
                        && java.security.MessageDigest.isEqual(
                                first.trim().getBytes(
                                        StandardCharsets.UTF_8),
                                expected.getBytes(
                                        StandardCharsets.UTF_8));
                if (!authOk) {
                    out.println("ERR unauthorized");
                    out.flush();
                    return;
                }
                if (tcpSocket != null) {
                    try { tcpSocket.setSoTimeout(180000); }
                    catch (Exception ignored) {}
                }
                out.println("OK MDAuto wear channel");
                out.flush();
                clientWriters.add(out);
                String line;
                while (!stop && (line = readLineCapped(in)) != null) {
                    line = line.trim();
                    if (line.equals("PING")) {
                        out.println("PONG");
                        out.flush();
                    } else if (line.equals("QUIT")) {
                        break;
                    } else if (line.startsWith("EVENT ")) {
                        long nowMs = System.currentTimeMillis();
                        if (nowMs - minuteStart > 60000) {
                            minuteStart = nowMs;
                            eventsThisMinute = 0;
                        }
                        if (nowMs - lastEventAt < 200
                                || ++eventsThisMinute > 60) {
                            out.println("ERR rate_limited");
                            out.flush();
                            continue;
                        }
                        lastEventAt = nowMs;
                        String rest = line.substring(6).trim();
                        String name = rest;
                        String data = "";
                        int sp = rest.indexOf(' ');
                        if (sp > 0) {
                            name = rest.substring(0, sp);
                            data = rest.substring(sp + 1);
                        }
                        if ("battery".equalsIgnoreCase(name)
                                || "wear_battery".equalsIgnoreCase(name)) {
                            try {
                                int pct = Integer.parseInt(
                                        data.trim());
                                if (pct >= 0 && pct <= 100)
                                    prefs(app).edit().putInt(
                                            "wear_battery", pct)
                                            .apply();
                            } catch (Exception ignored) {}
                        }
                        Map<String, String> vars = new HashMap<>();
                        vars.put("wear_event", name);
                        vars.put("wear_data", data);
                        vars.put("wear_reply", "");
                        Engine.fireText(app, TRIGGER_WEAR, name, vars);
                        out.println("OK");
                        out.flush();
                    } else {
                        out.println("ERR unknown command");
                        out.flush();
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (out != null) clientWriters.remove(out);
                clientClosers.remove(closer);
                activeClients.decrementAndGet();
                closer.run();
            }
        }

        @Override public void onDestroy() {
            stop = true;
            running = false;
            try { if (serverSocket != null) serverSocket.close(); }
            catch (Exception ignored) {}
            try { if (btServerSocket != null) btServerSocket.close(); }
            catch (Exception ignored) {}
            for (Runnable closer
                    : new ArrayList<>(clientClosers)) {
                try { closer.run(); } catch (Exception ignored) {}
            }
            clientClosers.clear();
            for (PrintWriter w
                    : new ArrayList<>(clientWriters)) {
                try { w.close(); } catch (Exception ignored) {}
            }
            clientWriters.clear();
            super.onDestroy();
        }
    }

    /** Wear status dialog for the integrator (settings/wizard). */
    public static void showWearDialog(final Activity a) {
        String msg = V11.t(a,
            "Phone-side Wear support (no Play Services): wearable "
            + "notification actions/replies, plus a token-authenticated "
            + "Wi-Fi/Bluetooth command channel.\n\n"
            + "Server: " + (wearServerRunning()
                    ? "running, " + wearClientCount() + " client(s)"
                    : "stopped")
            + "\nPort: " + wearPort(a)
            + "\nToken: " + wearToken(a)
            + "\nProtocol: AUTH <token> / EVENT <name> <data> / PING\n\n"
            + "A real Wear OS watch app (complications, tiles, Data "
            + "Layer sync) needs a separate Wear OS APK with Play "
            + "Services and cannot be inside this phone APK.",
            "پشتیبانی ساعت سمت گوشی (بدون Play Services): اکشن/پاسخ "
            + "اعلان ساعت و کانال دستور Wi-Fi/Bluetooth با توکن.\n\n"
            + "سرور: " + (wearServerRunning()
                    ? "در حال اجرا، " + wearClientCount() + " کلاینت"
                    : "متوقف")
            + "\nپورت: " + wearPort(a)
            + "\nتوکن: " + wearToken(a)
            + "\n\nبرنامهٔ واقعی Wear OS نیازمند APK جدا و Play "
            + "Services است و داخل این APK گوشی جا نمی‌شود.");
        String[] actions = {
                wearServerRunning()
                        ? V11.t(a, "Stop server", "توقف سرور")
                        : V11.t(a, "Start server", "شروع سرور"),
                V11.t(a, "Test notification", "اعلان تست"),
                V11.t(a, "Rotate token", "تغییر توکن")};
        new AlertDialog.Builder(a)
                .setTitle("Wear")
                .setMessage(msg)
                .setItems(actions, (d, which) -> {
                    if (which == 0) {
                        if (wearServerRunning()) stopWearServer(a);
                        else startWearServer(a);
                        showWearDialog(a);
                    } else if (which == 1) {
                        postWearNotification(a, "MDAuto",
                                V11.t(a, "Wear test — tap an action or reply",
                                        "تست ساعت — یک اکشن را بزنید یا پاسخ دهید"),
                                "OK,Cancel");
                    } else {
                        rotateWearToken(a);
                        showWearDialog(a);
                    }
                })
                .setNegativeButton(V11.t(a, "Close", "بستن"), null)
                .show();
    }

    // ==================================================================
    // Engine hooks
    // ==================================================================

    /**
     * Action executor for the integrator's Engine dispatch.
     * "plugin_action": param=config JSON, param2=output variable
     *   (result text stored there too).
     * "wear_send" (existing id, upgraded): param=text,
     *   param2=optional comma-separated wearable action labels.
     * Returns result text, or null when the type is not ours.
     */
    public static String executeAction(Context ctx, String type,
                                       String param, String param2,
                                       Map<String, String> vars) {
        if (ACTION_PLUGIN.equals(type)) {
            String config = param == null ? "" : param.trim();
            if (config.isEmpty())
                return "Error: no plugin configured (pick one in the "
                        + "action editor)";
            String result = fireSetting(ctx, config, vars, 10000);
            String outVar = param2 == null ? "" : param2.trim();
            if (!outVar.isEmpty()) {
                Vars.set(ctx, outVar, result);
                if (vars != null) vars.put(outVar, result);
            }
            return result;
        }
        if (ACTION_WEAR_SEND.equals(type)) {
            String text = param == null ? "" : param;
            postWearNotification(ctx, "MDAuto", text, param2);
            Intent legacy = new Intent(LEGACY_WEAR_NOTIFY)
                    .putExtra("text", text);
            ctx.sendBroadcast(legacy);
            int pushed = sendToWearClients(text);
            return "Wear notification posted"
                    + (pushed > 0
                            ? ", pushed to " + pushed + " channel client(s)"
                            : " (no channel client connected; watch shows "
                              + "it via notification bridging if paired)");
        }
        return null;
    }

    /**
     * Constraint hook. "plugin_condition": param=config JSON
     * (satisfied=true; unsatisfied/unknown=false — unknown is
     * logged). "wear_connected": channel client connected, or
     * param matches a bonded Bluetooth device name (legacy
     * heuristic). Returns null for other types. Blocking for
     * plugin queries: call off the UI thread.
     */
    /** Last reported watch battery % (channel EVENT metric or
     *  variable), or -1 when unknown. */
    public static int wearBattery(Context ctx) {
        try {
            int v = prefs(ctx).getInt("wear_battery", -1);
            if (v >= 0) return v;
            String s = Vars.get(ctx, "wear_battery");
            if (s == null || s.trim().isEmpty())
                s = Vars.get(ctx, "watch_battery");
            return s == null || s.trim().isEmpty() ? -1
                    : Integer.parseInt(s.trim());
        } catch (Exception e) { return -1; }
    }

    public static Boolean evalConstraint(Context ctx, String type,
                                         String param) {
        if (CONSTRAINT_PLUGIN.equals(type)) {
            String config = param == null ? "" : param.trim();
            if (config.isEmpty()) return false;
            int code = queryCondition(ctx, config, null, 5000);
            if (code == RESULT_CONDITION_UNKNOWN)
                LogStore.add(ctx, "Plugin", CONSTRAINT_PLUGIN,
                        "Condition unknown (plugin missing or no reply): "
                                + blurbFromConfig(config));
            return code == RESULT_CONDITION_SATISFIED;
        }
        if (CONSTRAINT_WEAR.equals(type)) {
            if (wearClientCount() > 0) return true;
            String want = param == null ? ""
                    : param.trim().toLowerCase(java.util.Locale.US);
            try {
                if (Build.VERSION.SDK_INT >= 31
                        && ctx.checkSelfPermission(
                                "android.permission.BLUETOOTH_CONNECT")
                                != PackageManager.PERMISSION_GRANTED)
                    return false;
                BluetoothAdapter adapter =
                        BluetoothAdapter.getDefaultAdapter();
                if (adapter == null) return false;
                for (android.bluetooth.BluetoothDevice d
                        : adapter.getBondedDevices()) {
                    String name = d.getName();
                    if (name == null) continue;
                    String lower = name.toLowerCase(java.util.Locale.US);
                    if (want.isEmpty()
                            ? (lower.contains("wear")
                                    || lower.contains("watch")
                                    || lower.contains("galaxy"))
                            : lower.contains(want))
                        return true;
                }
            } catch (Exception ignored) {}
            return false;
        }
        return null;
    }
}
