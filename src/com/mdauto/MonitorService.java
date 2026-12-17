package com.mdauto;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.Uri;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.CalendarContract;
import android.telephony.PhoneStateListener;
import android.telephony.TelephonyManager;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Foreground service watching events Android only delivers at runtime:
 *  screen, battery crossings, Wi-Fi, Bluetooth, headset, airplane mode,
 *  shake/light/proximity sensors, call state, app launches (UsageStats
 *  polling), calendar events starting soon, and location radius entry/exit.
 *  v12: every watcher scans all trigger items of each macro (not just
 *  the primary trigger) and fires through Engine.fireTriggerItem, so
 *  multi-trigger macros, trigger-level constraints and AND-group
 *  latching work for these event sources too. Broadcast/poll events
 *  that go through Engine.fire/fireText are multi-trigger via the
 *  central dispatch. Original MDAuto code. */
public class MonitorService extends Service implements SensorEventListener, LocationListener {
    private BroadcastReceiver dynamicReceiver;
    private BroadcastReceiver packageReceiver;
    private BroadcastReceiver intentReceiver;
    private boolean v4WatchersRegistered;
    private ConnectivityManager.NetworkCallback wifiCallback;
    private SensorManager sensorManager;
    private TelephonyManager telephony;
    private PhoneStateListener phoneListener;
    private LocationManager locationManager;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private int lastBattery = -1;
    private boolean wifiWasConnected;
    private float lastLight = -1;
    private Boolean proximityNear;
    private long lastShakeAt;
    private float lastAccel = SensorManager.GRAVITY_EARTH;
    private int lastCallState = TelephonyManager.CALL_STATE_IDLE;
    private String lastCallNumber = "";
    private String outgoingNumber = "";
    private String lastForegroundPkg = "";
    private long lastUsageCheck;
    private final Set<String> calendarFired = new HashSet<>();
    private long lastCalendarPoll;
    private final Map<String, Boolean> geoState = new HashMap<>();
    // v3 dynamic triggers, rebuilt from the macro list on every start
    // (MainActivity restarts this service after saving a macro).
    private Extras.WebhookServer webhookServer;
    // v4 state
    private Boolean faceUp, portrait, darkWas, dataWas, vpnWas, mobileWas;
    private int lastRinger = -1;
    private double lastTemp = -999;
    private final java.util.Map<Integer,Float> lastSensor = new HashMap<>();
    private android.database.ContentObserver photoObserver;
    private android.content.ClipboardManager.OnPrimaryClipChangedListener clipListener;
    private Extras.FileWatchers fileWatchers;

    public static void start(Context ctx) {
        try {
            Intent i = new Intent(ctx, MonitorService.class);
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i);
            else ctx.startService(i);
        } catch (Exception ignored) {}
    }

    @Override public void onCreate() {
        super.onCreate();
        String channel = "mdauto_monitor";
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(
                    channel, "MDAuto monitor", NotificationManager.IMPORTANCE_LOW));
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, channel)
                : new Notification.Builder(this);
        b.setSmallIcon(V6.notificationIconRes(this))
                .setContentTitle("MDAuto is watching triggers")
                .setContentText("Automation macros are active");
        startForeground(1, b.build());

        registerDynamicReceiver();
        registerWifiCallback();
        registerSensors();
        registerPhoneListener();
        registerLocation();
        refreshDynamicTriggers();
        registerV4Watchers();
        V5.refresh(this);
        V6.refresh(this);
        lastUsageCheck = System.currentTimeMillis() - 10000;
        handler.postDelayed(pollRunnable, 3000);
    }

    private long lastCalendarPollV11 = 0;
    private static String tp(Macro.TriggerItem t) {
        return V12Config.stripExtras(t.param);
    }
    private long locationIntervalMs() {
        boolean hasLocationTrigger = false;
        for (Macro m : Store.load(this))
            if (m.enabled && (m.hasTriggerType("location_enter")
                    || m.hasTriggerType("location_exit")))
                hasLocationTrigger = true;
        long v12 = V12Settings.locationPollSeconds(this) * 1000L;
        return hasLocationTrigger
                ? Math.min(V6.locationIntervalMs(this), v12)
                : v12;
    }
    private final Runnable pollRunnable = new Runnable() {
        @Override public void run() {
            pollAppLaunched();
            // v11: calendar polling has its own global rate.
            long now = System.currentTimeMillis();
            if (now - lastCalendarPollV11
                    >= V11.calendarPollSeconds(MonitorService.this) * 1000L) {
                lastCalendarPollV11 = now;
                pollCalendar();
            }
            pollV4State();
            V5.poll(MonitorService.this);
            V6.poll(MonitorService.this);
            // v11: global trigger polling rate (default 5s, as before).
            handler.postDelayed(this,
                    V11.triggerPollSeconds(MonitorService.this) * 1000L);
        }
    };

    // ---------- Broadcasts ----------
    private void registerDynamicReceiver() {
        dynamicReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context ctx, Intent intent) {
                String a = intent.getAction();
                if (a == null) return;
                switch (a) {
                    case Intent.ACTION_SCREEN_ON:
                        Engine.fire(ctx, "screen_on", -1); break;
                    case Intent.ACTION_SCREEN_OFF:
                        Engine.fire(ctx, "screen_off", -1); break;
                    case Intent.ACTION_BATTERY_CHANGED:
                        onBattery(Receivers.batteryPercent(intent)); break;
                    case BluetoothDevice.ACTION_ACL_CONNECTED:
                        Engine.fireText(ctx, "bluetooth_connected",
                                bluetoothName(intent), null); break;
                    case BluetoothDevice.ACTION_ACL_DISCONNECTED:
                        Engine.fireText(ctx, "bluetooth_disconnected",
                                bluetoothName(intent), null); break;
                    case Intent.ACTION_HEADSET_PLUG: {
                        int state = intent.getIntExtra("state", -1);
                        if (state == 1) Engine.fire(ctx, "headset_plugged", -1);
                        else if (state == 0) Engine.fire(ctx, "headset_unplugged", -1);
                        break;
                    }
                    case Intent.ACTION_AIRPLANE_MODE_CHANGED: {
                        boolean on = intent.getBooleanExtra("state", false);
                        Engine.fire(ctx, on ? "airplane_on" : "airplane_off", -1);
                        break;
                    }
                    case Intent.ACTION_USER_PRESENT:
                        Engine.fire(ctx, "device_unlocked", -1); break;
                    case Intent.ACTION_PACKAGE_ADDED: {
                        String pkg = intent.getData() == null ? ""
                                : intent.getData().getSchemeSpecificPart();
                        boolean replacing = intent.getBooleanExtra(
                                Intent.EXTRA_REPLACING, false);
                        Engine.fireText(ctx, replacing ? "app_updated" : "app_installed",
                                pkg, pkgVars(pkg));
                        break;
                    }
                    case Intent.ACTION_PACKAGE_REMOVED: {
                        if (!intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) {
                            String pkg = intent.getData() == null ? ""
                                    : intent.getData().getSchemeSpecificPart();
                            Engine.fireText(ctx, "app_removed", pkg, pkgVars(pkg));
                        }
                        break;
                    }
                    case "android.nfc.action.ADAPTER_STATE_CHANGED": {
                        int st = intent.getIntExtra("android.nfc.extra.ADAPTER_STATE", 0);
                        if (st == 3) Engine.fire(ctx, "nfc_on", -1);
                        else if (st == 1) Engine.fire(ctx, "nfc_off", -1);
                        break;
                    }
                    case "android.location.PROVIDERS_CHANGED": {
                        android.location.LocationManager lm =
                            (android.location.LocationManager)
                            ctx.getSystemService(Context.LOCATION_SERVICE);
                        boolean on = lm != null && lm.isProviderEnabled(
                                android.location.LocationManager.GPS_PROVIDER);
                        Engine.fire(ctx, on ? "gps_on" : "gps_off", -1);
                        // v13: location-services-off warning.
                        if (!on && V12Settings.showLocationWarning(ctx))
                            Engine.notify(ctx, "MDAuto",
                                    "Location services are off / "
                                            + "سرویس مکان خاموش است");
                        break;
                    }
                    case "android.hardware.usb.action.USB_DEVICE_ATTACHED":
                        Engine.fire(ctx, "usb_connected", -1); break;
                    case "android.hardware.usb.action.USB_DEVICE_DETACHED":
                        Engine.fire(ctx, "usb_disconnected", -1); break;
                    case Intent.ACTION_DOCK_EVENT: {
                        int dock = intent.getIntExtra(Intent.EXTRA_DOCK_STATE, 0);
                        if (dock == Intent.EXTRA_DOCK_STATE_UNDOCKED)
                            Engine.fire(ctx, "dock_disconnected", -1);
                        else {
                            String kind = dock == Intent.EXTRA_DOCK_STATE_CAR
                                    ? "car" : dock == Intent.EXTRA_DOCK_STATE_DESK
                                    ? "desk" : "any";
                            Engine.fireText(ctx, "dock_connected", kind, null);
                        }
                        break;
                    }
                    case "android.os.action.POWER_SAVE_MODE_CHANGED": {
                        android.os.PowerManager pm = (android.os.PowerManager)
                            ctx.getSystemService(Context.POWER_SERVICE);
                        boolean on = pm != null && pm.isPowerSaveMode();
                        Engine.fire(ctx, on ? "battery_saver_on" : "battery_saver_off", -1);
                        break;
                    }
                    case "android.media.RINGER_MODE_CHANGED": {
                        int mode = intent.getIntExtra(
                                android.media.AudioManager.EXTRA_RINGER_MODE, -1);
                        if (mode == android.media.AudioManager.RINGER_MODE_SILENT)
                            Engine.fire(ctx, "ringer_silent", -1);
                        else if (mode == android.media.AudioManager.RINGER_MODE_VIBRATE)
                            Engine.fire(ctx, "ringer_vibrate", -1);
                        else if (mode == android.media.AudioManager.RINGER_MODE_NORMAL)
                            Engine.fire(ctx, "ringer_normal", -1);
                        if (mode != android.media.AudioManager.RINGER_MODE_SILENT
                                && mode >= 0)
                            Engine.fire(ctx, "ringer_not_silent", -1);
                        break;
                    }
                    case "com.mdauto.INTENT_TRIGGER": {
                        String name = intent.getStringExtra("name");
                        fireIntentReceived(ctx,
                                name == null ? a : name, intent);
                        break;
                    }
                    default:
                        // Custom broadcast actions configured by
                        // intent_received macros (registered dynamically).
                        fireIntentReceived(ctx, a, intent);
                        break;
                    case Intent.ACTION_NEW_OUTGOING_CALL: {
                        String num = intent.getStringExtra(Intent.EXTRA_PHONE_NUMBER);
                        outgoingNumber = num == null ? "" : num;
                        break;
                    }
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
        filter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        filter.addAction(Intent.ACTION_HEADSET_PLUG);
        filter.addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED);
        filter.addAction(Intent.ACTION_NEW_OUTGOING_CALL);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        filter.addAction("android.nfc.action.ADAPTER_STATE_CHANGED");
        filter.addAction("android.location.PROVIDERS_CHANGED");
        filter.addAction("android.hardware.usb.action.USB_DEVICE_ATTACHED");
        filter.addAction("android.hardware.usb.action.USB_DEVICE_DETACHED");
        filter.addAction(Intent.ACTION_DOCK_EVENT);
        filter.addAction("android.os.action.POWER_SAVE_MODE_CHANGED");
        filter.addAction("android.media.RINGER_MODE_CHANGED");
        filter.addAction("com.mdauto.INTENT_TRIGGER");
        registerReceiver(dynamicReceiver, filter);
        // Package broadcasts need a data scheme; keeping it on the main
        // filter would stop dataless broadcasts (screen, battery...) matching.
        packageReceiver = dynamicReceiver;
        IntentFilter pkgFilter = new IntentFilter();
        pkgFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pkgFilter.addDataScheme("package");
        registerReceiver(packageReceiver, pkgFilter);
    }

    private String bluetoothName(Intent intent) {
        try {
            BluetoothDevice d = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
            if (d == null) return "";
            String name = null;
            try { name = d.getName(); } catch (SecurityException ignored) {}
            return (name == null ? "" : name) + " " + d.getAddress();
        } catch (Exception e) { return ""; }
    }

    private void fireIntentReceived(Context ctx, String action, Intent intent) {
        Map<String,String> vars = new HashMap<>();
        StringBuilder extras = new StringBuilder();
        if (intent.getExtras() != null) {
            for (String k : intent.getExtras().keySet()) {
                String v = String.valueOf(intent.getExtras().get(k));
                vars.put(k, v);
                vars.put("intent_" + k, v);
                if (extras.length() > 0) extras.append(',');
                extras.append(k).append('=').append(v);
            }
        }
        vars.put("intent_action", action);
        Engine.fireText(ctx, "intent_received",
                action + "|" + extras, vars);
    }

    /** (Re)register a receiver for the broadcast actions named by
     *  intent_received macros. Exported: other apps must be able to send. */
    private void refreshIntentReceiver(java.util.List<Macro> macros) {
        try {
            if (intentReceiver != null) {
                try { unregisterReceiver(intentReceiver); }
                catch (Exception ignored) {}
                intentReceiver = null;
            }
            IntentFilter filter = new IntentFilter();
            boolean any = false;
            for (Macro m : macros) {
                if (!m.enabled) continue;
                for (Macro.TriggerItem t : m.allTriggers()) {
                    if (t.disabled
                            || !"intent_received".equals(t.type)) continue;
                    String action = tp(t) == null ? ""
                            : tp(t).split("\\|", 2)[0].trim();
                    if (!action.isEmpty()) {
                        filter.addAction(action); any = true;
                    }
                }
            }
            if (!any) return;
            intentReceiver = new BroadcastReceiver() {
                @Override public void onReceive(Context ctx, Intent intent) {
                    if (intent.getAction() != null)
                        fireIntentReceived(ctx, intent.getAction(), intent);
                }
            };
            if (Build.VERSION.SDK_INT >= 33)
                registerReceiver(intentReceiver, filter,
                        Context.RECEIVER_EXPORTED);
            else
                registerReceiver(intentReceiver, filter);
        } catch (Exception ignored) {}
    }

    /** Fire battery macros only when crossing their threshold (or first reading). */
    private Map<String,String> pkgVars(String pkg) {
        Map<String,String> v = new HashMap<>();
        v.put("package_name", pkg == null ? "" : pkg);
        return v;
    }
    private void onBattery(int pct) {
        double temp = V4.batteryTemp(this);
        if (temp > -100 && Math.abs(temp - lastTemp) >= 0.5) {
            double prev = lastTemp; lastTemp = temp;
            if (prev > -900) {
                Map<String,String> tv = new HashMap<>();
                tv.put("battery_temperature", String.valueOf(temp));
                for (Macro m : Store.load(this)) {
                    if (!m.enabled) continue;
                    for (Macro.TriggerItem t : m.allTriggers()) {
                        if (t.disabled) continue;
                        if ("battery_temp_changed".equals(t.type)) {
                            if (!tp(t).trim().isEmpty())
                                Vars.set(this, tp(t).trim(),
                                        String.valueOf(temp));
                            Engine.fireTriggerItem(this, m, t, tv);
                        } else if ("battery_temp_above".equals(t.type)
                                || "battery_temp_below".equals(t.type)) {
                            try {
                                double thr = Double.parseDouble(tp(t).trim());
                                if ("battery_temp_above".equals(t.type)
                                        && prev < thr && temp >= thr)
                                    Engine.fireTriggerItem(this, m, t, null);
                                else if ("battery_temp_below".equals(t.type)
                                        && prev > thr && temp <= thr)
                                    Engine.fireTriggerItem(this, m, t, null);
                            } catch (Exception ignored) {}
                        }
                    }
                }
            }
        }
        if (pct < 0 || pct == lastBattery) return;
        int prev = lastBattery;
        lastBattery = pct;
        for (Macro m : Store.load(this)) {
            if (!m.enabled) continue;
            for (Macro.TriggerItem t : m.allTriggers()) {
                if (t.disabled) continue;
                try {
                    int thr = Integer.parseInt(tp(t).trim());
                    if ("battery_low".equals(t.type)
                            && pct < thr && (prev < 0 || prev >= thr))
                        Engine.fireTriggerItem(this, m, t, null);
                    else if ("battery_high".equals(t.type)
                            && pct > thr && (prev < 0 || prev <= thr))
                        Engine.fireTriggerItem(this, m, t, null);
                } catch (Exception ignored) {}
            }
        }
    }

    private void registerWifiCallback() {
        final ConnectivityManager cm = (ConnectivityManager)
                getSystemService(CONNECTIVITY_SERVICE);
        wifiCallback = new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(Network network) {
                if (isWifi(cm, network) && !wifiWasConnected) {
                    wifiWasConnected = true;
                    Engine.fireText(MonitorService.this, "wifi_on", currentSsid(), null);
                }
            }
            @Override public void onLost(Network network) {
                if (wifiWasConnected) {
                    wifiWasConnected = false;
                    Engine.fire(MonitorService.this, "wifi_off", -1);
                }
            }
        };
        NetworkRequest req = new NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build();
        try { cm.registerNetworkCallback(req, wifiCallback); } catch (Exception ignored) {}
    }

    private boolean isWifi(ConnectivityManager cm, Network network) {
        NetworkCapabilities caps = cm.getNetworkCapabilities(network);
        return caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
    }

    private String currentSsid() {
        try {
            WifiManager wm = (WifiManager) getApplicationContext()
                    .getSystemService(Context.WIFI_SERVICE);
            WifiInfo info = wm.getConnectionInfo();
            String ssid = info == null ? "" : info.getSSID();
            // SSID needs location permission on Android 8.1+; may be <unknown ssid>.
            return ssid == null ? "" : ssid.replace("\"", "");
        } catch (Exception e) { return ""; }
    }

    // ---------- Sensors ----------
    private void registerSensors() {
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager == null) return;
        registerSensor(Sensor.TYPE_ACCELEROMETER, SensorManager.SENSOR_DELAY_UI);
        registerSensor(Sensor.TYPE_LIGHT, SensorManager.SENSOR_DELAY_NORMAL);
        registerSensor(Sensor.TYPE_PROXIMITY, SensorManager.SENSOR_DELAY_NORMAL);
        // v4 generic sensor_threshold: register types named in macros
        try {
            for (Macro m : Store.load(this)) {
                if (!m.enabled) continue;
                for (Macro.TriggerItem item : m.allTriggers()) {
                    if (item.disabled
                            || !"sensor_threshold".equals(item.type)) continue;
                    String[] parts = tp(item).split("\\|");
                    if (parts.length > 0) {
                        int t = V4.sensorType(parts[0].trim());
                        if (t > 0) registerSensor(t, SensorManager.SENSOR_DELAY_NORMAL);
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private void registerSensor(int type, int delay) {
        Sensor s = sensorManager.getDefaultSensor(type);
        if (s != null) sensorManager.registerListener(this, s, delay);
    }

    @Override public void onSensorChanged(SensorEvent event) {
        try {
            switch (event.sensor.getType()) {
                case Sensor.TYPE_ACCELEROMETER: {
                    float x = event.values[0], y = event.values[1], z = event.values[2];
                    float accel = (float) Math.sqrt(x * x + y * y + z * z);
                    float delta = Math.abs(accel - lastAccel);
                    lastAccel = accel * 0.9f + lastAccel * 0.1f;
                    long now = System.currentTimeMillis();
                    int shakeSens = V12Settings.integer(this,
                            "v12_shake_sensitivity", 3);
                    double shakeDelta = 18 - 2 * Math.max(1,
                            Math.min(5, shakeSens));
                    String shakeFreq = V12Settings.str(this,
                            "v12_shake_frequency", "normal");
                    long shakeGap = "fastest".equals(shakeFreq) ? 500
                            : "fast".equals(shakeFreq) ? 1000 : 2000;
                    if (delta > shakeDelta
                            && now - lastShakeAt > shakeGap
                            && (Engine.screenOn(this)
                                    || V12Settings.bool(this,
                                            "v12_shake_screen_off",
                                            false))) {
                        // Strength approx: peak acceleration magnitude.
                        int strength = (int) accel;
                        boolean any = false;
                        for (Macro m : Store.load(this))
                            if (m.enabled && m.hasTriggerType("shake")) { any = true; break; }
                        if (any) {
                            lastShakeAt = now;
                            Map<String, String> vars = new HashMap<>();
                            vars.put("shake_strength", String.valueOf(strength));
                            for (Macro m : Store.load(this)) {
                                if (!m.enabled) continue;
                                for (Macro.TriggerItem t : m.allTriggers()) {
                                    if (t.disabled
                                            || !"shake".equals(t.type)) continue;
                                    int thr = 18;
                                    try {
                                        if (!tp(t).trim().isEmpty())
                                            thr = Integer.parseInt(tp(t).trim());
                                    } catch (Exception ignored) {}
                                    if (strength >= thr) {
                                        if (V12Settings.bool(this,
                                                "v12_shake_vibrate", true)) {
                                            android.os.Vibrator vib =
                                                    (android.os.Vibrator)
                                                    getSystemService(
                                                            VIBRATOR_SERVICE);
                                            if (vib != null) vib.vibrate(60);
                                        }
                                        Engine.fireTriggerItem(this, m, t, vars);
                                    }
                                }
                            }
                        }
                    }
                    // v4 flip + orientation
                    boolean up = z > 7, down = z < -7;
                    if (up || down) {
                        boolean nowUp = up;
                        if (faceUp == null) faceUp = nowUp;
                        else if (faceUp != nowUp) {
                            faceUp = nowUp;
                            // v13: flip screen-off / vibrate settings.
                            if (Engine.screenOn(this)
                                    || V12Settings.bool(this,
                                            "v12_flip_screen_off",
                                            false)) {
                                if (V12Settings.bool(this,
                                        "v12_flip_vibrate", false))
                                    vibrateShort();
                                Engine.fire(this, nowUp ? "flip_face_up"
                                        : "flip_face_down", -1);
                            }
                        }
                    }
                    boolean isPortrait = Math.abs(y) > Math.abs(x);
                    if (portrait == null) portrait = isPortrait;
                    else if (portrait != isPortrait) {
                        portrait = isPortrait;
                        Engine.fire(this, isPortrait ? "orientation_portrait"
                                : "orientation_landscape", -1);
                    }
                    break;
                }
                case Sensor.TYPE_LIGHT: {
                    if (!Engine.screenOn(this)
                            && V12Settings.lightSensorBgSeconds(this) == 0)
                        break;
                    float lux = event.values[0];
                    float prev = lastLight;
                    lastLight = lux;
                    if (prev < 0) break; // baseline only
                    for (Macro m : Store.load(this)) {
                        if (!m.enabled) continue;
                        for (Macro.TriggerItem t : m.allTriggers()) {
                            if (t.disabled) continue;
                            try {
                                float thr = Float.parseFloat(tp(t).trim());
                                if ("light_above".equals(t.type) && prev < thr && lux >= thr)
                                    Engine.fireTriggerItem(this, m, t, null);
                                else if ("light_below".equals(t.type) && prev > thr && lux <= thr)
                                    Engine.fireTriggerItem(this, m, t, null);
                            } catch (Exception ignored) {}
                        }
                    }
                    break;
                }
                case Sensor.TYPE_PROXIMITY: {
                    float max = event.sensor.getMaximumRange();
                    boolean near = event.values[0] < max;
                    if (proximityNear == null) { proximityNear = near; break; }
                    if (near != proximityNear) {
                        proximityNear = near;
                        // v13: proximity screen-off setting.
                        if (Engine.screenOn(this)
                                || V12Settings.bool(this,
                                        "v12_proximity_screen_off",
                                        false))
                            Engine.fire(this, near ? "proximity_near"
                                    : "proximity_far", -1);
                    }
                    break;
                }
            }
        } catch (Exception ignored) {}
    }

    private float sensorComponent(float[] values, int component) {
        if (values == null || values.length == 0) return 0;
        if (component == -2 && values.length >= 3)
            return (float) Math.sqrt(values[0] * values[0]
                    + values[1] * values[1] + values[2] * values[2]);
        if (component < 0 || component >= values.length) return values[0];
        return values[component];
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private void vibrateShort() {
        try {
            android.os.Vibrator vib = (android.os.Vibrator)
                    getSystemService(VIBRATOR_SERVICE);
            if (vib != null) vib.vibrate(60);
        } catch (Exception ignored) {}
    }

    // ---------- Phone calls ----------
    private void registerPhoneListener() {
        telephony = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
        if (telephony == null) return;
        phoneListener = new PhoneStateListener() {
            @Override public void onCallStateChanged(int state, String number) {
                try {
                    if (number != null && !number.isEmpty()) lastCallNumber = number;
                    Map<String, String> vars = new HashMap<>();
                    if (state == TelephonyManager.CALL_STATE_RINGING) {
                        vars.put("call_number", lastCallNumber);
                        Vars.set(MonitorService.this, "call_number", lastCallNumber);
                        Engine.fireText(MonitorService.this, "call_incoming",
                                lastCallNumber, vars);
                    } else if (state == TelephonyManager.CALL_STATE_OFFHOOK) {
                        vars.put("call_number", lastCallNumber);
                        Engine.fireText(MonitorService.this, "call_active",
                                lastCallNumber, vars);
                        if (lastCallState == TelephonyManager.CALL_STATE_IDLE) {
                            String num = outgoingNumber.isEmpty()
                                    ? lastCallNumber : outgoingNumber;
                            vars.put("call_number", num);
                            Vars.set(MonitorService.this, "call_number", num);
                            Engine.fireText(MonitorService.this, "call_outgoing", num, vars);
                        }
                    } else if (state == TelephonyManager.CALL_STATE_IDLE) {
                        if (lastCallState != TelephonyManager.CALL_STATE_IDLE) {
                            vars.put("call_number", lastCallNumber);
                            Engine.fireText(MonitorService.this, "call_ended",
                                    lastCallNumber, vars);
                            if (lastCallState == TelephonyManager.CALL_STATE_RINGING)
                                Engine.fireText(MonitorService.this, "call_missed",
                                        lastCallNumber, vars);
                        }
                        outgoingNumber = "";
                    }
                    lastCallState = state;
                } catch (Exception ignored) {}
            }
        };
        try {
            telephony.listen(phoneListener, PhoneStateListener.LISTEN_CALL_STATE);
        } catch (Exception ignored) {}
    }

    // ---------- App launched (UsageStats polling; needs Usage access) ----------
    private void pollAppLaunched() {
        try {
            boolean any = false;
            for (Macro m : Store.load(this))
                if (m.enabled && m.hasTriggerType("app_launched")) { any = true; break; }
            if (!any) return;
            UsageStatsManager usm = (UsageStatsManager)
                    getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm == null) return;
            long now = System.currentTimeMillis();
            UsageEvents events = usm.queryEvents(lastUsageCheck, now);
            lastUsageCheck = now;
            if (events == null) return;
            UsageEvents.Event e = new UsageEvents.Event();
            String newest = null;
            while (events.hasNextEvent()) {
                events.getNextEvent(e);
                // 1 = MOVE_TO_FOREGROUND (API 29 name) / ACTIVITY_RESUMED.
                if (e.getEventType() == 1 && e.getPackageName() != null)
                    newest = e.getPackageName();
            }
            if (newest != null && !newest.equals(lastForegroundPkg)
                    && !newest.equals(getPackageName())) {
                lastForegroundPkg = newest;
                Map<String, String> vars = new HashMap<>();
                vars.put("launched_app", newest);
                Vars.set(this, "launched_app", newest);
                Engine.fireText(this, "app_launched", newest, vars);
            } else if (newest != null) {
                lastForegroundPkg = newest;
            }
        } catch (Exception ignored) {}
    }

    // ---------- Calendar starting soon (needs Calendar permission) ----------
    private void pollCalendar() {
        long nowMs = System.currentTimeMillis();
        if (nowMs - lastCalendarPoll < 60000) return;
        lastCalendarPoll = nowMs;
        try {
            if (checkSelfPermission(Manifest.permission.READ_CALENDAR)
                    != PackageManager.PERMISSION_GRANTED) return;
            boolean any = false;
            int maxMinutes = 0;
            for (Macro m : Store.load(this)) {
                if (!m.enabled) continue;
                for (Macro.TriggerItem t : m.allTriggers()) {
                    if (t.disabled
                            || !"calendar_soon".equals(t.type)) continue;
                    any = true;
                    try {
                        int mins = Integer.parseInt(
                                tp(t).split("\\|")[0].trim());
                        maxMinutes = Math.max(maxMinutes, mins);
                    } catch (Exception ignored) {}
                }
            }
            if (!any || maxMinutes <= 0) return;
            long now = System.currentTimeMillis();
            Uri.Builder builder = CalendarContract.Instances.CONTENT_URI.buildUpon();
            android.content.ContentUris.appendId(builder, now);
            android.content.ContentUris.appendId(builder, now + maxMinutes * 60000L);
            try (Cursor cur = getContentResolver().query(builder.build(),
                    new String[]{CalendarContract.Instances.EVENT_ID,
                            CalendarContract.Instances.TITLE,
                            CalendarContract.Instances.BEGIN},
                    null, null, CalendarContract.Instances.BEGIN + " ASC")) {
                if (cur == null) return;
                while (cur.moveToNext()) {
                    long eventId = cur.getLong(0);
                    String title = cur.getString(1) == null ? "" : cur.getString(1);
                    long begin = cur.getLong(2);
                    String key = eventId + "@" + begin;
                    if (calendarFired.contains(key)) continue;
                    long minutesUntil = (begin - now) / 60000;
                    for (Macro m : Store.load(this)) {
                        if (!m.enabled) continue;
                        for (Macro.TriggerItem t : m.allTriggers()) {
                            if (t.disabled
                                    || !"calendar_soon".equals(t.type)) continue;
                            try {
                                int mins = Integer.parseInt(
                                        tp(t).split("\\|")[0].trim());
                                String itemKey = key + ":" + t.id;
                                if (minutesUntil <= mins
                                        && !calendarFired.contains(itemKey)) {
                                    calendarFired.add(itemKey);
                                    calendarFired.add(key);
                                    Map<String, String> vars = new HashMap<>();
                                    vars.put("calendar_title", title);
                                    vars.put("calendar_minutes",
                                            String.valueOf(Math.max(0, minutesUntil)));
                                    Vars.set(this, "calendar_title", title);
                                    if (titleMatches(tp(t), title))
                                        Engine.fireTriggerItem(this, m, t, vars);
                                }
                            } catch (Exception ignored) {}
                        }
                    }
                }
            }
            if (calendarFired.size() > 500) calendarFired.clear();
        } catch (Exception ignored) {}
    }

    private boolean titleMatches(String triggerParam, String title) {
        String[] parts = V12Config.stripExtras(triggerParam).split("\\|", 2);
        return parts.length < 2 || parts[1].trim().isEmpty()
                || title.toLowerCase().contains(parts[1].trim().toLowerCase());
    }

    // ---------- Location radius ----------
    private void registerLocation() {
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (locationManager == null) return;
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) return;
        try {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER))
                locationManager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        locationIntervalMs(),
                        V6.locationDistanceM(this), this);
        } catch (Exception ignored) {}
        try {
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER))
                locationManager.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER,
                        locationIntervalMs(),
                        V6.locationDistanceM(this), this);
        } catch (Exception ignored) {}
    }

    @Override public void onLocationChanged(Location loc) {
        try {
            Vars.set(this, "latitude", String.valueOf(loc.getLatitude()));
            Vars.set(this, "longitude", String.valueOf(loc.getLongitude()));
            if (loc.hasAccuracy())
                Vars.set(this, "location_accuracy", String.valueOf(loc.getAccuracy()));
            if (loc.hasAltitude())
                Vars.set(this, "altitude", String.valueOf(loc.getAltitude()));
            if (loc.hasSpeed())
                Vars.set(this, "speed_mps", String.valueOf(loc.getSpeed()));
            Vars.set(this, "location_time", String.valueOf(loc.getTime()));
            for (Macro m : Store.load(this)) {
                if (!m.enabled) continue;
                for (Macro.TriggerItem t : m.allTriggers()) {
                    if (t.disabled || !("location_enter".equals(t.type)
                            || "location_exit".equals(t.type))) continue;
                    String[] parts = tp(t).split(",");
                    if (parts.length < 3) continue;
                    double lat = Double.parseDouble(parts[0].trim());
                    double lon = Double.parseDouble(parts[1].trim());
                    double radius = Double.parseDouble(parts[2].trim());
                    float[] dist = new float[1];
                    Location.distanceBetween(loc.getLatitude(),
                            loc.getLongitude(), lat, lon, dist);
                    boolean inside = dist[0] <= radius;
                    String geoKey = m.id + ":" + t.id;
                    Boolean was = geoState.get(geoKey);
                    geoState.put(geoKey, inside);
                    if (was == null) continue; // baseline; transitions only
                    Map<String, String> vars = new HashMap<>();
                    vars.put("distance_m", String.valueOf((int) dist[0]));
                    if (inside && !was && "location_enter".equals(t.type))
                        Engine.fireTriggerItem(this, m, t, vars);
                    else if (!inside && was && "location_exit".equals(t.type))
                        Engine.fireTriggerItem(this, m, t, vars);
                }
            }
        } catch (Exception ignored) {}
    }

    @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
    @Override public void onProviderEnabled(String provider) { registerLocation(); }
    @Override public void onProviderDisabled(String provider) {}

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        // Re-register location in case permission was just granted.
        registerLocation();
        refreshDynamicTriggers();
        registerV4Watchers();
        V5.refresh(this);
        V6.refresh(this);
        return START_STICKY;
    }

    /** Webhook HTTP server + file observers follow the current macros:
     *  listeners for deleted/disabled macros are closed, new ones opened. */
    private void refreshDynamicTriggers() {
        try {
            java.util.List<Macro> macros = Store.load(this);
            if (webhookServer == null) webhookServer = new Extras.WebhookServer(this);
            webhookServer.refresh(macros);
            if (fileWatchers == null) fileWatchers = new Extras.FileWatchers(this);
            fileWatchers.refresh(macros);
            refreshIntentReceiver(macros);
            registerSensors();
        } catch (Exception ignored) {}
    }

    // ---------- v4 watchers ----------
    private void registerV4Watchers() {
        if (v4WatchersRegistered) return;
        v4WatchersRegistered = true;
        // Torch state
        try {
            android.hardware.camera2.CameraManager cm =
                (android.hardware.camera2.CameraManager)
                getSystemService(Context.CAMERA_SERVICE);
            if (cm != null) cm.registerTorchCallback(
                new android.hardware.camera2.CameraManager.TorchCallback() {
                    @Override public void onTorchModeChanged(String id, boolean on) {
                        V4.torchState = on;
                        Engine.fire(MonitorService.this,
                                on ? "torch_on" : "torch_off", -1);
                    }
                }, handler);
        } catch (Exception ignored) {}
        // Clipboard changed
        try {
            final android.content.ClipboardManager cb =
                (android.content.ClipboardManager)
                getSystemService(Context.CLIPBOARD_SERVICE);
            if (cb != null) {
                clipListener = () -> {
                    String text = "";
                    try {
                        if (cb.hasPrimaryClip()
                                && cb.getPrimaryClip().getItemCount() > 0) {
                            CharSequence t = cb.getPrimaryClip().getItemAt(0)
                                    .coerceToText(MonitorService.this);
                            text = t == null ? "" : t.toString();
                        }
                    } catch (Exception ignored) {}
                    Map<String,String> vars = new HashMap<>();
                    vars.put("clipboard_text", text);
                    Engine.fireText(MonitorService.this, "clipboard_changed",
                            text, vars);
                };
                cb.addPrimaryClipChangedListener(clipListener);
            }
        } catch (Exception ignored) {}
        // Photo taken (MediaStore images observer)
        try {
            photoObserver = new android.database.ContentObserver(handler) {
                private long lastAt;
                @Override public void onChange(boolean self) {
                    long now = System.currentTimeMillis();
                    if (now - lastAt < 3000) return;
                    lastAt = now;
                    Engine.fire(MonitorService.this, "photo_taken", -1);
                }
            };
            getContentResolver().registerContentObserver(
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    true, photoObserver);
        } catch (Exception ignored) {}
        // Auto-rotate setting observer
        try {
            getContentResolver().registerContentObserver(
                android.provider.Settings.System.getUriFor(
                    android.provider.Settings.System.ACCELEROMETER_ROTATION),
                false, new android.database.ContentObserver(handler) {
                    @Override public void onChange(boolean self) {
                        int v = android.provider.Settings.System.getInt(
                            getContentResolver(),
                            android.provider.Settings.System.ACCELEROMETER_ROTATION, 0);
                        Engine.fire(MonitorService.this,
                                v == 1 ? "auto_rotate_on" : "auto_rotate_off", -1);
                    }
                });
        } catch (Exception ignored) {}
    }

    private void pollV4State() {
        try {
            boolean dark = V4.isDark(this);
            if (darkWas == null) darkWas = dark;
            else if (darkWas != dark) {
                darkWas = dark;
                Engine.fire(this, dark ? "dark_theme_on" : "dark_theme_off", -1);
            }
            String conn = V4.connectivityState(this);
            boolean mobile = conn.equals("mobile")
                    || V4.hasTransportPublic(this,
                            android.net.NetworkCapabilities.TRANSPORT_CELLULAR);
            boolean data = !conn.equals("offline");
            boolean vpn = V4.hasTransportPublic(this,
                    android.net.NetworkCapabilities.TRANSPORT_VPN);
            if (dataWas == null) {
                dataWas = data; vpnWas = vpn; mobileWas = mobile;
            } else {
                if (mobileWas == null || mobileWas != mobile) {
                    mobileWas = mobile;
                    Engine.fire(this, mobile ? "mobile_data_on" : "mobile_data_off", -1);
                }
                if (dataWas != data) {
                    dataWas = data;
                    Engine.fire(this, data ? "data_on" : "data_off", -1);
                }
                if (vpnWas != vpn) {
                    vpnWas = vpn;
                    Engine.fire(this, vpn ? "vpn_on" : "vpn_off", -1);
                }
            }
        } catch (Exception ignored) {}
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(pollRunnable);
        if (dynamicReceiver != null) try { unregisterReceiver(dynamicReceiver); }
            catch (Exception ignored) {}
        if (intentReceiver != null) try { unregisterReceiver(intentReceiver); }
            catch (Exception ignored) {}
        if (photoObserver != null) try {
            getContentResolver().unregisterContentObserver(photoObserver);
        } catch (Exception ignored) {}
        ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (wifiCallback != null) try { cm.unregisterNetworkCallback(wifiCallback); }
            catch (Exception ignored) {}
        if (sensorManager != null) sensorManager.unregisterListener(this);
        if (telephony != null && phoneListener != null)
            telephony.listen(phoneListener, PhoneStateListener.LISTEN_NONE);
        if (locationManager != null) try { locationManager.removeUpdates(this); }
            catch (Exception ignored) {}
        if (webhookServer != null) webhookServer.stop();
        if (fileWatchers != null) fileWatchers.stop();
        V5.shutdown(this);
        V6.shutdown(this);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
