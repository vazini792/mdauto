package com.mdauto;

import android.app.ActivityManager;
import android.app.KeyguardManager;
import android.app.NotificationManager;
import android.app.usage.NetworkStats;
import android.app.usage.NetworkStatsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.Icon;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.AudioDeviceInfo;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.media.RingtoneManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.nfc.NfcAdapter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.provider.CallLog;
import android.provider.MediaStore;
import android.provider.Settings;
import android.telephony.SmsManager;
import android.telephony.TelephonyManager;
import android.view.Gravity;
import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.File;
import java.io.InputStreamReader;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.WindowManager;
import android.widget.TextView;

import java.util.Locale;
import java.util.Map;

/** v4 feature batch. Original MDAuto code. */
public final class V4 {
    private V4() {}
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static PowerManager.WakeLock wakeLock;
    private static TextView floatingView;
    private static android.view.View dimView;
    private static WindowManager floatingWm;
    private static long stopwatchStart;
    private static long stopwatchAccum;
    static volatile boolean torchState;

    static final String[] V4_ACTIONS = {
        "say_time","voice_input","forward_sms","speakerphone","mute_mic",
        "open_call_log","clear_variables","delete_var","enable_category",
        "disable_category","auto_rotate","auto_sync","screen_wake","dim_screen",
        "expand_notifications","key_event","read_screen","check_text_screen",
        "notification_clear","notification_dismiss","get_notifications",
        "floating_text","hide_floating","kill_background",
        "app_notification_settings","installed_apps","send_intent","share_text",
        "open_last_photo","biometric_auth","set_alarm","stopwatch","sync_now",
        "set_ringtone","tile_state","widget_refresh","connectivity_check",
        "wifi_scan","data_used","sensor_read","sound_level","force_location",
        "encrypt_text","decrypt_text","javascript","udp_send","mqtt_publish",
        "home_assistant","contact_via_app","termux_command","root_shell",
        "shizuku_shell","create_shortcut","record_video","get_calendar",
        "ringer_mode","qr_generate","notification_click","silent_vibrate"};

    static boolean isV4Action(String t) {
        for (String a : V4_ACTIONS) if (a.equals(t)) return true;
        return false;
    }

    static String run(Context ctx, Macro m, Macro.ActionItem a,
                      Map<String,String> vars) throws Exception {
        String p = Vars.substitute(ctx, a.param, vars);
        String p2 = Vars.substitute(ctx, a.param2, vars);
        String pt = p.trim(), p2t = p2.trim();
        switch (a.type) {
            case "say_time": {
                String pattern = pt.equalsIgnoreCase("12h") ? "h:mm a" : "HH:mm";
                String text = new SimpleDateFormat(pattern, Locale.getDefault())
                        .format(new Date());
                return Engine.runActionPublic(ctx, m,
                        new Macro.ActionItem("tts", "The time is " + text, ""), vars);
            }
            case "voice_input": {
                String var = pt.isEmpty() ? "voice_text" : pt;
                String r = HelperActivities.VoiceActivity.listenAndWait(ctx, p2t);
                Vars.set(ctx, var, r);
                return "{" + var + "} = " + trunc(r, 200);
            }
            case "forward_sms": {
                String body = Vars.get(ctx, "sms_body");
                if (body == null || body.isEmpty()) body = p2;
                if (pt.isEmpty()) return "No destination number";
                SmsManager.getDefault().sendTextMessage(pt, null, body, null, null);
                return "SMS forwarded to " + pt;
            }
            case "speakerphone": {
                AudioManager am = audio(ctx);
                boolean on = isOn(pt) || (pt.isEmpty() && !am.isSpeakerphoneOn());
                am.setSpeakerphoneOn(on);
                return "Speakerphone " + (on ? "on" : "off");
            }
            case "mute_mic": {
                AudioManager am = audio(ctx);
                boolean on = isOn(pt) || (pt.isEmpty() && !am.isMicrophoneMute());
                am.setMicrophoneMute(on);
                return "Microphone " + (on ? "muted" : "unmuted");
            }
            case "open_call_log":
                return start(ctx, new Intent(Intent.ACTION_VIEW,
                        CallLog.Calls.CONTENT_URI), "Call log opened");
            case "clear_variables": {
                java.util.List<String> names = variableNames(ctx, pt);
                for (String k : names) Vars.set(ctx, k, "");
                return "Cleared " + names.size() + " variables";
            }
            case "delete_var": {
                if (pt.isEmpty()) return "No variable name";
                java.util.List<String> names = variableNames(ctx, pt);
                if (names.isEmpty()) Vars.removePath(ctx, pt);
                for (String k : names) Vars.remove(ctx, k);
                return "Deleted " + Math.max(1, names.size()) + " variables";
            }
            case "enable_category": case "disable_category": {
                boolean toggle = pt.toLowerCase(Locale.US).startsWith("toggle:");
                String cats = toggle ? pt.substring(7) : pt;
                boolean en = a.type.equals("enable_category");
                int n = 0;
                List<Macro> all = Store.load(ctx);
                for (String cat : cats.split(",")) {
                    String want = cat.trim();
                    for (Macro x : all) if (x.category.equalsIgnoreCase(want)) {
                        x.enabled = toggle ? !x.enabled : en; n++;
                    }
                }
                Store.save(ctx, all);
                MonitorService.start(ctx);
                return (toggle ? "Toggled " : en ? "Enabled " : "Disabled ") + n
                        + " macros in category " + cats;
            }
            case "auto_rotate": {
                if (!Settings.System.canWrite(ctx)) return needWriteSettings(ctx);
                int cur = Settings.System.getInt(ctx.getContentResolver(),
                        Settings.System.ACCELEROMETER_ROTATION, 0);
                boolean on = pt.equalsIgnoreCase("toggle") ? cur == 0 : isOn(pt);
                Settings.System.putInt(ctx.getContentResolver(),
                        Settings.System.ACCELEROMETER_ROTATION, on ? 1 : 0);
                return "Auto-rotate " + (on ? "on" : "off");
            }
            case "auto_sync": {
                boolean on = pt.equalsIgnoreCase("toggle")
                        ? !ContentResolver.getMasterSyncAutomatically() : isOn(pt);
                ContentResolver.setMasterSyncAutomatically(on);
                return "Auto-sync " + (on ? "on" : "off");
            }
            case "screen_wake": {
                PowerManager pm = (PowerManager)
                        ctx.getSystemService(Context.POWER_SERVICE);
                if (wakeLock == null) wakeLock = pm.newWakeLock(
                        PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                                | PowerManager.ACQUIRE_CAUSES_WAKEUP, "mdauto:wake");
                if (pt.equalsIgnoreCase("off")) {
                    if (wakeLock.isHeld()) wakeLock.release();
                    return "Wake lock released";
                }
                long sec = parseLong(pt, 10);
                wakeLock.acquire(Math.max(1, Math.min(3600, sec)) * 1000L);
                return "Screen woken for " + sec + "s";
            }
            case "dim_screen": {
                if (pt.equalsIgnoreCase("off") || pt.equals("0")) {
                    hideDim();
                    return "Dim overlay removed";
                }
                int pct = clampPct((int) parseLong(pt, 50));
                if (!canOverlay(ctx)) return needOverlay(ctx);
                showDim(ctx, pct);
                return "Dim overlay " + pct + "% (dim_screen off removes it)";
            }
            case "expand_notifications": {
                MDAutoAccessibilityService s = MDAutoAccessibilityService.get();
                if (s == null) return needAccessibility();
                return s.global("notifications");
            }
            case "key_event": {
                int code = keyCode(pt);
                if (code == -1) return "Unknown key: " + pt;
                if (code == -2) {
                    MDAutoAccessibilityService s = MDAutoAccessibilityService.get();
                    if (s == null) return needAccessibility();
                    return s.global(pt.toLowerCase(Locale.US));
                }
                String[] r = Engine.runShellCapture(ctx, "input keyevent " + code);
                return "Key " + pt + " sent (exit " + r[0] + ")"
                        + (r[0].equals("0") ? ""
                           : " - injection may need Shizuku/root");
            }
            case "read_screen": {
                MDAutoAccessibilityService s = MDAutoAccessibilityService.get();
                if (s == null) return needAccessibility();
                String var = pt.isEmpty() ? "screen_text" : pt;
                String text = s.readScreenText();
                Vars.set(ctx, var, text);
                return "{" + var + "} = " + trunc(text, 300);
            }
            case "check_text_screen": {
                MDAutoAccessibilityService s = MDAutoAccessibilityService.get();
                if (s == null) return needAccessibility();
                boolean found = s.readScreenText().toLowerCase(Locale.US)
                        .contains(pt.toLowerCase(Locale.US));
                String var = p2t.isEmpty() ? "text_on_screen" : p2t;
                Vars.set(ctx, var, String.valueOf(found));
                return "Text " + (found ? "found" : "not found")
                        + " on screen; {" + var + "}=" + found;
            }
            case "notification_clear": {
                MDAutoNotificationListener l = MDAutoNotificationListener.get();
                if (l == null) return needNotifListener();
                if (pt.isEmpty()) {
                    l.cancelAllNotifications();
                    return "All notifications cleared";
                }
                return l.dismissMatching(pt);
            }
            case "notification_dismiss": {
                MDAutoNotificationListener l = MDAutoNotificationListener.get();
                if (l == null) return needNotifListener();
                return l.dismissMatching(pt);
            }
            case "get_notifications": {
                MDAutoNotificationListener l = MDAutoNotificationListener.get();
                if (l == null) return needNotifListener();
                String var = pt.isEmpty() ? "notifications" : pt;
                String text = l.listActive(p2t);
                Vars.set(ctx, var, text);
                return "{" + var + "} = " + trunc(text, 300);
            }
            case "notification_click": {
                MDAutoNotificationListener l = MDAutoNotificationListener.get();
                if (l == null) return needNotifListener();
                return l.clickMatching(pt, p2t);
            }
            case "silent_vibrate": {
                int mode = isOn(pt) ? AudioManager.RINGER_MODE_VIBRATE
                        : AudioManager.RINGER_MODE_SILENT;
                try { audio(ctx).setRingerMode(mode); }
                catch (SecurityException e) {
                    return "Silent/vibrate needs Do-Not-Disturb access (Settings tab)";
                }
                return "Ringer mode: " + (isOn(pt) ? "vibrate" : "silent");
            }
            case "floating_text": {
                if (!canOverlay(ctx)) return needOverlay(ctx);
                showFloating(ctx, p.isEmpty() ? "MDAuto" : p, p2t);
                return "Floating text shown (tap or hide_floating removes it)";
            }
            case "hide_floating":
                hideFloating();
                hideDim();
                Extras.OverlayService.toggle(ctx, "off", "");
                return "Floating overlays hidden";
            case "kill_background": {
                ActivityManager am = (ActivityManager)
                        ctx.getSystemService(Context.ACTIVITY_SERVICE);
                if (!pt.isEmpty()) {
                    int killed = 0;
                    for (String pkg : pt.split(",")) {
                        String want = pkg.trim();
                        if (!want.isEmpty() && !want.equals("all.applications")) {
                            am.killBackgroundProcesses(want); killed++;
                        }
                    }
                    if (killed > 0)
                        return "Background processes killed for " + killed
                                + " apps (force-stop needs Shizuku/root)";
                }
                int n = 0;
                for (ApplicationInfo ai : ctx.getPackageManager()
                        .getInstalledApplications(0)) {
                    if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) == 0
                            && !ai.packageName.equals(ctx.getPackageName())) {
                        am.killBackgroundProcesses(ai.packageName); n++;
                    }
                }
                return "Background processes killed for " + n + " apps";
            }
            case "app_notification_settings": {
                String[] parts = pt.split("\\|", 2);
                String pkg = parts[0].trim().isEmpty()
                        ? ctx.getPackageName() : parts[0].trim();
                if (parts.length > 1 && !parts[1].trim().isEmpty()) {
                    boolean on = isOn(parts[1].trim());
                    String[] r = Engine.runShellCapture(ctx,
                            "appops set " + pkg + " POST_NOTIFICATION "
                            + (on ? "allow" : "ignore"));
                    if (r[0].equals("0"))
                        return "Notifications " + (on ? "enabled" : "disabled")
                                + " for " + pkg;
                    Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, pkg);
                    return start(ctx, i, "Could not change directly (needs "
                            + "Shizuku/root/ADB); notification settings opened");
                }
                Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, pkg);
                return start(ctx, i, "Notification settings opened");
            }
            case "installed_apps": {
                String var = pt.isEmpty() ? "installed_apps" : pt;
                StringBuilder sb = new StringBuilder();
                PackageManager pm = ctx.getPackageManager();
                for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
                    if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                            && !"all".equalsIgnoreCase(p2t)) continue;
                    if (sb.length() > 0) sb.append('\n');
                    sb.append(pm.getApplicationLabel(ai)).append('|')
                      .append(ai.packageName);
                }
                Vars.set(ctx, var, sb.toString());
                return "{" + var + "} has "
                        + sb.toString().split("\n").length + " apps";
            }
            case "send_intent": {
                String[] parts = p.split("\\|", -1);
                String action = parts[0].trim();
                if (action.isEmpty()) return "No intent action";
                Intent i = new Intent(action);
                if (parts.length > 1 && parts[1].contains("/")) {
                    String[] c = parts[1].trim().split("/", 2);
                    String cls = c[1].startsWith(".") ? c[0] + c[1] : c[1];
                    i.setComponent(new ComponentName(c[0], cls));
                } else if (parts.length > 1 && !parts[1].trim().isEmpty()) {
                    i.setPackage(parts[1].trim());
                }
                if (parts.length > 2) for (String kv : parts[2].split(",")) {
                    int eq = kv.indexOf('=');
                    if (eq <= 0) continue;
                    String key = kv.substring(0, eq).trim();
                    String value = kv.substring(eq + 1).trim();
                    if (key.equals("data")) {
                        if (i.getType() != null)
                            i.setDataAndType(Uri.parse(value), i.getType());
                        else i.setData(Uri.parse(value));
                    } else if (key.equals("type")) {
                        if (i.getData() != null)
                            i.setDataAndType(i.getData(), value);
                        else i.setType(value);
                    } else if (key.equals("category")) {
                        i.addCategory(value);
                    } else if (key.equals("flags")) {
                        try { i.addFlags(Integer.parseInt(value)); }
                        catch (Exception ignored) {}
                    } else {
                        putTypedExtra(i, key, value);
                    }
                }
                String mode = p2t.toLowerCase(Locale.US);
                if (mode.equals("activity")) {
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(i);
                } else if (mode.equals("service")) ctx.startService(i);
                else ctx.sendBroadcast(i);
                return "Intent sent: " + action;
            }
            case "share_text": {
                String[] sp = p2.split("\\|", 2);
                Intent i = new Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, p)
                        .putExtra(Intent.EXTRA_SUBJECT, sp[0]);
                if (sp.length > 1 && !sp[1].trim().isEmpty()) {
                    i.setPackage(sp[1].trim());
                    return start(ctx, i, "Shared to " + sp[1].trim());
                }
                return start(ctx, Intent.createChooser(i, "Share"),
                        "Share sheet opened");
            }
            case "open_last_photo": {
                Cursor cur = ctx.getContentResolver().query(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        new String[]{MediaStore.Images.Media._ID}, null, null,
                        MediaStore.Images.Media.DATE_ADDED + " DESC");
                if (cur == null || !cur.moveToFirst()) {
                    if (cur != null) cur.close();
                    return "No photos found (media permission?)";
                }
                long id = cur.getLong(0); cur.close();
                Uri uri = Uri.withAppendedPath(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        String.valueOf(id));
                Intent i = new Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, "image/*")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                if (!pt.isEmpty()) i.setPackage(pt);
                return start(ctx, i, "Last photo opened");
            }
            case "biometric_auth": {
                String var = pt.isEmpty() ? "auth_result" : pt;
                String r = HelperActivities.AuthActivity.authenticateAndWait(ctx);
                Vars.set(ctx, var, p2t.equalsIgnoreCase("boolean")
                        ? String.valueOf(r.equals("authenticated")) : r);
                return "Authentication: " + r;
            }
            case "set_alarm": {
                if (pt.equalsIgnoreCase("dismiss")) {
                    return start(ctx, new Intent(AlarmClock.ACTION_DISMISS_ALARM),
                            "Alarm dismissed");
                }
                String[] hm = pt.split(":");
                if (hm.length < 2) return "Use HH:MM, e.g. 07:30";
                Intent i = new Intent(AlarmClock.ACTION_SET_ALARM)
                        .putExtra(AlarmClock.EXTRA_HOUR,
                                Integer.parseInt(hm[0].trim()))
                        .putExtra(AlarmClock.EXTRA_MINUTES,
                                Integer.parseInt(hm[1].trim()))
                        .putExtra(AlarmClock.EXTRA_MESSAGE, p2)
                        .putExtra(AlarmClock.EXTRA_SKIP_UI, true);
                String label = p2;
                int daysAt = p2.indexOf("|days=");
                if (daysAt >= 0) {
                    label = p2.substring(0, daysAt);
                    java.util.ArrayList<Integer> days = new java.util.ArrayList<>();
                    for (String d : p2.substring(daysAt + 6).split(",")) {
                        int day = dayOfWeek(d.trim());
                        if (day > 0) days.add(day);
                    }
                    if (!days.isEmpty())
                        i.putExtra(AlarmClock.EXTRA_DAYS, days);
                }
                i.putExtra(AlarmClock.EXTRA_MESSAGE, label);
                return start(ctx, i, "Alarm set for " + pt);
            }
            case "stopwatch": {
                String cmd = pt.toLowerCase(Locale.US);
                if (cmd.equals("start")) {
                    stopwatchStart = SystemClock.elapsedRealtime();
                    return "Stopwatch started";
                }
                if (cmd.equals("stop") || cmd.equals("pause")) {
                    if (stopwatchStart > 0) stopwatchAccum +=
                            SystemClock.elapsedRealtime() - stopwatchStart;
                    stopwatchStart = 0;
                    Vars.set(ctx, "stopwatch_ms", String.valueOf(stopwatchAccum));
                    return "Stopwatch stopped at " + stopwatchAccum + "ms";
                }
                if (cmd.equals("reset_start")) {
                    stopwatchAccum = 0;
                    stopwatchStart = SystemClock.elapsedRealtime();
                    return "Stopwatch reset and started";
                }
                if (cmd.equals("reset")) {
                    stopwatchStart = 0; stopwatchAccum = 0;
                    return "Stopwatch reset";
                }
                long cur = stopwatchAccum + (stopwatchStart > 0
                        ? SystemClock.elapsedRealtime() - stopwatchStart : 0);
                String var = pt.isEmpty() ? "stopwatch_ms" : pt;
                Vars.set(ctx, var, String.valueOf(cur));
                return "Stopwatch " + cur + "ms -> {" + var + "}";
            }
            case "sync_now": {
                Bundle extras = new Bundle();
                extras.putBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, true);
                extras.putBoolean(ContentResolver.SYNC_EXTRAS_EXPEDITED, true);
                if (pt.isEmpty()) {
                    ContentResolver.requestSync(null, null, extras);
                } else {
                    for (String auth : pt.split(","))
                        ContentResolver.requestSync(null, auth.trim(), extras);
                }
                return "Sync requested";
            }
            case "set_ringtone": {
                if (!Settings.System.canWrite(ctx)) return needWriteSettings(ctx);
                Uri uri = pt.startsWith("content:") ? Uri.parse(pt)
                        : pt.startsWith("/") ? Uri.fromFile(new File(pt))
                        : ringtoneByName(ctx, pt);
                RingtoneManager.setActualDefaultRingtoneUri(ctx,
                        RingtoneManager.TYPE_RINGTONE, uri);
                return "Ringtone set";
            }
            case "tile_state": {
                String[] tp = pt.split("\\|", -1);
                if (!tp[0].trim().isEmpty()) Extras.setTileMacro(ctx, tp[0].trim());
                String state = "", label = "";
                for (int i = 1; i < tp.length; i++) {
                    String v = tp[i].trim();
                    if (v.startsWith("label=")) label = v.substring(6);
                    else if (!v.isEmpty()) state = v;
                }
                Extras.setTileState(ctx, label, state);
                if (Build.VERSION.SDK_INT >= 24) {
                    android.service.quicksettings.TileService
                            .requestListeningState(ctx, new ComponentName(ctx,
                                    Extras.MacroTileService.class));
                }
                return "Tile updated: " + pt;
            }
            case "widget_refresh":
                if (!pt.isEmpty()) Extras.setWidgetMacro(ctx, pt);
                Extras.refreshWidgets(ctx);
                return "Widgets refreshed";
            case "connectivity_check": {
                String var = p2t.isEmpty() ? "connectivity" : p2t;
                if (!pt.isEmpty() && pt.contains(".")) {
                    String host = pt.replaceFirst("^[a-zA-Z]+://", "")
                            .split("/")[0].split(":")[0];
                    boolean ok = false;
                    try {
                        Socket sock = new Socket();
                        sock.connect(new java.net.InetSocketAddress(host, 80), 3000);
                        sock.close();
                        ok = true;
                    } catch (Exception ignored) {}
                    Vars.set(ctx, var, String.valueOf(ok));
                    return "Connectivity to " + host + ": " + ok;
                }
                String state = connectivityState(ctx);
                Vars.set(ctx, var, state);
                return "Connectivity: " + state;
            }
            case "wifi_scan": {
                String var = pt.isEmpty() ? "wifi_networks" : pt;
                WifiManager wm = (WifiManager) ctx.getApplicationContext()
                        .getSystemService(Context.WIFI_SERVICE);
                try { wm.startScan(); } catch (Exception ignored) {}
                Thread.sleep(1500);
                StringBuilder sb = new StringBuilder();
                try {
                    for (ScanResult r : wm.getScanResults()) {
                        if (sb.length() > 0) sb.append('\n');
                        sb.append(r.SSID).append('|').append(r.level).append("dBm");
                    }
                } catch (SecurityException e) {
                    return "Wi-Fi scan needs location permission";
                }
                Vars.set(ctx, var, sb.toString());
                return "{" + var + "} = " + trunc(sb.toString(), 300);
            }
            case "data_used": {
                String var = pt.isEmpty() ? "data_used_bytes" : pt;
                String[] dp = p2t.split("\\|", -1);
                long days = parseLong(dp[0], 30);
                String network = dp.length > 1 ? dp[1].trim() : "all";
                String unit = dp.length > 2 ? dp[2].trim().toLowerCase(Locale.US)
                        : "bytes";
                long bytes = dataUsed(ctx, days, network);
                if (bytes < 0) return "Data usage needs Usage access permission";
                double value = bytes;
                if (unit.equals("kb")) value = bytes / 1024.0;
                else if (unit.equals("mb")) value = bytes / 1048576.0;
                else if (unit.equals("gb")) value = bytes / 1073741824.0;
                String out = unit.equals("bytes")
                        ? String.valueOf(bytes)
                        : String.format(Locale.US, "%.2f", value);
                Vars.set(ctx, var, out);
                return "Data used (" + days + "d, " + network + "): "
                        + out + " " + unit;
            }
            case "sensor_read": {
                String[] parts = pt.split("\\|", -1);
                int type = sensorType(parts[0].trim());
                if (type < 0) return "Unknown sensor: " + parts[0];
                float[] vals = readSensor(ctx, type);
                if (!p2t.isEmpty())
                    Vars.set(ctx, p2t, String.valueOf(vals != null));
                if (vals == null) return "Sensor not available: " + parts[0];
                StringBuilder sb = new StringBuilder();
                for (float v : vals) {
                    if (sb.length() > 0) sb.append(',');
                    sb.append(v);
                }
                String var = parts.length > 1 && !parts[1].trim().isEmpty()
                        ? parts[1].trim() : "sensor_value";
                Vars.set(ctx, var, sb.toString());
                return "{" + var + "} = " + sb;
            }
            case "sound_level": {
                String var = pt.isEmpty() ? "sound_level_db" : pt;
                double db = soundLevel(ctx, (int) parseLong(p2t, 1000));
                if (db < 0) return "Sound level needs microphone permission";
                Vars.set(ctx, var, String.format(Locale.US, "%.1f", db));
                return "Sound level ~" + String.format(Locale.US, "%.1f", db)
                        + " dB";
            }
            case "force_location": {
                String var = pt.isEmpty() ? "location" : pt;
                Location loc = freshLocation(ctx,
                        (int) parseLong(p2t.split("\\|")[0], 15));
                if (loc == null) return "No location fix (permission/GPS?)";
                String v = loc.getLatitude() + "," + loc.getLongitude();
                Vars.set(ctx, var, v);
                Vars.set(ctx, "latitude", String.valueOf(loc.getLatitude()));
                Vars.set(ctx, "longitude", String.valueOf(loc.getLongitude()));
                return "Location " + v;
            }
            case "encrypt_text": case "decrypt_text": {
                boolean enc = a.type.equals("encrypt_text");
                String[] parts = p.split("\\|", 2);
                if (parts.length < 2) return "Use passphrase|text";
                String out = crypto(parts[0], parts[1], enc);
                String var = p2t.isEmpty()
                        ? (enc ? "encrypted" : "decrypted") : p2t;
                Vars.set(ctx, var, out);
                return "{" + var + "} = " + trunc(out, 200);
            }
            case "javascript": {
                String r = HelperActivities.JsActivity.evalAndWait(ctx, p);
                if (!p2t.isEmpty()) Vars.set(ctx, p2t, r);
                return "JS result: " + trunc(r, 500);
            }
            case "udp_send": {
                String[] parts = pt.split(":", 2);
                if (parts.length < 2)
                    return "Use host:port, message in second field";
                try {
                    byte[] data = p2.getBytes(StandardCharsets.UTF_8);
                    DatagramSocket sock = new DatagramSocket();
                    sock.send(new DatagramPacket(data, data.length,
                            InetAddress.getByName(parts[0].trim()),
                            Integer.parseInt(parts[1].trim())));
                    sock.close();
                } catch (Exception e) {
                    if (V12Settings.udpNotifyFailure(ctx))
                        Engine.notify(ctx, m.name,
                                "UDP send failed: " + e.getMessage());
                    return "UDP failed: " + e.getMessage();
                }
                return "UDP sent to " + pt;
            }
            case "mqtt_publish": {
                String[] parts = p.split("\\|", 2);
                if (parts.length < 2)
                    return "Use host:port|topic, payload in second field";
                String[] hp = parts[0].trim().split(":", 2);
                mqttPublish(hp[0], hp.length > 1 ? Integer.parseInt(hp[1]) : 1883,
                        parts[1].trim(), p2);
                return "MQTT published to " + parts[1].trim();
            }
            case "home_assistant": {
                String[] parts = p.split("\\|", -1);
                if (parts.length < 3) return "Use baseUrl|domain.service|token";
                String url = parts[0].trim().replaceAll("/+$", "")
                        + "/api/services/" + parts[1].trim().replace('.', '/');
                HttpURLConnection c = (HttpURLConnection)
                        new URL(url).openConnection();
                c.setRequestMethod("POST");
                c.setRequestProperty("Authorization", "Bearer " + parts[2].trim());
                c.setRequestProperty("Content-Type", "application/json");
                c.setDoOutput(true);
                c.getOutputStream().write((p2t.isEmpty() ? "{}" : p2)
                        .getBytes(StandardCharsets.UTF_8));
                return "Home Assistant " + parts[1].trim()
                        + " -> HTTP " + c.getResponseCode();
            }
            case "contact_via_app": {
                String[] parts = p2.split("\\|", 2);
                String number = parts[0].replaceAll("[^0-9+]", "");
                String text = parts.length > 1 ? parts[1] : "";
                String app = pt.toLowerCase(Locale.US);
                if (app.equals("sms")) {
                    return start(ctx, new Intent(Intent.ACTION_SENDTO,
                            Uri.parse("smsto:" + number))
                            .putExtra("sms_body", text), "SMS composer opened");
                }
                Uri.Builder b = new Uri.Builder().scheme("https");
                if (app.equals("telegram"))
                    b.authority("t" + ".me")
                     .appendPath("+" + number.replace("+", ""));
                else if (app.equals("signal"))
                    b.authority("signal" + ".me").appendPath("#p/" + number);
                else {
                    b.authority("wa" + ".me")
                     .appendPath(number.replace("+", ""));
                    if (!text.isEmpty()) b.appendQueryParameter("text", text);
                }
                return start(ctx, new Intent(Intent.ACTION_VIEW, b.build()),
                        "Opened " + pt + " chat");
            }
            case "termux_command": {
                if ("external".equalsIgnoreCase(p2t)) {
                    Intent i = new Intent("com.termux.RUN_COMMAND")
                            .setClassName("com.termux",
                                    "com.termux.app.RunCommandService")
                            .putExtra("com.termux.RUN_COMMAND_PATH",
                                    "/data/data/com.termux/files/usr/bin/bash")
                            .putExtra("com.termux.RUN_COMMAND_ARGUMENTS",
                                    new String[]{"-c", p})
                            .putExtra("com.termux.RUN_COMMAND_BACKGROUND", true);
                    try {
                        if (Build.VERSION.SDK_INT >= 26)
                            ctx.startForegroundService(i);
                        else ctx.startService(i);
                        return "Command sent to external Termux (needs "
                                + "allow-external-apps + RUN_COMMAND permission)";
                    } catch (Exception e) {
                        return "External Termux not available: " + e.getMessage();
                    }
                }
                String[] r = Engine.runShellCapture(ctx, p);
                if (!p2t.isEmpty()) Vars.set(ctx, p2t, r[1]);
                return "exit " + r[0]
                        + (r[1].isEmpty() ? "" : ": " + trunc(r[1], 800));
            }
            case "root_shell": {
                String[] r = runSu(p);
                if (!p2t.isEmpty()) Vars.set(ctx, p2t, r[1]);
                return "root exit " + r[0]
                        + (r[1].isEmpty() ? "" : ": " + trunc(r[1], 800));
            }
            case "shizuku_shell": {
                if (!isInstalled(ctx, "moe.shizuku.privileged.api"))
                    return "Shizuku not installed (install + start Shizuku, "
                            + "or use root_shell)";
                String[] r = Engine.runShellCapture(ctx,
                        "rish -c " + shellQuote(p) + " 2>&1 || "
                        + "echo 'rish not on PATH - export it from Shizuku app'");
                if (!p2t.isEmpty()) Vars.set(ctx, p2t, r[1]);
                return "Shizuku exit " + r[0] + ": " + trunc(r[1], 800);
            }
            case "create_shortcut": {
                Macro target = Store.byNameOrId(ctx, pt);
                if (target == null) return "Macro not found: " + pt;
                if (Build.VERSION.SDK_INT < 26)
                    return "Pinned shortcuts need Android 8+";
                ShortcutManager sm = ctx.getSystemService(ShortcutManager.class);
                if (sm == null || !sm.isRequestPinShortcutSupported())
                    return "Launcher does not support pinned shortcuts";
                Intent run = new Intent(ctx, MainActivity.class)
                        .setAction("com.mdauto.RUN_MACRO")
                        .putExtra("macro_id", target.id);
                ShortcutInfo info = new ShortcutInfo.Builder(
                        ctx, "macro_" + target.id)
                        .setShortLabel(target.name)
                        .setIcon(Icon.createWithResource(
                                ctx, R.drawable.ic_launcher))
                        .setIntent(run).build();
                boolean ok = sm.requestPinShortcut(info, null);
                return ok ? "Shortcut requested for " + target.name
                          : "Shortcut request refused by launcher";
            }
            case "record_video": {
                String r = HelperActivities.VideoActivity.recordAndWait(
                        ctx, (int) parseLong(pt, 10));
                if (!p2t.isEmpty()) Vars.set(ctx, p2t, r);
                return "Video: " + r;
            }
            case "get_calendar": {
                String var = p2t.isEmpty() ? "calendar_events" : p2t;
                String text = calendarEvents(ctx, parseLong(pt, 7));
                Vars.set(ctx, var, text);
                return "{" + var + "} = " + trunc(text, 300);
            }
            case "ringer_mode": {
                int mode;
                switch (pt.toLowerCase(Locale.US)) {
                    case "silent": mode = AudioManager.RINGER_MODE_SILENT; break;
                    case "vibrate": mode = AudioManager.RINGER_MODE_VIBRATE; break;
                    default: mode = AudioManager.RINGER_MODE_NORMAL;
                }
                try { audio(ctx).setRingerMode(mode); }
                catch (SecurityException e) {
                    return "Ringer mode needs Do-Not-Disturb access (Settings tab)";
                }
                return "Ringer mode: " + pt;
            }
            case "qr_generate": {
                String[] qp = p2t.split("\\|", 2);
                String fileName = qp.length > 1 && qp[1].endsWith(".png")
                        ? new File(qp[1]).getName() : "qr.png";
                String out = new File(Engine.downloadDir(ctx), fileName)
                        .getAbsolutePath();
                // Bundled ZXing core (Apache-2.0, see NOTICE) first;
                // terminal Python qrcode remains as a fallback.
                boolean zxingOk = false;
                try {
                    com.google.zxing.common.BitMatrix matrix =
                            new com.google.zxing.qrcode.QRCodeWriter()
                                    .encode(p,
                                            com.google.zxing.BarcodeFormat
                                                    .QR_CODE, 512, 512);
                    android.graphics.Bitmap bmp = android.graphics.Bitmap
                            .createBitmap(512, 512,
                                    android.graphics.Bitmap.Config.ARGB_8888);
                    for (int y = 0; y < 512; y++)
                        for (int x = 0; x < 512; x++)
                            bmp.setPixel(x, y, matrix.get(x, y)
                                    ? Color.BLACK : Color.WHITE);
                    try (java.io.FileOutputStream fos =
                                 new java.io.FileOutputStream(out)) {
                        zxingOk = bmp.compress(
                                android.graphics.Bitmap.CompressFormat.PNG,
                                100, fos);
                    }
                } catch (Exception ignored) { zxingOk = false; }
                if (!zxingOk) {
                    File python = new File(ctx.getFilesDir(),
                            "usr/bin/python");
                    if (!python.exists())
                        return "QR generation failed";
                    String code = "import qrcode,sys;"
                            + " qrcode.make(sys.argv[1]).save(sys.argv[2])";
                    String[] r = Engine.runShellCapture(ctx, "python -c "
                            + shellQuote(code) + " " + shellQuote(p)
                            + " " + shellQuote(out));
                    if (!r[0].equals("0"))
                        return "QR failed (pip install qrcode?): "
                                + trunc(r[1], 300);
                }
                String[] qp2 = p2t.split("\\|", 2);
                if (!qp2[0].isEmpty() && !qp2[0].equals("display"))
                    Vars.set(ctx, qp2[0], out);
                if (p2t.contains("display")) {
                    Intent view = new Intent(Intent.ACTION_VIEW)
                            .setDataAndType(Uri.fromFile(new File(out)), "image/png")
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try { ctx.startActivity(view); } catch (Exception ignored) {}
                }
                return "QR saved to " + out;
            }
            default:
                return "Unknown v4 action: " + a.type;
        }
    }

    static Boolean constraint(Context ctx, Macro.Constraint c) {
        String p = c.param == null ? "" : c.param.trim();
        try {
            Boolean extra = extraConstraint(ctx, c.type, p);
            if (extra != null) return extra;
            switch (c.type) {
                case "device_locked": return keyguard(ctx).isKeyguardLocked();
                case "device_unlocked": return !keyguard(ctx).isKeyguardLocked();
                case "bt_connected": return btConnected(ctx, p);
                case "headphones_connected": return headphones(ctx);
                case "airplane_mode": return Settings.Global.getInt(
                        ctx.getContentResolver(),
                        Settings.Global.AIRPLANE_MODE_ON, 0) == 1;
                case "mobile_data": return hasTransport(ctx,
                        NetworkCapabilities.TRANSPORT_CELLULAR);
                case "roaming": {
                    TelephonyManager tm = (TelephonyManager)
                            ctx.getSystemService(Context.TELEPHONY_SERVICE);
                    return tm != null && tm.isNetworkRoaming();
                }
                case "vpn_active": return hasTransport(ctx,
                        NetworkCapabilities.TRANSPORT_VPN);
                case "nfc_on": {
                    NfcAdapter n = NfcAdapter.getDefaultAdapter(ctx);
                    return n != null && n.isEnabled();
                }
                case "gps_on": {
                    LocationManager lm = (LocationManager)
                            ctx.getSystemService(Context.LOCATION_SERVICE);
                    return lm != null
                            && lm.isProviderEnabled(LocationManager.GPS_PROVIDER);
                }
                case "app_installed": return isInstalled(ctx, p);
                case "app_enabled": {
                    try {
                        return ctx.getPackageManager()
                                .getApplicationInfo(p, 0).enabled;
                    } catch (Exception e) { return false; }
                }
                case "in_call": {
                    TelephonyManager tm = (TelephonyManager)
                            ctx.getSystemService(Context.TELEPHONY_SERVICE);
                    return tm != null && tm.getCallState()
                            != TelephonyManager.CALL_STATE_IDLE;
                }
                case "music_active": return audio(ctx).isMusicActive();
                case "volume_gte": case "volume_lte": {
                    AudioManager am = audio(ctx);
                    int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                    int pct = max == 0 ? 0 : am.getStreamVolume(
                            AudioManager.STREAM_MUSIC) * 100 / max;
                    int thr = Integer.parseInt(p);
                    return c.type.equals("volume_gte") ? pct >= thr : pct <= thr;
                }
                case "brightness_gte": case "brightness_lte": {
                    int v = Settings.System.getInt(ctx.getContentResolver(),
                            Settings.System.SCREEN_BRIGHTNESS, 0) * 100 / 255;
                    int thr = Integer.parseInt(p);
                    return c.type.equals("brightness_gte") ? v >= thr : v <= thr;
                }
                case "dnd_on": {
                    NotificationManager nm = (NotificationManager)
                            ctx.getSystemService(Context.NOTIFICATION_SERVICE);
                    if (nm == null) return false;
                    int f = nm.getCurrentInterruptionFilter();
                    if (p.equalsIgnoreCase("priority"))
                        return f == NotificationManager.INTERRUPTION_FILTER_PRIORITY;
                    if (p.equalsIgnoreCase("silence"))
                        return f == NotificationManager.INTERRUPTION_FILTER_NONE;
                    if (p.equalsIgnoreCase("alarms"))
                        return f == NotificationManager.INTERRUPTION_FILTER_ALARMS;
                    return f != NotificationManager.INTERRUPTION_FILTER_ALL;
                }
                case "dark_theme": return isDark(ctx);
                case "auto_rotate": return Settings.System.getInt(
                        ctx.getContentResolver(),
                        Settings.System.ACCELEROMETER_ROTATION, 0) == 1;
                case "torch_on": return torchState;
                case "battery_temp_gte":
                    return batteryTemp(ctx) >= Double.parseDouble(p);
                case "battery_saver": {
                    PowerManager pm = (PowerManager)
                            ctx.getSystemService(Context.POWER_SERVICE);
                    return pm != null && pm.isPowerSaveMode();
                }
                case "compare_value": {
                    String[] parts = p.split("\\|", 3);
                    if (parts.length < 3) return false;
                    return Engine.compareValues(
                            Vars.substitute(ctx, parts[0], null),
                            parts[1].trim(),
                            Vars.substitute(ctx, parts[2], null));
                }
                case "foreground_app": {
                    String fg = foregroundApp(ctx);
                    if (fg == null) return false;
                    for (String want : p.split(","))
                        if (fg.toLowerCase(Locale.US).contains(
                                want.trim().toLowerCase(Locale.US)))
                            return true;
                    return false;
                }
                case "calendar_busy": return calendarBusy(ctx, p);
                case "time_since_boot_gte":
                    return SystemClock.elapsedRealtime() / 60000
                            >= Long.parseLong(p);
                case "macro_enabled": {
                    for (String want : p.split(",")) {
                        Macro t = Store.byNameOrId(ctx, want.trim());
                        if (t != null && t.enabled) return true;
                    }
                    return false;
                }
                case "system_setting": {
                    String[] opParts = p.split("\\|", 3);
                    if (opParts.length == 3) {
                        String[] nk2 = opParts[0].split(":", 2);
                        if (nk2.length < 2) return false;
                        String actual = settingValue(ctx, nk2[0].trim(),
                                nk2[1].trim());
                        return Engine.compareValues(actual,
                                opParts[1].trim(), opParts[2].trim());
                    }
                    String[] kv = p.split("=", 2);
                    String[] nk = kv[0].split(":", 2);
                    if (kv.length < 2 || nk.length < 2) return false;
                    String v;
                    if (nk[0].equals("secure")) v = Settings.Secure.getString(
                            ctx.getContentResolver(), nk[1].trim());
                    else if (nk[0].equals("global")) v = Settings.Global
                            .getString(ctx.getContentResolver(), nk[1].trim());
                    else v = Settings.System.getString(
                            ctx.getContentResolver(), nk[1].trim());
                    return kv[1].trim().equals(v == null ? "" : v);
                }
                case "accessibility_on": {
                    if (p.isEmpty()) return MDAutoAccessibilityService.isRunning();
                    String enabled = Settings.Secure.getString(
                            ctx.getContentResolver(),
                            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
                    return enabled != null && enabled.toLowerCase(Locale.US)
                            .contains(p.toLowerCase(Locale.US));
                }
                case "day_of_month": {
                    int today = Calendar.getInstance().get(Calendar.DAY_OF_MONTH);
                    for (String d : p.split(","))
                        if (Integer.parseInt(d.trim()) == today) return true;
                    return false;
                }
                case "month": {
                    int month = Calendar.getInstance().get(Calendar.MONTH) + 1;
                    for (String d : p.split(","))
                        if (Integer.parseInt(d.trim()) == month) return true;
                    return false;
                }
                case "daytime": {
                    double[] ll = Vars.lastLatLon(ctx);
                    long[] times = Extras.Sun.timesForDay(ll[0], ll[1],
                            System.currentTimeMillis());
                    long now = System.currentTimeMillis();
                    String mode = p.toLowerCase(Locale.US);
                    if (mode.equals("before_sunrise")) return now < times[0];
                    if (mode.equals("after_sunrise")) return now >= times[0];
                    if (mode.equals("before_sunset")) return now < times[1];
                    if (mode.equals("after_sunset")) return now >= times[1];
                    boolean day = now >= times[0] && now <= times[1];
                    return mode.equals("night") ? !day : day;
                }
                case "ssid_match": {
                    WifiManager wm = (WifiManager) ctx.getApplicationContext()
                            .getSystemService(Context.WIFI_SERVICE);
                    WifiInfo info = wm == null ? null : wm.getConnectionInfo();
                    String ssid = info == null || info.getSSID() == null ? ""
                            : info.getSSID().replace("\"", "");
                    return ssid.toLowerCase(Locale.US)
                            .contains(p.toLowerCase(Locale.US));
                }
                case "ip_match": {
                    String ips = localIps().toLowerCase(Locale.US);
                    String want = p.toLowerCase(Locale.US);
                    if (want.contains("*")) {
                        String regex = want.replace(".", "\\.")
                                .replace("*", ".*");
                        return ips.matches("(?s).*" + regex + ".*");
                    }
                    return ips.contains(want);
                }
                default: return null;
            }
        } catch (Exception e) {
            return false;
        }
    }


    private static java.util.List<String> variableNames(Context ctx, String spec) {
        java.util.List<String> out = new ArrayList<>();
        String s = spec == null ? "" : spec.trim();
        if (s.isEmpty()) {
            out.addAll(Vars.all(ctx).keySet());
            return out;
        }
        if (s.startsWith("pattern:") || s.startsWith("regex:")) {
            boolean regex = s.startsWith("regex:");
            String pattern = s.substring(regex ? 6 : 8).trim();
            String regexText = regex ? pattern
                    : pattern.replace(".", "\\.").replace("*", ".*")
                            .replace("?", ".");
            for (String k : Vars.all(ctx).keySet())
                if (k.matches(regexText)) out.add(k);
            return out;
        }
        for (String name : s.split(",")) {
            String n = name.trim();
            if (!n.isEmpty()) out.add(n);
        }
        return out;
    }

    private static void putTypedExtra(Intent i, String key, String value) {
        try {
            if (value.startsWith("bool:"))
                i.putExtra(key, Boolean.parseBoolean(value.substring(5)));
            else if (value.startsWith("int:"))
                i.putExtra(key, Integer.parseInt(value.substring(4)));
            else if (value.startsWith("long:"))
                i.putExtra(key, Long.parseLong(value.substring(5)));
            else if (value.startsWith("float:"))
                i.putExtra(key, Float.parseFloat(value.substring(6)));
            else if (value.startsWith("double:"))
                i.putExtra(key, Double.parseDouble(value.substring(7)));
            else if (value.startsWith("uri:"))
                i.putExtra(key, Uri.parse(value.substring(4)));
            else if (value.startsWith("array:"))
                i.putExtra(key, value.substring(6).split(";"));
            else if (value.equalsIgnoreCase("true")
                    || value.equalsIgnoreCase("false"))
                i.putExtra(key, Boolean.parseBoolean(value));
            else i.putExtra(key, value);
        } catch (Exception e) {
            i.putExtra(key, value);
        }
    }

    private static int dayOfWeek(String d) {
        switch (d.toLowerCase(Locale.US)) {
            case "sun": case "sunday": return Calendar.SUNDAY;
            case "mon": case "monday": return Calendar.MONDAY;
            case "tue": case "tuesday": return Calendar.TUESDAY;
            case "wed": case "wednesday": return Calendar.WEDNESDAY;
            case "thu": case "thursday": return Calendar.THURSDAY;
            case "fri": case "friday": return Calendar.FRIDAY;
            case "sat": case "saturday": return Calendar.SATURDAY;
            default:
                try {
                    int n = Integer.parseInt(d);
                    return n >= 1 && n <= 7 ? n : -1;
                } catch (Exception e) { return -1; }
        }
    }

    private static Uri ringtoneByName(Context ctx, String name) {
        if (name == null || name.trim().isEmpty())
            return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        RingtoneManager rm = new RingtoneManager(ctx);
        rm.setType(RingtoneManager.TYPE_RINGTONE);
        Cursor cur = rm.getCursor();
        try {
            while (cur != null && cur.moveToNext()) {
                String title = cur.getString(RingtoneManager.TITLE_COLUMN_INDEX);
                if (title != null && title.toLowerCase(Locale.US)
                        .contains(name.trim().toLowerCase(Locale.US)))
                    return rm.getRingtoneUri(cur.getPosition());
            }
        } finally {
            if (cur != null) cur.close();
        }
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
    }

    private static String settingValue(Context ctx, String table, String key) {
        String v;
        if (table.equals("secure"))
            v = Settings.Secure.getString(ctx.getContentResolver(), key);
        else if (table.equals("global"))
            v = Settings.Global.getString(ctx.getContentResolver(), key);
        else
            v = Settings.System.getString(ctx.getContentResolver(), key);
        return v == null ? "" : v;
    }

    private static Boolean extraConstraint(Context ctx, String type, String p)
            throws Exception {
        switch (type) {
            case "bt_disconnected": return !btConnected(ctx, p);
            case "headphones_disconnected": return !headphones(ctx);
            case "airplane_off": return Settings.Global.getInt(
                    ctx.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) == 0;
            case "mobile_data_off": return !hasTransport(ctx,
                    NetworkCapabilities.TRANSPORT_CELLULAR);
            case "data_available": return !connectivityState(ctx).equals("offline");
            case "data_unavailable": return connectivityState(ctx).equals("offline");
            case "not_roaming": {
                TelephonyManager tm = (TelephonyManager)
                        ctx.getSystemService(Context.TELEPHONY_SERVICE);
                return tm == null || !tm.isNetworkRoaming();
            }
            case "roaming_setting": case "roaming_setting_off": {
                int v = Settings.Global.getInt(ctx.getContentResolver(),
                        Settings.Global.DATA_ROAMING, 0);
                return type.equals("roaming_setting") ? v == 1 : v == 0;
            }
            case "vpn_inactive": return !hasTransport(ctx,
                    NetworkCapabilities.TRANSPORT_VPN);
            case "nfc_off": {
                NfcAdapter n = NfcAdapter.getDefaultAdapter(ctx);
                return n == null || !n.isEnabled();
            }
            case "gps_off": {
                LocationManager lm = (LocationManager)
                        ctx.getSystemService(Context.LOCATION_SERVICE);
                return lm == null
                        || !lm.isProviderEnabled(LocationManager.GPS_PROVIDER);
            }
            case "app_not_installed": return !isInstalled(ctx, p);
            case "app_disabled": {
                try {
                    return !ctx.getPackageManager()
                            .getApplicationInfo(p, 0).enabled;
                } catch (Exception e) { return true; }
            }
            case "not_in_call": {
                TelephonyManager tm = (TelephonyManager)
                        ctx.getSystemService(Context.TELEPHONY_SERVICE);
                return tm == null || tm.getCallState()
                        == TelephonyManager.CALL_STATE_IDLE;
            }
            case "music_inactive": return !audio(ctx).isMusicActive();
            case "volume_eq": {
                AudioManager am = audio(ctx);
                int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                int pct = max == 0 ? 0 : am.getStreamVolume(
                        AudioManager.STREAM_MUSIC) * 100 / max;
                return pct == Integer.parseInt(p);
            }
            case "brightness_eq": {
                int v = Settings.System.getInt(ctx.getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS, 0) * 100 / 255;
                return v == Integer.parseInt(p);
            }
            case "auto_brightness": {
                int v = Settings.System.getInt(ctx.getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS_MODE, 0);
                boolean auto = v == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC;
                return p.equalsIgnoreCase("off") ? !auto : auto;
            }
            case "dnd_off": {
                NotificationManager nm = (NotificationManager)
                        ctx.getSystemService(Context.NOTIFICATION_SERVICE);
                return nm != null && nm.getCurrentInterruptionFilter()
                        == NotificationManager.INTERRUPTION_FILTER_ALL;
            }
            case "light_theme": return !isDark(ctx);
            case "auto_rotate_off": return Settings.System.getInt(
                    ctx.getContentResolver(),
                    Settings.System.ACCELEROMETER_ROTATION, 0) == 0;
            case "torch_off": return !torchState;
            case "battery_temp_lte":
                return batteryTemp(ctx) <= Double.parseDouble(p);
            case "battery_temp_eq":
                return Math.abs(batteryTemp(ctx) - Double.parseDouble(p)) < 0.6;
            case "battery_saver_off": {
                PowerManager pm = (PowerManager)
                        ctx.getSystemService(Context.POWER_SERVICE);
                return pm == null || !pm.isPowerSaveMode();
            }
            case "calendar_free": return !calendarBusy(ctx, p);
            case "time_since_boot_lte":
                return SystemClock.elapsedRealtime() / 60000
                        <= Long.parseLong(p);
            case "macro_disabled": {
                for (String want : p.split(",")) {
                    Macro t = Store.byNameOrId(ctx, want.trim());
                    if (t == null || !t.enabled) return true;
                }
                return false;
            }
            case "accessibility_off": {
                if (p.isEmpty()) return !MDAutoAccessibilityService.isRunning();
                String enabled = Settings.Secure.getString(
                        ctx.getContentResolver(),
                        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
                return enabled == null || !enabled.toLowerCase(Locale.US)
                        .contains(p.toLowerCase(Locale.US));
            }
            case "ringer_mode_is": {
                int mode = audio(ctx).getRingerMode();
                String want = p.toLowerCase(Locale.US);
                if (want.equals("silent"))
                    return mode == AudioManager.RINGER_MODE_SILENT;
                if (want.equals("vibrate"))
                    return mode == AudioManager.RINGER_MODE_VIBRATE;
                if (want.equals("vibrate_or_silent"))
                    return mode != AudioManager.RINGER_MODE_NORMAL;
                return mode == AudioManager.RINGER_MODE_NORMAL;
            }
            default: return null;
        }
    }

    private static AudioManager audio(Context ctx) {
        return (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
    }
    private static KeyguardManager keyguard(Context ctx) {
        return (KeyguardManager) ctx.getSystemService(Context.KEYGUARD_SERVICE);
    }
    private static boolean isOn(String p) {
        String s = p == null ? "" : p.trim().toLowerCase(Locale.US);
        return s.equals("on") || s.equals("true") || s.equals("1")
                || s.equals("enable") || s.equals("yes");
    }
    private static int clampPct(int v) { return Math.max(0, Math.min(100, v)); }
    private static long parseLong(String s, long fb) {
        try { return Long.parseLong(s.trim()); }
        catch (Exception e) {
            try { return (long) Double.parseDouble(s.trim()); }
            catch (Exception e2) { return fb; }
        }
    }
    private static String trunc(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) + "..." : s;
    }
    private static String shellQuote(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }
    private static String start(Context ctx, Intent i, String ok) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        ctx.startActivity(i);
        return ok;
    }
    private static String needWriteSettings(Context ctx) {
        Intent i = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:" + ctx.getPackageName()))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { ctx.startActivity(i); } catch (Exception ignored) {}
        return "Needs 'Modify system settings' permission (opened settings)";
    }
    private static String needAccessibility() {
        return "Needs MDAuto Accessibility service (enable in Settings tab)";
    }
    private static String needNotifListener() {
        return "Needs Notification access (enable in Settings tab)";
    }
    private static boolean canOverlay(Context ctx) {
        return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(ctx);
    }
    private static String needOverlay(Context ctx) {
        Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + ctx.getPackageName()))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { ctx.startActivity(i); } catch (Exception ignored) {}
        return "Needs 'Display over other apps' permission (opened settings)";
    }
    static boolean isInstalled(Context ctx, String pkg) {
        try { ctx.getPackageManager().getPackageInfo(pkg, 0); return true; }
        catch (Exception e) { return false; }
    }
    static boolean isDark(Context ctx) {
        int mode = ctx.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return mode == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }
    static double batteryTemp(Context ctx) {
        Intent i = ctx.registerReceiver(null,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (i == null) return -1;
        return i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) / 10.0;
    }
    static boolean hasTransportPublic(Context ctx, int transport) {
        return hasTransport(ctx, transport);
    }
    private static boolean hasTransport(Context ctx, int transport) {
        ConnectivityManager cm = (ConnectivityManager)
                ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        for (Network n : cm.getAllNetworks()) {
            NetworkCapabilities caps = cm.getNetworkCapabilities(n);
            if (caps != null && caps.hasTransport(transport)) return true;
        }
        return false;
    }
    static String connectivityState(Context ctx) {
        ConnectivityManager cm = (ConnectivityManager)
                ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return "offline";
        Network active = cm.getActiveNetwork();
        if (active == null) return "offline";
        NetworkCapabilities caps = cm.getNetworkCapabilities(active);
        if (caps == null) return "offline";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return "vpn";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "wifi";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR))
            return "mobile";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
            return "ethernet";
        return "online";
    }
    private static boolean btConnected(Context ctx, String nameContains) {
        BluetoothManager bm = (BluetoothManager)
                ctx.getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter adapter = bm == null ? null : bm.getAdapter();
        if (adapter == null || !adapter.isEnabled()) return false;
        try {
            boolean anyProfile = false;
            for (int prof : new int[]{BluetoothProfile.HEADSET,
                    BluetoothProfile.A2DP, BluetoothProfile.HEALTH}) {
                if (adapter.getProfileConnectionState(prof)
                        == BluetoothProfile.STATE_CONNECTED) anyProfile = true;
            }
            if (!anyProfile) return false;
            if (nameContains == null || nameContains.isEmpty()) return true;
            for (BluetoothDevice d : adapter.getBondedDevices()) {
                String name = "";
                try { name = d.getName() == null ? "" : d.getName(); }
                catch (SecurityException ignored) {}
                if (name.toLowerCase(Locale.US).contains(
                        nameContains.toLowerCase(Locale.US))) return true;
            }
        } catch (Exception ignored) {}
        return false;
    }
    private static boolean headphones(Context ctx) {
        AudioManager am = audio(ctx);
        if (Build.VERSION.SDK_INT >= 23) {
            for (AudioDeviceInfo d : am.getDevices(
                    AudioManager.GET_DEVICES_OUTPUTS)) {
                int t = d.getType();
                if (t == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
                        || t == AudioDeviceInfo.TYPE_WIRED_HEADSET
                        || t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                        || t == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                        || t == AudioDeviceInfo.TYPE_USB_HEADSET) return true;
            }
            return false;
        }
        return am.isWiredHeadsetOn() || am.isBluetoothA2dpOn();
    }
    static String foregroundApp(Context ctx) {
        try {
            UsageStatsManager usm = (UsageStatsManager)
                    ctx.getSystemService(Context.USAGE_STATS_SERVICE);
            long now = System.currentTimeMillis();
            UsageEvents events = usm.queryEvents(now - 60000, now);
            UsageEvents.Event e = new UsageEvents.Event();
            String last = null;
            while (events.hasNextEvent()) {
                events.getNextEvent(e);
                if (e.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND)
                    last = e.getPackageName();
            }
            return last;
        } catch (Exception ex) { return null; }
    }
    private static boolean calendarBusy(Context ctx, String titleContains) {
        long now = System.currentTimeMillis();
        try (Cursor cur = ctx.getContentResolver().query(
                CalendarContract.Events.CONTENT_URI,
                new String[]{CalendarContract.Events.TITLE},
                CalendarContract.Events.DTSTART + " <= ? AND "
                        + CalendarContract.Events.DTEND + " >= ?",
                new String[]{String.valueOf(now), String.valueOf(now)}, null)) {
            while (cur != null && cur.moveToNext()) {
                String title = cur.getString(0);
                if (titleContains == null || titleContains.trim().isEmpty()
                        || (title != null && title.toLowerCase(Locale.US)
                                .contains(titleContains.trim()
                                        .toLowerCase(Locale.US))))
                    return true;
            }
            return false;
        } catch (Exception e) { return false; }
    }
    private static String calendarEvents(Context ctx, long days) {
        long now = System.currentTimeMillis();
        long until = now + days * 86400000L;
        StringBuilder sb = new StringBuilder();
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        try (Cursor cur = ctx.getContentResolver().query(
                CalendarContract.Events.CONTENT_URI,
                new String[]{CalendarContract.Events.TITLE,
                        CalendarContract.Events.DTSTART},
                CalendarContract.Events.DTSTART + " >= ? AND "
                        + CalendarContract.Events.DTSTART + " <= ?",
                new String[]{String.valueOf(now), String.valueOf(until)},
                CalendarContract.Events.DTSTART + " ASC")) {
            while (cur != null && cur.moveToNext()) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(fmt.format(new Date(cur.getLong(1))))
                  .append(' ').append(cur.getString(0));
            }
        } catch (Exception e) {
            return "Calendar read failed (permission?): " + e.getMessage();
        }
        return sb.toString();
    }
    private static String localIps() {
        StringBuilder sb = new StringBuilder();
        try {
            for (NetworkInterface ni : Collections.list(
                    NetworkInterface.getNetworkInterfaces())) {
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address && !a.isLoopbackAddress()) {
                        if (sb.length() > 0) sb.append(',');
                        sb.append(a.getHostAddress());
                    }
                }
            }
        } catch (Exception ignored) {}
        return sb.toString();
    }
    private static long dataUsed(Context ctx, long days, String network) {
        try {
            NetworkStatsManager nsm = (NetworkStatsManager)
                    ctx.getSystemService(Context.NETWORK_STATS_SERVICE);
            long now = System.currentTimeMillis();
            long total = 0;
            int[] types = "wifi".equalsIgnoreCase(network)
                    ? new int[]{ConnectivityManager.TYPE_WIFI}
                    : ("cellular".equalsIgnoreCase(network)
                       || "mobile".equalsIgnoreCase(network))
                    ? new int[]{ConnectivityManager.TYPE_MOBILE}
                    : new int[]{ConnectivityManager.TYPE_WIFI,
                            ConnectivityManager.TYPE_MOBILE};
            for (int type : types) {
                NetworkStats.Bucket bucket = nsm.querySummaryForDevice(
                        type, null, now - days * 86400000L, now);
                total += bucket.getRxBytes() + bucket.getTxBytes();
            }
            return total;
        } catch (Exception e) { return -1; }
    }
    static int sensorType(String name) {
        switch (name.toLowerCase(Locale.US)) {
            case "light": return Sensor.TYPE_LIGHT;
            case "proximity": return Sensor.TYPE_PROXIMITY;
            case "accelerometer": return Sensor.TYPE_ACCELEROMETER;
            case "gyroscope": return Sensor.TYPE_GYROSCOPE;
            case "magnetic": return Sensor.TYPE_MAGNETIC_FIELD;
            case "pressure": return Sensor.TYPE_PRESSURE;
            case "humidity": return Sensor.TYPE_RELATIVE_HUMIDITY;
            case "temperature": return Sensor.TYPE_AMBIENT_TEMPERATURE;
            case "step": return Sensor.TYPE_STEP_COUNTER;
            case "gravity": return Sensor.TYPE_GRAVITY;
            case "rotation": return Sensor.TYPE_ROTATION_VECTOR;
            default:
                try { return Integer.parseInt(name); }
                catch (Exception e) { return -1; }
        }
    }
    static float[] readSensor(Context ctx, int type) throws Exception {
        SensorManager sm = (SensorManager)
                ctx.getSystemService(Context.SENSOR_SERVICE);
        Sensor sensor = sm == null ? null : sm.getDefaultSensor(type);
        if (sensor == null) return null;
        final float[][] holder = {null};
        CountDownLatch latch = new CountDownLatch(1);
        SensorEventListener listener = new SensorEventListener() {
            @Override public void onSensorChanged(SensorEvent e) {
                holder[0] = e.values.clone();
                latch.countDown();
            }
            @Override public void onAccuracyChanged(Sensor s, int a) {}
        };
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL);
        latch.await(3, TimeUnit.SECONDS);
        sm.unregisterListener(listener);
        return holder[0];
    }
    private static double soundLevel(Context ctx, int captureMs) {
        int rate = 44100;
        int bufSize = AudioRecord.getMinBufferSize(rate,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (bufSize <= 0) return -1;
        AudioRecord rec = null;
        try {
            rec = new AudioRecord(MediaRecorder.AudioSource.MIC, rate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, bufSize);
            if (rec.getState() != AudioRecord.STATE_INITIALIZED) return -1;
            short[] buf = new short[bufSize / 2];
            rec.startRecording();
            Thread.sleep(Math.max(20, Math.min(10000, captureMs)));
            int n = rec.read(buf, 0, buf.length);
            rec.stop();
            if (n <= 0) return -1;
            double sum = 0;
            for (int i = 0; i < n; i++) sum += (double) buf[i] * buf[i];
            double rms = Math.sqrt(sum / n);
            return 20 * Math.log10(Math.max(rms, 1) / 32768.0) + 90;
        } catch (Exception e) {
            return -1;
        } finally {
            if (rec != null) rec.release();
        }
    }
    private static Location freshLocation(Context ctx, int timeoutSec) throws Exception {
        LocationManager lm = (LocationManager)
                ctx.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) return null;
        Location best = null;
        for (String provider : lm.getProviders(true)) {
            try {
                Location l = lm.getLastKnownLocation(provider);
                if (l != null && (best == null || l.getTime() > best.getTime()))
                    best = l;
            } catch (SecurityException ignored) {}
        }
        if (best != null && System.currentTimeMillis() - best.getTime() < 120000)
            return best;
        final Location[] holder = {best};
        CountDownLatch latch = new CountDownLatch(1);
        LocationListener listener = new LocationListener() {
            @Override public void onLocationChanged(Location l) {
                holder[0] = l; latch.countDown();
            }
            @Override public void onStatusChanged(String p, int s, Bundle b) {}
            @Override public void onProviderEnabled(String p) {}
            @Override public void onProviderDisabled(String p) {}
        };
        MAIN.post(() -> {
            try {
                String provider = lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
                        ? LocationManager.GPS_PROVIDER
                        : LocationManager.NETWORK_PROVIDER;
                lm.requestLocationUpdates(provider, 0, 0, listener);
            } catch (Exception ignored) { latch.countDown(); }
        });
        latch.await(Math.max(1, Math.min(120, timeoutSec)), TimeUnit.SECONDS);
        MAIN.post(() -> {
            try { lm.removeUpdates(listener); } catch (Exception ignored) {}
        });
        return holder[0];
    }
    private static String crypto(String passphrase, String text, boolean encrypt)
            throws Exception {
        byte[] key = MessageDigest.getInstance("SHA-256")
                .digest(passphrase.getBytes(StandardCharsets.UTF_8));
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        if (encrypt) {
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"));
            byte[] iv = cipher.getIV();
            byte[] ct = cipher.doFinal(text.getBytes(StandardCharsets.UTF_8));
            byte[] all = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, all, 0, iv.length);
            System.arraycopy(ct, 0, all, iv.length, ct.length);
            return android.util.Base64.encodeToString(all,
                    android.util.Base64.NO_WRAP);
        }
        byte[] all = android.util.Base64.decode(text, android.util.Base64.NO_WRAP);
        byte[] iv = new byte[12];
        System.arraycopy(all, 0, iv, 0, 12);
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"),
                new GCMParameterSpec(128, iv));
        return new String(cipher.doFinal(all, 12, all.length - 12),
                StandardCharsets.UTF_8);
    }
    private static void mqttPublish(String host, int port, String topic,
                                    String payload) throws Exception {
        Socket sock = new Socket(host, port);
        sock.setSoTimeout(10000);
        DataOutputStream out = new DataOutputStream(sock.getOutputStream());
        java.io.ByteArrayOutputStream vh = new java.io.ByteArrayOutputStream();
        writeUtf(vh, "MQTT");
        vh.write(4); vh.write(2); vh.write(0); vh.write(60);
        writeUtf(vh, "mdauto-" + System.currentTimeMillis() % 100000);
        out.write(0x10); writeVarInt(out, vh.size()); out.write(vh.toByteArray());
        out.flush();
        byte[] connack = new byte[4];
        int read = sock.getInputStream().read(connack);
        if (read < 4 || connack[3] != 0) {
            sock.close();
            throw new Exception("MQTT connect refused");
        }
        java.io.ByteArrayOutputStream pub = new java.io.ByteArrayOutputStream();
        writeUtf(pub, topic);
        pub.write(payload.getBytes(StandardCharsets.UTF_8));
        out.write(0x30); writeVarInt(out, pub.size()); out.write(pub.toByteArray());
        out.write(0xE0); out.write(0x00);
        out.flush();
        sock.close();
    }
    private static void writeUtf(java.io.ByteArrayOutputStream out, String s)
            throws Exception {
        byte[] b = s.getBytes(StandardCharsets.UTF_8);
        out.write((b.length >> 8) & 0xFF); out.write(b.length & 0xFF);
        out.write(b);
    }
    private static void writeVarInt(DataOutputStream out, int v) throws Exception {
        do {
            int digit = v % 128; v /= 128;
            if (v > 0) digit |= 0x80;
            out.write(digit);
        } while (v > 0);
    }
    private static String[] runSu(String command) throws Exception {
        Process proc = Runtime.getRuntime().exec(new String[]{"su", "-c", command});
        StringBuilder sb = new StringBuilder();
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(proc.getInputStream()));
        String line;
        while ((line = reader.readLine()) != null) sb.append(line).append('\n');
        int exit = proc.waitFor();
        return new String[]{String.valueOf(exit), sb.toString().trim()};
    }
    private static int keyCode(String name) {
        String n = name.trim().toLowerCase(Locale.US);
        switch (n) {
            case "back": case "home": case "recents": case "notifications":
            case "quicksettings": case "split": case "screenshot": case "lock":
                return -2;
            case "volume_up": return android.view.KeyEvent.KEYCODE_VOLUME_UP;
            case "volume_down": return android.view.KeyEvent.KEYCODE_VOLUME_DOWN;
            case "power": return android.view.KeyEvent.KEYCODE_POWER;
            case "enter": return android.view.KeyEvent.KEYCODE_ENTER;
            case "tab": return android.view.KeyEvent.KEYCODE_TAB;
            case "space": return android.view.KeyEvent.KEYCODE_SPACE;
            case "delete": return android.view.KeyEvent.KEYCODE_DEL;
            case "media_play": return android.view.KeyEvent.KEYCODE_MEDIA_PLAY;
            case "media_pause": return android.view.KeyEvent.KEYCODE_MEDIA_PAUSE;
            case "media_next": return android.view.KeyEvent.KEYCODE_MEDIA_NEXT;
            case "media_prev": return android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS;
            default:
                try { return Integer.parseInt(n); }
                catch (Exception e) { return -1; }
        }
    }
    private static void showFloating(final Context ctx, final String text, final String macroName) {
        MAIN.post(() -> {
            hideFloating();
            floatingWm = (WindowManager)
                    ctx.getSystemService(Context.WINDOW_SERVICE);
            TextView tv = new TextView(ctx);
            tv.setText(text);
            tv.setTextColor(Color.WHITE);
            tv.setTextSize(16f);
            tv.setPadding(Ui.dp(ctx, 16), Ui.dp(ctx, 8),
                Ui.dp(ctx, 16), Ui.dp(ctx, 8));
            tv.setBackgroundColor(0xCC222222);
            int type = Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT, type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            lp.y = 160;
            tv.setOnClickListener(v -> {
                V6.onFloatingTextClicked(ctx, text);
                if (macroName != null && !macroName.trim().isEmpty()) {
                    Macro target = Store.byNameOrId(ctx, macroName.trim());
                    if (target != null) Engine.execute(ctx, target);
                }
                hideFloating();
            });
            floatingView = tv;
            try {
                floatingWm.addView(tv, lp);
                V6.onFloatingTextShownHidden(ctx, true, text);
            } catch (Exception ignored) {}
        });
    }
    private static void showDim(final Context ctx, final int pct) {
        MAIN.post(() -> {
            hideDim();
            WindowManager wm = (WindowManager)
                    ctx.getSystemService(Context.WINDOW_SERVICE);
            android.view.View view = new android.view.View(ctx);
            int alpha = Math.max(0, Math.min(255, pct * 255 / 100));
            view.setBackgroundColor((alpha << 24) | 0x000000);
            int type = Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT, type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            dimView = view;
            floatingWm = wm;
            try { wm.addView(view, lp); } catch (Exception ignored) {}
        });
    }
    private static void hideDim() {
        MAIN.post(() -> {
            if (dimView != null && floatingWm != null) {
                try { floatingWm.removeView(dimView); }
                catch (Exception ignored) {}
                dimView = null;
            }
        });
    }
    private static void hideFloating() {
        MAIN.post(() -> {
            if (floatingView != null && floatingWm != null) {
                String text = String.valueOf(floatingView.getText());
                Context ctx = floatingView.getContext();
                try { floatingWm.removeView(floatingView); }
                catch (Exception ignored) {}
                floatingView = null;
                V6.onFloatingTextShownHidden(ctx, false, text);
            }
        });
    }
    // v6 accessors/hooks
    static boolean floatingShowing() { return floatingView != null; }
    private static int parseColor(String s, int fallback) {
        try {
            return s == null || s.trim().isEmpty() ? fallback
                    : Color.parseColor(s.trim());
        } catch (Exception e) { return fallback; }
    }
    static String floatingText() {
        return floatingView == null ? ""
                : String.valueOf(floatingView.getText());
    }

    /** v13 floating_text extras: size/colour/bg/position/font/alpha/
     *  duration. Empty/zero values keep the classic look. */
    static void showFloatingEx(final Context ctx, final String text,
            final String macroName, final int sizeSp,
            final String color, final String bgColor,
            final String position, final String font,
            final int alphaPct, final int durationSec) {
        MAIN.post(() -> {
            hideFloating();
            floatingWm = (WindowManager)
                    ctx.getSystemService(Context.WINDOW_SERVICE);
            TextView tv = new TextView(ctx);
            tv.setText(text);
            tv.setTextColor(parseColor(color, Color.WHITE));
            tv.setTextSize(sizeSp > 0 ? sizeSp : 16f);
            if ("serif".equals(font))
                tv.setTypeface(android.graphics.Typeface.SERIF);
            else if ("mono".equals(font))
                tv.setTypeface(android.graphics.Typeface.MONOSPACE);
            else if ("sans".equals(font))
                tv.setTypeface(android.graphics.Typeface.SANS_SERIF);
            tv.setPadding(Ui.dp(ctx, 16), Ui.dp(ctx, 8),
                    Ui.dp(ctx, 16), Ui.dp(ctx, 8));
            int bg = parseColor(bgColor, 0xCC222222);
            if (alphaPct > 0 && alphaPct < 100)
                bg = (bg & 0x00FFFFFF)
                        | ((alphaPct * 255 / 100) << 24);
            tv.setBackgroundColor(bg);
            int type = Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
            final WindowManager.LayoutParams lp =
                    new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT, type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT);
            String pos = position == null ? "" : position;
            if ("center".equals(pos))
                lp.gravity = Gravity.CENTER;
            else if ("bottom".equals(pos))
                lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            else if ("left".equals(pos))
                lp.gravity = Gravity.CENTER_VERTICAL | Gravity.LEFT;
            else if ("right".equals(pos))
                lp.gravity = Gravity.CENTER_VERTICAL | Gravity.RIGHT;
            else lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            lp.y = "bottom".equals(pos) ? -Ui.dp(ctx, 64)
                    : "top".equals(pos) || pos.isEmpty()
                            ? Ui.dp(ctx, 56) : 0;
            tv.setOnClickListener(v -> {
                V6.onFloatingTextClicked(ctx, text);
                if (macroName != null && !macroName.trim().isEmpty()) {
                    Macro target = Store.byNameOrId(ctx, macroName.trim());
                    if (target != null) Engine.execute(ctx, target);
                }
                hideFloating();
            });
            floatingView = tv;
            try {
                floatingWm.addView(tv, lp);
                V6.onFloatingTextShownHidden(ctx, true, text);
                if (durationSec > 0)
                    MAIN.postDelayed(V4::hideFloating,
                            durationSec * 1000L);
            } catch (Exception ignored) {}
        });
    }
    static void hideFloatingOverlay() { hideFloating(); }
    static long stopwatchElapsedMs() {
        return stopwatchAccum + (stopwatchStart > 0
                ? SystemClock.elapsedRealtime() - stopwatchStart : 0);
    }
    static boolean stopwatchRunning() { return stopwatchStart > 0; }
}
