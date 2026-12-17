package com.mdauto;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.Application;
import android.app.Instrumentation;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentProvider;
import android.content.ContentProviderOperation;
import android.content.ContentProviderResult;
import android.content.ContentValues;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.OperationApplicationException;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.content.pm.ServiceInfo;
import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.content.res.XmlResourceParser;
import android.database.Cursor;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.Process;
import android.os.UserHandle;
import android.util.AttributeSet;
import android.util.Xml;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import dalvik.system.DexClassLoader;

import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlSerializer;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * MDAuto v25 in-app virtualization clone engine (original MDAuto code).
 *
 * Architecture patterned on the virtual-space design inventoried in
 * CLONE-SOURCE-SCAN.md (predeclared stub components, one process slot
 * per clone, isolated data directory, intent redirection), written
 * from scratch: no code, native library, resources or texts from the
 * reference app are used.
 *
 * A clone is NOT installed as a separate system app. "Virtual install"
 * copies the original app's APK(s) into MDAuto's private storage under
 * files/virtual/clones/&lt;cloneId&gt;/ and registers it. At launch the
 * clone runs inside MDAuto in a dedicated slot process (:p0..:p99):
 * its code is loaded with a DexClassLoader, its resources with an
 * AssetManager over the copied APK(s), its Application/Activity/
 * Service/ContentProvider classes are instantiated by MDAuto and
 * hosted through predeclared stub components. An Instrumentation
 * wrapper swaps stub activities for the clone's real activity class
 * and redirects internal activity starts back into the slot; a
 * ContextWrapper redirects files/cache/databases/shared-prefs/
 * external dirs to the clone's isolated data directory and spoofs
 * the package name / ApplicationInfo where feasible.
 *
 * v29 identity layer (CloneIdentity.java): the clone observes its
 * original package name and specifications unchanged through its
 * context PackageManager, framework binder proxies, the provider
 * map (original authorities), LoadedApk/bind-data identity and
 * process-name presentation; the host package is hidden from the
 * clone. See V29-NOTES.md for the scan and the honest limits.
 *
 * v30 identity fix: the internal registry/storage key is an opaque
 * slot key ("slot_<hex>"), never a package-like name. Earlier
 * versions keyed clones by a suffixed package name, which leaked
 * into the info dialog, the data path and log exports as if the
 * clone's package had changed. The clone's package, signature hash
 * and presented data dir are now exactly the original app's on
 * every identity surface; the opaque key is internal only and is
 * never presented as a package. Legacy keys/dirs are migrated
 * (renamed) in place, preserving all clone data. See
 * V30-NOTES.md.
 *
 * Honest subset: simple and moderately complex apps launch inside.
 * Apps that verify their process/uid/signature environment, depend
 * on Google Play services identity, hardcode provider authorities
 * (content:// queries still resolve to the original app), rely on
 * manifest broadcast receivers, alarms/PendingIntents or jobs firing
 * while the clone process is dead, or ship native code that loads
 * libraries by absolute /data/app paths may fail. Failures surface
 * on an error screen instead of crashing MDAuto.
 */
public final class VirtualClone {
    private VirtualClone() {}

    public static final int SLOTS = 100;
    public static final int SERVICES_PER_SLOT = 4;
    public static final int PROVIDERS_PER_SLOT = 8;

    public static final String EXTRA_CLONE_ID = "vc_clone_id";
    public static final String EXTRA_TARGET = "vc_target_class";
    public static final String EXTRA_ORIG_INTENT = "vc_orig_intent";
    public static final String EXTRA_ERROR = "vc_error";
    public static final String EXTRA_SLOT_BUSY = "vc_slot_busy";

    private static Engine loaded;
    private static Throwable loadFailure;
    /** Guest ServiceConnection -> boundary wrapper actually
     *  registered with the system, so unbindService from any
     *  clone context unregisters the right object. */
    private static final Map<ServiceConnection, ServiceConnection>
            boundServiceConnections = Collections.synchronizedMap(
                    new WeakHashMap<ServiceConnection,
                            ServiceConnection>());
    private static boolean instrumentationInstalled;
    /** Host files dir captured before the v29 identity swap, so
     *  registry/clone paths keep resolving inside MDAuto storage
     *  even after framework contexts present the clone identity. */
    private static File hostFilesDirCache;
    /** Real slot process name (com.mdauto:pN), cached before the
     *  process-name presentation swap to the original package. */
    private static String realProcessNameCache;

    public interface Progress {
        void onProgress(String message);
    }

    public static final class CloneLoadException extends Exception {
        public final boolean slotBusy;
        CloneLoadException(String message, Throwable cause,
                           boolean slotBusy) {
            super(message, cause);
            this.slotBusy = slotBusy;
        }
    }

    // ==================================================================
    // Registry + virtual install (main process side)
    // ==================================================================

    static File virtualRoot(Context ctx) {
        File files = hostFilesDirCache != null ? hostFilesDirCache
                : ctx.getFilesDir();
        return new File(files, "virtual");
    }

    static void captureHostPaths(Context ctx) {
        if (hostFilesDirCache == null) {
            try { hostFilesDirCache = ctx.getFilesDir(); }
            catch (Throwable ignored) {}
        }
        if (realProcessNameCache == null) {
            try { realProcessNameCache = processName(ctx); }
            catch (Throwable ignored) {}
        }
    }

    /** Physical clone dir for a canonical (opaque) key, without
     *  alias resolution. Migration uses this for legacy dirs. */
    static File cloneDirRaw(Context ctx, String key) {
        return new File(new File(virtualRoot(ctx), "clones"),
                sanitize(key));
    }

    static File cloneDir(Context ctx, String cloneId) {
        return cloneDirRaw(ctx, resolveCloneId(ctx, cloneId));
    }

    // ==================================================================
    // v30: opaque internal key + legacy identity migration
    // ==================================================================

    /** New internal storage/registry key. Opaque and deliberately
     *  not package-like: it is never shown as a package name. */
    static String newCloneKey() {
        return "slot_" + java.util.UUID.randomUUID().toString()
                .replace("-", "").substring(0, 16);
    }

    /** Legacy (pre-v30) key shape: original package + suffix +
     *  number. Recognised ONLY so existing clones can be migrated
     *  and old shortcuts/intents resolved; never generated and
     *  never presented as an identity. */
    static boolean isLegacyCloneId(String id, String origPkg) {
        if (id == null) return false;
        if (origPkg != null && !origPkg.isEmpty())
            return legacyNumber(id, origPkg) > 0;
        return id.matches(".*\\.clone[0-9]+");
    }

    static int legacyNumber(String id, String origPkg) {
        if (id == null || origPkg == null) return -1;
        String prefix = origPkg + ".clone";
        if (!id.startsWith(prefix)) return -1;
        try {
            return Integer.parseInt(id.substring(prefix.length()));
        } catch (Exception e) {
            return -1;
        }
    }

    /** Deterministic opaque key for a legacy clone, so a migration
     *  interrupted halfway re-runs to the same target. */
    private static String migratedKey(String legacyId, long seed) {
        try {
            java.security.MessageDigest md =
                    java.security.MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest((legacyId + "|" + seed)
                    .getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder("slot_");
            for (int i = 0; i < 8; i++)
                sb.append(String.format("%02x", d[i]));
            return sb.toString();
        } catch (Exception e) {
            return newCloneKey();
        }
    }

    /** Canonical key for any clone reference: opaque keys pass
     *  through; a legacy reference (old shortcut / pending intent)
     *  resolves through the registry by original package + clone
     *  number, without the legacy string being stored anywhere. */
    static String resolveCloneId(Context ctx, String cloneId) {
        if (cloneId == null || !isLegacyCloneId(cloneId, null))
            return cloneId;
        JSONObject r = findRegistry(ctx, cloneId);
        return r != null ? r.optString("clone") : cloneId;
    }

    private static boolean migrationDone;

    /**
     * One-time (idempotent) migration of pre-v30 clones: registry
     * entries, SharedPreferences records, clone dirs, external dirs
     * and WebView dirs keyed by the legacy suffixed name are
     * renamed to an opaque slot key. Clone data, logs, icon,
     * customization and the internet setting are preserved; only
     * the internal key changes. The clone number is kept as a plain
     * "number" field for the badge/label.
     */
    static synchronized void migrateLegacyIdentity(Context ctx) {
        if (migrationDone) return;
        migrationDone = true;
        try {
            captureHostPaths(ctx);
            java.util.Map<String, String> renamed =
                    new java.util.HashMap<String, String>();
            java.util.Map<String, Integer> numbers =
                    new java.util.HashMap<String, Integer>();
            JSONArray reg = loadRegistryRaw(ctx);
            boolean regChanged = false;
            for (int i = 0; i < reg.length(); i++) {
                JSONObject r = reg.optJSONObject(i);
                if (r == null) continue;
                String id = r.optString("clone");
                String orig = r.optString("orig");
                if (!isLegacyCloneId(id, orig)) continue;
                String key = migratedKey(id,
                        r.optLong("installedAt", 0));
                renameCloneStorage(ctx, id, key);
                r.put("clone", key);
                r.put("number", legacyNumber(id, orig));
                writeMeta(ctx, key, r);
                renamed.put(id, key);
                numbers.put(id, legacyNumber(id, orig));
                regChanged = true;
            }
            if (regChanged) saveRegistry(ctx, reg);
            // Clone dirs with meta.json but no registry entry.
            File clonesRoot = new File(virtualRoot(ctx), "clones");
            File[] dirs = clonesRoot.listFiles();
            if (dirs != null) for (File dir : dirs) {
                File meta = new File(dir, "meta.json");
                if (!meta.exists()) continue;
                try {
                    JSONObject r = new JSONObject(readText(meta));
                    String id = r.optString("clone");
                    String orig = r.optString("orig");
                    if (!isLegacyCloneId(id, orig)) continue;
                    String key = renamed.containsKey(id)
                            ? renamed.get(id)
                            : migratedKey(id,
                                    r.optLong("installedAt", 0));
                    renameCloneStorage(ctx, id, key);
                    r.put("clone", key);
                    r.put("number", legacyNumber(id, orig));
                    writeMeta(ctx, key, r);
                    renamed.put(id, key);
                    numbers.put(id, legacyNumber(id, orig));
                } catch (Exception ignored) {}
            }
            // SharedPreferences records (grid/list/customization).
            try {
                SharedPreferences prefs = ctx.getSharedPreferences(
                        AppClone.PREFS, Context.MODE_PRIVATE);
                JSONArray records = new JSONArray(
                        prefs.getString("records", "[]"));
                boolean changed = false;
                for (int i = 0; i < records.length(); i++) {
                    JSONObject r = records.optJSONObject(i);
                    if (r == null) continue;
                    String id = r.optString("clone");
                    String orig = r.optString("orig");
                    if (!isLegacyCloneId(id, orig)) continue;
                    String key = renamed.containsKey(id)
                            ? renamed.get(id)
                            : migratedKey(id,
                                    r.optLong("created", 0));
                    if (!renamed.containsKey(id)) {
                        renameCloneStorage(ctx, id, key);
                        renamed.put(id, key);
                    }
                    r.put("clone", key);
                    r.put("number", legacyNumber(id, orig));
                    changed = true;
                }
                if (changed)
                    prefs.edit().putString("records",
                            records.toString()).apply();
            } catch (Exception ignored) {}
            for (java.util.Map.Entry<String, String> e
                    : renamed.entrySet()) {
                JSONObject r = findRegistryRaw(ctx, e.getValue());
                CloneLogs.log(ctx, e.getValue(), CloneLogs.GENERAL,
                        "Identity migration (v30): package identity "
                                + "preserved exactly as "
                                + (r == null ? "the original app"
                                        : r.optString("orig"))
                                + "; internal storage key rotated, "
                                + "clone data/logs/settings kept");
            }
        } catch (Throwable ignored) {
            // Migration is best-effort and idempotent; the next
            // process start retries whatever remains.
            migrationDone = false;
        }
    }

    private static void writeMeta(Context ctx, String key,
                                  JSONObject entry) {
        try {
            File dir = cloneDirRaw(ctx, key);
            if (dir.exists())
                writeText(new File(dir, "meta.json"),
                        entry.toString());
        } catch (Exception ignored) {}
    }

    /** Rename every physical storage location of a legacy clone to
     *  its opaque key: main clone dir, external virtual dir and
     *  WebView dir. Merges when the target already exists. */
    private static void renameCloneStorage(Context ctx, String from,
                                           String to) {
        moveDir(cloneDirRaw(ctx, from), cloneDirRaw(ctx, to));
        try {
            File ext = ctx.getExternalFilesDir(null);
            if (ext != null && ext.getParentFile() != null) {
                File root = new File(ext.getParentFile(), "virtual");
                moveDir(new File(root, sanitize(from)),
                        new File(root, sanitize(to)));
            }
        } catch (Throwable ignored) {}
        try {
            File data = ctx.getDataDir();
            if (data != null)
                moveDir(new File(data,
                                "app_webview_vclone_"
                                        + sanitize(from)),
                        new File(data,
                                "app_webview_vclone_"
                                        + sanitize(to)));
        } catch (Throwable ignored) {}
    }

    private static void moveDir(File from, File to) {
        try {
            if (from == null || to == null || !from.exists()
                    || from.equals(to)) return;
            if (!to.exists()) {
                if (to.getParentFile() != null)
                    to.getParentFile().mkdirs();
                if (from.renameTo(to)) return;
            }
            // Target exists (partial earlier migration): merge
            // children that are missing, then drop the source.
            File[] kids = from.listFiles();
            if (kids != null) for (File k : kids) {
                File dest = new File(to, k.getName());
                if (k.isDirectory()) moveDir(k, dest);
                else if (!dest.exists()) {
                    copyFile(k, dest);
                    k.delete();
                } else k.delete();
            }
            from.delete();
        } catch (Exception ignored) {}
    }

    static String sanitize(String s) {
        return s == null ? "" : s.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private static File registryFile(Context ctx) {
        return new File(virtualRoot(ctx), "registry.json");
    }

    private static JSONArray loadRegistryRaw(Context ctx) {
        try {
            File f = registryFile(ctx);
            if (f.exists()) {
                JSONArray reg = new JSONArray(readText(f));
                if (reg.length() > 0) return reg;
            }
            // v39: registry.json lost/empty -> rebuild from the
            // SQLite registry (dual-written on every save).
            JSONArray fromDb = CloneV39.registryFromDb(ctx);
            if (fromDb.length() > 0) return fromDb;
            return new JSONArray();
        } catch (Exception e) {
            try {
                JSONArray fromDb = CloneV39.registryFromDb(ctx);
                if (fromDb.length() > 0) return fromDb;
            } catch (Throwable ignored) {}
            return new JSONArray();
        }
    }

    static synchronized JSONArray loadRegistry(Context ctx) {
        migrateLegacyIdentity(ctx);
        return loadRegistryRaw(ctx);
    }

    private static synchronized void saveRegistry(Context ctx,
                                                  JSONArray reg) {
        try {
            File dir = virtualRoot(ctx);
            if (!dir.exists()) dir.mkdirs();
            File tmp = new File(dir, "registry.json.tmp");
            writeText(tmp, reg.toString());
            if (!tmp.renameTo(registryFile(ctx))) {
                writeText(registryFile(ctx), reg.toString());
                tmp.delete();
            }
            // v39: dual-write the SQLite registry.
            CloneV39.registrySaved(ctx, reg);
        } catch (Exception ignored) {}
    }

    /** v39: package-visible registry upsert for CloneV39. */
    static void upsertRegistryPublic(Context ctx, JSONObject entry) {
        upsertRegistry(ctx, entry);
    }

    private static JSONObject findRegistryRaw(Context ctx,
                                              String cloneId) {
        JSONArray reg = loadRegistryRaw(ctx);
        for (int i = 0; i < reg.length(); i++) {
            JSONObject r = reg.optJSONObject(i);
            if (r != null && cloneId != null
                    && cloneId.equals(r.optString("clone")))
                return r;
        }
        return null;
    }

    static JSONObject findRegistry(Context ctx, String cloneId) {
        JSONArray reg = loadRegistry(ctx);
        for (int i = 0; i < reg.length(); i++) {
            JSONObject r = reg.optJSONObject(i);
            if (r != null && cloneId != null
                    && cloneId.equals(r.optString("clone")))
                return r;
        }
        // Legacy reference (old shortcut/intent): match by original
        // package + clone number; the legacy string itself is not
        // stored in the registry.
        if (isLegacyCloneId(cloneId, null)) {
            for (int i = 0; i < reg.length(); i++) {
                JSONObject r = reg.optJSONObject(i);
                if (r == null) continue;
                int n = legacyNumber(cloneId, r.optString("orig"));
                if (n > 0 && n == r.optInt("number", -1)) return r;
            }
        }
        return null;
    }

    private static JSONObject findRegistryBySlot(Context ctx, int slot) {
        JSONArray reg = loadRegistry(ctx);
        JSONObject best = null;
        for (int i = 0; i < reg.length(); i++) {
            JSONObject r = reg.optJSONObject(i);
            if (r != null && r.optInt("slot", -1) == slot) {
                if (best == null || r.optLong("lastLaunch", 0)
                        > best.optLong("lastLaunch", 0))
                    best = r;
            }
        }
        return best;
    }

    private static void upsertRegistry(Context ctx, JSONObject entry) {
        synchronized (VirtualClone.class) {
            JSONArray reg = loadRegistry(ctx);
            for (int i = 0; i < reg.length(); i++) {
                JSONObject r = reg.optJSONObject(i);
                if (r != null && entry.optString("clone")
                        .equals(r.optString("clone"))) {
                    try { reg.put(i, entry); } catch (Exception ignored) {}
                    saveRegistry(ctx, reg);
                    return;
                }
            }
            reg.put(entry);
            saveRegistry(ctx, reg);
        }
    }

    static boolean isVirtualInstalled(Context ctx, String cloneId) {
        if (cloneId == null) return false;
        JSONObject r = findRegistry(ctx, cloneId);
        if (r == null) return false;
        return new File(cloneDir(ctx, cloneId), "apk/base.apk").exists();
    }

    static int assignSlot(Context ctx, JSONArray records) {
        boolean[] used = new boolean[SLOTS];
        int count = 0;
        for (int i = 0; i < records.length(); i++) {
            JSONObject r = records.optJSONObject(i);
            if (r == null) continue;
            count++;
            int slot = r.optInt("slot", -1);
            if (slot >= 0 && slot < SLOTS) used[slot] = true;
        }
        for (int i = 0; i < SLOTS; i++) if (!used[i]) return i;
        // v38 (DO-alignment audit): never silently share a slot
        // process between two clones. The reference engine gives
        // every clone its own slot process; sharing made the
        // second clone fail with "slot busy" (or kill the first).
        // -1 = all slots used; callers surface a clear error.
        return -1;
    }

    /** Host-side: is this clone's slot process currently alive? */
    static boolean isCloneRunning(Context ctx, String cloneId) {
        return cloneProcessPid(ctx, cloneId) > 0;
    }

    private static int cloneProcessPid(Context ctx, String cloneId) {
        try {
            JSONObject r = findRegistry(ctx, cloneId);
            if (r == null) return -1;
            String want = "com.mdauto:p" + r.optInt("slot", -1);
            ActivityManager am = (ActivityManager)
                    ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return -1;
            java.util.List<ActivityManager.RunningAppProcessInfo>
                    procs = am.getRunningAppProcesses();
            if (procs == null) return -1;
            for (ActivityManager.RunningAppProcessInfo p : procs)
                if (want.equals(p.processName)) return p.pid;
        } catch (Throwable ignored) {}
        return -1;
    }

    /**
     * Host-side close of a clone (DO lifecycle: close/delete/update
     * stop the virtual process first). Kills only this clone's slot
     * process (same uid); clone data and registry are untouched, so
     * the next launch reloads the clone cleanly. Returns true when
     * a running slot process was stopped.
     */
    static boolean stopCloneProcess(Context ctx, String cloneId) {
        int pid = cloneProcessPid(ctx, cloneId);
        if (pid <= 0 || pid == Process.myPid()) return false;
        try {
            CloneLogs.log(ctx, cloneId, CloneLogs.LIFECYCLE,
                    "Clone closed from MDAuto (slot process pid "
                            + pid + " stopped; data kept)");
        } catch (Throwable ignored) {}
        try { Process.killProcess(pid); } catch (Throwable ignored) {}
        return true;
    }

    /**
     * Virtual install: copy the original app's base + split APKs into
     * the clone's directory inside MDAuto, extract native libraries
     * for this device's ABI, parse the package and register the
     * clone. No system install prompt, no separate app. Re-running
     * refreshes the APK copy and keeps clone data.
     */
    static JSONObject virtualInstall(Context ctx, String origPkg,
            String cloneId, String label, boolean lite, int slot,
            Progress progress) throws Exception {
        // v38: refreshing a running clone stops its slot process
        // first (DO update semantics); replacing APK files under a
        // live DexClassLoader corrupted the running clone. A fresh
        // clone has no registry entry yet and is not running.
        if (findRegistry(ctx, cloneId) != null)
            stopCloneProcess(ctx, cloneId);
        PackageManager pm = ctx.getPackageManager();
        ApplicationInfo ai = pm.getApplicationInfo(origPkg, 0);
        if (ai.minSdkVersion > Build.VERSION.SDK_INT)
            throw new Exception(origPkg + " needs Android API "
                    + ai.minSdkVersion + " but this device is API "
                    + Build.VERSION.SDK_INT);
        PackageInfo origInfo = pm.getPackageInfo(origPkg,
                PackageManager.GET_SIGNATURES
                        | (Build.VERSION.SDK_INT >= 28
                                ? PackageManager
                                        .GET_SIGNING_CERTIFICATES
                                : 0));
        List<String> sources = new ArrayList<String>();
        sources.add(ai.sourceDir);
        if (ai.splitSourceDirs != null)
            Collections.addAll(sources, ai.splitSourceDirs);

        File dir = cloneDir(ctx, cloneId);
        File apkDir = new File(dir, "apk");
        if (!apkDir.exists()) apkDir.mkdirs();
        // Remove stale splits from a previous copy.
        File[] old = apkDir.listFiles();
        if (old != null) for (File f : old) {
            f.setWritable(true);
            f.delete();
        }
        List<String> copied = new ArrayList<String>();
        long totalBytes = 0;
        for (int i = 0; i < sources.size(); i++) {
            if (progress != null)
                progress.onProgress("Copying APK " + (i + 1) + "/"
                        + sources.size() + " …");
            File out = new File(apkDir,
                    i == 0 ? "base.apk" : "split_" + i + ".apk");
            copyFile(new File(sources.get(i)), out);
            out.setReadOnly();
            copied.add(out.getAbsolutePath());
            totalBytes += out.length();
        }
        if (progress != null)
            progress.onProgress("Extracting native libraries …");
        int nativeCount = extractNativeLibs(dir, copied);
        if (progress != null)
            progress.onProgress("Parsing package …");
        PackageInfo pi = parseArchive(pm, copied.get(0));
        String launcher = launcherClass(ctx, origPkg, pi);
        saveIcon(ctx, origPkg, new File(dir, "icon.png"));

        JSONObject entry = new JSONObject();
        entry.put("clone", cloneId);
        entry.put("orig", origPkg);
        entry.put("label", label);
        entry.put("lite", lite);
        entry.put("slot", slot);
        entry.put("versionCode", origInfo.versionCode);
        entry.put("versionName", origInfo.versionName == null ? ""
                : origInfo.versionName);
        entry.put("launcher", launcher == null ? "" : launcher);
        entry.put("appClass", pi.applicationInfo.className == null ? ""
                : pi.applicationInfo.className);
        entry.put("apkBytes", totalBytes);
        entry.put("apkCount", copied.size());
        // Persist the exact copied APK file names (base first, then
        // every split in copy order) so the loader never has to
        // guess split order from a directory listing. Split names
        // are kept for diagnostics / createContextForSplit.
        JSONArray apkFiles = new JSONArray();
        for (String path : copied)
            apkFiles.put(new File(path).getName());
        entry.put("apkFiles", apkFiles);
        JSONArray splitNames = new JSONArray();
        if (Build.VERSION.SDK_INT >= 26 && ai.splitNames != null)
            for (String name : ai.splitNames) splitNames.put(name);
        entry.put("splitNames", splitNames);
        entry.put("nativeLibs", nativeCount);
        // v29 identity specs of the installed app, persisted so the
        // clone presents them unchanged even if the original app
        // is later updated or uninstalled.
        entry.put("origSourceDir", ai.sourceDir == null ? ""
                : ai.sourceDir);
        entry.put("origPublicSourceDir",
                ai.publicSourceDir == null ? "" : ai.publicSourceDir);
        JSONArray origSplits = new JSONArray();
        if (ai.splitSourceDirs != null)
            for (String split : ai.splitSourceDirs)
                origSplits.put(split);
        entry.put("origSplitSourceDirs", origSplits);
        entry.put("origNativeLibraryDir",
                ai.nativeLibraryDir == null ? ""
                        : ai.nativeLibraryDir);
        entry.put("origUid", ai.uid);
        entry.put("origDataDir", ai.dataDir == null ? ""
                : normalizePath(ai.dataDir));
        entry.put("origLabel",
                String.valueOf(pm.getApplicationLabel(ai)));
        entry.put("firstInstallTime", origInfo.firstInstallTime);
        entry.put("lastUpdateTime", origInfo.lastUpdateTime);
        String installer = null;
        try { installer = pm.getInstallerPackageName(origPkg); }
        catch (Throwable ignored) {}
        entry.put("installerPackageName",
                installer == null ? "" : installer);
        // v30: the original app's signing-certificate SHA-256,
        // persisted so the info dialog and identity report show
        // exactly the original hash (never a clone hash).
        entry.put("sigSha256", signatureSha256(origInfo));
        entry.put("targetSdk", ai.targetSdkVersion);
        entry.put("minSdk", ai.minSdkVersion);
        entry.put("activities", pi.activities == null ? 0
                : pi.activities.length);
        entry.put("services", pi.services == null ? 0
                : pi.services.length);
        entry.put("providers", pi.providers == null ? 0
                : pi.providers.length);
        entry.put("receivers", pi.receivers == null ? 0
                : pi.receivers.length);
        entry.put("installedAt", System.currentTimeMillis());
        JSONObject prev = findRegistry(ctx, cloneId);
        // Native path redirect defaults ON for a fresh clone
        // (no manual setup); a refresh keeps the user's
        // per-clone choice.
        entry.put("nativeRedirect", prev == null
                || prev.optBoolean("nativeRedirect", true));
        entry.put("number",
                prev == null ? 1 : prev.optInt("number", 1));
        entry.put("lastLaunch",
                prev == null ? 0 : prev.optLong("lastLaunch", 0));
        upsertRegistry(ctx, entry);
        writeText(new File(dir, "meta.json"), entry.toString());
        CloneLogs.log(ctx, cloneId, CloneLogs.GENERAL,
                "Virtual install " + (prev == null ? "created"
                        : "refreshed") + ": " + origPkg + " "
                        + entry.optString("versionName") + " ("
                        + entry.optInt("versionCode") + "), slot :p"
                        + slot + ", " + totalBytes + " APK bytes, "
                        + nativeCount + " native lib(s)");
        return entry;
    }

    /** SHA-256 of the first signing certificate of a package —
     *  the original app's hash, reported unchanged for clones. */
    static String signatureSha256(PackageInfo pi) {
        try {
            android.content.pm.Signature[] sigs = null;
            if (Build.VERSION.SDK_INT >= 28 && pi.signingInfo != null)
                sigs = pi.signingInfo.getApkContentsSigners();
            if ((sigs == null || sigs.length == 0)
                    && pi.signatures != null)
                sigs = pi.signatures;
            if (sigs == null || sigs.length == 0) return "";
            java.security.MessageDigest md =
                    java.security.MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(sigs[0].toByteArray());
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    static boolean needsRefresh(Context ctx, String cloneId) {
        JSONObject r = findRegistry(ctx, cloneId);
        if (r == null) return false;
        try {
            PackageInfo pi = ctx.getPackageManager()
                    .getPackageInfo(r.optString("orig"), 0);
            return pi.versionCode != r.optInt("versionCode", -1);
        } catch (Exception e) {
            return false; // original gone; clone keeps its copy
        }
    }

    static void deleteClone(Context ctx, String cloneId) {
        // v38: stop the slot process before removing its files;
        // deleting under a running clone left a zombie engine
        // holding the slot for the next clone.
        stopCloneProcess(ctx, cloneId);
        synchronized (VirtualClone.class) {
            JSONArray reg = loadRegistry(ctx);
            JSONArray kept = new JSONArray();
            for (int i = 0; i < reg.length(); i++) {
                JSONObject r = reg.optJSONObject(i);
                if (r != null && !cloneId.equals(r.optString("clone")))
                    kept.put(r);
            }
            saveRegistry(ctx, kept);
        }
        deleteRecursively(cloneDir(ctx, cloneId));
    }

    static void touchLaunch(Context ctx, String cloneId) {
        JSONObject r = findRegistry(ctx, cloneId);
        if (r == null) return;
        try { r.put("lastLaunch", System.currentTimeMillis()); }
        catch (Exception ignored) {}
        upsertRegistry(ctx, r);
        CloneLogs.log(ctx, cloneId, CloneLogs.GENERAL,
                "Launch requested for " + r.optString("label")
                        + " (" + r.optString("orig") + ")");
        // v33: launch breadcrumb; if the slot process dies
        // silently the host death check compares against this.
        CloneLogs.stage(ctx, cloneId, "launching",
                "launch-requested slot :p" + r.optInt("slot", 0)
                        + " target " + r.optString("launcher"));
    }

    /** Intent that starts the clone's launcher activity inside its
     *  slot process, hosted by the stub activity for that slot. */
    static Intent launchIntent(Context ctx, String cloneId)
            throws Exception {
        JSONObject r = findRegistry(ctx, cloneId);
        if (r == null || !isVirtualInstalled(ctx, cloneId))
            throw new Exception("Clone is not in the virtual space");
        String launcher = r.optString("launcher");
        if (launcher.isEmpty())
            throw new Exception("No launcher activity found for "
                    + r.optString("orig"));
        int slot = r.optInt("slot", 0);
        Intent orig = new Intent(Intent.ACTION_MAIN);
        orig.addCategory(Intent.CATEGORY_LAUNCHER);
        orig.setComponent(new ComponentName(r.optString("orig"),
                launcher));
        int launcherMode = ActivityInfo.LAUNCH_MULTIPLE;
        try {
            launcherMode = ctx.getPackageManager().getActivityInfo(
                    orig.getComponent(), 0).launchMode;
        } catch (Exception ignored) {}
        Intent stub = new Intent();
        stub.setComponent(new ComponentName(ctx.getPackageName(),
                stubActivityClass(slot, 0, launcherMode)));
        stub.putExtra(EXTRA_CLONE_ID, cloneId);
        stub.putExtra(EXTRA_TARGET, launcher);
        stub.putExtra(EXTRA_ORIG_INTENT, orig);
        stub.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        return stub;
    }

    static String stubActivityClass(int slot, int variant) {
        return stubActivityClass(slot, variant,
                ActivityInfo.LAUNCH_MULTIPLE);
    }

    /** Stub selection by theme variant AND the guest activity's
     *  real launchMode. singleTop/singleTask/singleInstance
     *  guests get stubs whose manifest launchMode matches, so
     *  the framework itself enforces the mode (task reuse,
     *  onNewIntent, stack clearing) instead of flag emulation.
     *  The launchMode stubs use the normal stub theme; fixup()
     *  applies the guest theme before onCreate either way.
     *  One set per slot (not per theme) keeps the manifest at
     *  +300 activities instead of +900. */
    static String stubActivityClass(int slot, int variant,
                                    int launchMode) {
        String prefix;
        if (launchMode == ActivityInfo.LAUNCH_SINGLE_TOP)
            prefix = "StubS";
        else if (launchMode == ActivityInfo.LAUNCH_SINGLE_TASK)
            prefix = "StubK";
        else if (launchMode
                == ActivityInfo.LAUNCH_SINGLE_INSTANCE)
            prefix = "StubI";
        else
            // variant: 0 normal, 1 dialog, 2 translucent
            prefix = variant == 1 ? "StubD" : variant == 2
                    ? "StubT" : "StubA";
        return "com.mdauto.VirtualClone$" + prefix + slot;
    }

    static String stubServiceClass(int slot, int index) {
        return "com.mdauto.VirtualClone$StubSvc" + slot + "_" + index;
    }

    static String stubAuthority(int slot, int index) {
        return "com.mdauto.vstub" + slot + "_" + index;
    }

    private static PackageInfo parseArchive(PackageManager pm,
                                            String baseApk)
            throws Exception {
        PackageInfo pi = pm.getPackageArchiveInfo(baseApk,
                PackageManager.GET_ACTIVITIES
                        | PackageManager.GET_SERVICES
                        | PackageManager.GET_PROVIDERS
                        | PackageManager.GET_RECEIVERS
                        | PackageManager.GET_PERMISSIONS
                        | PackageManager.GET_META_DATA
                        | PackageManager.GET_CONFIGURATIONS
                        | PackageManager.GET_SIGNATURES
                        | (Build.VERSION.SDK_INT >= 28
                                ? PackageManager
                                        .GET_SIGNING_CERTIFICATES
                                : 0));
        if (pi == null) throw new Exception("Cannot parse " + baseApk);
        // Merge meta-data from the installed app: split APKs
        // contribute manifest meta-data (Crashlytics build_id)
        // that the base archive alone does not carry, and
        // FirebaseInitProvider died on the missing key
        // (2026-12-17 log, resProbe id=0).
        try {
            android.content.pm.ApplicationInfo installed =
                    pm.getApplicationInfo(pi.packageName,
                            PackageManager.GET_META_DATA);
            if (installed.metaData != null) {
                if (pi.applicationInfo.metaData == null)
                    pi.applicationInfo.metaData =
                            new android.os.Bundle();
                for (String key : installed.metaData.keySet())
                    if (!pi.applicationInfo.metaData
                            .containsKey(key))
                        pi.applicationInfo.metaData.putAll(
                                installed.metaData);
            }
        } catch (Throwable ignored) {}
        pi.applicationInfo.sourceDir = baseApk;
        pi.applicationInfo.publicSourceDir = baseApk;
        return pi;
    }


    /** Parse base + every split and merge the manifest
     *  surface. Real Android merges split manifests:
     *  components and meta-data can be declared in splits,
     *  and parsing the base alone loses them (audit P3.1;
     *  Crashlytics build_id symptom). Dedupe by class name,
     *  base wins. */
    private static PackageInfo parseArchiveAll(
            PackageManager pm, List<String> apks)
            throws Exception {
        PackageInfo base = parseArchive(pm, apks.get(0));
        if (apks.size() <= 1) return base;
        java.util.Map<String, ActivityInfo> activities =
                new java.util.LinkedHashMap<String,
                        ActivityInfo>();
        java.util.Map<String, ServiceInfo> services =
                new java.util.LinkedHashMap<String,
                        ServiceInfo>();
        java.util.Map<String, ProviderInfo> providers =
                new java.util.LinkedHashMap<String,
                        ProviderInfo>();
        java.util.Map<String, ActivityInfo> receivers =
                new java.util.LinkedHashMap<String,
                        ActivityInfo>();
        if (base.activities != null)
            for (ActivityInfo a : base.activities)
                activities.put(a.name, a);
        if (base.services != null)
            for (ServiceInfo a : base.services)
                services.put(a.name, a);
        if (base.providers != null)
            for (ProviderInfo a : base.providers)
                providers.put(a.name, a);
        if (base.receivers != null)
            for (ActivityInfo a : base.receivers)
                receivers.put(a.name, a);
        int merged = 0;
        for (int i = 1; i < apks.size(); i++) {
            try {
                PackageInfo split = parseArchive(pm, apks.get(i));
                if (split.activities != null)
                    for (ActivityInfo a : split.activities)
                        if (!activities.containsKey(a.name)) {
                            activities.put(a.name, a);
                            merged++;
                        }
                if (split.services != null)
                    for (ServiceInfo a : split.services)
                        if (!services.containsKey(a.name)) {
                            services.put(a.name, a);
                            merged++;
                        }
                if (split.providers != null)
                    for (ProviderInfo a : split.providers)
                        if (!providers.containsKey(a.name)) {
                            providers.put(a.name, a);
                            merged++;
                        }
                if (split.receivers != null)
                    for (ActivityInfo a : split.receivers)
                        if (!receivers.containsKey(a.name)) {
                            receivers.put(a.name, a);
                            merged++;
                        }
                if (split.applicationInfo != null
                        && split.applicationInfo.metaData
                                != null) {
                    if (base.applicationInfo.metaData == null)
                        base.applicationInfo.metaData =
                                new android.os.Bundle();
                    for (String key : split.applicationInfo
                            .metaData.keySet())
                        if (!base.applicationInfo.metaData
                                .containsKey(key))
                            base.applicationInfo.metaData
                                    .putAll(split
                                            .applicationInfo
                                            .metaData);
                }
            } catch (Throwable splitError) {
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "Split manifest merge failed for "
                                + apks.get(i) + ": "
                                + splitError);
            }
        }
        base.activities = activities.values().toArray(
                new ActivityInfo[0]);
        base.services = services.values().toArray(
                new ServiceInfo[0]);
        base.providers = providers.values().toArray(
                new ProviderInfo[0]);
        base.receivers = receivers.values().toArray(
                new ActivityInfo[0]);
        CloneLogs.logBound(CloneLogs.GENERAL,
                "Split manifests merged: " + apks.size()
                        + " APKs, " + merged
                        + " extra components");
        return base;
    }

    private static String launcherClass(Context ctx, String origPkg,
                                        PackageInfo pi) {
        try {
            Intent launch = ctx.getPackageManager()
                    .getLaunchIntentForPackage(origPkg);
            if (launch != null && launch.getComponent() != null) {
                String cls = launch.getComponent().getClassName();
                try {
                    ActivityInfo info = ctx.getPackageManager()
                            .getActivityInfo(launch.getComponent(), 0);
                    if (info.targetActivity != null)
                        cls = info.targetActivity;
                } catch (Exception ignored) {}
                return cls;
            }
        } catch (Exception ignored) {}
        // Fallback: first exported activity in the archive.
        if (pi.activities != null) {
            for (ActivityInfo a : pi.activities)
                if (a.exported) return a.name;
            if (pi.activities.length > 0) return pi.activities[0].name;
        }
        return null;
    }

    private static int extractNativeLibs(File cloneDir,
                                         List<String> apks) {
        String abi = Build.SUPPORTED_ABIS.length > 0
                ? Build.SUPPORTED_ABIS[0] : "arm64-v8a";
        // Clear previous extraction.
        deleteRecursively(new File(cloneDir, "lib"));
        return extractNativeLibsForAbi(cloneDir, apks, abi);
    }

    /** Extract lib/<abi>/*.so from every copied APK (base +
     *  splits; Play config splits carry the native libs, so the
     *  base alone is not enough) into the clone's isolated lib
     *  dir, read-only + executable, fsynced before close so a
     *  process death cannot leave a truncated .so behind. */
    private static int extractNativeLibsForAbi(File cloneDir,
            List<String> apks, String abi) {
        File libDir = new File(cloneDir, "lib/" + abi);
        int count = 0;
        for (String apk : apks) {
            ZipFile zip = null;
            try {
                zip = new ZipFile(apk);
                java.util.Enumeration<? extends ZipEntry> entries =
                        zip.entries();
                String prefix = "lib/" + abi + "/";
                while (entries.hasMoreElements()) {
                    ZipEntry e = entries.nextElement();
                    String name = e.getName();
                    if (e.isDirectory() || !name.startsWith(prefix)
                            || !name.endsWith(".so")) continue;
                    String rel = name.substring(prefix.length());
                    if (rel.contains("..")) continue;
                    File out = new File(libDir, rel);
                    File parent = out.getParentFile();
                    if (parent != null && !parent.exists())
                        parent.mkdirs();
                    if (out.exists()) out.setWritable(true);
                    InputStream in = zip.getInputStream(e);
                    FileOutputStream os =
                            new FileOutputStream(out);
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                    os.flush();
                    try { os.getFD().sync(); }
                    catch (Throwable ignored) {}
                    os.close();
                    in.close();
                    out.setReadOnly();
                    out.setExecutable(true, false);
                    count++;
                }
            } catch (Exception ignored) {
            } finally {
                if (zip != null) try { zip.close(); }
                catch (Exception ignored) {}
            }
        }
        return count;
    }

    /** name -> size of lib/<abi>/*.so inside the copied APKs. */
    private static Map<String, Long> apkNativeLibSizes(
            List<String> apks, String abi) {
        Map<String, Long> sizes = new LinkedHashMap<String, Long>();
        for (String apk : apks) {
            ZipFile zip = null;
            try {
                zip = new ZipFile(apk);
                java.util.Enumeration<? extends ZipEntry> entries =
                        zip.entries();
                String prefix = "lib/" + abi + "/";
                while (entries.hasMoreElements()) {
                    ZipEntry e = entries.nextElement();
                    String name = e.getName();
                    if (e.isDirectory() || !name.startsWith(prefix)
                            || !name.endsWith(".so")) continue;
                    sizes.put(name.substring(prefix.length()),
                            e.getSize());
                }
            } catch (Exception ignored) {
            } finally {
                if (zip != null) try { zip.close(); }
                catch (Exception ignored) {}
            }
        }
        return sizes;
    }

    /**
     * v34 native-environment repair, run at every clone load
     * before the DexClassLoader exists: the extracted native
     * libs are verified against the copied APKs (name + exact
     * size) and re-extracted when missing, truncated or stale.
     * A clone virtual-installed by an older version (or with an
     * interrupted extraction) could otherwise reach
     * Application.onCreate with no usable .so: System.loadLibrary
     * fails, the app's fallback extracts from the presented
     * sourceDir (the original base APK, which for split installs
     * does not even contain the lib) into filesDir and
     * System.load()s it from a path outside the classloader
     * namespace, and the process dies inside onCreate. Returns
     * the ABI whose lib dir the classloader must search: the
     * device primary ABI, or the first supported ABI actually
     * present in the APKs (32-bit-only split on a 64-bit device).
     */
    private static String ensureNativeLibs(Engine e) {
        String primary = Build.SUPPORTED_ABIS.length > 0
                ? Build.SUPPORTED_ABIS[0] : "arm64-v8a";
        String chosen = primary;
        Map<String, Long> expected =
                apkNativeLibSizes(e.apkPaths, primary);
        if (expected.isEmpty()) {
            for (String abi : Build.SUPPORTED_ABIS) {
                Map<String, Long> sizes =
                        apkNativeLibSizes(e.apkPaths, abi);
                if (!sizes.isEmpty()) {
                    chosen = abi;
                    expected = sizes;
                    break;
                }
            }
        }
        if (expected.isEmpty()) {
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    "Native libs: none in copied APKs for supported"
                            + " ABIs; pure-Java clone or libs load"
                            + " from elsewhere");
            new File(e.dir, "lib/" + chosen).mkdirs();
            return chosen;
        }
        File libDir = new File(e.dir, "lib/" + chosen);
        List<String> bad = new ArrayList<String>();
        for (Map.Entry<String, Long> en : expected.entrySet()) {
            File f = new File(libDir, en.getKey());
            if (!f.exists() || f.length() != en.getValue()
                    || f.length() == 0)
                bad.add(en.getKey() + " (have "
                        + (f.exists() ? f.length() : -1)
                        + ", want " + en.getValue() + ")");
        }
        if (!bad.isEmpty()) {
            CloneLogs.stageBoundFast("launching",
                    "native-libs-repair " + bad.size() + " of "
                            + expected.size() + " lib(s) for "
                            + chosen + ": " + bad);
            int count = extractNativeLibsForAbi(e.dir, e.apkPaths,
                    chosen);
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    "Native libs re-extracted from copied APKs: "
                            + count + " lib(s) for " + chosen
                            + " into " + libDir.getAbsolutePath());
        } else {
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    "Native libs verified: " + expected.size()
                            + " lib(s) for " + chosen + " in "
                            + libDir.getAbsolutePath()
                            + " match copied APKs");
        }
        // Executable bit can be lost by an interrupted earlier
        // extraction; dlopen needs read+execute.
        File[] libs = libDir.listFiles();
        if (libs != null) for (File lib : libs)
            if (lib.isFile() && lib.getName().endsWith(".so")) {
                lib.setReadable(true, false);
                lib.setExecutable(true, false);
            }
        return chosen;
    }

    /**
     * v34: classloader native search path (also the linker
     * namespace permitted paths) for the clone. Order matters:
     * the clone's own extracted libs first, then the presented
     * original nativeLibraryDir (so an app fallback
     * System.load(nativeLibraryDir + "/libX.so") is inside the
     * namespace), then the isolated files/cache/code_cache dirs
     * (so extract-to-filesDir + System.load fallbacks, e.g.
     * Telegram NativeLoader and ReLinker-style loaders, are
     * inside the namespace instead of dying with "library not
     * accessible for the namespace"). Identity presented to the
     * clone is unchanged; only functional load paths widen.
     */
    private static String nativeSearchPath(Engine e, String abi) {
        List<String> dirs = new ArrayList<String>();
        dirs.add(new File(e.dir, "lib/" + abi).getAbsolutePath());
        // Single canonical copy per guest library: the
        // presented original nativeLibraryDir must NOT be in
        // the functional search path. A second loaded copy
        // (slot + installed) splits JNI registration state
        // and is never GOT-patched (architecture audit
        // 2026-12-17, P0.2). Presented identity stays in
        // ApplicationInfo; loading uses only the slot copy,
        // which ensureNativeLibs extracted from the APK.
        for (String sub : new String[]{"files", "cache",
                "code_cache", "no_backup"})
            dirs.add(e.sub(sub).getAbsolutePath());
        StringBuilder sb = new StringBuilder();
        for (String d : dirs) {
            new File(d).mkdirs();
            if (sb.length() > 0) sb.append(File.pathSeparator);
            sb.append(d);
        }
        return sb.toString();
    }

    /** Pre-create the full isolated dir tree before clone code
     *  runs, so native init that opens cache/files paths
     *  directly (no Context getter, no mkdir) finds them. */
    private static void prepareCloneDirs(Engine e) {
        for (String sub : new String[]{"files", "cache",
                "code_cache", "no_backup", "databases",
                "shared_prefs", "obb", "odex"})
            e.sub(sub);
        try {
            CloneContext probe = new CloneContext(e, e.hostCtx);
            probe.getExternalFilesDir(null);
            probe.getExternalCacheDir();
            probe.getExternalMediaDirs();
        } catch (Throwable ignored) {}
    }

    private static void saveIcon(Context ctx, String origPkg, File out) {
        try {
            Drawable icon = ctx.getPackageManager()
                    .getApplicationIcon(origPkg);
            int size = 192;
            Bitmap bmp = Bitmap.createBitmap(size, size,
                    Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            icon.setBounds(0, 0, size, size);
            icon.draw(canvas);
            OutputStream os = new FileOutputStream(out);
            bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
            os.close();
        } catch (Exception ignored) {}
    }

    // ==================================================================
    // Process slot + instrumentation installation
    // ==================================================================

    static String processName(Context ctx) {
        if (realProcessNameCache != null)
            return realProcessNameCache;
        if (Build.VERSION.SDK_INT >= 28) {
            try { return Application.getProcessName(); }
            catch (Throwable ignored) {}
        }
        try {
            byte[] data = readBytes(new File("/proc/self/cmdline"));
            String s = new String(data, "UTF-8");
            int zero = s.indexOf(0);
            return zero >= 0 ? s.substring(0, zero) : s;
        } catch (Exception ignored) {}
        return ctx.getPackageName();
    }

    /** Slot index if this process is a clone slot process, else -1. */
    static int processSlot(Context ctx) {
        String name = processName(ctx);
        int colon = name.lastIndexOf(':');
        if (colon < 0) return -1;
        String suffix = name.substring(colon + 1);
        if (suffix.length() < 2 || suffix.charAt(0) != 'p') return -1;
        try {
            int slot = Integer.parseInt(suffix.substring(1));
            return slot >= 0 && slot < SLOTS ? slot : -1;
        } catch (Exception e) {
            return -1;
        }
    }

    static boolean isCloneProcess(Context ctx) {
        return processSlot(ctx) >= 0;
    }

    /**
     * In a clone slot process, replace ActivityThread's
     * Instrumentation with ours so stub activities are swapped for
     * the clone's real activity classes and internal activity starts
     * are redirected into the slot. Called from CrashApp.onCreate in
     * every process; a no-op outside slot processes.
     */
    static void installInstrumentation(Context ctx) {
        if (instrumentationInstalled) return;
        int slot = processSlot(ctx);
        if (slot < 0) return;
        captureHostPaths(ctx);
        instrumentationInstalled = true;
        try {
            Class<?> atClass = Class.forName("android.app.ActivityThread");
            Method current = atClass.getDeclaredMethod(
                    "currentActivityThread");
            current.setAccessible(true);
            Object thread = current.invoke(null);
            Field field = atClass.getDeclaredField("mInstrumentation");
            field.setAccessible(true);
            Instrumentation original =
                    (Instrumentation) field.get(thread);
            if (original instanceof CloneInstrumentation) return;
            field.set(thread, new CloneInstrumentation(
                    ctx.getApplicationContext(), original, slot));
        } catch (Throwable ignored) {
            // Stub activities show a clear error screen if the hook
            // could not be installed on this Android version.
        }
    }

    // ==================================================================
    // Crash-loop guard (v31)
    // ==================================================================

    /**
     * v30 failure mode: the clone activity crashed inside
     * Activity.attach (before onCreate), the process died, the
     * system relaunched the same activity record, and the user
     * saw an endless black-screen crash loop with no error
     * screen. The guard persists crash timestamps per clone in
     * host storage (shared by slot and main processes):
     *  - handleCrash shows the main-process error screen once
     *    (deduplicated) and clears the clone task;
     *  - newActivity refuses to relaunch the clone activity
     *    while crashes are repeating inside the backoff window
     *    and shows the error screen instead;
     *  - a successful onResume, or an explicit user retry,
     *    clears the guard.
     */
    private static final long CRASH_WINDOW_MS = 120000L;
    private static final long CRASH_BACKOFF_MS = 90000L;
    // v32: an attach-time crash is deterministic - the system
    // relaunch crashes identically. Stop after the second crash
    // instead of letting the black screen loop.
    private static final int CRASH_LOOP_THRESHOLD = 2;

    private static File crashGuardFile(Context ctx, String cloneId) {
        File dir = new File(ctx.getFilesDir(), "clone-crash-guard");
        return new File(dir, sanitize(cloneId == null ? "unknown"
                : cloneId) + ".txt");
    }

    private static java.util.List<Long> readCrashTimes(Context ctx,
                                                       String cloneId) {
        java.util.List<Long> times = new ArrayList<Long>();
        try {
            File f = crashGuardFile(ctx, cloneId);
            if (!f.exists()) return times;
            for (String part : readText(f).split(",")) {
                part = part.trim();
                if (!part.isEmpty())
                    times.add(Long.parseLong(part));
            }
        } catch (Throwable ignored) {}
        return times;
    }

    private static void writeCrashTimes(Context ctx, String cloneId,
            java.util.List<Long> times) {
        try {
            StringBuilder sb = new StringBuilder();
            for (Long t : times) {
                if (sb.length() > 0) sb.append(',');
                sb.append(t);
            }
            writeText(crashGuardFile(ctx, cloneId), sb.toString());
        } catch (Throwable ignored) {}
    }

    /** Record a crash; returns crashes inside the window. */
    static int recordCloneCrash(Context ctx, String cloneId) {
        long now = System.currentTimeMillis();
        java.util.List<Long> times = readCrashTimes(ctx, cloneId);
        java.util.List<Long> kept = new ArrayList<Long>();
        for (Long t : times)
            if (now - t < CRASH_WINDOW_MS) kept.add(t);
        kept.add(now);
        while (kept.size() > 10) kept.remove(0);
        writeCrashTimes(ctx, cloneId, kept);
        return kept.size();
    }

    /** True while repeated crashes are inside the backoff window:
     *  do not relaunch the clone activity again. */
    static boolean cloneCrashLooping(Context ctx, String cloneId) {
        java.util.List<Long> times = readCrashTimes(ctx, cloneId);
        long now = System.currentTimeMillis();
        int recent = 0;
        long last = 0;
        for (Long t : times) {
            if (now - t < CRASH_WINDOW_MS) {
                recent++;
                last = Math.max(last, t);
            }
        }
        return recent >= CRASH_LOOP_THRESHOLD
                && now - last < CRASH_BACKOFF_MS;
    }

    static void clearCloneCrashGuard(Context ctx, String cloneId) {
        try {
            File f = crashGuardFile(ctx, cloneId);
            if (f.exists()) f.delete();
        } catch (Throwable ignored) {}
        // v32: also clear the slot-keyed guard (see handleCrash).
        try {
            int slot = processSlot(ctx);
            if (slot < 0 && cloneId != null) {
                JSONObject r = findRegistry(ctx, cloneId);
                if (r != null) slot = r.optInt("slot", -1);
            }
            if (slot >= 0) {
                File f = crashGuardFile(ctx, "slot" + slot);
                if (f.exists()) f.delete();
            }
        } catch (Throwable ignored) {}
    }

    /** v32: guard keyed by slot as well as clone id, so the loop
     *  stops even when the crashing process cannot resolve the
     *  clone registry entry (cloneId null) while newActivity
     *  checks by the intent's clone id. */
    static boolean cloneCrashLoopingSlot(Context ctx, int slot) {
        return slot >= 0
                && cloneCrashLooping(ctx, "slot" + slot);
    }

    private static boolean errorScreenShownRecently(Context ctx,
                                                    String cloneId) {
        try {
            File f = new File(crashGuardFile(ctx, cloneId)
                    .getParentFile(),
                    sanitize(cloneId == null ? "unknown" : cloneId)
                            + ".shown");
            long now = System.currentTimeMillis();
            if (f.exists()) {
                long shown = Long.parseLong(readText(f).trim());
                if (now - shown < 15000L) return true;
            }
            writeText(f, String.valueOf(now));
        } catch (Throwable ignored) {}
        return false;
    }

    /** Crash handler hook: in a clone process, show the clone error
     *  screen (main process) instead of the MDAuto crash screen.
     *  v31: deduplicated, task cleared, crash-loop counted so the
     *  system relaunch cannot loop on a black screen. */
    static boolean handleCrash(Context ctx, Throwable error) {
        int slot = processSlot(ctx);
        if (slot < 0) return false;
        try {
            JSONObject r = loaded != null
                    ? findRegistry(ctx, loaded.cloneId)
                    : findRegistryBySlot(ctx, slot);
            String cloneId = r != null ? r.optString("clone")
                    : (loaded != null ? loaded.cloneId : null);
            // A crash after a failed load (for example the GMS
            // Measurement SecurityException that followed Multi
            // Parallel's App Invalid) is secondary: the load
            // failure was already counted and remains the
            // primary cause in every record below.
            boolean secondary = loadFailure != null
                    && loadFailure != error;
            int crashes;
            if (secondary) {
                crashes = Math.max(
                        readCrashTimes(ctx, cloneId).size(),
                        readCrashTimes(ctx, "slot" + slot).size());
            } else {
                crashes = recordCloneCrash(ctx, cloneId);
                int slotCrashes = recordCloneCrash(ctx,
                        "slot" + slot);
                crashes = Math.max(crashes, slotCrashes);
            }
            // v33: synchronous (fsync) crash record + stage
            // breadcrumb + own-uid logcat tail, all before this
            // process is killed, so the crash log can never be
            // lost with the process. Bound-clone fallback covers
            // a registry lookup failure in the crashing process.
            String logCloneId = r != null ? r.optString("clone")
                    : CloneLogs.boundCloneId();
            if (logCloneId != null) {
                CloneLogs.stage(ctx, logCloneId, "crashed",
                        "uncaught-exception " + error);
                CloneLogs.logSync(ctx, logCloneId, CloneLogs.CRASH,
                        (secondary
                                ? "Primary clone load failure:\n"
                                        + stackTrace(loadFailure)
                                        + "\nSecondary uncaught crash"
                                : "Uncaught crash")
                                + " in slot process :p" + slot
                                + " (crash " + crashes
                                + " in window) thread "
                                + Thread.currentThread().getName()
                                + ":\n" + stackTrace(error));
                CloneLogs.logSync(ctx, logCloneId, CloneLogs.GENERAL,
                        "Clone crashed: " + error
                                + (crashes >= CRASH_LOOP_THRESHOLD
                                        ? " - crash loop guard "
                                                + "engaged, clone "
                                                + "will not relaunch "
                                                + "until backoff ends "
                                                + "or Retry is tapped"
                                        : ""));
                try {
                    CloneLogs.logSync(ctx, logCloneId,
                            CloneLogs.CRASH,
                            "Logcat at crash (pid/time"
                                    + " filtered):\n"
                                    + CloneLogs
                                            .captureLogcatFiltered(
                                                    Process.myPid(),
                                                    System
                                                            .currentTimeMillis()
                                                            - 120000L,
                                                    loaded != null
                                                            ? loaded.origPkg
                                                            : null));
                } catch (Throwable ignored) {}
            }
            // v32: remove the clone task so the system cannot
            // relaunch the same stub activity record into the
            // crash loop after this process dies.
            removeCloneTasks(ctx, slot, cloneId);
            if (errorScreenShownRecently(ctx, cloneId)) {
                if (logCloneId != null)
                    CloneLogs.logSync(ctx, logCloneId,
                            CloneLogs.GENERAL,
                            "Clone error screen suppressed "
                                    + "(shown within 15 s); crash "
                                    + "is in the crash log");
                return true;
            }
            // v36: explicit HOST component. new Intent(ctx, ...)
            // resolves the package from ctx.getPackageName(),
            // which is the clone's original package in the slot
            // process, producing {org.telegram.messenger/
            // com.mdauto.VirtualClone$ErrorActivity} and an
            // ActivityNotFoundException (v35 log) instead of the
            // error screen. ErrorActivity is declared in
            // MDAuto's manifest, so address it as the host.
            Intent i = new Intent();
            i.setComponent(new ComponentName(CloneIdentity.HOST_PKG,
                    ErrorActivity.class.getName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            if (r != null) {
                i.putExtra(EXTRA_CLONE_ID, r.optString("clone"));
                i.putExtra("vc_label", r.optString("label"));
            }
            String trace = stackTrace(error);
            if (crashes >= CRASH_LOOP_THRESHOLD)
                trace = "Crash loop stopped: this clone crashed "
                        + crashes + " times in a row, so MDAuto "
                        + "stopped relaunching it instead of looping "
                        + "on a black screen. Tap Retry to try "
                        + "again.\n\n" + trace;
            i.putExtra(EXTRA_ERROR, trace);
            ctx.startActivity(i);
            if (logCloneId != null)
                CloneLogs.logSync(ctx, logCloneId,
                        CloneLogs.GENERAL,
                        "Clone error screen launched (main "
                                + "process)");
        } catch (Throwable errorScreenError) {
            // v33: never silent. If the error screen itself
            // cannot start (background-start restriction etc.),
            // the host death check shows the report when the
            // clone section is opened; record why here.
            try {
                String id = CloneLogs.boundCloneId();
                if (id != null)
                    CloneLogs.logSync(ctx, id, CloneLogs.CRASH,
                            "Clone error screen could not start: "
                                    + errorScreenError
                                    + " (host death check will "
                                    + "report on clone-section open)");
            } catch (Throwable ignored) {}
        }
        return true;
    }

    // ==================================================================
    // v33: clone crash-handler wrapping + native inventory +
    // host-side silent-death detection
    // ==================================================================

    /** Marker wrapper so we can tell our handler from the
     *  clone's own. Clone apps (Telegram included) install their
     *  own default uncaught handler during Application/activity
     *  onCreate, replacing CrashApp's; a crash after that then
     *  never reached handleCrash and no clone crash log was
     *  written -- one silent-return path. Re-wrap after clone
     *  Application.onCreate and after activity onCreate: our
     *  handler records synchronously and shows the error screen
     *  first; the clone handler is logged, not delegated to
     *  (it typically kills/restarts the process itself). */
    static final class CloneCrashHandler
            implements Thread.UncaughtExceptionHandler {
        private final Context ctx;
        final Thread.UncaughtExceptionHandler previous;
        CloneCrashHandler(Context ctx,
                Thread.UncaughtExceptionHandler previous) {
            this.ctx = ctx;
            this.previous = previous;
        }
        @Override public void uncaughtException(Thread thread,
                                                Throwable error) {
            try {
                CloneLogs.stageBound("crashed",
                        "uncaught-exception " + error);
                diagDump(loaded, "uncaught in "
                        + thread.getName() + ": " + error);
                diagAllThreads("uncaught in "
                        + thread.getName());
            } catch (Throwable ignored) {}
            boolean handled = false;
            try { handled = handleCrash(ctx, error); }
            catch (Throwable ignored) {}
            if (!handled && previous != null
                    && !(previous instanceof CloneCrashHandler)) {
                try {
                    previous.uncaughtException(thread, error);
                    return;
                } catch (Throwable ignored) {}
            }
            Process.killProcess(Process.myPid());
            System.exit(10);
        }
    }

    /** v34 watchdog: clone code (Telegram included) replaces
     *  the default uncaught handler early inside
     *  Application.onCreate; a crash later in the same onCreate
     *  (or on a thread it spawned) then never reached MDAuto
     *  and the process died silently with REASON_CRASH -- the
     *  v33 death inside ApplicationLoaderImpl.onCreate, where
     *  re-wrapping only AFTER onCreate returned was too late.
     *  This daemon re-wraps within ~50 ms whenever the handler
     *  is replaced, for the life of the slot process. */
    private static volatile boolean crashWatchdogStarted;
    static void startCrashHandlerWatchdog(final Context ctx) {
        if (crashWatchdogStarted) return;
        crashWatchdogStarted = true;
        Thread t = new Thread(() -> {
            while (true) {
                try {
                    Thread.UncaughtExceptionHandler current =
                            Thread.getDefaultUncaughtExceptionHandler();
                    if (!(current instanceof CloneCrashHandler))
                        installCloneCrashHandler(ctx,
                                "watchdog re-wrap (clone replaced"
                                        + " the handler)");
                    guardInitialApplication();
                    installMainThreadGuard();
                    Thread.sleep(50);
                } catch (Throwable ignored) {}
            }
        }, "vclone-crash-watchdog");
        t.setDaemon(true);
        t.start();
    }


    private static Handler mainThreadHandler;
    private static java.lang.reflect.Field handlerCallbackField;
    private static boolean mainThreadGuardLogged;

    /**
     * Run guardInitialApplication() on the main thread before
     * every ActivityThread message. The 50 ms watchdog lost
     * the race in the 2026-12-17 code 66 log: FancyApplication
     * replaced mInitialApplication with the real
     * ApplicationLoaderImpl (null base) and the launch
     * transaction crashed 19 ms before the watchdog repaired
     * it. A Handler.Callback on ActivityThread.mH runs before
     * LaunchActivityItem executes, deterministically.
     */
    static void installMainThreadGuard() {
        try {
            if (mainThreadHandler == null) {
                Class<?> atClass = Class.forName(
                        "android.app.ActivityThread");
                java.lang.reflect.Method current = atClass
                        .getDeclaredMethod(
                                "currentActivityThread");
                current.setAccessible(true);
                Object thread = current.invoke(null);
                if (thread == null) return;
                java.lang.reflect.Field hField = atClass
                        .getDeclaredField("mH");
                hField.setAccessible(true);
                Object h = hField.get(thread);
                if (!(h instanceof Handler)) return;
                mainThreadHandler = (Handler) h;
                handlerCallbackField = Handler.class
                        .getDeclaredField("mCallback");
                handlerCallbackField.setAccessible(true);
            }
            Object existing = handlerCallbackField
                    .get(mainThreadHandler);
            if (existing instanceof MainThreadGuardCallback)
                return;
            final Handler.Callback original =
                    existing instanceof Handler.Callback
                            ? (Handler.Callback) existing
                            : null;
            handlerCallbackField.set(mainThreadHandler,
                    new MainThreadGuardCallback(original));
            if (!mainThreadGuardLogged) {
                mainThreadGuardLogged = true;
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "Main-thread initial-application guard "
                                + "installed on ActivityThread"
                                + ".mH");
            }
        } catch (Throwable error) {
            if (!mainThreadGuardLogged) {
                mainThreadGuardLogged = true;
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "Main-thread guard install failed: "
                                + error);
            }
        }
    }

    private static final class MainThreadGuardCallback
            implements Handler.Callback {
        private final Handler.Callback original;

        MainThreadGuardCallback(Handler.Callback original) {
            this.original = original;
        }

        @Override public boolean handleMessage(
                android.os.Message msg) {
            guardInitialApplication();
            return original != null
                    && original.handleMessage(msg);
        }
    }

    private static final java.util.Set<Application>
            delegateLifecycleDone =
            java.util.Collections.synchronizedSet(
                    java.util.Collections.newSetFromMap(
                            new java.util.IdentityHashMap<
                                    Application, Boolean>()));

    private static final java.util.Set<String>
            initialAppGuardLogged =
            java.util.Collections.synchronizedSet(
                    new java.util.HashSet<String>());

    /**
     * The framework reads mInitialApplication.getResources()
     * inside ConfigurationController.handleConfigurationChanged
     * before any instrumentation callback runs. In the
     * 2026-12-17 Telegraph log that Application had a null
     * base context at launch time even though attach had
     * completed, so the slot died with a secondary NPE before
     * newActivity. Keep the initial application's base
     * attached to the clone context, and log once if the
     * guest replaced the initial application object itself.
     */
    static void guardInitialApplication() {
        try {
            Engine e = loaded;
            if (e == null || e.appContext == null) return;
            Application initial =
                    CloneIdentity.currentInitialApplication();
            if (initial == null) return;
            if (e.application != null
                    && initial != e.application
                    && initial.getClass().getClassLoader()
                            == e.classLoader
                    && initialAppGuardLogged.add("replaced:"
                            + initial.getClass().getName()))
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "Initial application object replaced by "
                                + "clone: "
                                + initial.getClass().getName()
                                + " (engine application "
                                + e.application.getClass()
                                        .getName() + ")");
            // Delegate = guest-loaded replacement only; the
            // host CrashApp before the swap is not a delegate
            // and must never be presented in LoadedApk or
            // have its onCreate run by the guard.
            boolean delegate = e.application != null
                    && initial != e.application
                    && initial.getClass().getClassLoader()
                            == e.classLoader;
            if (initial.getBaseContext() == null) {
                // A shell Application (FancyApplication in the
                // 2026-12-17 Telegraph log) replaced the initial
                // application with the real one but never ran
                // its attach/onCreate, so its static
                // applicationContext stayed null and the
                // LaunchActivity constructor died on
                // getSharedPreferences. Complete the delegate
                // lifecycle the framework would have run:
                // attachBaseContext first (it sets mBase via
                // super), repair mBase if the delegate did not,
                // then onCreate once, on the main thread.
                boolean attached = false;
                if (delegate) {
                    try {
                        attachBaseContext(initial,
                                e.appContext);
                        attached = initial.getBaseContext()
                                != null;
                    } catch (Throwable ignored) {}
                }
                if (initial.getBaseContext() == null)
                    setField(initial, ContextWrapper.class,
                            "mBase", e.appContext);
                if (initialAppGuardLogged.add("repaired:"
                        + initial.getClass().getName()))
                    CloneLogs.logBound(CloneLogs.GENERAL,
                            "Initial application base repaired: "
                                    + initial.getClass()
                                            .getName()
                                    + (delegate
                                            ? " (delegate attach"
                                                    + (attached
                                                            ? " ok"
                                                            : " via"
                                                                    + " mBase")
                                                    + ")"
                                            : ""));
            }
            if (delegate) {
                // Activity.getApplication() resolves through
                // LoadedApk.mApplication, which still pointed
                // at the shell Application; LaunchActivity
                // cast it to the real Application class and
                // died with ClassCastException in the
                // 2026-12-17 Telegraph log. Present the
                // delegate everywhere the framework looks.
                try {
                    Class<?> atClass = Class.forName(
                            "android.app.ActivityThread");
                    java.lang.reflect.Method current = atClass
                            .getDeclaredMethod(
                                    "currentActivityThread");
                    current.setAccessible(true);
                    Object thread = current.invoke(null);
                    if (thread != null) {
                        setField(thread, atClass,
                                "mInitialApplication",
                                initial);
                        Object bindData = getField(thread,
                                atClass, "mBoundApplication");
                        if (bindData != null) {
                            Object loadedApk = getField(
                                    bindData,
                                    bindData.getClass(),
                                    "info");
                            if (loadedApk != null)
                                setField(loadedApk,
                                        loadedApk.getClass(),
                                        "mApplication",
                                        initial);
                        }
                    }
                } catch (Throwable ignored) {}
            }
            if (delegate
                    && android.os.Looper.myLooper()
                            == android.os.Looper
                                    .getMainLooper()
                    && delegateLifecycleDone.add(initial)) {
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "Delegate application onCreate: "
                                + initial.getClass().getName());
                try {
                    initial.onCreate();
                    CloneLogs.logBound(CloneLogs.GENERAL,
                            "Delegate application onCreate"
                                    + " done: "
                                    + initial.getClass()
                                            .getName());
                    diagDump(e, "delegate onCreate done");
                } catch (Throwable error) {
                    CloneLogs.logBoundSync(CloneLogs.CRASH,
                            "Delegate application onCreate"
                                    + " threw for "
                                    + initial.getClass()
                                            .getName() + ":\n"
                                    + stackTrace(error));
                }
            }
            if (e.application != null
                    && e.application.getBaseContext() == null)
                setField(e.application, ContextWrapper.class,
                        "mBase", e.appContext);
        } catch (Throwable ignored) {}
    }


    /**
     * Load the guest's native libraries through the guest
     * class loader before Application.onCreate, then let the
     * caller rescan/patch their GOT slots. A library the
     * guest loads itself inside onCreate (libspc-native in
     * the 2026-12-17 Multi Parallel log) runs its native
     * check before any post-onCreate rescan can patch it, so
     * its /proc and path views are the unfiltered host ones.
     * Loading through Runtime.loadLibrary0 with the guest
     * loader registers each library to that loader, so the
     * guest's own System.loadLibrary later is a no-op instead
     * of an "already opened by another class loader" error.
     * Fail-open per library.
     */
    static void preloadGuestNativeLibs(Engine e) {
        try {
            File libDir = new File(e.dir,
                    "lib/" + e.nativeAbi);
            File[] libs = libDir.listFiles();
            if (libs == null || libs.length == 0) return;
            java.util.List<File> sorted =
                    new java.util.ArrayList<File>(
                            java.util.Arrays.asList(libs));
            java.util.Collections.sort(sorted,
                    new java.util.Comparator<File>() {
                        @Override public int compare(File a,
                                File b) {
                            return preloadOrder(a.getName())
                                    - preloadOrder(b.getName());
                        }
                    });
            java.lang.reflect.Method loadLibrary0 = null;
            try {
                loadLibrary0 = Runtime.class
                        .getDeclaredMethod("loadLibrary0",
                                ClassLoader.class, String.class);
                loadLibrary0.setAccessible(true);
            } catch (Throwable error) {
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "Guest native preload unavailable: "
                                + error);
                return;
            }
            int loadedCount = 0;
            int skippedLarge = 0;
            StringBuilder failures = new StringBuilder();
            for (File lib : sorted) {
                String name = lib.getName();
                if (!name.startsWith("lib")
                        || !name.endsWith(".so")) continue;
                // Large app-engine libraries (libtmessages
                // 24 MB, libtwidget 11 MB in the 2026-12-17
                // Telegraph log) expect the Application
                // lifecycle to be running when JNI_OnLoad
                // executes; preloading everything killed the
                // slot process silently during preload and it
                // revived in a loop. The libraries this preload
                // exists for are the small check/armor ones
                // loaded inside onCreate (libspc-native is
                // under 1 MB), so cap preload at 2 MB and log
                // each attempt synchronously: if the process
                // dies in a JNI_OnLoad, the last line names it.
                if (lib.length() > 2L * 1024 * 1024) {
                    skippedLarge++;
                    continue;
                }
                CloneLogs.logBoundSync(CloneLogs.GENERAL,
                        "Guest native preload loading " + name);
                String libName = name.substring(3,
                        name.length() - 3);
                try {
                    loadLibrary0.invoke(Runtime.getRuntime(),
                            e.classLoader, libName);
                    loadedCount++;
                } catch (Throwable error) {
                    Throwable cause = error instanceof
                            java.lang.reflect
                                    .InvocationTargetException
                            ? ((java.lang.reflect
                                    .InvocationTargetException)
                                    error).getCause()
                            : error;
                    if (failures.length() < 600)
                        failures.append(name).append(": ")
                                .append(cause).append("; ");
                }
            }
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Guest native preload before"
                            + " Application.onCreate: "
                            + loadedCount + "/" + sorted.size()
                            + " loaded, " + skippedLarge
                            + " large skipped"
                            + (failures.length() == 0 ? ""
                                    : ", failures: "
                                            + failures));
        } catch (Throwable error) {
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Guest native preload failed open: "
                            + error);
        }
    }

    private static int preloadOrder(String name) {
        if (name.startsWith("libc++")) return 0;
        if (name.startsWith("libstlport")) return 1;
        if (name.startsWith("libgnustl")) return 2;
        return 10;
    }

    static void installCloneCrashHandler(Context ctx, String when) {
        try {
            Thread.UncaughtExceptionHandler current =
                    Thread.getDefaultUncaughtExceptionHandler();
            if (current instanceof CloneCrashHandler) return;
            Thread.setDefaultUncaughtExceptionHandler(
                    new CloneCrashHandler(
                            ctx.getApplicationContext(), current));
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    "Clone crash handler installed (" + when
                            + "); previous handler: "
                            + (current == null ? "none"
                                    : current.getClass().getName()));
        } catch (Throwable error) {
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    "Clone crash handler install failed (" + when
                            + "): " + error);
        }
    }

    /** Native libraries extracted for this clone (name + size),
     *  so a native-load death can be matched against what was
     *  actually present for the device ABI. */
    private static String nativeLibInventory(Engine e) {
        String abi = e.nativeAbi != null && !e.nativeAbi.isEmpty()
                ? e.nativeAbi
                : (Build.SUPPORTED_ABIS.length > 0
                        ? Build.SUPPORTED_ABIS[0] : "arm64-v8a");
        File libDir = new File(e.dir, "lib/" + abi);
        StringBuilder sb = new StringBuilder(
                "Native libs (abi " + abi + ", dir "
                        + libDir.getAbsolutePath() + "):");
        File[] libs = libDir.listFiles();
        if (libs == null || libs.length == 0) {
            sb.append(" NONE EXTRACTED");
            return sb.toString();
        }
        java.util.Arrays.sort(libs, (a, b) -> a.getName()
                .compareTo(b.getName()));
        for (File lib : libs)
            sb.append("\n  ").append(lib.getName()).append(" ")
                    .append(lib.length()).append(" bytes");
        return sb.toString();
    }

    /** Clone .so files already mapped into this process
     *  (/proc/self/maps), proving whether native code loaded
     *  before a given stage. */
    private static String loadedNativeLibs(Engine e) {
        if (e == null) return "Native libs: engine not loaded";
        java.util.Set<String> found =
                new java.util.TreeSet<String>();
        try {
            String maps = readText(new File("/proc/self/maps"));
            for (String line : maps.split("\n")) {
                int slash = line.indexOf('/');
                if (slash < 0) continue;
                String path = line.substring(slash).trim();
                if (path.endsWith(".so")
                        && (path.contains("/virtual/clones/")
                                || path.contains(e.origPkg)))
                    found.add(new File(path).getName());
            }
        } catch (Throwable ignored) {}
        return "Native libs already loaded in slot process: "
                + (found.isEmpty() ? "none from clone dir yet"
                        : found.toString());
    }

    private static String exitReasonName(int reason) {
        switch (reason) {
            case 0: return "REASON_UNKNOWN";
            case 1: return "REASON_EXIT_SELF";
            case 2: return "REASON_SIGNALED";
            case 3: return "REASON_LOW_MEMORY";
            case 4: return "REASON_CRASH";
            case 5: return "REASON_CRASH_NATIVE";
            case 6: return "REASON_ANR";
            case 7: return "REASON_INITIALIZATION_FAILURE";
            case 8: return "REASON_PERMISSION_CHANGE";
            case 9: return "REASON_EXCESSIVE_RESOURCE_USAGE";
            case 10: return "REASON_USER_REQUESTED";
            case 11: return "REASON_USER_STOPPED";
            case 12: return "REASON_DEPENDENCY_DIED";
            case 13: return "REASON_OTHER";
            case 14: return "REASON_FREEZER";
            case 15: return "REASON_PACKAGE_STATE_CHANGE";
            case 16: return "REASON_PACKAGE_UPDATED";
            default: return "REASON_" + reason;
        }
    }

    /**
     * v33 host-side silent-death detection, run from the main
     * process when the clone section / clone logs open. A clone
     * process can die with no Java exception at all (native
     * crash in a .so, system kill, clone handler swallowing the
     * crash): no uncaught handler runs and the user just lands
     * back in MDAuto. The stage breadcrumb (fsynced before each
     * risky step) plus ApplicationExitInfo (API 30+, the
     * system's own record of why each process died) plus the
     * own-uid logcat tail reconstruct exactly where and why.
     * Returns {cloneId, label, summary} for a newly detected
     * death to show on screen, or null. Each death is reported
     * once (breadcrumb state + exit-timestamp marker).
     */

    /** ApplicationExitInfo.getTraceInputStream: the system's
     *  own tombstone for a native crash. The crash logcat
     *  buffer is not readable by an app (crash_dump lines
     *  belong to another uid), so this is the only way the
     *  signal, fault address and backtrace reach the clone
     *  log. Capped, fail-open. */

    // ---- Tombstone protobuf parser (generic wire format) ----
    // Strings extraction lost frame boundaries and the crashing
    // thread (2026-12-17 code 79 log: SIGSEGV SEGV_MAPERR null
    // dereference, but which thread/pc was unknowable). Parse
    // the real fields: signal, fault address, abort message,
    // crashing tid and that thread's backtrace with pc offsets.
    private static final class ProtoReader {
        final byte[] data; int pos; final int end;
        ProtoReader(byte[] d, int off, int len) {
            data = d; pos = off; end = off + len;
        }
        boolean hasNext() { return pos < end; }
        long varint() {
            long result = 0; int shift = 0;
            while (pos < end) {
                int b = data[pos++] & 0xff;
                result |= (long) (b & 0x7f) << shift;
                if ((b & 0x80) == 0) break;
                shift += 7;
                if (shift > 63) break;
            }
            return result;
        }
        int tag() { return (int) varint(); }
        byte[] bytes() {
            int len = (int) varint();
            if (len < 0 || pos + len > end) len = end - pos;
            byte[] out = new byte[len];
            System.arraycopy(data, pos, out, 0, len);
            pos += len;
            return out;
        }
        String string() {
            try { return new String(bytes(), "UTF-8"); }
            catch (Throwable e) { return ""; }
        }
        void skip(int wire) {
            if (wire == 0) varint();
            else if (wire == 1) pos = Math.min(end, pos + 8);
            else if (wire == 2) { int len = (int) varint();
                pos = Math.min(end, pos + Math.max(0, len)); }
            else if (wire == 5) pos = Math.min(end, pos + 4);
            else pos = end;
        }
    }

    private static String parseTombstone(byte[] data) {
        // Generic field dump + heuristic extraction. Field
        // numbers guessed in code 80 were wrong (field 9 was
        // command_line, signal/threads never printed), so
        // dump the real schema and extract by content: the
        // submessage holding SIGSEGV/SEGV_ strings is
        // signal_info; map entries keyed by tid holding a
        // name + frames are threads.
        try {
            StringBuilder out = new StringBuilder();
            out.append("(tombstone protobuf ").append(data.length)
                    .append(" bytes)\n");
            long crashTid = -1;
            java.util.Map<Long, byte[]> threads =
                    new java.util.LinkedHashMap<Long, byte[]>();
            ProtoReader r = new ProtoReader(data, 0, data.length);
            while (r.hasNext()) {
                int tag = r.tag();
                int field = tag >>> 3, wire = tag & 7;
                if (wire == 0) {
                    long value = r.varint();
                    out.append("field ").append(field)
                            .append(" varint=").append(value)
                            .append("\n");
                    if (field == 6) crashTid = value;
                } else if (wire == 2) {
                    byte[] blob = r.bytes();
                    String asString = null;
                    if (blob.length <= 200) {
                        try {
                            String candidate = new String(blob,
                                    "UTF-8");
                            boolean printable = true;
                            for (int i = 0;
                                    i < candidate.length(); i++) {
                                char c = candidate.charAt(i);
                                if (c < 0x20 && c != '\n'
                                        && c != '\t') {
                                    printable = false;
                                    break;
                                }
                            }
                            if (printable) asString = candidate;
                        } catch (Throwable ignored) {}
                    }
                    out.append("field ").append(field)
                            .append(" bytes=").append(blob.length);
                    if (asString != null)
                        out.append(" string=").append(asString);
                    out.append("\n");
                    if (blob.length > 0 && blob.length < 2000) {
                        // Candidate signal_info / cause: dump
                        // subfields when it mentions a signal.
                        String raw = new String(blob, "ISO-8859-1");
                        if (raw.contains("SIG")
                                || raw.contains("SEGV")
                                || raw.contains("abort")) {
                            ProtoReader sr = new ProtoReader(
                                    blob, 0, blob.length);
                            while (sr.hasNext()) {
                                int stag = sr.tag();
                                int sf = stag >>> 3;
                                int sw = stag & 7;
                                if (sw == 0)
                                    out.append("  sub ").append(sf)
                                            .append(" varint=")
                                            .append(sr.varint())
                                            .append("\n");
                                else if (sw == 2) {
                                    byte[] sub = sr.bytes();
                                    out.append("  sub ").append(sf)
                                            .append(" bytes=")
                                            .append(sub.length);
                                    if (sub.length <= 300)
                                        out.append(" string=")
                                                .append(new String(
                                                        sub,
                                                        "UTF-8"));
                                    out.append("\n");
                                } else sr.skip(sw);
                            }
                        }
                    }
                    // Candidate threads map entry: key varint +
                    // value submessage.
                    if (blob.length > 2) {
                        try {
                            ProtoReader er = new ProtoReader(
                                    blob, 0, blob.length);
                            long key = -1;
                            byte[] value = null;
                            boolean shape = true;
                            int seen = 0;
                            while (er.hasNext() && seen < 4) {
                                int etag = er.tag();
                                int ef = etag >>> 3;
                                int ew = etag & 7;
                                seen++;
                                if (ef == 1 && ew == 0)
                                    key = er.varint();
                                else if (ef == 2 && ew == 2)
                                    value = er.bytes();
                                else { shape = false; break; }
                            }
                            if (shape && key > 0 && value != null
                                    && !er.hasNext())
                                threads.put(key, value);
                        } catch (Throwable ignored) {}
                    }
                    if (out.length() > 1200) {
                        out.append("(field dump capped)\n");
                        // Still need threads: keep scanning
                        // without printing.
                        while (r.hasNext()) {
                            int t2 = r.tag();
                            int w2 = t2 & 7;
                            if (w2 == 2) {
                                byte[] blob2 = r.bytes();
                                if (blob2.length > 2) {
                                    try {
                                        ProtoReader er =
                                                new ProtoReader(
                                                        blob2, 0,
                                                        blob2.length);
                                        long key = -1;
                                        byte[] value = null;
                                        boolean shape = true;
                                        int seen = 0;
                                        while (er.hasNext()
                                                && seen < 4) {
                                            int etag = er.tag();
                                            int ef = etag >>> 3;
                                            int ew = etag & 7;
                                            seen++;
                                            if (ef == 1 && ew == 0)
                                                key = er.varint();
                                            else if (ef == 2
                                                    && ew == 2)
                                                value = er.bytes();
                                            else {
                                                shape = false;
                                                break;
                                            }
                                        }
                                        if (shape && key > 0
                                                && value != null
                                                && !er.hasNext())
                                            threads.put(key,
                                                    value);
                                    } catch (Throwable ignored) {}
                                }
                            } else r.skip(w2);
                        }
                        break;
                    }
                } else r.skip(wire);
            }
            out.append("crashingTid=").append(crashTid)
                    .append(" threadsParsed=")
                    .append(threads.size()).append("\n");
            byte[] crashThread = threads.get(crashTid);
            if (crashThread != null) {
                ProtoReader tr = new ProtoReader(crashThread, 0,
                        crashThread.length);
                while (tr.hasNext()) {
                    int tag = tr.tag();
                    int field = tag >>> 3, wire = tag & 7;
                    if (wire == 2) {
                        byte[] blob = tr.bytes();
                        boolean looksFrame = blob.length > 20
                                && new String(blob, "UTF-8")
                                        .contains(".so");
                        if (blob.length <= 120 && !looksFrame) {
                            out.append("threadField ")
                                    .append(field)
                                    .append(" string=")
                                    .append(new String(blob,
                                            "UTF-8"))
                                    .append("\n");
                        } else {
                            // Candidate backtrace frame.
                            ProtoReader fr = new ProtoReader(
                                    blob, 0, blob.length);
                            StringBuilder frame =
                                    new StringBuilder();
                            while (fr.hasNext()) {
                                int ftag = fr.tag();
                                int ff = ftag >>> 3;
                                int fw = ftag & 7;
                                if (fw == 0)
                                    frame.append(" f").append(ff)
                                            .append("=0x")
                                            .append(Long
                                                    .toHexString(
                                                            fr.varint()));
                                else if (fw == 2) {
                                    byte[] sub = fr.bytes();
                                    if (sub.length <= 300)
                                        frame.append(" f")
                                                .append(ff)
                                                .append("=")
                                                .append(new String(
                                                        sub,
                                                        "UTF-8"));
                                    else
                                        frame.append(" f")
                                                .append(ff)
                                                .append(" bytes=")
                                                .append(sub.length);
                                } else fr.skip(fw);
                            }
                            out.append("threadField ")
                                    .append(field)
                                    .append(" frame:")
                                    .append(frame).append("\n");
                        }
                    } else if (wire == 0) {
                        out.append("threadField ").append(field)
                                .append(" varint=")
                                .append(tr.varint()).append("\n");
                    } else tr.skip(wire);
                    if (out.length() > 9000) break;
                }
            }
            return out.toString();
        } catch (Throwable error) {
            return "(tombstone parse failed: " + error + ")\n";
        }
    }

    private static String exitTrace(Object info) {
        if (info == null) return "(no exit record)";
        try {
            Object stream = info.getClass()
                    .getMethod("getTraceInputStream")
                    .invoke(info);
            if (stream == null)
                return "(no trace for this exit)";
            java.io.InputStream in =
                    (java.io.InputStream) stream;
            java.io.ByteArrayOutputStream raw =
                    new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0
                    && raw.size() < 1048576)
                raw.write(buf, 0, n);
            try { in.close(); } catch (Throwable ignored) {}
            byte[] data = raw.toByteArray();
            if (data.length == 0) return "(empty trace)";
            String parsed = parseTombstone(data);
            if (parsed.contains("crashingTid="))
                return parsed;
            // The trace is a binary protobuf tombstone;
            // dumping it as text garbles it and the register
            // dump eats the cap (2026-12-17 log). Extract
            // printable strings and keep the decisive ones:
            // signal, fault, abort message, backtrace frames
            // and library paths.
            StringBuilder out = new StringBuilder();
            out.append("(protobuf tombstone ").append(data.length)
                    .append(" bytes, strings:)\n");
            StringBuilder cur = new StringBuilder();
            java.util.List<String> strings =
                    new java.util.ArrayList<String>();
            for (byte value : data) {
                int c = value & 0xff;
                if (c >= 32 && c < 127) cur.append((char) c);
                else {
                    if (cur.length() >= 4)
                        strings.add(cur.toString());
                    cur.setLength(0);
                }
            }
            if (cur.length() >= 4) strings.add(cur.toString());
            // Decisive strings only, compact: the old 30 KB
            // dump plus 16 KB logcat exceeded the 32 KB crash
            // entry cap and the crash file tail-trim then cut
            // the head, so the abort message never reached the
            // copied log (2026-12-17 code 78 log). Priority
            // lines first, then the first strings of the
            // tombstone (signal/abort/cause live there), then
            // JniAbort/backtrace frames. Hard cap 7000 chars.
            java.util.Set<String> emitted =
                    new java.util.HashSet<String>();
            for (String str : strings) {
                String low = str.toLowerCase(
                        java.util.Locale.US);
                if ((low.contains("jni detected")
                        || low.contains("abort")
                        || low.contains("fault")
                        || low.contains("signal")
                        || low.contains("sigsegv")
                        || low.contains("sigabrt")
                        || low.contains("cause")
                        || low.contains("checkjni")
                        || low.contains("fatal")
                        || low.contains("exception")
                        || low.contains("error"))
                        && emitted.add(str)
                        && out.length() < 3500)
                    out.append("PRIORITY: ").append(str)
                            .append("\n");
            }
            int shown = 0;
            for (String str : strings) {
                if (shown >= 40) break;
                if (emitted.add(str)
                        && out.length() < 5500) {
                    out.append(str).append("\n");
                    shown++;
                }
            }
            for (String str : strings) {
                String low = str.toLowerCase(
                        java.util.Locale.US);
                if ((low.contains("jniabort")
                        || low.contains("callstatic")
                        || low.contains("callobject")
                        || low.contains("callvoid")
                        || low.contains("tmessages")
                        || low.contains("deleted")
                        || low.contains("unreadable"))
                        && emitted.add(str)
                        && out.length() < 7000)
                    out.append(str).append("\n");
            }
            return out.toString();
        } catch (Throwable error) {
            return "(trace unavailable: " + error + ")";
        }
    }

    static String[] checkCloneProcessDeaths(Context ctx) {
        try {
            captureHostPaths(ctx);
            ActivityManager am = (ActivityManager) ctx
                    .getSystemService(Context.ACTIVITY_SERVICE);
            java.util.Set<String> alive =
                    new java.util.HashSet<String>();
            if (am != null) {
                try {
                    List<ActivityManager.RunningAppProcessInfo> procs =
                            am.getRunningAppProcesses();
                    if (procs != null)
                        for (ActivityManager.RunningAppProcessInfo p
                                : procs)
                            if (p.processName != null)
                                alive.add(p.processName);
                } catch (Throwable ignored) {}
            }
            JSONArray reg = loadRegistry(ctx);
            for (int i = 0; i < reg.length(); i++) {
                JSONObject r = reg.optJSONObject(i);
                if (r == null) continue;
                String cloneId = r.optString("clone");
                int slot = r.optInt("slot", -1);
                if (cloneId.isEmpty() || slot < 0) continue;
                String[] stage = CloneLogs.readStage(ctx, cloneId);
                if (stage == null) continue;
                String state = stage[2];
                if ("death-reported".equals(state)
                        || "destroyed".equals(state)
                        || "crashed".equals(state)) continue;
                String procName = ctx.getPackageName() + ":p" + slot;
                if (alive.contains(procName)) continue;
                long stageTime = 0;
                try { stageTime = Long.parseLong(stage[0]); }
                catch (Throwable ignored) {}
                // System exit record for this slot process.
                String exitInfo = null;
                Object exitInfoObj = null;
                long exitTime = 0;
                int exitReason = -1;
                int exitPid = -1;
                if (Build.VERSION.SDK_INT >= 30 && am != null) {
                    try {
                        Method m = am.getClass().getMethod(
                                "getHistoricalProcessExitReasons",
                                String.class, int.class, int.class);
                        List<?> reasons = (List<?>) m.invoke(am,
                                ctx.getPackageName(), 0, 20);
                        if (reasons != null)
                            for (Object info : reasons) {
                                Class<?> c = info.getClass();
                                String pn = String.valueOf(c
                                        .getMethod("getProcessName")
                                        .invoke(info));
                                if (!procName.equals(pn)) continue;
                                long ts = ((Number) c.getMethod(
                                        "getTimestamp")
                                        .invoke(info)).longValue();
                                if (ts < stageTime - 5000) continue;
                                if (ts <= exitTime) continue;
                                exitTime = ts;
                                exitReason = ((Number) c.getMethod(
                                        "getReason").invoke(info))
                                        .intValue();
                                int status = ((Number) c.getMethod(
                                        "getStatus").invoke(info))
                                        .intValue();
                                Object desc = c.getMethod(
                                        "getDescription")
                                        .invoke(info);
                                exitPid = ((Number) c.getMethod(
                                        "getPid").invoke(info))
                                        .intValue();
                                exitInfoObj = info;
                                exitInfo = exitReasonName(exitReason)
                                        + " status=" + status
                                        + " pid=" + exitPid
                                        + " description=" + desc;
                            }
                    } catch (Throwable ignored) {}
                }
                boolean preResume = !"resumed".equals(state);
                boolean crashExit = exitReason == 2
                        || exitReason == 4 || exitReason == 5
                        || exitReason == 6 || exitReason == 7;
                if (!preResume && !crashExit) continue;
                if (preResume && exitInfo == null
                        && System.currentTimeMillis() - stageTime
                                < 4000)
                    continue; // may still be starting
                // Report each exit once.
                File marker = new File(
                        CloneLogs.logDir(ctx, cloneId),
                        "death-reported.txt");
                String markerKey = exitTime + "|" + stage[0];
                try {
                    if (marker.exists() && markerKey.equals(
                            readText(marker).trim()))
                        continue;
                } catch (Throwable ignored) {}
                String label = r.optString("label",
                        r.optString("orig"));
                String summary = "Clone process died silently"
                        + " (no Java crash reached MDAuto).\n"
                        + "Last stage reached: [" + state + "] "
                        + stage[3] + "\n"
                        + "Slot process: " + procName
                        + " pid " + (exitPid > 0 ? exitPid
                                : stage[1]) + "\n"
                        + "System exit record: "
                        + (exitInfo == null
                                ? "unavailable (Android < 11 or "
                                        + "no record)"
                                : exitInfo);
                // The system exit record's pid is authoritative;
                // the stage pid can belong to an earlier launch
                // of the same slot.
                int deadPid = exitPid;
                if (deadPid <= 0) {
                    try {
                        deadPid = Integer.parseInt(stage[1]);
                    } catch (Throwable ignored) {}
                }
                String trace = exitTrace(exitInfoObj);
                String logcat = CloneLogs.captureLogcatFiltered(
                        deadPid, stageTime - 5000L,
                        r.optString("orig"));
                CloneLogs.logSync(ctx, cloneId, CloneLogs.CRASH,
                        summary + "\nExit trace (tombstone):\n"
                                + trace
                                + "\nLogcat (dead pid " + deadPid
                                + ", since stage time):\n"
                                + logcat);
                // The decisive head also goes to GENERAL, the
                // log the user copies, so a crash-file trim can
                // never hide the abort message again.
                String traceHead = trace.length() > 9000
                        ? trace.substring(0, 9000) : trace;
                String logcatHead = logcat.length() > 800
                        ? logcat.substring(0, 800) : logcat;
                CloneLogs.logSync(ctx, cloneId, CloneLogs.GENERAL,
                        "Clone process death detected by host: "
                                + summary.replace("\n", " | ")
                                + "\nExit trace head:\n" + traceHead
                                + "\nLogcat head:\n" + logcatHead);
                try { writeText(marker, markerKey); }
                catch (Throwable ignored) {}
                CloneLogs.markStage(ctx, cloneId,
                        "death-reported", stage[3]);
                recordCloneCrash(ctx, cloneId);
                recordCloneCrash(ctx, "slot" + slot);
                return new String[]{cloneId, label, summary};
            }
        } catch (Throwable ignored) {}
        return null;
    }

    /** Finish and remove this slot's clone task(s) from recents
     *  so a crashed stub activity is not relaunched by the
     *  system. Best effort; the persisted backoff guard in
     *  newActivity is the second line of defence. */
    private static void removeCloneTasks(Context ctx, int slot,
                                         String cloneId) {
        try {
            ActivityManager am = (ActivityManager) ctx
                    .getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return;
            for (ActivityManager.AppTask task : am.getAppTasks()) {
                try {
                    ActivityManager.RecentTaskInfo info =
                            task.getTaskInfo();
                    Intent base = info == null ? null
                            : info.baseIntent;
                    ComponentName comp = base == null ? null
                            : base.getComponent();
                    String cls = comp == null ? ""
                            : comp.getClassName();
                    boolean stubTask = cls.startsWith(
                            "com.mdauto.VirtualClone$Stub")
                            && (base.getStringExtra(EXTRA_CLONE_ID)
                                    == null
                                    || cloneId == null
                                    || cloneId.equals(base
                                            .getStringExtra(
                                                    EXTRA_CLONE_ID)));
                    if (stubTask) task.finishAndRemoveTask();
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
    }

    static String stackTrace(Throwable e) {
        StringWriter sw = new StringWriter();
        e.printStackTrace(new PrintWriter(sw));
        return sw.toString();
    }

    // ==================================================================
    // Engine: one loaded clone per slot process
    // ==================================================================

    /** Collapse duplicate slashes in a presented path
     *  (stored origDataDir values such as
     *  /data/user/0//org.telegram.messenger must present
     *  exactly like the original app's data dir). */
    static String normalizePath(String path) {
        if (path == null) return null;
        return path.replaceAll("/+", "/");
    }


    /**
     * Child-first guest class loader. The guest dex must be
     * searched before the host dex: parent-first delegation
     * resolved guest classes that also exist in MDAuto
     * (androidx.recyclerview) to the host copy and died with
     * NoSuchMethodError, and sharing the same dex Element
     * between two loaders died with InternalError register
     * dex with multiple class loaders (2026-12-17 logs). So:
     * one defining loader for guest classes (this one),
     * guest dex first, host parent only for MDAuto/framework
     * classes the guest does not carry.
     */
    static final class CloneClassLoader
            extends dalvik.system.DexClassLoader {
        CloneClassLoader(String dexPath, String optimizedDir,
                String librarySearchPath, ClassLoader parent) {
            super(dexPath, optimizedDir, librarySearchPath,
                    parent);
        }

        private final java.util.concurrent.ConcurrentHashMap<
                String, Object> classLocks =
                new java.util.concurrent.ConcurrentHashMap<>();

        private Object lockFor(String name) {
            Object lock = classLocks.get(name);
            if (lock == null) {
                Object fresh = new Object();
                lock = classLocks.putIfAbsent(name, fresh);
                if (lock == null) lock = fresh;
            }
            return lock;
        }

        @Override protected Class<?> loadClass(String name,
                boolean resolve) throws ClassNotFoundException {
            // Android ClassLoader has no getClassLoadingLock
            // (code 74 log). Per-name lock instead of one
            // global lock: serializing every guest class load
            // stalls native callbacks and risks deadlock
            // (architecture audit 2026-12-17).
            synchronized (lockFor(name)) {
                Class<?> loaded = findLoadedClass(name);
                if (loaded != null) {
                    if (resolve) resolveClass(loaded);
                    return loaded;
                }
                boolean parentFirst = name.startsWith("java.")
                        || name.startsWith("javax.")
                        || name.startsWith("android.")
                        || name.startsWith("com.android.internal")
                        || name.startsWith("com.mdauto.")
                        || name.startsWith("dalvik.")
                        || name.startsWith("libcore.")
                        || name.startsWith("sun.")
                        || name.startsWith("jdk.");
                if (!parentFirst) {
                    try {
                        Class<?> found = findClass(name);
                        if (resolve) resolveClass(found);
                        return found;
                    } catch (ClassNotFoundException ignored) {}
                }
                return super.loadClass(name, resolve);
            }
        }
    }

    static final class Engine {
        final Context hostCtx;
        final String cloneId;
        final String origPkg;
        final String label;
        Bitmap taskIcon;
        boolean taskIconLoaded;
        boolean settingsPrewarmed;
        /** Original app's own label, as presented to the clone.
         *  The registry label carries the host list suffix
         *  (e.g. "Telegram+") and must not leak into the
         *  clone's task description / application label. */
        final String guestLabel;
        final boolean lite;
        final int slot;
        final File dir;
        final List<String> apkPaths = new ArrayList<String>();
        PackageInfo packageInfo;
        /** Installed original's PackageInfo/ApplicationInfo at load
         *  time (null when the original app is gone; registry
         *  identity fields are the fallback). */
        PackageInfo origInstalledInfo;
        ApplicationInfo origInstalledAi;
        String launcherClass = "";
        String installerPackageName = "";
        /** Data dir as presented to the clone: exactly the
         *  original app's (/data/user/0/<orig>). Physical files
         *  stay isolated under the opaque slot key; functional
         *  Context dirs return the real isolated paths. */
        final String presentedDataDir;
        final String presentedDeviceDataDir;
        int origUid;
        long firstInstallTime;
        long lastUpdateTime;
        File hostExternalFilesDir;
        PackageManager packageManager;
        final Map<String, Integer> componentEnabled =
                new HashMap<String, Integer>();
        int applicationEnabledState =
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT;
        dalvik.system.BaseDexClassLoader classLoader;
        Object frameworkLoadedApk;
        /** ABI of the extracted clone native libs (v34). */
        String nativeAbi = "";
        AssetManager assets;
        Resources resources;
        Application application;
        Object componentFactory;
        CloneContext appContext;
        final Map<String, ActivityInfo> activities =
                new LinkedHashMap<String, ActivityInfo>();
        final Map<String, ServiceInfo> services =
                new LinkedHashMap<String, ServiceInfo>();
        final Map<String, ProviderInfo> providersByAuthority =
                new LinkedHashMap<String, ProviderInfo>();
        final Map<String, ActivityInfo> receivers =
                new LinkedHashMap<String, ActivityInfo>();
        final Map<String, ContentProvider> cloneProviders =
                new HashMap<String, ContentProvider>();
        final Map<String, Service> cloneServices =
                new HashMap<String, Service>();
        final Map<Integer, StubServiceBase> stubServices =
                new HashMap<Integer, StubServiceBase>();
        final Map<String, XmlSharedPreferences> prefsCache =
                new HashMap<String, XmlSharedPreferences>();
        boolean appCreated;

        Engine(Context hostCtx, JSONObject reg) {
            this.hostCtx = hostCtx;
            this.cloneId = reg.optString("clone");
            this.origPkg = reg.optString("orig");
            this.label = reg.optString("label", origPkg);
            String origLabel = reg.optString("origLabel", "");
            this.guestLabel = origLabel.isEmpty()
                    ? this.label : origLabel;
            this.lite = reg.optBoolean("lite", false);
            this.slot = reg.optInt("slot", 0);
            this.dir = cloneDirRaw(hostCtx, cloneId);
            String origData = reg.optString("origDataDir", "");
            this.presentedDataDir = normalizePath(origData.isEmpty()
                    ? "/data/user/0/" + origPkg : origData);
            this.presentedDeviceDataDir =
                    presentedDataDir.startsWith("/data/user/")
                            ? "/data/user_de/"
                                    + presentedDataDir.substring(
                                            "/data/user/".length())
                            : "/data/user_de/0/" + origPkg;
            this.launcherClass = reg.optString("launcher", "");
            this.installerPackageName =
                    reg.optString("installerPackageName", "");
            this.origUid = reg.optInt("origUid", 0);
            this.firstInstallTime =
                    reg.optLong("firstInstallTime", 0);
            this.lastUpdateTime = reg.optLong("lastUpdateTime", 0);
        }

        File sub(String name) {
            File f = new File(dir, name);
            if (!f.exists()) f.mkdirs();
            return f;
        }

        boolean isLiteBlocked(String className) {
            return lite && className != null
                    && (className.startsWith("com.google.android.gms.")
                    || className.startsWith("com.google.firebase.")
                    || className.startsWith(
                            "com.google.android.datatransport."));
        }

        int serviceStubIndex(String className) {
            int i = 0;
            for (String name : services.keySet()) {
                if (name.equals(className))
                    return i % SERVICES_PER_SLOT;
                i++;
            }
            return Math.abs(className.hashCode()) % SERVICES_PER_SLOT;
        }

        int providerStubIndex(String authority) {
            int i = 0;
            for (String auth : providersByAuthority.keySet()) {
                if (auth.equals(authority))
                    return i < PROVIDERS_PER_SLOT ? i
                            : i % PROVIDERS_PER_SLOT;
                i++;
            }
            return 0;
        }

        List<ProviderInfo> providersForStub(int index) {
            List<ProviderInfo> out = new ArrayList<ProviderInfo>();
            int i = 0;
            for (Map.Entry<String, ProviderInfo> e
                    : providersByAuthority.entrySet()) {
                int idx = i < PROVIDERS_PER_SLOT ? i
                        : i % PROVIDERS_PER_SLOT;
                if (idx == index) out.add(e.getValue());
                i++;
            }
            return out;
        }

        /**
         * ApplicationInfo exactly as the installed app presents
         * it (v29): original package/process name, class, theme,
         * icon, label, meta-data, SDK levels and flags from the
         * clone's own manifest; original source/split/native-lib
         * paths when the installed copy is the same version (the
         * copied APK paths otherwise); only the isolated clone
         * data dir and the real process uid are substituted.
         */
        ApplicationInfo spoofedApplicationInfo() {
            ApplicationInfo src = packageInfo.applicationInfo;
            ApplicationInfo ai = new ApplicationInfo(src);
            ai.packageName = origPkg;
            ai.processName = origPkg;
            boolean installedMatches = origInstalledAi != null
                    && origInstalledInfo != null
                    && origInstalledInfo.versionCode
                            == packageInfo.versionCode;
            if (installedMatches
                    && CloneIdentity.fileExists(
                            origInstalledAi.sourceDir)) {
                ai.sourceDir = origInstalledAi.sourceDir;
                ai.publicSourceDir =
                        origInstalledAi.publicSourceDir;
                ai.splitSourceDirs =
                        origInstalledAi.splitSourceDirs;
                ai.splitPublicSourceDirs =
                        origInstalledAi.splitPublicSourceDirs;
                if (Build.VERSION.SDK_INT >= 26)
                    ai.splitNames = origInstalledAi.splitNames;
                if (CloneIdentity.fileExists(
                        origInstalledAi.nativeLibraryDir))
                    ai.nativeLibraryDir =
                            origInstalledAi.nativeLibraryDir;
                // Fields the archive parse does not fill the same
                // way the installed record does.
                for (String field : new String[]{"primaryCpuAbi",
                        "secondaryCpuAbi", "cpuAbiOverride", "seInfo",
                        "sharedLibraryFiles", "category",
                        "compileSdkVersion",
                        "compileSdkVersionCodename",
                        "appComponentFactory", "backupAgentName",
                        "manageSpaceActivityName", "permission",
                        "taskAffinity", "descriptionRes",
                        "compatibleWidthLimitDp",
                        "largestWidthLimitDp",
                        "requiresSmallestWidthDp"}) {
                    try {
                        Object value = getField(origInstalledAi,
                                ApplicationInfo.class, field);
                        if (value != null)
                            setField(ai, ApplicationInfo.class,
                                    field, value);
                    } catch (Throwable ignored) {}
                }
            } else {
                ai.sourceDir = apkPaths.get(0);
                ai.publicSourceDir = apkPaths.get(0);
                if (apkPaths.size() > 1) {
                    ai.splitSourceDirs = apkPaths
                            .subList(1, apkPaths.size())
                            .toArray(new String[0]);
                    ai.splitPublicSourceDirs = ai.splitSourceDirs;
                }
                String abi = Build.SUPPORTED_ABIS.length > 0
                        ? Build.SUPPORTED_ABIS[0] : "arm64-v8a";
                ai.nativeLibraryDir = new File(dir, "lib/" + abi)
                        .getAbsolutePath();
            }
            if (ai.nativeLibraryDir == null) {
                String abi = Build.SUPPORTED_ABIS.length > 0
                        ? Build.SUPPORTED_ABIS[0] : "arm64-v8a";
                ai.nativeLibraryDir = new File(dir, "lib/" + abi)
                        .getAbsolutePath();
            }
            // Functional identity must be internally consistent:
            // ApplicationInfo.uid is the real process uid and
            // dataDir is the real isolated directory the process
            // can open. Presenting the installed guest uid and
            // /data/user/0/<guest> while running as the host uid
            // made guest code fail on its own data path (the
            // Instagram lib-compressed mkdir crash) and made
            // every uid/package pair the guest could observe
            // contradict Process.myUid(). The reference engines
            // likewise expose the container uid and a real
            // container data dir; the guest package, version,
            // components and signing certificate remain the
            // guest's own.
            if (installedMatches) {
                ai.flags = origInstalledAi.flags;
                ai.enabled = origInstalledAi.enabled;
            } else {
                ai.enabled = true;
            }
            ai.uid = Process.myUid();
            ai.dataDir = dir.getAbsolutePath();
            ai.deviceProtectedDataDir =
                    sub("device_protected").getAbsolutePath();
            try {
                setField(ai, ApplicationInfo.class,
                        "credentialProtectedDataDir",
                        dir.getAbsolutePath());
            } catch (Throwable ignored) {}
            ai.flags |= ApplicationInfo.FLAG_HAS_CODE
                    | ApplicationInfo.FLAG_INSTALLED;
            ai.flags &= ~ApplicationInfo.FLAG_STOPPED;
            return ai;
        }
    }

    /**
     * Load (once per slot process) the clone assigned to this slot:
     * DexClassLoader over the copied APK(s), clone resources,
     * clone Application + providers, then Application.onCreate.
     * Must complete on the main thread; calls from other threads
     * are marshalled there.
     */
    static Engine ensureLoaded(final Context ctx, String cloneIdHint)
            throws CloneLoadException {
        final String hint = resolveCloneId(ctx, cloneIdHint);
        cloneIdHint = hint;
        if (loaded != null) {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                try {
                    Thread.currentThread().setContextClassLoader(
                            loaded.classLoader);
                } catch (Throwable ignored) {}
            }
            if (cloneIdHint != null
                    && !cloneIdHint.equals(loaded.cloneId))
                throw new CloneLoadException(
                        "Slot :p" + loaded.slot + " is busy running "
                                + loaded.label + " ("
                                + loaded.origPkg + ")",
                        null, true);
            return loaded;
        }
        if (loadFailure != null)
            throw new CloneLoadException("Clone failed to load earlier "
                    + "in this process", loadFailure, false);
        if (Looper.myLooper() != Looper.getMainLooper()) {
            final CountDownLatch latch = new CountDownLatch(1);
            final CloneLoadException[] error = new CloneLoadException[1];
            new Handler(Looper.getMainLooper()).post(() -> {
                try { ensureLoaded(ctx, hint); }
                catch (CloneLoadException e) { error[0] = e; }
                latch.countDown();
            });
            try { latch.await(60, TimeUnit.SECONDS); }
            catch (InterruptedException ignored) {}
            if (error[0] != null) throw error[0];
            if (loaded != null) return loaded;
            throw new CloneLoadException("Clone load timed out",
                    null, false);
        }
        synchronized (VirtualClone.class) {
            if (loaded != null) return loaded;
            try {
                loaded = loadEngine(ctx.getApplicationContext(),
                        cloneIdHint);
                return loaded;
            } catch (CloneLoadException e) {
                loadFailure = e;
                if (cloneIdHint != null)
                    recordCloneCrash(ctx, cloneIdHint);
                int failedSlot = processSlot(ctx);
                if (failedSlot >= 0)
                    recordCloneCrash(ctx, "slot" + failedSlot);
                if (cloneIdHint != null)
                    CloneLogs.logSync(ctx, cloneIdHint,
                            CloneLogs.CRASH,
                            "Clone load failed: " + e + "\n"
                                    + stackTrace(e));
                throw e;
            } catch (Throwable e) {
                loadFailure = e;
                if (cloneIdHint != null)
                    recordCloneCrash(ctx, cloneIdHint);
                int failedSlot = processSlot(ctx);
                if (failedSlot >= 0)
                    recordCloneCrash(ctx, "slot" + failedSlot);
                if (cloneIdHint != null)
                    CloneLogs.logSync(ctx, cloneIdHint,
                            CloneLogs.CRASH,
                            "Clone load failed: " + e + "\n"
                                    + stackTrace(e));
                throw new CloneLoadException(
                        "Cannot load clone: " + e, e, false);
            }
        }
    }

    /** v34 presented-vs-physical environment, logged before
     *  clone code runs so a death inside Application.onCreate
     *  can be matched against exactly what the clone saw:
     *  identity fields are the original's unchanged; functional
     *  dirs are the isolated physical paths. */
    private static String environmentReport(Engine e) {
        ApplicationInfo ai = e.spoofedApplicationInfo();
        StringBuilder sb = new StringBuilder(
                "Clone environment (presented identity = original,"
                        + " functional dirs = isolated):");
        sb.append("\n  package=").append(ai.packageName)
                .append(" processName=").append(ai.processName)
                .append(" version=").append(e.packageInfo.versionName)
                .append(" (").append(e.packageInfo.versionCode)
                .append(")");
        sb.append("\n  sourceDir=").append(ai.sourceDir);
        sb.append("\n  splitSourceDirs=")
                .append(ai.splitSourceDirs == null ? "none"
                        : java.util.Arrays.toString(
                                ai.splitSourceDirs));
        sb.append("\n  nativeLibraryDir(presented)=")
                .append(ai.nativeLibraryDir)
                .append("\n  native lib dir(functional)=")
                .append(new File(e.dir, "lib/" + e.nativeAbi)
                        .getAbsolutePath());
        sb.append("\n  dataDir(presented)=").append(ai.dataDir)
                .append("\n  data dir(functional)=")
                .append(e.dir.getAbsolutePath());
        sb.append("\n  files=").append(e.sub("files"))
                .append("\n  cache=").append(e.sub("cache"))
                .append("\n  code_cache=")
                .append(e.sub("code_cache"));
        try {
            CloneContext probe = new CloneContext(e, e.hostCtx);
            sb.append("\n  externalFiles=")
                    .append(probe.getExternalFilesDir(null))
                    .append("\n  externalCache=")
                    .append(probe.getExternalCacheDir());
        } catch (Throwable ignored) {}
        sb.append("\n  real slot process=")
                .append(realProcessNameCache)
                .append(" presented process=")
                .append(ai.processName)
                .append(" uid=").append(Process.myUid())
                .append(" targetSdk=").append(ai.targetSdkVersion)
                .append(" minSdk=").append(ai.minSdkVersion);
        return sb.toString();
    }


    /** Real Android instantiates the guest AppComponentFactory
     *  (API 28+) before the Application and routes component
     *  creation through it; AndroidX CoreComponentFactory and
     *  packer shells hook exactly there. Bypassing it silently
     *  drops guest instantiation logic (audit P2.2). Use the
     *  factory when declared, reflection only (host compile
     *  SDK), fail-open to direct instantiation with the real
     *  error logged. */
    private static Application instantiateGuestApplication(
            Engine e, Class<?> clazz, String appClass)
            throws Exception {
        String factoryName = null;
        try {
            factoryName = e.packageInfo.applicationInfo
                    .appComponentFactory;
        } catch (Throwable ignored) {}
        if (factoryName != null && !factoryName.isEmpty()
                && !"android.app.AppComponentFactory"
                        .equals(factoryName)) {
            try {
                Class<?> factoryClass = e.classLoader
                        .loadClass(factoryName);
                Object factory = factoryClass.newInstance();
                e.componentFactory = factory;
                java.lang.reflect.Method instantiate =
                        factoryClass.getMethod(
                                "instantiateApplication",
                                ClassLoader.class, String.class);
                Application app = (Application) instantiate
                        .invoke(factory, e.classLoader, appClass);
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "Guest AppComponentFactory used: "
                                + factoryName);
                if (app != null) return app;
            } catch (Throwable factoryError) {
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "Guest AppComponentFactory " + factoryName
                                + " failed, direct instantiate: "
                                + factoryError);
            }
        }
        return (Application) clazz.newInstance();
    }


    /**
     * DO/VirtualApp-style guest loading (user directive
     * 2026-12-17, other-AI analysis): let the framework build
     * a real LoadedApk for the guest ApplicationInfo via
     * ActivityThread.getPackageInfoNoCheck and use the
     * framework-created class loader, instead of a hand-made
     * DexClassLoader. Native library loading and JNI_OnLoad
     * FindClass then resolve through the same loader the
     * framework associates with the guest package, which is
     * the suspected root of mid==null for tgnet callbacks.
     * Physical paths (copied APKs, slot native lib dir, slot
     * data dir) go into the ApplicationInfo the framework
     * sees; presented identity stays in spoofedApplicationInfo.
     * The framework loader is reparented to boot so guest
     * classes colliding with host androidx copies resolve to
     * the guest dex, as child-first did. Any failure falls
     * back to CloneClassLoader and is logged.
     */
    private static dalvik.system.BaseDexClassLoader
            frameworkGuestLoader(Engine e, Context ctx,
                    String abi) {
        try {
            ApplicationInfo ai =
                    new ApplicationInfo(e.spoofedApplicationInfo());
            ai.packageName = e.origPkg;
            ai.sourceDir = e.apkPaths.get(0);
            ai.publicSourceDir = e.apkPaths.get(0);
            if (e.apkPaths.size() > 1) {
                ai.splitSourceDirs = e.apkPaths.subList(1,
                        e.apkPaths.size()).toArray(new String[0]);
                ai.splitPublicSourceDirs = ai.splitSourceDirs;
            }
            ai.nativeLibraryDir = new File(e.dir,
                    "lib/" + abi).getAbsolutePath();
            ai.dataDir = e.dir.getAbsolutePath();
            ai.deviceProtectedDataDir = ai.dataDir;
            Class<?> atClass = Class.forName(
                    "android.app.ActivityThread");
            Object at = atClass.getMethod(
                    "currentActivityThread").invoke(null);
            Object compat = null;
            try {
                compat = Class.forName(
                        "android.content.res.CompatibilityInfo")
                        .getDeclaredConstructor().newInstance();
            } catch (Throwable ignored) {}
            java.lang.reflect.Method getInfo = null;
            for (java.lang.reflect.Method m
                    : atClass.getDeclaredMethods()) {
                if (m.getName().equals("getPackageInfoNoCheck")
                        && m.getParameterCount() == 2) {
                    getInfo = m;
                    break;
                }
            }
            if (getInfo == null) return null;
            getInfo.setAccessible(true);
            Object loadedApk = getInfo.invoke(at, ai, compat);
            if (loadedApk == null) return null;
            java.lang.reflect.Method getLoader =
                    loadedApk.getClass().getMethod("getClassLoader");
            Object loader = getLoader.invoke(loadedApk);
            if (!(loader instanceof
                    dalvik.system.BaseDexClassLoader))
                return null;
            dalvik.system.BaseDexClassLoader frameworkLoader =
                    (dalvik.system.BaseDexClassLoader) loader;
            // Framework loader parent-first resolves colliding
            // guest classes to host copies, and reparenting it
            // to boot broke host stub provider instantiation
            // through LoadedApk.mClassLoader (code 88 log:
            // StubProv0_6 ClassNotFound). Install our
            // child-first loader (parent = host, so com.mdauto
            // stubs resolve) into the real framework LoadedApk.
            StringBuilder dexPath = new StringBuilder();
            for (String path : e.apkPaths) {
                if (dexPath.length() > 0) dexPath.append(':');
                dexPath.append(path);
            }
            dalvik.system.BaseDexClassLoader guestLoader =
                    new CloneClassLoader(dexPath.toString(),
                            e.sub("odex").getAbsolutePath(),
                            nativeSearchPath(e, abi),
                            ctx.getClassLoader());
            boolean reparented = false;
            try {
                java.lang.reflect.Field mLoader =
                        loadedApk.getClass().getDeclaredField(
                                "mClassLoader");
                mLoader.setAccessible(true);
                mLoader.set(loadedApk, guestLoader);
                reparented = mLoader.get(loadedApk)
                        == guestLoader;
            } catch (Throwable ignored) {}
            e.frameworkLoadedApk = loadedApk;
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    "Guest loader: framework LoadedApk "
                            + loadedApk.getClass().getName()
                            + " loader=" + guestLoader
                            + " installedInLoadedApk=" + reparented + " frameworkLoader=" + frameworkLoader
                            + " nativeLibraryDir="
                            + ai.nativeLibraryDir);
            return guestLoader;
        } catch (Throwable error) {
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    "Guest loader: framework LoadedApk failed: "
                            + error);
            return null;
        }
    }


    /**
     * Other-AI hypothesis test (2026-12-17): tgnet registrar
     * exits midway when a GetStaticMethodID lookup fails
     * during JNI_OnLoad, leaving later mids null while
     * RegisterNatives already bound native_init; ART caches
     * the failure. Force ConnectionsManager <clinit> after
     * attach/providers and before Application.onCreate, and
     * re-run loadLibrary0 after onCreate, logging both.
     */
    /** Firebase state at the exact lifecycle points where the
     *  guest later dereferences RemoteConfig (code 99 log:
     *  LaunchActivity NPE in remoteconfig aux.i/j while
     *  FirebaseInitProvider had been created). Log-only. */
    private static void diagFirebase(Engine e, String where) {
        try {
            Class<?> appCls = Class.forName(
                    "com.google.firebase.FirebaseApp", false,
                    e.classLoader);
            java.lang.reflect.Method getApps =
                    appCls.getMethod("getApps", Context.class);
            Object apps = getApps.invoke(null,
                    e.appContext != null ? e.appContext
                            : e.hostCtx);
            StringBuilder sb = new StringBuilder(
                    "diagFirebase " + where + " apps=");
            if (apps instanceof java.util.List) {
                java.util.List<?> list =
                        (java.util.List<?>) apps;
                sb.append(list.size());
                for (Object app : list) {
                    try {
                        Object name = appCls.getMethod("getName")
                                .invoke(app);
                        Object options = appCls
                                .getMethod("getOptions")
                                .invoke(app);
                        Object appId = options.getClass()
                                .getMethod("getApplicationId")
                                .invoke(options);
                        Object project = options.getClass()
                                .getMethod("getProjectId")
                                .invoke(options);
                        sb.append(" [").append(name)
                                .append(" appId=").append(appId)
                                .append(" project=")
                                .append(project).append("]");
                    } catch (Throwable inner) {
                        sb.append(" [unreadable: ")
                                .append(inner).append("]");
                    }
                }
            } else {
                sb.append(apps);
            }
            try {
                Class<?> rcCls = Class.forName(
                        "com.google.firebase.remoteconfig"
                                + ".FirebaseRemoteConfig",
                        false, e.classLoader);
                Object rc = rcCls.getMethod("getInstance")
                        .invoke(null);
                sb.append(" remoteConfig=")
                        .append(rc == null ? "null"
                                : rc.getClass().getName());
            } catch (Throwable rcError) {
                Throwable cause = rcError instanceof
                        java.lang.reflect
                                .InvocationTargetException
                        ? ((java.lang.reflect
                                .InvocationTargetException)
                                rcError).getCause() : rcError;
                sb.append(" remoteConfigError=").append(cause);
            }
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    sb.toString());
        } catch (ClassNotFoundException noFirebase) {
            // Guest without Firebase: nothing to report.
        } catch (Throwable error) {
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    "diagFirebase " + where + " failed: "
                            + error);
        }
    }

    private static void diagJniOnLoad(Engine e, String where) {
        // Faithful clone process identity: guest libraries
        // read /proc/self/cmdline and must see the guest
        // process name, exactly as in a real install / DO.
        try {
            android.os.Process.class
                    .getMethod("setArgV0", String.class)
                    .invoke(null, e.origPkg);
            byte[] buf = new byte[256];
            int n = new java.io.FileInputStream(
                    "/proc/self/cmdline").read(buf);
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    "diagJniOnLoad " + where + " cmdline="
                            + new String(buf, 0,
                                    Math.max(0, n), "UTF-8")
                                    .replace('\0', ' '));
        } catch (Throwable t) {
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    "diagJniOnLoad " + where
                            + " setArgV0 FAIL: " + t);
        }
        try {
            Class.forName(
                    "org.telegram.tgnet.ConnectionsManager",
                    true, e.classLoader);
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    "diagJniOnLoad " + where + " clinit OK");
        } catch (Throwable t) {
            if (t instanceof ClassNotFoundException) return;
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    "diagJniOnLoad " + where + " clinit FAIL: "
                            + stackTrace(t));
        }
        try {
            Class<?> cm = Class.forName(
                    "org.telegram.tgnet.ConnectionsManager",
                    false, e.classLoader);
            String[][] callbacks = {
                {"onRequestClear", "(IIZ)V"},
                {"onRequestComplete",
                        "(IIJILjava/lang/String;IJJI)V"},
                {"onRequestWriteToSocket", "(II)V"},
                {"onRequestQuickAck", "(II)V"},
                {"onUnparsedMessageReceived", "(JIJ)V"},
                {"onUpdate", "(I)V"},
                {"onSessionCreated", "(I)V"},
                {"onLogout", "(I)V"},
                {"onConnectionStateChanged", "(II)V"},
                {"onInternalPushReceived", "(I)V"},
                {"onUpdateConfig", "(JI)V"},
                {"onBytesSent", "(III)V"},
                {"onBytesReceived", "(III)V"},
                {"onRequestNewServerIpAndPort", "(II)V"},
                {"onProxyError", "()V"},
                {"getHostByName", "(Ljava/lang/String;JLjava/lang/String;)V"},
                {"getInitFlags", "()I"},
                {"onPremiumFloodWait", "(IIZ)V"},
                {"onIntegrityCheckClassic",
                        "(IILjava/lang/String;"
                                + "Ljava/lang/String;)V"},
                {"onCaptchaCheck",
                        "(IIILjava/lang/String;"
                                + "Ljava/lang/String;)V"},
                {"onCaptchaCheck",
                        "(IILjava/lang/String;"
                                + "Ljava/lang/String;)V"},
                {"onInstanceRemoved", "(I)V"},
            };
            StringBuilder methods = new StringBuilder(
                    "diagJniOnLoad " + where + " CMmethods:");
            for (java.lang.reflect.Method mm
                    : cm.getDeclaredMethods()) {
                String n = mm.getName();
                if (n.startsWith("on")
                        || n.equals("getHostByName")
                        || n.equals("getInitFlags"))
                    methods.append(" ").append(n)
                            .append(" static=")
                            .append(java.lang.reflect.Modifier
                                    .isStatic(mm.getModifiers()))
                            .append(" [").append(mm).append("]");
            }
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    methods.toString());
            for (String c : new String[]{
                    "org.telegram.tgnet.NativeByteBuffer",
                    "org.telegram.tgnet.RequestTimeDelegate"}) {
                try {
                    Class.forName(c, false, e.classLoader);
                    CloneLogs.logBoundSync(CloneLogs.GENERAL,
                            "diagJniOnLoad " + where
                                    + " FindClass ok " + c);
                } catch (Throwable t) {
                    CloneLogs.logBoundSync(CloneLogs.GENERAL,
                            "diagJniOnLoad " + where
                                    + " FindClass FAIL " + c
                                    + " " + t);
                }
            }
            StringBuilder probe = new StringBuilder(
                    "diagJniOnLoad " + where + " callbacks:");
            for (String[] cb : callbacks)
                probe.append(" ").append(cb[0]).append("=")
                        .append(CloneV39.probeMethod(cm,
                                cb[0], cb[1]));
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    probe.toString());
        } catch (Throwable ignored) {}
        CloneLogs.logBoundSync(CloneLogs.GENERAL,
                "diagJniOnLoad " + where + " apkPaths="
                        + e.apkPaths);
        boolean traced = JniTrace.start();
        try {
            java.lang.reflect.Method m = Runtime.class
                    .getDeclaredMethod("loadLibrary0",
                            ClassLoader.class, String.class);
            m.setAccessible(true);
            m.invoke(Runtime.getRuntime(), e.classLoader,
                    "tmessages.49");
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    "diagJniOnLoad " + where
                            + " loadLibrary0 OK");
        } catch (Throwable t) {
            Throwable c = t instanceof
                    java.lang.reflect.InvocationTargetException
                    ? t.getCause() : t;
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    "diagJniOnLoad " + where
                            + " loadLibrary0 FAIL: " + c);
        } finally {
            JniTrace.stop();
            if (traced) CloneLogs.logBoundSync(
                    CloneLogs.GENERAL,
                    "jnitrace " + where + ":\n"
                            + JniTrace.drain());
        }
    }

    private static Engine loadEngine(Context ctx, String cloneIdHint)
            throws Exception {
        int slot = processSlot(ctx);
        JSONObject reg = cloneIdHint != null
                ? findRegistry(ctx, cloneIdHint)
                : findRegistryBySlot(ctx, slot);
        if (reg == null)
            throw new CloneLoadException(
                    "No clone registered for slot :p" + slot,
                    null, false);
        captureHostPaths(ctx);
        Engine e = new Engine(ctx, reg);
        // Guest process identity from the very start, before
        // any guest class/library can load: /proc/self/cmdline
        // must read as the guest package, as in a real install.
        try {
            android.os.Process.class
                    .getMethod("setArgV0", String.class)
                    .invoke(null, e.origPkg);
        } catch (Throwable ignored) {}
        try { e.hostExternalFilesDir = ctx.getExternalFilesDir(null); }
        catch (Throwable ignored) {}
        CloneLogs.bindCloneProcess(ctx, e.cloneId);
        CloneLogs.bindVerboseInfo(e.slot, e.origPkg, e.apkPaths);
        CloneLogs.logBound(CloneLogs.GENERAL, "Loading clone "
                + e.label + " (" + e.origPkg + ") in slot process :p"
                + e.slot + "; internet "
                + (CloneLogs.isInternetEnabled(ctx, e.cloneId)
                        ? "ON" : "OFF"));
        CloneLogs.logBound(CloneLogs.LIFECYCLE,
                "Engine load started for " + e.origPkg);
        CloneLogs.stageBoundFast("launching",
                "engine-load-start " + e.origPkg);
        File apkDir = new File(e.dir, "apk");
        File base = new File(apkDir, "base.apk");
        if (!base.exists())
            throw new CloneLoadException(
                    "Virtual APK copy missing for " + e.origPkg,
                    null, false);
        e.apkPaths.add(base.getAbsolutePath());
        // Prefer the exact file list persisted at virtual-install
        // time (base + splits in copy order). Clones registered by
        // older versions have no apkFiles entry: fall back to a
        // directory scan sorted by numeric split index, so
        // split_2 loads before split_10 (plain string sort would
        // order split_1, split_10, split_2, ... and could overlay
        // split resources in the wrong order).
        JSONArray apkFiles = reg.optJSONArray("apkFiles");
        boolean fromRegistry = false;
        if (apkFiles != null && apkFiles.length() > 1) {
            List<String> listed = new ArrayList<String>();
            boolean allExist = true;
            for (int i = 1; i < apkFiles.length(); i++) {
                File f = new File(apkDir, apkFiles.optString(i));
                if (!f.exists()) { allExist = false; break; }
                listed.add(f.getAbsolutePath());
            }
            if (allExist) {
                e.apkPaths.addAll(listed);
                fromRegistry = true;
            }
        }
        if (!fromRegistry) {
            File[] files = apkDir.listFiles();
            if (files != null) {
                List<File> splits = new ArrayList<File>();
                for (File f : files)
                    if (f.getName().startsWith("split_")
                            && f.getName().endsWith(".apk"))
                        splits.add(f);
                Collections.sort(splits, (a, b) -> {
                    int ia = splitIndex(a.getName());
                    int ib = splitIndex(b.getName());
                    return ia != ib ? ia - ib
                            : a.getName().compareTo(b.getName());
                });
                for (File f : splits)
                    e.apkPaths.add(f.getAbsolutePath());
            }
        }
        StringBuilder apkDiag = new StringBuilder("Clone APKs ("
                + e.apkPaths.size() + ", "
                + (fromRegistry ? "registry order"
                        : "directory scan") + "):");
        for (String p : e.apkPaths)
            apkDiag.append("\n  ").append(new File(p).getName())
                    .append(" ").append(new File(p).length())
                    .append(" bytes");
        CloneLogs.logBound(CloneLogs.GENERAL, apkDiag.toString());
        e.packageInfo = parseArchiveAll(ctx.getPackageManager(),
                e.apkPaths);
        // Installed original's specifications (before any identity
        // proxy is installed): install/update times, installer,
        // uid, source/native-lib paths, signatures.
        try {
            e.origInstalledInfo = ctx.getPackageManager()
                    .getPackageInfo(e.origPkg,
                            PackageManager.GET_SIGNATURES
                                    | PackageManager
                                            .GET_PERMISSIONS
                                    | (Build.VERSION.SDK_INT >= 28
                                            ? PackageManager
                                                    .GET_SIGNING_CERTIFICATES
                                            : 0));
            e.origInstalledAi =
                    e.origInstalledInfo.applicationInfo;
            if (e.origInstalledAi != null)
                e.origUid = e.origInstalledAi.uid;
            e.firstInstallTime =
                    e.origInstalledInfo.firstInstallTime;
            e.lastUpdateTime = e.origInstalledInfo.lastUpdateTime;
            try {
                String installer = ctx.getPackageManager()
                        .getInstallerPackageName(e.origPkg);
                if (installer != null)
                    e.installerPackageName = installer;
            } catch (Throwable ignored) {}
        } catch (Throwable notInstalled) {
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Original app " + e.origPkg + " not installed; "
                            + "clone presents registry identity "
                            + "specs");
        }
        if (e.packageInfo.activities != null)
            for (ActivityInfo a : e.packageInfo.activities)
                e.activities.put(a.name, a);
        if (e.packageInfo.services != null)
            for (ServiceInfo s : e.packageInfo.services)
                e.services.put(s.name, s);
        if (e.packageInfo.providers != null)
            for (ProviderInfo p : e.packageInfo.providers) {
                if (p.authority == null) continue;
                for (String auth : p.authority.split(";"))
                    e.providersByAuthority.put(auth.trim(), p);
            }
        if (e.packageInfo.receivers != null)
            for (ActivityInfo r : e.packageInfo.receivers)
                e.receivers.put(r.name, r);

        // Isolate WebView data per clone before any WebView exists.
        if (Build.VERSION.SDK_INT >= 28) {
            try {
                android.webkit.WebView.setDataDirectorySuffix(
                        "vclone_" + sanitize(e.cloneId));
            } catch (Throwable ignored) {}
        }

        // v34: verify/repair extracted native libs and prepare
        // the isolated dir tree BEFORE any clone code runs, then
        // DexClassLoader over copied APK(s) with a native search
        // path covering the clone lib dir, the presented
        // original nativeLibraryDir and the isolated
        // files/cache/code_cache dirs (see nativeSearchPath).
        prepareCloneDirs(e);
        CloneLogs.stageBoundFast("launching", "native-libs-verify");
        String abi = ensureNativeLibs(e);
        e.nativeAbi = abi;
        String searchPath = nativeSearchPath(e, abi);
        CloneLogs.logBoundSync(CloneLogs.GENERAL,
                "Native search path: " + searchPath);
        // v39: native path redirection setup (env + symlink
        // farm always; own PLT/GOT redirect library only when
        // enabled per clone) BEFORE any clone code or native
        // library loads.
        CloneV39.installNativePaths(e);
        StringBuilder dexPath = new StringBuilder();
        for (String p : e.apkPaths) {
            if (dexPath.length() > 0) dexPath.append(':');
            dexPath.append(p);
        }
        e.classLoader = frameworkGuestLoader(e, ctx, abi);
        if (e.classLoader == null) {
            e.classLoader = new CloneClassLoader(
                    dexPath.toString(),
                    e.sub("odex").getAbsolutePath(),
                    searchPath,
                    ctx.getClassLoader());
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    "Guest loader: CloneClassLoader fallback");
        }
        CloneLogs.logBoundSync(CloneLogs.GENERAL,
                nativeLibInventory(e));
        CloneLogs.stageBoundFast("launching", "dex-classloader-created");

        // Clone libraries using ServiceLoader / TCCL must see the
        // clone classloader, not MDAuto's.
        try {
            Thread.currentThread().setContextClassLoader(
                    e.classLoader);
        } catch (Throwable ignored) {}

        // Resources: AssetManager over the copied APK(s), base
        // first then every split, so split resources.arsc entries
        // (density/language/feature splits) merge into one table
        // under the clone's own 0x7f package id.
        e.assets = createAssetManager(e.apkPaths);
        Resources hostRes = ctx.getResources();
        e.resources = new Resources(e.assets,
                hostRes.getDisplayMetrics(),
                new Configuration(hostRes.getConfiguration()));
        logResourceDiagnostics(e);
        // Point the host LoadedApk at the clone APK(s) in this
        // slot process (best effort). Framework-created contexts
        // for stub activities/services/providers then resolve
        // clone resources from the start, including the base
        // context handed to a clone activity's attachBaseContext.
        // Package name, class loader and application object stay
        // the host's, so system calls keep MDAuto's identity and
        // stub classes still load. The activity fixup below does
        // not depend on this succeeding.
        // v29 identity layer, installed before the clone
        // Application/providers are created so clone code sees its
        // original package and specifications from the first line:
        // dex merge for framework class loading, clone
        // PackageManager, IPackageManager/IActivityManager binder
        // proxies and process-name presentation.
        // v31 order: binder proxies FIRST, before the LoadedApk /
        // context identity swap, so every framework system call
        // made from this point on already carries the host
        // calling package (see CloneIdentity).
        CloneIdentity.mergeDexElements(e);
        e.packageManager = new CloneIdentity.ClonePackageManager(e,
                ctx.getPackageManager());
        CloneIdentity.installBinderProxies(e);
        // v32: acquire/wrap the Settings provider and fill the
        // framework Settings cache through the HOST context
        // before the identity swap, and wrap any external
        // providers already cached in ActivityThread, so the
        // attach-time PhoneWindow Settings query cannot reach
        // SettingsProvider with the original package as calling
        // package against MDAuto's uid.
        CloneIdentity.prewarmSettingsProvider(e);
        CloneIdentity.wrapCachedExternalProviders(e);
        CloneIdentity.swapProcessNamePresentation(e);
        swapHostLoadedApkResources(e);
        CloneLogs.stageBoundFast("launching",
                "identity-and-provider-proxies-installed");
        CloneLogs.logBound(CloneLogs.GENERAL,
                CloneIdentity.identityReport(e));
        // v34: crash handler + watchdog BEFORE any clone code
        // (Application static init, providers, onCreate) runs.
        installCloneCrashHandler(ctx, "before clone Application");
        installMainThreadGuard();
        startCrashHandlerWatchdog(ctx);
        CloneLogs.logBoundSync(CloneLogs.GENERAL,
                environmentReport(e));
        diagDump(e, "after identity install");
        // GOT-patch guest libraries before any guest Java code
        // (Application static init / providers / onCreate) can
        // load one: JNI_OnLoad must already see the presented
        // process/APK identity (code 99 log).
        CloneV39.preloadPatchGuestLibs(e);

        // Application.
        String appClass = e.packageInfo.applicationInfo.className;
        if (appClass == null || appClass.isEmpty())
            appClass = "android.app.Application";
        CloneLogs.stageBoundFast("launching",
                "application-loadClass " + appClass
                        + " (static init may load native libs)");
        Class<?> clazz = e.classLoader.loadClass(appClass);
        CloneLogs.stageBoundFast("launching",
                "application-instantiate " + appClass);
        e.application = instantiateGuestApplication(e, clazz,
                appClass);
        if (e.frameworkLoadedApk != null) {
            try {
                java.lang.reflect.Field mApp =
                        e.frameworkLoadedApk.getClass()
                                .getDeclaredField("mApplication");
                mApp.setAccessible(true);
                mApp.set(e.frameworkLoadedApk, e.application);
            } catch (Throwable ignored) {}
        }
        e.appContext = new CloneContext(e, ctx);
        CloneLogs.stageBoundFast("launching",
                "application-attachBaseContext " + appClass);
        attachBaseContext(e.application, e.appContext);
        // Framework contract check: an Application subclass (or
        // a packer shell delegating to one) that never calls
        // super.attachBaseContext leaves ContextWrapper.mBase
        // null. Installing that object as mInitialApplication
        // poisoned the slot process and later crashed inside
        // ConfigurationController.handleConfigurationChanged
        // with a secondary NPE that hid the real cause. Complete
        // the attach the framework would have done, then verify
        // resources resolve before any framework state swaps.
        if (e.application.getBaseContext() == null) {
            try {
                setField(e.application, ContextWrapper.class,
                        "mBase", e.appContext);
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "Application attach completed by engine: "
                                + appClass + " left mBase null");
            } catch (Throwable attachError) {
                throw new IllegalStateException(
                        "Application " + appClass
                                + " did not attach a base context",
                        attachError);
            }
        }
        if (e.application.getResources() == null)
            throw new IllegalStateException("Application "
                    + appClass + " has no resources after attach");
        CloneLogs.stageBoundFast("launching",
                "application-attached " + appClass);
        CloneV39.rescanNativeRedirect(e,
                "after Application attach");

        // Real Android order: the guest Application is already
        // the process application when providers are created,
        // so provider code calling getApplicationContext() or
        // ActivityThread.currentApplication() sees the guest,
        // never the host CrashApp (2026-12-17 code 78 log:
        // appCtxClass=com.mdauto.CrashApp for every provider).
        final Application hostInitialApplication =
                CloneIdentity.currentInitialApplication();
        CloneIdentity.swapInitialApplication(e);
        // Providers before Application.onCreate, like real Android.
        diagDump(e, "before providers");
        CloneLogs.stageBoundFast("launching", "providers-create-start");
        createProviders(e);
        CloneLogs.stageBoundFast("launching", "providers-created");
        // Original authorities -> clone providers in this process.
        CloneIdentity.installProviderMap(e);
        // v32: second sweep after clone providers are registered
        // (clone-own authorities are skipped by the sweep).
        CloneIdentity.wrapCachedExternalProviders(e);

        // Patch GOT slots of native libraries the guest
        // already loaded (static init / providers) before its
        // Application.onCreate runs any native check, and make
        // sure the initial application base is attached.
        // Guest native preload was removed in code 70: it
        // did not change the libspc-native App Invalid result
        // (code 68 log, full preload + GOT patch, still
        // invalid) and it killed the Telegraph slot process
        // silently during JNI_OnLoad of small libraries
        // (code 69 log), reviving in a loop.
        CloneV39.rescanNativeRedirect(e,
                "before Application.onCreate");
        diagFirebase(e, "before-onCreate");
        diagJniOnLoad(e, "before-onCreate");
        guardInitialApplication();
        CloneLogs.logBound(CloneLogs.LIFECYCLE,
                "Application.onCreate: " + appClass);
        diagDump(e, "before Application.onCreate");
        CloneLogs.stageBoundFast("launching",
                "application-onCreate-start " + appClass);
        try {
            e.application.onCreate();
        } catch (Throwable onCreateError) {
            // v34: record synchronously at the exact point; the
            // CloneLoadException path then shows the error
            // screen instead of a silent return to MDAuto.
            diagDump(e, "Application.onCreate threw");
            diagAllThreads("Application.onCreate threw");
            CloneLogs.stageBound("crashed",
                    "application-onCreate-threw " + appClass
                            + ": " + onCreateError);
            CloneLogs.logBoundSync(CloneLogs.CRASH,
                    "Application.onCreate threw for " + appClass
                            + ":\n" + stackTrace(onCreateError)
                            + "\n" + loadedNativeLibs(e)
                            + "\nLogcat (pid/time filtered):\n"
                            + CloneLogs.captureLogcatFiltered(
                                    Process.myPid(),
                                    System.currentTimeMillis()
                                            - 120000L,
                                    e.origPkg));
            CloneIdentity.restoreInitialApplication(e,
                    hostInitialApplication);
            throw onCreateError;
        }
        e.appCreated = true;
        CloneV39.rescanNativeRedirect(e,
                "after Application.onCreate");
        try {
            Class<?> cm = Class.forName(
                    "org.telegram.tgnet.ConnectionsManager",
                    false, e.classLoader);
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "jniProbe getInitFlags="
                            + CloneV39.probeGetInitFlags(cm));
        } catch (Throwable ignored) {}
        diagFirebase(e, "after-onCreate");
        diagJniOnLoad(e, "after-onCreate");
        CloneLogs.stageBoundFast("running",
                "application-onCreate-done " + appClass);
        diagDump(e, "after Application.onCreate");
        CloneLogs.logBoundSync(CloneLogs.GENERAL,
                loadedNativeLibs(e));
        // v33: clone may have replaced the uncaught handler in
        // Application.onCreate; wrap it so crashes are recorded.
        installCloneCrashHandler(ctx,
                "after Application.onCreate");
        // v38 (DO-alignment): the virtual server in the reference
        // engine delivers implicit/system broadcasts to the
        // clone's manifest receivers. MDAuto only delivered
        // explicit-component broadcasts, so connectivity / time /
        // package / SMS-style manifest receivers never fired.
        // Register them dynamically in the slot process now that
        // the clone Application exists (like real Android, where
        // manifest receivers are live after Application.onCreate).
        registerManifestReceivers(e);
        // v39: virtual server/daemon, alarm/job revival arming,
        // dex pre-warm.
        CloneV39.onCloneLoaded(e);
        CloneLogs.logBound(CloneLogs.LIFECYCLE,
                "Application created; clone is running");
        CloneLogs.stageBoundFast("running", "clone-loaded");
        CloneLogs.logBound(CloneLogs.GENERAL, "Clone loaded: "
                + e.activities.size() + " activities, "
                + e.services.size() + " services, "
                + e.cloneProviders.size() + " providers, "
                + e.receivers.size() + " receivers");
        if (e.packageInfo.requestedPermissions != null) {
            // v42: classify every requested permission honestly:
            // real host grant, virtual in-clone answer (reference
            // rule), runtime / special missing (the clone asks
            // through the system dialog, or special access is
            // granted to MDAuto in system settings), or
            // signature/system that can never be granted.
            int granted = 0, virtual = 0, missing = 0, never = 0;
            StringBuilder perms = new StringBuilder();
            for (String perm
                    : e.packageInfo.requestedPermissions) {
                int state = ClonePerms.state(e.hostCtx, e.cloneId,
                        e.origPkg, perm);
                String word;
                switch (state) {
                    case ClonePerms.GRANTED:
                        granted++; word = "granted"; break;
                    case ClonePerms.GRANTED_VIRTUAL:
                        virtual++; word = "granted (virtual)"; break;
                    case ClonePerms.DENIED_RUNTIME:
                        missing++;
                        word = "denied (runtime; the clone can "
                                + "request it in the system dialog)";
                        break;
                    case ClonePerms.DENIED_SPECIAL:
                        missing++;
                        word = "denied (special access; grant to "
                                + "MDAuto in system settings)"; break;
                    case ClonePerms.DENIED_FOR_CLONE:
                        missing++;
                        word = "denied (denied for this clone)"; break;
                    case ClonePerms.UNGRANTABLE:
                        never++;
                        word = "denied (signature/system, cannot be "
                                + "granted to MDAuto)"; break;
                    case ClonePerms.UNDEFINED:
                        never++;
                        word = "denied (not defined on this phone)";
                        break;
                    default:
                        never++;
                        word = "denied (install-time, not granted)";
                        break;
                }
                perms.append("\n  ").append(perm).append(" = ")
                        .append(word);
            }
            CloneLogs.logBound(CloneLogs.PERMISSION,
                    "Requested permissions ("
                    + e.packageInfo.requestedPermissions.length
                    + "): " + granted + " granted, " + virtual
                    + " virtual, " + missing
                    + " missing but grantable, " + never
                    + " cannot be granted to MDAuto. Clone runs "
                    + "with MDAuto's grants, shared by all clones; "
                    + "the clone requests runtime permissions "
                    + "itself through the system dialog."
                    + perms.toString());
        }
        CloneLogs.bindVerboseInfo(e.slot, e.origPkg, e.apkPaths);
        if (CloneLogs.verboseOn())
        CloneLogs.verbose("engine", "clone-loaded", "local",
                e.origPkg, "slot=" + e.slot + " apk=" + e.apkPaths,
                "loaded");
        return e;
    }

    /** Numeric index of a copied split file ("split_10.apk" -> 10),
     *  or a large value for unparseable names so they sort last. */
    static int splitIndex(String fileName) {
        try {
            String stem = fileName.substring("split_".length());
            int dot = stem.indexOf('.');
            if (dot > 0) stem = stem.substring(0, dot);
            return Integer.parseInt(stem);
        } catch (Exception e) {
            return Integer.MAX_VALUE;
        }
    }

    private static AssetManager createAssetManager(List<String> apks)
            throws Exception {
        AssetManager assets = AssetManager.class.newInstance();
        Method add = AssetManager.class.getDeclaredMethod(
                "addAssetPath", String.class);
        add.setAccessible(true);
        for (String apk : apks) {
            Object cookie = add.invoke(assets, apk);
            int value = cookie instanceof Number
                    ? ((Number) cookie).intValue() : -1;
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "AssetManager.addAssetPath "
                            + new File(apk).getName()
                            + " cookie=" + value);
            // addAssetPath returns 0 when the path could not be
            // added. Ignoring that (the old behaviour) left the
            // clone with a partial resource table and an obscure
            // Resources.NotFoundException inside the clone's
            // first activity; fail the load with the file named.
            if (value == 0)
                throw new CloneLoadException(
                        "Cannot add clone APK to AssetManager: "
                                + apk + " (the copied APK may be "
                                + "incomplete; delete and re-add "
                                + "the clone to copy it again)",
                        null, false);
        }
        return assets;
    }

    /** Log whether the clone's own label/icon/theme resource ids
     *  resolve in the merged base+split table, plus the active
     *  configuration. A failure here points at a missing split
     *  copy rather than at activity hosting. */
    private static void logResourceDiagnostics(Engine e) {
        ApplicationInfo ai = e.packageInfo.applicationInfo;
        StringBuilder sb = new StringBuilder(
                "Clone resources: package=").append(e.origPkg)
                .append(" apks=").append(e.apkPaths.size())
                .append(" config=")
                .append(e.resources.getConfiguration())
                .append(" densityDpi=")
                .append(e.resources.getDisplayMetrics().densityDpi);
        appendResourceDiag(sb, e, "label", ai.labelRes);
        appendResourceDiag(sb, e, "icon", ai.icon);
        appendResourceDiag(sb, e, "theme", ai.theme);
        CloneLogs.logBound(CloneLogs.GENERAL, sb.toString());
    }

    private static void appendResourceDiag(StringBuilder sb, Engine e,
                                           String what, int resId) {
        sb.append("\n  ").append(what).append("=0x")
                .append(Integer.toHexString(resId));
        if (resId == 0) {
            sb.append(" (none)");
            return;
        }
        try {
            sb.append(" -> ")
                    .append(e.resources.getResourcePackageName(resId))
                    .append("/")
                    .append(e.resources.getResourceTypeName(resId))
                    .append("/")
                    .append(e.resources.getResourceEntryName(resId));
        } catch (Throwable error) {
            sb.append(" UNRESOLVED: ").append(error);
        }
    }

    /**
     * Best effort: repoint the host LoadedApk's resource directory
     * at the clone's copied APK(s) in this slot process. Stub
     * activity themes are framework styles (@android:style/...),
     * so the framework applying the stub theme against clone
     * resources before fixup cannot hit a missing host style id.
     * Any reflection failure is logged and ignored; the activity
     * fixup cache clearing is the primary guarantee.
     */
    private static void swapHostLoadedApkResources(Engine e) {
        // v28 resource repoint (mResDir/mSplitResDirs/mAssets) plus
        // the v29 identity fields (mPackageName/mApplicationInfo/
        // mDataDir/mLibDir, package maps, bind data, base-context
        // package names). Implemented in CloneIdentity; stub
        // themes are framework styles, so pre-fixup theme
        // application against clone resources stays safe, and the
        // activity fixup does not depend on this succeeding.
        CloneIdentity.swapLoadedApkIdentity(e);
    }

    private static void createProviders(Engine e) {
        // v34: real Android creates providers in descending
        // initOrder (FirebaseInitProvider=100, AndroidX Startup
        // and ML Kit providers rely on it) and only providers
        // declared for the main process; a :push-process
        // provider created in the main slot can initialise
        // secondary-process machinery and die. Manifest order
        // alone (the old behaviour) broke that contract.
        List<ProviderInfo> ordered =
                new ArrayList<ProviderInfo>(
                        e.providersByAuthority.values());
        Collections.sort(ordered, (a, b) ->
                b.initOrder - a.initOrder);
        StringBuilder order = new StringBuilder(
                "Provider create order (initOrder desc):");
        for (ProviderInfo info : ordered)
            order.append("\n  ").append(info.initOrder)
                    .append(" ").append(info.name)
                    .append(" (").append(info.authority)
                    .append(", process=")
                    .append(info.processName).append(")");
        CloneLogs.logBoundSync(CloneLogs.GENERAL, order.toString());
        Set<String> done = new HashSet<String>();
        Map<String, Integer> skippedByProcess =
                new LinkedHashMap<String, Integer>();
        List<String> skippedExamples = new ArrayList<String>();
        int created = 0;
        int failed = 0;
        for (ProviderInfo info : ordered) {
            if (!done.add(info.name)) continue;
            if (e.isLiteBlocked(info.name)) continue;
            if (info.processName != null
                    && !info.processName.equals(e.origPkg)) {
                Integer count =
                        skippedByProcess.get(info.processName);
                skippedByProcess.put(info.processName,
                        count == null ? 1 : count + 1);
                if (skippedExamples.size() < 5)
                    skippedExamples.add(info.name + " ("
                            + info.processName + ")");
                continue;
            }
            try {
                CloneLogs.stageBoundFast("launching",
                        "provider-loadClass " + info.name
                                + " (" + info.authority + ")");
                Class<?> clazz = e.classLoader.loadClass(info.name);
                ContentProvider provider =
                        (ContentProvider) clazz.newInstance();
                ProviderInfo copy = CloneIdentity.cloneProvider(e,
                        info);
                CloneLogs.stageBoundFast("launching",
                        "provider-attachInfo/onCreate " + info.name
                                + " (" + info.authority + ")");
                provider.attachInfo(e.appContext, copy);
                // attachInfo already calls onCreate in the framework
                // implementation; guard against double-create by
                // checking through a marker map insertion first.
                e.cloneProviders.put(info.name, provider);
                created++;
                // Register into ActivityThread provider map
                // immediately: later providers (and guest code
                // in provider onCreate) querying an earlier
                // guest authority must resolve in-process,
                // like real Android where the map is populated
                // as providers are installed.
                CloneIdentity.installProviderMap(e);
                CloneLogs.logBound(CloneLogs.LIFECYCLE,
                        "ContentProvider created: " + info.name
                                + " (" + info.authority + ")");
            } catch (Throwable providerError) {
                failed++;
                CloneLogs.logBoundSync(CloneLogs.LIFECYCLE,
                        "ContentProvider failed: " + info.name
                                + ": " + providerError + "\n"
                                + stackTrace(providerError));
                // A failing provider must not block the whole clone;
                // the app may still launch without it.
            }
        }
        int skipped = 0;
        for (Integer count : skippedByProcess.values())
            skipped += count;
        CloneLogs.logBoundSync(CloneLogs.LIFECYCLE,
                "ContentProviders: created=" + created
                        + " failed=" + failed
                        + " skippedOtherProcess=" + skipped
                        + " byProcess=" + skippedByProcess
                        + (skippedExamples.isEmpty() ? ""
                                : " examples=" + skippedExamples));
    }

    static ContentProvider cloneProviderFor(Engine e, int stubIndex,
                                            Uri uri) {
        List<ProviderInfo> candidates = e.providersForStub(stubIndex);
        if (candidates.isEmpty()) return null;
        // Prefer an exact authority match when the URI still carries
        // the original authority.
        if (uri != null && uri.getAuthority() != null) {
            ProviderInfo info =
                    e.providersByAuthority.get(uri.getAuthority());
            if (info != null && e.cloneProviders.containsKey(info.name))
                return e.cloneProviders.get(info.name);
        }
        for (ProviderInfo info : candidates) {
            ContentProvider p = e.cloneProviders.get(info.name);
            if (p != null) return p;
        }
        return null;
    }

    static String originalAuthorityFor(Engine e, ContentProvider p) {
        for (Map.Entry<String, ProviderInfo> entry
                : e.providersByAuthority.entrySet()) {
            if (e.cloneProviders.get(entry.getValue().name) == p)
                return entry.getKey();
        }
        return null;
    }

    static Uri rewriteAuthority(Uri uri, String authority) {
        if (uri == null || authority == null) return uri;
        return uri.buildUpon().authority(authority).build();
    }

    // ==================================================================
    // CloneContext: isolated data + package spoofing + redirection
    // ==================================================================

    static final class CloneContext extends ContextWrapper {
        final Engine engine;
        /** Non-null for configuration/display override contexts:
         *  a Resources over the clone AssetManager with the
         *  override configuration applied, instead of silently
         *  dropping the override (locale, night mode, font
         *  scale) by always returning the engine Resources. */
        private final Resources resourcesOverride;
        private Resources.Theme theme;
        private int themeRes;
        private LayoutInflater inflater;
        private NotificationManager notificationManager;
        private final Map<BroadcastReceiver, BroadcastReceiver>
                receiverProxies =
                new WeakHashMap<BroadcastReceiver, BroadcastReceiver>();

        CloneContext(Engine engine, Context base) {
            this(engine, base, null);
        }

        CloneContext(Engine engine, Context base,
                     Resources resourcesOverride) {
            super(base);
            this.engine = engine;
            this.resourcesOverride = resourcesOverride;
            this.themeRes = engine.packageInfo.applicationInfo.theme;
        }

        void invalidateTheme() { theme = null; }

        // ---- identity / code / resources ----
        @Override public String getPackageName() {
            return engine.origPkg;
        }
        @Override public String getPackageCodePath() {
            // Presented as the original app's APK path when the
            // installed copy is the same version (v30), matching
            // ApplicationInfo.sourceDir.
            return engine.spoofedApplicationInfo().sourceDir;
        }
        @Override public String getPackageResourcePath() {
            return engine.spoofedApplicationInfo().sourceDir;
        }
        @Override public ApplicationInfo getApplicationInfo() {
            return engine.spoofedApplicationInfo();
        }
        @Override public PackageManager getPackageManager() {
            return engine.packageManager != null
                    ? engine.packageManager
                    : super.getPackageManager();
        }
        @Override public android.content.ContentResolver
                getContentResolver() {
            // Host resolver, but the ActivityThread provider map
            // routes the clone's original authorities to the clone
            // providers in-process (CloneIdentity.installProviderMap),
            // so content://<original authority> reaches the clone,
            // not the original app.
            return super.getContentResolver();
        }
        @Override public String getOpPackageName() {
            return engine.origPkg;
        }
        @Override public String getAttributionTag() {
            return null;
        }
        @Override public Context createAttributionContext(
                String attributionTag) {
            return this;
        }
        @Override public ClassLoader getClassLoader() {
            return engine.classLoader;
        }
        @Override public Resources getResources() {
            return resourcesOverride != null ? resourcesOverride
                    : engine.resources;
        }
        @Override public AssetManager getAssets() {
            return engine.assets;
        }
        @Override public Context getApplicationContext() {
            // Delegate-aware: a shell Application
            // (FancyApplication) must not leak to guest code
            // that casts getApplicationContext() to the real
            // Application class (2026-12-17 Telegraph log).
            Application effective =
                    effectiveApplication(engine);
            return effective != null ? effective : this;
        }
        @Override public void setTheme(int resid) {
            themeRes = resid;
            if (theme != null && resid != 0) {
                try { theme.applyStyle(resid, true); }
                catch (Exception ignored) {}
            }
        }
        @Override public Resources.Theme getTheme() {
            if (theme == null) {
                theme = getResources().newTheme();
                int res = themeRes != 0 ? themeRes
                        : android.R.style.Theme_DeviceDefault;
                try { theme.applyStyle(res, true); }
                catch (Exception ignored) {}
            }
            return theme;
        }
        // Context.getString/getDrawable/obtainStyledAttributes are
        // final and implemented via getResources()/getTheme(), which
        // above return the clone's resources and theme.
        @Override public Context createPackageContext(String pkg,
                int flags) throws PackageManager.NameNotFoundException {
            if (engine.origPkg.equals(pkg)) return this;
            if (CloneIdentity.HOST_PKG.equals(pkg))
                throw new PackageManager.NameNotFoundException(pkg);
            return super.createPackageContext(pkg, flags);
        }
        @Override public Context createConfigurationContext(
                Configuration override) {
            Configuration merged = new Configuration(
                    getResources().getConfiguration());
            if (override != null) merged.updateFrom(override);
            Resources res = new Resources(engine.assets,
                    getResources().getDisplayMetrics(), merged);
            return new CloneContext(engine,
                    super.createConfigurationContext(override), res);
        }
        @Override public Context createDisplayContext(
                android.view.Display display) {
            android.util.DisplayMetrics metrics =
                    new android.util.DisplayMetrics();
            try { display.getMetrics(metrics); }
            catch (Throwable ignored) {
                metrics.setTo(getResources().getDisplayMetrics());
            }
            Resources res = new Resources(engine.assets, metrics,
                    new Configuration(
                            getResources().getConfiguration()));
            return new CloneContext(engine,
                    super.createDisplayContext(display), res);
        }
        @Override public Context createDeviceProtectedStorageContext() {
            return new CloneContext(engine,
                    super.createDeviceProtectedStorageContext());
        }
        @Override public boolean isDeviceProtectedStorage() {
            return false;
        }
        @Override public Context createContextForSplit(String split)
                throws PackageManager.NameNotFoundException {
            // All copied splits are already merged into the one
            // clone AssetManager, so this context already resolves
            // split resources; no per-split context is needed.
            return this;
        }
        @Override public Object getSystemService(String name) {
            if (Context.LAYOUT_INFLATER_SERVICE.equals(name)) {
                if (inflater == null) {
                    LayoutInflater base = (LayoutInflater) super
                            .getSystemService(name);
                    inflater = base.cloneInContext(this);
                }
                return inflater;
            }
            if (Context.NOTIFICATION_SERVICE.equals(name)) {
                if (notificationManager == null) {
                    Object real = super.getSystemService(name);
                    // v36: point the real manager's
                    // INotificationManager at the package-
                    // rewrite proxy before wrapping, so channel
                    // reads/creates carry the host package to
                    // the system (v35 crash: "Pkg com.mdauto
                    // cannot read channels for
                    // org.telegram.messenger").
                    CloneIdentity.patchManagerInstance(engine,
                            real);
                    notificationManager = real instanceof
                            NotificationManager
                            ? CloneLogs.wrapNotificationManager(
                                    (NotificationManager) real,
                                    engine.cloneId)
                            : null;
                    CloneIdentity.patchManagerInstance(engine,
                            notificationManager);
                }
                if (notificationManager != null)
                    return notificationManager;
            }
            Object service = super.getSystemService(name);
            // v36: every manager handed to clone code gets its
            // system-service field repointed at the package-
            // rewrite proxy (AppOps, Alarm, JobScheduler,
            // Clipboard, Account, DevicePolicy, ...), covering
            // managers created before proxy installation.
            CloneIdentity.patchManagerInstance(engine, service);
            return service;
        }

        // Note: Context.getSystemService(Class) is final and
        // dispatches to getSystemService(String) above, so the
        // Class-based path gets the same wrapper + proxy patch.

        // ---- permission checks (logged) ----
        // v42 (reference rule): virtual "granted" for
        // ACCOUNT_MANAGER, non-android.permission.* permissions,
        // listed dangerous permissions the host does not declare,
        // HIDE_OVERLAY_WINDOWS held by the host, and the GMS/system
        // package family; INTERACT_ACROSS_USERS(_FULL) always
        // denied; everything else is the real host grant, shared
        // by all clones. No per-clone denial.
        private int permResult(String permission, int real) {
            if (ClonePerms.isAlwaysDenied(permission))
                return PackageManager.PERMISSION_DENIED;
            if (real == PackageManager.PERMISSION_GRANTED)
                return real;
            if (ClonePerms.isVirtualGrant(engine.hostCtx,
                    permission, engine.origPkg))
                return PackageManager.PERMISSION_GRANTED;
            return real;
        }
        @Override public int checkPermission(String permission,
                                             int pid, int uid) {
            int result = super.checkPermission(permission, pid, uid);
            if (uid == Process.myUid())
                result = permResult(permission, result);
            CloneLogs.logBound(CloneLogs.PERMISSION,
                    "checkPermission " + permission + " = "
                            + (result
                                    == PackageManager.PERMISSION_GRANTED
                                    ? "granted" : "denied"));
            return result;
        }
        @Override public int checkCallingPermission(
                String permission) {
            int result = super.checkCallingPermission(permission);
            if (android.os.Binder.getCallingUid()
                    == Process.myUid())
                result = permResult(permission, result);
            CloneLogs.logBound(CloneLogs.PERMISSION,
                    "checkCallingPermission " + permission + " = "
                            + (result
                                    == PackageManager.PERMISSION_GRANTED
                                    ? "granted" : "denied"));
            return result;
        }
        @Override public int checkCallingOrSelfPermission(
                String permission) {
            int result =
                    super.checkCallingOrSelfPermission(permission);
            result = permResult(permission, result);
            CloneLogs.logBound(CloneLogs.PERMISSION,
                    "checkCallingOrSelfPermission " + permission
                            + " = " + (result
                                    == PackageManager.PERMISSION_GRANTED
                                    ? "granted" : "denied"));
            return result;
        }
        @Override public int checkSelfPermission(String permission) {
            int result = permResult(permission,
                    super.checkSelfPermission(permission));
            CloneLogs.logBound(CloneLogs.PERMISSION,
                    "checkSelfPermission " + permission + " = "
                            + (result
                                    == PackageManager.PERMISSION_GRANTED
                                    ? "granted" : "denied"));
            return result;
        }

        // ---- isolated storage ----
        @Override public File getDataDir() { return engine.dir; }
        @Override public File getFilesDir() {
            return engine.sub("files");
        }
        @Override public File getCacheDir() {
            return engine.sub("cache");
        }
        @Override public File getCodeCacheDir() {
            return engine.sub("code_cache");
        }
        @Override public File getNoBackupFilesDir() {
            return engine.sub("no_backup");
        }
        @Override public File getDir(String name, int mode) {
            return engine.sub("app_" + sanitize(name));
        }
        private File externalBase() {
            File ext = engine.hostExternalFilesDir != null
                    ? engine.hostExternalFilesDir
                    : super.getExternalFilesDir(null);
            File base = ext == null
                    ? engine.sub("external")
                    : new File(new File(ext.getParentFile(),
                            "virtual"), sanitize(engine.cloneId));
            if (!base.exists()) base.mkdirs();
            return base;
        }
        @Override public File getExternalFilesDir(String type) {
            File f = type == null ? new File(externalBase(), "files")
                    : new File(new File(externalBase(), "files"), type);
            if (!f.exists()) f.mkdirs();
            return f;
        }
        @Override public File[] getExternalFilesDirs(String type) {
            return new File[]{getExternalFilesDir(type)};
        }
        @Override public File getExternalCacheDir() {
            File f = new File(externalBase(), "cache");
            if (!f.exists()) f.mkdirs();
            return f;
        }
        @Override public File[] getExternalCacheDirs() {
            return new File[]{getExternalCacheDir()};
        }
        @Override public File[] getExternalMediaDirs() {
            File f = new File(externalBase(), "media");
            if (!f.exists()) f.mkdirs();
            return new File[]{f};
        }
        @Override public File getObbDir() {
            return engine.sub("obb");
        }
        @Override public File[] getObbDirs() {
            return new File[]{getObbDir()};
        }
        @Override public File getFileStreamPath(String name) {
            return new File(getFilesDir(), name);
        }
        @Override public String[] fileList() {
            String[] list = getFilesDir().list();
            return list == null ? new String[0] : list;
        }
        @Override public java.io.FileInputStream openFileInput(
                String name) throws java.io.FileNotFoundException {
            CloneLogs.logBound(CloneLogs.STORAGE,
                    "openFileInput " + name);
            return new java.io.FileInputStream(getFileStreamPath(name));
        }
        @Override public java.io.FileOutputStream openFileOutput(
                String name, int mode)
                throws java.io.FileNotFoundException {
            CloneLogs.logBound(CloneLogs.STORAGE,
                    "openFileOutput " + name + " mode=" + mode);
            return new java.io.FileOutputStream(getFileStreamPath(name),
                    (mode & Context.MODE_APPEND) != 0);
        }
        @Override public boolean deleteFile(String name) {
            boolean ok = getFileStreamPath(name).delete();
            CloneLogs.logBound(CloneLogs.STORAGE,
                    "deleteFile " + name + " = " + ok);
            return ok;
        }
        @Override public File getDatabasePath(String name) {
            if (name.contains(File.separator)) return new File(name);
            return new File(engine.sub("databases"), name);
        }
        @Override public String[] databaseList() {
            String[] list = engine.sub("databases").list();
            return list == null ? new String[0] : list;
        }
        @Override public SQLiteDatabase openOrCreateDatabase(
                String name, int mode,
                SQLiteDatabase.CursorFactory factory) {
            CloneLogs.logBound(CloneLogs.STORAGE,
                    "openOrCreateDatabase " + name);
            return SQLiteDatabase.openOrCreateDatabase(
                    getDatabasePath(name), factory);
        }
        @Override public SQLiteDatabase openOrCreateDatabase(
                String name, int mode,
                SQLiteDatabase.CursorFactory factory,
                DatabaseErrorHandler handler) {
            CloneLogs.logBound(CloneLogs.STORAGE,
                    "openOrCreateDatabase " + name);
            return SQLiteDatabase.openDatabase(
                    getDatabasePath(name).getPath(), factory,
                    SQLiteDatabase.CREATE_IF_NECESSARY, handler);
        }
        @Override public boolean deleteDatabase(String name) {
            CloneLogs.logBound(CloneLogs.STORAGE,
                    "deleteDatabase " + name);
            File f = getDatabasePath(name);
            boolean ok = f.delete();
            new File(f.getPath() + "-journal").delete();
            new File(f.getPath() + "-wal").delete();
            new File(f.getPath() + "-shm").delete();
            return ok;
        }
        @Override public SharedPreferences getSharedPreferences(
                String name, int mode) {
            synchronized (engine.prefsCache) {
                XmlSharedPreferences prefs =
                        engine.prefsCache.get(name);
                if (prefs == null) {
                    File file = new File(engine.sub("shared_prefs"),
                            sanitize(name) + ".xml");
                    prefs = new XmlSharedPreferences(file);
                    engine.prefsCache.put(name, prefs);
                    CloneLogs.logBound(CloneLogs.STORAGE,
                            "getSharedPreferences " + name);
                }
                return prefs;
            }
        }
        @Override public boolean deleteSharedPreferences(String name) {
            CloneLogs.logBound(CloneLogs.STORAGE,
                    "deleteSharedPreferences " + name);
            synchronized (engine.prefsCache) {
                engine.prefsCache.remove(name);
            }
            return new File(engine.sub("shared_prefs"),
                    sanitize(name) + ".xml").delete();
        }
        @Override public boolean moveSharedPreferencesFrom(
                Context source, String name) {
            return false;
        }
        @Override public boolean moveDatabaseFrom(Context source,
                                                  String name) {
            return false;
        }

        // ---- uri permissions: clone authorities grant through
        // the stub authority so external access reaches the clone
        // provider, not the original app ----
        private Uri grantableUri(Uri uri) {
            if (uri == null || uri.getAuthority() == null) return uri;
            if (!engine.providersByAuthority.containsKey(
                    uri.getAuthority()))
                return uri;
            return rewriteAuthority(uri, stubAuthority(engine.slot,
                    engine.providerStubIndex(uri.getAuthority())));
        }
        @Override public void grantUriPermission(String toPackage,
                Uri uri, int modeFlags) {
            super.grantUriPermission(toPackage, grantableUri(uri),
                    modeFlags);
        }
        @Override public void revokeUriPermission(Uri uri,
                                                  int modeFlags) {
            super.revokeUriPermission(grantableUri(uri), modeFlags);
        }
        @Override public int checkUriPermission(Uri uri, int pid,
                int uid, int modeFlags) {
            return super.checkUriPermission(grantableUri(uri), pid,
                    uid, modeFlags);
        }
        @Override public int checkCallingUriPermission(Uri uri,
                                                       int modeFlags) {
            return super.checkCallingUriPermission(
                    grantableUri(uri), modeFlags);
        }
        @Override public int checkCallingOrSelfUriPermission(
                Uri uri, int modeFlags) {
            return super.checkCallingOrSelfUriPermission(
                    grantableUri(uri), modeFlags);
        }

        // ---- activity redirection ----
        @Override public void startActivity(Intent intent) {
            startActivity(intent, null);
        }
        @Override public void startActivity(Intent intent,
                                            Bundle options) {
            CloneLogs.logBound(CloneLogs.GENERAL, "startActivity "
                    + describeIntent(intent));
            if (CloneLogs.verboseOn())
            CloneLogs.verbose("activity", "startActivity", "out",
                    String.valueOf(intent == null ? null
                            : intent.getComponent()),
                    CloneLogs.describe(intent)
                            + " options=" + CloneLogs.describe(options),
                    "");
            Intent redirected = redirectActivityIntent(engine, intent);
            if (redirected != intent
                    && (redirected.getFlags()
                            & Intent.FLAG_ACTIVITY_NEW_TASK) == 0)
                redirected.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            super.startActivity(redirected, options);
        }
        @Override public void startActivities(Intent[] intents) {
            startActivities(intents, null);
        }
        @Override public void startActivities(Intent[] intents,
                                              Bundle options) {
            Intent[] out = new Intent[intents.length];
            for (int i = 0; i < intents.length; i++)
                out[i] = redirectActivityIntent(engine, intents[i]);
            super.startActivities(out, options);
        }

        // ---- service redirection ----
        @Override public ComponentName startService(Intent intent) {
            CloneLogs.logBound(CloneLogs.LIFECYCLE, "startService "
                    + describeIntent(intent));
            if (CloneLogs.verboseOn())
            CloneLogs.verbose("service", "startService", "out",
                    String.valueOf(intent == null ? null
                            : intent.getComponent()),
                    CloneLogs.describe(intent), "");
            Intent redirected = redirectServiceIntent(engine, intent);
            if (redirected == null) return null; // lite-blocked
            return super.startService(redirected);
        }
        @Override public ComponentName startForegroundService(
                Intent intent) {
            CloneLogs.logBound(CloneLogs.LIFECYCLE,
                    "startForegroundService "
                            + describeIntent(intent));
            Intent redirected = redirectServiceIntent(engine, intent);
            if (redirected == null) return null;
            if (Build.VERSION.SDK_INT >= 26)
                return super.startForegroundService(redirected);
            return super.startService(redirected);
        }
        @Override public boolean stopService(Intent intent) {
            String target = cloneServiceTarget(engine, intent);
            if (target == null) return super.stopService(intent);
            Service running;
            synchronized (engine.cloneServices) {
                running = engine.cloneServices.remove(target);
            }
            if (running != null) {
                try { running.onDestroy(); } catch (Throwable ignored) {}
            }
            // Stop the stub only when it hosts nothing else.
            int index = engine.serviceStubIndex(target);
            boolean others = false;
            synchronized (engine.cloneServices) {
                for (String name : engine.cloneServices.keySet())
                    if (engine.serviceStubIndex(name) == index)
                        others = true;
            }
            if (!others) {
                Intent stub = new Intent();
                stub.setComponent(new ComponentName(
                        getBaseContext().getPackageName(),
                        stubServiceClass(engine.slot, index)));
                return super.stopService(stub) || running != null;
            }
            return running != null;
        }
        @Override public boolean bindService(Intent intent,
                ServiceConnection conn, int flags) {
            CloneLogs.logBound(CloneLogs.LIFECYCLE, "bindService "
                    + describeIntent(intent));
            if (CloneLogs.verboseOn())
            CloneLogs.verbose("service", "bindService", "out",
                    String.valueOf(intent == null ? null
                            : intent.getComponent()),
                    CloneLogs.describe(intent) + " flags=" + flags,
                    "");
            Intent redirected = redirectServiceIntent(engine, intent);
            if (redirected == null) return false;
            ServiceConnection wrapped = CloneIdentity
                    .wrapExternalServiceConnection(engine,
                            redirected, conn);
            boundServiceConnections.put(conn, wrapped);
            boolean bound = super.bindService(redirected, wrapped,
                    flags);
            if (!bound) boundServiceConnections.remove(conn);
            return bound;
        }
        @Override public boolean bindService(Intent intent,
                int flags, Executor executor,
                ServiceConnection conn) {
            Intent redirected = redirectServiceIntent(engine, intent);
            if (redirected == null) return false;
            ServiceConnection wrapped = CloneIdentity
                    .wrapExternalServiceConnection(engine,
                            redirected, conn);
            boundServiceConnections.put(conn, wrapped);
            boolean bound = super.bindService(redirected, flags,
                    executor, wrapped);
            if (!bound) boundServiceConnections.remove(conn);
            return bound;
        }
        @Override public boolean bindIsolatedService(Intent intent,
                int flags, String instanceName, Executor executor,
                ServiceConnection conn) {
            Intent redirected = redirectServiceIntent(engine, intent);
            if (redirected == null) return false;
            ServiceConnection wrapped = CloneIdentity
                    .wrapExternalServiceConnection(engine,
                            redirected, conn);
            boundServiceConnections.put(conn, wrapped);
            boolean bound = super.bindIsolatedService(redirected,
                    flags, instanceName, executor, wrapped);
            if (!bound) boundServiceConnections.remove(conn);
            return bound;
        }
        @Override public void unbindService(ServiceConnection conn) {
            ServiceConnection wrapped =
                    boundServiceConnections.remove(conn);
            super.unbindService(wrapped != null ? wrapped : conn);
        }

        // ---- broadcasts ----
        @Override public void sendBroadcast(Intent intent) {
            CloneLogs.logBound(CloneLogs.GENERAL, "sendBroadcast "
                    + describeIntent(intent));
            if (CloneLogs.verboseOn())
            CloneLogs.verbose("broadcast", "sendBroadcast", "out",
                    String.valueOf(intent == null ? null
                            : intent.getComponent()),
                    CloneLogs.describe(intent), "");
            if (!deliverToCloneReceiver(engine, intent))
                super.sendBroadcast(intent);
        }
        @Override public void sendBroadcast(Intent intent,
                                            String receiverPermission) {
            if (!deliverToCloneReceiver(engine, intent))
                super.sendBroadcast(intent, receiverPermission);
        }
        @Override public void sendOrderedBroadcast(Intent intent,
                String receiverPermission) {
            if (!deliverToCloneReceiver(engine, intent))
                super.sendOrderedBroadcast(intent, receiverPermission);
        }
        @Override public void sendOrderedBroadcast(Intent intent,
                String receiverPermission, BroadcastReceiver result,
                Handler scheduler, int initialCode, String initialData,
                Bundle initialExtras) {
            if (!deliverToCloneReceiver(engine, intent))
                super.sendOrderedBroadcast(intent, receiverPermission,
                        result, scheduler, initialCode, initialData,
                        initialExtras);
        }
        @Override public void sendStickyBroadcast(Intent intent) {
            if (!deliverToCloneReceiver(engine, intent))
                super.sendStickyBroadcast(intent);
        }
        @Override public void sendStickyOrderedBroadcast(Intent intent,
                BroadcastReceiver result, Handler scheduler,
                int initialCode, String initialData,
                Bundle initialExtras) {
            if (!deliverToCloneReceiver(engine, intent))
                super.sendStickyOrderedBroadcast(intent, result,
                        scheduler, initialCode, initialData,
                        initialExtras);
        }

        private BroadcastReceiver proxyFor(
                final BroadcastReceiver receiver) {
            synchronized (receiverProxies) {
                BroadcastReceiver proxy = receiverProxies.get(receiver);
                if (proxy == null) {
                    proxy = new BroadcastReceiver() {
                        @Override public void onReceive(Context ctx,
                                                        Intent intent) {
                            // Hand the system PendingResult to the
                            // clone receiver so goAsync() works.
                            try {
                                Field f = BroadcastReceiver.class
                                        .getDeclaredField(
                                                "mPendingResult");
                                f.setAccessible(true);
                                f.set(receiver, f.get(this));
                            } catch (Throwable ignored) {}
                            receiver.onReceive(CloneContext.this,
                                    intent);
                            try {
                                setResultCode(receiver.getResultCode());
                                setResultData(receiver.getResultData());
                                Bundle extras =
                                        receiver.getResultExtras(false);
                                if (extras != null)
                                    setResultExtras(extras);
                            } catch (Throwable ignored) {}
                        }
                    };
                    receiverProxies.put(receiver, proxy);
                }
                return proxy;
            }
        }
        @Override public Intent registerReceiver(
                BroadcastReceiver receiver, IntentFilter filter) {
            if (receiver == null)
                return super.registerReceiver(null, filter);
            return super.registerReceiver(proxyFor(receiver), filter);
        }
        @Override public Intent registerReceiver(
                BroadcastReceiver receiver, IntentFilter filter,
                int flags) {
            if (receiver == null)
                return super.registerReceiver(null, filter, flags);
            return super.registerReceiver(proxyFor(receiver), filter,
                    flags);
        }
        @Override public Intent registerReceiver(
                BroadcastReceiver receiver, IntentFilter filter,
                String broadcastPermission, Handler scheduler) {
            if (receiver == null)
                return super.registerReceiver(null, filter,
                        broadcastPermission, scheduler);
            return super.registerReceiver(proxyFor(receiver), filter,
                    broadcastPermission, scheduler);
        }
        @Override public Intent registerReceiver(
                BroadcastReceiver receiver, IntentFilter filter,
                String broadcastPermission, Handler scheduler,
                int flags) {
            if (receiver == null)
                return super.registerReceiver(null, filter,
                        broadcastPermission, scheduler, flags);
            return super.registerReceiver(proxyFor(receiver), filter,
                    broadcastPermission, scheduler, flags);
        }
        @Override public void unregisterReceiver(
                BroadcastReceiver receiver) {
            BroadcastReceiver proxy;
            synchronized (receiverProxies) {
                proxy = receiverProxies.remove(receiver);
            }
            super.unregisterReceiver(proxy != null ? proxy : receiver);
        }
    }

    static String describeIntent(Intent intent) {
        if (intent == null) return "(null intent)";
        StringBuilder sb = new StringBuilder();
        if (intent.getAction() != null)
            sb.append(intent.getAction()).append(' ');
        if (intent.getComponent() != null)
            sb.append(intent.getComponent().flattenToShortString());
        else if (intent.getPackage() != null)
            sb.append("pkg=").append(intent.getPackage());
        if (intent.getData() != null)
            sb.append(' ').append(intent.getData());
        return sb.toString().trim();
    }

    /** Explicit broadcast to a clone manifest receiver: instantiate
     *  and deliver inside the slot process. Returns true if handled. */
    static boolean deliverToCloneReceiver(final Engine e, Intent intent) {
        if (intent == null || intent.getComponent() == null)
            return false;
        String cls = intent.getComponent().getClassName();
        if (!e.receivers.containsKey(cls)) return false;
        final Intent copy = new Intent(intent);
        Runnable deliver = () -> {
            try {
                ActivityInfo info = e.receivers.get(cls);
                String realClass = info != null
                        && info.targetActivity != null
                        ? info.targetActivity : cls;
                Class<?> clazz = e.classLoader.loadClass(realClass);
                BroadcastReceiver receiver =
                        (BroadcastReceiver) clazz.newInstance();
                CloneLogs.logBound(CloneLogs.LIFECYCLE,
                        "BroadcastReceiver.onReceive " + realClass
                                + " " + describeIntent(copy));
                receiver.onReceive(e.appContext, copy);
            } catch (Throwable ignored) {}
        };
        if (Looper.myLooper() == Looper.getMainLooper()) deliver.run();
        else new Handler(Looper.getMainLooper()).post(deliver);
        return true;
    }

    /**
     * v38: register the clone's manifest broadcast receivers
     * dynamically in the slot process, with the intent filters
     * parsed from the clone's own binary AndroidManifest.xml
     * (PackageInfo does not carry filters). Each broadcast
     * instantiates a fresh clone receiver, exactly like a real
     * manifest receiver, with the system PendingResult handed over
     * so goAsync() works. Registered NOT_EXPORTED: system
     * broadcasts still arrive, other apps cannot trigger the
     * clone's receivers directly. Receivers declared for another
     * process, disabled receivers and Lite-Mode-blocked classes
     * are skipped. Failures are logged, never fatal to the clone.
     */
    private static void registerManifestReceivers(final Engine e) {
        int registered = 0;
        int declared = 0;
        int filtersSeen = 0;
        int disabled = 0;
        int otherProcess = 0;
        int liteBlocked = 0;
        int noAction = 0;
        int registerFailed = 0;
        List<String> names = new ArrayList<String>();
        XmlResourceParser parser = null;
        try {
            parser = e.assets.openXmlResourceParser(
                    "AndroidManifest.xml");
            final String ns =
                    "http://schemas.android.com/apk/res/android";
            String receiverClass = null;
            boolean receiverEnabled = true;
            String receiverProcess = null;
            IntentFilter filter = null;
            int type;
            while ((type = parser.next())
                    != XmlPullParser.END_DOCUMENT) {
                if (type == XmlPullParser.START_TAG) {
                    String tag = parser.getName();
                    if ("receiver".equals(tag)) {
                        declared++;
                        receiverClass = parser.getAttributeValue(
                                ns, "name");
                        receiverEnabled = parser
                                .getAttributeBooleanValue(ns,
                                        "enabled", true);
                        receiverProcess = parser.getAttributeValue(
                                ns, "process");
                        if (receiverClass != null
                                && receiverClass.startsWith("."))
                            receiverClass = e.origPkg
                                    + receiverClass;
                        else if (receiverClass != null
                                && receiverClass.indexOf('.') < 0)
                            receiverClass = e.origPkg + "."
                                    + receiverClass;
                    } else if ("intent-filter".equals(tag)
                            && receiverClass != null) {
                        filter = new IntentFilter();
                        int priority = parser.getAttributeIntValue(
                                ns, "priority", 0);
                        if (priority != 0)
                            filter.setPriority(priority);
                    } else if (filter != null
                            && "action".equals(tag)) {
                        String action = parser.getAttributeValue(
                                ns, "name");
                        if (action != null) filter.addAction(action);
                    } else if (filter != null
                            && "category".equals(tag)) {
                        String category = parser.getAttributeValue(
                                ns, "name");
                        if (category != null)
                            filter.addCategory(category);
                    } else if (filter != null && "data".equals(tag)) {
                        String scheme = parser.getAttributeValue(
                                ns, "scheme");
                        if (scheme != null)
                            filter.addDataScheme(scheme);
                        String host = parser.getAttributeValue(
                                ns, "host");
                        if (host != null) {
                            String port = parser.getAttributeValue(
                                    ns, "port");
                            filter.addDataAuthority(host, port);
                        }
                        String path = parser.getAttributeValue(
                                ns, "path");
                        if (path != null)
                            filter.addDataPath(path,
                                    android.os.PatternMatcher
                                            .PATTERN_LITERAL);
                        String prefix = parser.getAttributeValue(
                                ns, "pathPrefix");
                        if (prefix != null)
                            filter.addDataPath(prefix,
                                    android.os.PatternMatcher
                                            .PATTERN_PREFIX);
                        String pattern = parser.getAttributeValue(
                                ns, "pathPattern");
                        if (pattern != null)
                            filter.addDataPath(pattern,
                                    android.os.PatternMatcher
                                            .PATTERN_SIMPLE_GLOB);
                        String mime = parser.getAttributeValue(
                                ns, "mimeType");
                        if (mime != null) {
                            try { filter.addDataType(mime); }
                            catch (Exception ignored) {}
                        }
                    }
                } else if (type == XmlPullParser.END_TAG) {
                    String tag = parser.getName();
                    if ("intent-filter".equals(tag)
                            && filter != null
                            && receiverClass != null) {
                        filtersSeen++;
                        if (!receiverEnabled) disabled++;
                        else if (receiverProcess != null
                                && !receiverProcess.equals(
                                        e.origPkg))
                            otherProcess++;
                        else if (e.isLiteBlocked(receiverClass))
                            liteBlocked++;
                        else if (filter.countActions() == 0)
                            noAction++;
                        if (receiverEnabled
                                && (receiverProcess == null
                                        || receiverProcess.equals(
                                                e.origPkg))
                                && !e.isLiteBlocked(receiverClass)
                                && filter.countActions() > 0) {
                            final String cls = receiverClass;
                            ActivityInfo info = e.receivers.get(cls);
                            final String realClass = info != null
                                    && info.targetActivity != null
                                    ? info.targetActivity : cls;
                            BroadcastReceiver proxy =
                                    new BroadcastReceiver() {
                                @Override public void onReceive(
                                        Context ctx, Intent intent) {
                                    try {
                                        intent.setExtrasClassLoader(
                                                e.classLoader);
                                        Class<?> clazz = e.classLoader
                                                .loadClass(realClass);
                                        BroadcastReceiver receiver =
                                                (BroadcastReceiver)
                                                clazz.newInstance();
                                        try {
                                            Field f = BroadcastReceiver
                                                    .class
                                                    .getDeclaredField(
                                                            "mPendingResult");
                                            f.setAccessible(true);
                                            f.set(receiver, f.get(this));
                                        } catch (Throwable ignored) {}
                                        CloneLogs.logBound(
                                                CloneLogs.LIFECYCLE,
                                                "Manifest receiver "
                                                        + realClass
                                                        + " "
                                                        + describeIntent(
                                                                intent));
                                        receiver.onReceive(
                                                e.appContext, intent);
                                        try {
                                            setResultCode(receiver
                                                    .getResultCode());
                                            setResultData(receiver
                                                    .getResultData());
                                            Bundle extras = receiver
                                                    .getResultExtras(
                                                            false);
                                            if (extras != null)
                                                setResultExtras(extras);
                                        } catch (Throwable ignored) {}
                                    } catch (Throwable error) {
                                        CloneLogs.logBound(
                                                CloneLogs.CRASH,
                                                "Manifest receiver "
                                                        + realClass
                                                        + " failed: "
                                                        + error);
                                    }
                                }
                            };
                            try {
                                if (Build.VERSION.SDK_INT >= 33)
                                    e.hostCtx.registerReceiver(proxy,
                                            filter,
                                            Context
                                                    .RECEIVER_NOT_EXPORTED);
                                else
                                    e.hostCtx.registerReceiver(proxy,
                                            filter);
                                registered++;
                                names.add(cls);
                            } catch (Throwable error) {
                                registerFailed++;
                                CloneLogs.logBound(CloneLogs.GENERAL,
                                        "Manifest receiver register"
                                                + " failed " + cls
                                                + ": " + error);
                            }
                        }
                        filter = null;
                    } else if ("receiver".equals(tag)) {
                        receiverClass = null;
                        receiverProcess = null;
                        receiverEnabled = true;
                        filter = null;
                    }
                }
            }
        } catch (Throwable error) {
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Manifest receiver scan failed: " + error);
        } finally {
            if (parser != null) parser.close();
        }
        CloneLogs.logBound(CloneLogs.LIFECYCLE,
                "Manifest broadcast receivers: declared="
                        + declared + " filters=" + filtersSeen
                        + " registered=" + registered
                        + " disabled=" + disabled
                        + " otherProcess=" + otherProcess
                        + " liteBlocked=" + liteBlocked
                        + " noAction=" + noAction
                        + " registerFailed=" + registerFailed
                        + " names=" + names);
    }

    // ==================================================================
    // Intent redirection
    // ==================================================================

    static int themeVariant(Engine e, ActivityInfo info) {
        try {
            int theme = info.theme != 0 ? info.theme
                    : e.packageInfo.applicationInfo.theme;
            if (theme == 0) return 0;
            String name = e.resources.getResourceEntryName(theme)
                    .toLowerCase(java.util.Locale.US);
            if (name.contains("dialog")) return 1;
            if (name.contains("translucent")
                    || name.contains("nodisplay")) return 2;
        } catch (Exception ignored) {}
        return 0;
    }

    /**
     * If the intent targets a clone activity (explicit component in
     * the clone, or implicit intent resolving to the original app),
     * rewrite it to the slot's stub activity carrying the original
     * intent. Otherwise return the intent unchanged (external app).
     */

    /** Host classes started from inside a slot carry the
     *  guest package in their component (the intent was built
     *  from the guest-presenting context); rewrite the package
     *  to the host so the system finds the declared activity.
     *  Applies even when no clone is loaded (error screen
     *  after a failed load). */

    /** The Application the guest should see: the delegate a
     *  shell Application installed as initial application
     *  when there is one, otherwise the engine application.
     *  Activity/Service mApplication was set to the shell
     *  (FancyApplication), so getApplication() cast to the
     *  real Application class died in the 2026-12-17
     *  Telegraph log even after LoadedApk was repaired. */
    static Application effectiveApplication(Engine e) {
        try {
            Application initial =
                    CloneIdentity.currentInitialApplication();
            // Only a guest-loaded delegate counts. Before the
            // initial-application swap, mInitialApplication is
            // still the host CrashApp; returning it made every
            // provider see the host application as its
            // application context (2026-12-17 code 78 log:
            // appCtxClass=com.mdauto.CrashApp during providers).
            if (initial != null && e != null
                    && initial != e.application
                    && initial.getBaseContext() != null
                    && initial.getClass().getClassLoader()
                            == e.classLoader)
                return initial;
        } catch (Throwable ignored) {}
        return e == null ? null : e.application;
    }

    /**
     * One-shot diagnostic dump into the GENERAL log (user
     * directive 2026-12-17: every surface that could decide a
     * clone failure in a single copied general log). Called
     * before providers, before/after Application.onCreate, on
     * delegate completion, at activity fixup and on any crash
     * path. Covers: presented vs physical identity, process
     * name (Java and /proc), uid, data/source/native dirs,
     * installer, signatures, meta-data keys, class loaders and
     * their dex elements, LoadedApk/initial/application
     * objects, resources, native libs in maps, /proc status
     * and maps host traces, SELinux context, environment,
     * thread list. Fail-open per line.
     */
    static void diagDump(Engine e, String when) {
        try {
            StringBuilder b = new StringBuilder();
            b.append("DIAG [").append(when).append("] pkg=")
                    .append(e == null ? "?" : e.origPkg)
                    .append(" pid=").append(Process.myPid())
                    .append(" uid=").append(Process.myUid())
                    .append(" tid=").append(Process.myTid())
                    .append(" thread=")
                    .append(Thread.currentThread().getName());
            try {
                b.append("\n  processName java=")
                        .append(Application.getProcessName())
                        .append(" cmdline=")
                        .append(readProcFirst("cmdline"))
                        .append(" statusName=")
                        .append(readProcField("status", "Name:"))
                        .append(" statusUid=")
                        .append(readProcField("status", "Uid:"))
                        .append(" selinux=")
                        .append(readProcFirst("attr/current"));
            } catch (Throwable ignored) {}
            if (e != null) {
                try {
                    ApplicationInfo ai =
                            e.spoofedApplicationInfo();
                    b.append("\n  ai pkg=").append(ai.packageName)
                            .append(" process=")
                            .append(ai.processName)
                            .append(" uid=").append(ai.uid)
                            .append(" dataDir=").append(ai.dataDir)
                            .append("\n  ai sourceDir=")
                            .append(ai.sourceDir)
                            .append(" publicSourceDir=")
                            .append(ai.publicSourceDir)
                            .append(" nativeLibraryDir=")
                            .append(ai.nativeLibraryDir)
                            .append("\n  ai className=")
                            .append(ai.className)
                            .append(" appComponentFactory=")
                            .append(ai.appComponentFactory)
                            .append(" targetSdk=")
                            .append(ai.targetSdkVersion)
                            .append(" minSdk=")
                            .append(ai.minSdkVersion)
                            .append(" flags=0x")
                            .append(Integer.toHexString(
                                    ai.flags));
                    b.append("\n  metaData=");
                    if (ai.metaData == null) b.append("null");
                    else {
                        java.util.List<String> keys =
                                new java.util.ArrayList<String>(
                                        ai.metaData.keySet());
                        java.util.Collections.sort(keys);
                        for (String k : keys)
                            b.append(k).append("=")
                                    .append(String.valueOf(
                                            ai.metaData.get(k)))
                                    .append("; ");
                    }
                } catch (Throwable error) {
                    b.append("\n  ai failed: ").append(error);
                }
                try {
                    PackageManager pm = e.hostCtx
                            .getPackageManager();
                    b.append("\n  installer=")
                            .append(pm.getInstallerPackageName(
                                    e.origPkg))
                            .append(" version=")
                            .append(e.packageInfo.versionName)
                            .append(" (")
                            .append(e.packageInfo.versionCode)
                            .append(") firstInstall=")
                            .append(e.firstInstallTime)
                            .append(" lastUpdate=")
                            .append(e.lastUpdateTime);
                } catch (Throwable ignored) {}
                try {
                    b.append("\n  dirs physical=").append(e.dir)
                            .append(" files=")
                            .append(e.appContext == null ? "?"
                                    : e.appContext.getFilesDir())
                            .append(" cache=")
                            .append(e.appContext == null ? "?"
                                    : e.appContext.getCacheDir())
                            .append(" dataDirCtx=")
                            .append(e.appContext == null ? "?"
                                    : e.appContext.getDataDir())
                            .append(" externalFiles=")
                            .append(e.appContext == null ? "?"
                                    : e.appContext
                                            .getExternalFilesDir(
                                                    null));
                    b.append("\n  ctx pkg=")
                            .append(e.appContext == null ? "?"
                                    : e.appContext
                                            .getPackageName())
                            .append(" opPkg=")
                            .append(e.appContext == null ? "?"
                                    : e.appContext
                                            .getOpPackageName())
                            .append(" appCtxClass=")
                            .append(e.appContext == null
                                    || e.appContext
                                            .getApplicationContext()
                                            == null ? "null"
                                    : e.appContext
                                            .getApplicationContext()
                                            .getClass().getName())
                            .append(" baseClass=")
                            .append(e.appContext == null
                                    || !(e.appContext instanceof
                                            ContextWrapper)
                                    || ((ContextWrapper)
                                            e.appContext)
                                            .getBaseContext()
                                            == null ? "null"
                                    : ((ContextWrapper)
                                            e.appContext)
                                            .getBaseContext()
                                            .getClass().getName());
                } catch (Throwable ignored) {}
                try {
                    Application initial = CloneIdentity
                            .currentInitialApplication();
                    b.append("\n  engineApp=")
                            .append(e.application == null
                                    ? "null"
                                    : e.application.getClass()
                                            .getName()
                                            + " base="
                                            + (e.application
                                                    .getBaseContext()
                                                    == null
                                                    ? "null"
                                                    : e.application
                                                            .getBaseContext()
                                                            .getClass()
                                                            .getName()))
                            .append("\n  initialApp=")
                            .append(initial == null ? "null"
                                    : initial.getClass()
                                            .getName()
                                            + " base="
                                            + (initial
                                                    .getBaseContext()
                                                    == null
                                                    ? "null"
                                                    : initial
                                                            .getBaseContext()
                                                            .getClass()
                                                            .getName())
                                            + " sameAsEngine="
                                            + (initial
                                                    == e.application));
                } catch (Throwable ignored) {}
                try {
                    b.append("\n  loaders guest=")
                            .append(loaderDesc(e.classLoader))
                            .append("\n  loaders host=")
                            .append(loaderDesc(e.hostCtx
                                    .getClassLoader()))
                            .append("\n  loaders ctx=")
                            .append(loaderDesc(e.appContext
                                    == null ? null
                                    : e.appContext
                                            .getClassLoader()))
                            .append("\n  loaders thread=")
                            .append(loaderDesc(Thread
                                    .currentThread()
                                    .getContextClassLoader()));
                } catch (Throwable ignored) {}
                try {
                    String resPkg = "null";
                    if (e.resources != null) {
                        try {
                            resPkg = e.resources
                                    .getResourcePackageName(
                                            e.packageInfo
                                                    .applicationInfo
                                                    .theme);
                        } catch (Throwable error) {
                            resPkg = "unresolved:" + error;
                        }
                    }
                    b.append("\n  resources pkg=")
                            .append(resPkg)
                            .append(" assets=")
                            .append(e.assets == null
                                    ? "null" : "present")
                            .append(" apkPaths=")
                            .append(e.apkPaths);
                    if (e.resources != null) {
                        for (String probe : new String[]{
                                "com.google.firebase.crashlytics"
                                        + ".build_id",
                                "google_app_id", "app_name",
                                "androidx_startup"}) {
                            int id = e.resources.getIdentifier(
                                    probe, "string", e.origPkg);
                            b.append("\n  resProbe ").append(probe)
                                    .append(" id=0x")
                                    .append(Integer.toHexString(
                                            id));
                            if (id != 0) {
                                try {
                                    b.append(" value=")
                                            .append(e.resources
                                                    .getString(id));
                                } catch (Throwable error) {
                                    b.append(" getString=")
                                            .append(error);
                                }
                            }
                        }
                    }
                } catch (Throwable ignored) {}
                // Native-callback surface: tgnet calls Java
                // static int methods from its network thread and
                // died with SIGSEGV null dereference in
                // CallStaticIntMethodV (code 79 log). Record
                // which loader owns the guest native lib and
                // which static int callbacks exist on the
                // classes native code resolves by name.
                try {
                    b.append("\n  nativeCallbackProbe");
                    for (String lib : new String[]{
                            "tmessages.49", "tmessages"}) {
                        String guestFind = null, hostFind = null;
                        try {
                            java.lang.reflect.Method findLib =
                                    ClassLoader.class
                                            .getDeclaredMethod(
                                                    "findLibrary",
                                                    String.class);
                            findLib.setAccessible(true);
                            guestFind = (String) findLib.invoke(
                                    e.classLoader, lib);
                            hostFind = (String) findLib.invoke(
                                    e.hostCtx.getClassLoader(),
                                    lib);
                        } catch (Throwable ignored) {}
                        b.append(" ").append(lib)
                                .append(" guestFind=")
                                .append(guestFind)
                                .append(" hostFind=")
                                .append(hostFind)
                                .append(";");
                    }
                    for (String clsName : new String[]{
                            "org.telegram.tgnet"
                                    + ".ConnectionsManager",
                            "org.telegram.messenger"
                                    + ".ApplicationLoaderImpl"}) {
                        try {
                            Class<?> cls = Class.forName(
                                    clsName, false,
                                    e.classLoader);
                            b.append("\n  callbackClass ")
                                    .append(clsName)
                                    .append(" jniProbe=")
                                    .append(CloneV39
                                            .probeGetInitFlags(cls))
                                    .append(" loaderIsGuest=")
                                    .append(cls.getClassLoader()
                                            == e.classLoader)
                                    .append(" staticInt=[");
                            int count = 0;
                            for (java.lang.reflect.Method m
                                    : cls.getDeclaredMethods()) {
                                if (java.lang.reflect.Modifier
                                        .isStatic(m.getModifiers())
                                        && m.getReturnType()
                                                == int.class
                                        && count < 20) {
                                    if (count > 0)
                                        b.append(", ");
                                    b.append(m.getName())
                                            .append("(")
                                            .append(m
                                                    .getParameterCount())
                                            .append(")");
                                    count++;
                                }
                            }
                            b.append("]");
                        } catch (Throwable error) {
                            b.append("\n  callbackClass ")
                                    .append(clsName)
                                    .append(" failed=")
                                    .append(error);
                        }
                    }
                } catch (Throwable ignored) {}
            }
            try {
                b.append("\n  env HOME=").append(System.getenv("HOME"))
                        .append(" TMPDIR=")
                        .append(System.getenv("TMPDIR"))
                        .append(" ANDROID_DATA=")
                        .append(System.getenv("ANDROID_DATA"))
                        .append(" EXTERNAL_STORAGE=")
                        .append(System.getenv(
                                "EXTERNAL_STORAGE"));
                b.append("\n  build ").append(Build.MANUFACTURER)
                        .append(" ").append(Build.MODEL)
                        .append(" sdk=").append(Build.VERSION.SDK_INT)
                        .append(" release=")
                        .append(Build.VERSION.RELEASE)
                        .append(" fingerprint=")
                        .append(Build.FINGERPRINT)
                        .append(" abi=")
                        .append(java.util.Arrays.toString(
                                Build.SUPPORTED_ABIS));
            } catch (Throwable ignored) {}
            try {
                b.append("\n  maps hostLines=")
                        .append(countProcMapsHostLines())
                        .append(" nativeLibs=")
                        .append(e == null ? "?"
                                : loadedNativeLibs(e));
            } catch (Throwable ignored) {}
            try {
                StringBuilder th = new StringBuilder();
                for (Thread t : Thread.getAllStackTraces()
                        .keySet())
                    th.append(t.getName()).append("(")
                            .append(t.getState()).append(") ");
                b.append("\n  threads ").append(th);
            } catch (Throwable ignored) {}
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    b.toString());
        } catch (Throwable ignored) {}
    }

    private static String loaderDesc(ClassLoader loader) {
        if (loader == null) return "null";
        StringBuilder b = new StringBuilder();
        ClassLoader cur = loader;
        int depth = 0;
        while (cur != null && depth < 4) {
            if (depth > 0) b.append(" <- ");
            b.append(cur.getClass().getSimpleName())
                    .append("@")
                    .append(Integer.toHexString(
                            System.identityHashCode(cur)));
            try {
                Object pathList = getField(cur, cur.getClass(),
                        "pathList");
                if (pathList != null) {
                    Object dex = getField(pathList,
                            pathList.getClass(), "dexElements");
                    b.append(" dex=")
                            .append(dex == null ? "null"
                                    : String.valueOf(
                                            java.lang.reflect.Array
                                                    .getLength(dex)));
                    Object nativeDirs = getField(pathList,
                            pathList.getClass(),
                            "nativeLibraryDirectories");
                    b.append(" nativeDirs=").append(nativeDirs);
                }
            } catch (Throwable ignored) {}
            cur = cur.getParent();
            depth++;
        }
        return b.toString();
    }

    private static String readProcFirst(String name) {
        try {
            byte[] data = java.nio.file.Files.readAllBytes(
                    new File("/proc/self/" + name).toPath());
            String s = new String(data, "UTF-8")
                    .replace('\0', ' ').trim();
            return s.length() > 200 ? s.substring(0, 200) : s;
        } catch (Throwable error) {
            return "(" + error + ")";
        }
    }

    private static String readProcField(String name,
                                        String prefix) {
        try {
            for (String line : java.nio.file.Files.readAllLines(
                    new File("/proc/self/" + name).toPath())) {
                if (line.startsWith(prefix))
                    return line.substring(prefix.length())
                            .trim();
            }
        } catch (Throwable ignored) {}
        return "?";
    }

    private static String countProcMapsHostLines() {
        try {
            int host = 0;
            int total = 0;
            StringBuilder sample = new StringBuilder();
            for (String line : java.nio.file.Files.readAllLines(
                    new File("/proc/self/maps").toPath())) {
                total++;
                if (line.contains("com.mdauto")
                        && !line.contains("virtual/clones")) {
                    host++;
                    if (sample.length() < 300)
                        sample.append(line.trim())
                                .append(" | ");
                }
            }
            return host + "/" + total + " " + sample;
        } catch (Throwable error) {
            return "(" + error + ")";
        }
    }

    /** All-thread stack dump into GENERAL on crash paths. */
    static void diagAllThreads(String when) {
        try {
            StringBuilder b = new StringBuilder();
            b.append("DIAG threads [").append(when).append("]");
            for (java.util.Map.Entry<Thread,
                    StackTraceElement[]> entry
                    : Thread.getAllStackTraces().entrySet()) {
                b.append("\n  thread ")
                        .append(entry.getKey().getName())
                        .append(" state=")
                        .append(entry.getKey().getState());
                StackTraceElement[] stack = entry.getValue();
                int limit = Math.min(stack.length, 25);
                for (int i = 0; i < limit; i++)
                    b.append("\n    at ").append(stack[i]);
                if (stack.length > limit)
                    b.append("\n    ... +")
                            .append(stack.length - limit);
            }
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    b.toString());
        } catch (Throwable ignored) {}
    }

    static Intent fixHostComponent(Intent intent) {
        try {
            if (intent == null) return null;
            ComponentName comp = intent.getComponent();
            if (comp != null
                    && comp.getClassName() != null
                    && comp.getClassName()
                            .startsWith("com.mdauto.")
                    && !"com.mdauto".equals(
                            comp.getPackageName())) {
                Intent fixed = new Intent(intent);
                fixed.setComponent(new ComponentName(
                        "com.mdauto", comp.getClassName()));
                return fixed;
            }
        } catch (Throwable ignored) {}
        return intent;
    }

    static Intent redirectActivityIntent(Engine e, Intent intent) {
        if (intent == null) return null;
        // v39: virtual chooser / permission / account-chooser /
        // GMS sign-in bridge (fail-open, clone-relevant only).
        Intent special = CloneV39.redirectSpecial(e, intent);
        if (special != null) return special;
        String target = null;
        ComponentName comp = intent.getComponent();
        if (comp != null
                && comp.getClassName() != null
                && comp.getClassName().startsWith("com.mdauto.")
                && !comp.getClassName().startsWith(
                        "com.mdauto.VirtualClone$Stub")
                && e.origPkg.equals(comp.getPackageName())) {
            // Host UI started from inside the slot (clone error
            // screen retry) builds its intent from the guest
            // context, so the component package is the guest
            // while the class is MDAuto's own; the system then
            // rejects it as undeclared in the guest manifest
            // (2026-12-17 Telegraph log). Host classes belong
            // to the host package.
            Intent fixed = new Intent(intent);
            fixed.setComponent(new ComponentName("com.mdauto",
                    comp.getClassName()));
            return fixed;
        }
        if (comp != null) {
            if (e.activities.containsKey(comp.getClassName())
                    && (e.origPkg.equals(comp.getPackageName())
                            || "com.mdauto".equals(
                                    comp.getPackageName())))
                target = comp.getClassName();
            else return intent;
        } else {
            // Implicit: redirect only when the intent is explicitly
            // packaged for the original app, or a VIEW deep link
            // whose default handler is the original app. Share /
            // chooser intents must not be stolen into the clone.
            try {
                boolean explicitPackage =
                        e.origPkg.equals(intent.getPackage());
                if (explicitPackage
                        || Intent.ACTION_VIEW.equals(
                                intent.getAction())) {
                    Intent probe = new Intent(intent);
                    if (explicitPackage) probe.setPackage(e.origPkg);
                    android.content.pm.ResolveInfo ri = e.hostCtx
                            .getPackageManager().resolveActivity(probe,
                                    PackageManager.MATCH_ALL);
                    if (ri != null && ri.activityInfo != null
                            && e.origPkg.equals(
                                    ri.activityInfo.packageName)
                            && e.activities.containsKey(
                                    ri.activityInfo.name))
                        target = ri.activityInfo.name;
                }
            } catch (Exception ignored) {}
            if (target == null) return intent;
        }
        ActivityInfo info = e.activities.get(target);
        Intent stub = new Intent();
        stub.setComponent(new ComponentName("com.mdauto",
                stubActivityClass(e.slot,
                        info == null ? 0 : themeVariant(e, info),
                        info == null ? ActivityInfo.LAUNCH_MULTIPLE
                                : info.launchMode)));
        Intent orig = new Intent(intent);
        orig.setComponent(new ComponentName(e.origPkg, target));
        stub.putExtra(EXTRA_CLONE_ID, e.cloneId);
        stub.putExtra(EXTRA_TARGET, target);
        stub.putExtra(EXTRA_ORIG_INTENT, orig);
        int flags = intent.getFlags();
        // Keep caller flags except task-clearing ones that would
        // also clear MDAuto's own task in odd ways. launchMode
        // is NOT emulated with flags any more: the stub's real
        // manifest launchMode enforces it.
        stub.addFlags(flags & (Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_NO_HISTORY
                | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                | Intent.FLAG_ACTIVITY_NO_ANIMATION
                | Intent.FLAG_ACTIVITY_CLEAR_TASK
                | Intent.FLAG_ACTIVITY_NEW_DOCUMENT
                | Intent.FLAG_ACTIVITY_MULTIPLE_TASK));
        if (info != null) {
            if ((info.flags & ActivityInfo.FLAG_EXCLUDE_FROM_RECENTS)
                    != 0)
                stub.addFlags(
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
            if ((info.flags & ActivityInfo.FLAG_NO_HISTORY) != 0)
                stub.addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY);
        }
        if (intent.getData() != null) stub.setData(intent.getData());
        if (intent.getAction() != null)
            stub.setAction(intent.getAction());
        return stub;
    }

    static String cloneServiceTarget(Engine e, Intent intent) {
        if (intent == null) return null;
        ComponentName comp = intent.getComponent();
        if (comp != null) {
            if (e.services.containsKey(comp.getClassName())
                    && (e.origPkg.equals(comp.getPackageName())
                            || "com.mdauto".equals(
                                    comp.getPackageName())))
                return comp.getClassName();
            return null;
        }
        try {
            Intent probe = new Intent(intent);
            boolean explicitPackage =
                    e.origPkg.equals(intent.getPackage());
            if (explicitPackage || intent.getPackage() == null) {
                if (explicitPackage) probe.setPackage(e.origPkg);
                android.content.pm.ResolveInfo ri = e.hostCtx
                        .getPackageManager().resolveService(probe,
                                PackageManager.MATCH_ALL);
                if (ri != null && ri.serviceInfo != null
                        && e.origPkg.equals(
                                ri.serviceInfo.packageName)
                        && e.services.containsKey(ri.serviceInfo.name))
                    return ri.serviceInfo.name;
            }
        } catch (Exception ignored) {}
        return null;
    }

    /** Rewrite a clone service intent to the slot stub service.
     *  Returns the intent unchanged for external services, or null
     *  when Lite Mode blocks the clone service. */
    static Intent redirectServiceIntent(Engine e, Intent intent) {
        if (intent == null) return null;
        String target = cloneServiceTarget(e, intent);
        if (target == null) return intent;
        if (e.isLiteBlocked(target)) return null;
        Intent stub = new Intent();
        stub.setComponent(new ComponentName("com.mdauto",
                stubServiceClass(e.slot, e.serviceStubIndex(target))));
        Intent orig = new Intent(intent);
        orig.setComponent(new ComponentName(e.origPkg, target));
        stub.putExtra(EXTRA_CLONE_ID, e.cloneId);
        stub.putExtra(EXTRA_TARGET, target);
        stub.putExtra(EXTRA_ORIG_INTENT, orig);
        return stub;
    }

    // ==================================================================
    // File-backed SharedPreferences in the clone data dir
    // ==================================================================

    static final class XmlSharedPreferences
            implements SharedPreferences {
        private static final Object REMOVE = new Object();
        private final File file;
        private final Map<String, Object> map =
                new LinkedHashMap<String, Object>();
        private final List<OnSharedPreferenceChangeListener> listeners =
                new ArrayList<OnSharedPreferenceChangeListener>();
        private boolean loaded;

        XmlSharedPreferences(File file) {
            this.file = file;
            load();
        }

        private synchronized void load() {
            if (loaded) return;
            loaded = true;
            if (!file.exists()) return;
            InputStream in = null;
            try {
                in = new FileInputStream(file);
                XmlPullParser parser = Xml.newPullParser();
                parser.setInput(in, "UTF-8");
                int type;
                String currentSet = null;
                Set<String> set = null;
                while ((type = parser.next())
                        != XmlPullParser.END_DOCUMENT) {
                    if (type == XmlPullParser.START_TAG) {
                        String tag = parser.getName();
                        String name = parser.getAttributeValue(null,
                                "name");
                        String value = parser.getAttributeValue(null,
                                "value");
                        if ("string".equals(tag)) {
                            String text = parser.nextText();
                            if (set != null) set.add(text);
                            else if (name != null) map.put(name, text);
                        } else if ("set".equals(tag)) {
                            currentSet = name;
                            set = new HashSet<String>();
                        } else if (name != null && value != null) {
                            try {
                                if ("int".equals(tag))
                                    map.put(name,
                                            Integer.valueOf(value));
                                else if ("long".equals(tag))
                                    map.put(name, Long.valueOf(value));
                                else if ("float".equals(tag))
                                    map.put(name,
                                            Float.valueOf(value));
                                else if ("boolean".equals(tag))
                                    map.put(name,
                                            Boolean.valueOf(value));
                            } catch (NumberFormatException ignored) {}
                        }
                    } else if (type == XmlPullParser.END_TAG
                            && "set".equals(parser.getName())) {
                        if (currentSet != null)
                            map.put(currentSet, set);
                        currentSet = null;
                        set = null;
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (in != null) try { in.close(); }
                catch (Exception ignored) {}
            }
        }

        private synchronized boolean writeToDisk(
                Map<String, Object> snapshot) {
            OutputStream out = null;
            try {
                File parent = file.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                File tmp = new File(file.getPath() + ".tmp");
                out = new FileOutputStream(tmp);
                XmlSerializer serializer = Xml.newSerializer();
                serializer.setOutput(out, "UTF-8");
                serializer.startDocument("UTF-8", true);
                serializer.startTag(null, "map");
                for (Map.Entry<String, Object> e : snapshot.entrySet()) {
                    Object v = e.getValue();
                    if (v instanceof String) {
                        serializer.startTag(null, "string");
                        serializer.attribute(null, "name", e.getKey());
                        serializer.text((String) v);
                        serializer.endTag(null, "string");
                    } else if (v instanceof Set) {
                        serializer.startTag(null, "set");
                        serializer.attribute(null, "name", e.getKey());
                        for (Object item : (Set<?>) v) {
                            serializer.startTag(null, "string");
                            serializer.text(String.valueOf(item));
                            serializer.endTag(null, "string");
                        }
                        serializer.endTag(null, "set");
                    } else if (v instanceof Integer) {
                        writeValue(serializer, "int", e.getKey(), v);
                    } else if (v instanceof Long) {
                        writeValue(serializer, "long", e.getKey(), v);
                    } else if (v instanceof Float) {
                        writeValue(serializer, "float", e.getKey(), v);
                    } else if (v instanceof Boolean) {
                        writeValue(serializer, "boolean", e.getKey(), v);
                    }
                }
                serializer.endTag(null, "map");
                serializer.endDocument();
                out.flush();
                out.close();
                out = null;
                if (!tmp.renameTo(file)) {
                    copyFile(tmp, file);
                    tmp.delete();
                }
                return true;
            } catch (Exception e) {
                return false;
            } finally {
                if (out != null) try { out.close(); }
                catch (Exception ignored) {}
            }
        }

        private void writeValue(XmlSerializer s, String tag,
                                String name, Object v) throws Exception {
            s.startTag(null, tag);
            s.attribute(null, "name", name);
            s.attribute(null, "value", String.valueOf(v));
            s.endTag(null, tag);
        }

        public synchronized Map<String, ?> getAll() {
            return new LinkedHashMap<String, Object>(map);
        }
        public synchronized String getString(String key, String def) {
            Object v = map.get(key);
            return v instanceof String ? (String) v : def;
        }
        @SuppressWarnings("unchecked")
        public synchronized Set<String> getStringSet(String key,
                Set<String> def) {
            Object v = map.get(key);
            return v instanceof Set
                    ? new HashSet<String>((Set<String>) v) : def;
        }
        public synchronized int getInt(String key, int def) {
            Object v = map.get(key);
            return v instanceof Number ? ((Number) v).intValue() : def;
        }
        public synchronized long getLong(String key, long def) {
            Object v = map.get(key);
            return v instanceof Number ? ((Number) v).longValue() : def;
        }
        public synchronized float getFloat(String key, float def) {
            Object v = map.get(key);
            return v instanceof Number ? ((Number) v).floatValue() : def;
        }
        public synchronized boolean getBoolean(String key, boolean def) {
            Object v = map.get(key);
            return v instanceof Boolean ? (Boolean) v : def;
        }
        public synchronized boolean contains(String key) {
            return map.containsKey(key);
        }
        public Editor edit() { return new EditorImpl(); }
        public void registerOnSharedPreferenceChangeListener(
                OnSharedPreferenceChangeListener listener) {
            synchronized (listeners) {
                if (listener != null
                        && !listeners.contains(listener))
                    listeners.add(listener);
            }
        }
        public void unregisterOnSharedPreferenceChangeListener(
                OnSharedPreferenceChangeListener listener) {
            synchronized (listeners) { listeners.remove(listener); }
        }

        private final class EditorImpl implements Editor {
            private final Map<String, Object> changes =
                    new LinkedHashMap<String, Object>();
            private boolean clear;

            public Editor putString(String k, String v) {
                changes.put(k, v == null ? REMOVE : v); return this;
            }
            public Editor putStringSet(String k, Set<String> v) {
                changes.put(k, v == null ? REMOVE
                        : new HashSet<String>(v)); return this;
            }
            public Editor putInt(String k, int v) {
                changes.put(k, v); return this;
            }
            public Editor putLong(String k, long v) {
                changes.put(k, v); return this;
            }
            public Editor putFloat(String k, float v) {
                changes.put(k, v); return this;
            }
            public Editor putBoolean(String k, boolean v) {
                changes.put(k, v); return this;
            }
            public Editor remove(String k) {
                changes.put(k, REMOVE); return this;
            }
            public Editor clear() { clear = true; return this; }

            private List<String> applyToMemory() {
                List<String> changed = new ArrayList<String>();
                synchronized (XmlSharedPreferences.this) {
                    if (clear) {
                        changed.addAll(map.keySet());
                        map.clear();
                    }
                    for (Map.Entry<String, Object> e
                            : changes.entrySet()) {
                        if (e.getValue() == REMOVE)
                            map.remove(e.getKey());
                        else map.put(e.getKey(), e.getValue());
                        if (!changed.contains(e.getKey()))
                            changed.add(e.getKey());
                    }
                }
                return changed;
            }

            private void notifyListeners(List<String> changed) {
                List<OnSharedPreferenceChangeListener> copy;
                synchronized (listeners) {
                    copy = new ArrayList<
                            OnSharedPreferenceChangeListener>(listeners);
                }
                for (String key : changed)
                    for (OnSharedPreferenceChangeListener l : copy) {
                        try {
                            l.onSharedPreferenceChanged(
                                    XmlSharedPreferences.this, key);
                        } catch (Throwable ignored) {}
                    }
            }

            public boolean commit() {
                List<String> changed = applyToMemory();
                Map<String, Object> snapshot;
                synchronized (XmlSharedPreferences.this) {
                    snapshot = new LinkedHashMap<String, Object>(map);
                }
                boolean ok = writeToDisk(snapshot);
                notifyListeners(changed);
                return ok;
            }

            public void apply() {
                List<String> changed = applyToMemory();
                final Map<String, Object> snapshot;
                synchronized (XmlSharedPreferences.this) {
                    snapshot = new LinkedHashMap<String, Object>(map);
                }
                new Thread(() -> writeToDisk(snapshot),
                        "vclone-prefs").start();
                notifyListeners(changed);
            }
        }
    }

    // ==================================================================
    // Instrumentation: stub activity -> clone activity swap
    // ==================================================================

    static final class PendingActivity {
        String targetClass;
        Intent origIntent;
        ActivityInfo info;
    }

    static final class CloneInstrumentation extends Instrumentation {
        private final Context hostCtx;
        private final Instrumentation original;
        private final int slot;
        private boolean nativeLibsLogged;
        private String pmIdentityCache;
        private final Map<Activity, PendingActivity> pending =
                Collections.synchronizedMap(
                        new WeakHashMap<Activity, PendingActivity>());

        CloneInstrumentation(Context hostCtx,
                             Instrumentation original, int slot) {
            this.hostCtx = hostCtx;
            this.original = original;
            this.slot = slot;
        }

        @Override public Activity newActivity(ClassLoader cl,
                String className, Intent intent)
                throws ClassNotFoundException, IllegalAccessException,
                InstantiationException {
            if (className != null && className.startsWith(
                    "com.mdauto.VirtualClone$Stub")
                    && intent != null
                    && intent.hasExtra(EXTRA_CLONE_ID)) {
                String cloneId = intent.getStringExtra(EXTRA_CLONE_ID);
                String target = intent.getStringExtra(EXTRA_TARGET);
                // v31 crash-loop guard: repeated attach/onCreate
                // crashes must not relaunch into a black-screen
                // loop; show the error screen once instead.
                if (cloneCrashLooping(hostCtx, cloneId)
                        || cloneCrashLoopingSlot(hostCtx, slot)) {
                    CloneLogs.log(hostCtx, cloneId, CloneLogs.CRASH,
                            "Crash-loop guard: refusing to relaunch "
                                    + target + " during backoff; "
                                    + "error screen shown instead");
                    intent.putExtra(EXTRA_ERROR,
                            "Crash loop stopped: this clone crashed "
                                    + "repeatedly while starting, so "
                                    + "MDAuto stopped relaunching it "
                                    + "instead of looping on a black "
                                    + "screen. Tap Retry to try "
                                    + "again, or check the clone "
                                    + "crash log for the cause.");
                    intent.putExtra(EXTRA_SLOT_BUSY, false);
                    return new StubErrorActivity();
                }
                try {
                    CloneLogs.log(hostCtx, cloneId,
                            CloneLogs.GENERAL,
                            "STAGE [launching] newActivity stub "
                                    + className + " target "
                                    + target);
                    Engine e = ensureLoaded(hostCtx, cloneId);
                    CloneLogs.stageBoundFast("running",
                            "newActivity engine-ready target "
                                    + target);
                    intent.setExtrasClassLoader(e.classLoader);
                    Intent orig = intent.getParcelableExtra(
                            EXTRA_ORIG_INTENT);
                    if (orig != null)
                        orig.setExtrasClassLoader(e.classLoader);
                    ActivityInfo info = e.activities.get(target);
                    String realClass = info != null
                            && info.targetActivity != null
                            ? info.targetActivity : target;
                    // v33 pre-attach hardening: the framework
                    // calls Activity.attach (PhoneWindow creation
                    // + Settings provider query) immediately after
                    // newActivity returns, BEFORE callActivityOnCreate
                    // / fixup can sanitize anything. So sweep the
                    // provider cache (fixed ArrayMap iteration),
                    // re-prewarm Settings through the host, and
                    // re-sanitize the host base attribution NOW.
                    CloneIdentity.wrapCachedExternalProviders(e);
                    // Prewarming is 27 Settings binder queries;
                    // it only has to happen before the first
                    // attach in this process, not per activity.
                    if (!e.settingsPrewarmed) {
                        e.settingsPrewarmed = true;
                        CloneIdentity.prewarmSettingsProvider(e);
                        CloneIdentity
                                .wrapCachedExternalProviders(e);
                    }
                    try {
                        Context base = hostCtx;
                        while (base instanceof ContextWrapper)
                            base = ((ContextWrapper) base)
                                    .getBaseContext();
                        CloneIdentity
                                .sanitizeBaseContextAttribution(e,
                                        base);
                    } catch (Throwable ignored) {}
                    try {
                        Thread.currentThread()
                                .setContextClassLoader(
                                        e.classLoader);
                    } catch (Throwable ignored) {}
                    if (!nativeLibsLogged) {
                        nativeLibsLogged = true;
                        CloneLogs.logBound(CloneLogs.GENERAL,
                                loadedNativeLibs(e));
                    }
                    CloneLogs.stageBoundFast("running",
                            "activity-loadClass " + realClass
                                    + " (static init may load "
                                    + "native libs)");
                    Class<?> clazz = e.classLoader.loadClass(realClass);
                    CloneLogs.stageBoundFast("running",
                            "activity-instantiate " + realClass);
                    Activity activity = (Activity) clazz.newInstance();
                    CloneV39.rescanNativeRedirect(e,
                            "after activity instantiate "
                                    + realClass);
                    PendingActivity p = new PendingActivity();
                    p.targetClass = target;
                    p.origIntent = orig;
                    p.info = info;
                    pending.put(activity, p);
                    CloneLogs.stageBoundFast("running",
                            "activity-instantiated " + realClass
                                    + "; returning to framework, "
                                    + "next is Activity.attach "
                                    + "(PhoneWindow + Settings "
                                    + "query), then fixup/onCreate");
                    return activity;
                } catch (Throwable error) {
                    CloneLogs.stage(hostCtx, cloneId, "crashed",
                            "newActivity-failed " + target + ": "
                                    + error);
                    CloneLogs.logSync(hostCtx, cloneId,
                            CloneLogs.CRASH,
                            "Activity start failed for " + target
                                    + ":\n" + stackTrace(error));
                    boolean busy = error instanceof CloneLoadException
                            && ((CloneLoadException) error).slotBusy;
                    intent.putExtra(EXTRA_ERROR,
                            String.valueOf(error) + "\n\n"
                                    + stackTrace(error));
                    intent.putExtra(EXTRA_SLOT_BUSY, busy);
                    return new StubErrorActivity();
                }
            }
            return original.newActivity(cl, className, intent);
        }

        /**
         * Re-host a framework-created stub activity as the clone's
         * real activity before its onCreate runs.
         *
         * Root cause of the v27 Telegram crash
         * (Resources.NotFoundException: Resource ID #0x7f0801f4 in
         * LaunchActivity.onCreate -> getDrawable): the framework
         * attaches the activity with the HOST base context and
         * calls activity.setTheme(stubTheme) before
         * callActivityOnCreate. ContextThemeWrapper.setTheme ->
         * initializeTheme -> getResources() caches the HOST
         * Resources in ContextThemeWrapper.mResources (and the
         * host theme in mTheme / mThemeResource). The old fixup
         * replaced mBase and cleared mTheme/mInflater but NOT
         * mResources/mThemeResource, so activity.getResources()
         * kept returning MDAuto's resource table, in which the
         * clone's 0x7f........ ids do not exist. Both apps use
         * package id 0x7f, so the id looked plausible while
         * pointing into the wrong table.
         *
         * Fix: clear every ContextThemeWrapper cache
         * (mResources, mTheme, mThemeResource, mInflater) around
         * the base-context swap, re-run attachBaseContext with
         * the clone context when the clone activity overrides it
         * (so anything it cached/wrapped there is clone-based),
         * apply the clone activity/application theme against
         * clone resources, then verify activity.getResources() /
         * getAssets() really are the clone's before onCreate.
         * A verification failure throws, so the clone error
         * screen shows the real cause instead of an obscure
         * NotFoundException inside the clone.
         */
        private void fixup(Activity activity) throws Exception {
            PendingActivity p = pending.remove(activity);
            if (p == null) return;
            // v33: reaching fixup proves Activity.attach
            // (PhoneWindow + Settings query) survived.
            CloneLogs.stageBoundFast("running",
                    "activity-attach-done fixup-start "
                            + p.targetClass);
            if (loaded == null)
                throw new IllegalStateException(
                        "Clone engine not loaded for activity "
                                + activity.getClass().getName());
            Engine e = loaded;
            Context origBase = activity.getBaseContext();
            // v32: the framework base ContextImpl was created
            // from the swapped LoadedApk, so its package/
            // attribution fields carry the original package;
            // system/external provider calls built from it fail
            // the uid check. Point the framework base at the
            // host attribution (CloneContext still presents the
            // original package/hash/signature to clone code) and
            // re-sweep the provider cache for this activity.
            {
                Context frameworkBase = origBase;
                while (frameworkBase instanceof ContextWrapper)
                    frameworkBase = ((ContextWrapper) frameworkBase)
                            .getBaseContext();
                CloneIdentity.sanitizeBaseContextAttribution(e,
                        frameworkBase);
            }
            CloneIdentity.wrapCachedExternalProviders(e);
            CloneContext wrapper = origBase instanceof CloneContext
                    && ((CloneContext) origBase).engine == e
                    ? (CloneContext) origBase
                    : new CloneContext(e, origBase);
            // Keep clone resources in the current configuration
            // (density/locale/font scale of the stub context)
            // before any theme is created from them.
            try {
                e.resources.updateConfiguration(
                        origBase.getResources().getConfiguration(),
                        origBase.getResources()
                                .getDisplayMetrics());
            } catch (Throwable error) {
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "Clone resources configuration update "
                                + "failed: " + error);
            }
            clearThemeWrapperCaches(activity);
            boolean overridesAttach =
                    declaresAttachBaseContext(activity.getClass());
            if (overridesAttach) {
                // The clone activity wrapped/cached the host base
                // in its attachBaseContext (AppCompat and many
                // apps do). Run it again with the clone context
                // so its wrapper and caches are clone-based.
                try {
                    setField(activity, ContextWrapper.class,
                            "mBase", null);
                    attachBaseContext(activity, wrapper);
                } catch (Throwable error) {
                    CloneLogs.logBound(CloneLogs.GENERAL,
                            "Re-attachBaseContext failed for "
                                    + activity.getClass().getName()
                                    + ", setting clone base "
                                    + "directly: " + error);
                    setField(activity, ContextWrapper.class,
                            "mBase", wrapper);
                }
                // The override may have recreated theme/resources
                // caches; clear them again so they rebuild from
                // the clone base below.
                clearThemeWrapperCaches(activity);
            } else {
                setField(activity, ContextWrapper.class, "mBase",
                        wrapper);
            }
            try {
                setField(activity, Activity.class, "mApplication",
                        effectiveApplication(e));
            } catch (Throwable error) {
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "Activity mApplication swap failed: "
                                + error);
            }
            if (p.origIntent != null) {
                try {
                    setField(activity, Activity.class, "mIntent",
                            p.origIntent);
                } catch (Throwable ignored) {}
                activity.setIntent(p.origIntent);
            }
            try {
                setField(activity, Activity.class, "mComponent",
                        new ComponentName(e.origPkg, p.targetClass));
            } catch (Throwable ignored) {}
            if (p.info != null) {
                try {
                    ActivityInfo copy = CloneIdentity.activityInfo(
                            e, p.info.name);
                    if (copy == null) {
                        copy = new ActivityInfo(p.info);
                        copy.packageName = e.origPkg;
                        copy.applicationInfo =
                                e.spoofedApplicationInfo();
                    }
                    setField(activity, Activity.class,
                            "mActivityInfo", copy);
                } catch (Throwable ignored) {}
            }
            int theme = p.info != null && p.info.theme != 0
                    ? p.info.theme
                    : e.packageInfo.applicationInfo.theme;
            int effectiveTheme = theme != 0 ? theme
                    : android.R.style.Theme_DeviceDefault;
            try {
                activity.setTheme(effectiveTheme);
            } catch (Throwable error) {
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "Clone activity setTheme(0x"
                                + Integer.toHexString(effectiveTheme)
                                + ") failed, using DeviceDefault: "
                                + error);
                clearThemeWrapperCaches(activity);
                activity.setTheme(
                        android.R.style.Theme_DeviceDefault);
            }
            // Verify before onCreate: the activity must resolve
            // resources/assets from the clone table, not the
            // host's. Identity of the AssetManager is the check
            // (an override-configuration Resources over the same
            // clone assets is also correct).
            Resources actRes = activity.getResources();
            boolean resOk = actRes != null
                    && actRes.getAssets() == e.assets;
            if (!resOk) {
                try {
                    setField(activity,
                            android.view.ContextThemeWrapper.class,
                            "mResources", e.resources);
                    actRes = activity.getResources();
                    resOk = actRes != null
                            && actRes.getAssets() == e.assets;
                } catch (Throwable error) {
                    CloneLogs.logBound(CloneLogs.GENERAL,
                            "Explicit mResources set failed: "
                                    + error);
                }
            }
            boolean assetsOk = activity.getAssets() == e.assets;
            String themeName;
            try {
                themeName = e.resources.getResourceEntryName(
                        effectiveTheme);
            } catch (Throwable error) {
                themeName = "(unresolved: " + error + ")";
            }
            CloneLogs.logBound(CloneLogs.LIFECYCLE,
                    "Activity fixup " + p.targetClass
                            + ": base=" + activity.getBaseContext()
                                    .getClass().getName()
                            + " overridesAttachBaseContext="
                            + overridesAttach
                            + " theme=0x"
                            + Integer.toHexString(effectiveTheme)
                            + " (" + themeName + ")"
                            + " resourcesAreClone=" + resOk
                            + " assetsAreClone=" + assetsOk
                            + " package=" + activity.getPackageName()
                    + " opPackage=" + activity.getOpPackageName()
                    + " pmPackageInfo="
                    + pmIdentityName(e));
            if (!resOk)
                throw new IllegalStateException(
                        "Clone resources were not attached to "
                                + p.targetClass + ": activity "
                                + "resources still belong to the "
                                + "host app, so clone resource ids "
                                + "would throw "
                                + "Resources.NotFoundException. "
                                + "Clone APKs: " + e.apkPaths);
            if (p.info != null) {
                if (p.info.screenOrientation
                        != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
                    try {
                        activity.setRequestedOrientation(
                                p.info.screenOrientation);
                    } catch (Throwable ignored) {}
                try {
                    activity.getWindow().setSoftInputMode(
                            p.info.softInputMode != 0
                                    ? p.info.softInputMode
                                    : android.view.WindowManager
                                            .LayoutParams
                                            .SOFT_INPUT_ADJUST_UNSPECIFIED);
                } catch (Throwable ignored) {}
                CharSequence title = null;
                if (p.info.labelRes != 0) {
                    try {
                        title = e.resources.getText(
                                p.info.labelRes);
                    } catch (Throwable ignored) {}
                }
                if (title == null)
                    title = p.info.nonLocalizedLabel;
                activity.setTitle(title != null ? title : e.guestLabel);
            }
            // Recents label/icon of the clone task. The icon
            // is decoded once per engine, not on every activity
            // fixup on the main thread.
            try {
                if (!e.taskIconLoaded) {
                    e.taskIconLoaded = true;
                    File iconFile = new File(e.dir, "icon.png");
                    if (iconFile.exists())
                        e.taskIcon = android.graphics.BitmapFactory
                                .decodeFile(
                                        iconFile.getAbsolutePath());
                }
                Bitmap icon = e.taskIcon;
                activity.setTaskDescription(
                        new ActivityManager.TaskDescription(
                                e.guestLabel, icon));
            } catch (Throwable ignored) {}
        }

        /** Drop every ContextThemeWrapper cache that can pin the
         *  host Resources/theme/inflater on the activity. Each
         *  field is best effort across Android versions, but a
         *  failure is logged instead of silently ignored. */
        private void clearThemeWrapperCaches(Activity activity) {
            Class<?> owner =
                    android.view.ContextThemeWrapper.class;
            for (String field : new String[]{"mResources", "mTheme",
                    "mInflater"}) {
                try {
                    setField(activity, owner, field, null);
                } catch (Throwable error) {
                    CloneLogs.logBound(CloneLogs.GENERAL,
                            "Clearing ContextThemeWrapper." + field
                                    + " failed: " + error);
                }
            }
            try {
                setField(activity, owner, "mThemeResource", 0);
            } catch (Throwable error) {
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "Clearing ContextThemeWrapper.mThemeResource"
                                + " failed: " + error);
            }
        }

        /** True when the clone activity (or a library superclass
         *  such as AppCompatActivity) overrides attachBaseContext
         *  below android.app.Activity. */
        private boolean declaresAttachBaseContext(Class<?> clazz) {
            Class<?> c = clazz;
            while (c != null && c != Activity.class) {
                try {
                    c.getDeclaredMethod("attachBaseContext",
                            Context.class);
                    return true;
                } catch (NoSuchMethodException e) {
                    c = c.getSuperclass();
                }
            }
            return false;
        }

        private String pmIdentityName(Engine e) {
            if (pmIdentityCache != null) return pmIdentityCache;
            try {
                PackageInfo pi = e.appContext.getPackageManager()
                        .getPackageInfo(e.origPkg,
                                PackageManager.GET_SIGNATURES);
                pmIdentityCache = pi.packageName + " "
                        + pi.versionName
                        + " sigs=" + (pi.signatures == null ? 0
                                : pi.signatures.length)
                        + " dataDir="
                        + pi.applicationInfo.dataDir;
                return pmIdentityCache;
            } catch (Throwable error) {
                return "(failed: " + error + ")";
            }
        }

        private void lifecycle(String event, Activity activity) {
            if (loaded != null && activity != null
                    && !(activity instanceof StubErrorActivity)) {
                CloneLogs.logBound(CloneLogs.LIFECYCLE,
                        "Activity." + event + " "
                                + activity.getClass().getName());
                if (CloneLogs.verboseOn())
                CloneLogs.verbose("activity",
                        "Activity." + event, "in",
                        activity.getClass().getName(),
                        CloneLogs.describe(activity.getIntent()),
                        "");
                // v33: mirror key lifecycle into the general log
                // so one log tells the whole launch story (v32
                // general log naturally stopped at "Clone
                // loaded" while lifecycle/crash went elsewhere).
                if ("onCreate".equals(event)
                        || "onStart".equals(event)
                        || "onResume".equals(event)
                        || "onDestroy".equals(event))
                    CloneLogs.logBound(CloneLogs.GENERAL,
                            "Activity." + event + " "
                                    + activity.getClass()
                                            .getName());
            }
        }

        @Override public void callActivityOnCreate(Activity activity,
                                                   Bundle icicle) {
            try {
                fixup(activity);
            } catch (Throwable error) {
                showActivityError(activity, error);
                return;
            }
            lifecycle("onCreate", activity);
            CloneLogs.stageBoundFast("running",
                    "activity-onCreate-start "
                            + activity.getClass().getName());
            try {
                super.callActivityOnCreate(activity, icicle);
                CloneLogs.stageBoundFast("running",
                        "activity-onCreate-done "
                                + activity.getClass().getName());
                if (!nativeLibsLogged) {
                    nativeLibsLogged = true;
                    CloneLogs.logBound(CloneLogs.GENERAL,
                            loadedNativeLibs(loaded));
                }
                installCloneCrashHandler(hostCtx,
                        "after activity onCreate");
            } catch (Throwable error) {
                showActivityError(activity, error);
            }
        }

        @Override public void callActivityOnPostCreate(
                Activity activity, Bundle icicle) {
            CloneLogs.stageBoundFast("running",
                    "activity-onPostCreate "
                            + activity.getClass().getName());
            try {
                super.callActivityOnPostCreate(activity, icicle);
            } catch (Throwable error) {
                showActivityError(activity, error);
            }
        }

        @Override public void callActivityOnCreate(Activity activity,
                Bundle icicle,
                android.os.PersistableBundle persistentState) {
            try {
                fixup(activity);
            } catch (Throwable error) {
                showActivityError(activity, error);
                return;
            }
            lifecycle("onCreate", activity);
            try {
                super.callActivityOnCreate(activity, icicle,
                        persistentState);
            } catch (Throwable error) {
                showActivityError(activity, error);
            }
        }

        @Override public void callActivityOnNewIntent(
                Activity activity, Intent intent) {
            if (intent != null && loaded != null
                    && intent.hasExtra(EXTRA_ORIG_INTENT)) {
                try {
                    intent.setExtrasClassLoader(loaded.classLoader);
                    Intent orig = intent.getParcelableExtra(
                            EXTRA_ORIG_INTENT);
                    if (orig != null) {
                        orig.setExtrasClassLoader(loaded.classLoader);
                        intent = orig;
                    }
                } catch (Throwable ignored) {}
            }
            lifecycle("onNewIntent", activity);
            super.callActivityOnNewIntent(activity, intent);
        }

        // Hidden framework entry point (not in the public SDK):
        // declaring it here overrides it at runtime, like the
        // execStartActivity hooks below.
        public void callActivityOnConfigurationChanged(
                Activity activity, Configuration newConfig) {
            // The clone Resources instance is manual (not
            // ResourcesManager-managed), so push configuration
            // changes into it before the clone sees them.
            if (loaded != null && newConfig != null) {
                try {
                    loaded.resources.updateConfiguration(
                            new Configuration(newConfig),
                            activity.getResources()
                                    .getDisplayMetrics());
                    if (loaded.appContext != null)
                        loaded.appContext.invalidateTheme();
                } catch (Throwable ignored) {}
            }
            try {
                Method m = Instrumentation.class.getDeclaredMethod(
                        "callActivityOnConfigurationChanged",
                        Activity.class, Configuration.class);
                m.setAccessible(true);
                m.invoke(original, activity, newConfig);
            } catch (InvocationTargetException e) {
                Throwable cause = e.getCause();
                if (cause instanceof RuntimeException)
                    throw (RuntimeException) cause;
                throw new RuntimeException(cause);
            } catch (Throwable e) {
                activity.onConfigurationChanged(newConfig);
            }
        }

        @Override public void callActivityOnStart(Activity activity) {
            lifecycle("onStart", activity);
            try {
                super.callActivityOnStart(activity);
            } catch (Throwable error) {
                // After an onCreate error the framework still
                // dispatches onStart; FragmentActivity then
                // dies on a null FragmentManagerViewModel and
                // kills the slot (2026-12-17 Telegraph log).
                showActivityError(activity, error);
            }
        }

        @Override public void callActivityOnRestart(
                Activity activity) {
            lifecycle("onRestart", activity);
            super.callActivityOnRestart(activity);
        }

        @Override public void callActivityOnResume(Activity activity) {
            lifecycle("onResume", activity);
            CloneLogs.stageBoundFast("running",
                    "activity-onResume-start "
                            + activity.getClass().getName());
            try {
                super.callActivityOnResume(activity);
                CloneLogs.stageBoundFast("resumed",
                        "activity-resumed "
                                + activity.getClass().getName());
                // Reached the foreground: not a crash loop.
                if (loaded != null
                        && !(activity instanceof StubErrorActivity))
                    clearCloneCrashGuard(hostCtx, loaded.cloneId);
            } catch (Throwable error) {
                showActivityError(activity, error);
            }
        }

        @Override public void callActivityOnPause(Activity activity) {
            lifecycle("onPause", activity);
            try {
                super.callActivityOnPause(activity);
            } catch (Throwable error) {
                showActivityError(activity, error);
            }
        }

        @Override public void callActivityOnStop(Activity activity) {
            lifecycle("onStop", activity);
            try {
                super.callActivityOnStop(activity);
            } catch (Throwable error) {
                showActivityError(activity, error);
            }
        }

        @Override public void callActivityOnDestroy(
                Activity activity) {
            lifecycle("onDestroy", activity);
            CloneLogs.stageBoundFast("destroyed",
                    "activity-destroyed "
                            + activity.getClass().getName());
            super.callActivityOnDestroy(activity);
        }

        private void showActivityError(Activity activity,
                                       Throwable error) {
            // Guest onCreate may throw before super.onCreate;
            // without this the framework then kills the slot
            // with SuperNotCalledException and the error
            // screen never shows (2026-12-17 Telegraph log).
            try {
                if (activity != null)
                    setField(activity, Activity.class,
                            "mCalled", Boolean.TRUE);
            } catch (Throwable ignored) {}
            CloneLogs.stageBound("crashed",
                    "activity-error " + error);
            CloneLogs.logBoundSync(CloneLogs.CRASH,
                    "Activity error in "
                    + (activity == null ? "?"
                            : activity.getClass().getName())
                    + ":\n" + stackTrace(error));
            try {
                activity.setContentView(errorView(activity,
                        loaded != null ? loaded.label : "Clone",
                        stackTrace(error),
                        loaded != null ? loaded.cloneId : null,
                        false));
            } catch (Throwable ignored) {
                // Re-throw into the crash handler, which shows the
                // clone error screen from the main process.
                if (error instanceof RuntimeException)
                    throw (RuntimeException) error;
                throw new RuntimeException(error);
            }
        }

        // Hidden framework entry points: declaring them here
        // overrides them at runtime even though they are not in the
        // public SDK. Internal clone activity starts are redirected
        // to the slot stub; everything else passes through to the
        // original instrumentation via reflection.
        public Instrumentation.ActivityResult execStartActivity(
                Context who, IBinder contextThread, IBinder token,
                Activity target, Intent intent, int requestCode,
                Bundle options) {
            Intent redirected = loaded != null
                    ? redirectActivityIntent(loaded, intent)
                    : fixHostComponent(intent);
            return invokeOriginalExec("execStartActivity",
                    new Class<?>[]{Context.class, IBinder.class,
                            IBinder.class, Activity.class, Intent.class,
                            int.class, Bundle.class},
                    new Object[]{who, contextThread, token, target,
                            redirected, requestCode, options},
                    who, redirected);
        }

        public Instrumentation.ActivityResult execStartActivities(
                Context who, IBinder contextThread, IBinder token,
                Activity target, Intent[] intents, Bundle options) {
            Intent[] redirected = intents;
            if (loaded != null && intents != null) {
                redirected = new Intent[intents.length];
                for (int i = 0; i < intents.length; i++)
                    redirected[i] = redirectActivityIntent(loaded,
                            intents[i]);
            }
            return invokeOriginalExec("execStartActivities",
                    new Class<?>[]{Context.class, IBinder.class,
                            IBinder.class, Activity.class,
                            Intent[].class, Bundle.class},
                    new Object[]{who, contextThread, token, target,
                            redirected, options},
                    who, redirected != null && redirected.length > 0
                            ? redirected[0] : null);
        }

        public Instrumentation.ActivityResult execStartActivityAsUser(
                Context who, IBinder contextThread, IBinder token,
                Activity target, Intent intent, int requestCode,
                Bundle options, UserHandle user) {
            Intent redirected = loaded != null
                    ? redirectActivityIntent(loaded, intent) : intent;
            return invokeOriginalExec("execStartActivityAsUser",
                    new Class<?>[]{Context.class, IBinder.class,
                            IBinder.class, Activity.class, Intent.class,
                            int.class, Bundle.class, UserHandle.class},
                    new Object[]{who, contextThread, token, target,
                            redirected, requestCode, options, user},
                    who, redirected);
        }

        private Instrumentation.ActivityResult invokeOriginalExec(
                String name, Class<?>[] types, Object[] args,
                Context who, Intent fallbackIntent) {
            try {
                Method m = Instrumentation.class.getDeclaredMethod(
                        name, types);
                m.setAccessible(true);
                Object result = m.invoke(original, args);
                return (Instrumentation.ActivityResult) result;
            } catch (InvocationTargetException e) {
                Throwable cause = e.getCause();
                if (cause instanceof RuntimeException)
                    throw (RuntimeException) cause;
                throw new RuntimeException(cause);
            } catch (Throwable e) {
                // Reflection blocked on this Android version. A
                // plain startActivity would re-enter this method,
                // so fail clearly instead of recursing; the clone
                // error screen shows this.
                throw new RuntimeException(
                        "Virtual-space activity start hook is not "
                                + "available on this Android version",
                        e);
            }
        }
    }

    // ==================================================================
    // Stub components (predeclared in the manifest, one set per slot)
    // ==================================================================

    /** Only runs if the instrumentation hook could not be installed;
     *  normally the stub instance is swapped for the clone activity
     *  before onCreate. Shows a clear error instead of crashing. */
    public static abstract class StubActivityBase extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            String cloneId = getIntent() == null ? null
                    : getIntent().getStringExtra(EXTRA_CLONE_ID);
            setContentView(errorView(this, "MDAuto clone",
                    "The virtual-space hook could not be installed in "
                            + "this process, so the clone activity "
                            + "cannot be hosted on this Android "
                            + "version.",
                    cloneId, false));
        }
    }

    public static abstract class StubServiceBase extends Service {
        abstract int slot();
        abstract int index();
        private final Map<String, IBinder> boundBinders =
                new HashMap<String, IBinder>();

        @Override public void onCreate() {
            super.onCreate();
            try {
                Engine e = ensureLoaded(this, null);
                synchronized (e.stubServices) {
                    e.stubServices.put(index(), this);
                }
            } catch (Throwable ignored) {}
        }

        private Service cloneService(Intent intent) throws Exception {
            String cloneId = intent == null ? null
                    : intent.getStringExtra(EXTRA_CLONE_ID);
            String target = intent == null ? null
                    : intent.getStringExtra(EXTRA_TARGET);
            Engine e = ensureLoaded(this, cloneId);
            if (target == null) throw new Exception("No target");
            synchronized (e.cloneServices) {
                Service service = e.cloneServices.get(target);
                if (service != null) return service;
                Class<?> clazz = e.classLoader.loadClass(target);
                service = (Service) clazz.newInstance();
                attachService(e, service, target);
                e.cloneServices.put(target, service);
                CloneLogs.logBound(CloneLogs.LIFECYCLE,
                        "Service.onCreate " + target);
                service.onCreate();
                return service;
            }
        }

        private void attachService(Engine e, Service service,
                                   String target) {
            try {
                setField(service, ContextWrapper.class, "mBase",
                        new CloneContext(e, getBaseContext()));
            } catch (Throwable ignored) {}
            try {
                setField(service, Service.class, "mApplication",
                        effectiveApplication(e));
            } catch (Throwable ignored) {}
            try {
                setField(service, Service.class, "mClassName", target);
            } catch (Throwable ignored) {}
            for (String field : new String[]{"mToken", "mThread",
                    "mActivityManager"}) {
                try {
                    Object value = getField(this, Service.class, field);
                    setField(service, Service.class, field, value);
                } catch (Throwable ignored) {}
            }
        }

        private Intent origIntent(Intent intent, Engine e) {
            if (intent == null) return null;
            try {
                intent.setExtrasClassLoader(e.classLoader);
                Intent orig = intent.getParcelableExtra(
                        EXTRA_ORIG_INTENT);
                if (orig != null) {
                    orig.setExtrasClassLoader(e.classLoader);
                    return orig;
                }
            } catch (Throwable ignored) {}
            return intent;
        }

        @Override public int onStartCommand(Intent intent, int flags,
                                            int startId) {
            try {
                Service service = cloneService(intent);
                Engine e = loaded;
                CloneLogs.logBound(CloneLogs.LIFECYCLE,
                        "Service.onStartCommand "
                                + intent.getStringExtra(EXTRA_TARGET)
                                + " startId=" + startId);
                return service.onStartCommand(
                        origIntent(intent, e), flags, startId);
            } catch (Throwable error) {
                CloneLogs.logBound(CloneLogs.CRASH,
                        "Service start failed:\n"
                                + stackTrace(error));
                stopSelf(startId);
                return Service.START_NOT_STICKY;
            }
        }

        @Override public IBinder onBind(Intent intent) {
            try {
                Service service = cloneService(intent);
                String target = intent.getStringExtra(EXTRA_TARGET);
                CloneLogs.logBound(CloneLogs.LIFECYCLE,
                        "Service.onBind " + target);
                IBinder binder = service.onBind(
                        origIntent(intent, loaded));
                if (target != null)
                    boundBinders.put(target, binder);
                return binder;
            } catch (Throwable error) {
                return null;
            }
        }

        @Override public boolean onUnbind(Intent intent) {
            boolean result = false;
            if (loaded != null && intent != null) {
                String target = intent.getStringExtra(EXTRA_TARGET);
                Service service;
                synchronized (loaded.cloneServices) {
                    service = target == null ? null
                            : loaded.cloneServices.get(target);
                }
                if (service != null) {
                    try {
                        result = service.onUnbind(
                                origIntent(intent, loaded));
                    } catch (Throwable ignored) {}
                }
            }
            return result;
        }

        @Override public void onRebind(Intent intent) {
            if (loaded != null && intent != null) {
                String target = intent.getStringExtra(EXTRA_TARGET);
                Service service;
                synchronized (loaded.cloneServices) {
                    service = target == null ? null
                            : loaded.cloneServices.get(target);
                }
                if (service != null) {
                    try {
                        service.onRebind(origIntent(intent, loaded));
                    } catch (Throwable ignored) {}
                }
            }
        }

        @Override public void onDestroy() {
            if (loaded != null) {
                List<Service> hosted = new ArrayList<Service>();
                synchronized (loaded.cloneServices) {
                    for (Map.Entry<String, Service> entry
                            : new ArrayList<Map.Entry<String, Service>>(
                                    loaded.cloneServices.entrySet())) {
                        if (loaded.serviceStubIndex(entry.getKey())
                                == index()) {
                            hosted.add(entry.getValue());
                            loaded.cloneServices.remove(entry.getKey());
                        }
                    }
                }
                for (Service s : hosted) {
                    CloneLogs.logBound(CloneLogs.LIFECYCLE,
                            "Service.onDestroy "
                                    + s.getClass().getName());
                    try { s.onDestroy(); } catch (Throwable ignored) {}
                }
                synchronized (loaded.stubServices) {
                    loaded.stubServices.remove(index());
                }
            }
            super.onDestroy();
        }

        @Override public void onConfigurationChanged(
                Configuration newConfig) {
            super.onConfigurationChanged(newConfig);
            forEachHosted(s -> s.onConfigurationChanged(newConfig));
        }
        @Override public void onLowMemory() {
            super.onLowMemory();
            forEachHosted(s -> s.onLowMemory());
        }
        @Override public void onTrimMemory(int level) {
            super.onTrimMemory(level);
            forEachHosted(s -> s.onTrimMemory(level));
        }
        @Override public void onTaskRemoved(Intent rootIntent) {
            forEachHosted(s -> s.onTaskRemoved(rootIntent));
            super.onTaskRemoved(rootIntent);
        }

        private interface ServiceAction { void run(Service s); }
        private void forEachHosted(ServiceAction action) {
            if (loaded == null) return;
            List<Service> hosted = new ArrayList<Service>();
            synchronized (loaded.cloneServices) {
                for (Map.Entry<String, Service> entry
                        : loaded.cloneServices.entrySet())
                    if (loaded.serviceStubIndex(entry.getKey())
                            == index())
                        hosted.add(entry.getValue());
            }
            for (Service s : hosted) {
                try { action.run(s); } catch (Throwable ignored) {}
            }
        }
    }

    public static abstract class StubProviderBase
            extends ContentProvider {
        abstract int slot();
        abstract int index();

        @Override public boolean onCreate() {
            try {
                ensureLoaded(getContext(), null);
            } catch (Throwable ignored) {
                // Do not fail provider installation: the load error
                // is shown on the clone error screen at launch.
            }
            return true;
        }

        private ContentProvider routed(Uri uri) {
            if (loaded != null) {
                try {
                    Thread.currentThread().setContextClassLoader(
                            loaded.classLoader);
                } catch (Throwable ignored) {}
            }
            if (loaded == null) {
                try { ensureLoaded(getContext(), null); }
                catch (Throwable ignored) { return null; }
            }
            return cloneProviderFor(loaded, index(), uri);
        }

        private Uri toCloneUri(ContentProvider p, Uri uri) {
            return rewriteAuthority(uri,
                    originalAuthorityFor(loaded, p));
        }

        @Override public Cursor query(Uri uri, String[] projection,
                String selection, String[] selectionArgs,
                String sortOrder) {
            ContentProvider p = routed(uri);
            if (p == null) return null;
            return p.query(toCloneUri(p, uri), projection, selection,
                    selectionArgs, sortOrder);
        }

        @Override public Cursor query(Uri uri, String[] projection,
                String selection, String[] selectionArgs,
                String sortOrder, CancellationSignal signal) {
            ContentProvider p = routed(uri);
            if (p == null) return null;
            return p.query(toCloneUri(p, uri), projection, selection,
                    selectionArgs, sortOrder, signal);
        }

        @Override public String getType(Uri uri) {
            ContentProvider p = routed(uri);
            return p == null ? null : p.getType(toCloneUri(p, uri));
        }

        @Override public Uri insert(Uri uri, ContentValues values) {
            ContentProvider p = routed(uri);
            if (p == null) return null;
            Uri result = p.insert(toCloneUri(p, uri), values);
            return rewriteAuthority(result,
                    stubAuthority(slot(), index()));
        }

        @Override public int bulkInsert(Uri uri,
                                        ContentValues[] values) {
            ContentProvider p = routed(uri);
            return p == null ? 0
                    : p.bulkInsert(toCloneUri(p, uri), values);
        }

        @Override public int delete(Uri uri, String selection,
                                    String[] selectionArgs) {
            ContentProvider p = routed(uri);
            return p == null ? 0 : p.delete(toCloneUri(p, uri),
                    selection, selectionArgs);
        }

        @Override public int update(Uri uri, ContentValues values,
                String selection, String[] selectionArgs) {
            ContentProvider p = routed(uri);
            return p == null ? 0 : p.update(toCloneUri(p, uri),
                    values, selection, selectionArgs);
        }

        @Override public ParcelFileDescriptor openFile(Uri uri,
                String mode) throws java.io.FileNotFoundException {
            ContentProvider p = routed(uri);
            if (p == null)
                throw new java.io.FileNotFoundException(
                        "No clone provider for " + uri);
            return p.openFile(toCloneUri(p, uri), mode);
        }

        @Override public AssetFileDescriptor openAssetFile(Uri uri,
                String mode) throws java.io.FileNotFoundException {
            ContentProvider p = routed(uri);
            if (p == null)
                throw new java.io.FileNotFoundException(
                        "No clone provider for " + uri);
            return p.openAssetFile(toCloneUri(p, uri), mode);
        }

        @Override public String[] getStreamTypes(Uri uri,
                                                 String mime) {
            ContentProvider p = routed(uri);
            return p == null ? null
                    : p.getStreamTypes(toCloneUri(p, uri), mime);
        }

        @Override public Bundle call(String method, String arg,
                                     Bundle extras) {
            ContentProvider p = routed(null);
            return p == null ? null : p.call(method, arg, extras);
        }

        @Override public ContentProviderResult[] applyBatch(
                ArrayList<ContentProviderOperation> operations)
                throws OperationApplicationException {
            ContentProvider p = routed(null);
            if (p == null)
                throw new OperationApplicationException(
                        "No clone provider");
            // Operations arriving through the stub authority carry
            // the stub authority in their Uris; present the
            // original authority to the clone provider.
            String original = originalAuthorityFor(loaded, p);
            ArrayList<ContentProviderOperation> rewritten =
                    new ArrayList<ContentProviderOperation>();
            for (ContentProviderOperation op : operations) {
                Uri uri = op.getUri();
                if (uri == null || original == null
                        || original.equals(uri.getAuthority())) {
                    rewritten.add(op);
                    continue;
                }
                Uri cloneUri = rewriteAuthority(uri, original);
                ContentProviderOperation.Builder builder;
                if (op.isInsert())
                    builder = ContentProviderOperation
                            .newInsert(cloneUri);
                else if (op.isUpdate())
                    builder = ContentProviderOperation
                            .newUpdate(cloneUri);
                else if (op.isDelete())
                    builder = ContentProviderOperation
                            .newDelete(cloneUri);
                else if (op.isAssertQuery())
                    builder = ContentProviderOperation
                            .newAssertQuery(cloneUri);
                else {
                    rewritten.add(op);
                    continue;
                }
                // Operation getters are hidden API; read the
                // backing fields reflectively, best effort.
                try {
                    Object values = getField(op,
                            ContentProviderOperation.class,
                            "mValues");
                    if (values instanceof ContentValues)
                        builder.withValues((ContentValues) values);
                } catch (Throwable ignored) {}
                try {
                    Object selection = getField(op,
                            ContentProviderOperation.class,
                            "mSelection");
                    Object selectionArgs = getField(op,
                            ContentProviderOperation.class,
                            "mSelectionArgs");
                    if (selection instanceof String)
                        builder.withSelection((String) selection,
                                (String[]) selectionArgs);
                } catch (Throwable ignored) {}
                try {
                    Object expected = getField(op,
                            ContentProviderOperation.class,
                            "mExpectedCount");
                    if (expected instanceof Integer)
                        builder.withExpectedCount(
                                (Integer) expected);
                } catch (Throwable ignored) {}
                builder.withYieldAllowed(op.isYieldAllowed());
                rewritten.add(builder.build());
            }
            return p.applyBatch(rewritten);
        }
    }

    public static abstract class StubReceiverBase
            extends BroadcastReceiver {
        abstract int slot();

        @Override public void onReceive(Context ctx, Intent intent) {
            String cloneId = intent == null ? null
                    : intent.getStringExtra(EXTRA_CLONE_ID);
            String target = intent == null ? null
                    : intent.getStringExtra(EXTRA_TARGET);
            if (target == null) return;
            try {
                Engine e = ensureLoaded(ctx, cloneId);
                intent.setExtrasClassLoader(e.classLoader);
                Intent orig = intent.getParcelableExtra(
                        EXTRA_ORIG_INTENT);
                if (orig != null)
                    orig.setExtrasClassLoader(e.classLoader);
                Class<?> clazz = e.classLoader.loadClass(target);
                BroadcastReceiver receiver =
                        (BroadcastReceiver) clazz.newInstance();
                CloneLogs.logBound(CloneLogs.LIFECYCLE,
                        "BroadcastReceiver.onReceive " + target);
                receiver.onReceive(e.appContext,
                        orig != null ? orig : intent);
            } catch (Throwable ignored) {}
        }
    }

    // ==================================================================
    // Error screens
    // ==================================================================

    static View errorView(final Activity activity, String label,
                          String error, final String cloneId,
                          boolean slotBusy) {
        SettingsExtras.Palette pal = SettingsExtras.palette(activity);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(activity, 20);
        box.setPadding(pad, pad, pad, pad);
        box.setBackgroundColor(pal.bg);
        TextView title = new TextView(activity);
        title.setText(label);
        title.setTextSize(20);
        title.setTextColor(pal.text);
        box.addView(title);
        TextView message = new TextView(activity);
        message.setText(slotBusy
                ? "This clone slot is busy running another clone. "
                        + "Close the other clone (remove it from "
                        + "recents) or use the button below to close "
                        + "it and retry.\n\nاین اسلات کلون مشغول اجرای "
                        + "کلون دیگری است."
                : "This clone could not run inside MDAuto's virtual "
                        + "space. Some apps check their signature, "
                        + "process or Google Play services identity, "
                        + "or need native/system features the virtual "
                        + "space cannot provide.\n\nاین کلون داخل فضای "
                        + "مجازی MDAuto اجرا نشد. بعضی برنامه‌ها امضا، "
                        + "پروسه یا هویت Google Play services را بررسی "
                        + "می‌کنند یا به قابلیت‌های سیستمی نیاز دارند "
                        + "که فضای مجازی نمی‌تواند فراهم کند.");
        message.setTextSize(14);
        message.setTextColor(pal.muted);
        message.setPadding(0, Ui.dp(activity, 10), 0,
                Ui.dp(activity, 10));
        box.addView(message);
        if (cloneId != null) {
            Button retry = new Button(activity);
            retry.setText(slotBusy
                    ? "Close other clone and retry / بستن کلون دیگر و تلاش دوباره"
                    : "Retry / تلاش دوباره");
            retry.setOnClickListener(v -> retryClone(activity,
                    cloneId));
            box.addView(retry);
        }
        Button back = new Button(activity);
        back.setText("Back to clones / بازگشت به کلون‌ها");
        back.setOnClickListener(v -> {
            Intent i = AppClone.intent(activity);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            activity.startActivity(i);
            activity.finish();
        });
        box.addView(back);
        TextView detail = new TextView(activity);
        detail.setText(error);
        detail.setTextSize(11);
        detail.setTextColor(pal.muted);
        detail.setTextIsSelectable(true);
        detail.setPadding(0, Ui.dp(activity, 14), 0, 0);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(detail);
        box.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        return box;
    }

    /** Retry from inside a slot process: ask the main process to
     *  relaunch after this process dies, then kill the slot. */
    static void retryClone(Activity activity, String cloneId) {
        // Explicit user retry always clears the crash-loop guard.
        clearCloneCrashGuard(activity, cloneId);
        if (isCloneProcess(activity)) {
            Intent relaunch = new Intent(activity,
                    AppClone.ActionReceiver.class);
            relaunch.putExtra(AppClone.EXTRA_CLONE, cloneId);
            relaunch.putExtra("relaunch_delay_ms", 900);
            activity.sendBroadcast(relaunch);
            activity.finish();
            Process.killProcess(Process.myPid());
        } else {
            try {
                touchLaunch(activity, cloneId);
                activity.startActivity(launchIntent(activity,
                        cloneId));
                activity.finish();
            } catch (Exception e) {
                Toast.makeText(activity, String.valueOf(e.getMessage()),
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    /** Error screen inside the slot process (load failure). */
    public static class StubErrorActivity extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            Intent intent = getIntent();
            String cloneId = intent == null ? null
                    : intent.getStringExtra(EXTRA_CLONE_ID);
            String error = intent == null ? ""
                    : intent.getStringExtra(EXTRA_ERROR);
            boolean busy = intent != null
                    && intent.getBooleanExtra(EXTRA_SLOT_BUSY, false);
            String label = "MDAuto clone";
            try {
                JSONObject r = cloneId == null ? null
                        : findRegistry(this, cloneId);
                if (r != null) label = r.optString("label", label);
            } catch (Exception ignored) {}
            setContentView(errorView(this, label,
                    error == null ? "" : error, cloneId, busy));
        }
    }

    /** Error screen in the main process (clone process crash). */
    public static class ErrorActivity extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            Intent intent = getIntent();
            String cloneId = intent == null ? null
                    : intent.getStringExtra(EXTRA_CLONE_ID);
            String label = intent == null ? "MDAuto clone"
                    : intent.getStringExtra("vc_label");
            String error = intent == null ? ""
                    : intent.getStringExtra(EXTRA_ERROR);
            setContentView(errorView(this,
                    label == null ? "MDAuto clone" : label,
                    error == null ? "" : error, cloneId, false));
        }
    }

    // ==================================================================
    // Reflection + IO helpers
    // ==================================================================

    static void attachBaseContext(Object component, Context base)
            throws Exception {
        Method m = findMethod(component.getClass(),
                "attachBaseContext", Context.class);
        m.setAccessible(true);
        m.invoke(component, base);
    }

    static Method findMethod(Class<?> clazz, String name,
                             Class<?>... types) throws Exception {
        Class<?> c = clazz;
        while (c != null) {
            try { return c.getDeclaredMethod(name, types); }
            catch (NoSuchMethodException e) { c = c.getSuperclass(); }
        }
        throw new NoSuchMethodException(name);
    }

    static Field findField(Class<?> clazz, String name)
            throws Exception {
        Class<?> c = clazz;
        while (c != null) {
            try { return c.getDeclaredField(name); }
            catch (NoSuchFieldException e) { c = c.getSuperclass(); }
        }
        throw new NoSuchFieldException(name);
    }

    static void setField(Object target, Class<?> owner, String name,
                         Object value) throws Exception {
        Field f = findField(owner, name);
        f.setAccessible(true);
        f.set(target, value);
    }

    static Object getField(Object target, Class<?> owner, String name)
            throws Exception {
        Field f = findField(owner, name);
        f.setAccessible(true);
        return f.get(target);
    }

    static String readText(File f) throws Exception {
        return new String(readBytes(f), "UTF-8");
    }

    static byte[] readBytes(File f) throws Exception {
        InputStream in = new FileInputStream(f);
        java.io.ByteArrayOutputStream out =
                new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return out.toByteArray();
    }

    static void writeText(File f, String text) throws Exception {
        File parent = f.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        OutputStream out = new FileOutputStream(f);
        out.write(text.getBytes("UTF-8"));
        out.close();
    }

    static void copyFile(File src, File dst) throws Exception {
        File parent = dst.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        InputStream in = new FileInputStream(src);
        OutputStream out = new FileOutputStream(dst);
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        out.flush();
        out.close();
        in.close();
    }

    static void deleteRecursively(File f) {
        if (f == null || !f.exists()) return;
        f.setWritable(true);
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null)
                for (File c : children) deleteRecursively(c);
        }
        f.delete();
    }

    // ---- Generated stub subclasses: one set per slot process ----
    public static class StubA0 extends StubActivityBase {}
    public static class StubD0 extends StubActivityBase {}
    public static class StubT0 extends StubActivityBase {}
    public static class StubS0 extends StubActivityBase {}
    public static class StubK0 extends StubActivityBase {}
    public static class StubI0 extends StubActivityBase {}
    public static class StubRecv0 extends StubReceiverBase { @Override int slot() { return 0; } }
    public static class StubSvc0_0 extends StubServiceBase { @Override int slot() { return 0; } @Override int index() { return 0; } }
    public static class StubSvc0_1 extends StubServiceBase { @Override int slot() { return 0; } @Override int index() { return 1; } }
    public static class StubSvc0_2 extends StubServiceBase { @Override int slot() { return 0; } @Override int index() { return 2; } }
    public static class StubSvc0_3 extends StubServiceBase { @Override int slot() { return 0; } @Override int index() { return 3; } }
    public static class StubProv0_0 extends StubProviderBase { @Override int slot() { return 0; } @Override int index() { return 0; } }
    public static class StubProv0_1 extends StubProviderBase { @Override int slot() { return 0; } @Override int index() { return 1; } }
    public static class StubProv0_2 extends StubProviderBase { @Override int slot() { return 0; } @Override int index() { return 2; } }
    public static class StubProv0_3 extends StubProviderBase { @Override int slot() { return 0; } @Override int index() { return 3; } }
    public static class StubProv0_4 extends StubProviderBase { @Override int slot() { return 0; } @Override int index() { return 4; } }
    public static class StubProv0_5 extends StubProviderBase { @Override int slot() { return 0; } @Override int index() { return 5; } }
    public static class StubProv0_6 extends StubProviderBase { @Override int slot() { return 0; } @Override int index() { return 6; } }
    public static class StubProv0_7 extends StubProviderBase { @Override int slot() { return 0; } @Override int index() { return 7; } }
    public static class StubA1 extends StubActivityBase {}
    public static class StubD1 extends StubActivityBase {}
    public static class StubT1 extends StubActivityBase {}
    public static class StubS1 extends StubActivityBase {}
    public static class StubK1 extends StubActivityBase {}
    public static class StubI1 extends StubActivityBase {}
    public static class StubRecv1 extends StubReceiverBase { @Override int slot() { return 1; } }
    public static class StubSvc1_0 extends StubServiceBase { @Override int slot() { return 1; } @Override int index() { return 0; } }
    public static class StubSvc1_1 extends StubServiceBase { @Override int slot() { return 1; } @Override int index() { return 1; } }
    public static class StubSvc1_2 extends StubServiceBase { @Override int slot() { return 1; } @Override int index() { return 2; } }
    public static class StubSvc1_3 extends StubServiceBase { @Override int slot() { return 1; } @Override int index() { return 3; } }
    public static class StubProv1_0 extends StubProviderBase { @Override int slot() { return 1; } @Override int index() { return 0; } }
    public static class StubProv1_1 extends StubProviderBase { @Override int slot() { return 1; } @Override int index() { return 1; } }
    public static class StubProv1_2 extends StubProviderBase { @Override int slot() { return 1; } @Override int index() { return 2; } }
    public static class StubProv1_3 extends StubProviderBase { @Override int slot() { return 1; } @Override int index() { return 3; } }
    public static class StubProv1_4 extends StubProviderBase { @Override int slot() { return 1; } @Override int index() { return 4; } }
    public static class StubProv1_5 extends StubProviderBase { @Override int slot() { return 1; } @Override int index() { return 5; } }
    public static class StubProv1_6 extends StubProviderBase { @Override int slot() { return 1; } @Override int index() { return 6; } }
    public static class StubProv1_7 extends StubProviderBase { @Override int slot() { return 1; } @Override int index() { return 7; } }
    public static class StubA2 extends StubActivityBase {}
    public static class StubD2 extends StubActivityBase {}
    public static class StubT2 extends StubActivityBase {}
    public static class StubS2 extends StubActivityBase {}
    public static class StubK2 extends StubActivityBase {}
    public static class StubI2 extends StubActivityBase {}
    public static class StubRecv2 extends StubReceiverBase { @Override int slot() { return 2; } }
    public static class StubSvc2_0 extends StubServiceBase { @Override int slot() { return 2; } @Override int index() { return 0; } }
    public static class StubSvc2_1 extends StubServiceBase { @Override int slot() { return 2; } @Override int index() { return 1; } }
    public static class StubSvc2_2 extends StubServiceBase { @Override int slot() { return 2; } @Override int index() { return 2; } }
    public static class StubSvc2_3 extends StubServiceBase { @Override int slot() { return 2; } @Override int index() { return 3; } }
    public static class StubProv2_0 extends StubProviderBase { @Override int slot() { return 2; } @Override int index() { return 0; } }
    public static class StubProv2_1 extends StubProviderBase { @Override int slot() { return 2; } @Override int index() { return 1; } }
    public static class StubProv2_2 extends StubProviderBase { @Override int slot() { return 2; } @Override int index() { return 2; } }
    public static class StubProv2_3 extends StubProviderBase { @Override int slot() { return 2; } @Override int index() { return 3; } }
    public static class StubProv2_4 extends StubProviderBase { @Override int slot() { return 2; } @Override int index() { return 4; } }
    public static class StubProv2_5 extends StubProviderBase { @Override int slot() { return 2; } @Override int index() { return 5; } }
    public static class StubProv2_6 extends StubProviderBase { @Override int slot() { return 2; } @Override int index() { return 6; } }
    public static class StubProv2_7 extends StubProviderBase { @Override int slot() { return 2; } @Override int index() { return 7; } }
    public static class StubA3 extends StubActivityBase {}
    public static class StubD3 extends StubActivityBase {}
    public static class StubT3 extends StubActivityBase {}
    public static class StubS3 extends StubActivityBase {}
    public static class StubK3 extends StubActivityBase {}
    public static class StubI3 extends StubActivityBase {}
    public static class StubRecv3 extends StubReceiverBase { @Override int slot() { return 3; } }
    public static class StubSvc3_0 extends StubServiceBase { @Override int slot() { return 3; } @Override int index() { return 0; } }
    public static class StubSvc3_1 extends StubServiceBase { @Override int slot() { return 3; } @Override int index() { return 1; } }
    public static class StubSvc3_2 extends StubServiceBase { @Override int slot() { return 3; } @Override int index() { return 2; } }
    public static class StubSvc3_3 extends StubServiceBase { @Override int slot() { return 3; } @Override int index() { return 3; } }
    public static class StubProv3_0 extends StubProviderBase { @Override int slot() { return 3; } @Override int index() { return 0; } }
    public static class StubProv3_1 extends StubProviderBase { @Override int slot() { return 3; } @Override int index() { return 1; } }
    public static class StubProv3_2 extends StubProviderBase { @Override int slot() { return 3; } @Override int index() { return 2; } }
    public static class StubProv3_3 extends StubProviderBase { @Override int slot() { return 3; } @Override int index() { return 3; } }
    public static class StubProv3_4 extends StubProviderBase { @Override int slot() { return 3; } @Override int index() { return 4; } }
    public static class StubProv3_5 extends StubProviderBase { @Override int slot() { return 3; } @Override int index() { return 5; } }
    public static class StubProv3_6 extends StubProviderBase { @Override int slot() { return 3; } @Override int index() { return 6; } }
    public static class StubProv3_7 extends StubProviderBase { @Override int slot() { return 3; } @Override int index() { return 7; } }
    public static class StubA4 extends StubActivityBase {}
    public static class StubD4 extends StubActivityBase {}
    public static class StubT4 extends StubActivityBase {}
    public static class StubS4 extends StubActivityBase {}
    public static class StubK4 extends StubActivityBase {}
    public static class StubI4 extends StubActivityBase {}
    public static class StubRecv4 extends StubReceiverBase { @Override int slot() { return 4; } }
    public static class StubSvc4_0 extends StubServiceBase { @Override int slot() { return 4; } @Override int index() { return 0; } }
    public static class StubSvc4_1 extends StubServiceBase { @Override int slot() { return 4; } @Override int index() { return 1; } }
    public static class StubSvc4_2 extends StubServiceBase { @Override int slot() { return 4; } @Override int index() { return 2; } }
    public static class StubSvc4_3 extends StubServiceBase { @Override int slot() { return 4; } @Override int index() { return 3; } }
    public static class StubProv4_0 extends StubProviderBase { @Override int slot() { return 4; } @Override int index() { return 0; } }
    public static class StubProv4_1 extends StubProviderBase { @Override int slot() { return 4; } @Override int index() { return 1; } }
    public static class StubProv4_2 extends StubProviderBase { @Override int slot() { return 4; } @Override int index() { return 2; } }
    public static class StubProv4_3 extends StubProviderBase { @Override int slot() { return 4; } @Override int index() { return 3; } }
    public static class StubProv4_4 extends StubProviderBase { @Override int slot() { return 4; } @Override int index() { return 4; } }
    public static class StubProv4_5 extends StubProviderBase { @Override int slot() { return 4; } @Override int index() { return 5; } }
    public static class StubProv4_6 extends StubProviderBase { @Override int slot() { return 4; } @Override int index() { return 6; } }
    public static class StubProv4_7 extends StubProviderBase { @Override int slot() { return 4; } @Override int index() { return 7; } }
    public static class StubA5 extends StubActivityBase {}
    public static class StubD5 extends StubActivityBase {}
    public static class StubT5 extends StubActivityBase {}
    public static class StubS5 extends StubActivityBase {}
    public static class StubK5 extends StubActivityBase {}
    public static class StubI5 extends StubActivityBase {}
    public static class StubRecv5 extends StubReceiverBase { @Override int slot() { return 5; } }
    public static class StubSvc5_0 extends StubServiceBase { @Override int slot() { return 5; } @Override int index() { return 0; } }
    public static class StubSvc5_1 extends StubServiceBase { @Override int slot() { return 5; } @Override int index() { return 1; } }
    public static class StubSvc5_2 extends StubServiceBase { @Override int slot() { return 5; } @Override int index() { return 2; } }
    public static class StubSvc5_3 extends StubServiceBase { @Override int slot() { return 5; } @Override int index() { return 3; } }
    public static class StubProv5_0 extends StubProviderBase { @Override int slot() { return 5; } @Override int index() { return 0; } }
    public static class StubProv5_1 extends StubProviderBase { @Override int slot() { return 5; } @Override int index() { return 1; } }
    public static class StubProv5_2 extends StubProviderBase { @Override int slot() { return 5; } @Override int index() { return 2; } }
    public static class StubProv5_3 extends StubProviderBase { @Override int slot() { return 5; } @Override int index() { return 3; } }
    public static class StubProv5_4 extends StubProviderBase { @Override int slot() { return 5; } @Override int index() { return 4; } }
    public static class StubProv5_5 extends StubProviderBase { @Override int slot() { return 5; } @Override int index() { return 5; } }
    public static class StubProv5_6 extends StubProviderBase { @Override int slot() { return 5; } @Override int index() { return 6; } }
    public static class StubProv5_7 extends StubProviderBase { @Override int slot() { return 5; } @Override int index() { return 7; } }
    public static class StubA6 extends StubActivityBase {}
    public static class StubD6 extends StubActivityBase {}
    public static class StubT6 extends StubActivityBase {}
    public static class StubS6 extends StubActivityBase {}
    public static class StubK6 extends StubActivityBase {}
    public static class StubI6 extends StubActivityBase {}
    public static class StubRecv6 extends StubReceiverBase { @Override int slot() { return 6; } }
    public static class StubSvc6_0 extends StubServiceBase { @Override int slot() { return 6; } @Override int index() { return 0; } }
    public static class StubSvc6_1 extends StubServiceBase { @Override int slot() { return 6; } @Override int index() { return 1; } }
    public static class StubSvc6_2 extends StubServiceBase { @Override int slot() { return 6; } @Override int index() { return 2; } }
    public static class StubSvc6_3 extends StubServiceBase { @Override int slot() { return 6; } @Override int index() { return 3; } }
    public static class StubProv6_0 extends StubProviderBase { @Override int slot() { return 6; } @Override int index() { return 0; } }
    public static class StubProv6_1 extends StubProviderBase { @Override int slot() { return 6; } @Override int index() { return 1; } }
    public static class StubProv6_2 extends StubProviderBase { @Override int slot() { return 6; } @Override int index() { return 2; } }
    public static class StubProv6_3 extends StubProviderBase { @Override int slot() { return 6; } @Override int index() { return 3; } }
    public static class StubProv6_4 extends StubProviderBase { @Override int slot() { return 6; } @Override int index() { return 4; } }
    public static class StubProv6_5 extends StubProviderBase { @Override int slot() { return 6; } @Override int index() { return 5; } }
    public static class StubProv6_6 extends StubProviderBase { @Override int slot() { return 6; } @Override int index() { return 6; } }
    public static class StubProv6_7 extends StubProviderBase { @Override int slot() { return 6; } @Override int index() { return 7; } }
    public static class StubA7 extends StubActivityBase {}
    public static class StubD7 extends StubActivityBase {}
    public static class StubT7 extends StubActivityBase {}
    public static class StubS7 extends StubActivityBase {}
    public static class StubK7 extends StubActivityBase {}
    public static class StubI7 extends StubActivityBase {}
    public static class StubRecv7 extends StubReceiverBase { @Override int slot() { return 7; } }
    public static class StubSvc7_0 extends StubServiceBase { @Override int slot() { return 7; } @Override int index() { return 0; } }
    public static class StubSvc7_1 extends StubServiceBase { @Override int slot() { return 7; } @Override int index() { return 1; } }
    public static class StubSvc7_2 extends StubServiceBase { @Override int slot() { return 7; } @Override int index() { return 2; } }
    public static class StubSvc7_3 extends StubServiceBase { @Override int slot() { return 7; } @Override int index() { return 3; } }
    public static class StubProv7_0 extends StubProviderBase { @Override int slot() { return 7; } @Override int index() { return 0; } }
    public static class StubProv7_1 extends StubProviderBase { @Override int slot() { return 7; } @Override int index() { return 1; } }
    public static class StubProv7_2 extends StubProviderBase { @Override int slot() { return 7; } @Override int index() { return 2; } }
    public static class StubProv7_3 extends StubProviderBase { @Override int slot() { return 7; } @Override int index() { return 3; } }
    public static class StubProv7_4 extends StubProviderBase { @Override int slot() { return 7; } @Override int index() { return 4; } }
    public static class StubProv7_5 extends StubProviderBase { @Override int slot() { return 7; } @Override int index() { return 5; } }
    public static class StubProv7_6 extends StubProviderBase { @Override int slot() { return 7; } @Override int index() { return 6; } }
    public static class StubProv7_7 extends StubProviderBase { @Override int slot() { return 7; } @Override int index() { return 7; } }
    public static class StubA8 extends StubActivityBase {}
    public static class StubD8 extends StubActivityBase {}
    public static class StubT8 extends StubActivityBase {}
    public static class StubS8 extends StubActivityBase {}
    public static class StubK8 extends StubActivityBase {}
    public static class StubI8 extends StubActivityBase {}
    public static class StubRecv8 extends StubReceiverBase { @Override int slot() { return 8; } }
    public static class StubSvc8_0 extends StubServiceBase { @Override int slot() { return 8; } @Override int index() { return 0; } }
    public static class StubSvc8_1 extends StubServiceBase { @Override int slot() { return 8; } @Override int index() { return 1; } }
    public static class StubSvc8_2 extends StubServiceBase { @Override int slot() { return 8; } @Override int index() { return 2; } }
    public static class StubSvc8_3 extends StubServiceBase { @Override int slot() { return 8; } @Override int index() { return 3; } }
    public static class StubProv8_0 extends StubProviderBase { @Override int slot() { return 8; } @Override int index() { return 0; } }
    public static class StubProv8_1 extends StubProviderBase { @Override int slot() { return 8; } @Override int index() { return 1; } }
    public static class StubProv8_2 extends StubProviderBase { @Override int slot() { return 8; } @Override int index() { return 2; } }
    public static class StubProv8_3 extends StubProviderBase { @Override int slot() { return 8; } @Override int index() { return 3; } }
    public static class StubProv8_4 extends StubProviderBase { @Override int slot() { return 8; } @Override int index() { return 4; } }
    public static class StubProv8_5 extends StubProviderBase { @Override int slot() { return 8; } @Override int index() { return 5; } }
    public static class StubProv8_6 extends StubProviderBase { @Override int slot() { return 8; } @Override int index() { return 6; } }
    public static class StubProv8_7 extends StubProviderBase { @Override int slot() { return 8; } @Override int index() { return 7; } }
    public static class StubA9 extends StubActivityBase {}
    public static class StubD9 extends StubActivityBase {}
    public static class StubT9 extends StubActivityBase {}
    public static class StubS9 extends StubActivityBase {}
    public static class StubK9 extends StubActivityBase {}
    public static class StubI9 extends StubActivityBase {}
    public static class StubRecv9 extends StubReceiverBase { @Override int slot() { return 9; } }
    public static class StubSvc9_0 extends StubServiceBase { @Override int slot() { return 9; } @Override int index() { return 0; } }
    public static class StubSvc9_1 extends StubServiceBase { @Override int slot() { return 9; } @Override int index() { return 1; } }
    public static class StubSvc9_2 extends StubServiceBase { @Override int slot() { return 9; } @Override int index() { return 2; } }
    public static class StubSvc9_3 extends StubServiceBase { @Override int slot() { return 9; } @Override int index() { return 3; } }
    public static class StubProv9_0 extends StubProviderBase { @Override int slot() { return 9; } @Override int index() { return 0; } }
    public static class StubProv9_1 extends StubProviderBase { @Override int slot() { return 9; } @Override int index() { return 1; } }
    public static class StubProv9_2 extends StubProviderBase { @Override int slot() { return 9; } @Override int index() { return 2; } }
    public static class StubProv9_3 extends StubProviderBase { @Override int slot() { return 9; } @Override int index() { return 3; } }
    public static class StubProv9_4 extends StubProviderBase { @Override int slot() { return 9; } @Override int index() { return 4; } }
    public static class StubProv9_5 extends StubProviderBase { @Override int slot() { return 9; } @Override int index() { return 5; } }
    public static class StubProv9_6 extends StubProviderBase { @Override int slot() { return 9; } @Override int index() { return 6; } }
    public static class StubProv9_7 extends StubProviderBase { @Override int slot() { return 9; } @Override int index() { return 7; } }
    public static class StubA10 extends StubActivityBase {}
    public static class StubD10 extends StubActivityBase {}
    public static class StubT10 extends StubActivityBase {}
    public static class StubS10 extends StubActivityBase {}
    public static class StubK10 extends StubActivityBase {}
    public static class StubI10 extends StubActivityBase {}
    public static class StubRecv10 extends StubReceiverBase { @Override int slot() { return 10; } }
    public static class StubSvc10_0 extends StubServiceBase { @Override int slot() { return 10; } @Override int index() { return 0; } }
    public static class StubSvc10_1 extends StubServiceBase { @Override int slot() { return 10; } @Override int index() { return 1; } }
    public static class StubSvc10_2 extends StubServiceBase { @Override int slot() { return 10; } @Override int index() { return 2; } }
    public static class StubSvc10_3 extends StubServiceBase { @Override int slot() { return 10; } @Override int index() { return 3; } }
    public static class StubProv10_0 extends StubProviderBase { @Override int slot() { return 10; } @Override int index() { return 0; } }
    public static class StubProv10_1 extends StubProviderBase { @Override int slot() { return 10; } @Override int index() { return 1; } }
    public static class StubProv10_2 extends StubProviderBase { @Override int slot() { return 10; } @Override int index() { return 2; } }
    public static class StubProv10_3 extends StubProviderBase { @Override int slot() { return 10; } @Override int index() { return 3; } }
    public static class StubProv10_4 extends StubProviderBase { @Override int slot() { return 10; } @Override int index() { return 4; } }
    public static class StubProv10_5 extends StubProviderBase { @Override int slot() { return 10; } @Override int index() { return 5; } }
    public static class StubProv10_6 extends StubProviderBase { @Override int slot() { return 10; } @Override int index() { return 6; } }
    public static class StubProv10_7 extends StubProviderBase { @Override int slot() { return 10; } @Override int index() { return 7; } }
    public static class StubA11 extends StubActivityBase {}
    public static class StubD11 extends StubActivityBase {}
    public static class StubT11 extends StubActivityBase {}
    public static class StubS11 extends StubActivityBase {}
    public static class StubK11 extends StubActivityBase {}
    public static class StubI11 extends StubActivityBase {}
    public static class StubRecv11 extends StubReceiverBase { @Override int slot() { return 11; } }
    public static class StubSvc11_0 extends StubServiceBase { @Override int slot() { return 11; } @Override int index() { return 0; } }
    public static class StubSvc11_1 extends StubServiceBase { @Override int slot() { return 11; } @Override int index() { return 1; } }
    public static class StubSvc11_2 extends StubServiceBase { @Override int slot() { return 11; } @Override int index() { return 2; } }
    public static class StubSvc11_3 extends StubServiceBase { @Override int slot() { return 11; } @Override int index() { return 3; } }
    public static class StubProv11_0 extends StubProviderBase { @Override int slot() { return 11; } @Override int index() { return 0; } }
    public static class StubProv11_1 extends StubProviderBase { @Override int slot() { return 11; } @Override int index() { return 1; } }
    public static class StubProv11_2 extends StubProviderBase { @Override int slot() { return 11; } @Override int index() { return 2; } }
    public static class StubProv11_3 extends StubProviderBase { @Override int slot() { return 11; } @Override int index() { return 3; } }
    public static class StubProv11_4 extends StubProviderBase { @Override int slot() { return 11; } @Override int index() { return 4; } }
    public static class StubProv11_5 extends StubProviderBase { @Override int slot() { return 11; } @Override int index() { return 5; } }
    public static class StubProv11_6 extends StubProviderBase { @Override int slot() { return 11; } @Override int index() { return 6; } }
    public static class StubProv11_7 extends StubProviderBase { @Override int slot() { return 11; } @Override int index() { return 7; } }
    // v39: slots 12..31 (32 slot processes total).
    public static class StubA12 extends StubActivityBase {}
    public static class StubD12 extends StubActivityBase {}
    public static class StubT12 extends StubActivityBase {}
    public static class StubS12 extends StubActivityBase {}
    public static class StubK12 extends StubActivityBase {}
    public static class StubI12 extends StubActivityBase {}
    public static class StubRecv12 extends StubReceiverBase { @Override int slot() { return 12; } }
    public static class StubSvc12_0 extends StubServiceBase { @Override int slot() { return 12; } @Override int index() { return 0; } }
    public static class StubSvc12_1 extends StubServiceBase { @Override int slot() { return 12; } @Override int index() { return 1; } }
    public static class StubSvc12_2 extends StubServiceBase { @Override int slot() { return 12; } @Override int index() { return 2; } }
    public static class StubSvc12_3 extends StubServiceBase { @Override int slot() { return 12; } @Override int index() { return 3; } }
    public static class StubProv12_0 extends StubProviderBase { @Override int slot() { return 12; } @Override int index() { return 0; } }
    public static class StubProv12_1 extends StubProviderBase { @Override int slot() { return 12; } @Override int index() { return 1; } }
    public static class StubProv12_2 extends StubProviderBase { @Override int slot() { return 12; } @Override int index() { return 2; } }
    public static class StubProv12_3 extends StubProviderBase { @Override int slot() { return 12; } @Override int index() { return 3; } }
    public static class StubProv12_4 extends StubProviderBase { @Override int slot() { return 12; } @Override int index() { return 4; } }
    public static class StubProv12_5 extends StubProviderBase { @Override int slot() { return 12; } @Override int index() { return 5; } }
    public static class StubProv12_6 extends StubProviderBase { @Override int slot() { return 12; } @Override int index() { return 6; } }
    public static class StubProv12_7 extends StubProviderBase { @Override int slot() { return 12; } @Override int index() { return 7; } }
    public static class StubA13 extends StubActivityBase {}
    public static class StubD13 extends StubActivityBase {}
    public static class StubT13 extends StubActivityBase {}
    public static class StubS13 extends StubActivityBase {}
    public static class StubK13 extends StubActivityBase {}
    public static class StubI13 extends StubActivityBase {}
    public static class StubRecv13 extends StubReceiverBase { @Override int slot() { return 13; } }
    public static class StubSvc13_0 extends StubServiceBase { @Override int slot() { return 13; } @Override int index() { return 0; } }
    public static class StubSvc13_1 extends StubServiceBase { @Override int slot() { return 13; } @Override int index() { return 1; } }
    public static class StubSvc13_2 extends StubServiceBase { @Override int slot() { return 13; } @Override int index() { return 2; } }
    public static class StubSvc13_3 extends StubServiceBase { @Override int slot() { return 13; } @Override int index() { return 3; } }
    public static class StubProv13_0 extends StubProviderBase { @Override int slot() { return 13; } @Override int index() { return 0; } }
    public static class StubProv13_1 extends StubProviderBase { @Override int slot() { return 13; } @Override int index() { return 1; } }
    public static class StubProv13_2 extends StubProviderBase { @Override int slot() { return 13; } @Override int index() { return 2; } }
    public static class StubProv13_3 extends StubProviderBase { @Override int slot() { return 13; } @Override int index() { return 3; } }
    public static class StubProv13_4 extends StubProviderBase { @Override int slot() { return 13; } @Override int index() { return 4; } }
    public static class StubProv13_5 extends StubProviderBase { @Override int slot() { return 13; } @Override int index() { return 5; } }
    public static class StubProv13_6 extends StubProviderBase { @Override int slot() { return 13; } @Override int index() { return 6; } }
    public static class StubProv13_7 extends StubProviderBase { @Override int slot() { return 13; } @Override int index() { return 7; } }
    public static class StubA14 extends StubActivityBase {}
    public static class StubD14 extends StubActivityBase {}
    public static class StubT14 extends StubActivityBase {}
    public static class StubS14 extends StubActivityBase {}
    public static class StubK14 extends StubActivityBase {}
    public static class StubI14 extends StubActivityBase {}
    public static class StubRecv14 extends StubReceiverBase { @Override int slot() { return 14; } }
    public static class StubSvc14_0 extends StubServiceBase { @Override int slot() { return 14; } @Override int index() { return 0; } }
    public static class StubSvc14_1 extends StubServiceBase { @Override int slot() { return 14; } @Override int index() { return 1; } }
    public static class StubSvc14_2 extends StubServiceBase { @Override int slot() { return 14; } @Override int index() { return 2; } }
    public static class StubSvc14_3 extends StubServiceBase { @Override int slot() { return 14; } @Override int index() { return 3; } }
    public static class StubProv14_0 extends StubProviderBase { @Override int slot() { return 14; } @Override int index() { return 0; } }
    public static class StubProv14_1 extends StubProviderBase { @Override int slot() { return 14; } @Override int index() { return 1; } }
    public static class StubProv14_2 extends StubProviderBase { @Override int slot() { return 14; } @Override int index() { return 2; } }
    public static class StubProv14_3 extends StubProviderBase { @Override int slot() { return 14; } @Override int index() { return 3; } }
    public static class StubProv14_4 extends StubProviderBase { @Override int slot() { return 14; } @Override int index() { return 4; } }
    public static class StubProv14_5 extends StubProviderBase { @Override int slot() { return 14; } @Override int index() { return 5; } }
    public static class StubProv14_6 extends StubProviderBase { @Override int slot() { return 14; } @Override int index() { return 6; } }
    public static class StubProv14_7 extends StubProviderBase { @Override int slot() { return 14; } @Override int index() { return 7; } }
    public static class StubA15 extends StubActivityBase {}
    public static class StubD15 extends StubActivityBase {}
    public static class StubT15 extends StubActivityBase {}
    public static class StubS15 extends StubActivityBase {}
    public static class StubK15 extends StubActivityBase {}
    public static class StubI15 extends StubActivityBase {}
    public static class StubRecv15 extends StubReceiverBase { @Override int slot() { return 15; } }
    public static class StubSvc15_0 extends StubServiceBase { @Override int slot() { return 15; } @Override int index() { return 0; } }
    public static class StubSvc15_1 extends StubServiceBase { @Override int slot() { return 15; } @Override int index() { return 1; } }
    public static class StubSvc15_2 extends StubServiceBase { @Override int slot() { return 15; } @Override int index() { return 2; } }
    public static class StubSvc15_3 extends StubServiceBase { @Override int slot() { return 15; } @Override int index() { return 3; } }
    public static class StubProv15_0 extends StubProviderBase { @Override int slot() { return 15; } @Override int index() { return 0; } }
    public static class StubProv15_1 extends StubProviderBase { @Override int slot() { return 15; } @Override int index() { return 1; } }
    public static class StubProv15_2 extends StubProviderBase { @Override int slot() { return 15; } @Override int index() { return 2; } }
    public static class StubProv15_3 extends StubProviderBase { @Override int slot() { return 15; } @Override int index() { return 3; } }
    public static class StubProv15_4 extends StubProviderBase { @Override int slot() { return 15; } @Override int index() { return 4; } }
    public static class StubProv15_5 extends StubProviderBase { @Override int slot() { return 15; } @Override int index() { return 5; } }
    public static class StubProv15_6 extends StubProviderBase { @Override int slot() { return 15; } @Override int index() { return 6; } }
    public static class StubProv15_7 extends StubProviderBase { @Override int slot() { return 15; } @Override int index() { return 7; } }
    public static class StubA16 extends StubActivityBase {}
    public static class StubD16 extends StubActivityBase {}
    public static class StubT16 extends StubActivityBase {}
    public static class StubS16 extends StubActivityBase {}
    public static class StubK16 extends StubActivityBase {}
    public static class StubI16 extends StubActivityBase {}
    public static class StubRecv16 extends StubReceiverBase { @Override int slot() { return 16; } }
    public static class StubSvc16_0 extends StubServiceBase { @Override int slot() { return 16; } @Override int index() { return 0; } }
    public static class StubSvc16_1 extends StubServiceBase { @Override int slot() { return 16; } @Override int index() { return 1; } }
    public static class StubSvc16_2 extends StubServiceBase { @Override int slot() { return 16; } @Override int index() { return 2; } }
    public static class StubSvc16_3 extends StubServiceBase { @Override int slot() { return 16; } @Override int index() { return 3; } }
    public static class StubProv16_0 extends StubProviderBase { @Override int slot() { return 16; } @Override int index() { return 0; } }
    public static class StubProv16_1 extends StubProviderBase { @Override int slot() { return 16; } @Override int index() { return 1; } }
    public static class StubProv16_2 extends StubProviderBase { @Override int slot() { return 16; } @Override int index() { return 2; } }
    public static class StubProv16_3 extends StubProviderBase { @Override int slot() { return 16; } @Override int index() { return 3; } }
    public static class StubProv16_4 extends StubProviderBase { @Override int slot() { return 16; } @Override int index() { return 4; } }
    public static class StubProv16_5 extends StubProviderBase { @Override int slot() { return 16; } @Override int index() { return 5; } }
    public static class StubProv16_6 extends StubProviderBase { @Override int slot() { return 16; } @Override int index() { return 6; } }
    public static class StubProv16_7 extends StubProviderBase { @Override int slot() { return 16; } @Override int index() { return 7; } }
    public static class StubA17 extends StubActivityBase {}
    public static class StubD17 extends StubActivityBase {}
    public static class StubT17 extends StubActivityBase {}
    public static class StubS17 extends StubActivityBase {}
    public static class StubK17 extends StubActivityBase {}
    public static class StubI17 extends StubActivityBase {}
    public static class StubRecv17 extends StubReceiverBase { @Override int slot() { return 17; } }
    public static class StubSvc17_0 extends StubServiceBase { @Override int slot() { return 17; } @Override int index() { return 0; } }
    public static class StubSvc17_1 extends StubServiceBase { @Override int slot() { return 17; } @Override int index() { return 1; } }
    public static class StubSvc17_2 extends StubServiceBase { @Override int slot() { return 17; } @Override int index() { return 2; } }
    public static class StubSvc17_3 extends StubServiceBase { @Override int slot() { return 17; } @Override int index() { return 3; } }
    public static class StubProv17_0 extends StubProviderBase { @Override int slot() { return 17; } @Override int index() { return 0; } }
    public static class StubProv17_1 extends StubProviderBase { @Override int slot() { return 17; } @Override int index() { return 1; } }
    public static class StubProv17_2 extends StubProviderBase { @Override int slot() { return 17; } @Override int index() { return 2; } }
    public static class StubProv17_3 extends StubProviderBase { @Override int slot() { return 17; } @Override int index() { return 3; } }
    public static class StubProv17_4 extends StubProviderBase { @Override int slot() { return 17; } @Override int index() { return 4; } }
    public static class StubProv17_5 extends StubProviderBase { @Override int slot() { return 17; } @Override int index() { return 5; } }
    public static class StubProv17_6 extends StubProviderBase { @Override int slot() { return 17; } @Override int index() { return 6; } }
    public static class StubProv17_7 extends StubProviderBase { @Override int slot() { return 17; } @Override int index() { return 7; } }
    public static class StubA18 extends StubActivityBase {}
    public static class StubD18 extends StubActivityBase {}
    public static class StubT18 extends StubActivityBase {}
    public static class StubS18 extends StubActivityBase {}
    public static class StubK18 extends StubActivityBase {}
    public static class StubI18 extends StubActivityBase {}
    public static class StubRecv18 extends StubReceiverBase { @Override int slot() { return 18; } }
    public static class StubSvc18_0 extends StubServiceBase { @Override int slot() { return 18; } @Override int index() { return 0; } }
    public static class StubSvc18_1 extends StubServiceBase { @Override int slot() { return 18; } @Override int index() { return 1; } }
    public static class StubSvc18_2 extends StubServiceBase { @Override int slot() { return 18; } @Override int index() { return 2; } }
    public static class StubSvc18_3 extends StubServiceBase { @Override int slot() { return 18; } @Override int index() { return 3; } }
    public static class StubProv18_0 extends StubProviderBase { @Override int slot() { return 18; } @Override int index() { return 0; } }
    public static class StubProv18_1 extends StubProviderBase { @Override int slot() { return 18; } @Override int index() { return 1; } }
    public static class StubProv18_2 extends StubProviderBase { @Override int slot() { return 18; } @Override int index() { return 2; } }
    public static class StubProv18_3 extends StubProviderBase { @Override int slot() { return 18; } @Override int index() { return 3; } }
    public static class StubProv18_4 extends StubProviderBase { @Override int slot() { return 18; } @Override int index() { return 4; } }
    public static class StubProv18_5 extends StubProviderBase { @Override int slot() { return 18; } @Override int index() { return 5; } }
    public static class StubProv18_6 extends StubProviderBase { @Override int slot() { return 18; } @Override int index() { return 6; } }
    public static class StubProv18_7 extends StubProviderBase { @Override int slot() { return 18; } @Override int index() { return 7; } }
    public static class StubA19 extends StubActivityBase {}
    public static class StubD19 extends StubActivityBase {}
    public static class StubT19 extends StubActivityBase {}
    public static class StubS19 extends StubActivityBase {}
    public static class StubK19 extends StubActivityBase {}
    public static class StubI19 extends StubActivityBase {}
    public static class StubRecv19 extends StubReceiverBase { @Override int slot() { return 19; } }
    public static class StubSvc19_0 extends StubServiceBase { @Override int slot() { return 19; } @Override int index() { return 0; } }
    public static class StubSvc19_1 extends StubServiceBase { @Override int slot() { return 19; } @Override int index() { return 1; } }
    public static class StubSvc19_2 extends StubServiceBase { @Override int slot() { return 19; } @Override int index() { return 2; } }
    public static class StubSvc19_3 extends StubServiceBase { @Override int slot() { return 19; } @Override int index() { return 3; } }
    public static class StubProv19_0 extends StubProviderBase { @Override int slot() { return 19; } @Override int index() { return 0; } }
    public static class StubProv19_1 extends StubProviderBase { @Override int slot() { return 19; } @Override int index() { return 1; } }
    public static class StubProv19_2 extends StubProviderBase { @Override int slot() { return 19; } @Override int index() { return 2; } }
    public static class StubProv19_3 extends StubProviderBase { @Override int slot() { return 19; } @Override int index() { return 3; } }
    public static class StubProv19_4 extends StubProviderBase { @Override int slot() { return 19; } @Override int index() { return 4; } }
    public static class StubProv19_5 extends StubProviderBase { @Override int slot() { return 19; } @Override int index() { return 5; } }
    public static class StubProv19_6 extends StubProviderBase { @Override int slot() { return 19; } @Override int index() { return 6; } }
    public static class StubProv19_7 extends StubProviderBase { @Override int slot() { return 19; } @Override int index() { return 7; } }
    public static class StubA20 extends StubActivityBase {}
    public static class StubD20 extends StubActivityBase {}
    public static class StubT20 extends StubActivityBase {}
    public static class StubS20 extends StubActivityBase {}
    public static class StubK20 extends StubActivityBase {}
    public static class StubI20 extends StubActivityBase {}
    public static class StubRecv20 extends StubReceiverBase { @Override int slot() { return 20; } }
    public static class StubSvc20_0 extends StubServiceBase { @Override int slot() { return 20; } @Override int index() { return 0; } }
    public static class StubSvc20_1 extends StubServiceBase { @Override int slot() { return 20; } @Override int index() { return 1; } }
    public static class StubSvc20_2 extends StubServiceBase { @Override int slot() { return 20; } @Override int index() { return 2; } }
    public static class StubSvc20_3 extends StubServiceBase { @Override int slot() { return 20; } @Override int index() { return 3; } }
    public static class StubProv20_0 extends StubProviderBase { @Override int slot() { return 20; } @Override int index() { return 0; } }
    public static class StubProv20_1 extends StubProviderBase { @Override int slot() { return 20; } @Override int index() { return 1; } }
    public static class StubProv20_2 extends StubProviderBase { @Override int slot() { return 20; } @Override int index() { return 2; } }
    public static class StubProv20_3 extends StubProviderBase { @Override int slot() { return 20; } @Override int index() { return 3; } }
    public static class StubProv20_4 extends StubProviderBase { @Override int slot() { return 20; } @Override int index() { return 4; } }
    public static class StubProv20_5 extends StubProviderBase { @Override int slot() { return 20; } @Override int index() { return 5; } }
    public static class StubProv20_6 extends StubProviderBase { @Override int slot() { return 20; } @Override int index() { return 6; } }
    public static class StubProv20_7 extends StubProviderBase { @Override int slot() { return 20; } @Override int index() { return 7; } }
    public static class StubA21 extends StubActivityBase {}
    public static class StubD21 extends StubActivityBase {}
    public static class StubT21 extends StubActivityBase {}
    public static class StubS21 extends StubActivityBase {}
    public static class StubK21 extends StubActivityBase {}
    public static class StubI21 extends StubActivityBase {}
    public static class StubRecv21 extends StubReceiverBase { @Override int slot() { return 21; } }
    public static class StubSvc21_0 extends StubServiceBase { @Override int slot() { return 21; } @Override int index() { return 0; } }
    public static class StubSvc21_1 extends StubServiceBase { @Override int slot() { return 21; } @Override int index() { return 1; } }
    public static class StubSvc21_2 extends StubServiceBase { @Override int slot() { return 21; } @Override int index() { return 2; } }
    public static class StubSvc21_3 extends StubServiceBase { @Override int slot() { return 21; } @Override int index() { return 3; } }
    public static class StubProv21_0 extends StubProviderBase { @Override int slot() { return 21; } @Override int index() { return 0; } }
    public static class StubProv21_1 extends StubProviderBase { @Override int slot() { return 21; } @Override int index() { return 1; } }
    public static class StubProv21_2 extends StubProviderBase { @Override int slot() { return 21; } @Override int index() { return 2; } }
    public static class StubProv21_3 extends StubProviderBase { @Override int slot() { return 21; } @Override int index() { return 3; } }
    public static class StubProv21_4 extends StubProviderBase { @Override int slot() { return 21; } @Override int index() { return 4; } }
    public static class StubProv21_5 extends StubProviderBase { @Override int slot() { return 21; } @Override int index() { return 5; } }
    public static class StubProv21_6 extends StubProviderBase { @Override int slot() { return 21; } @Override int index() { return 6; } }
    public static class StubProv21_7 extends StubProviderBase { @Override int slot() { return 21; } @Override int index() { return 7; } }
    public static class StubA22 extends StubActivityBase {}
    public static class StubD22 extends StubActivityBase {}
    public static class StubT22 extends StubActivityBase {}
    public static class StubS22 extends StubActivityBase {}
    public static class StubK22 extends StubActivityBase {}
    public static class StubI22 extends StubActivityBase {}
    public static class StubRecv22 extends StubReceiverBase { @Override int slot() { return 22; } }
    public static class StubSvc22_0 extends StubServiceBase { @Override int slot() { return 22; } @Override int index() { return 0; } }
    public static class StubSvc22_1 extends StubServiceBase { @Override int slot() { return 22; } @Override int index() { return 1; } }
    public static class StubSvc22_2 extends StubServiceBase { @Override int slot() { return 22; } @Override int index() { return 2; } }
    public static class StubSvc22_3 extends StubServiceBase { @Override int slot() { return 22; } @Override int index() { return 3; } }
    public static class StubProv22_0 extends StubProviderBase { @Override int slot() { return 22; } @Override int index() { return 0; } }
    public static class StubProv22_1 extends StubProviderBase { @Override int slot() { return 22; } @Override int index() { return 1; } }
    public static class StubProv22_2 extends StubProviderBase { @Override int slot() { return 22; } @Override int index() { return 2; } }
    public static class StubProv22_3 extends StubProviderBase { @Override int slot() { return 22; } @Override int index() { return 3; } }
    public static class StubProv22_4 extends StubProviderBase { @Override int slot() { return 22; } @Override int index() { return 4; } }
    public static class StubProv22_5 extends StubProviderBase { @Override int slot() { return 22; } @Override int index() { return 5; } }
    public static class StubProv22_6 extends StubProviderBase { @Override int slot() { return 22; } @Override int index() { return 6; } }
    public static class StubProv22_7 extends StubProviderBase { @Override int slot() { return 22; } @Override int index() { return 7; } }
    public static class StubA23 extends StubActivityBase {}
    public static class StubD23 extends StubActivityBase {}
    public static class StubT23 extends StubActivityBase {}
    public static class StubS23 extends StubActivityBase {}
    public static class StubK23 extends StubActivityBase {}
    public static class StubI23 extends StubActivityBase {}
    public static class StubRecv23 extends StubReceiverBase { @Override int slot() { return 23; } }
    public static class StubSvc23_0 extends StubServiceBase { @Override int slot() { return 23; } @Override int index() { return 0; } }
    public static class StubSvc23_1 extends StubServiceBase { @Override int slot() { return 23; } @Override int index() { return 1; } }
    public static class StubSvc23_2 extends StubServiceBase { @Override int slot() { return 23; } @Override int index() { return 2; } }
    public static class StubSvc23_3 extends StubServiceBase { @Override int slot() { return 23; } @Override int index() { return 3; } }
    public static class StubProv23_0 extends StubProviderBase { @Override int slot() { return 23; } @Override int index() { return 0; } }
    public static class StubProv23_1 extends StubProviderBase { @Override int slot() { return 23; } @Override int index() { return 1; } }
    public static class StubProv23_2 extends StubProviderBase { @Override int slot() { return 23; } @Override int index() { return 2; } }
    public static class StubProv23_3 extends StubProviderBase { @Override int slot() { return 23; } @Override int index() { return 3; } }
    public static class StubProv23_4 extends StubProviderBase { @Override int slot() { return 23; } @Override int index() { return 4; } }
    public static class StubProv23_5 extends StubProviderBase { @Override int slot() { return 23; } @Override int index() { return 5; } }
    public static class StubProv23_6 extends StubProviderBase { @Override int slot() { return 23; } @Override int index() { return 6; } }
    public static class StubProv23_7 extends StubProviderBase { @Override int slot() { return 23; } @Override int index() { return 7; } }
    public static class StubA24 extends StubActivityBase {}
    public static class StubD24 extends StubActivityBase {}
    public static class StubT24 extends StubActivityBase {}
    public static class StubS24 extends StubActivityBase {}
    public static class StubK24 extends StubActivityBase {}
    public static class StubI24 extends StubActivityBase {}
    public static class StubRecv24 extends StubReceiverBase { @Override int slot() { return 24; } }
    public static class StubSvc24_0 extends StubServiceBase { @Override int slot() { return 24; } @Override int index() { return 0; } }
    public static class StubSvc24_1 extends StubServiceBase { @Override int slot() { return 24; } @Override int index() { return 1; } }
    public static class StubSvc24_2 extends StubServiceBase { @Override int slot() { return 24; } @Override int index() { return 2; } }
    public static class StubSvc24_3 extends StubServiceBase { @Override int slot() { return 24; } @Override int index() { return 3; } }
    public static class StubProv24_0 extends StubProviderBase { @Override int slot() { return 24; } @Override int index() { return 0; } }
    public static class StubProv24_1 extends StubProviderBase { @Override int slot() { return 24; } @Override int index() { return 1; } }
    public static class StubProv24_2 extends StubProviderBase { @Override int slot() { return 24; } @Override int index() { return 2; } }
    public static class StubProv24_3 extends StubProviderBase { @Override int slot() { return 24; } @Override int index() { return 3; } }
    public static class StubProv24_4 extends StubProviderBase { @Override int slot() { return 24; } @Override int index() { return 4; } }
    public static class StubProv24_5 extends StubProviderBase { @Override int slot() { return 24; } @Override int index() { return 5; } }
    public static class StubProv24_6 extends StubProviderBase { @Override int slot() { return 24; } @Override int index() { return 6; } }
    public static class StubProv24_7 extends StubProviderBase { @Override int slot() { return 24; } @Override int index() { return 7; } }
    public static class StubA25 extends StubActivityBase {}
    public static class StubD25 extends StubActivityBase {}
    public static class StubT25 extends StubActivityBase {}
    public static class StubS25 extends StubActivityBase {}
    public static class StubK25 extends StubActivityBase {}
    public static class StubI25 extends StubActivityBase {}
    public static class StubRecv25 extends StubReceiverBase { @Override int slot() { return 25; } }
    public static class StubSvc25_0 extends StubServiceBase { @Override int slot() { return 25; } @Override int index() { return 0; } }
    public static class StubSvc25_1 extends StubServiceBase { @Override int slot() { return 25; } @Override int index() { return 1; } }
    public static class StubSvc25_2 extends StubServiceBase { @Override int slot() { return 25; } @Override int index() { return 2; } }
    public static class StubSvc25_3 extends StubServiceBase { @Override int slot() { return 25; } @Override int index() { return 3; } }
    public static class StubProv25_0 extends StubProviderBase { @Override int slot() { return 25; } @Override int index() { return 0; } }
    public static class StubProv25_1 extends StubProviderBase { @Override int slot() { return 25; } @Override int index() { return 1; } }
    public static class StubProv25_2 extends StubProviderBase { @Override int slot() { return 25; } @Override int index() { return 2; } }
    public static class StubProv25_3 extends StubProviderBase { @Override int slot() { return 25; } @Override int index() { return 3; } }
    public static class StubProv25_4 extends StubProviderBase { @Override int slot() { return 25; } @Override int index() { return 4; } }
    public static class StubProv25_5 extends StubProviderBase { @Override int slot() { return 25; } @Override int index() { return 5; } }
    public static class StubProv25_6 extends StubProviderBase { @Override int slot() { return 25; } @Override int index() { return 6; } }
    public static class StubProv25_7 extends StubProviderBase { @Override int slot() { return 25; } @Override int index() { return 7; } }
    public static class StubA26 extends StubActivityBase {}
    public static class StubD26 extends StubActivityBase {}
    public static class StubT26 extends StubActivityBase {}
    public static class StubS26 extends StubActivityBase {}
    public static class StubK26 extends StubActivityBase {}
    public static class StubI26 extends StubActivityBase {}
    public static class StubRecv26 extends StubReceiverBase { @Override int slot() { return 26; } }
    public static class StubSvc26_0 extends StubServiceBase { @Override int slot() { return 26; } @Override int index() { return 0; } }
    public static class StubSvc26_1 extends StubServiceBase { @Override int slot() { return 26; } @Override int index() { return 1; } }
    public static class StubSvc26_2 extends StubServiceBase { @Override int slot() { return 26; } @Override int index() { return 2; } }
    public static class StubSvc26_3 extends StubServiceBase { @Override int slot() { return 26; } @Override int index() { return 3; } }
    public static class StubProv26_0 extends StubProviderBase { @Override int slot() { return 26; } @Override int index() { return 0; } }
    public static class StubProv26_1 extends StubProviderBase { @Override int slot() { return 26; } @Override int index() { return 1; } }
    public static class StubProv26_2 extends StubProviderBase { @Override int slot() { return 26; } @Override int index() { return 2; } }
    public static class StubProv26_3 extends StubProviderBase { @Override int slot() { return 26; } @Override int index() { return 3; } }
    public static class StubProv26_4 extends StubProviderBase { @Override int slot() { return 26; } @Override int index() { return 4; } }
    public static class StubProv26_5 extends StubProviderBase { @Override int slot() { return 26; } @Override int index() { return 5; } }
    public static class StubProv26_6 extends StubProviderBase { @Override int slot() { return 26; } @Override int index() { return 6; } }
    public static class StubProv26_7 extends StubProviderBase { @Override int slot() { return 26; } @Override int index() { return 7; } }
    public static class StubA27 extends StubActivityBase {}
    public static class StubD27 extends StubActivityBase {}
    public static class StubT27 extends StubActivityBase {}
    public static class StubS27 extends StubActivityBase {}
    public static class StubK27 extends StubActivityBase {}
    public static class StubI27 extends StubActivityBase {}
    public static class StubRecv27 extends StubReceiverBase { @Override int slot() { return 27; } }
    public static class StubSvc27_0 extends StubServiceBase { @Override int slot() { return 27; } @Override int index() { return 0; } }
    public static class StubSvc27_1 extends StubServiceBase { @Override int slot() { return 27; } @Override int index() { return 1; } }
    public static class StubSvc27_2 extends StubServiceBase { @Override int slot() { return 27; } @Override int index() { return 2; } }
    public static class StubSvc27_3 extends StubServiceBase { @Override int slot() { return 27; } @Override int index() { return 3; } }
    public static class StubProv27_0 extends StubProviderBase { @Override int slot() { return 27; } @Override int index() { return 0; } }
    public static class StubProv27_1 extends StubProviderBase { @Override int slot() { return 27; } @Override int index() { return 1; } }
    public static class StubProv27_2 extends StubProviderBase { @Override int slot() { return 27; } @Override int index() { return 2; } }
    public static class StubProv27_3 extends StubProviderBase { @Override int slot() { return 27; } @Override int index() { return 3; } }
    public static class StubProv27_4 extends StubProviderBase { @Override int slot() { return 27; } @Override int index() { return 4; } }
    public static class StubProv27_5 extends StubProviderBase { @Override int slot() { return 27; } @Override int index() { return 5; } }
    public static class StubProv27_6 extends StubProviderBase { @Override int slot() { return 27; } @Override int index() { return 6; } }
    public static class StubProv27_7 extends StubProviderBase { @Override int slot() { return 27; } @Override int index() { return 7; } }
    public static class StubA28 extends StubActivityBase {}
    public static class StubD28 extends StubActivityBase {}
    public static class StubT28 extends StubActivityBase {}
    public static class StubS28 extends StubActivityBase {}
    public static class StubK28 extends StubActivityBase {}
    public static class StubI28 extends StubActivityBase {}
    public static class StubRecv28 extends StubReceiverBase { @Override int slot() { return 28; } }
    public static class StubSvc28_0 extends StubServiceBase { @Override int slot() { return 28; } @Override int index() { return 0; } }
    public static class StubSvc28_1 extends StubServiceBase { @Override int slot() { return 28; } @Override int index() { return 1; } }
    public static class StubSvc28_2 extends StubServiceBase { @Override int slot() { return 28; } @Override int index() { return 2; } }
    public static class StubSvc28_3 extends StubServiceBase { @Override int slot() { return 28; } @Override int index() { return 3; } }
    public static class StubProv28_0 extends StubProviderBase { @Override int slot() { return 28; } @Override int index() { return 0; } }
    public static class StubProv28_1 extends StubProviderBase { @Override int slot() { return 28; } @Override int index() { return 1; } }
    public static class StubProv28_2 extends StubProviderBase { @Override int slot() { return 28; } @Override int index() { return 2; } }
    public static class StubProv28_3 extends StubProviderBase { @Override int slot() { return 28; } @Override int index() { return 3; } }
    public static class StubProv28_4 extends StubProviderBase { @Override int slot() { return 28; } @Override int index() { return 4; } }
    public static class StubProv28_5 extends StubProviderBase { @Override int slot() { return 28; } @Override int index() { return 5; } }
    public static class StubProv28_6 extends StubProviderBase { @Override int slot() { return 28; } @Override int index() { return 6; } }
    public static class StubProv28_7 extends StubProviderBase { @Override int slot() { return 28; } @Override int index() { return 7; } }
    public static class StubA29 extends StubActivityBase {}
    public static class StubD29 extends StubActivityBase {}
    public static class StubT29 extends StubActivityBase {}
    public static class StubS29 extends StubActivityBase {}
    public static class StubK29 extends StubActivityBase {}
    public static class StubI29 extends StubActivityBase {}
    public static class StubRecv29 extends StubReceiverBase { @Override int slot() { return 29; } }
    public static class StubSvc29_0 extends StubServiceBase { @Override int slot() { return 29; } @Override int index() { return 0; } }
    public static class StubSvc29_1 extends StubServiceBase { @Override int slot() { return 29; } @Override int index() { return 1; } }
    public static class StubSvc29_2 extends StubServiceBase { @Override int slot() { return 29; } @Override int index() { return 2; } }
    public static class StubSvc29_3 extends StubServiceBase { @Override int slot() { return 29; } @Override int index() { return 3; } }
    public static class StubProv29_0 extends StubProviderBase { @Override int slot() { return 29; } @Override int index() { return 0; } }
    public static class StubProv29_1 extends StubProviderBase { @Override int slot() { return 29; } @Override int index() { return 1; } }
    public static class StubProv29_2 extends StubProviderBase { @Override int slot() { return 29; } @Override int index() { return 2; } }
    public static class StubProv29_3 extends StubProviderBase { @Override int slot() { return 29; } @Override int index() { return 3; } }
    public static class StubProv29_4 extends StubProviderBase { @Override int slot() { return 29; } @Override int index() { return 4; } }
    public static class StubProv29_5 extends StubProviderBase { @Override int slot() { return 29; } @Override int index() { return 5; } }
    public static class StubProv29_6 extends StubProviderBase { @Override int slot() { return 29; } @Override int index() { return 6; } }
    public static class StubProv29_7 extends StubProviderBase { @Override int slot() { return 29; } @Override int index() { return 7; } }
    public static class StubA30 extends StubActivityBase {}
    public static class StubD30 extends StubActivityBase {}
    public static class StubT30 extends StubActivityBase {}
    public static class StubS30 extends StubActivityBase {}
    public static class StubK30 extends StubActivityBase {}
    public static class StubI30 extends StubActivityBase {}
    public static class StubRecv30 extends StubReceiverBase { @Override int slot() { return 30; } }
    public static class StubSvc30_0 extends StubServiceBase { @Override int slot() { return 30; } @Override int index() { return 0; } }
    public static class StubSvc30_1 extends StubServiceBase { @Override int slot() { return 30; } @Override int index() { return 1; } }
    public static class StubSvc30_2 extends StubServiceBase { @Override int slot() { return 30; } @Override int index() { return 2; } }
    public static class StubSvc30_3 extends StubServiceBase { @Override int slot() { return 30; } @Override int index() { return 3; } }
    public static class StubProv30_0 extends StubProviderBase { @Override int slot() { return 30; } @Override int index() { return 0; } }
    public static class StubProv30_1 extends StubProviderBase { @Override int slot() { return 30; } @Override int index() { return 1; } }
    public static class StubProv30_2 extends StubProviderBase { @Override int slot() { return 30; } @Override int index() { return 2; } }
    public static class StubProv30_3 extends StubProviderBase { @Override int slot() { return 30; } @Override int index() { return 3; } }
    public static class StubProv30_4 extends StubProviderBase { @Override int slot() { return 30; } @Override int index() { return 4; } }
    public static class StubProv30_5 extends StubProviderBase { @Override int slot() { return 30; } @Override int index() { return 5; } }
    public static class StubProv30_6 extends StubProviderBase { @Override int slot() { return 30; } @Override int index() { return 6; } }
    public static class StubProv30_7 extends StubProviderBase { @Override int slot() { return 30; } @Override int index() { return 7; } }
    public static class StubA31 extends StubActivityBase {}
    public static class StubD31 extends StubActivityBase {}
    public static class StubT31 extends StubActivityBase {}
    public static class StubS31 extends StubActivityBase {}
    public static class StubK31 extends StubActivityBase {}
    public static class StubI31 extends StubActivityBase {}
    public static class StubRecv31 extends StubReceiverBase { @Override int slot() { return 31; } }
    public static class StubSvc31_0 extends StubServiceBase { @Override int slot() { return 31; } @Override int index() { return 0; } }
    public static class StubSvc31_1 extends StubServiceBase { @Override int slot() { return 31; } @Override int index() { return 1; } }
    public static class StubSvc31_2 extends StubServiceBase { @Override int slot() { return 31; } @Override int index() { return 2; } }
    public static class StubSvc31_3 extends StubServiceBase { @Override int slot() { return 31; } @Override int index() { return 3; } }
    public static class StubProv31_0 extends StubProviderBase { @Override int slot() { return 31; } @Override int index() { return 0; } }
    public static class StubProv31_1 extends StubProviderBase { @Override int slot() { return 31; } @Override int index() { return 1; } }
    public static class StubProv31_2 extends StubProviderBase { @Override int slot() { return 31; } @Override int index() { return 2; } }
    public static class StubProv31_3 extends StubProviderBase { @Override int slot() { return 31; } @Override int index() { return 3; } }
    public static class StubProv31_4 extends StubProviderBase { @Override int slot() { return 31; } @Override int index() { return 4; } }
    public static class StubProv31_5 extends StubProviderBase { @Override int slot() { return 31; } @Override int index() { return 5; } }
    public static class StubProv31_6 extends StubProviderBase { @Override int slot() { return 31; } @Override int index() { return 6; } }
    public static class StubProv31_7 extends StubProviderBase { @Override int slot() { return 31; } @Override int index() { return 7; } }
    // v40: slots 32..99 (100 slot processes total).
    public static class StubA32 extends StubActivityBase {}
    public static class StubD32 extends StubActivityBase {}
    public static class StubT32 extends StubActivityBase {}
    public static class StubS32 extends StubActivityBase {}
    public static class StubK32 extends StubActivityBase {}
    public static class StubI32 extends StubActivityBase {}
    public static class StubRecv32 extends StubReceiverBase { @Override int slot() { return 32; } }
    public static class StubSvc32_0 extends StubServiceBase { @Override int slot() { return 32; } @Override int index() { return 0; } }
    public static class StubSvc32_1 extends StubServiceBase { @Override int slot() { return 32; } @Override int index() { return 1; } }
    public static class StubSvc32_2 extends StubServiceBase { @Override int slot() { return 32; } @Override int index() { return 2; } }
    public static class StubSvc32_3 extends StubServiceBase { @Override int slot() { return 32; } @Override int index() { return 3; } }
    public static class StubProv32_0 extends StubProviderBase { @Override int slot() { return 32; } @Override int index() { return 0; } }
    public static class StubProv32_1 extends StubProviderBase { @Override int slot() { return 32; } @Override int index() { return 1; } }
    public static class StubProv32_2 extends StubProviderBase { @Override int slot() { return 32; } @Override int index() { return 2; } }
    public static class StubProv32_3 extends StubProviderBase { @Override int slot() { return 32; } @Override int index() { return 3; } }
    public static class StubProv32_4 extends StubProviderBase { @Override int slot() { return 32; } @Override int index() { return 4; } }
    public static class StubProv32_5 extends StubProviderBase { @Override int slot() { return 32; } @Override int index() { return 5; } }
    public static class StubProv32_6 extends StubProviderBase { @Override int slot() { return 32; } @Override int index() { return 6; } }
    public static class StubProv32_7 extends StubProviderBase { @Override int slot() { return 32; } @Override int index() { return 7; } }
    public static class StubA33 extends StubActivityBase {}
    public static class StubD33 extends StubActivityBase {}
    public static class StubT33 extends StubActivityBase {}
    public static class StubS33 extends StubActivityBase {}
    public static class StubK33 extends StubActivityBase {}
    public static class StubI33 extends StubActivityBase {}
    public static class StubRecv33 extends StubReceiverBase { @Override int slot() { return 33; } }
    public static class StubSvc33_0 extends StubServiceBase { @Override int slot() { return 33; } @Override int index() { return 0; } }
    public static class StubSvc33_1 extends StubServiceBase { @Override int slot() { return 33; } @Override int index() { return 1; } }
    public static class StubSvc33_2 extends StubServiceBase { @Override int slot() { return 33; } @Override int index() { return 2; } }
    public static class StubSvc33_3 extends StubServiceBase { @Override int slot() { return 33; } @Override int index() { return 3; } }
    public static class StubProv33_0 extends StubProviderBase { @Override int slot() { return 33; } @Override int index() { return 0; } }
    public static class StubProv33_1 extends StubProviderBase { @Override int slot() { return 33; } @Override int index() { return 1; } }
    public static class StubProv33_2 extends StubProviderBase { @Override int slot() { return 33; } @Override int index() { return 2; } }
    public static class StubProv33_3 extends StubProviderBase { @Override int slot() { return 33; } @Override int index() { return 3; } }
    public static class StubProv33_4 extends StubProviderBase { @Override int slot() { return 33; } @Override int index() { return 4; } }
    public static class StubProv33_5 extends StubProviderBase { @Override int slot() { return 33; } @Override int index() { return 5; } }
    public static class StubProv33_6 extends StubProviderBase { @Override int slot() { return 33; } @Override int index() { return 6; } }
    public static class StubProv33_7 extends StubProviderBase { @Override int slot() { return 33; } @Override int index() { return 7; } }
    public static class StubA34 extends StubActivityBase {}
    public static class StubD34 extends StubActivityBase {}
    public static class StubT34 extends StubActivityBase {}
    public static class StubS34 extends StubActivityBase {}
    public static class StubK34 extends StubActivityBase {}
    public static class StubI34 extends StubActivityBase {}
    public static class StubRecv34 extends StubReceiverBase { @Override int slot() { return 34; } }
    public static class StubSvc34_0 extends StubServiceBase { @Override int slot() { return 34; } @Override int index() { return 0; } }
    public static class StubSvc34_1 extends StubServiceBase { @Override int slot() { return 34; } @Override int index() { return 1; } }
    public static class StubSvc34_2 extends StubServiceBase { @Override int slot() { return 34; } @Override int index() { return 2; } }
    public static class StubSvc34_3 extends StubServiceBase { @Override int slot() { return 34; } @Override int index() { return 3; } }
    public static class StubProv34_0 extends StubProviderBase { @Override int slot() { return 34; } @Override int index() { return 0; } }
    public static class StubProv34_1 extends StubProviderBase { @Override int slot() { return 34; } @Override int index() { return 1; } }
    public static class StubProv34_2 extends StubProviderBase { @Override int slot() { return 34; } @Override int index() { return 2; } }
    public static class StubProv34_3 extends StubProviderBase { @Override int slot() { return 34; } @Override int index() { return 3; } }
    public static class StubProv34_4 extends StubProviderBase { @Override int slot() { return 34; } @Override int index() { return 4; } }
    public static class StubProv34_5 extends StubProviderBase { @Override int slot() { return 34; } @Override int index() { return 5; } }
    public static class StubProv34_6 extends StubProviderBase { @Override int slot() { return 34; } @Override int index() { return 6; } }
    public static class StubProv34_7 extends StubProviderBase { @Override int slot() { return 34; } @Override int index() { return 7; } }
    public static class StubA35 extends StubActivityBase {}
    public static class StubD35 extends StubActivityBase {}
    public static class StubT35 extends StubActivityBase {}
    public static class StubS35 extends StubActivityBase {}
    public static class StubK35 extends StubActivityBase {}
    public static class StubI35 extends StubActivityBase {}
    public static class StubRecv35 extends StubReceiverBase { @Override int slot() { return 35; } }
    public static class StubSvc35_0 extends StubServiceBase { @Override int slot() { return 35; } @Override int index() { return 0; } }
    public static class StubSvc35_1 extends StubServiceBase { @Override int slot() { return 35; } @Override int index() { return 1; } }
    public static class StubSvc35_2 extends StubServiceBase { @Override int slot() { return 35; } @Override int index() { return 2; } }
    public static class StubSvc35_3 extends StubServiceBase { @Override int slot() { return 35; } @Override int index() { return 3; } }
    public static class StubProv35_0 extends StubProviderBase { @Override int slot() { return 35; } @Override int index() { return 0; } }
    public static class StubProv35_1 extends StubProviderBase { @Override int slot() { return 35; } @Override int index() { return 1; } }
    public static class StubProv35_2 extends StubProviderBase { @Override int slot() { return 35; } @Override int index() { return 2; } }
    public static class StubProv35_3 extends StubProviderBase { @Override int slot() { return 35; } @Override int index() { return 3; } }
    public static class StubProv35_4 extends StubProviderBase { @Override int slot() { return 35; } @Override int index() { return 4; } }
    public static class StubProv35_5 extends StubProviderBase { @Override int slot() { return 35; } @Override int index() { return 5; } }
    public static class StubProv35_6 extends StubProviderBase { @Override int slot() { return 35; } @Override int index() { return 6; } }
    public static class StubProv35_7 extends StubProviderBase { @Override int slot() { return 35; } @Override int index() { return 7; } }
    public static class StubA36 extends StubActivityBase {}
    public static class StubD36 extends StubActivityBase {}
    public static class StubT36 extends StubActivityBase {}
    public static class StubS36 extends StubActivityBase {}
    public static class StubK36 extends StubActivityBase {}
    public static class StubI36 extends StubActivityBase {}
    public static class StubRecv36 extends StubReceiverBase { @Override int slot() { return 36; } }
    public static class StubSvc36_0 extends StubServiceBase { @Override int slot() { return 36; } @Override int index() { return 0; } }
    public static class StubSvc36_1 extends StubServiceBase { @Override int slot() { return 36; } @Override int index() { return 1; } }
    public static class StubSvc36_2 extends StubServiceBase { @Override int slot() { return 36; } @Override int index() { return 2; } }
    public static class StubSvc36_3 extends StubServiceBase { @Override int slot() { return 36; } @Override int index() { return 3; } }
    public static class StubProv36_0 extends StubProviderBase { @Override int slot() { return 36; } @Override int index() { return 0; } }
    public static class StubProv36_1 extends StubProviderBase { @Override int slot() { return 36; } @Override int index() { return 1; } }
    public static class StubProv36_2 extends StubProviderBase { @Override int slot() { return 36; } @Override int index() { return 2; } }
    public static class StubProv36_3 extends StubProviderBase { @Override int slot() { return 36; } @Override int index() { return 3; } }
    public static class StubProv36_4 extends StubProviderBase { @Override int slot() { return 36; } @Override int index() { return 4; } }
    public static class StubProv36_5 extends StubProviderBase { @Override int slot() { return 36; } @Override int index() { return 5; } }
    public static class StubProv36_6 extends StubProviderBase { @Override int slot() { return 36; } @Override int index() { return 6; } }
    public static class StubProv36_7 extends StubProviderBase { @Override int slot() { return 36; } @Override int index() { return 7; } }
    public static class StubA37 extends StubActivityBase {}
    public static class StubD37 extends StubActivityBase {}
    public static class StubT37 extends StubActivityBase {}
    public static class StubS37 extends StubActivityBase {}
    public static class StubK37 extends StubActivityBase {}
    public static class StubI37 extends StubActivityBase {}
    public static class StubRecv37 extends StubReceiverBase { @Override int slot() { return 37; } }
    public static class StubSvc37_0 extends StubServiceBase { @Override int slot() { return 37; } @Override int index() { return 0; } }
    public static class StubSvc37_1 extends StubServiceBase { @Override int slot() { return 37; } @Override int index() { return 1; } }
    public static class StubSvc37_2 extends StubServiceBase { @Override int slot() { return 37; } @Override int index() { return 2; } }
    public static class StubSvc37_3 extends StubServiceBase { @Override int slot() { return 37; } @Override int index() { return 3; } }
    public static class StubProv37_0 extends StubProviderBase { @Override int slot() { return 37; } @Override int index() { return 0; } }
    public static class StubProv37_1 extends StubProviderBase { @Override int slot() { return 37; } @Override int index() { return 1; } }
    public static class StubProv37_2 extends StubProviderBase { @Override int slot() { return 37; } @Override int index() { return 2; } }
    public static class StubProv37_3 extends StubProviderBase { @Override int slot() { return 37; } @Override int index() { return 3; } }
    public static class StubProv37_4 extends StubProviderBase { @Override int slot() { return 37; } @Override int index() { return 4; } }
    public static class StubProv37_5 extends StubProviderBase { @Override int slot() { return 37; } @Override int index() { return 5; } }
    public static class StubProv37_6 extends StubProviderBase { @Override int slot() { return 37; } @Override int index() { return 6; } }
    public static class StubProv37_7 extends StubProviderBase { @Override int slot() { return 37; } @Override int index() { return 7; } }
    public static class StubA38 extends StubActivityBase {}
    public static class StubD38 extends StubActivityBase {}
    public static class StubT38 extends StubActivityBase {}
    public static class StubS38 extends StubActivityBase {}
    public static class StubK38 extends StubActivityBase {}
    public static class StubI38 extends StubActivityBase {}
    public static class StubRecv38 extends StubReceiverBase { @Override int slot() { return 38; } }
    public static class StubSvc38_0 extends StubServiceBase { @Override int slot() { return 38; } @Override int index() { return 0; } }
    public static class StubSvc38_1 extends StubServiceBase { @Override int slot() { return 38; } @Override int index() { return 1; } }
    public static class StubSvc38_2 extends StubServiceBase { @Override int slot() { return 38; } @Override int index() { return 2; } }
    public static class StubSvc38_3 extends StubServiceBase { @Override int slot() { return 38; } @Override int index() { return 3; } }
    public static class StubProv38_0 extends StubProviderBase { @Override int slot() { return 38; } @Override int index() { return 0; } }
    public static class StubProv38_1 extends StubProviderBase { @Override int slot() { return 38; } @Override int index() { return 1; } }
    public static class StubProv38_2 extends StubProviderBase { @Override int slot() { return 38; } @Override int index() { return 2; } }
    public static class StubProv38_3 extends StubProviderBase { @Override int slot() { return 38; } @Override int index() { return 3; } }
    public static class StubProv38_4 extends StubProviderBase { @Override int slot() { return 38; } @Override int index() { return 4; } }
    public static class StubProv38_5 extends StubProviderBase { @Override int slot() { return 38; } @Override int index() { return 5; } }
    public static class StubProv38_6 extends StubProviderBase { @Override int slot() { return 38; } @Override int index() { return 6; } }
    public static class StubProv38_7 extends StubProviderBase { @Override int slot() { return 38; } @Override int index() { return 7; } }
    public static class StubA39 extends StubActivityBase {}
    public static class StubD39 extends StubActivityBase {}
    public static class StubT39 extends StubActivityBase {}
    public static class StubS39 extends StubActivityBase {}
    public static class StubK39 extends StubActivityBase {}
    public static class StubI39 extends StubActivityBase {}
    public static class StubRecv39 extends StubReceiverBase { @Override int slot() { return 39; } }
    public static class StubSvc39_0 extends StubServiceBase { @Override int slot() { return 39; } @Override int index() { return 0; } }
    public static class StubSvc39_1 extends StubServiceBase { @Override int slot() { return 39; } @Override int index() { return 1; } }
    public static class StubSvc39_2 extends StubServiceBase { @Override int slot() { return 39; } @Override int index() { return 2; } }
    public static class StubSvc39_3 extends StubServiceBase { @Override int slot() { return 39; } @Override int index() { return 3; } }
    public static class StubProv39_0 extends StubProviderBase { @Override int slot() { return 39; } @Override int index() { return 0; } }
    public static class StubProv39_1 extends StubProviderBase { @Override int slot() { return 39; } @Override int index() { return 1; } }
    public static class StubProv39_2 extends StubProviderBase { @Override int slot() { return 39; } @Override int index() { return 2; } }
    public static class StubProv39_3 extends StubProviderBase { @Override int slot() { return 39; } @Override int index() { return 3; } }
    public static class StubProv39_4 extends StubProviderBase { @Override int slot() { return 39; } @Override int index() { return 4; } }
    public static class StubProv39_5 extends StubProviderBase { @Override int slot() { return 39; } @Override int index() { return 5; } }
    public static class StubProv39_6 extends StubProviderBase { @Override int slot() { return 39; } @Override int index() { return 6; } }
    public static class StubProv39_7 extends StubProviderBase { @Override int slot() { return 39; } @Override int index() { return 7; } }
    public static class StubA40 extends StubActivityBase {}
    public static class StubD40 extends StubActivityBase {}
    public static class StubT40 extends StubActivityBase {}
    public static class StubS40 extends StubActivityBase {}
    public static class StubK40 extends StubActivityBase {}
    public static class StubI40 extends StubActivityBase {}
    public static class StubRecv40 extends StubReceiverBase { @Override int slot() { return 40; } }
    public static class StubSvc40_0 extends StubServiceBase { @Override int slot() { return 40; } @Override int index() { return 0; } }
    public static class StubSvc40_1 extends StubServiceBase { @Override int slot() { return 40; } @Override int index() { return 1; } }
    public static class StubSvc40_2 extends StubServiceBase { @Override int slot() { return 40; } @Override int index() { return 2; } }
    public static class StubSvc40_3 extends StubServiceBase { @Override int slot() { return 40; } @Override int index() { return 3; } }
    public static class StubProv40_0 extends StubProviderBase { @Override int slot() { return 40; } @Override int index() { return 0; } }
    public static class StubProv40_1 extends StubProviderBase { @Override int slot() { return 40; } @Override int index() { return 1; } }
    public static class StubProv40_2 extends StubProviderBase { @Override int slot() { return 40; } @Override int index() { return 2; } }
    public static class StubProv40_3 extends StubProviderBase { @Override int slot() { return 40; } @Override int index() { return 3; } }
    public static class StubProv40_4 extends StubProviderBase { @Override int slot() { return 40; } @Override int index() { return 4; } }
    public static class StubProv40_5 extends StubProviderBase { @Override int slot() { return 40; } @Override int index() { return 5; } }
    public static class StubProv40_6 extends StubProviderBase { @Override int slot() { return 40; } @Override int index() { return 6; } }
    public static class StubProv40_7 extends StubProviderBase { @Override int slot() { return 40; } @Override int index() { return 7; } }
    public static class StubA41 extends StubActivityBase {}
    public static class StubD41 extends StubActivityBase {}
    public static class StubT41 extends StubActivityBase {}
    public static class StubS41 extends StubActivityBase {}
    public static class StubK41 extends StubActivityBase {}
    public static class StubI41 extends StubActivityBase {}
    public static class StubRecv41 extends StubReceiverBase { @Override int slot() { return 41; } }
    public static class StubSvc41_0 extends StubServiceBase { @Override int slot() { return 41; } @Override int index() { return 0; } }
    public static class StubSvc41_1 extends StubServiceBase { @Override int slot() { return 41; } @Override int index() { return 1; } }
    public static class StubSvc41_2 extends StubServiceBase { @Override int slot() { return 41; } @Override int index() { return 2; } }
    public static class StubSvc41_3 extends StubServiceBase { @Override int slot() { return 41; } @Override int index() { return 3; } }
    public static class StubProv41_0 extends StubProviderBase { @Override int slot() { return 41; } @Override int index() { return 0; } }
    public static class StubProv41_1 extends StubProviderBase { @Override int slot() { return 41; } @Override int index() { return 1; } }
    public static class StubProv41_2 extends StubProviderBase { @Override int slot() { return 41; } @Override int index() { return 2; } }
    public static class StubProv41_3 extends StubProviderBase { @Override int slot() { return 41; } @Override int index() { return 3; } }
    public static class StubProv41_4 extends StubProviderBase { @Override int slot() { return 41; } @Override int index() { return 4; } }
    public static class StubProv41_5 extends StubProviderBase { @Override int slot() { return 41; } @Override int index() { return 5; } }
    public static class StubProv41_6 extends StubProviderBase { @Override int slot() { return 41; } @Override int index() { return 6; } }
    public static class StubProv41_7 extends StubProviderBase { @Override int slot() { return 41; } @Override int index() { return 7; } }
    public static class StubA42 extends StubActivityBase {}
    public static class StubD42 extends StubActivityBase {}
    public static class StubT42 extends StubActivityBase {}
    public static class StubS42 extends StubActivityBase {}
    public static class StubK42 extends StubActivityBase {}
    public static class StubI42 extends StubActivityBase {}
    public static class StubRecv42 extends StubReceiverBase { @Override int slot() { return 42; } }
    public static class StubSvc42_0 extends StubServiceBase { @Override int slot() { return 42; } @Override int index() { return 0; } }
    public static class StubSvc42_1 extends StubServiceBase { @Override int slot() { return 42; } @Override int index() { return 1; } }
    public static class StubSvc42_2 extends StubServiceBase { @Override int slot() { return 42; } @Override int index() { return 2; } }
    public static class StubSvc42_3 extends StubServiceBase { @Override int slot() { return 42; } @Override int index() { return 3; } }
    public static class StubProv42_0 extends StubProviderBase { @Override int slot() { return 42; } @Override int index() { return 0; } }
    public static class StubProv42_1 extends StubProviderBase { @Override int slot() { return 42; } @Override int index() { return 1; } }
    public static class StubProv42_2 extends StubProviderBase { @Override int slot() { return 42; } @Override int index() { return 2; } }
    public static class StubProv42_3 extends StubProviderBase { @Override int slot() { return 42; } @Override int index() { return 3; } }
    public static class StubProv42_4 extends StubProviderBase { @Override int slot() { return 42; } @Override int index() { return 4; } }
    public static class StubProv42_5 extends StubProviderBase { @Override int slot() { return 42; } @Override int index() { return 5; } }
    public static class StubProv42_6 extends StubProviderBase { @Override int slot() { return 42; } @Override int index() { return 6; } }
    public static class StubProv42_7 extends StubProviderBase { @Override int slot() { return 42; } @Override int index() { return 7; } }
    public static class StubA43 extends StubActivityBase {}
    public static class StubD43 extends StubActivityBase {}
    public static class StubT43 extends StubActivityBase {}
    public static class StubS43 extends StubActivityBase {}
    public static class StubK43 extends StubActivityBase {}
    public static class StubI43 extends StubActivityBase {}
    public static class StubRecv43 extends StubReceiverBase { @Override int slot() { return 43; } }
    public static class StubSvc43_0 extends StubServiceBase { @Override int slot() { return 43; } @Override int index() { return 0; } }
    public static class StubSvc43_1 extends StubServiceBase { @Override int slot() { return 43; } @Override int index() { return 1; } }
    public static class StubSvc43_2 extends StubServiceBase { @Override int slot() { return 43; } @Override int index() { return 2; } }
    public static class StubSvc43_3 extends StubServiceBase { @Override int slot() { return 43; } @Override int index() { return 3; } }
    public static class StubProv43_0 extends StubProviderBase { @Override int slot() { return 43; } @Override int index() { return 0; } }
    public static class StubProv43_1 extends StubProviderBase { @Override int slot() { return 43; } @Override int index() { return 1; } }
    public static class StubProv43_2 extends StubProviderBase { @Override int slot() { return 43; } @Override int index() { return 2; } }
    public static class StubProv43_3 extends StubProviderBase { @Override int slot() { return 43; } @Override int index() { return 3; } }
    public static class StubProv43_4 extends StubProviderBase { @Override int slot() { return 43; } @Override int index() { return 4; } }
    public static class StubProv43_5 extends StubProviderBase { @Override int slot() { return 43; } @Override int index() { return 5; } }
    public static class StubProv43_6 extends StubProviderBase { @Override int slot() { return 43; } @Override int index() { return 6; } }
    public static class StubProv43_7 extends StubProviderBase { @Override int slot() { return 43; } @Override int index() { return 7; } }
    public static class StubA44 extends StubActivityBase {}
    public static class StubD44 extends StubActivityBase {}
    public static class StubT44 extends StubActivityBase {}
    public static class StubS44 extends StubActivityBase {}
    public static class StubK44 extends StubActivityBase {}
    public static class StubI44 extends StubActivityBase {}
    public static class StubRecv44 extends StubReceiverBase { @Override int slot() { return 44; } }
    public static class StubSvc44_0 extends StubServiceBase { @Override int slot() { return 44; } @Override int index() { return 0; } }
    public static class StubSvc44_1 extends StubServiceBase { @Override int slot() { return 44; } @Override int index() { return 1; } }
    public static class StubSvc44_2 extends StubServiceBase { @Override int slot() { return 44; } @Override int index() { return 2; } }
    public static class StubSvc44_3 extends StubServiceBase { @Override int slot() { return 44; } @Override int index() { return 3; } }
    public static class StubProv44_0 extends StubProviderBase { @Override int slot() { return 44; } @Override int index() { return 0; } }
    public static class StubProv44_1 extends StubProviderBase { @Override int slot() { return 44; } @Override int index() { return 1; } }
    public static class StubProv44_2 extends StubProviderBase { @Override int slot() { return 44; } @Override int index() { return 2; } }
    public static class StubProv44_3 extends StubProviderBase { @Override int slot() { return 44; } @Override int index() { return 3; } }
    public static class StubProv44_4 extends StubProviderBase { @Override int slot() { return 44; } @Override int index() { return 4; } }
    public static class StubProv44_5 extends StubProviderBase { @Override int slot() { return 44; } @Override int index() { return 5; } }
    public static class StubProv44_6 extends StubProviderBase { @Override int slot() { return 44; } @Override int index() { return 6; } }
    public static class StubProv44_7 extends StubProviderBase { @Override int slot() { return 44; } @Override int index() { return 7; } }
    public static class StubA45 extends StubActivityBase {}
    public static class StubD45 extends StubActivityBase {}
    public static class StubT45 extends StubActivityBase {}
    public static class StubS45 extends StubActivityBase {}
    public static class StubK45 extends StubActivityBase {}
    public static class StubI45 extends StubActivityBase {}
    public static class StubRecv45 extends StubReceiverBase { @Override int slot() { return 45; } }
    public static class StubSvc45_0 extends StubServiceBase { @Override int slot() { return 45; } @Override int index() { return 0; } }
    public static class StubSvc45_1 extends StubServiceBase { @Override int slot() { return 45; } @Override int index() { return 1; } }
    public static class StubSvc45_2 extends StubServiceBase { @Override int slot() { return 45; } @Override int index() { return 2; } }
    public static class StubSvc45_3 extends StubServiceBase { @Override int slot() { return 45; } @Override int index() { return 3; } }
    public static class StubProv45_0 extends StubProviderBase { @Override int slot() { return 45; } @Override int index() { return 0; } }
    public static class StubProv45_1 extends StubProviderBase { @Override int slot() { return 45; } @Override int index() { return 1; } }
    public static class StubProv45_2 extends StubProviderBase { @Override int slot() { return 45; } @Override int index() { return 2; } }
    public static class StubProv45_3 extends StubProviderBase { @Override int slot() { return 45; } @Override int index() { return 3; } }
    public static class StubProv45_4 extends StubProviderBase { @Override int slot() { return 45; } @Override int index() { return 4; } }
    public static class StubProv45_5 extends StubProviderBase { @Override int slot() { return 45; } @Override int index() { return 5; } }
    public static class StubProv45_6 extends StubProviderBase { @Override int slot() { return 45; } @Override int index() { return 6; } }
    public static class StubProv45_7 extends StubProviderBase { @Override int slot() { return 45; } @Override int index() { return 7; } }
    public static class StubA46 extends StubActivityBase {}
    public static class StubD46 extends StubActivityBase {}
    public static class StubT46 extends StubActivityBase {}
    public static class StubS46 extends StubActivityBase {}
    public static class StubK46 extends StubActivityBase {}
    public static class StubI46 extends StubActivityBase {}
    public static class StubRecv46 extends StubReceiverBase { @Override int slot() { return 46; } }
    public static class StubSvc46_0 extends StubServiceBase { @Override int slot() { return 46; } @Override int index() { return 0; } }
    public static class StubSvc46_1 extends StubServiceBase { @Override int slot() { return 46; } @Override int index() { return 1; } }
    public static class StubSvc46_2 extends StubServiceBase { @Override int slot() { return 46; } @Override int index() { return 2; } }
    public static class StubSvc46_3 extends StubServiceBase { @Override int slot() { return 46; } @Override int index() { return 3; } }
    public static class StubProv46_0 extends StubProviderBase { @Override int slot() { return 46; } @Override int index() { return 0; } }
    public static class StubProv46_1 extends StubProviderBase { @Override int slot() { return 46; } @Override int index() { return 1; } }
    public static class StubProv46_2 extends StubProviderBase { @Override int slot() { return 46; } @Override int index() { return 2; } }
    public static class StubProv46_3 extends StubProviderBase { @Override int slot() { return 46; } @Override int index() { return 3; } }
    public static class StubProv46_4 extends StubProviderBase { @Override int slot() { return 46; } @Override int index() { return 4; } }
    public static class StubProv46_5 extends StubProviderBase { @Override int slot() { return 46; } @Override int index() { return 5; } }
    public static class StubProv46_6 extends StubProviderBase { @Override int slot() { return 46; } @Override int index() { return 6; } }
    public static class StubProv46_7 extends StubProviderBase { @Override int slot() { return 46; } @Override int index() { return 7; } }
    public static class StubA47 extends StubActivityBase {}
    public static class StubD47 extends StubActivityBase {}
    public static class StubT47 extends StubActivityBase {}
    public static class StubS47 extends StubActivityBase {}
    public static class StubK47 extends StubActivityBase {}
    public static class StubI47 extends StubActivityBase {}
    public static class StubRecv47 extends StubReceiverBase { @Override int slot() { return 47; } }
    public static class StubSvc47_0 extends StubServiceBase { @Override int slot() { return 47; } @Override int index() { return 0; } }
    public static class StubSvc47_1 extends StubServiceBase { @Override int slot() { return 47; } @Override int index() { return 1; } }
    public static class StubSvc47_2 extends StubServiceBase { @Override int slot() { return 47; } @Override int index() { return 2; } }
    public static class StubSvc47_3 extends StubServiceBase { @Override int slot() { return 47; } @Override int index() { return 3; } }
    public static class StubProv47_0 extends StubProviderBase { @Override int slot() { return 47; } @Override int index() { return 0; } }
    public static class StubProv47_1 extends StubProviderBase { @Override int slot() { return 47; } @Override int index() { return 1; } }
    public static class StubProv47_2 extends StubProviderBase { @Override int slot() { return 47; } @Override int index() { return 2; } }
    public static class StubProv47_3 extends StubProviderBase { @Override int slot() { return 47; } @Override int index() { return 3; } }
    public static class StubProv47_4 extends StubProviderBase { @Override int slot() { return 47; } @Override int index() { return 4; } }
    public static class StubProv47_5 extends StubProviderBase { @Override int slot() { return 47; } @Override int index() { return 5; } }
    public static class StubProv47_6 extends StubProviderBase { @Override int slot() { return 47; } @Override int index() { return 6; } }
    public static class StubProv47_7 extends StubProviderBase { @Override int slot() { return 47; } @Override int index() { return 7; } }
    public static class StubA48 extends StubActivityBase {}
    public static class StubD48 extends StubActivityBase {}
    public static class StubT48 extends StubActivityBase {}
    public static class StubS48 extends StubActivityBase {}
    public static class StubK48 extends StubActivityBase {}
    public static class StubI48 extends StubActivityBase {}
    public static class StubRecv48 extends StubReceiverBase { @Override int slot() { return 48; } }
    public static class StubSvc48_0 extends StubServiceBase { @Override int slot() { return 48; } @Override int index() { return 0; } }
    public static class StubSvc48_1 extends StubServiceBase { @Override int slot() { return 48; } @Override int index() { return 1; } }
    public static class StubSvc48_2 extends StubServiceBase { @Override int slot() { return 48; } @Override int index() { return 2; } }
    public static class StubSvc48_3 extends StubServiceBase { @Override int slot() { return 48; } @Override int index() { return 3; } }
    public static class StubProv48_0 extends StubProviderBase { @Override int slot() { return 48; } @Override int index() { return 0; } }
    public static class StubProv48_1 extends StubProviderBase { @Override int slot() { return 48; } @Override int index() { return 1; } }
    public static class StubProv48_2 extends StubProviderBase { @Override int slot() { return 48; } @Override int index() { return 2; } }
    public static class StubProv48_3 extends StubProviderBase { @Override int slot() { return 48; } @Override int index() { return 3; } }
    public static class StubProv48_4 extends StubProviderBase { @Override int slot() { return 48; } @Override int index() { return 4; } }
    public static class StubProv48_5 extends StubProviderBase { @Override int slot() { return 48; } @Override int index() { return 5; } }
    public static class StubProv48_6 extends StubProviderBase { @Override int slot() { return 48; } @Override int index() { return 6; } }
    public static class StubProv48_7 extends StubProviderBase { @Override int slot() { return 48; } @Override int index() { return 7; } }
    public static class StubA49 extends StubActivityBase {}
    public static class StubD49 extends StubActivityBase {}
    public static class StubT49 extends StubActivityBase {}
    public static class StubS49 extends StubActivityBase {}
    public static class StubK49 extends StubActivityBase {}
    public static class StubI49 extends StubActivityBase {}
    public static class StubRecv49 extends StubReceiverBase { @Override int slot() { return 49; } }
    public static class StubSvc49_0 extends StubServiceBase { @Override int slot() { return 49; } @Override int index() { return 0; } }
    public static class StubSvc49_1 extends StubServiceBase { @Override int slot() { return 49; } @Override int index() { return 1; } }
    public static class StubSvc49_2 extends StubServiceBase { @Override int slot() { return 49; } @Override int index() { return 2; } }
    public static class StubSvc49_3 extends StubServiceBase { @Override int slot() { return 49; } @Override int index() { return 3; } }
    public static class StubProv49_0 extends StubProviderBase { @Override int slot() { return 49; } @Override int index() { return 0; } }
    public static class StubProv49_1 extends StubProviderBase { @Override int slot() { return 49; } @Override int index() { return 1; } }
    public static class StubProv49_2 extends StubProviderBase { @Override int slot() { return 49; } @Override int index() { return 2; } }
    public static class StubProv49_3 extends StubProviderBase { @Override int slot() { return 49; } @Override int index() { return 3; } }
    public static class StubProv49_4 extends StubProviderBase { @Override int slot() { return 49; } @Override int index() { return 4; } }
    public static class StubProv49_5 extends StubProviderBase { @Override int slot() { return 49; } @Override int index() { return 5; } }
    public static class StubProv49_6 extends StubProviderBase { @Override int slot() { return 49; } @Override int index() { return 6; } }
    public static class StubProv49_7 extends StubProviderBase { @Override int slot() { return 49; } @Override int index() { return 7; } }
    public static class StubA50 extends StubActivityBase {}
    public static class StubD50 extends StubActivityBase {}
    public static class StubT50 extends StubActivityBase {}
    public static class StubS50 extends StubActivityBase {}
    public static class StubK50 extends StubActivityBase {}
    public static class StubI50 extends StubActivityBase {}
    public static class StubRecv50 extends StubReceiverBase { @Override int slot() { return 50; } }
    public static class StubSvc50_0 extends StubServiceBase { @Override int slot() { return 50; } @Override int index() { return 0; } }
    public static class StubSvc50_1 extends StubServiceBase { @Override int slot() { return 50; } @Override int index() { return 1; } }
    public static class StubSvc50_2 extends StubServiceBase { @Override int slot() { return 50; } @Override int index() { return 2; } }
    public static class StubSvc50_3 extends StubServiceBase { @Override int slot() { return 50; } @Override int index() { return 3; } }
    public static class StubProv50_0 extends StubProviderBase { @Override int slot() { return 50; } @Override int index() { return 0; } }
    public static class StubProv50_1 extends StubProviderBase { @Override int slot() { return 50; } @Override int index() { return 1; } }
    public static class StubProv50_2 extends StubProviderBase { @Override int slot() { return 50; } @Override int index() { return 2; } }
    public static class StubProv50_3 extends StubProviderBase { @Override int slot() { return 50; } @Override int index() { return 3; } }
    public static class StubProv50_4 extends StubProviderBase { @Override int slot() { return 50; } @Override int index() { return 4; } }
    public static class StubProv50_5 extends StubProviderBase { @Override int slot() { return 50; } @Override int index() { return 5; } }
    public static class StubProv50_6 extends StubProviderBase { @Override int slot() { return 50; } @Override int index() { return 6; } }
    public static class StubProv50_7 extends StubProviderBase { @Override int slot() { return 50; } @Override int index() { return 7; } }
    public static class StubA51 extends StubActivityBase {}
    public static class StubD51 extends StubActivityBase {}
    public static class StubT51 extends StubActivityBase {}
    public static class StubS51 extends StubActivityBase {}
    public static class StubK51 extends StubActivityBase {}
    public static class StubI51 extends StubActivityBase {}
    public static class StubRecv51 extends StubReceiverBase { @Override int slot() { return 51; } }
    public static class StubSvc51_0 extends StubServiceBase { @Override int slot() { return 51; } @Override int index() { return 0; } }
    public static class StubSvc51_1 extends StubServiceBase { @Override int slot() { return 51; } @Override int index() { return 1; } }
    public static class StubSvc51_2 extends StubServiceBase { @Override int slot() { return 51; } @Override int index() { return 2; } }
    public static class StubSvc51_3 extends StubServiceBase { @Override int slot() { return 51; } @Override int index() { return 3; } }
    public static class StubProv51_0 extends StubProviderBase { @Override int slot() { return 51; } @Override int index() { return 0; } }
    public static class StubProv51_1 extends StubProviderBase { @Override int slot() { return 51; } @Override int index() { return 1; } }
    public static class StubProv51_2 extends StubProviderBase { @Override int slot() { return 51; } @Override int index() { return 2; } }
    public static class StubProv51_3 extends StubProviderBase { @Override int slot() { return 51; } @Override int index() { return 3; } }
    public static class StubProv51_4 extends StubProviderBase { @Override int slot() { return 51; } @Override int index() { return 4; } }
    public static class StubProv51_5 extends StubProviderBase { @Override int slot() { return 51; } @Override int index() { return 5; } }
    public static class StubProv51_6 extends StubProviderBase { @Override int slot() { return 51; } @Override int index() { return 6; } }
    public static class StubProv51_7 extends StubProviderBase { @Override int slot() { return 51; } @Override int index() { return 7; } }
    public static class StubA52 extends StubActivityBase {}
    public static class StubD52 extends StubActivityBase {}
    public static class StubT52 extends StubActivityBase {}
    public static class StubS52 extends StubActivityBase {}
    public static class StubK52 extends StubActivityBase {}
    public static class StubI52 extends StubActivityBase {}
    public static class StubRecv52 extends StubReceiverBase { @Override int slot() { return 52; } }
    public static class StubSvc52_0 extends StubServiceBase { @Override int slot() { return 52; } @Override int index() { return 0; } }
    public static class StubSvc52_1 extends StubServiceBase { @Override int slot() { return 52; } @Override int index() { return 1; } }
    public static class StubSvc52_2 extends StubServiceBase { @Override int slot() { return 52; } @Override int index() { return 2; } }
    public static class StubSvc52_3 extends StubServiceBase { @Override int slot() { return 52; } @Override int index() { return 3; } }
    public static class StubProv52_0 extends StubProviderBase { @Override int slot() { return 52; } @Override int index() { return 0; } }
    public static class StubProv52_1 extends StubProviderBase { @Override int slot() { return 52; } @Override int index() { return 1; } }
    public static class StubProv52_2 extends StubProviderBase { @Override int slot() { return 52; } @Override int index() { return 2; } }
    public static class StubProv52_3 extends StubProviderBase { @Override int slot() { return 52; } @Override int index() { return 3; } }
    public static class StubProv52_4 extends StubProviderBase { @Override int slot() { return 52; } @Override int index() { return 4; } }
    public static class StubProv52_5 extends StubProviderBase { @Override int slot() { return 52; } @Override int index() { return 5; } }
    public static class StubProv52_6 extends StubProviderBase { @Override int slot() { return 52; } @Override int index() { return 6; } }
    public static class StubProv52_7 extends StubProviderBase { @Override int slot() { return 52; } @Override int index() { return 7; } }
    public static class StubA53 extends StubActivityBase {}
    public static class StubD53 extends StubActivityBase {}
    public static class StubT53 extends StubActivityBase {}
    public static class StubS53 extends StubActivityBase {}
    public static class StubK53 extends StubActivityBase {}
    public static class StubI53 extends StubActivityBase {}
    public static class StubRecv53 extends StubReceiverBase { @Override int slot() { return 53; } }
    public static class StubSvc53_0 extends StubServiceBase { @Override int slot() { return 53; } @Override int index() { return 0; } }
    public static class StubSvc53_1 extends StubServiceBase { @Override int slot() { return 53; } @Override int index() { return 1; } }
    public static class StubSvc53_2 extends StubServiceBase { @Override int slot() { return 53; } @Override int index() { return 2; } }
    public static class StubSvc53_3 extends StubServiceBase { @Override int slot() { return 53; } @Override int index() { return 3; } }
    public static class StubProv53_0 extends StubProviderBase { @Override int slot() { return 53; } @Override int index() { return 0; } }
    public static class StubProv53_1 extends StubProviderBase { @Override int slot() { return 53; } @Override int index() { return 1; } }
    public static class StubProv53_2 extends StubProviderBase { @Override int slot() { return 53; } @Override int index() { return 2; } }
    public static class StubProv53_3 extends StubProviderBase { @Override int slot() { return 53; } @Override int index() { return 3; } }
    public static class StubProv53_4 extends StubProviderBase { @Override int slot() { return 53; } @Override int index() { return 4; } }
    public static class StubProv53_5 extends StubProviderBase { @Override int slot() { return 53; } @Override int index() { return 5; } }
    public static class StubProv53_6 extends StubProviderBase { @Override int slot() { return 53; } @Override int index() { return 6; } }
    public static class StubProv53_7 extends StubProviderBase { @Override int slot() { return 53; } @Override int index() { return 7; } }
    public static class StubA54 extends StubActivityBase {}
    public static class StubD54 extends StubActivityBase {}
    public static class StubT54 extends StubActivityBase {}
    public static class StubS54 extends StubActivityBase {}
    public static class StubK54 extends StubActivityBase {}
    public static class StubI54 extends StubActivityBase {}
    public static class StubRecv54 extends StubReceiverBase { @Override int slot() { return 54; } }
    public static class StubSvc54_0 extends StubServiceBase { @Override int slot() { return 54; } @Override int index() { return 0; } }
    public static class StubSvc54_1 extends StubServiceBase { @Override int slot() { return 54; } @Override int index() { return 1; } }
    public static class StubSvc54_2 extends StubServiceBase { @Override int slot() { return 54; } @Override int index() { return 2; } }
    public static class StubSvc54_3 extends StubServiceBase { @Override int slot() { return 54; } @Override int index() { return 3; } }
    public static class StubProv54_0 extends StubProviderBase { @Override int slot() { return 54; } @Override int index() { return 0; } }
    public static class StubProv54_1 extends StubProviderBase { @Override int slot() { return 54; } @Override int index() { return 1; } }
    public static class StubProv54_2 extends StubProviderBase { @Override int slot() { return 54; } @Override int index() { return 2; } }
    public static class StubProv54_3 extends StubProviderBase { @Override int slot() { return 54; } @Override int index() { return 3; } }
    public static class StubProv54_4 extends StubProviderBase { @Override int slot() { return 54; } @Override int index() { return 4; } }
    public static class StubProv54_5 extends StubProviderBase { @Override int slot() { return 54; } @Override int index() { return 5; } }
    public static class StubProv54_6 extends StubProviderBase { @Override int slot() { return 54; } @Override int index() { return 6; } }
    public static class StubProv54_7 extends StubProviderBase { @Override int slot() { return 54; } @Override int index() { return 7; } }
    public static class StubA55 extends StubActivityBase {}
    public static class StubD55 extends StubActivityBase {}
    public static class StubT55 extends StubActivityBase {}
    public static class StubS55 extends StubActivityBase {}
    public static class StubK55 extends StubActivityBase {}
    public static class StubI55 extends StubActivityBase {}
    public static class StubRecv55 extends StubReceiverBase { @Override int slot() { return 55; } }
    public static class StubSvc55_0 extends StubServiceBase { @Override int slot() { return 55; } @Override int index() { return 0; } }
    public static class StubSvc55_1 extends StubServiceBase { @Override int slot() { return 55; } @Override int index() { return 1; } }
    public static class StubSvc55_2 extends StubServiceBase { @Override int slot() { return 55; } @Override int index() { return 2; } }
    public static class StubSvc55_3 extends StubServiceBase { @Override int slot() { return 55; } @Override int index() { return 3; } }
    public static class StubProv55_0 extends StubProviderBase { @Override int slot() { return 55; } @Override int index() { return 0; } }
    public static class StubProv55_1 extends StubProviderBase { @Override int slot() { return 55; } @Override int index() { return 1; } }
    public static class StubProv55_2 extends StubProviderBase { @Override int slot() { return 55; } @Override int index() { return 2; } }
    public static class StubProv55_3 extends StubProviderBase { @Override int slot() { return 55; } @Override int index() { return 3; } }
    public static class StubProv55_4 extends StubProviderBase { @Override int slot() { return 55; } @Override int index() { return 4; } }
    public static class StubProv55_5 extends StubProviderBase { @Override int slot() { return 55; } @Override int index() { return 5; } }
    public static class StubProv55_6 extends StubProviderBase { @Override int slot() { return 55; } @Override int index() { return 6; } }
    public static class StubProv55_7 extends StubProviderBase { @Override int slot() { return 55; } @Override int index() { return 7; } }
    public static class StubA56 extends StubActivityBase {}
    public static class StubD56 extends StubActivityBase {}
    public static class StubT56 extends StubActivityBase {}
    public static class StubS56 extends StubActivityBase {}
    public static class StubK56 extends StubActivityBase {}
    public static class StubI56 extends StubActivityBase {}
    public static class StubRecv56 extends StubReceiverBase { @Override int slot() { return 56; } }
    public static class StubSvc56_0 extends StubServiceBase { @Override int slot() { return 56; } @Override int index() { return 0; } }
    public static class StubSvc56_1 extends StubServiceBase { @Override int slot() { return 56; } @Override int index() { return 1; } }
    public static class StubSvc56_2 extends StubServiceBase { @Override int slot() { return 56; } @Override int index() { return 2; } }
    public static class StubSvc56_3 extends StubServiceBase { @Override int slot() { return 56; } @Override int index() { return 3; } }
    public static class StubProv56_0 extends StubProviderBase { @Override int slot() { return 56; } @Override int index() { return 0; } }
    public static class StubProv56_1 extends StubProviderBase { @Override int slot() { return 56; } @Override int index() { return 1; } }
    public static class StubProv56_2 extends StubProviderBase { @Override int slot() { return 56; } @Override int index() { return 2; } }
    public static class StubProv56_3 extends StubProviderBase { @Override int slot() { return 56; } @Override int index() { return 3; } }
    public static class StubProv56_4 extends StubProviderBase { @Override int slot() { return 56; } @Override int index() { return 4; } }
    public static class StubProv56_5 extends StubProviderBase { @Override int slot() { return 56; } @Override int index() { return 5; } }
    public static class StubProv56_6 extends StubProviderBase { @Override int slot() { return 56; } @Override int index() { return 6; } }
    public static class StubProv56_7 extends StubProviderBase { @Override int slot() { return 56; } @Override int index() { return 7; } }
    public static class StubA57 extends StubActivityBase {}
    public static class StubD57 extends StubActivityBase {}
    public static class StubT57 extends StubActivityBase {}
    public static class StubS57 extends StubActivityBase {}
    public static class StubK57 extends StubActivityBase {}
    public static class StubI57 extends StubActivityBase {}
    public static class StubRecv57 extends StubReceiverBase { @Override int slot() { return 57; } }
    public static class StubSvc57_0 extends StubServiceBase { @Override int slot() { return 57; } @Override int index() { return 0; } }
    public static class StubSvc57_1 extends StubServiceBase { @Override int slot() { return 57; } @Override int index() { return 1; } }
    public static class StubSvc57_2 extends StubServiceBase { @Override int slot() { return 57; } @Override int index() { return 2; } }
    public static class StubSvc57_3 extends StubServiceBase { @Override int slot() { return 57; } @Override int index() { return 3; } }
    public static class StubProv57_0 extends StubProviderBase { @Override int slot() { return 57; } @Override int index() { return 0; } }
    public static class StubProv57_1 extends StubProviderBase { @Override int slot() { return 57; } @Override int index() { return 1; } }
    public static class StubProv57_2 extends StubProviderBase { @Override int slot() { return 57; } @Override int index() { return 2; } }
    public static class StubProv57_3 extends StubProviderBase { @Override int slot() { return 57; } @Override int index() { return 3; } }
    public static class StubProv57_4 extends StubProviderBase { @Override int slot() { return 57; } @Override int index() { return 4; } }
    public static class StubProv57_5 extends StubProviderBase { @Override int slot() { return 57; } @Override int index() { return 5; } }
    public static class StubProv57_6 extends StubProviderBase { @Override int slot() { return 57; } @Override int index() { return 6; } }
    public static class StubProv57_7 extends StubProviderBase { @Override int slot() { return 57; } @Override int index() { return 7; } }
    public static class StubA58 extends StubActivityBase {}
    public static class StubD58 extends StubActivityBase {}
    public static class StubT58 extends StubActivityBase {}
    public static class StubS58 extends StubActivityBase {}
    public static class StubK58 extends StubActivityBase {}
    public static class StubI58 extends StubActivityBase {}
    public static class StubRecv58 extends StubReceiverBase { @Override int slot() { return 58; } }
    public static class StubSvc58_0 extends StubServiceBase { @Override int slot() { return 58; } @Override int index() { return 0; } }
    public static class StubSvc58_1 extends StubServiceBase { @Override int slot() { return 58; } @Override int index() { return 1; } }
    public static class StubSvc58_2 extends StubServiceBase { @Override int slot() { return 58; } @Override int index() { return 2; } }
    public static class StubSvc58_3 extends StubServiceBase { @Override int slot() { return 58; } @Override int index() { return 3; } }
    public static class StubProv58_0 extends StubProviderBase { @Override int slot() { return 58; } @Override int index() { return 0; } }
    public static class StubProv58_1 extends StubProviderBase { @Override int slot() { return 58; } @Override int index() { return 1; } }
    public static class StubProv58_2 extends StubProviderBase { @Override int slot() { return 58; } @Override int index() { return 2; } }
    public static class StubProv58_3 extends StubProviderBase { @Override int slot() { return 58; } @Override int index() { return 3; } }
    public static class StubProv58_4 extends StubProviderBase { @Override int slot() { return 58; } @Override int index() { return 4; } }
    public static class StubProv58_5 extends StubProviderBase { @Override int slot() { return 58; } @Override int index() { return 5; } }
    public static class StubProv58_6 extends StubProviderBase { @Override int slot() { return 58; } @Override int index() { return 6; } }
    public static class StubProv58_7 extends StubProviderBase { @Override int slot() { return 58; } @Override int index() { return 7; } }
    public static class StubA59 extends StubActivityBase {}
    public static class StubD59 extends StubActivityBase {}
    public static class StubT59 extends StubActivityBase {}
    public static class StubS59 extends StubActivityBase {}
    public static class StubK59 extends StubActivityBase {}
    public static class StubI59 extends StubActivityBase {}
    public static class StubRecv59 extends StubReceiverBase { @Override int slot() { return 59; } }
    public static class StubSvc59_0 extends StubServiceBase { @Override int slot() { return 59; } @Override int index() { return 0; } }
    public static class StubSvc59_1 extends StubServiceBase { @Override int slot() { return 59; } @Override int index() { return 1; } }
    public static class StubSvc59_2 extends StubServiceBase { @Override int slot() { return 59; } @Override int index() { return 2; } }
    public static class StubSvc59_3 extends StubServiceBase { @Override int slot() { return 59; } @Override int index() { return 3; } }
    public static class StubProv59_0 extends StubProviderBase { @Override int slot() { return 59; } @Override int index() { return 0; } }
    public static class StubProv59_1 extends StubProviderBase { @Override int slot() { return 59; } @Override int index() { return 1; } }
    public static class StubProv59_2 extends StubProviderBase { @Override int slot() { return 59; } @Override int index() { return 2; } }
    public static class StubProv59_3 extends StubProviderBase { @Override int slot() { return 59; } @Override int index() { return 3; } }
    public static class StubProv59_4 extends StubProviderBase { @Override int slot() { return 59; } @Override int index() { return 4; } }
    public static class StubProv59_5 extends StubProviderBase { @Override int slot() { return 59; } @Override int index() { return 5; } }
    public static class StubProv59_6 extends StubProviderBase { @Override int slot() { return 59; } @Override int index() { return 6; } }
    public static class StubProv59_7 extends StubProviderBase { @Override int slot() { return 59; } @Override int index() { return 7; } }
    public static class StubA60 extends StubActivityBase {}
    public static class StubD60 extends StubActivityBase {}
    public static class StubT60 extends StubActivityBase {}
    public static class StubS60 extends StubActivityBase {}
    public static class StubK60 extends StubActivityBase {}
    public static class StubI60 extends StubActivityBase {}
    public static class StubRecv60 extends StubReceiverBase { @Override int slot() { return 60; } }
    public static class StubSvc60_0 extends StubServiceBase { @Override int slot() { return 60; } @Override int index() { return 0; } }
    public static class StubSvc60_1 extends StubServiceBase { @Override int slot() { return 60; } @Override int index() { return 1; } }
    public static class StubSvc60_2 extends StubServiceBase { @Override int slot() { return 60; } @Override int index() { return 2; } }
    public static class StubSvc60_3 extends StubServiceBase { @Override int slot() { return 60; } @Override int index() { return 3; } }
    public static class StubProv60_0 extends StubProviderBase { @Override int slot() { return 60; } @Override int index() { return 0; } }
    public static class StubProv60_1 extends StubProviderBase { @Override int slot() { return 60; } @Override int index() { return 1; } }
    public static class StubProv60_2 extends StubProviderBase { @Override int slot() { return 60; } @Override int index() { return 2; } }
    public static class StubProv60_3 extends StubProviderBase { @Override int slot() { return 60; } @Override int index() { return 3; } }
    public static class StubProv60_4 extends StubProviderBase { @Override int slot() { return 60; } @Override int index() { return 4; } }
    public static class StubProv60_5 extends StubProviderBase { @Override int slot() { return 60; } @Override int index() { return 5; } }
    public static class StubProv60_6 extends StubProviderBase { @Override int slot() { return 60; } @Override int index() { return 6; } }
    public static class StubProv60_7 extends StubProviderBase { @Override int slot() { return 60; } @Override int index() { return 7; } }
    public static class StubA61 extends StubActivityBase {}
    public static class StubD61 extends StubActivityBase {}
    public static class StubT61 extends StubActivityBase {}
    public static class StubS61 extends StubActivityBase {}
    public static class StubK61 extends StubActivityBase {}
    public static class StubI61 extends StubActivityBase {}
    public static class StubRecv61 extends StubReceiverBase { @Override int slot() { return 61; } }
    public static class StubSvc61_0 extends StubServiceBase { @Override int slot() { return 61; } @Override int index() { return 0; } }
    public static class StubSvc61_1 extends StubServiceBase { @Override int slot() { return 61; } @Override int index() { return 1; } }
    public static class StubSvc61_2 extends StubServiceBase { @Override int slot() { return 61; } @Override int index() { return 2; } }
    public static class StubSvc61_3 extends StubServiceBase { @Override int slot() { return 61; } @Override int index() { return 3; } }
    public static class StubProv61_0 extends StubProviderBase { @Override int slot() { return 61; } @Override int index() { return 0; } }
    public static class StubProv61_1 extends StubProviderBase { @Override int slot() { return 61; } @Override int index() { return 1; } }
    public static class StubProv61_2 extends StubProviderBase { @Override int slot() { return 61; } @Override int index() { return 2; } }
    public static class StubProv61_3 extends StubProviderBase { @Override int slot() { return 61; } @Override int index() { return 3; } }
    public static class StubProv61_4 extends StubProviderBase { @Override int slot() { return 61; } @Override int index() { return 4; } }
    public static class StubProv61_5 extends StubProviderBase { @Override int slot() { return 61; } @Override int index() { return 5; } }
    public static class StubProv61_6 extends StubProviderBase { @Override int slot() { return 61; } @Override int index() { return 6; } }
    public static class StubProv61_7 extends StubProviderBase { @Override int slot() { return 61; } @Override int index() { return 7; } }
    public static class StubA62 extends StubActivityBase {}
    public static class StubD62 extends StubActivityBase {}
    public static class StubT62 extends StubActivityBase {}
    public static class StubS62 extends StubActivityBase {}
    public static class StubK62 extends StubActivityBase {}
    public static class StubI62 extends StubActivityBase {}
    public static class StubRecv62 extends StubReceiverBase { @Override int slot() { return 62; } }
    public static class StubSvc62_0 extends StubServiceBase { @Override int slot() { return 62; } @Override int index() { return 0; } }
    public static class StubSvc62_1 extends StubServiceBase { @Override int slot() { return 62; } @Override int index() { return 1; } }
    public static class StubSvc62_2 extends StubServiceBase { @Override int slot() { return 62; } @Override int index() { return 2; } }
    public static class StubSvc62_3 extends StubServiceBase { @Override int slot() { return 62; } @Override int index() { return 3; } }
    public static class StubProv62_0 extends StubProviderBase { @Override int slot() { return 62; } @Override int index() { return 0; } }
    public static class StubProv62_1 extends StubProviderBase { @Override int slot() { return 62; } @Override int index() { return 1; } }
    public static class StubProv62_2 extends StubProviderBase { @Override int slot() { return 62; } @Override int index() { return 2; } }
    public static class StubProv62_3 extends StubProviderBase { @Override int slot() { return 62; } @Override int index() { return 3; } }
    public static class StubProv62_4 extends StubProviderBase { @Override int slot() { return 62; } @Override int index() { return 4; } }
    public static class StubProv62_5 extends StubProviderBase { @Override int slot() { return 62; } @Override int index() { return 5; } }
    public static class StubProv62_6 extends StubProviderBase { @Override int slot() { return 62; } @Override int index() { return 6; } }
    public static class StubProv62_7 extends StubProviderBase { @Override int slot() { return 62; } @Override int index() { return 7; } }
    public static class StubA63 extends StubActivityBase {}
    public static class StubD63 extends StubActivityBase {}
    public static class StubT63 extends StubActivityBase {}
    public static class StubS63 extends StubActivityBase {}
    public static class StubK63 extends StubActivityBase {}
    public static class StubI63 extends StubActivityBase {}
    public static class StubRecv63 extends StubReceiverBase { @Override int slot() { return 63; } }
    public static class StubSvc63_0 extends StubServiceBase { @Override int slot() { return 63; } @Override int index() { return 0; } }
    public static class StubSvc63_1 extends StubServiceBase { @Override int slot() { return 63; } @Override int index() { return 1; } }
    public static class StubSvc63_2 extends StubServiceBase { @Override int slot() { return 63; } @Override int index() { return 2; } }
    public static class StubSvc63_3 extends StubServiceBase { @Override int slot() { return 63; } @Override int index() { return 3; } }
    public static class StubProv63_0 extends StubProviderBase { @Override int slot() { return 63; } @Override int index() { return 0; } }
    public static class StubProv63_1 extends StubProviderBase { @Override int slot() { return 63; } @Override int index() { return 1; } }
    public static class StubProv63_2 extends StubProviderBase { @Override int slot() { return 63; } @Override int index() { return 2; } }
    public static class StubProv63_3 extends StubProviderBase { @Override int slot() { return 63; } @Override int index() { return 3; } }
    public static class StubProv63_4 extends StubProviderBase { @Override int slot() { return 63; } @Override int index() { return 4; } }
    public static class StubProv63_5 extends StubProviderBase { @Override int slot() { return 63; } @Override int index() { return 5; } }
    public static class StubProv63_6 extends StubProviderBase { @Override int slot() { return 63; } @Override int index() { return 6; } }
    public static class StubProv63_7 extends StubProviderBase { @Override int slot() { return 63; } @Override int index() { return 7; } }
    public static class StubA64 extends StubActivityBase {}
    public static class StubD64 extends StubActivityBase {}
    public static class StubT64 extends StubActivityBase {}
    public static class StubS64 extends StubActivityBase {}
    public static class StubK64 extends StubActivityBase {}
    public static class StubI64 extends StubActivityBase {}
    public static class StubRecv64 extends StubReceiverBase { @Override int slot() { return 64; } }
    public static class StubSvc64_0 extends StubServiceBase { @Override int slot() { return 64; } @Override int index() { return 0; } }
    public static class StubSvc64_1 extends StubServiceBase { @Override int slot() { return 64; } @Override int index() { return 1; } }
    public static class StubSvc64_2 extends StubServiceBase { @Override int slot() { return 64; } @Override int index() { return 2; } }
    public static class StubSvc64_3 extends StubServiceBase { @Override int slot() { return 64; } @Override int index() { return 3; } }
    public static class StubProv64_0 extends StubProviderBase { @Override int slot() { return 64; } @Override int index() { return 0; } }
    public static class StubProv64_1 extends StubProviderBase { @Override int slot() { return 64; } @Override int index() { return 1; } }
    public static class StubProv64_2 extends StubProviderBase { @Override int slot() { return 64; } @Override int index() { return 2; } }
    public static class StubProv64_3 extends StubProviderBase { @Override int slot() { return 64; } @Override int index() { return 3; } }
    public static class StubProv64_4 extends StubProviderBase { @Override int slot() { return 64; } @Override int index() { return 4; } }
    public static class StubProv64_5 extends StubProviderBase { @Override int slot() { return 64; } @Override int index() { return 5; } }
    public static class StubProv64_6 extends StubProviderBase { @Override int slot() { return 64; } @Override int index() { return 6; } }
    public static class StubProv64_7 extends StubProviderBase { @Override int slot() { return 64; } @Override int index() { return 7; } }
    public static class StubA65 extends StubActivityBase {}
    public static class StubD65 extends StubActivityBase {}
    public static class StubT65 extends StubActivityBase {}
    public static class StubS65 extends StubActivityBase {}
    public static class StubK65 extends StubActivityBase {}
    public static class StubI65 extends StubActivityBase {}
    public static class StubRecv65 extends StubReceiverBase { @Override int slot() { return 65; } }
    public static class StubSvc65_0 extends StubServiceBase { @Override int slot() { return 65; } @Override int index() { return 0; } }
    public static class StubSvc65_1 extends StubServiceBase { @Override int slot() { return 65; } @Override int index() { return 1; } }
    public static class StubSvc65_2 extends StubServiceBase { @Override int slot() { return 65; } @Override int index() { return 2; } }
    public static class StubSvc65_3 extends StubServiceBase { @Override int slot() { return 65; } @Override int index() { return 3; } }
    public static class StubProv65_0 extends StubProviderBase { @Override int slot() { return 65; } @Override int index() { return 0; } }
    public static class StubProv65_1 extends StubProviderBase { @Override int slot() { return 65; } @Override int index() { return 1; } }
    public static class StubProv65_2 extends StubProviderBase { @Override int slot() { return 65; } @Override int index() { return 2; } }
    public static class StubProv65_3 extends StubProviderBase { @Override int slot() { return 65; } @Override int index() { return 3; } }
    public static class StubProv65_4 extends StubProviderBase { @Override int slot() { return 65; } @Override int index() { return 4; } }
    public static class StubProv65_5 extends StubProviderBase { @Override int slot() { return 65; } @Override int index() { return 5; } }
    public static class StubProv65_6 extends StubProviderBase { @Override int slot() { return 65; } @Override int index() { return 6; } }
    public static class StubProv65_7 extends StubProviderBase { @Override int slot() { return 65; } @Override int index() { return 7; } }
    public static class StubA66 extends StubActivityBase {}
    public static class StubD66 extends StubActivityBase {}
    public static class StubT66 extends StubActivityBase {}
    public static class StubS66 extends StubActivityBase {}
    public static class StubK66 extends StubActivityBase {}
    public static class StubI66 extends StubActivityBase {}
    public static class StubRecv66 extends StubReceiverBase { @Override int slot() { return 66; } }
    public static class StubSvc66_0 extends StubServiceBase { @Override int slot() { return 66; } @Override int index() { return 0; } }
    public static class StubSvc66_1 extends StubServiceBase { @Override int slot() { return 66; } @Override int index() { return 1; } }
    public static class StubSvc66_2 extends StubServiceBase { @Override int slot() { return 66; } @Override int index() { return 2; } }
    public static class StubSvc66_3 extends StubServiceBase { @Override int slot() { return 66; } @Override int index() { return 3; } }
    public static class StubProv66_0 extends StubProviderBase { @Override int slot() { return 66; } @Override int index() { return 0; } }
    public static class StubProv66_1 extends StubProviderBase { @Override int slot() { return 66; } @Override int index() { return 1; } }
    public static class StubProv66_2 extends StubProviderBase { @Override int slot() { return 66; } @Override int index() { return 2; } }
    public static class StubProv66_3 extends StubProviderBase { @Override int slot() { return 66; } @Override int index() { return 3; } }
    public static class StubProv66_4 extends StubProviderBase { @Override int slot() { return 66; } @Override int index() { return 4; } }
    public static class StubProv66_5 extends StubProviderBase { @Override int slot() { return 66; } @Override int index() { return 5; } }
    public static class StubProv66_6 extends StubProviderBase { @Override int slot() { return 66; } @Override int index() { return 6; } }
    public static class StubProv66_7 extends StubProviderBase { @Override int slot() { return 66; } @Override int index() { return 7; } }
    public static class StubA67 extends StubActivityBase {}
    public static class StubD67 extends StubActivityBase {}
    public static class StubT67 extends StubActivityBase {}
    public static class StubS67 extends StubActivityBase {}
    public static class StubK67 extends StubActivityBase {}
    public static class StubI67 extends StubActivityBase {}
    public static class StubRecv67 extends StubReceiverBase { @Override int slot() { return 67; } }
    public static class StubSvc67_0 extends StubServiceBase { @Override int slot() { return 67; } @Override int index() { return 0; } }
    public static class StubSvc67_1 extends StubServiceBase { @Override int slot() { return 67; } @Override int index() { return 1; } }
    public static class StubSvc67_2 extends StubServiceBase { @Override int slot() { return 67; } @Override int index() { return 2; } }
    public static class StubSvc67_3 extends StubServiceBase { @Override int slot() { return 67; } @Override int index() { return 3; } }
    public static class StubProv67_0 extends StubProviderBase { @Override int slot() { return 67; } @Override int index() { return 0; } }
    public static class StubProv67_1 extends StubProviderBase { @Override int slot() { return 67; } @Override int index() { return 1; } }
    public static class StubProv67_2 extends StubProviderBase { @Override int slot() { return 67; } @Override int index() { return 2; } }
    public static class StubProv67_3 extends StubProviderBase { @Override int slot() { return 67; } @Override int index() { return 3; } }
    public static class StubProv67_4 extends StubProviderBase { @Override int slot() { return 67; } @Override int index() { return 4; } }
    public static class StubProv67_5 extends StubProviderBase { @Override int slot() { return 67; } @Override int index() { return 5; } }
    public static class StubProv67_6 extends StubProviderBase { @Override int slot() { return 67; } @Override int index() { return 6; } }
    public static class StubProv67_7 extends StubProviderBase { @Override int slot() { return 67; } @Override int index() { return 7; } }
    public static class StubA68 extends StubActivityBase {}
    public static class StubD68 extends StubActivityBase {}
    public static class StubT68 extends StubActivityBase {}
    public static class StubS68 extends StubActivityBase {}
    public static class StubK68 extends StubActivityBase {}
    public static class StubI68 extends StubActivityBase {}
    public static class StubRecv68 extends StubReceiverBase { @Override int slot() { return 68; } }
    public static class StubSvc68_0 extends StubServiceBase { @Override int slot() { return 68; } @Override int index() { return 0; } }
    public static class StubSvc68_1 extends StubServiceBase { @Override int slot() { return 68; } @Override int index() { return 1; } }
    public static class StubSvc68_2 extends StubServiceBase { @Override int slot() { return 68; } @Override int index() { return 2; } }
    public static class StubSvc68_3 extends StubServiceBase { @Override int slot() { return 68; } @Override int index() { return 3; } }
    public static class StubProv68_0 extends StubProviderBase { @Override int slot() { return 68; } @Override int index() { return 0; } }
    public static class StubProv68_1 extends StubProviderBase { @Override int slot() { return 68; } @Override int index() { return 1; } }
    public static class StubProv68_2 extends StubProviderBase { @Override int slot() { return 68; } @Override int index() { return 2; } }
    public static class StubProv68_3 extends StubProviderBase { @Override int slot() { return 68; } @Override int index() { return 3; } }
    public static class StubProv68_4 extends StubProviderBase { @Override int slot() { return 68; } @Override int index() { return 4; } }
    public static class StubProv68_5 extends StubProviderBase { @Override int slot() { return 68; } @Override int index() { return 5; } }
    public static class StubProv68_6 extends StubProviderBase { @Override int slot() { return 68; } @Override int index() { return 6; } }
    public static class StubProv68_7 extends StubProviderBase { @Override int slot() { return 68; } @Override int index() { return 7; } }
    public static class StubA69 extends StubActivityBase {}
    public static class StubD69 extends StubActivityBase {}
    public static class StubT69 extends StubActivityBase {}
    public static class StubS69 extends StubActivityBase {}
    public static class StubK69 extends StubActivityBase {}
    public static class StubI69 extends StubActivityBase {}
    public static class StubRecv69 extends StubReceiverBase { @Override int slot() { return 69; } }
    public static class StubSvc69_0 extends StubServiceBase { @Override int slot() { return 69; } @Override int index() { return 0; } }
    public static class StubSvc69_1 extends StubServiceBase { @Override int slot() { return 69; } @Override int index() { return 1; } }
    public static class StubSvc69_2 extends StubServiceBase { @Override int slot() { return 69; } @Override int index() { return 2; } }
    public static class StubSvc69_3 extends StubServiceBase { @Override int slot() { return 69; } @Override int index() { return 3; } }
    public static class StubProv69_0 extends StubProviderBase { @Override int slot() { return 69; } @Override int index() { return 0; } }
    public static class StubProv69_1 extends StubProviderBase { @Override int slot() { return 69; } @Override int index() { return 1; } }
    public static class StubProv69_2 extends StubProviderBase { @Override int slot() { return 69; } @Override int index() { return 2; } }
    public static class StubProv69_3 extends StubProviderBase { @Override int slot() { return 69; } @Override int index() { return 3; } }
    public static class StubProv69_4 extends StubProviderBase { @Override int slot() { return 69; } @Override int index() { return 4; } }
    public static class StubProv69_5 extends StubProviderBase { @Override int slot() { return 69; } @Override int index() { return 5; } }
    public static class StubProv69_6 extends StubProviderBase { @Override int slot() { return 69; } @Override int index() { return 6; } }
    public static class StubProv69_7 extends StubProviderBase { @Override int slot() { return 69; } @Override int index() { return 7; } }
    public static class StubA70 extends StubActivityBase {}
    public static class StubD70 extends StubActivityBase {}
    public static class StubT70 extends StubActivityBase {}
    public static class StubS70 extends StubActivityBase {}
    public static class StubK70 extends StubActivityBase {}
    public static class StubI70 extends StubActivityBase {}
    public static class StubRecv70 extends StubReceiverBase { @Override int slot() { return 70; } }
    public static class StubSvc70_0 extends StubServiceBase { @Override int slot() { return 70; } @Override int index() { return 0; } }
    public static class StubSvc70_1 extends StubServiceBase { @Override int slot() { return 70; } @Override int index() { return 1; } }
    public static class StubSvc70_2 extends StubServiceBase { @Override int slot() { return 70; } @Override int index() { return 2; } }
    public static class StubSvc70_3 extends StubServiceBase { @Override int slot() { return 70; } @Override int index() { return 3; } }
    public static class StubProv70_0 extends StubProviderBase { @Override int slot() { return 70; } @Override int index() { return 0; } }
    public static class StubProv70_1 extends StubProviderBase { @Override int slot() { return 70; } @Override int index() { return 1; } }
    public static class StubProv70_2 extends StubProviderBase { @Override int slot() { return 70; } @Override int index() { return 2; } }
    public static class StubProv70_3 extends StubProviderBase { @Override int slot() { return 70; } @Override int index() { return 3; } }
    public static class StubProv70_4 extends StubProviderBase { @Override int slot() { return 70; } @Override int index() { return 4; } }
    public static class StubProv70_5 extends StubProviderBase { @Override int slot() { return 70; } @Override int index() { return 5; } }
    public static class StubProv70_6 extends StubProviderBase { @Override int slot() { return 70; } @Override int index() { return 6; } }
    public static class StubProv70_7 extends StubProviderBase { @Override int slot() { return 70; } @Override int index() { return 7; } }
    public static class StubA71 extends StubActivityBase {}
    public static class StubD71 extends StubActivityBase {}
    public static class StubT71 extends StubActivityBase {}
    public static class StubS71 extends StubActivityBase {}
    public static class StubK71 extends StubActivityBase {}
    public static class StubI71 extends StubActivityBase {}
    public static class StubRecv71 extends StubReceiverBase { @Override int slot() { return 71; } }
    public static class StubSvc71_0 extends StubServiceBase { @Override int slot() { return 71; } @Override int index() { return 0; } }
    public static class StubSvc71_1 extends StubServiceBase { @Override int slot() { return 71; } @Override int index() { return 1; } }
    public static class StubSvc71_2 extends StubServiceBase { @Override int slot() { return 71; } @Override int index() { return 2; } }
    public static class StubSvc71_3 extends StubServiceBase { @Override int slot() { return 71; } @Override int index() { return 3; } }
    public static class StubProv71_0 extends StubProviderBase { @Override int slot() { return 71; } @Override int index() { return 0; } }
    public static class StubProv71_1 extends StubProviderBase { @Override int slot() { return 71; } @Override int index() { return 1; } }
    public static class StubProv71_2 extends StubProviderBase { @Override int slot() { return 71; } @Override int index() { return 2; } }
    public static class StubProv71_3 extends StubProviderBase { @Override int slot() { return 71; } @Override int index() { return 3; } }
    public static class StubProv71_4 extends StubProviderBase { @Override int slot() { return 71; } @Override int index() { return 4; } }
    public static class StubProv71_5 extends StubProviderBase { @Override int slot() { return 71; } @Override int index() { return 5; } }
    public static class StubProv71_6 extends StubProviderBase { @Override int slot() { return 71; } @Override int index() { return 6; } }
    public static class StubProv71_7 extends StubProviderBase { @Override int slot() { return 71; } @Override int index() { return 7; } }
    public static class StubA72 extends StubActivityBase {}
    public static class StubD72 extends StubActivityBase {}
    public static class StubT72 extends StubActivityBase {}
    public static class StubS72 extends StubActivityBase {}
    public static class StubK72 extends StubActivityBase {}
    public static class StubI72 extends StubActivityBase {}
    public static class StubRecv72 extends StubReceiverBase { @Override int slot() { return 72; } }
    public static class StubSvc72_0 extends StubServiceBase { @Override int slot() { return 72; } @Override int index() { return 0; } }
    public static class StubSvc72_1 extends StubServiceBase { @Override int slot() { return 72; } @Override int index() { return 1; } }
    public static class StubSvc72_2 extends StubServiceBase { @Override int slot() { return 72; } @Override int index() { return 2; } }
    public static class StubSvc72_3 extends StubServiceBase { @Override int slot() { return 72; } @Override int index() { return 3; } }
    public static class StubProv72_0 extends StubProviderBase { @Override int slot() { return 72; } @Override int index() { return 0; } }
    public static class StubProv72_1 extends StubProviderBase { @Override int slot() { return 72; } @Override int index() { return 1; } }
    public static class StubProv72_2 extends StubProviderBase { @Override int slot() { return 72; } @Override int index() { return 2; } }
    public static class StubProv72_3 extends StubProviderBase { @Override int slot() { return 72; } @Override int index() { return 3; } }
    public static class StubProv72_4 extends StubProviderBase { @Override int slot() { return 72; } @Override int index() { return 4; } }
    public static class StubProv72_5 extends StubProviderBase { @Override int slot() { return 72; } @Override int index() { return 5; } }
    public static class StubProv72_6 extends StubProviderBase { @Override int slot() { return 72; } @Override int index() { return 6; } }
    public static class StubProv72_7 extends StubProviderBase { @Override int slot() { return 72; } @Override int index() { return 7; } }
    public static class StubA73 extends StubActivityBase {}
    public static class StubD73 extends StubActivityBase {}
    public static class StubT73 extends StubActivityBase {}
    public static class StubS73 extends StubActivityBase {}
    public static class StubK73 extends StubActivityBase {}
    public static class StubI73 extends StubActivityBase {}
    public static class StubRecv73 extends StubReceiverBase { @Override int slot() { return 73; } }
    public static class StubSvc73_0 extends StubServiceBase { @Override int slot() { return 73; } @Override int index() { return 0; } }
    public static class StubSvc73_1 extends StubServiceBase { @Override int slot() { return 73; } @Override int index() { return 1; } }
    public static class StubSvc73_2 extends StubServiceBase { @Override int slot() { return 73; } @Override int index() { return 2; } }
    public static class StubSvc73_3 extends StubServiceBase { @Override int slot() { return 73; } @Override int index() { return 3; } }
    public static class StubProv73_0 extends StubProviderBase { @Override int slot() { return 73; } @Override int index() { return 0; } }
    public static class StubProv73_1 extends StubProviderBase { @Override int slot() { return 73; } @Override int index() { return 1; } }
    public static class StubProv73_2 extends StubProviderBase { @Override int slot() { return 73; } @Override int index() { return 2; } }
    public static class StubProv73_3 extends StubProviderBase { @Override int slot() { return 73; } @Override int index() { return 3; } }
    public static class StubProv73_4 extends StubProviderBase { @Override int slot() { return 73; } @Override int index() { return 4; } }
    public static class StubProv73_5 extends StubProviderBase { @Override int slot() { return 73; } @Override int index() { return 5; } }
    public static class StubProv73_6 extends StubProviderBase { @Override int slot() { return 73; } @Override int index() { return 6; } }
    public static class StubProv73_7 extends StubProviderBase { @Override int slot() { return 73; } @Override int index() { return 7; } }
    public static class StubA74 extends StubActivityBase {}
    public static class StubD74 extends StubActivityBase {}
    public static class StubT74 extends StubActivityBase {}
    public static class StubS74 extends StubActivityBase {}
    public static class StubK74 extends StubActivityBase {}
    public static class StubI74 extends StubActivityBase {}
    public static class StubRecv74 extends StubReceiverBase { @Override int slot() { return 74; } }
    public static class StubSvc74_0 extends StubServiceBase { @Override int slot() { return 74; } @Override int index() { return 0; } }
    public static class StubSvc74_1 extends StubServiceBase { @Override int slot() { return 74; } @Override int index() { return 1; } }
    public static class StubSvc74_2 extends StubServiceBase { @Override int slot() { return 74; } @Override int index() { return 2; } }
    public static class StubSvc74_3 extends StubServiceBase { @Override int slot() { return 74; } @Override int index() { return 3; } }
    public static class StubProv74_0 extends StubProviderBase { @Override int slot() { return 74; } @Override int index() { return 0; } }
    public static class StubProv74_1 extends StubProviderBase { @Override int slot() { return 74; } @Override int index() { return 1; } }
    public static class StubProv74_2 extends StubProviderBase { @Override int slot() { return 74; } @Override int index() { return 2; } }
    public static class StubProv74_3 extends StubProviderBase { @Override int slot() { return 74; } @Override int index() { return 3; } }
    public static class StubProv74_4 extends StubProviderBase { @Override int slot() { return 74; } @Override int index() { return 4; } }
    public static class StubProv74_5 extends StubProviderBase { @Override int slot() { return 74; } @Override int index() { return 5; } }
    public static class StubProv74_6 extends StubProviderBase { @Override int slot() { return 74; } @Override int index() { return 6; } }
    public static class StubProv74_7 extends StubProviderBase { @Override int slot() { return 74; } @Override int index() { return 7; } }
    public static class StubA75 extends StubActivityBase {}
    public static class StubD75 extends StubActivityBase {}
    public static class StubT75 extends StubActivityBase {}
    public static class StubS75 extends StubActivityBase {}
    public static class StubK75 extends StubActivityBase {}
    public static class StubI75 extends StubActivityBase {}
    public static class StubRecv75 extends StubReceiverBase { @Override int slot() { return 75; } }
    public static class StubSvc75_0 extends StubServiceBase { @Override int slot() { return 75; } @Override int index() { return 0; } }
    public static class StubSvc75_1 extends StubServiceBase { @Override int slot() { return 75; } @Override int index() { return 1; } }
    public static class StubSvc75_2 extends StubServiceBase { @Override int slot() { return 75; } @Override int index() { return 2; } }
    public static class StubSvc75_3 extends StubServiceBase { @Override int slot() { return 75; } @Override int index() { return 3; } }
    public static class StubProv75_0 extends StubProviderBase { @Override int slot() { return 75; } @Override int index() { return 0; } }
    public static class StubProv75_1 extends StubProviderBase { @Override int slot() { return 75; } @Override int index() { return 1; } }
    public static class StubProv75_2 extends StubProviderBase { @Override int slot() { return 75; } @Override int index() { return 2; } }
    public static class StubProv75_3 extends StubProviderBase { @Override int slot() { return 75; } @Override int index() { return 3; } }
    public static class StubProv75_4 extends StubProviderBase { @Override int slot() { return 75; } @Override int index() { return 4; } }
    public static class StubProv75_5 extends StubProviderBase { @Override int slot() { return 75; } @Override int index() { return 5; } }
    public static class StubProv75_6 extends StubProviderBase { @Override int slot() { return 75; } @Override int index() { return 6; } }
    public static class StubProv75_7 extends StubProviderBase { @Override int slot() { return 75; } @Override int index() { return 7; } }
    public static class StubA76 extends StubActivityBase {}
    public static class StubD76 extends StubActivityBase {}
    public static class StubT76 extends StubActivityBase {}
    public static class StubS76 extends StubActivityBase {}
    public static class StubK76 extends StubActivityBase {}
    public static class StubI76 extends StubActivityBase {}
    public static class StubRecv76 extends StubReceiverBase { @Override int slot() { return 76; } }
    public static class StubSvc76_0 extends StubServiceBase { @Override int slot() { return 76; } @Override int index() { return 0; } }
    public static class StubSvc76_1 extends StubServiceBase { @Override int slot() { return 76; } @Override int index() { return 1; } }
    public static class StubSvc76_2 extends StubServiceBase { @Override int slot() { return 76; } @Override int index() { return 2; } }
    public static class StubSvc76_3 extends StubServiceBase { @Override int slot() { return 76; } @Override int index() { return 3; } }
    public static class StubProv76_0 extends StubProviderBase { @Override int slot() { return 76; } @Override int index() { return 0; } }
    public static class StubProv76_1 extends StubProviderBase { @Override int slot() { return 76; } @Override int index() { return 1; } }
    public static class StubProv76_2 extends StubProviderBase { @Override int slot() { return 76; } @Override int index() { return 2; } }
    public static class StubProv76_3 extends StubProviderBase { @Override int slot() { return 76; } @Override int index() { return 3; } }
    public static class StubProv76_4 extends StubProviderBase { @Override int slot() { return 76; } @Override int index() { return 4; } }
    public static class StubProv76_5 extends StubProviderBase { @Override int slot() { return 76; } @Override int index() { return 5; } }
    public static class StubProv76_6 extends StubProviderBase { @Override int slot() { return 76; } @Override int index() { return 6; } }
    public static class StubProv76_7 extends StubProviderBase { @Override int slot() { return 76; } @Override int index() { return 7; } }
    public static class StubA77 extends StubActivityBase {}
    public static class StubD77 extends StubActivityBase {}
    public static class StubT77 extends StubActivityBase {}
    public static class StubS77 extends StubActivityBase {}
    public static class StubK77 extends StubActivityBase {}
    public static class StubI77 extends StubActivityBase {}
    public static class StubRecv77 extends StubReceiverBase { @Override int slot() { return 77; } }
    public static class StubSvc77_0 extends StubServiceBase { @Override int slot() { return 77; } @Override int index() { return 0; } }
    public static class StubSvc77_1 extends StubServiceBase { @Override int slot() { return 77; } @Override int index() { return 1; } }
    public static class StubSvc77_2 extends StubServiceBase { @Override int slot() { return 77; } @Override int index() { return 2; } }
    public static class StubSvc77_3 extends StubServiceBase { @Override int slot() { return 77; } @Override int index() { return 3; } }
    public static class StubProv77_0 extends StubProviderBase { @Override int slot() { return 77; } @Override int index() { return 0; } }
    public static class StubProv77_1 extends StubProviderBase { @Override int slot() { return 77; } @Override int index() { return 1; } }
    public static class StubProv77_2 extends StubProviderBase { @Override int slot() { return 77; } @Override int index() { return 2; } }
    public static class StubProv77_3 extends StubProviderBase { @Override int slot() { return 77; } @Override int index() { return 3; } }
    public static class StubProv77_4 extends StubProviderBase { @Override int slot() { return 77; } @Override int index() { return 4; } }
    public static class StubProv77_5 extends StubProviderBase { @Override int slot() { return 77; } @Override int index() { return 5; } }
    public static class StubProv77_6 extends StubProviderBase { @Override int slot() { return 77; } @Override int index() { return 6; } }
    public static class StubProv77_7 extends StubProviderBase { @Override int slot() { return 77; } @Override int index() { return 7; } }
    public static class StubA78 extends StubActivityBase {}
    public static class StubD78 extends StubActivityBase {}
    public static class StubT78 extends StubActivityBase {}
    public static class StubS78 extends StubActivityBase {}
    public static class StubK78 extends StubActivityBase {}
    public static class StubI78 extends StubActivityBase {}
    public static class StubRecv78 extends StubReceiverBase { @Override int slot() { return 78; } }
    public static class StubSvc78_0 extends StubServiceBase { @Override int slot() { return 78; } @Override int index() { return 0; } }
    public static class StubSvc78_1 extends StubServiceBase { @Override int slot() { return 78; } @Override int index() { return 1; } }
    public static class StubSvc78_2 extends StubServiceBase { @Override int slot() { return 78; } @Override int index() { return 2; } }
    public static class StubSvc78_3 extends StubServiceBase { @Override int slot() { return 78; } @Override int index() { return 3; } }
    public static class StubProv78_0 extends StubProviderBase { @Override int slot() { return 78; } @Override int index() { return 0; } }
    public static class StubProv78_1 extends StubProviderBase { @Override int slot() { return 78; } @Override int index() { return 1; } }
    public static class StubProv78_2 extends StubProviderBase { @Override int slot() { return 78; } @Override int index() { return 2; } }
    public static class StubProv78_3 extends StubProviderBase { @Override int slot() { return 78; } @Override int index() { return 3; } }
    public static class StubProv78_4 extends StubProviderBase { @Override int slot() { return 78; } @Override int index() { return 4; } }
    public static class StubProv78_5 extends StubProviderBase { @Override int slot() { return 78; } @Override int index() { return 5; } }
    public static class StubProv78_6 extends StubProviderBase { @Override int slot() { return 78; } @Override int index() { return 6; } }
    public static class StubProv78_7 extends StubProviderBase { @Override int slot() { return 78; } @Override int index() { return 7; } }
    public static class StubA79 extends StubActivityBase {}
    public static class StubD79 extends StubActivityBase {}
    public static class StubT79 extends StubActivityBase {}
    public static class StubS79 extends StubActivityBase {}
    public static class StubK79 extends StubActivityBase {}
    public static class StubI79 extends StubActivityBase {}
    public static class StubRecv79 extends StubReceiverBase { @Override int slot() { return 79; } }
    public static class StubSvc79_0 extends StubServiceBase { @Override int slot() { return 79; } @Override int index() { return 0; } }
    public static class StubSvc79_1 extends StubServiceBase { @Override int slot() { return 79; } @Override int index() { return 1; } }
    public static class StubSvc79_2 extends StubServiceBase { @Override int slot() { return 79; } @Override int index() { return 2; } }
    public static class StubSvc79_3 extends StubServiceBase { @Override int slot() { return 79; } @Override int index() { return 3; } }
    public static class StubProv79_0 extends StubProviderBase { @Override int slot() { return 79; } @Override int index() { return 0; } }
    public static class StubProv79_1 extends StubProviderBase { @Override int slot() { return 79; } @Override int index() { return 1; } }
    public static class StubProv79_2 extends StubProviderBase { @Override int slot() { return 79; } @Override int index() { return 2; } }
    public static class StubProv79_3 extends StubProviderBase { @Override int slot() { return 79; } @Override int index() { return 3; } }
    public static class StubProv79_4 extends StubProviderBase { @Override int slot() { return 79; } @Override int index() { return 4; } }
    public static class StubProv79_5 extends StubProviderBase { @Override int slot() { return 79; } @Override int index() { return 5; } }
    public static class StubProv79_6 extends StubProviderBase { @Override int slot() { return 79; } @Override int index() { return 6; } }
    public static class StubProv79_7 extends StubProviderBase { @Override int slot() { return 79; } @Override int index() { return 7; } }
    public static class StubA80 extends StubActivityBase {}
    public static class StubD80 extends StubActivityBase {}
    public static class StubT80 extends StubActivityBase {}
    public static class StubS80 extends StubActivityBase {}
    public static class StubK80 extends StubActivityBase {}
    public static class StubI80 extends StubActivityBase {}
    public static class StubRecv80 extends StubReceiverBase { @Override int slot() { return 80; } }
    public static class StubSvc80_0 extends StubServiceBase { @Override int slot() { return 80; } @Override int index() { return 0; } }
    public static class StubSvc80_1 extends StubServiceBase { @Override int slot() { return 80; } @Override int index() { return 1; } }
    public static class StubSvc80_2 extends StubServiceBase { @Override int slot() { return 80; } @Override int index() { return 2; } }
    public static class StubSvc80_3 extends StubServiceBase { @Override int slot() { return 80; } @Override int index() { return 3; } }
    public static class StubProv80_0 extends StubProviderBase { @Override int slot() { return 80; } @Override int index() { return 0; } }
    public static class StubProv80_1 extends StubProviderBase { @Override int slot() { return 80; } @Override int index() { return 1; } }
    public static class StubProv80_2 extends StubProviderBase { @Override int slot() { return 80; } @Override int index() { return 2; } }
    public static class StubProv80_3 extends StubProviderBase { @Override int slot() { return 80; } @Override int index() { return 3; } }
    public static class StubProv80_4 extends StubProviderBase { @Override int slot() { return 80; } @Override int index() { return 4; } }
    public static class StubProv80_5 extends StubProviderBase { @Override int slot() { return 80; } @Override int index() { return 5; } }
    public static class StubProv80_6 extends StubProviderBase { @Override int slot() { return 80; } @Override int index() { return 6; } }
    public static class StubProv80_7 extends StubProviderBase { @Override int slot() { return 80; } @Override int index() { return 7; } }
    public static class StubA81 extends StubActivityBase {}
    public static class StubD81 extends StubActivityBase {}
    public static class StubT81 extends StubActivityBase {}
    public static class StubS81 extends StubActivityBase {}
    public static class StubK81 extends StubActivityBase {}
    public static class StubI81 extends StubActivityBase {}
    public static class StubRecv81 extends StubReceiverBase { @Override int slot() { return 81; } }
    public static class StubSvc81_0 extends StubServiceBase { @Override int slot() { return 81; } @Override int index() { return 0; } }
    public static class StubSvc81_1 extends StubServiceBase { @Override int slot() { return 81; } @Override int index() { return 1; } }
    public static class StubSvc81_2 extends StubServiceBase { @Override int slot() { return 81; } @Override int index() { return 2; } }
    public static class StubSvc81_3 extends StubServiceBase { @Override int slot() { return 81; } @Override int index() { return 3; } }
    public static class StubProv81_0 extends StubProviderBase { @Override int slot() { return 81; } @Override int index() { return 0; } }
    public static class StubProv81_1 extends StubProviderBase { @Override int slot() { return 81; } @Override int index() { return 1; } }
    public static class StubProv81_2 extends StubProviderBase { @Override int slot() { return 81; } @Override int index() { return 2; } }
    public static class StubProv81_3 extends StubProviderBase { @Override int slot() { return 81; } @Override int index() { return 3; } }
    public static class StubProv81_4 extends StubProviderBase { @Override int slot() { return 81; } @Override int index() { return 4; } }
    public static class StubProv81_5 extends StubProviderBase { @Override int slot() { return 81; } @Override int index() { return 5; } }
    public static class StubProv81_6 extends StubProviderBase { @Override int slot() { return 81; } @Override int index() { return 6; } }
    public static class StubProv81_7 extends StubProviderBase { @Override int slot() { return 81; } @Override int index() { return 7; } }
    public static class StubA82 extends StubActivityBase {}
    public static class StubD82 extends StubActivityBase {}
    public static class StubT82 extends StubActivityBase {}
    public static class StubS82 extends StubActivityBase {}
    public static class StubK82 extends StubActivityBase {}
    public static class StubI82 extends StubActivityBase {}
    public static class StubRecv82 extends StubReceiverBase { @Override int slot() { return 82; } }
    public static class StubSvc82_0 extends StubServiceBase { @Override int slot() { return 82; } @Override int index() { return 0; } }
    public static class StubSvc82_1 extends StubServiceBase { @Override int slot() { return 82; } @Override int index() { return 1; } }
    public static class StubSvc82_2 extends StubServiceBase { @Override int slot() { return 82; } @Override int index() { return 2; } }
    public static class StubSvc82_3 extends StubServiceBase { @Override int slot() { return 82; } @Override int index() { return 3; } }
    public static class StubProv82_0 extends StubProviderBase { @Override int slot() { return 82; } @Override int index() { return 0; } }
    public static class StubProv82_1 extends StubProviderBase { @Override int slot() { return 82; } @Override int index() { return 1; } }
    public static class StubProv82_2 extends StubProviderBase { @Override int slot() { return 82; } @Override int index() { return 2; } }
    public static class StubProv82_3 extends StubProviderBase { @Override int slot() { return 82; } @Override int index() { return 3; } }
    public static class StubProv82_4 extends StubProviderBase { @Override int slot() { return 82; } @Override int index() { return 4; } }
    public static class StubProv82_5 extends StubProviderBase { @Override int slot() { return 82; } @Override int index() { return 5; } }
    public static class StubProv82_6 extends StubProviderBase { @Override int slot() { return 82; } @Override int index() { return 6; } }
    public static class StubProv82_7 extends StubProviderBase { @Override int slot() { return 82; } @Override int index() { return 7; } }
    public static class StubA83 extends StubActivityBase {}
    public static class StubD83 extends StubActivityBase {}
    public static class StubT83 extends StubActivityBase {}
    public static class StubS83 extends StubActivityBase {}
    public static class StubK83 extends StubActivityBase {}
    public static class StubI83 extends StubActivityBase {}
    public static class StubRecv83 extends StubReceiverBase { @Override int slot() { return 83; } }
    public static class StubSvc83_0 extends StubServiceBase { @Override int slot() { return 83; } @Override int index() { return 0; } }
    public static class StubSvc83_1 extends StubServiceBase { @Override int slot() { return 83; } @Override int index() { return 1; } }
    public static class StubSvc83_2 extends StubServiceBase { @Override int slot() { return 83; } @Override int index() { return 2; } }
    public static class StubSvc83_3 extends StubServiceBase { @Override int slot() { return 83; } @Override int index() { return 3; } }
    public static class StubProv83_0 extends StubProviderBase { @Override int slot() { return 83; } @Override int index() { return 0; } }
    public static class StubProv83_1 extends StubProviderBase { @Override int slot() { return 83; } @Override int index() { return 1; } }
    public static class StubProv83_2 extends StubProviderBase { @Override int slot() { return 83; } @Override int index() { return 2; } }
    public static class StubProv83_3 extends StubProviderBase { @Override int slot() { return 83; } @Override int index() { return 3; } }
    public static class StubProv83_4 extends StubProviderBase { @Override int slot() { return 83; } @Override int index() { return 4; } }
    public static class StubProv83_5 extends StubProviderBase { @Override int slot() { return 83; } @Override int index() { return 5; } }
    public static class StubProv83_6 extends StubProviderBase { @Override int slot() { return 83; } @Override int index() { return 6; } }
    public static class StubProv83_7 extends StubProviderBase { @Override int slot() { return 83; } @Override int index() { return 7; } }
    public static class StubA84 extends StubActivityBase {}
    public static class StubD84 extends StubActivityBase {}
    public static class StubT84 extends StubActivityBase {}
    public static class StubS84 extends StubActivityBase {}
    public static class StubK84 extends StubActivityBase {}
    public static class StubI84 extends StubActivityBase {}
    public static class StubRecv84 extends StubReceiverBase { @Override int slot() { return 84; } }
    public static class StubSvc84_0 extends StubServiceBase { @Override int slot() { return 84; } @Override int index() { return 0; } }
    public static class StubSvc84_1 extends StubServiceBase { @Override int slot() { return 84; } @Override int index() { return 1; } }
    public static class StubSvc84_2 extends StubServiceBase { @Override int slot() { return 84; } @Override int index() { return 2; } }
    public static class StubSvc84_3 extends StubServiceBase { @Override int slot() { return 84; } @Override int index() { return 3; } }
    public static class StubProv84_0 extends StubProviderBase { @Override int slot() { return 84; } @Override int index() { return 0; } }
    public static class StubProv84_1 extends StubProviderBase { @Override int slot() { return 84; } @Override int index() { return 1; } }
    public static class StubProv84_2 extends StubProviderBase { @Override int slot() { return 84; } @Override int index() { return 2; } }
    public static class StubProv84_3 extends StubProviderBase { @Override int slot() { return 84; } @Override int index() { return 3; } }
    public static class StubProv84_4 extends StubProviderBase { @Override int slot() { return 84; } @Override int index() { return 4; } }
    public static class StubProv84_5 extends StubProviderBase { @Override int slot() { return 84; } @Override int index() { return 5; } }
    public static class StubProv84_6 extends StubProviderBase { @Override int slot() { return 84; } @Override int index() { return 6; } }
    public static class StubProv84_7 extends StubProviderBase { @Override int slot() { return 84; } @Override int index() { return 7; } }
    public static class StubA85 extends StubActivityBase {}
    public static class StubD85 extends StubActivityBase {}
    public static class StubT85 extends StubActivityBase {}
    public static class StubS85 extends StubActivityBase {}
    public static class StubK85 extends StubActivityBase {}
    public static class StubI85 extends StubActivityBase {}
    public static class StubRecv85 extends StubReceiverBase { @Override int slot() { return 85; } }
    public static class StubSvc85_0 extends StubServiceBase { @Override int slot() { return 85; } @Override int index() { return 0; } }
    public static class StubSvc85_1 extends StubServiceBase { @Override int slot() { return 85; } @Override int index() { return 1; } }
    public static class StubSvc85_2 extends StubServiceBase { @Override int slot() { return 85; } @Override int index() { return 2; } }
    public static class StubSvc85_3 extends StubServiceBase { @Override int slot() { return 85; } @Override int index() { return 3; } }
    public static class StubProv85_0 extends StubProviderBase { @Override int slot() { return 85; } @Override int index() { return 0; } }
    public static class StubProv85_1 extends StubProviderBase { @Override int slot() { return 85; } @Override int index() { return 1; } }
    public static class StubProv85_2 extends StubProviderBase { @Override int slot() { return 85; } @Override int index() { return 2; } }
    public static class StubProv85_3 extends StubProviderBase { @Override int slot() { return 85; } @Override int index() { return 3; } }
    public static class StubProv85_4 extends StubProviderBase { @Override int slot() { return 85; } @Override int index() { return 4; } }
    public static class StubProv85_5 extends StubProviderBase { @Override int slot() { return 85; } @Override int index() { return 5; } }
    public static class StubProv85_6 extends StubProviderBase { @Override int slot() { return 85; } @Override int index() { return 6; } }
    public static class StubProv85_7 extends StubProviderBase { @Override int slot() { return 85; } @Override int index() { return 7; } }
    public static class StubA86 extends StubActivityBase {}
    public static class StubD86 extends StubActivityBase {}
    public static class StubT86 extends StubActivityBase {}
    public static class StubS86 extends StubActivityBase {}
    public static class StubK86 extends StubActivityBase {}
    public static class StubI86 extends StubActivityBase {}
    public static class StubRecv86 extends StubReceiverBase { @Override int slot() { return 86; } }
    public static class StubSvc86_0 extends StubServiceBase { @Override int slot() { return 86; } @Override int index() { return 0; } }
    public static class StubSvc86_1 extends StubServiceBase { @Override int slot() { return 86; } @Override int index() { return 1; } }
    public static class StubSvc86_2 extends StubServiceBase { @Override int slot() { return 86; } @Override int index() { return 2; } }
    public static class StubSvc86_3 extends StubServiceBase { @Override int slot() { return 86; } @Override int index() { return 3; } }
    public static class StubProv86_0 extends StubProviderBase { @Override int slot() { return 86; } @Override int index() { return 0; } }
    public static class StubProv86_1 extends StubProviderBase { @Override int slot() { return 86; } @Override int index() { return 1; } }
    public static class StubProv86_2 extends StubProviderBase { @Override int slot() { return 86; } @Override int index() { return 2; } }
    public static class StubProv86_3 extends StubProviderBase { @Override int slot() { return 86; } @Override int index() { return 3; } }
    public static class StubProv86_4 extends StubProviderBase { @Override int slot() { return 86; } @Override int index() { return 4; } }
    public static class StubProv86_5 extends StubProviderBase { @Override int slot() { return 86; } @Override int index() { return 5; } }
    public static class StubProv86_6 extends StubProviderBase { @Override int slot() { return 86; } @Override int index() { return 6; } }
    public static class StubProv86_7 extends StubProviderBase { @Override int slot() { return 86; } @Override int index() { return 7; } }
    public static class StubA87 extends StubActivityBase {}
    public static class StubD87 extends StubActivityBase {}
    public static class StubT87 extends StubActivityBase {}
    public static class StubS87 extends StubActivityBase {}
    public static class StubK87 extends StubActivityBase {}
    public static class StubI87 extends StubActivityBase {}
    public static class StubRecv87 extends StubReceiverBase { @Override int slot() { return 87; } }
    public static class StubSvc87_0 extends StubServiceBase { @Override int slot() { return 87; } @Override int index() { return 0; } }
    public static class StubSvc87_1 extends StubServiceBase { @Override int slot() { return 87; } @Override int index() { return 1; } }
    public static class StubSvc87_2 extends StubServiceBase { @Override int slot() { return 87; } @Override int index() { return 2; } }
    public static class StubSvc87_3 extends StubServiceBase { @Override int slot() { return 87; } @Override int index() { return 3; } }
    public static class StubProv87_0 extends StubProviderBase { @Override int slot() { return 87; } @Override int index() { return 0; } }
    public static class StubProv87_1 extends StubProviderBase { @Override int slot() { return 87; } @Override int index() { return 1; } }
    public static class StubProv87_2 extends StubProviderBase { @Override int slot() { return 87; } @Override int index() { return 2; } }
    public static class StubProv87_3 extends StubProviderBase { @Override int slot() { return 87; } @Override int index() { return 3; } }
    public static class StubProv87_4 extends StubProviderBase { @Override int slot() { return 87; } @Override int index() { return 4; } }
    public static class StubProv87_5 extends StubProviderBase { @Override int slot() { return 87; } @Override int index() { return 5; } }
    public static class StubProv87_6 extends StubProviderBase { @Override int slot() { return 87; } @Override int index() { return 6; } }
    public static class StubProv87_7 extends StubProviderBase { @Override int slot() { return 87; } @Override int index() { return 7; } }
    public static class StubA88 extends StubActivityBase {}
    public static class StubD88 extends StubActivityBase {}
    public static class StubT88 extends StubActivityBase {}
    public static class StubS88 extends StubActivityBase {}
    public static class StubK88 extends StubActivityBase {}
    public static class StubI88 extends StubActivityBase {}
    public static class StubRecv88 extends StubReceiverBase { @Override int slot() { return 88; } }
    public static class StubSvc88_0 extends StubServiceBase { @Override int slot() { return 88; } @Override int index() { return 0; } }
    public static class StubSvc88_1 extends StubServiceBase { @Override int slot() { return 88; } @Override int index() { return 1; } }
    public static class StubSvc88_2 extends StubServiceBase { @Override int slot() { return 88; } @Override int index() { return 2; } }
    public static class StubSvc88_3 extends StubServiceBase { @Override int slot() { return 88; } @Override int index() { return 3; } }
    public static class StubProv88_0 extends StubProviderBase { @Override int slot() { return 88; } @Override int index() { return 0; } }
    public static class StubProv88_1 extends StubProviderBase { @Override int slot() { return 88; } @Override int index() { return 1; } }
    public static class StubProv88_2 extends StubProviderBase { @Override int slot() { return 88; } @Override int index() { return 2; } }
    public static class StubProv88_3 extends StubProviderBase { @Override int slot() { return 88; } @Override int index() { return 3; } }
    public static class StubProv88_4 extends StubProviderBase { @Override int slot() { return 88; } @Override int index() { return 4; } }
    public static class StubProv88_5 extends StubProviderBase { @Override int slot() { return 88; } @Override int index() { return 5; } }
    public static class StubProv88_6 extends StubProviderBase { @Override int slot() { return 88; } @Override int index() { return 6; } }
    public static class StubProv88_7 extends StubProviderBase { @Override int slot() { return 88; } @Override int index() { return 7; } }
    public static class StubA89 extends StubActivityBase {}
    public static class StubD89 extends StubActivityBase {}
    public static class StubT89 extends StubActivityBase {}
    public static class StubS89 extends StubActivityBase {}
    public static class StubK89 extends StubActivityBase {}
    public static class StubI89 extends StubActivityBase {}
    public static class StubRecv89 extends StubReceiverBase { @Override int slot() { return 89; } }
    public static class StubSvc89_0 extends StubServiceBase { @Override int slot() { return 89; } @Override int index() { return 0; } }
    public static class StubSvc89_1 extends StubServiceBase { @Override int slot() { return 89; } @Override int index() { return 1; } }
    public static class StubSvc89_2 extends StubServiceBase { @Override int slot() { return 89; } @Override int index() { return 2; } }
    public static class StubSvc89_3 extends StubServiceBase { @Override int slot() { return 89; } @Override int index() { return 3; } }
    public static class StubProv89_0 extends StubProviderBase { @Override int slot() { return 89; } @Override int index() { return 0; } }
    public static class StubProv89_1 extends StubProviderBase { @Override int slot() { return 89; } @Override int index() { return 1; } }
    public static class StubProv89_2 extends StubProviderBase { @Override int slot() { return 89; } @Override int index() { return 2; } }
    public static class StubProv89_3 extends StubProviderBase { @Override int slot() { return 89; } @Override int index() { return 3; } }
    public static class StubProv89_4 extends StubProviderBase { @Override int slot() { return 89; } @Override int index() { return 4; } }
    public static class StubProv89_5 extends StubProviderBase { @Override int slot() { return 89; } @Override int index() { return 5; } }
    public static class StubProv89_6 extends StubProviderBase { @Override int slot() { return 89; } @Override int index() { return 6; } }
    public static class StubProv89_7 extends StubProviderBase { @Override int slot() { return 89; } @Override int index() { return 7; } }
    public static class StubA90 extends StubActivityBase {}
    public static class StubD90 extends StubActivityBase {}
    public static class StubT90 extends StubActivityBase {}
    public static class StubS90 extends StubActivityBase {}
    public static class StubK90 extends StubActivityBase {}
    public static class StubI90 extends StubActivityBase {}
    public static class StubRecv90 extends StubReceiverBase { @Override int slot() { return 90; } }
    public static class StubSvc90_0 extends StubServiceBase { @Override int slot() { return 90; } @Override int index() { return 0; } }
    public static class StubSvc90_1 extends StubServiceBase { @Override int slot() { return 90; } @Override int index() { return 1; } }
    public static class StubSvc90_2 extends StubServiceBase { @Override int slot() { return 90; } @Override int index() { return 2; } }
    public static class StubSvc90_3 extends StubServiceBase { @Override int slot() { return 90; } @Override int index() { return 3; } }
    public static class StubProv90_0 extends StubProviderBase { @Override int slot() { return 90; } @Override int index() { return 0; } }
    public static class StubProv90_1 extends StubProviderBase { @Override int slot() { return 90; } @Override int index() { return 1; } }
    public static class StubProv90_2 extends StubProviderBase { @Override int slot() { return 90; } @Override int index() { return 2; } }
    public static class StubProv90_3 extends StubProviderBase { @Override int slot() { return 90; } @Override int index() { return 3; } }
    public static class StubProv90_4 extends StubProviderBase { @Override int slot() { return 90; } @Override int index() { return 4; } }
    public static class StubProv90_5 extends StubProviderBase { @Override int slot() { return 90; } @Override int index() { return 5; } }
    public static class StubProv90_6 extends StubProviderBase { @Override int slot() { return 90; } @Override int index() { return 6; } }
    public static class StubProv90_7 extends StubProviderBase { @Override int slot() { return 90; } @Override int index() { return 7; } }
    public static class StubA91 extends StubActivityBase {}
    public static class StubD91 extends StubActivityBase {}
    public static class StubT91 extends StubActivityBase {}
    public static class StubS91 extends StubActivityBase {}
    public static class StubK91 extends StubActivityBase {}
    public static class StubI91 extends StubActivityBase {}
    public static class StubRecv91 extends StubReceiverBase { @Override int slot() { return 91; } }
    public static class StubSvc91_0 extends StubServiceBase { @Override int slot() { return 91; } @Override int index() { return 0; } }
    public static class StubSvc91_1 extends StubServiceBase { @Override int slot() { return 91; } @Override int index() { return 1; } }
    public static class StubSvc91_2 extends StubServiceBase { @Override int slot() { return 91; } @Override int index() { return 2; } }
    public static class StubSvc91_3 extends StubServiceBase { @Override int slot() { return 91; } @Override int index() { return 3; } }
    public static class StubProv91_0 extends StubProviderBase { @Override int slot() { return 91; } @Override int index() { return 0; } }
    public static class StubProv91_1 extends StubProviderBase { @Override int slot() { return 91; } @Override int index() { return 1; } }
    public static class StubProv91_2 extends StubProviderBase { @Override int slot() { return 91; } @Override int index() { return 2; } }
    public static class StubProv91_3 extends StubProviderBase { @Override int slot() { return 91; } @Override int index() { return 3; } }
    public static class StubProv91_4 extends StubProviderBase { @Override int slot() { return 91; } @Override int index() { return 4; } }
    public static class StubProv91_5 extends StubProviderBase { @Override int slot() { return 91; } @Override int index() { return 5; } }
    public static class StubProv91_6 extends StubProviderBase { @Override int slot() { return 91; } @Override int index() { return 6; } }
    public static class StubProv91_7 extends StubProviderBase { @Override int slot() { return 91; } @Override int index() { return 7; } }
    public static class StubA92 extends StubActivityBase {}
    public static class StubD92 extends StubActivityBase {}
    public static class StubT92 extends StubActivityBase {}
    public static class StubS92 extends StubActivityBase {}
    public static class StubK92 extends StubActivityBase {}
    public static class StubI92 extends StubActivityBase {}
    public static class StubRecv92 extends StubReceiverBase { @Override int slot() { return 92; } }
    public static class StubSvc92_0 extends StubServiceBase { @Override int slot() { return 92; } @Override int index() { return 0; } }
    public static class StubSvc92_1 extends StubServiceBase { @Override int slot() { return 92; } @Override int index() { return 1; } }
    public static class StubSvc92_2 extends StubServiceBase { @Override int slot() { return 92; } @Override int index() { return 2; } }
    public static class StubSvc92_3 extends StubServiceBase { @Override int slot() { return 92; } @Override int index() { return 3; } }
    public static class StubProv92_0 extends StubProviderBase { @Override int slot() { return 92; } @Override int index() { return 0; } }
    public static class StubProv92_1 extends StubProviderBase { @Override int slot() { return 92; } @Override int index() { return 1; } }
    public static class StubProv92_2 extends StubProviderBase { @Override int slot() { return 92; } @Override int index() { return 2; } }
    public static class StubProv92_3 extends StubProviderBase { @Override int slot() { return 92; } @Override int index() { return 3; } }
    public static class StubProv92_4 extends StubProviderBase { @Override int slot() { return 92; } @Override int index() { return 4; } }
    public static class StubProv92_5 extends StubProviderBase { @Override int slot() { return 92; } @Override int index() { return 5; } }
    public static class StubProv92_6 extends StubProviderBase { @Override int slot() { return 92; } @Override int index() { return 6; } }
    public static class StubProv92_7 extends StubProviderBase { @Override int slot() { return 92; } @Override int index() { return 7; } }
    public static class StubA93 extends StubActivityBase {}
    public static class StubD93 extends StubActivityBase {}
    public static class StubT93 extends StubActivityBase {}
    public static class StubS93 extends StubActivityBase {}
    public static class StubK93 extends StubActivityBase {}
    public static class StubI93 extends StubActivityBase {}
    public static class StubRecv93 extends StubReceiverBase { @Override int slot() { return 93; } }
    public static class StubSvc93_0 extends StubServiceBase { @Override int slot() { return 93; } @Override int index() { return 0; } }
    public static class StubSvc93_1 extends StubServiceBase { @Override int slot() { return 93; } @Override int index() { return 1; } }
    public static class StubSvc93_2 extends StubServiceBase { @Override int slot() { return 93; } @Override int index() { return 2; } }
    public static class StubSvc93_3 extends StubServiceBase { @Override int slot() { return 93; } @Override int index() { return 3; } }
    public static class StubProv93_0 extends StubProviderBase { @Override int slot() { return 93; } @Override int index() { return 0; } }
    public static class StubProv93_1 extends StubProviderBase { @Override int slot() { return 93; } @Override int index() { return 1; } }
    public static class StubProv93_2 extends StubProviderBase { @Override int slot() { return 93; } @Override int index() { return 2; } }
    public static class StubProv93_3 extends StubProviderBase { @Override int slot() { return 93; } @Override int index() { return 3; } }
    public static class StubProv93_4 extends StubProviderBase { @Override int slot() { return 93; } @Override int index() { return 4; } }
    public static class StubProv93_5 extends StubProviderBase { @Override int slot() { return 93; } @Override int index() { return 5; } }
    public static class StubProv93_6 extends StubProviderBase { @Override int slot() { return 93; } @Override int index() { return 6; } }
    public static class StubProv93_7 extends StubProviderBase { @Override int slot() { return 93; } @Override int index() { return 7; } }
    public static class StubA94 extends StubActivityBase {}
    public static class StubD94 extends StubActivityBase {}
    public static class StubT94 extends StubActivityBase {}
    public static class StubS94 extends StubActivityBase {}
    public static class StubK94 extends StubActivityBase {}
    public static class StubI94 extends StubActivityBase {}
    public static class StubRecv94 extends StubReceiverBase { @Override int slot() { return 94; } }
    public static class StubSvc94_0 extends StubServiceBase { @Override int slot() { return 94; } @Override int index() { return 0; } }
    public static class StubSvc94_1 extends StubServiceBase { @Override int slot() { return 94; } @Override int index() { return 1; } }
    public static class StubSvc94_2 extends StubServiceBase { @Override int slot() { return 94; } @Override int index() { return 2; } }
    public static class StubSvc94_3 extends StubServiceBase { @Override int slot() { return 94; } @Override int index() { return 3; } }
    public static class StubProv94_0 extends StubProviderBase { @Override int slot() { return 94; } @Override int index() { return 0; } }
    public static class StubProv94_1 extends StubProviderBase { @Override int slot() { return 94; } @Override int index() { return 1; } }
    public static class StubProv94_2 extends StubProviderBase { @Override int slot() { return 94; } @Override int index() { return 2; } }
    public static class StubProv94_3 extends StubProviderBase { @Override int slot() { return 94; } @Override int index() { return 3; } }
    public static class StubProv94_4 extends StubProviderBase { @Override int slot() { return 94; } @Override int index() { return 4; } }
    public static class StubProv94_5 extends StubProviderBase { @Override int slot() { return 94; } @Override int index() { return 5; } }
    public static class StubProv94_6 extends StubProviderBase { @Override int slot() { return 94; } @Override int index() { return 6; } }
    public static class StubProv94_7 extends StubProviderBase { @Override int slot() { return 94; } @Override int index() { return 7; } }
    public static class StubA95 extends StubActivityBase {}
    public static class StubD95 extends StubActivityBase {}
    public static class StubT95 extends StubActivityBase {}
    public static class StubS95 extends StubActivityBase {}
    public static class StubK95 extends StubActivityBase {}
    public static class StubI95 extends StubActivityBase {}
    public static class StubRecv95 extends StubReceiverBase { @Override int slot() { return 95; } }
    public static class StubSvc95_0 extends StubServiceBase { @Override int slot() { return 95; } @Override int index() { return 0; } }
    public static class StubSvc95_1 extends StubServiceBase { @Override int slot() { return 95; } @Override int index() { return 1; } }
    public static class StubSvc95_2 extends StubServiceBase { @Override int slot() { return 95; } @Override int index() { return 2; } }
    public static class StubSvc95_3 extends StubServiceBase { @Override int slot() { return 95; } @Override int index() { return 3; } }
    public static class StubProv95_0 extends StubProviderBase { @Override int slot() { return 95; } @Override int index() { return 0; } }
    public static class StubProv95_1 extends StubProviderBase { @Override int slot() { return 95; } @Override int index() { return 1; } }
    public static class StubProv95_2 extends StubProviderBase { @Override int slot() { return 95; } @Override int index() { return 2; } }
    public static class StubProv95_3 extends StubProviderBase { @Override int slot() { return 95; } @Override int index() { return 3; } }
    public static class StubProv95_4 extends StubProviderBase { @Override int slot() { return 95; } @Override int index() { return 4; } }
    public static class StubProv95_5 extends StubProviderBase { @Override int slot() { return 95; } @Override int index() { return 5; } }
    public static class StubProv95_6 extends StubProviderBase { @Override int slot() { return 95; } @Override int index() { return 6; } }
    public static class StubProv95_7 extends StubProviderBase { @Override int slot() { return 95; } @Override int index() { return 7; } }
    public static class StubA96 extends StubActivityBase {}
    public static class StubD96 extends StubActivityBase {}
    public static class StubT96 extends StubActivityBase {}
    public static class StubS96 extends StubActivityBase {}
    public static class StubK96 extends StubActivityBase {}
    public static class StubI96 extends StubActivityBase {}
    public static class StubRecv96 extends StubReceiverBase { @Override int slot() { return 96; } }
    public static class StubSvc96_0 extends StubServiceBase { @Override int slot() { return 96; } @Override int index() { return 0; } }
    public static class StubSvc96_1 extends StubServiceBase { @Override int slot() { return 96; } @Override int index() { return 1; } }
    public static class StubSvc96_2 extends StubServiceBase { @Override int slot() { return 96; } @Override int index() { return 2; } }
    public static class StubSvc96_3 extends StubServiceBase { @Override int slot() { return 96; } @Override int index() { return 3; } }
    public static class StubProv96_0 extends StubProviderBase { @Override int slot() { return 96; } @Override int index() { return 0; } }
    public static class StubProv96_1 extends StubProviderBase { @Override int slot() { return 96; } @Override int index() { return 1; } }
    public static class StubProv96_2 extends StubProviderBase { @Override int slot() { return 96; } @Override int index() { return 2; } }
    public static class StubProv96_3 extends StubProviderBase { @Override int slot() { return 96; } @Override int index() { return 3; } }
    public static class StubProv96_4 extends StubProviderBase { @Override int slot() { return 96; } @Override int index() { return 4; } }
    public static class StubProv96_5 extends StubProviderBase { @Override int slot() { return 96; } @Override int index() { return 5; } }
    public static class StubProv96_6 extends StubProviderBase { @Override int slot() { return 96; } @Override int index() { return 6; } }
    public static class StubProv96_7 extends StubProviderBase { @Override int slot() { return 96; } @Override int index() { return 7; } }
    public static class StubA97 extends StubActivityBase {}
    public static class StubD97 extends StubActivityBase {}
    public static class StubT97 extends StubActivityBase {}
    public static class StubS97 extends StubActivityBase {}
    public static class StubK97 extends StubActivityBase {}
    public static class StubI97 extends StubActivityBase {}
    public static class StubRecv97 extends StubReceiverBase { @Override int slot() { return 97; } }
    public static class StubSvc97_0 extends StubServiceBase { @Override int slot() { return 97; } @Override int index() { return 0; } }
    public static class StubSvc97_1 extends StubServiceBase { @Override int slot() { return 97; } @Override int index() { return 1; } }
    public static class StubSvc97_2 extends StubServiceBase { @Override int slot() { return 97; } @Override int index() { return 2; } }
    public static class StubSvc97_3 extends StubServiceBase { @Override int slot() { return 97; } @Override int index() { return 3; } }
    public static class StubProv97_0 extends StubProviderBase { @Override int slot() { return 97; } @Override int index() { return 0; } }
    public static class StubProv97_1 extends StubProviderBase { @Override int slot() { return 97; } @Override int index() { return 1; } }
    public static class StubProv97_2 extends StubProviderBase { @Override int slot() { return 97; } @Override int index() { return 2; } }
    public static class StubProv97_3 extends StubProviderBase { @Override int slot() { return 97; } @Override int index() { return 3; } }
    public static class StubProv97_4 extends StubProviderBase { @Override int slot() { return 97; } @Override int index() { return 4; } }
    public static class StubProv97_5 extends StubProviderBase { @Override int slot() { return 97; } @Override int index() { return 5; } }
    public static class StubProv97_6 extends StubProviderBase { @Override int slot() { return 97; } @Override int index() { return 6; } }
    public static class StubProv97_7 extends StubProviderBase { @Override int slot() { return 97; } @Override int index() { return 7; } }
    public static class StubA98 extends StubActivityBase {}
    public static class StubD98 extends StubActivityBase {}
    public static class StubT98 extends StubActivityBase {}
    public static class StubS98 extends StubActivityBase {}
    public static class StubK98 extends StubActivityBase {}
    public static class StubI98 extends StubActivityBase {}
    public static class StubRecv98 extends StubReceiverBase { @Override int slot() { return 98; } }
    public static class StubSvc98_0 extends StubServiceBase { @Override int slot() { return 98; } @Override int index() { return 0; } }
    public static class StubSvc98_1 extends StubServiceBase { @Override int slot() { return 98; } @Override int index() { return 1; } }
    public static class StubSvc98_2 extends StubServiceBase { @Override int slot() { return 98; } @Override int index() { return 2; } }
    public static class StubSvc98_3 extends StubServiceBase { @Override int slot() { return 98; } @Override int index() { return 3; } }
    public static class StubProv98_0 extends StubProviderBase { @Override int slot() { return 98; } @Override int index() { return 0; } }
    public static class StubProv98_1 extends StubProviderBase { @Override int slot() { return 98; } @Override int index() { return 1; } }
    public static class StubProv98_2 extends StubProviderBase { @Override int slot() { return 98; } @Override int index() { return 2; } }
    public static class StubProv98_3 extends StubProviderBase { @Override int slot() { return 98; } @Override int index() { return 3; } }
    public static class StubProv98_4 extends StubProviderBase { @Override int slot() { return 98; } @Override int index() { return 4; } }
    public static class StubProv98_5 extends StubProviderBase { @Override int slot() { return 98; } @Override int index() { return 5; } }
    public static class StubProv98_6 extends StubProviderBase { @Override int slot() { return 98; } @Override int index() { return 6; } }
    public static class StubProv98_7 extends StubProviderBase { @Override int slot() { return 98; } @Override int index() { return 7; } }
    public static class StubA99 extends StubActivityBase {}
    public static class StubD99 extends StubActivityBase {}
    public static class StubT99 extends StubActivityBase {}
    public static class StubS99 extends StubActivityBase {}
    public static class StubK99 extends StubActivityBase {}
    public static class StubI99 extends StubActivityBase {}
    public static class StubRecv99 extends StubReceiverBase { @Override int slot() { return 99; } }
    public static class StubSvc99_0 extends StubServiceBase { @Override int slot() { return 99; } @Override int index() { return 0; } }
    public static class StubSvc99_1 extends StubServiceBase { @Override int slot() { return 99; } @Override int index() { return 1; } }
    public static class StubSvc99_2 extends StubServiceBase { @Override int slot() { return 99; } @Override int index() { return 2; } }
    public static class StubSvc99_3 extends StubServiceBase { @Override int slot() { return 99; } @Override int index() { return 3; } }
    public static class StubProv99_0 extends StubProviderBase { @Override int slot() { return 99; } @Override int index() { return 0; } }
    public static class StubProv99_1 extends StubProviderBase { @Override int slot() { return 99; } @Override int index() { return 1; } }
    public static class StubProv99_2 extends StubProviderBase { @Override int slot() { return 99; } @Override int index() { return 2; } }
    public static class StubProv99_3 extends StubProviderBase { @Override int slot() { return 99; } @Override int index() { return 3; } }
    public static class StubProv99_4 extends StubProviderBase { @Override int slot() { return 99; } @Override int index() { return 4; } }
    public static class StubProv99_5 extends StubProviderBase { @Override int slot() { return 99; } @Override int index() { return 5; } }
    public static class StubProv99_6 extends StubProviderBase { @Override int slot() { return 99; } @Override int index() { return 6; } }
    public static class StubProv99_7 extends StubProviderBase { @Override int slot() { return 99; } @Override int index() { return 7; } }
}
