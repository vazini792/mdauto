package com.mdauto;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import moe.shizuku.server.IRemoteProcess;
import moe.shizuku.server.IShizukuService;
import rikka.shizuku.Shizuku;

/**
 * MDAuto v12 part A: real Shizuku API integration (own code).
 *
 * Uses the official Shizuku API library (dev.rikka.shizuku:api +
 * :provider 13.1.5, MIT, from Maven Central; see NOTICE entry 29 and
 * libs/V12A-MANIFEST-SNIPPET.xml). Pattern studied from the audit:
 * ShizukuProvider in the manifest receives the binder from the Shizuku
 * app, the user grants API access through Shizuku's own confirmation
 * dialog (requestPermission), and privileged work then runs in the
 * Shizuku server process (shell uid 2000, or root uid 0 when Shizuku
 * itself was started via root).
 *
 * Shell execution note: Shizuku API 13.x removed the old
 * Shizuku.newProcess(...) helper, so commands go through the AIDL
 * service directly: IShizukuService.Stub.asInterface(Shizuku.getBinder())
 * .newProcess(cmd, env, dir), reading the returned IRemoteProcess
 * ParcelFileDescriptor streams.
 *
 * Fallback ladder for runPrivileged(): Shizuku API -> rish (exported
 * Shizuku shell) -> su (root) -> plain /system/bin/sh.
 *
 * Integrator hooks:
 *   init(ctx)                       once at app start (listeners)
 *   status(ctx) / isReady(ctx)      availability + version + grant
 *   requestPermission(act, cb)      grant flow
 *   showStatusDialog(act)           status UI (or StatusActivity)
 *   executeAction(ctx,type,p,p2,v)  Engine action hook, null = not ours
 *   evalConstraint(ctx,type,p)      Engine constraint hook, null = not ours
 *   runPrivileged(ctx,cmd,timeout)  {exit, output, via} for other actions
 */
public final class V12Shizuku {
    private V12Shizuku() {}

    public static final String SHIZUKU_PACKAGE = "moe.shizuku.privileged.api";
    public static final String API_PERMISSION =
            "moe.shizuku.manager.permission.API_V23";
    /** Existing MDAuto action id (was rish-only; now API-first). */
    public static final String ACTION_SHELL = "shizuku_shell";
    /** New action id: full ladder, does not require Shizuku. */
    public static final String ACTION_PRIVILEGED = "privileged_shell";
    /** Existing constraint id. */
    public static final String CONSTRAINT_STATE = "shizuku_state";
    /** Existing trigger id fired on binder received/dead + grant change. */
    public static final String TRIGGER_CHANGED = "shizuku_changed";

    private static final int REQUEST_CODE = 1201;
    private static volatile boolean listenersRegistered = false;
    private static volatile PermCallback pendingCallback = null;

    public interface PermCallback {
        void onResult(boolean granted);
    }

    /** Snapshot of Shizuku availability. All fields best-effort. */
    public static final class Status {
        public boolean installed;
        public boolean binderAlive;
        public boolean permissionGranted;
        public boolean preV11;
        public int version = -1;       // Shizuku server API version
        public int serverPatch = -1;
        public int uid = -1;           // 2000 = shell, 0 = root
        public String summary = "";

        public boolean ready() { return binderAlive && permissionGranted; }
    }

    // ---------- availability / version / grant ----------

    public static boolean isInstalled(Context ctx) {
        try {
            ctx.getPackageManager().getPackageInfo(SHIZUKU_PACKAGE, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** True when the Shizuku binder has been delivered to our provider
     *  and is still alive (i.e. Shizuku is started). Never throws. */
    public static boolean binderAlive() {
        try { return Shizuku.pingBinder(); }
        catch (Throwable t) { return false; }
    }

    /** True when the user has granted MDAuto Shizuku API access. */
    public static boolean hasPermission() {
        try {
            if (!binderAlive()) return false;
            if (Shizuku.isPreV11()) {
                return Shizuku.checkRemotePermission(API_PERMISSION)
                        == PackageManager.PERMISSION_GRANTED;
            }
            return Shizuku.checkSelfPermission()
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isReady(Context ctx) {
        return binderAlive() && hasPermission();
    }

    public static Status status(Context ctx) {
        Status s = new Status();
        s.installed = isInstalled(ctx);
        s.binderAlive = binderAlive();
        if (s.binderAlive) {
            try { s.preV11 = Shizuku.isPreV11(); } catch (Throwable ignored) {}
            try { s.version = Shizuku.getVersion(); } catch (Throwable ignored) {}
            try { s.serverPatch = Shizuku.getServerPatchVersion(); }
            catch (Throwable ignored) {}
            try { s.uid = Shizuku.getUid(); } catch (Throwable ignored) {}
            s.permissionGranted = hasPermission();
        }
        s.summary = describe(ctx, s);
        return s;
    }

    public static String describe(Context ctx, Status s) {
        if (!s.installed)
            return V11.t(ctx,
                "Shizuku is not installed. Install it, start it via wireless "
                + "debugging or root, then grant MDAuto access here.",
                "Shizuku نصب نیست. آن را نصب کنید، با اشکال‌زدایی بی‌سیم یا "
                + "روت اجرا کنید، بعد اینجا به MDAuto دسترسی بدهید.");
        if (!s.binderAlive)
            return V11.t(ctx,
                "Shizuku is installed but not running (binder not received). "
                + "Open Shizuku and start it; after a reboot it must be "
                + "started again unless it runs via root.",
                "Shizuku نصب است ولی اجرا نیست (بایندر دریافت نشده). Shizuku "
                + "را باز و اجرا کنید؛ بعد از ری‌استارت باید دوباره اجرا شود "
                + "مگر اینکه با روت اجرا شده باشد.");
        String who = s.uid == 0 ? "root (uid 0)"
                : s.uid == 2000 ? "shell (uid 2000)" : "uid " + s.uid;
        if (!s.permissionGranted)
            return V11.t(ctx,
                "Shizuku is running as " + who + " (API v" + s.version
                + ") but MDAuto has no grant yet. Tap \"Request access\" "
                + "and confirm in Shizuku's dialog.",
                "Shizuku با " + who + " اجرا است (API v" + s.version
                + ") ولی MDAuto هنوز دسترسی ندارد. «درخواست دسترسی» را "
                + "بزنید و در پنجرهٔ Shizuku تأیید کنید.");
        return V11.t(ctx,
            "Shizuku ready: running as " + who + ", API v" + s.version
            + (s.serverPatch >= 0 ? " patch " + s.serverPatch : "")
            + ", access granted. Privileged actions run through the "
            + "real Shizuku API (rish no longer needed).",
            "Shizuku آماده است: اجرا با " + who + "، API v" + s.version
            + "، دسترسی داده شده. اکشن‌های ویژه از API واقعی Shizuku "
            + "اجرا می‌شوند (دیگر rish لازم نیست).");
    }

    // ---------- listeners / init ----------

    /**
     * Register binder + permission listeners once. Safe to call from
     * Application.onCreate or MainActivity; also safe when Shizuku is
     * absent (listeners simply never fire). Fires the existing
     * shizuku_changed trigger ("running"/"stopped"/"granted"/"denied")
     * so macros can react.
     */
    public static synchronized void init(final Context ctx) {
        if (listenersRegistered) return;
        listenersRegistered = true;
        final Context app = ctx.getApplicationContext();
        try {
            Shizuku.addBinderReceivedListenerSticky(() -> {
                LogStore.add(app, "Shizuku", TRIGGER_CHANGED,
                        "Binder received, API v" + safeVersion()
                        + ", granted=" + hasPermission());
                fireChanged(app, "running");
            });
            Shizuku.addBinderDeadListener(() -> {
                LogStore.add(app, "Shizuku", TRIGGER_CHANGED, "Binder dead");
                fireChanged(app, "stopped");
            });
            Shizuku.addRequestPermissionResultListener((requestCode, grantResult) -> {
                if (requestCode != REQUEST_CODE) return;
                boolean granted =
                        grantResult == PackageManager.PERMISSION_GRANTED;
                fireChanged(app, granted ? "granted" : "denied");
                PermCallback cb = pendingCallback;
                pendingCallback = null;
                if (cb != null) {
                    try { cb.onResult(granted); } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable t) {
            listenersRegistered = false;
        }
    }

    private static int safeVersion() {
        try { return Shizuku.getVersion(); } catch (Throwable t) { return -1; }
    }

    private static void fireChanged(Context app, String state) {
        try {
            Map<String, String> vars = new HashMap<>();
            vars.put("shizuku_state", state);
            vars.put("shizuku_granted", String.valueOf(hasPermission()));
            Engine.fireText(app, TRIGGER_CHANGED, state, vars);
        } catch (Throwable ignored) {}
    }

    // ---------- permission request flow ----------

    /**
     * Ask Shizuku for API access. Shows Shizuku's own confirmation
     * dialog; result arrives via the listener registered in init()
     * (and is forwarded to cb). If already granted, cb fires at once.
     * If the binder is dead, cb fires with false and the caller should
     * offer to open/start Shizuku (see showStatusDialog / nudge).
     */
    public static void requestPermission(Activity activity, PermCallback cb) {
        init(activity);
        if (hasPermission()) {
            if (cb != null) cb.onResult(true);
            return;
        }
        if (!binderAlive()) {
            if (cb != null) cb.onResult(false);
            return;
        }
        pendingCallback = cb;
        try {
            Shizuku.requestPermission(REQUEST_CODE);
        } catch (Throwable t) {
            pendingCallback = null;
            if (cb != null) cb.onResult(false);
        }
    }

    public static void openShizukuApp(Context ctx) {
        try {
            Intent i = ctx.getPackageManager()
                    .getLaunchIntentForPackage(SHIZUKU_PACKAGE);
            if (i == null) throw new IllegalStateException("no launch intent");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Exception e) {
            Toast.makeText(ctx, V11.t(ctx, "Shizuku is not installed",
                    "Shizuku نصب نیست"), Toast.LENGTH_LONG).show();
        }
    }

    /** Binder-nudge pattern: when Shizuku is installed but its binder
     *  is dead, bring the Shizuku app forward so the user can start it
     *  (the binder is then delivered to our provider automatically). */
    public static boolean nudgeBinder(Context ctx) {
        if (binderAlive() || !isInstalled(ctx)) return false;
        openShizukuApp(ctx);
        return true;
    }

    // ---------- shell execution ----------

    /**
     * Run a command through the real Shizuku API (server process:
     * shell uid, or root if Shizuku runs via root).
     * Returns {exitCode, combinedOutput, "Shizuku API"}; exit "-1"
     * with an explanatory message when unavailable/ungranted/timeout.
     * Blocking: call off the UI thread.
     */
    public static String[] runShellApi(String command, int timeoutSec) {
        if (!binderAlive())
            return new String[]{"-1",
                    "Shizuku binder not received (Shizuku not started)",
                    "Shizuku API"};
        if (!hasPermission())
            return new String[]{"-1",
                    "Shizuku access not granted to MDAuto "
                    + "(open the Shizuku status screen and request access)",
                    "Shizuku API"};
        IRemoteProcess proc = null;
        try {
            IShizukuService svc =
                    IShizukuService.Stub.asInterface(Shizuku.getBinder());
            if (svc == null)
                return new String[]{"-1", "Shizuku service unavailable",
                        "Shizuku API"};
            proc = svc.newProcess(
                    new String[]{"sh", "-c", command}, null, null);
            if (proc == null)
                return new String[]{"-1", "Shizuku newProcess returned null",
                        "Shizuku API"};
            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            Thread tOut = drain(proc.getInputStream(), out);
            Thread tErr = drain(proc.getErrorStream(), out);
            boolean done;
            try {
                done = proc.waitForTimeout(
                        Math.max(1, timeoutSec), "SECONDS");
            } catch (Throwable t) {
                // Older servers: poll alive() instead.
                long deadline = System.currentTimeMillis()
                        + Math.max(1, timeoutSec) * 1000L;
                while (proc.alive()
                        && System.currentTimeMillis() < deadline)
                    Thread.sleep(50);
                done = !proc.alive();
            }
            if (!done) {
                try { proc.destroy(); } catch (Throwable ignored) {}
                joinQuiet(tOut); joinQuiet(tErr);
                return new String[]{"-1",
                        "Timed out after " + timeoutSec + "s: "
                        + text(out), "Shizuku API"};
            }
            joinQuiet(tOut); joinQuiet(tErr);
            int exit;
            try { exit = proc.exitValue(); }
            catch (Throwable t) { exit = proc.waitFor(); }
            return new String[]{String.valueOf(exit), text(out),
                    "Shizuku API"};
        } catch (Throwable t) {
            if (proc != null) {
                try { proc.destroy(); } catch (Throwable ignored) {}
            }
            return new String[]{"-1", "Shizuku API error: " + t,
                    "Shizuku API"};
        }
    }

    private static Thread drain(final ParcelFileDescriptor pfd,
                                final ByteArrayOutputStream sink) {
        Thread t = new Thread(() -> {
            if (pfd == null) return;
            try (InputStream in =
                         new ParcelFileDescriptor.AutoCloseInputStream(pfd)) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) {
                    synchronized (sink) {
                        if (sink.size() < 65536) sink.write(buf, 0, n);
                    }
                }
            } catch (Exception ignored) {}
        }, "mdauto-shizuku-drain");
        t.setDaemon(true);
        t.start();
        return t;
    }

    private static void joinQuiet(Thread t) {
        try { t.join(1000); } catch (Exception ignored) {}
    }

    private static String text(ByteArrayOutputStream out) {
        synchronized (out) {
            return new String(out.toByteArray(),
                    java.nio.charset.StandardCharsets.UTF_8).trim();
        }
    }

    /** Local process helper for the rish/su/plain rungs. */
    static String[] localShell(String[] argv, int timeoutSec) {
        try {
            Process p = new ProcessBuilder(argv)
                    .redirectErrorStream(true).start();
            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            Thread t = new Thread(() -> {
                try (InputStream in = p.getInputStream()) {
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        synchronized (out) {
                            if (out.size() < 65536) out.write(buf, 0, n);
                        }
                    }
                } catch (Exception ignored) {}
            }, "mdauto-local-drain");
            t.setDaemon(true);
            t.start();
            boolean done = p.waitFor(Math.max(1, timeoutSec),
                    java.util.concurrent.TimeUnit.SECONDS);
            if (!done) {
                p.destroy();
                joinQuiet(t);
                return new String[]{"-1",
                        "Timed out after " + timeoutSec + "s: " + text(out)};
            }
            joinQuiet(t);
            return new String[]{String.valueOf(p.exitValue()), text(out)};
        } catch (Exception e) {
            return new String[]{"-1", String.valueOf(e.getMessage())};
        }
    }

    static String shellQuote(String s) {
        return "'" + (s == null ? "" : s.replace("'", "'\\''")) + "'";
    }

    /**
     * Privileged command ladder, best rung first:
     * Shizuku API -> rish -> su (root) -> plain shell.
     * Returns {exitCode, output, via}. A rung is only skipped when it
     * is unavailable/ungranted or fails to start; a command that ran
     * and exited non-zero on the Shizuku rung is reported as-is (it
     * really ran privileged), while rish/su non-zero falls through
     * because "not set up" and "command failed" look alike there.
     * Blocking: call off the UI thread.
     */
    public static String[] runPrivileged(Context ctx, String command,
                                         int timeoutSec) {
        init(ctx);
        if (isReady(ctx)) {
            String[] r = runShellApi(command, timeoutSec);
            if (!r[0].equals("-1")) return r;
            // API rung broke mid-flight: keep its message, try below.
            String apiError = r[1];
            String[] rest = runPrivilegedFallback(command, timeoutSec);
            if (rest[0].equals("0")) return rest;
            return new String[]{rest[0],
                    rest[1] + " (Shizuku API: " + apiError + ")", rest[2]};
        }
        return runPrivilegedFallback(command, timeoutSec);
    }

    private static String[] runPrivilegedFallback(String command,
                                                  int timeoutSec) {
        String[] r = localShell(new String[]{"sh", "-c",
                "rish -c " + shellQuote(command)}, timeoutSec);
        if (r[0].equals("0")) return new String[]{r[0], r[1], "rish"};
        r = localShell(new String[]{"su", "-c", command}, timeoutSec);
        if (r[0].equals("0")) return new String[]{r[0], r[1], "root"};
        r = localShell(new String[]{"sh", "-c", command}, timeoutSec);
        return new String[]{r[0], r[1],
                r[0].equals("0") ? "shell/ADB-grant" : "none"};
    }

    // ---------- Engine hooks ----------

    /**
     * Action executor for the integrator's Engine dispatch.
     * Handles "shizuku_shell" (param=command, param2=output variable;
     * Shizuku API first, then the fallback ladder, so existing macros
     * keep working) and "privileged_shell" (same params, ladder only
     * named differently for clarity in the picker).
     * Returns the result text, or null when the type is not ours.
     */
    public static String executeAction(Context ctx, String type, String param,
                                       String param2, Map<String, String> vars) {
        if (!ACTION_SHELL.equals(type) && !ACTION_PRIVILEGED.equals(type))
            return null;
        String cmd = param == null ? "" : param.trim();
        if (cmd.isEmpty()) return "Error: empty command";
        if (ACTION_SHELL.equals(type) && !isInstalled(ctx)
                && !binderAlive()) {
            // Preserve the old clear failure, but still try root/plain
            // so a macro authored for Shizuku can work on rooted phones.
            String[] r = runPrivilegedFallback(cmd, 30);
            if (!r[0].equals("0"))
                return "Shizuku not installed (install + start Shizuku, "
                        + "or use root_shell). Fallback: exit " + r[0]
                        + ": " + trunc(r[1], 400);
            storeOut(ctx, param2, vars, r[1]);
            return "Shizuku not installed; ran via " + r[2]
                    + " exit " + r[0] + ": " + trunc(r[1], 800);
        }
        String[] r = runPrivileged(ctx, cmd, 30);
        storeOut(ctx, param2, vars, r[1]);
        return "exit " + r[0] + " (via " + r[2] + ")"
                + (r[1].isEmpty() ? "" : ": " + trunc(r[1], 800));
    }

    private static void storeOut(Context ctx, String var,
                                 Map<String, String> vars, String value) {
        String v = var == null ? "" : var.trim();
        if (v.isEmpty()) return;
        Vars.set(ctx, v, value == null ? "" : value);
        if (vars != null) vars.put(v, value == null ? "" : value);
    }

    private static String trunc(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    /**
     * Constraint hook for "shizuku_state":
     * param running|stopped|installed|granted (empty = running).
     * "running" now means the real binder is alive, not the old
     * pidof/rish heuristic. Returns null for other constraint types.
     */
    public static Boolean evalConstraint(Context ctx, String type,
                                         String param) {
        if (!CONSTRAINT_STATE.equals(type)) return null;
        String p = param == null ? "" : param.trim().toLowerCase(
                java.util.Locale.US);
        switch (p) {
            case "installed": return isInstalled(ctx);
            case "stopped": return !binderAlive();
            case "granted": return hasPermission();
            case "ready": return isReady(ctx);
            case "running":
            default: return binderAlive();
        }
    }

    // ---------- status UI ----------

    /** Status dialog the integrator can hook from settings/wizard.
     *  Buttons adapt to state: request access / open Shizuku / test. */
    public static void showStatusDialog(final Activity a) {
        init(a);
        final Status s = status(a);
        AlertDialog.Builder b = new AlertDialog.Builder(a)
                .setTitle("Shizuku")
                .setMessage(s.summary)
                .setNegativeButton(V11.t(a, "Close", "بستن"), null);
        if (s.binderAlive && !s.permissionGranted) {
            b.setPositiveButton(
                    V11.t(a, "Request access", "درخواست دسترسی"),
                    (d, w) -> requestPermission(a, granted -> {
                        Toast.makeText(a, granted
                                ? V11.t(a, "Shizuku access granted",
                                        "دسترسی Shizuku داده شد")
                                : V11.t(a, "Shizuku access denied",
                                        "دسترسی Shizuku رد شد"),
                                Toast.LENGTH_LONG).show();
                        showStatusDialog(a);
                    }));
        } else if (s.ready()) {
            b.setPositiveButton(V11.t(a, "Test command", "تست دستور"),
                    (d, w) -> new Thread(() -> {
                        String[] r = runShellApi("id; getprop ro.build.version.release", 10);
                        a.runOnUiThread(() -> new AlertDialog.Builder(a)
                                .setTitle("Shizuku test")
                                .setMessage("exit " + r[0] + " via " + r[2]
                                        + "\n" + r[1])
                                .setPositiveButton("OK", null).show());
                    }, "mdauto-shizuku-test").start());
        }
        if (s.installed) {
            b.setNeutralButton(V11.t(a, "Open Shizuku", "باز کردن Shizuku"),
                    (d, w) -> openShizukuApp(a));
        }
        b.show();
    }

    /**
     * Translucent status activity (declare in manifest, see snippet)
     * so tiles/shortcuts/deep links can open the Shizuku screen
     * without going through MainActivity. Shows the same dialog and
     * finishes when it is dismissed.
     */
    public static class StatusActivity extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            init(this);
            Status s = status(this);
            AlertDialog.Builder b = new AlertDialog.Builder(this)
                    .setTitle("Shizuku")
                    .setMessage(s.summary)
                    .setOnDismissListener(d -> finish())
                    .setNegativeButton(V11.t(this, "Close", "بستن"), null);
            if (s.binderAlive && !s.permissionGranted) {
                b.setPositiveButton(
                        V11.t(this, "Request access", "درخواست دسترسی"),
                        (d, w) -> requestPermission(this, granted ->
                                Toast.makeText(this, granted
                                        ? "Shizuku access granted"
                                        : "Shizuku access denied",
                                        Toast.LENGTH_LONG).show()));
            }
            if (s.installed) {
                b.setNeutralButton(
                        V11.t(this, "Open Shizuku", "باز کردن Shizuku"),
                        (d, w) -> openShizukuApp(this));
            }
            b.show();
        }
    }
}
