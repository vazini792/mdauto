package com.mdauto;

import android.accounts.Account;
import android.accounts.AccountManager;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.location.Location;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.PersistableBundle;
import android.os.Process;
import android.os.SystemClock;
import android.system.Os;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * MDAuto v39 clone-engine additions (original MDAuto code).
 *
 * Written after re-scanning the reference virtual-space design
 * (DO-ALIGNMENT-AUDIT-V38.md: 1 partial + 16 remaining deviations).
 * Only architecture/patterns were studied; no proprietary code,
 * native library, text or asset of the reference app is used.
 * Everything below is fail-open: a failure logs into the clone log
 * and leaves the v37/v38 working path (Telegram) untouched. Clone
 * identity (package/version/hash/signature/authorities) is never
 * changed; clones still run inside MDAuto, never as separate APKs.
 *
 * Contents:
 *  - virtual server process (:x) with Messenger IPC + ProxyCP-style
 *    content provider + persisted server state (activity stack,
 *    slot table, alarm table);
 *  - daemon foreground service in :x keeping clone messaging
 *    reachable, boot/package-replaced revival, persisted alarm
 *    re-arming;
 *  - PendingIntent / alarm / JobScheduler virtualization: clone
 *    alarms and jobs are re-pointed at host stub components that
 *    revive the slot process and deliver into the clone;
 *  - virtual Chooser / RequestPermission / AccountChooser
 *    activities and a GMS sign-in bridge activity;
 *  - per-clone virtual accounts, virtual location and virtual
 *    permission-denial state;
 *  - native path redirection: symlink farm + environment +
 *    optional own PLT/GOT redirect library (opt-in per clone,
 *    default off so the proven Telegram path is unchanged);
 *  - SQLite registry (dual-write with the JSON registry, which
 *    stays as backup) and dex pre-warm ("oat" helper).
 */
final class CloneV39 {
    private CloneV39() {}

    static final String EXTRA_KIND = "v39_kind";
    static final String EXTRA_ORIG_URI = "v39_orig_uri";
    static final String EXTRA_LABEL = "v39_label";
    static final Object NO_RESULT = new Object();

    // ==================================================================
    // Small helpers
    // ==================================================================

    static boolean fa(Context ctx) {
        try { return "fa".equals(SettingsExtras.language(ctx)); }
        catch (Throwable ignored) { return false; }
    }

    static String t(Context ctx, String en, String faText) {
        return fa(ctx) ? faText : en;
    }

    static File virtualRoot(Context ctx) {
        return VirtualClone.virtualRoot(ctx);
    }

    static String readText(File f) {
        try {
            return new String(java.nio.file.Files.readAllBytes(
                    f.toPath()), "UTF-8");
        } catch (Exception e) { return null; }
    }

    static void writeText(File f, String s) {
        try {
            File parent = f.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            File tmp = new File(parent, f.getName() + ".tmp");
            java.io.FileOutputStream out =
                    new java.io.FileOutputStream(tmp);
            out.write(s.getBytes("UTF-8"));
            out.flush();
            try { out.getFD().sync(); } catch (Throwable ignored) {}
            out.close();
            if (!tmp.renameTo(f)) {
                java.io.FileOutputStream out2 =
                        new java.io.FileOutputStream(f);
                out2.write(s.getBytes("UTF-8"));
                out2.close();
                tmp.delete();
            }
        } catch (Throwable ignored) {}
    }

    static JSONObject registryOf(Context ctx, String cloneId) {
        try { return VirtualClone.findRegistry(ctx, cloneId); }
        catch (Throwable ignored) { return null; }
    }

    // ==================================================================
    // SQLite registry (dual-write; JSON stays authoritative backup)
    // ==================================================================

    private static SQLiteOpenHelper registryDb;

    private static synchronized SQLiteDatabase registryDb(
            Context ctx) {
        try {
            if (registryDb == null) {
                File dir = virtualRoot(ctx);
                if (!dir.exists()) dir.mkdirs();
                final String path = new File(dir,
                        "registry.db").getAbsolutePath();
                registryDb = new SQLiteOpenHelper(
                        ctx.getApplicationContext(), path, null, 1) {
                    @Override public void onCreate(
                            SQLiteDatabase db) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS "
                                + "clones(clone_id TEXT PRIMARY KEY,"
                                + "orig TEXT,label TEXT,slot INTEGER,"
                                + "version_code INTEGER,json TEXT,"
                                + "updated INTEGER)");
                        db.execSQL("CREATE TABLE IF NOT EXISTS "
                                + "alarms(id TEXT PRIMARY KEY,"
                                + "clone_id TEXT,trigger_at INTEGER,"
                                + "interval_ms INTEGER,json TEXT)");
                        db.execSQL("CREATE TABLE IF NOT EXISTS "
                                + "vaccounts(clone_id TEXT,name TEXT,"
                                + "type TEXT,PRIMARY KEY(clone_id,"
                                + "name,type))");
                    }
                    @Override public void onUpgrade(
                            SQLiteDatabase db, int o, int n) {}
                };
            }
            return registryDb.getWritableDatabase();
        } catch (Throwable ignored) { return null; }
    }

    /** Called from VirtualClone.saveRegistry (fail-open). */
    static void registrySaved(Context ctx, JSONArray reg) {
        try {
            SQLiteDatabase db = registryDb(ctx);
            if (db == null) return;
            db.beginTransaction();
            try {
                db.delete("clones", null, null);
                for (int i = 0; i < reg.length(); i++) {
                    JSONObject r = reg.optJSONObject(i);
                    if (r == null) continue;
                    ContentValues v = new ContentValues();
                    v.put("clone_id", r.optString("clone"));
                    v.put("orig", r.optString("orig"));
                    v.put("label", r.optString("label"));
                    v.put("slot", r.optInt("slot", -1));
                    v.put("version_code", r.optInt("versionCode", 0));
                    v.put("json", r.toString());
                    v.put("updated", System.currentTimeMillis());
                    db.insertWithOnConflict("clones", null, v,
                            SQLiteDatabase.CONFLICT_REPLACE);
                }
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
        } catch (Throwable ignored) {}
    }

    /** If registry.json is lost/empty, rebuild it from SQLite. */
    static JSONArray registryFromDb(Context ctx) {
        JSONArray out = new JSONArray();
        try {
            SQLiteDatabase db = registryDb(ctx);
            if (db == null) return out;
            Cursor c = db.query("clones", new String[]{"json"},
                    null, null, null, null, "slot ASC");
            try {
                while (c.moveToNext()) {
                    String json = c.getString(0);
                    if (json != null && !json.isEmpty())
                        out.put(new JSONObject(json));
                }
            } finally { c.close(); }
        } catch (Throwable ignored) {}
        return out;
    }

    // ==================================================================
    // Virtual server (:x) + daemon + ProxyCP
    // ==================================================================

    static final int MSG_PING = 1;
    static final int MSG_ACTIVITY = 2;
    static final int MSG_CLONE_LOADED = 3;
    static final int MSG_ALARM = 4;
    static final int MSG_SLOT_TABLE = 5;

    private static File serverStateFile(Context ctx) {
        return new File(virtualRoot(ctx), "server-state.json");
    }

    static synchronized JSONObject serverState(Context ctx) {
        String s = readText(serverStateFile(ctx));
        if (s != null) {
            try { return new JSONObject(s); }
            catch (Exception ignored) {}
        }
        return new JSONObject();
    }

    static synchronized void serverStatePut(Context ctx,
            String key, Object value) {
        try {
            JSONObject state = serverState(ctx);
            state.put(key, value);
            state.put("updated", System.currentTimeMillis());
            writeText(serverStateFile(ctx), state.toString());
        } catch (Throwable ignored) {}
    }

    /** Report a clone event to the :x server (best effort). */
    static void reportToServer(Context ctx, int what,
            String cloneId, String detail) {
        try {
            Intent i = new Intent(ctx, ServerService.class);
            i.putExtra("what", what);
            i.putExtra(VirtualClone.EXTRA_CLONE_ID, cloneId);
            i.putExtra("detail", detail);
            ctx.startService(i);
        } catch (Throwable ignored) {}
    }

    public static class ServerService extends Service {
        private Messenger messenger;

        @Override public void onCreate() {
            super.onCreate();
            messenger = new Messenger(new Handler(
                    Looper.getMainLooper()) {
                @Override public void handleMessage(Message msg) {
                    handle(msg.what,
                            msg.getData() == null ? null
                                    : msg.getData().getString(
                                            VirtualClone
                                                    .EXTRA_CLONE_ID),
                            msg.getData() == null ? null
                                    : msg.getData()
                                            .getString("detail"));
                }
            });
            serverStatePut(this, "serverPid", Process.myPid());
            serverStatePut(this, "serverStarted",
                    System.currentTimeMillis());
        }

        private void handle(int what, String cloneId,
                String detail) {
            try {
                JSONObject state = serverState(this);
                JSONArray events = state.optJSONArray("events");
                if (events == null) events = new JSONArray();
                JSONObject ev = new JSONObject();
                ev.put("what", what);
                ev.put("clone", cloneId == null ? "" : cloneId);
                ev.put("detail", detail == null ? "" : detail);
                ev.put("at", System.currentTimeMillis());
                events.put(ev);
                while (events.length() > 200) events.remove(0);
                state.put("events", events);
                if (what == MSG_ACTIVITY && cloneId != null) {
                    JSONObject stack = state.optJSONObject("stack");
                    if (stack == null) stack = new JSONObject();
                    stack.put(cloneId,
                            detail == null ? "" : detail);
                    state.put("stack", stack);
                }
                if (what == MSG_CLONE_LOADED && cloneId != null) {
                    JSONObject slots = state.optJSONObject("slots");
                    if (slots == null) slots = new JSONObject();
                    slots.put(cloneId,
                            detail == null ? "" : detail);
                    state.put("slots", slots);
                }
                state.put("updated", System.currentTimeMillis());
                writeText(serverStateFile(this), state.toString());
            } catch (Throwable ignored) {}
        }

        @Override public int onStartCommand(Intent intent,
                int flags, int startId) {
            if (intent != null)
                handle(intent.getIntExtra("what", MSG_PING),
                        intent.getStringExtra(
                                VirtualClone.EXTRA_CLONE_ID),
                        intent.getStringExtra("detail"));
            return START_STICKY;
        }

        @Override public IBinder onBind(Intent intent) {
            return messenger == null ? null
                    : messenger.getBinder();
        }
    }

    /** ProxyCP-style provider in :x: registry/slot queries over
     *  ContentProvider.call, so any process can ask the server. */
    public static class ProxyProvider extends ContentProvider {
        @Override public boolean onCreate() { return true; }

        @Override public Bundle call(String method, String arg,
                Bundle extras) {
            Bundle out = new Bundle();
            try {
                Context ctx = getContext();
                if ("registry".equals(method)) {
                    out.putString("registry",
                            VirtualClone.loadRegistry(ctx)
                                    .toString());
                } else if ("slots".equals(method)) {
                    out.putInt("slots", VirtualClone.SLOTS);
                    JSONArray reg = VirtualClone.loadRegistry(ctx);
                    out.putInt("clones", reg.length());
                } else if ("state".equals(method)) {
                    out.putString("state",
                            serverState(ctx).toString());
                } else if ("ping".equals(method)) {
                    out.putInt("pid", Process.myPid());
                }
            } catch (Throwable error) {
                out.putString("error", String.valueOf(error));
            }
            return out;
        }

        @Override public Cursor query(Uri uri, String[] p,
                String s, String[] a, String o) { return null; }
        @Override public String getType(Uri uri) { return null; }
        @Override public Uri insert(Uri uri, ContentValues v) {
            return null;
        }
        @Override public int delete(Uri uri, String s,
                String[] a) { return 0; }
        @Override public int update(Uri uri, ContentValues v,
                String s, String[] a) { return 0; }
    }

    /** Daemon foreground service in :x: keeps the virtual server
     *  (and therefore alarm/job revival and clone messaging
     *  reachability) alive while any clone exists. Honest limit:
     *  Android may still kill it under memory/battery pressure and
     *  FGS start from background is restricted on newer versions;
     *  alarms/jobs themselves are held by the system and revive
     *  the slot through the stub components below. */
    public static class DaemonService extends Service {
        @Override public void onCreate() {
            super.onCreate();
            try {
                NotificationManager nm = (NotificationManager)
                        getSystemService(NOTIFICATION_SERVICE);
                if (Build.VERSION.SDK_INT >= 26 && nm != null
                        && nm.getNotificationChannel("vclone_daemon")
                                == null) {
                    NotificationChannel ch = new NotificationChannel(
                            "vclone_daemon",
                            t(this, "Clone background service",
                                    "سرویس پس‌زمینهٔ کلون‌ها"),
                            NotificationManager.IMPORTANCE_MIN);
                    ch.setShowBadge(false);
                    nm.createNotificationChannel(ch);
                }
                Intent open = AppClone.intent(this);
                PendingIntent pi = PendingIntent.getActivity(this, 0,
                        open, PendingIntent.FLAG_UPDATE_CURRENT
                                | PendingIntent.FLAG_IMMUTABLE);
                Notification.Builder b = Build.VERSION.SDK_INT >= 26
                        ? new Notification.Builder(this,
                                "vclone_daemon")
                        : new Notification.Builder(this);
                Notification n = b
                        .setSmallIcon(android.R.drawable
                                .stat_notify_sync)
                        .setContentTitle(t(this,
                                "MDAuto clones",
                                "کلون‌های MDAuto"))
                        .setContentText(t(this,
                                "Receiving messages for clones",
                                "دریافت پیام برای کلون‌ها"))
                        .setContentIntent(pi)
                        .setOngoing(true)
                        .build();
                if (Build.VERSION.SDK_INT >= 29) {
                    try {
                        startForeground(0xDA39, n,
                                android.content.pm.ServiceInfo
                                        .FOREGROUND_SERVICE_TYPE_DATA_SYNC);
                    } catch (Throwable typeError) {
                        startForeground(0xDA39, n);
                    }
                } else {
                    startForeground(0xDA39, n);
                }
            } catch (Throwable ignored) {}
            // Re-arm persisted alarms that the system dropped
            // (reboot / force-stop of the host).
            new Thread(() -> rearmPersistedAlarms(
                    getApplicationContext()),
                    "vclone-rearm").start();
        }

        @Override public int onStartCommand(Intent intent,
                int flags, int startId) {
            return START_STICKY;
        }

        @Override public IBinder onBind(Intent intent) {
            return null;
        }
    }

    static void ensureDaemon(Context ctx) {
        try {
            if (VirtualClone.loadRegistry(ctx).length() == 0)
                return;
            Intent i = new Intent(ctx, DaemonService.class);
            if (Build.VERSION.SDK_INT >= 26)
                ctx.startForegroundService(i);
            else
                ctx.startService(i);
            ctx.startService(new Intent(ctx, ServerService.class));
        } catch (Throwable ignored) {
            // Background FGS restrictions: alarms/jobs still revive
            // slots through stub components; daemon retries on next
            // clone launch / boot.
        }
    }

    public static class BootReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context ctx,
                Intent intent) {
            ensureDaemon(ctx);
            final Context app = ctx.getApplicationContext();
            new Thread(() -> rearmPersistedAlarms(app),
                    "vclone-boot-rearm").start();
        }
    }

    // ==================================================================
    // PendingIntent / alarm / job virtualization
    // ==================================================================

    /** Extract the Intent inside a PendingIntent (hidden field /
     *  method, tolerant). Null when unavailable: caller fails open. */
    static Intent pendingIntentIntent(PendingIntent pi) {
        if (pi == null) return null;
        try {
            Method m = pi.getClass().getMethod("getIntent");
            Object v = m.invoke(pi);
            if (v instanceof Intent) return (Intent) v;
        } catch (Throwable ignored) {}
        for (String field : new String[]{"mIntent", "intent"}) {
            try {
                Field f = pi.getClass().getDeclaredField(field);
                f.setAccessible(true);
                Object v = f.get(pi);
                if (v instanceof Intent) return (Intent) v;
            } catch (Throwable ignored) {}
        }
        return null;
    }

    static boolean targetsClone(VirtualClone.Engine e,
            Intent intent) {
        if (intent == null) return false;
        ComponentName comp = intent.getComponent();
        if (comp != null)
            return e.origPkg.equals(comp.getPackageName())
                    || e.activities.containsKey(comp.getClassName())
                    || e.services.containsKey(comp.getClassName())
                    || e.receivers.containsKey(comp.getClassName());
        return e.origPkg.equals(intent.getPackage());
    }

    static String cloneTargetClass(VirtualClone.Engine e,
            Intent intent) {
        ComponentName comp = intent == null ? null
                : intent.getComponent();
        return comp == null ? "" : comp.getClassName();
    }

    /** Wrap a clone PendingIntent intent into a host stub intent
     *  that revives the slot and delivers the original. kind:
     *  broadcast / service / activity. */
    static Intent stubPendingIntent(VirtualClone.Engine e,
            Intent orig, String kind) {
        Intent stub = new Intent();
        Class<?> stubClass = "service".equals(kind)
                ? StubPendingService.class
                : "activity".equals(kind)
                        ? StubPendingActivity.class
                        : StubPendingReceiver.class;
        stub.setComponent(new ComponentName("com.mdauto",
                stubClass.getName()));
        stub.putExtra(VirtualClone.EXTRA_CLONE_ID, e.cloneId);
        stub.putExtra(VirtualClone.EXTRA_TARGET,
                cloneTargetClass(e, orig));
        stub.putExtra(EXTRA_KIND, kind);
        try {
            stub.putExtra(EXTRA_ORIG_URI,
                    orig.toUri(Intent.URI_INTENT_SCHEME));
        } catch (Throwable ignored) {}
        stub.putExtra(VirtualClone.EXTRA_ORIG_INTENT,
                new Intent(orig));
        // Unique data so distinct clone PendingIntents do not
        // collapse into one host PendingIntent.
        stub.setData(Uri.parse("mdauto-vclone://pending/"
                + VirtualClone.sanitize(e.cloneId) + "/"
                + Math.abs((kind + cloneTargetClass(e, orig)
                        + String.valueOf(orig.getAction())
                        + String.valueOf(orig.getData()))
                        .hashCode())));
        return stub;
    }

    static Intent origFromStub(Context ctx, Intent stub) {
        Intent orig = null;
        try {
            stub.setExtrasClassLoader(
                    CloneV39.class.getClassLoader());
            orig = stub.getParcelableExtra(
                    VirtualClone.EXTRA_ORIG_INTENT);
        } catch (Throwable ignored) {}
        if (orig == null) {
            String uri = stub.getStringExtra(EXTRA_ORIG_URI);
            if (uri != null) {
                try {
                    orig = Intent.parseUri(uri,
                            Intent.URI_INTENT_SCHEME);
                } catch (Throwable ignored) {}
            }
        }
        return orig;
    }

    /** Deliver a revived pending intent into the clone slot. */
    static void deliverPending(Context ctx, Intent stub) {
        String cloneId = stub.getStringExtra(
                VirtualClone.EXTRA_CLONE_ID);
        String kind = stub.getStringExtra(EXTRA_KIND);
        String target = stub.getStringExtra(
                VirtualClone.EXTRA_TARGET);
        Intent orig = origFromStub(ctx, stub);
        if (cloneId == null) return;
        JSONObject reg = registryOf(ctx, cloneId);
        if (reg == null) return;
        int slot = reg.optInt("slot", 0);
        CloneLogs.log(ctx, cloneId, CloneLogs.LIFECYCLE,
                "PendingIntent revival (" + kind + " -> " + target
                        + ") reviving slot :p" + slot);
        reportToServer(ctx, MSG_ALARM, cloneId,
                kind + " " + target);
        try {
            if ("activity".equals(kind)) {
                Intent launch = new Intent();
                launch.setComponent(new ComponentName("com.mdauto",
                        VirtualClone.stubActivityClass(slot, 0)));
                launch.putExtra(VirtualClone.EXTRA_CLONE_ID,
                        cloneId);
                launch.putExtra(VirtualClone.EXTRA_TARGET, target);
                if (orig != null)
                    launch.putExtra(
                            VirtualClone.EXTRA_ORIG_INTENT, orig);
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(launch);
            } else if ("service".equals(kind)) {
                Intent svc = new Intent();
                svc.setComponent(new ComponentName("com.mdauto",
                        VirtualClone.stubServiceClass(slot, 0)));
                svc.putExtra(VirtualClone.EXTRA_CLONE_ID, cloneId);
                svc.putExtra(VirtualClone.EXTRA_TARGET, target);
                if (orig != null)
                    svc.putExtra(VirtualClone.EXTRA_ORIG_INTENT,
                            orig);
                ctx.startService(svc);
            } else {
                // Broadcast: StubRecvN in the slot process loads
                // the clone (ensureLoaded) and delivers to the
                // clone receiver class.
                Intent recv = new Intent();
                recv.setComponent(new ComponentName("com.mdauto",
                        "com.mdauto.VirtualClone$StubRecv" + slot));
                recv.putExtra(VirtualClone.EXTRA_CLONE_ID, cloneId);
                recv.putExtra(VirtualClone.EXTRA_TARGET, target);
                if (orig != null)
                    recv.putExtra(VirtualClone.EXTRA_ORIG_INTENT,
                            orig);
                ctx.sendBroadcast(recv);
            }
        } catch (Throwable error) {
            CloneLogs.log(ctx, cloneId, CloneLogs.CRASH,
                    "PendingIntent revival failed: " + error);
        }
    }

    public static class StubPendingReceiver
            extends BroadcastReceiver {
        @Override public void onReceive(Context ctx,
                Intent intent) {
            deliverPending(ctx, intent);
        }
    }

    public static class StubPendingService extends Service {
        @Override public int onStartCommand(Intent intent,
                int flags, int startId) {
            if (intent != null) deliverPending(this, intent);
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        @Override public IBinder onBind(Intent intent) {
            return null;
        }
    }

    public static class StubPendingActivity extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            if (getIntent() != null)
                deliverPending(this, getIntent());
            finish();
        }
    }

    /** JobService stub (host component): the system persists and
     *  fires this job even when the slot process is dead; we revive
     *  the slot and hand the job to the clone's JobService. */
    public static class StubJobService extends JobService {
        @Override public boolean onStartJob(
                final JobParameters params) {
            try {
                PersistableBundle extras = params.getExtras();
                final String cloneId = extras == null ? null
                        : extras.getString("v39_clone");
                final String target = extras == null ? null
                        : extras.getString("v39_target");
                if (cloneId == null || target == null) return false;
                JSONObject reg = registryOf(this, cloneId);
                if (reg == null) return false;
                int slot = reg.optInt("slot", 0);
                CloneLogs.log(this, cloneId, CloneLogs.LIFECYCLE,
                        "Job revival: job " + params.getJobId()
                                + " -> " + target
                                + " reviving slot :p" + slot);
                Intent svc = new Intent();
                svc.setComponent(new ComponentName("com.mdauto",
                        VirtualClone.stubServiceClass(slot, 0)));
                svc.putExtra(VirtualClone.EXTRA_CLONE_ID, cloneId);
                svc.putExtra(VirtualClone.EXTRA_TARGET, target);
                Intent orig = new Intent();
                orig.setComponent(new ComponentName(
                        reg.optString("orig"), target));
                orig.putExtra("v39_job_id", params.getJobId());
                svc.putExtra(VirtualClone.EXTRA_ORIG_INTENT, orig);
                startService(svc);
                // The clone JobService runs inside the slot; the
                // host job finishes once delivery is queued.
                jobFinished(params, false);
                return true;
            } catch (Throwable error) {
                return false;
            }
        }

        @Override public boolean onStopJob(JobParameters params) {
            return true;
        }
    }

    // ---- persisted alarms (reboot survival) ----

    private static File alarmsFile(Context ctx) {
        return new File(virtualRoot(ctx), "alarms.json");
    }

    static synchronized void persistAlarm(Context ctx,
            String cloneId, String kind, String target,
            String origUri, long triggerAtMs, long intervalMs) {
        try {
            String s = readText(alarmsFile(ctx));
            JSONArray arr = s == null ? new JSONArray()
                    : new JSONArray(s);
            String id = cloneId + "|" + kind + "|" + target + "|"
                    + triggerAtMs;
            JSONArray kept = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject a = arr.optJSONObject(i);
                if (a != null && !id.equals(a.optString("id")))
                    kept.put(a);
            }
            JSONObject a = new JSONObject();
            a.put("id", id);
            a.put("clone", cloneId);
            a.put("kind", kind);
            a.put("target", target);
            a.put("origUri", origUri == null ? "" : origUri);
            a.put("triggerAt", triggerAtMs);
            a.put("interval", intervalMs);
            kept.put(a);
            while (kept.length() > 200) kept.remove(0);
            writeText(alarmsFile(ctx), kept.toString());
            SQLiteDatabase db = registryDb(ctx);
            if (db != null) {
                ContentValues v = new ContentValues();
                v.put("id", id);
                v.put("clone_id", cloneId);
                v.put("trigger_at", triggerAtMs);
                v.put("interval_ms", intervalMs);
                v.put("json", a.toString());
                db.insertWithOnConflict("alarms", null, v,
                        SQLiteDatabase.CONFLICT_REPLACE);
            }
        } catch (Throwable ignored) {}
    }

    static void rearmPersistedAlarms(Context ctx) {
        try {
            String s = readText(alarmsFile(ctx));
            if (s == null) return;
            JSONArray arr = new JSONArray(s);
            AlarmManager am = (AlarmManager) ctx.getSystemService(
                    Context.ALARM_SERVICE);
            if (am == null) return;
            long now = System.currentTimeMillis();
            int rearmed = 0;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject a = arr.optJSONObject(i);
                if (a == null) continue;
                long trigger = a.optLong("triggerAt", 0);
                long interval = a.optLong("interval", 0);
                if (trigger <= 0) continue;
                if (trigger < now) {
                    if (interval <= 0) continue;
                    while (trigger < now) trigger += interval;
                }
                String cloneId = a.optString("clone");
                JSONObject reg = registryOf(ctx, cloneId);
                if (reg == null) continue;
                Intent stub = new Intent();
                stub.setComponent(new ComponentName("com.mdauto",
                        StubPendingReceiver.class.getName()));
                stub.putExtra(VirtualClone.EXTRA_CLONE_ID, cloneId);
                stub.putExtra(VirtualClone.EXTRA_TARGET,
                        a.optString("target"));
                stub.putExtra(EXTRA_KIND,
                        a.optString("kind", "broadcast"));
                stub.putExtra(EXTRA_ORIG_URI,
                        a.optString("origUri"));
                stub.setData(Uri.parse(
                        "mdauto-vclone://alarm/"
                                + Math.abs(a.optString("id")
                                        .hashCode())));
                PendingIntent pi = PendingIntent.getBroadcast(ctx,
                        Math.abs(a.optString("id").hashCode()),
                        stub, PendingIntent.FLAG_UPDATE_CURRENT
                                | PendingIntent.FLAG_IMMUTABLE);
                try {
                    if (interval > 0)
                        am.setRepeating(
                                AlarmManager.RTC_WAKEUP, trigger,
                                interval, pi);
                    else if (Build.VERSION.SDK_INT >= 23)
                        am.setExactAndAllowWhileIdle(
                                AlarmManager.RTC_WAKEUP, trigger,
                                pi);
                    else
                        am.setExact(AlarmManager.RTC_WAKEUP,
                                trigger, pi);
                    rearmed++;
                } catch (Throwable ignored) {
                    try {
                        am.set(AlarmManager.RTC_WAKEUP, trigger, pi);
                        rearmed++;
                    } catch (Throwable ignored2) {}
                }
            }
            if (rearmed > 0)
                serverStatePut(ctx, "alarmsRearmed", rearmed);
        } catch (Throwable ignored) {}
    }

    // ==================================================================
    // System-service interception (called from CloneIdentity)
    // ==================================================================

    /**
     * Result interception for account/location virtual models.
     * Returns NO_RESULT to delegate normally (the common case:
     * no virtual accounts / no virtual location configured, so the
     * proven path is unchanged).
     */
    static Object serviceCallResult(VirtualClone.Engine e,
            String serviceName, Method method, Object[] args) {
        try {
            String name = method.getName();
            if ("account".equals(serviceName)
                    && name.startsWith("getAccounts")
                    && method.getReturnType() == Account[].class) {
                String type = null;
                if (args != null) for (Object a : args)
                    if (a instanceof String) { type = (String) a; break; }
                List<Account> virtual = virtualAccounts(
                        e.hostCtx, e.cloneId, type);
                if (!virtual.isEmpty()) {
                    CloneLogs.logBound(CloneLogs.GENERAL,
                            "Virtual accounts returned for type "
                                    + type + ": " + virtual.size());
                    return virtual.toArray(new Account[0]);
                }
                return NO_RESULT;
            }
            if ("location".equals(serviceName)
                    && (name.startsWith("getLastLocation")
                            || name.startsWith("getCurrentLocation"))
                    && Location.class.isAssignableFrom(
                            method.getReturnType())) {
                Location virtual = virtualLocation(e);
                if (virtual != null) {
                    CloneLogs.logBound(CloneLogs.GENERAL,
                            "Virtual location returned: "
                                    + virtual.getLatitude() + ","
                                    + virtual.getLongitude());
                    return virtual;
                }
                return NO_RESULT;
            }
        } catch (Throwable ignored) {}
        return NO_RESULT;
    }

    /**
     * Argument interception: clone alarms/jobs are re-pointed at
     * host stub components so they fire (and revive the slot) even
     * when the slot process is dead. Returns replacement args, or
     * null to keep the original args. Fail-open throughout.
     */
    static Object[] interceptServiceArgs(VirtualClone.Engine e,
            String serviceName, Method method, Object[] args) {
        try {
            if (args == null) return null;
            String name = method.getName();
            if ("alarm".equals(serviceName)
                    && (name.startsWith("set")
                            || name.contains("Alarm"))) {
                for (int i = 0; i < args.length; i++) {
                    if (!(args[i] instanceof PendingIntent))
                        continue;
                    PendingIntent pi = (PendingIntent) args[i];
                    Intent orig = pendingIntentIntent(pi);
                    if (orig == null || !targetsClone(e, orig))
                        return null;
                    String kind = orig.getComponent() != null
                            && e.services.containsKey(orig
                                    .getComponent().getClassName())
                            ? "service"
                            : orig.getComponent() != null
                                    && e.activities.containsKey(orig
                                            .getComponent()
                                            .getClassName())
                                    ? "activity" : "broadcast";
                    Intent stub = stubPendingIntent(e, orig, kind);
                    PendingIntent replacement = "service".equals(kind)
                            ? PendingIntent.getService(e.hostCtx,
                                    Math.abs(stub.getData()
                                            .toString().hashCode()),
                                    stub,
                                    PendingIntent.FLAG_UPDATE_CURRENT
                                            | PendingIntent
                                                    .FLAG_IMMUTABLE)
                            : "activity".equals(kind)
                            ? PendingIntent.getActivity(e.hostCtx,
                                    Math.abs(stub.getData()
                                            .toString().hashCode()),
                                    stub,
                                    PendingIntent.FLAG_UPDATE_CURRENT
                                            | PendingIntent
                                                    .FLAG_IMMUTABLE)
                            : PendingIntent.getBroadcast(e.hostCtx,
                                    Math.abs(stub.getData()
                                            .toString().hashCode()),
                                    stub,
                                    PendingIntent.FLAG_UPDATE_CURRENT
                                            | PendingIntent
                                                    .FLAG_IMMUTABLE);
                    Object[] out = args.clone();
                    out[i] = replacement;
                    // Persist for reboot re-arming. IAlarmManager
                    // set* args: (pkg, type, trigger, window,
                    // interval, flags, operation, ...) variants;
                    // take the largest plausible epoch long as
                    // trigger and a following long as interval.
                    long trigger = 0, interval = 0;
                    for (Object a : args) {
                        if (a instanceof Long) {
                            long v = (Long) a;
                            if (v > 1000000000000L && trigger == 0)
                                trigger = v;
                            else if (trigger != 0 && v > 0
                                    && v < 1000000000000L
                                    && interval == 0)
                                interval = v;
                        }
                    }
                    if (trigger > 0)
                        persistAlarm(e.hostCtx, e.cloneId, kind,
                                cloneTargetClass(e, orig),
                                stub.getStringExtra(EXTRA_ORIG_URI),
                                trigger, interval);
                    CloneLogs.logBound(CloneLogs.LIFECYCLE,
                            "Alarm virtualized: " + name + " -> "
                                    + kind + " "
                                    + cloneTargetClass(e, orig)
                                    + " (fires via host stub, "
                                    + "revives slot; persisted for "
                                    + "reboot)");
                    reportToServer(e.hostCtx, MSG_ALARM, e.cloneId,
                            "alarm " + cloneTargetClass(e, orig));
                    return out;
                }
                return null;
            }
            if ("jobscheduler".equals(serviceName)
                    && "schedule".equals(name)) {
                for (int i = 0; i < args.length; i++) {
                    if (!(args[i] instanceof JobInfo)) continue;
                    JobInfo job = (JobInfo) args[i];
                    ComponentName svc = job.getService();
                    if (svc == null
                            || !e.services.containsKey(
                                    svc.getClassName()))
                        return null;
                    PersistableBundle extras = job.getExtras()
                            == null ? new PersistableBundle()
                            : new PersistableBundle(job.getExtras());
                    extras.putString("v39_clone", e.cloneId);
                    extras.putString("v39_target",
                            svc.getClassName());
                    JobInfo.Builder b = new JobInfo.Builder(
                            job.getId(),
                            new ComponentName("com.mdauto",
                                    StubJobService.class.getName()));
                    b.setExtras(extras);
                    try {
                        if (job.isPeriodic())
                            b.setPeriodic(job.getIntervalMillis(),
                                    job.getFlexMillis());
                        if (job.getMinLatencyMillis() > 0)
                            b.setMinimumLatency(
                                    job.getMinLatencyMillis());
                        if (job.getMaxExecutionDelayMillis() > 0)
                            b.setOverrideDeadline(
                                    job.getMaxExecutionDelayMillis());
                        b.setPersisted(job.isPersisted());
                        b.setRequiresCharging(
                                job.isRequireCharging());
                        b.setRequiresDeviceIdle(
                                job.isRequireDeviceIdle());
                        if (Build.VERSION.SDK_INT >= 26) {
                            b.setRequiresBatteryNotLow(
                                    job.isRequireBatteryNotLow());
                            b.setRequiresStorageNotLow(
                                    job.isRequireStorageNotLow());
                        }
                        if (job.getRequiredNetwork() != null
                                && Build.VERSION.SDK_INT >= 28)
                            b.setRequiredNetwork(
                                    job.getRequiredNetwork());
                        else if (job.getNetworkType()
                                != JobInfo.NETWORK_TYPE_NONE)
                            b.setRequiredNetworkType(
                                    job.getNetworkType());
                        b.setBackoffCriteria(
                                job.getInitialBackoffMillis(),
                                job.getBackoffPolicy());
                        if (Build.VERSION.SDK_INT >= 31
                                && job.isExpedited())
                            b.setExpedited(true);
                    } catch (Throwable ignored) {}
                    Object[] out = args.clone();
                    out[i] = b.build();
                    CloneLogs.logBound(CloneLogs.LIFECYCLE,
                            "Job virtualized: id " + job.getId()
                                    + " -> " + svc.getClassName()
                                    + " (system holds host stub job;"
                                    + " fires and revives slot)");
                    return out;
                }
                return null;
            }
            if ("account".equals(serviceName)
                    && name.startsWith("addAccountExplicitly")) {
                // (Account, password, extras, ...) variants.
                for (Object a : args) {
                    if (a instanceof Account) {
                        Account account = (Account) a;
                        addVirtualAccount(e.hostCtx, e.cloneId,
                                account.name, account.type);
                        CloneLogs.logBound(CloneLogs.GENERAL,
                                "Virtual account stored for clone: "
                                        + account.type);
                        break;
                    }
                }
                return null; // still delegate to the system
            }
        } catch (Throwable error) {
            try {
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "v39 service interception failed open: "
                                + error);
            } catch (Throwable ignored) {}
        }
        return null;
    }

    // ==================================================================
    // Virtual accounts / location / permission state
    // ==================================================================

    static List<Account> virtualAccounts(Context ctx,
            String cloneId, String type) {
        List<Account> out = new ArrayList<Account>();
        try {
            SQLiteDatabase db = registryDb(ctx);
            if (db == null) return out;
            Cursor c = type == null
                    ? db.query("vaccounts",
                            new String[]{"name", "type"},
                            "clone_id=?", new String[]{cloneId},
                            null, null, null)
                    : db.query("vaccounts",
                            new String[]{"name", "type"},
                            "clone_id=? AND type=?",
                            new String[]{cloneId, type},
                            null, null, null);
            try {
                while (c.moveToNext())
                    out.add(new Account(c.getString(0),
                            c.getString(1)));
            } finally { c.close(); }
        } catch (Throwable ignored) {}
        return out;
    }

    static void addVirtualAccount(Context ctx, String cloneId,
            String name, String type) {
        try {
            SQLiteDatabase db = registryDb(ctx);
            if (db == null || name == null || type == null) return;
            ContentValues v = new ContentValues();
            v.put("clone_id", cloneId);
            v.put("name", name);
            v.put("type", type);
            db.insertWithOnConflict("vaccounts", null, v,
                    SQLiteDatabase.CONFLICT_REPLACE);
        } catch (Throwable ignored) {}
    }

    /** Per-clone virtual location from the registry entry
     *  (vlocLat/vlocLon), or null = real location (default). */
    static Location virtualLocation(VirtualClone.Engine e) {
        try {
            JSONObject reg = registryOf(e.hostCtx, e.cloneId);
            if (reg == null || !reg.has("vlocLat")) return null;
            Location loc = new Location("gps");
            loc.setLatitude(reg.optDouble("vlocLat", 0));
            loc.setLongitude(reg.optDouble("vlocLon", 0));
            loc.setAccuracy(10f);
            loc.setTime(System.currentTimeMillis());
            loc.setElapsedRealtimeNanos(
                    SystemClock.elapsedRealtimeNanos());
            return loc;
        } catch (Throwable ignored) { return null; }
    }

    // v42: no per-clone virtual permission denial. The reference
    // has no per-clone grant state; grants and denials are the
    // host's system state, shared by all clones. Any vpermDenied
    // registry data from v41 is left untouched but never applied.

    // ==================================================================
    // Virtual Chooser / Permission / AccountChooser / GMS bridge
    // ==================================================================

    /**
     * Intercept special activity starts from clone code. Returns a
     * replacement intent, or null to keep the normal redirection.
     * Only intents that clearly belong to the clone / system
     * chooser flows are touched; everything else is unchanged.
     */
    static Intent redirectSpecial(VirtualClone.Engine e,
            Intent intent) {
        try {
            if (intent == null) return null;
            String action = intent.getAction();
            ComponentName comp = intent.getComponent();
            String compClass = comp == null ? ""
                    : comp.getClassName();
            String compPkg = comp == null ? ""
                    : comp.getPackageName();

            // Runtime-permission request from inside the clone:
            // reference behaviour is a natural passthrough. The
            // framework intent resolves to the system permission
            // controller (external), the real system dialog grants
            // or denies MDAuto, and the result returns to the clone
            // activity with its own request code. No virtual
            // Allow/Deny dialog, no per-clone denial recording.
            if ("android.content.pm.action.REQUEST_PERMISSIONS"
                    .equals(action)
                    || compClass.endsWith(
                            "RequestPermissionsActivity")) {
                String[] names = intent.getStringArrayExtra(
                        "android.content.pm.extra"
                                + ".REQUEST_PERMISSIONS_NAMES");
                CloneLogs.logBound(CloneLogs.PERMISSION,
                        "Clone requested permissions "
                                + java.util.Arrays.toString(names)
                                + "; forwarded to the system dialog "
                                + "for MDAuto (result returns to the "
                                + "clone)");
                return intent;
            }

            // Special access: a clone opening system settings for
            // its own package (overlay, install, all-files,
            // notifications, ...) is rewritten to the host package,
            // exactly as the reference rewrites package: intents.
            // The grant is made to MDAuto in the system screen and
            // the clone then uses it.
            if (action != null && action.startsWith("android.settings.")) {
                boolean changed = false;
                Intent out = new Intent(intent);
                android.net.Uri data = intent.getData();
                if (data != null && "package".equals(data.getScheme())
                        && !"com.mdauto".equals(
                                data.getSchemeSpecificPart())) {
                    out.setData(android.net.Uri.parse(
                            "package:com.mdauto"));
                    changed = true;
                }
                String appPkg = intent.getStringExtra(
                        "android.provider.extra.APP_PACKAGE");
                if (appPkg != null && !"com.mdauto".equals(appPkg)) {
                    out.putExtra("android.provider.extra.APP_PACKAGE",
                            "com.mdauto");
                    changed = true;
                }
                if (e.origPkg.equals(intent.getPackage())) {
                    out.setPackage(null);
                    changed = true;
                }
                if (changed) {
                    CloneLogs.logBound(CloneLogs.PERMISSION,
                            "Clone settings intent " + action
                                    + " rewritten to host package "
                                    + "com.mdauto (special access is "
                                    + "granted to MDAuto)");
                    return out;
                }
                return intent;
            }

            // Account chooser.
            if (compClass.contains("AccountChooser")
                    || compClass.contains("ChooseAccount")
                    || (action != null
                            && action.contains("CHOOSE_ACCOUNT"))) {
                Intent out = new Intent();
                out.setComponent(new ComponentName("com.mdauto",
                        AccountChooserActivity.class.getName()));
                out.putExtra(VirtualClone.EXTRA_CLONE_ID, e.cloneId);
                out.putExtra(EXTRA_LABEL, e.label);
                out.putExtra(VirtualClone.EXTRA_ORIG_INTENT,
                        new Intent(intent));
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "Account chooser virtualized for clone "
                                + e.label);
                return out;
            }

            // Google Sign-In / GMS hub: bridge through the host so
            // the result returns to the clone reliably. GMS still
            // sees the host uid/package (honest limit: Play
            // services identity cannot be the clone's without the
            // clone being a real installed app).
            if ("com.google.android.gms".equals(compPkg)
                    && (compClass.contains("SignIn")
                            || compClass.contains("auth")
                            || compClass.contains("Auth"))) {
                Intent out = new Intent();
                out.setComponent(new ComponentName("com.mdauto",
                        GmsBridgeActivity.class.getName()));
                out.putExtra(VirtualClone.EXTRA_CLONE_ID, e.cloneId);
                out.putExtra(EXTRA_LABEL, e.label);
                out.putExtra(VirtualClone.EXTRA_ORIG_INTENT,
                        new Intent(intent));
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "GMS sign-in bridged via host for clone "
                                + e.label + " (" + compClass + ")");
                return out;
            }

            // Chooser: only when the inner intent targets the
            // clone package or the original app is one of the
            // handlers, so ordinary share sheets keep the proven
            // system path.
            if (Intent.ACTION_CHOOSER.equals(action)) {
                Intent inner = intent.getParcelableExtra(
                        Intent.EXTRA_INTENT);
                if (inner == null) return null;
                boolean cloneInvolved =
                        e.origPkg.equals(inner.getPackage())
                        || (inner.getComponent() != null
                                && e.origPkg.equals(inner
                                        .getComponent()
                                        .getPackageName()));
                if (!cloneInvolved) {
                    try {
                        List<ResolveInfo> handlers = e.hostCtx
                                .getPackageManager()
                                .queryIntentActivities(inner,
                                        PackageManager.MATCH_ALL);
                        for (ResolveInfo ri : handlers) {
                            if (ri.activityInfo != null
                                    && e.origPkg.equals(
                                            ri.activityInfo
                                                    .packageName)) {
                                cloneInvolved = true;
                                break;
                            }
                        }
                    } catch (Throwable ignored) {}
                }
                if (!cloneInvolved) return null;
                Intent out = new Intent();
                out.setComponent(new ComponentName("com.mdauto",
                        ChooserActivity.class.getName()));
                out.putExtra(VirtualClone.EXTRA_CLONE_ID, e.cloneId);
                out.putExtra(EXTRA_LABEL, e.label);
                out.putExtra(VirtualClone.EXTRA_ORIG_INTENT,
                        new Intent(intent));
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "Chooser virtualized for clone " + e.label
                                + " (inner "
                                + VirtualClone.describeIntent(inner)
                                + ")");
                return out;
            }
        } catch (Throwable error) {
            try {
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "v39 special-intent check failed open: "
                                + error);
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static LinearLayout dialogBox(Activity activity,
            String title) {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(activity, 20);
        box.setPadding(pad, pad, pad, pad);
        TextView titleView = new TextView(activity);
        titleView.setText(title);
        titleView.setTextSize(18);
        box.addView(titleView);
        return box;
    }

    /** Virtual chooser: lists real handlers, replacing the
     *  original app's entry with the clone (labelled as the
     *  clone), and relays the result. */
    public static class ChooserActivity extends Activity {
        private Intent inner;
        private String cloneId;
        private final List<ResolveInfo> handlers =
                new ArrayList<ResolveInfo>();
        private final List<Boolean> isCloneEntry =
                new ArrayList<Boolean>();

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            cloneId = getIntent().getStringExtra(
                    VirtualClone.EXTRA_CLONE_ID);
            String label = getIntent().getStringExtra(EXTRA_LABEL);
            Intent chooser = getIntent().getParcelableExtra(
                    VirtualClone.EXTRA_ORIG_INTENT);
            inner = chooser == null ? null
                    : chooser.getParcelableExtra(Intent.EXTRA_INTENT);
            if (inner == null) { finish(); return; }
            JSONObject reg = registryOf(this, cloneId);
            String origPkg = reg == null ? ""
                    : reg.optString("orig");
            List<String> labels = new ArrayList<String>();
            try {
                List<ResolveInfo> found = getPackageManager()
                        .queryIntentActivities(inner,
                                PackageManager.MATCH_ALL);
                for (ResolveInfo ri : found) {
                    if (ri.activityInfo == null) continue;
                    boolean cloneEntry = origPkg.equals(
                            ri.activityInfo.packageName);
                    handlers.add(ri);
                    isCloneEntry.add(cloneEntry);
                    String name = String.valueOf(
                            ri.loadLabel(getPackageManager()));
                    labels.add(cloneEntry
                            ? name + " (" + t(this, "clone",
                                    "کلون") + ": " + label + ")"
                            : name);
                }
            } catch (Throwable ignored) {}
            if (handlers.isEmpty()) {
                // Nothing to choose: fall back to the system
                // chooser exactly as before v39.
                try { startActivity(chooser); }
                catch (Throwable ignored) {}
                finish();
                return;
            }
            LinearLayout box = dialogBox(this,
                    t(this, "Open with", "باز کردن با"));
            ListView list = new ListView(this);
            list.setAdapter(new ArrayAdapter<String>(this,
                    android.R.layout.simple_list_item_1, labels));
            list.setOnItemClickListener((parent, view, pos, id) ->
                    pick(pos));
            box.addView(list, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
            setContentView(box);
        }

        private void pick(int pos) {
            ResolveInfo ri = handlers.get(pos);
            boolean cloneEntry = isCloneEntry.get(pos);
            try {
                if (cloneEntry) {
                    JSONObject reg = registryOf(this, cloneId);
                    int slot = reg == null ? 0
                            : reg.optInt("slot", 0);
                    Intent stub = new Intent();
                    stub.setComponent(new ComponentName("com.mdauto",
                            VirtualClone.stubActivityClass(slot, 0)));
                    stub.putExtra(VirtualClone.EXTRA_CLONE_ID,
                            cloneId);
                    stub.putExtra(VirtualClone.EXTRA_TARGET,
                            ri.activityInfo.name);
                    Intent orig = new Intent(inner);
                    orig.setComponent(new ComponentName(
                            ri.activityInfo.packageName,
                            ri.activityInfo.name));
                    stub.putExtra(VirtualClone.EXTRA_ORIG_INTENT,
                            orig);
                    stub.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(stub);
                    setResult(RESULT_OK);
                } else {
                    Intent target = new Intent(inner);
                    target.setComponent(new ComponentName(
                            ri.activityInfo.packageName,
                            ri.activityInfo.name));
                    startActivityForResult(target, 0xC39);
                    return; // relay result in onActivityResult
                }
            } catch (Throwable error) {
                Toast.makeText(this, String.valueOf(
                        error.getMessage()), Toast.LENGTH_LONG)
                        .show();
            }
            finish();
        }

        @Override protected void onActivityResult(int request,
                int result, Intent data) {
            setResult(result, data);
            finish();
        }
    }

    /** Virtual account chooser: clone's virtual accounts first,
     *  then device accounts; result in AccountManager extras. */
    public static class AccountChooserActivity extends Activity {
        private String cloneId;
        private final List<Account> accounts =
                new ArrayList<Account>();

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            cloneId = getIntent().getStringExtra(
                    VirtualClone.EXTRA_CLONE_ID);
            String label = getIntent().getStringExtra(EXTRA_LABEL);
            accounts.addAll(virtualAccounts(this, cloneId, null));
            try {
                Account[] device = AccountManager.get(this)
                        .getAccounts();
                for (Account a : device) {
                    boolean dup = false;
                    for (Account v : accounts)
                        if (v.name.equals(a.name)
                                && v.type.equals(a.type)) dup = true;
                    if (!dup) accounts.add(a);
                }
            } catch (Throwable ignored) {}
            LinearLayout box = dialogBox(this,
                    t(this, "Choose account for ", "انتخاب حساب برای ")
                            + label);
            if (accounts.isEmpty()) {
                TextView empty = new TextView(this);
                empty.setText(t(this,
                        "No accounts on this device.",
                        "حسابی روی این دستگاه نیست."));
                box.addView(empty);
                Button close = new Button(this);
                close.setText(t(this, "Close", "بستن"));
                close.setOnClickListener(v -> {
                    setResult(RESULT_CANCELED);
                    finish();
                });
                box.addView(close);
                setContentView(box);
                return;
            }
            List<String> labels = new ArrayList<String>();
            for (Account a : accounts)
                labels.add(a.name + "\n" + a.type);
            ListView list = new ListView(this);
            list.setAdapter(new ArrayAdapter<String>(this,
                    android.R.layout.simple_list_item_1, labels));
            list.setOnItemClickListener((parent, view, pos, id) -> {
                Account a = accounts.get(pos);
                Intent result = new Intent();
                result.putExtra(AccountManager.KEY_ACCOUNT_NAME,
                        a.name);
                result.putExtra(AccountManager.KEY_ACCOUNT_TYPE,
                        a.type);
                CloneLogs.log(this, cloneId, CloneLogs.GENERAL,
                        "Account chosen in virtual chooser: "
                                + a.type);
                setResult(RESULT_OK, result);
                finish();
            });
            box.addView(list, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
            setContentView(box);
        }
    }

    /** GMS sign-in bridge: launches the real GMS activity from the
     *  host and relays its result unchanged to the clone. */
    public static class GmsBridgeActivity extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            Intent orig = getIntent().getParcelableExtra(
                    VirtualClone.EXTRA_ORIG_INTENT);
            if (orig == null) { finish(); return; }
            try {
                startActivityForResult(new Intent(orig), 0x639);
            } catch (Throwable error) {
                String cloneId = getIntent().getStringExtra(
                        VirtualClone.EXTRA_CLONE_ID);
                if (cloneId != null)
                    CloneLogs.log(this, cloneId, CloneLogs.GENERAL,
                            "GMS bridge launch failed: " + error);
                setResult(RESULT_CANCELED);
                finish();
            }
        }

        @Override protected void onActivityResult(int request,
                int result, Intent data) {
            setResult(result, data);
            finish();
        }
    }

    // ==================================================================
    // Native path redirection
    // ==================================================================

    private static boolean nativeLibLoaded;
    private static int nativePatchedTotal;

    private static native int nativeRedirectRescan();

    private static native int nativePreloadPatch(String path);

    private static native int nativeProbeGetInitFlags(
            Class<?> guestClass);

    private static native int nativeProbeMethod(
            Class<?> guestClass, String name, String sig);

    static String probeMethod(Class<?> guestClass, String name,
            String sig) {
        if (!nativeLibLoaded) return "native-not-loaded";
        try {
            int result = nativeProbeMethod(guestClass, name, sig);
            return result == 1 ? "mid-ok"
                    : result == 0 ? "mid-null" : "bad-args";
        } catch (Throwable error) {
            return "probe-failed:" + error;
        }
    }

    static String probeGetInitFlags(Class<?> guestClass) {
        if (!nativeLibLoaded) return "native-not-loaded";
        try {
            int result = nativeProbeGetInitFlags(guestClass);
            return result == 1 ? "mid-ok"
                    : result == 0 ? "mid-null" : "bad-args";
        } catch (Throwable error) {
            return "probe-failed:" + error;
        }
    }

    /**
     * Guest libraries are loaded by ART/System.loadLibrary, not
     * through a guest library's PLT dlopen entry, so the native
     * dlopen hook alone never rescans after the initial install
     * (every 2026-12-17 log showed GOT slots patched: 0). The
     * engine therefore rescans explicitly after Application
     * attach/onCreate and after activity instantiation, when
     * guest libraries are actually mapped.
     */
    /**
     * dlopen every extracted guest library and GOT-patch it
     * BEFORE any guest Java code runs. ART/System.loadLibrary
     * loads a library and immediately calls JNI_OnLoad, so a
     * post-load rescan is too late for libraries whose
     * JNI_OnLoad itself reads /proc/self/cmdline|maps or opens
     * the guest APK (code 99 log: libtmessages.49 JNI_OnLoad
     * ran with GOT total=0, read the unfiltered slot maps and
     * produced a garbage FindClass name; patching only happened
     * after Application.onCreate). A plain native dlopen runs
     * only the library constructors, not JNI_OnLoad; we patch
     * the GOT slots right after, and when the guest later calls
     * System.loadLibrary ART calls JNI_OnLoad with the
     * redirectors already in place, so the guest sees the
     * presented process/APK identity exactly as in a real
     * install. Fail-open per library, two passes so a library
     * whose dependency loads later still gets patched.
     */
    static void preloadPatchGuestLibs(VirtualClone.Engine e) {
        if (!nativeLibLoaded) return;
        try {
            File libDir = new File(e.dir,
                    "lib/" + e.nativeAbi);
            File[] libs = libDir.listFiles();
            if (libs == null || libs.length == 0) return;
            java.util.List<File> sorted =
                    new java.util.ArrayList<File>();
            for (File lib : libs)
                if (lib.isFile()
                        && lib.getName().endsWith(".so"))
                    sorted.add(lib);
            java.util.Collections.sort(sorted,
                    new java.util.Comparator<File>() {
                        @Override public int compare(File a,
                                File b) {
                            int ra = preloadRank(a.getName());
                            int rb = preloadRank(b.getName());
                            if (ra != rb) return ra - rb;
                            long d = a.length() - b.length();
                            return d < 0 ? -1 : d > 0 ? 1
                                    : a.getName().compareTo(
                                            b.getName());
                        }
                    });
            java.util.Set<String> done =
                    new java.util.HashSet<String>();
            StringBuilder failures = new StringBuilder();
            for (int pass = 0; pass < 2; pass++) {
                for (File lib : sorted) {
                    if (done.contains(lib.getName()))
                        continue;
                    CloneLogs.logBoundSync(CloneLogs.GENERAL,
                            "Guest native preload+patch pass "
                                    + (pass + 1) + " dlopen "
                                    + lib.getName() + " ("
                                    + lib.length() + " bytes)");
                    try {
                        int total = nativePreloadPatch(
                                lib.getAbsolutePath());
                        if (total >= 0) {
                            done.add(lib.getName());
                            nativePatchedTotal = total;
                        } else if (pass == 1
                                && failures.length() < 600) {
                            failures.append(lib.getName())
                                    .append(": dlopen failed; ");
                        }
                    } catch (Throwable error) {
                        if (pass == 1
                                && failures.length() < 600)
                            failures.append(lib.getName())
                                    .append(": ").append(error)
                                    .append("; ");
                    }
                }
            }
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    "Guest native preload+patch before guest"
                            + " Application: " + done.size()
                            + "/" + sorted.size()
                            + " libraries dlopened+GOT-patched,"
                            + " GOT slots total="
                            + nativePatchedTotal
                            + (failures.length() == 0 ? ""
                                    : ", failures: " + failures));
        } catch (Throwable error) {
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    "Guest native preload+patch failed open: "
                            + error);
        }
    }

    private static int preloadRank(String name) {
        if (name.startsWith("libc++")) return 0;
        if (name.startsWith("libstlport")) return 1;
        if (name.startsWith("libgnustl")) return 2;
        return 10;
    }

    static void rescanNativeRedirect(VirtualClone.Engine e,
            String where) {
        if (!nativeLibLoaded) return;
        try {
            int total = nativeRedirectRescan();
            int delta = total - nativePatchedTotal;
            nativePatchedTotal = total;
            String tail = "";
            if (delta > 0) {
                // Surface the native slot lines in the general
                // log; they only lived in redirect-native.log
                // and never reached the copied log
                // (2026-12-17 code 83 log).
                String report = readText(new File(e.dir,
                        "redirect-native.log"));
                if (report != null && report.length() > 0) {
                    int from = Math.max(0,
                            report.length() - 4000);
                    tail = "\nNative log tail:\n"
                            + report.substring(from);
                }
            }
            CloneLogs.logBound(CloneLogs.STORAGE,
                    "Native redirect rescan " + where
                            + ": GOT slots patched total=" + total
                            + " delta=" + delta + tail);
        } catch (Throwable error) {
            CloneLogs.logBound(CloneLogs.CRASH,
                    "Native redirect rescan " + where
                            + " failed: " + error);
        }
    }

    /**
     * Presented-path -> physical-path mappings for this clone.
     * Identity presented to the clone stays the original app's;
     * only file access is redirected into the isolated clone dir.
     */
    static List<String[]> pathMappings(VirtualClone.Engine e) {
        List<String[]> map = new ArrayList<String[]>();
        String data = e.dir.getAbsolutePath();
        map.add(new String[]{e.presentedDataDir, data});
        map.add(new String[]{e.presentedDeviceDataDir, data});
        map.add(new String[]{"/data/data/" + e.origPkg, data});
        map.add(new String[]{"/data/user/0/" + e.origPkg, data});
        map.add(new String[]{"/data/user_de/0/" + e.origPkg, data});
        try {
            File ext = e.hostExternalFilesDir;
            if (ext != null) {
                File cloneExt = new File(new File(
                        ext.getParentFile(), "virtual"),
                        VirtualClone.sanitize(e.cloneId));
                String presentedExt = "/storage/emulated/0"
                        + "/Android/data/" + e.origPkg;
                map.add(new String[]{presentedExt,
                        cloneExt.getAbsolutePath()});
                map.add(new String[]{"/sdcard/Android/data/"
                        + e.origPkg, cloneExt.getAbsolutePath()});
            }
        } catch (Throwable ignored) {}
        try {
            // Presented APK paths (installed original base +
            // splits) -> the clone's byte-identical APK copies.
            // Native code that finds its APK through
            // /proc/self/maps or ApplicationInfo.sourceDir and
            // opens it (certificate/string-key derivation in
            // JNI_OnLoad) must reach the guest's own APK bytes,
            // and the filtered maps view must show the
            // installed guest paths, not the slot copies.
            if (e.origInstalledAi != null
                    && !e.apkPaths.isEmpty()) {
                if (e.origInstalledAi.sourceDir != null)
                    map.add(new String[]{
                            e.origInstalledAi.sourceDir,
                            e.apkPaths.get(0)});
                if (e.origInstalledAi.publicSourceDir != null
                        && !e.origInstalledAi.publicSourceDir
                                .equals(e.origInstalledAi
                                        .sourceDir))
                    map.add(new String[]{
                            e.origInstalledAi.publicSourceDir,
                            e.apkPaths.get(0)});
                String[] splits =
                        e.origInstalledAi.splitSourceDirs;
                if (splits != null)
                    for (int i = 0; i < splits.length
                            && i + 1 < e.apkPaths.size(); i++)
                        if (splits[i] != null)
                            map.add(new String[]{splits[i],
                                    e.apkPaths.get(i + 1)});
                String[] pubSplits =
                        e.origInstalledAi.splitPublicSourceDirs;
                if (pubSplits != null)
                    for (int i = 0; i < pubSplits.length
                            && i + 1 < e.apkPaths.size(); i++)
                        if (pubSplits[i] != null)
                            map.add(new String[]{pubSplits[i],
                                    e.apkPaths.get(i + 1)});
            }
        } catch (Throwable ignored) {}
        try {
            String presentedLib = e.spoofedApplicationInfo()
                    .nativeLibraryDir;
            File physicalLib = new File(e.dir,
                    "lib/" + e.nativeAbi);
            if (presentedLib != null
                    && !presentedLib.equals(
                            physicalLib.getAbsolutePath()))
                map.add(new String[]{presentedLib,
                        physicalLib.getAbsolutePath()});
        } catch (Throwable ignored) {}
        return map;
    }

    static String redirectPath(VirtualClone.Engine e, String path) {
        if (path == null) return null;
        for (String[] pair : pathMappings(e)) {
            if (path.equals(pair[0])) return pair[1];
            if (path.startsWith(pair[0] + "/"))
                return pair[1] + path.substring(pair[0].length());
        }
        return path;
    }

    /**
     * Early native-path setup, before any clone code runs:
     * environment (HOME/TMPDIR/XDG), a symlink farm mirroring the
     * presented paths under the clone dir, and — only when the
     * user enabled it for this clone — our own PLT/GOT redirect
     * library patching the clone's native libraries. Default off:
     * the proven v37/v38 Telegram path is byte-for-byte the same
     * behaviour until the user opts in per clone.
     */
    static void installNativePaths(VirtualClone.Engine e) {
        try {
            // Environment for native code using getenv().
            try {
                Os.setenv("HOME", e.sub("files")
                        .getAbsolutePath(), true);
                Os.setenv("TMPDIR", e.sub("cache")
                        .getAbsolutePath(), true);
                Os.setenv("XDG_DATA_HOME", e.sub("files")
                        .getAbsolutePath(), true);
                Os.setenv("XDG_CACHE_HOME", e.sub("cache")
                        .getAbsolutePath(), true);
                Os.setenv("MDAUTO_CLONE_DATA",
                        e.dir.getAbsolutePath(), true);
                Os.setenv("MDAUTO_CLONE_PACKAGE", e.origPkg, true);
            } catch (Throwable ignored) {}

            // Symlink farm: <clone>/vroot/data/user/0/<orig> etc.
            File vroot = new File(e.dir, "vroot");
            int links = 0;
            for (String[] pair : pathMappings(e)) {
                try {
                    File link = new File(vroot,
                            pair[0].startsWith("/")
                                    ? pair[0].substring(1)
                                    : pair[0]);
                    File parent = link.getParentFile();
                    if (parent != null && !parent.exists())
                        parent.mkdirs();
                    if (!link.exists()) {
                        Os.symlink(pair[1],
                                link.getAbsolutePath());
                        links++;
                    }
                } catch (Throwable ignored) {}
            }
            CloneLogs.logBound(CloneLogs.STORAGE,
                    "Native path map: " + pathMappings(e).size()
                            + " presented->isolated mapping(s), "
                            + links + " symlink(s) under vroot, "
                            + "HOME/TMPDIR set to clone dirs");

            JSONObject reg = registryOf(e.hostCtx, e.cloneId);
            boolean optIn = reg != null
                    && reg.optBoolean("nativeRedirect", false);
            if (!optIn) {
                CloneLogs.logBound(CloneLogs.STORAGE,
                        "Native PLT redirect: off for this clone "
                                + "(enable in clone menu; default "
                                + "off keeps the proven path)");
                return;
            }
            File lib = new File(e.hostCtx.getApplicationInfo()
                    .nativeLibraryDir, "libmdauto_redirect.so");
            if (!lib.exists()) {
                CloneLogs.logBound(CloneLogs.CRASH,
                        "Native PLT redirect requested but "
                                + lib + " is missing");
                return;
            }
            List<String[]> map = pathMappings(e);
            File cloneLibDir = new File(e.dir, "lib/" + e.nativeAbi);
            File config = new File(e.dir, "redirect.conf");
            File nativeLog = new File(e.dir, "redirect-native.log");
            StringBuilder cfg = new StringBuilder();
            cfg.append("LIBDIR\t")
                    .append(cloneLibDir.getAbsolutePath())
                    .append("\n");
            cfg.append("PROCNAME\t").append(e.origPkg)
                    .append("\n");
            cfg.append("HOSTPKG\t")
                    .append(e.hostCtx.getPackageName())
                    .append("\n");
            cfg.append("TMPDIR\t")
                    .append(e.dir.getAbsolutePath())
                    .append("\n");
            cfg.append("LOG\t")
                    .append(nativeLog.getAbsolutePath())
                    .append("\n");
            for (String[] pair : map)
                cfg.append("MAP\t").append(pair[0]).append("\t")
                        .append(pair[1]).append("\n");
            writeText(config, cfg.toString());
            try {
                Os.setenv("MDAUTO_REDIRECT_CONFIG",
                        config.getAbsolutePath(), true);
            } catch (Throwable ignored) {}
            if (!nativeLibLoaded) {
                // The library constructor reads the config,
                // patches already-loaded clone libraries and
                // hooks dlopen for libraries loaded later.
                System.load(lib.getAbsolutePath());
                nativeLibLoaded = true;
            }
            String nativeReport = readText(nativeLog);
            CloneLogs.logBoundSync(CloneLogs.STORAGE,
                    "Native PLT redirect installed for clone "
                            + "libraries in " + cloneLibDir
                            + "; probe " + e.presentedDataDir
                            + " -> " + redirectPath(e,
                                    e.presentedDataDir)
                            + (nativeReport == null ? ""
                                    : "\nNative log:\n"
                                            + nativeReport));
        } catch (Throwable error) {
            try {
                CloneLogs.logBound(CloneLogs.CRASH,
                        "Native path setup failed open: " + error);
            } catch (Throwable ignored) {}
        }
    }

    // ==================================================================
    // Dex pre-warm ("oat" helper) + clone-loaded hook
    // ==================================================================

    /** Background dex optimization: load each copied APK's dex
     *  into the clone odex dir ahead of first launch so ART
     *  compiles/verifies it once; records state in the registry.
     *  Honest limit: without a real installed package there is no
     *  system dexopt job for the clone; this is the in-process
     *  equivalent. */
    static void prewarmDex(final Context ctx,
            final String cloneId) {
        new Thread(() -> {
            try {
                JSONObject reg = registryOf(ctx, cloneId);
                if (reg == null) return;
                if (reg.optLong("oatAt", 0) > 0
                        && reg.optInt("oatVersion", 0)
                                == reg.optInt("versionCode", 0))
                    return;
                File dir = VirtualClone.cloneDir(ctx, cloneId);
                File apkDir = new File(dir, "apk");
                File[] apks = apkDir.listFiles((d, name) ->
                        name.endsWith(".apk"));
                if (apks == null) return;
                File odex = new File(dir, "odex");
                if (!odex.exists()) odex.mkdirs();
                int done = 0;
                for (File apk : apks) {
                    try {
                        dalvik.system.DexClassLoader loader =
                                new dalvik.system.DexClassLoader(
                                        apk.getAbsolutePath(),
                                        odex.getAbsolutePath(), null,
                                        CloneV39.class
                                                .getClassLoader());
                        // Force dex load/verify.
                        loader.loadClass("java.lang.Object");
                        done++;
                    } catch (Throwable ignored) {}
                }
                reg.put("oatAt", System.currentTimeMillis());
                reg.put("oatVersion", reg.optInt("versionCode", 0));
                VirtualClone.upsertRegistryPublic(ctx, reg);
                CloneLogs.log(ctx, cloneId, CloneLogs.GENERAL,
                        "Dex pre-warm (oat helper): " + done + "/"
                                + apks.length + " APK dex(es) "
                                + "verified into clone odex");
            } catch (Throwable ignored) {}
        }, "vclone-oat").start();
    }

    /** Called after a clone finishes loading in its slot. */
    static void onCloneLoaded(VirtualClone.Engine e) {
        try {
            ensureDaemon(e.hostCtx);
            reportToServer(e.hostCtx, MSG_CLONE_LOADED, e.cloneId,
                    "slot :p" + e.slot + " " + e.origPkg);
            prewarmDex(e.hostCtx, e.cloneId);
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "v40 engine: server :x + daemon requested, "
                            + VirtualClone.SLOTS + " slots, "
                            + "alarm/job/pending virtualization, "
                            + "chooser/permission/account "
                            + "virtualization active");
        } catch (Throwable ignored) {}
    }

    /** Own AppComponentFactory (API 28+; ignored below): reports
     *  stub-activity instantiation to the virtual server stack,
     *  otherwise plain framework behaviour. */
    public static class ComponentFactory
            extends android.app.AppComponentFactory {
        @Override public Activity instantiateActivity(
                ClassLoader cl, String className, Intent intent)
                throws InstantiationException,
                IllegalAccessException,
                ClassNotFoundException {
            Activity activity = super.instantiateActivity(cl,
                    className, intent);
            try {
                if (className != null
                        && className.contains("VirtualClone$Stub")
                        && intent != null) {
                    String cloneId = intent.getStringExtra(
                            VirtualClone.EXTRA_CLONE_ID);
                    if (cloneId != null)
                        reportActivity(activity, cloneId,
                                "instantiate " + className);
                }
            } catch (Throwable ignored) {}
            return activity;
        }
    }

    /** Activity lifecycle report to the virtual server stack. */
    static void reportActivity(Context ctx, String cloneId,
            String detail) {
        reportToServer(ctx, MSG_ACTIVITY, cloneId, detail);
    }
}
