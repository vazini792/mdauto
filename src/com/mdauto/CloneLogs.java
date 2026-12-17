package com.mdauto;

import android.app.NotificationManager;
import android.content.Context;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * MDAuto v26 per-clone logs, internet switch and data/cache clearing
 * (original MDAuto code).
 *
 * Logs live inside the clone's own directory
 * (files/virtual/clones/&lt;cloneId&gt;/logs/&lt;type&gt;.log) so they
 * survive restarts and clear-data, and are removed with the clone.
 * Types: general, network, crash, lifecycle, permission, storage,
 * notification. Entries are written by the virtual engine
 * ({@link VirtualClone}) at the points it actually observes: clone
 * load, activity/service/provider/receiver lifecycle, crashes,
 * permission checks through the clone context, isolated-storage
 * operations, notifications posted through the clone context, and
 * network traffic.
 *
 * Network logging + the per-clone internet switch are enforced with
 * a small local HTTP proxy inside the clone slot process: the
 * process-wide http/https proxy system properties point at it, so
 * HttpURLConnection / OkHttp / Retrofit traffic (which honours
 * the default ProxySelector) passes through it. Plain HTTP
 * requests and
 * responses are logged with method, URL, headers and a body
 * preview; HTTPS is logged as CONNECT host:port plus byte counts
 * (the payload stays encrypted end to end and is not readable).
 * When internet is switched off for the clone the proxy refuses
 * every connection. Honest limits: raw sockets, native code,
 * WebView and apps that set their own proxy / no-proxy bypass this
 * proxy, so they are neither logged nor blocked; there is no
 * system-level per-clone firewall inside the virtual space.
 */
public final class CloneLogs {
    private CloneLogs() {}

    public static final String GENERAL = "general";
    public static final String NETWORK = "network";
    public static final String CRASH = "crash";
    public static final String LIFECYCLE = "lifecycle";
    public static final String PERMISSION = "permission";
    public static final String STORAGE = "storage";
    public static final String NOTIFICATION = "notification";
    /** Opt-in very detailed per-event JSONL log (verbose.log). */
    public static final String VERBOSE = "verbose";
    /** Pseudo-type: merged view of every log type. */
    public static final String ALL = "all";

    public static final String[] TYPES = {ALL, GENERAL, VERBOSE,
            NETWORK, CRASH, LIFECYCLE, PERMISSION, STORAGE,
            NOTIFICATION};

    // v43 log-hang fix. Root cause of the v42 hang/close: every
    // proxy-observed event (checkPermission, provider, storage...)
    // was written synchronously on the caller's thread - often the
    // clone's main thread - with a file open/write/close per entry
    // under one global lock, trim() read the whole file into
    // memory, and the log page loaded + rendered the whole file in
    // one TextView (export concatenated all seven logs in memory).
    // Neither reference engine (DO / Multi Parallel) does verbose
    // per-event file logging on the hot path. Now: bounded async
    // queue + single batched writer thread, repeat aggregation,
    // per-type caps with streaming tail-trim, paged tail reads.
    private static final Object LOCK = new Object();

    /** Per-type file cap in bytes (total ~1.1 MB per clone). */
    static long capFor(String type) {
        if (PERMISSION.equals(type) || STORAGE.equals(type)
                || NOTIFICATION.equals(type)) return 64 * 1024;
        if (VERBOSE.equals(type)) return 16 * 1024 * 1024;
        if (LIFECYCLE.equals(type)) return 128 * 1024;
        return 256 * 1024; // general, network, crash
    }

    private static final int QUEUE_CAP = 1024;
    private static final int MAX_ENTRY_CHARS = 8192;
    private static final int MAX_CRASH_CHARS = 32768;
    private static final long REPEAT_WINDOW_MS = 10000;
    private static final java.util.concurrent.ArrayBlockingQueue<Entry>
            QUEUE = new java.util.concurrent.ArrayBlockingQueue<Entry>(
                    QUEUE_CAP);
    private static volatile boolean writerStarted;
    // file path -> generation (bumped on clear; queued entries of
    // an older generation are discarded instead of resurrecting
    // a just-cleared log)
    private static final java.util.Map<String, Integer> GENERATIONS =
            new java.util.HashMap<String, Integer>();
    // dropped-entry counters per file path, flushed as a summary
    private static final java.util.Map<String, Long> DROPPED =
            new java.util.HashMap<String, Long>();

    private static final class Entry {
        final File dir; final String type; final String message;
        final long time; final int generation;
        final java.util.concurrent.CountDownLatch barrier;
        Entry(File dir, String type, String message, int gen) {
            this.dir = dir; this.type = type;
            this.message = message; this.generation = gen;
            this.time = System.currentTimeMillis();
            this.barrier = null;
        }
        Entry(java.util.concurrent.CountDownLatch barrier) {
            this.dir = null; this.type = null; this.message = null;
            this.generation = 0; this.time = 0;
            this.barrier = barrier;
        }
        String path() {
            return new File(dir, type + ".log").getPath();
        }
    }

    private static int generationOf(String path) {
        synchronized (GENERATIONS) {
            Integer g = GENERATIONS.get(path);
            return g == null ? 0 : g.intValue();
        }
    }

    // Bound clone for this slot process (null in the main process).
    private static volatile String boundCloneId;
    private static volatile File boundDir;
    private static volatile boolean proxyStarted;
    private static volatile boolean proxyDecisionLogged;

    // ==================================================================
    // Log files
    // ==================================================================

    static File logDir(Context ctx, String cloneId) {
        return new File(VirtualClone.cloneDir(ctx, cloneId), "logs");
    }

    static File logFile(Context ctx, String cloneId, String type) {
        return new File(logDir(ctx, cloneId), type + ".log");
    }

    private static String stamp() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS",
                Locale.US).format(new Date());
    }

    /** Append one entry to a clone log (main or slot process). */
    public static void log(Context ctx, String cloneId, String type,
                           String message) {
        if (cloneId == null || message == null) return;
        File dir = ctx != null
                ? logDir(ctx, cloneId)
                : (boundDir != null && cloneId.equals(boundCloneId)
                        ? new File(boundDir, "logs") : null);
        if (dir == null) return;
        enqueue(dir, type, message);
    }

    /** Append to the bound clone's log from inside its slot process.
     *  Non-blocking: safe on the clone's main thread and inside
     *  permission/provider proxies. */
    public static void logBound(String type, String message) {
        if (boundCloneId == null || boundDir == null
                || message == null) return;
        enqueue(new File(boundDir, "logs"), type, message);
    }

    /** v33: synchronous (fsync) append. Used for crash/stage
     *  records that must survive the process dying in the very
     *  next instruction (native crash, system kill): a buffered
     *  or merely-closed write can be lost with the process. */
    public static void logSync(Context ctx, String cloneId,
                               String type, String message) {
        if (cloneId == null || message == null) return;
        File dir = ctx != null
                ? logDir(ctx, cloneId)
                : (boundDir != null && cloneId.equals(boundCloneId)
                        ? new File(boundDir, "logs") : null);
        if (dir == null) return;
        writeEntrySync(dir, type, message);
    }

    public static void logBoundSync(String type, String message) {
        if (boundCloneId == null || boundDir == null
                || message == null) return;
        writeEntrySync(new File(boundDir, "logs"), type, message);
    }

    public static String boundCloneId() { return boundCloneId; }

    // ==================================================================
    // Opt-in verbose (very detailed) clone log.
    //
    // Off by default per clone (it is large). When the user turns
    // it on in the clone menu / log page, a marker file
    // logs/verbose.enabled appears and every event the engine
    // boundary observes is appended live, one JSON object per
    // line, to logs/verbose.log (16 MB cap, tail-trimmed):
    // time, clone, slot process, source section, event type,
    // direction (in/out/local), origin APK file (base/split),
    // destination, full argument values and result/error, with
    // a safe per-value cap that records the real length.
    // Writing stays on the async writer thread, so the clone's
    // main thread never blocks on it.
    // ==================================================================

    private static volatile boolean boundVerbose;
    private static volatile long boundVerboseCheckedAt;
    private static volatile int boundSlot = -1;
    private static volatile String boundApk = "";
    private static volatile String boundOrigPkg = "";

    static void bindVerboseInfo(int slot, String origPkg,
                                java.util.List<String> apkPaths) {
        boundSlot = slot;
        boundOrigPkg = origPkg == null ? "" : origPkg;
        boundApk = apkPaths == null || apkPaths.isEmpty()
                ? "" : String.valueOf(apkPaths);
        boundVerboseCheckedAt = 0;
        refreshBoundVerbose();
    }

    private static void refreshBoundVerbose() {
        try {
            boundVerboseCheckedAt = System.currentTimeMillis();
            boundVerbose = boundDir != null && new File(
                    new File(boundDir, "logs"),
                    "verbose.enabled").exists();
        } catch (Throwable ignored) { boundVerbose = false; }
        if (boundVerbose) ensureProxyIfNeeded();
    }

    public static boolean verboseOn() {
        // Hot guest path (every Binder/provider/activity call):
        // pure volatile read, no clock, no file stat. The marker
        // is refreshed on the log writer thread (writerLoop,
        // 1 s poll) and at bind/toggle time, so live toggling
        // still lands within about a second without touching
        // guest timing or behavior when verbose is off.
        return boundVerbose;
    }

    public static boolean isVerboseEnabled(Context ctx,
                                           String cloneId) {
        return new File(logDir(ctx, cloneId),
                "verbose.enabled").exists();
    }

    public static void setVerboseEnabled(Context ctx,
            String cloneId, boolean on) {
        try {
            File dir = logDir(ctx, cloneId);
            if (!dir.exists()) dir.mkdirs();
            File marker = new File(dir, "verbose.enabled");
            if (on) {
                FileOutputStream out =
                        new FileOutputStream(marker, false);
                out.write(String.valueOf(
                        System.currentTimeMillis())
                        .getBytes("UTF-8"));
                out.close();
            } else if (marker.exists()) {
                marker.delete();
            }
            log(ctx, cloneId, GENERAL, "Verbose detailed log "
                    + (on ? "ON (logs/verbose.log, JSONL, "
                            + "16 MB cap)" : "OFF"));
            if (cloneId != null
                    && cloneId.equals(boundCloneId))
                refreshBoundVerbose();
        } catch (Throwable ignored) {}
    }

    private static String jsonEsc(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20)
                        sb.append(String.format(
                                Locale.US, "\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String capStr(String s, int max) {
        if (s == null) return "null";
        if (s.length() <= max) return s;
        return s.substring(0, max) + "...[len=" + s.length()
                + ", truncated]";
    }

    /** Full but safely capped description of one value. */
    public static String describe(Object v) {
        return describe(v, 0);
    }

    private static String describe(Object v, int depth) {
        try {
            if (v == null) return "null";
            if (v instanceof String)
                return "\"" + capStr((String) v, 4096) + "\"";
            if (v instanceof Number || v instanceof Boolean)
                return String.valueOf(v);
            if (v instanceof byte[]) {
                byte[] b = (byte[]) v;
                StringBuilder sb = new StringBuilder("bytes[");
                sb.append(b.length).append("]=");
                int n = Math.min(b.length, 512);
                for (int i = 0; i < n; i++)
                    sb.append(String.format(Locale.US, "%02x",
                            b[i] & 0xff));
                if (b.length > n) sb.append("...[truncated]");
                return sb.toString();
            }
            Class<?> cls = v.getClass();
            if (cls.isArray()) {
                int len = java.lang.reflect.Array.getLength(v);
                StringBuilder sb = new StringBuilder();
                sb.append(cls.getComponentType().getSimpleName())
                        .append('[').append(len).append("]{");
                int n = Math.min(len, 32);
                for (int i = 0; i < n; i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(depth > 2 ? "..."
                            : describe(java.lang.reflect.Array
                                    .get(v, i), depth + 1));
                }
                if (len > n) sb.append(", ...");
                return sb.append('}').toString();
            }
            if (v instanceof android.os.Bundle) {
                android.os.Bundle b = (android.os.Bundle) v;
                StringBuilder sb = new StringBuilder("Bundle{");
                boolean first = true;
                for (String k : b.keySet()) {
                    if (!first) sb.append(", ");
                    first = false;
                    Object val;
                    try { val = b.get(k); }
                    catch (Throwable e) { val = "<" + e + ">"; }
                    sb.append(k).append('=')
                            .append(depth > 2 ? "..."
                                    : describe(val, depth + 1));
                    if (sb.length() > 8192) {
                        sb.append(", ...[truncated]");
                        break;
                    }
                }
                return sb.append('}').toString();
            }
            if (v instanceof android.content.Intent) {
                android.content.Intent i =
                        (android.content.Intent) v;
                return "Intent{action=" + i.getAction()
                        + ", data=" + i.getData()
                        + ", type=" + i.getType()
                        + ", pkg=" + i.getPackage()
                        + ", comp=" + i.getComponent()
                        + ", cats=" + i.getCategories()
                        + ", flags=0x" + Integer.toHexString(
                                i.getFlags())
                        + ", extras=" + (i.getExtras() == null
                                ? "null"
                                : describe(i.getExtras(),
                                        depth + 1))
                        + "}";
            }
            if (v instanceof java.util.Map) {
                java.util.Map<?, ?> m = (java.util.Map<?, ?>) v;
                StringBuilder sb = new StringBuilder("Map{");
                int n = 0;
                for (java.util.Map.Entry<?, ?> en
                        : m.entrySet()) {
                    if (n++ > 0) sb.append(", ");
                    if (n > 32) { sb.append("..."); break; }
                    sb.append(describe(en.getKey(), depth + 1))
                            .append('=')
                            .append(depth > 2 ? "..."
                                    : describe(en.getValue(),
                                            depth + 1));
                }
                return sb.append('}').toString();
            }
            if (v instanceof java.util.Collection) {
                java.util.Collection<?> c =
                        (java.util.Collection<?>) v;
                StringBuilder sb = new StringBuilder();
                sb.append(cls.getSimpleName()).append('[')
                        .append(c.size()).append("]{");
                int n = 0;
                for (Object o : c) {
                    if (n++ > 0) sb.append(", ");
                    if (n > 32) { sb.append("..."); break; }
                    sb.append(depth > 2 ? "..."
                            : describe(o, depth + 1));
                }
                return sb.append('}').toString();
            }
            return cls.getName() + "("
                    + capStr(String.valueOf(v), 2048) + ")";
        } catch (Throwable e) {
            return "<describe failed: " + e + ">";
        }
    }

    public static String describeArgs(Object[] args) {
        if (args == null) return "[]";
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < args.length; i++) {
            if (i > 0) sb.append(", ");
            sb.append(describe(args[i]));
        }
        return sb.append(']').toString();
    }

    /**
     * One verbose event. direction: "out" (clone -> system /
     * external), "in" (system/external -> clone), "local"
     * (inside the engine). No-op unless the user enabled the
     * verbose log for this clone.
     */
    public static void verbose(String source, String event,
            String direction, String dest, String args,
            String result) {
        try { verboseImpl(source, event, direction, dest, args,
                result); } catch (Throwable ignored) {}
    }

    private static void verboseImpl(String source, String event,
            String direction, String dest, String args,
            String result) {
        if (!verboseOn() || boundDir == null) return;
        long now = System.currentTimeMillis();
        String line = "{\"t\":" + now
                + ",\"time\":\"" + new SimpleDateFormat(
                        "yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
                        .format(new Date(now)) + "\""
                + ",\"clone\":\"" + jsonEsc(boundCloneId) + "\""
                + ",\"origPkg\":\"" + jsonEsc(boundOrigPkg)
                + "\""
                + ",\"slot\":" + boundSlot
                + ",\"pid\":" + android.os.Process.myPid()
                + ",\"tid\":" + Thread.currentThread().getId()
                + ",\"thread\":\"" + jsonEsc(
                        Thread.currentThread().getName()) + "\""
                + ",\"source\":\"" + jsonEsc(source) + "\""
                + ",\"event\":\"" + jsonEsc(event) + "\""
                + ",\"dir\":\"" + jsonEsc(direction) + "\""
                + ",\"apk\":\"" + jsonEsc(boundApk) + "\""
                + ",\"dest\":\"" + jsonEsc(dest) + "\""
                + ",\"args\":\"" + jsonEsc(capStr(args, 16384))
                + "\""
                + ",\"result\":\""
                + jsonEsc(capStr(result, 16384)) + "\"}";
        enqueue(new File(boundDir, "logs"), VERBOSE, line);
    }

    // ==================================================================
    // v33 stage breadcrumb: last launch stage reached, persisted
    // synchronously so a silent process death (native crash /
    // system kill, no Java exception, no uncaught handler) still
    // leaves an exact "died between stage X and Y" record that
    // the host process reads back (VirtualClone death check).
    // File: logs/stage.txt = timeMillis|pid|state|stage
    // states: launching, running, resumed, destroyed, crashed,
    //         death-reported
    // ==================================================================

    private static void writeStageFile(File cloneDir, String state,
                                       String stage) {
        synchronized (LOCK) {
            try {
                File dir = new File(cloneDir, "logs");
                if (!dir.exists()) dir.mkdirs();
                FileOutputStream out = new FileOutputStream(
                        new File(dir, "stage.txt"), false);
                out.write((System.currentTimeMillis() + "|"
                        + android.os.Process.myPid() + "|"
                        + state + "|" + stage).getBytes("UTF-8"));
                out.flush();
                try { out.getFD().sync(); } catch (Throwable ignored) {}
                out.close();
            } catch (Throwable ignored) {}
        }
    }

    /** Record a launch stage from the host (main) process. */
    public static void stage(Context ctx, String cloneId,
                             String state, String stage) {
        if (cloneId == null) return;
        writeStageFile(VirtualClone.cloneDir(ctx, cloneId),
                state, stage);
        logSync(ctx, cloneId, GENERAL,
                "STAGE [" + state + "] " + stage);
    }

    /** Record a launch stage from inside the clone slot process:
     *  breadcrumb file + general log, both fsynced before the
     *  risky next step runs. */
    public static void stageBound(String state, String stage) {
        if (boundDir == null) return;
        writeStageFile(boundDir, state, stage);
        logBoundSync(GENERAL, "STAGE [" + state + "] " + stage
                + " (pid " + android.os.Process.myPid() + ")");
    }

    /** Fast stage record for hot lifecycle paths (activity
     *  create/resume/destroy on the clone main thread): the
     *  breadcrumb file is written without fsync and the log
     *  entry goes through the async writer. The synchronous
     *  stageBound remains for launch/crash steps that must
     *  survive an immediate process death. Two fsyncs per
     *  lifecycle event were a measurable jank source when the
     *  guest opens activities in quick succession. */
    public static void stageBoundFast(String state, String stage) {
        if (boundDir == null) return;
        // No file IO on the guest main thread: the breadcrumb
        // file is written by the log writer thread when it
        // processes this STAGE entry (see writerLoop). The
        // synchronous stageBound remains only for launch/crash
        // steps that must survive immediate process death.
        logBound(GENERAL, "STAGE [" + state + "] " + stage
                + " (pid " + android.os.Process.myPid() + ")");
    }

    /** {timeMillis, pid, state, stage} or null. */
    public static String[] readStage(Context ctx, String cloneId) {
        try {
            File f = new File(logDir(ctx, cloneId), "stage.txt");
            if (!f.exists()) return null;
            String[] parts = new String(readBytes(f), "UTF-8")
                    .trim().split("\\|", 4);
            return parts.length == 4 ? parts : null;
        } catch (Throwable e) {
            return null;
        }
    }

    public static void markStage(Context ctx, String cloneId,
                                 String state, String stage) {
        if (cloneId == null) return;
        writeStageFile(VirtualClone.cloneDir(ctx, cloneId),
                state, stage);
    }

    /**
     * v34: this uid's logcat (an app may read its own uid's log
     * lines without READ_LOGS; the slot process shares MDAuto's
     * uid), filtered by the dead process's pid and by time so the
     * tail is the clone death itself, not old host lines (the
     * v33 tail was useless old MDAuto lines). A line is kept when
     * its pid is the clone slot pid, or when it is at/after
     * sinceMillis and matches a crash/native pattern:
     * AndroidRuntime FATAL, DEBUG/tombstone backtraces, linker
     * dlopen failures, libc abort, SIGSEGV/SIGABRT/signal lines.
     * Best effort, capped to the last 120 kept lines.
     */
    public static String captureLogcatTail(String... needles) {
        return captureLogcatFiltered(-1, 0, needles);
    }

    public static String captureLogcatFiltered(int pid,
            long sinceMillis, String... needles) {
        StringBuilder out = new StringBuilder();
        try {
            // Include the crash buffer: native tombstones
            // (DEBUG backtraces) do not land in the main
            // buffer, so a SIGSEGV clone death showed only an
            // unrelated ConnectivityManager line in the
            // 2026-12-17 Telegraph log.
            Process proc = new ProcessBuilder("logcat", "-d",
                    "-b", "main", "-b", "crash", "-b", "system",
                    "-t", "8000", "-v", "threadtime")
                    .redirectErrorStream(true).start();
            java.io.BufferedReader reader =
                    new java.io.BufferedReader(
                            new java.io.InputStreamReader(
                                    proc.getInputStream(), "UTF-8"));
            java.util.List<String> kept =
                    new java.util.ArrayList<String>();
            String line;
            long now = System.currentTimeMillis();
            while ((line = reader.readLine()) != null) {
                int linePid = logcatPid(line);
                long lineTime = logcatTimeMillis(line, now);
                boolean fresh = sinceMillis <= 0
                        || lineTime < 0
                        || lineTime >= sinceMillis;
                boolean samePid = pid > 0 && linePid == pid;
                if (!samePid && !fresh) continue;
                String low = line.toLowerCase(Locale.US);
                boolean hit = samePid
                        || low.contains("fatal")
                        || low.contains("androidruntime")
                        || low.contains("sigsegv")
                        || low.contains("sigabrt")
                        || low.contains("fatal signal")
                        || low.contains("signal ")
                        || low.contains("tombstone")
                        || low.contains("backtrace")
                        || low.contains("abort")
                        || low.contains("linker")
                        || low.contains("dlopen")
                        || low.contains("unsatisfiedlink")
                        || low.contains("libc")
                        || low.contains(" debug ")
                        || low.contains("process:")
                        || low.contains("com.mdauto");
                if (!hit && needles != null)
                    for (String n : needles)
                        if (n != null && !n.isEmpty()
                                && line.contains(n)) {
                            hit = true;
                            break;
                        }
                if (hit) kept.add(line);
            }
            try { proc.waitFor(); } catch (Throwable ignored) {}
            // Priority lines first so the JNI abort message
            // survives the cap.
            for (String keptLine : kept) {
                String low = keptLine.toLowerCase(Locale.US);
                if (low.contains("jni detected")
                        || low.contains("abort")
                        || low.contains("fatal signal")
                        || low.contains("checkjni"))
                    out.append("PRIORITY: ").append(keptLine)
                            .append('\n');
            }
            int from = Math.max(0, kept.size() - 60);
            for (int i = from; i < kept.size(); i++) {
                if (out.length() > 7000) break;
                out.append(kept.get(i)).append('\n');
            }
        } catch (Throwable e) {
            return "(logcat capture failed: " + e + ")";
        }
        return out.length() == 0
                ? "(no crash-relevant logcat lines for pid " + pid
                        + " since " + sinceMillis + ")"
                : out.toString();
    }

    /** Pid field of a threadtime line
     *  ("MM-dd HH:mm:ss.SSS  pid  tid L tag: msg"), or -1. */
    private static int logcatPid(String line) {
        try {
            String[] parts = line.trim().split("\\s+", 6);
            if (parts.length < 5) return -1;
            return Integer.parseInt(parts[2]);
        } catch (Throwable e) {
            return -1;
        }
    }

    /** Epoch millis of a threadtime line (current year assumed;
     *  a stamp more than a day in the future is last year's),
     *  or -1 when unparseable. */
    private static long logcatTimeMillis(String line, long now) {
        try {
            if (line.length() < 18) return -1;
            java.util.Calendar cal =
                    java.util.Calendar.getInstance();
            int year = cal.get(java.util.Calendar.YEAR);
            cal.set(year,
                    Integer.parseInt(line.substring(0, 2)) - 1,
                    Integer.parseInt(line.substring(3, 5)),
                    Integer.parseInt(line.substring(6, 8)),
                    Integer.parseInt(line.substring(9, 11)),
                    Integer.parseInt(line.substring(12, 14)));
            cal.set(java.util.Calendar.MILLISECOND,
                    Integer.parseInt(line.substring(15, 18)));
            long t = cal.getTimeInMillis();
            if (t > now + 86400000L) {
                cal.set(java.util.Calendar.YEAR, year - 1);
                t = cal.getTimeInMillis();
            }
            return t;
        } catch (Throwable e) {
            return -1;
        }
    }

    public static boolean isBound(String cloneId) {
        return cloneId != null && cloneId.equals(boundCloneId);
    }

    // ==================================================================
    // v43 async batched writer with repeat aggregation
    // ==================================================================

    private static String truncateEntry(String type, String message) {
        int max = VERBOSE.equals(type) ? 65536
                : CRASH.equals(type)
                ? MAX_CRASH_CHARS : MAX_ENTRY_CHARS;
        if (message.length() <= max) return message;
        return message.substring(0, max)
                + "\n... [truncated " + (message.length() - max)
                + " chars by MDAuto log cap]";
    }

    private static void enqueue(File dir, String type,
                                String message) {
        ensureWriter();
        String path = new File(dir, type + ".log").getPath();
        Entry e = new Entry(dir, type,
                truncateEntry(type, message), generationOf(path));
        if (!QUEUE.offer(e)) {
            // Never block the clone: count and summarize later.
            synchronized (DROPPED) {
                Long n = DROPPED.get(path);
                DROPPED.put(path, n == null ? 1L : n + 1);
            }
        }
    }

    private static void ensureWriter() {
        if (writerStarted) return;
        synchronized (CloneLogs.class) {
            if (writerStarted) return;
            writerStarted = true;
            Thread t = new Thread(new Runnable() {
                @Override public void run() { writerLoop(); }
            }, "vclone-log-writer");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY + 1);
            t.start();
        }
    }

    /** Aggregation state for one repeated message template. */
    private static final class Repeat {
        final File dir; final String type; final String sample;
        final int generation;
        long count; long firstTime; long lastTime;
        Repeat(Entry e) {
            dir = e.dir; type = e.type; sample = e.message;
            generation = e.generation;
            count = 1; firstTime = lastTime = e.time;
        }
    }

    /** Digit runs collapsed so "provider query uri/123" repeats
     *  aggregate with "uri/456" instead of flooding the file. */
    private static String templateOf(String message) {
        String head = message.length() > 240
                ? message.substring(0, 240) : message;
        return head.replaceAll("[0-9]+", "#");
    }

    private static void writerLoop() {
        java.util.Map<String, Repeat> repeats =
                new java.util.LinkedHashMap<String, Repeat>();
        java.util.List<Entry> batch =
                new java.util.ArrayList<Entry>();
        while (true) {
            try {
                Entry first = QUEUE.poll(1000,
                        java.util.concurrent.TimeUnit.MILLISECONDS);
                if (boundDir != null
                        && System.currentTimeMillis()
                                - boundVerboseCheckedAt > 1000)
                    refreshBoundVerbose();
                batch.clear();
                if (first != null) {
                    batch.add(first);
                    QUEUE.drainTo(batch, 255);
                }
                long now = System.currentTimeMillis();
                for (Entry e : batch) {
                    if (e.barrier != null) {
                        flushRepeats(repeats, true);
                        flushDropped();
                        e.barrier.countDown();
                        continue;
                    }
                    if (e.generation != generationOf(e.path()))
                        continue;
                    if (GENERAL.equals(e.type)
                            && e.message.startsWith("STAGE [")
                            && e.dir != null) {
                        // Breadcrumb off the guest main thread.
                        try {
                            int close = e.message.indexOf(']');
                            String state = close > 7
                                    ? e.message.substring(7, close)
                                    : "";
                            String stage = close >= 0
                                    ? e.message.substring(
                                            close + 2) : e.message;
                            // e.dir is already the clone logs
                            // directory (see logBound/enqueue).
                            // Appending "logs" again wrote the
                            // breadcrumb to logs/logs/stage.txt
                            // while the host read logs/stage.txt,
                            // so death reports kept the host
                            // launch-requested stage and pid.
                            File dir = e.dir;
                            if (!dir.exists()) dir.mkdirs();
                            FileOutputStream out =
                                    new FileOutputStream(new File(
                                            dir, "stage.txt"), false);
                            out.write((e.time + "|"
                                    + android.os.Process.myPid()
                                    + "|" + state + "|" + stage)
                                    .getBytes("UTF-8"));
                            out.close();
                        } catch (Throwable ignored) {}
                    }
                    if (VERBOSE.equals(e.type)) {
                        appendEntries(e.dir, e.type,
                                java.util.Collections.singletonList(
                                        e.message + "\n"));
                        continue;
                    }
                    String key = e.path() + "|" + templateOf(e.message);
                    Repeat r = repeats.get(key);
                    if (r != null && now - r.lastTime
                            <= REPEAT_WINDOW_MS) {
                        r.count++;
                        r.lastTime = e.time;
                        continue;
                    }
                    if (r != null) flushRepeat(r);
                    repeats.put(key, new Repeat(e));
                    appendEntries(e.dir, e.type,
                            java.util.Collections.singletonList(
                                    format(e.time, e.type,
                                            e.message)));
                    if (repeats.size() > 256) {
                        // Bound memory: flush oldest summaries.
                        java.util.Iterator<java.util.Map.Entry<
                                String, Repeat>> it =
                                repeats.entrySet().iterator();
                        while (repeats.size() > 192 && it.hasNext()) {
                            flushRepeat(it.next().getValue());
                            it.remove();
                        }
                    }
                }
                // Expire quiet repeats so counts land in the file.
                java.util.Iterator<java.util.Map.Entry<String,
                        Repeat>> it = repeats.entrySet().iterator();
                while (it.hasNext()) {
                    Repeat r = it.next().getValue();
                    if (now - r.lastTime > REPEAT_WINDOW_MS) {
                        flushRepeat(r);
                        it.remove();
                    }
                }
                if (first == null) flushDropped();
            } catch (Throwable ignored) {
                // The writer must never die: a dead writer would
                // silently fill the queue and lose every log.
            }
        }
    }

    private static void flushRepeats(
            java.util.Map<String, Repeat> repeats, boolean all) {
        for (Repeat r : repeats.values()) flushRepeat(r);
        if (all) repeats.clear();
    }

    private static void flushRepeat(Repeat r) {
        if (r.count <= 1) return;
        String path = new File(r.dir, r.type + ".log").getPath();
        if (r.generation != generationOf(path)) return;
        long secs = Math.max(1, (r.lastTime - r.firstTime) / 1000);
        String sample = r.sample.length() > 200
                ? r.sample.substring(0, 200) + "..." : r.sample;
        appendEntries(r.dir, r.type,
                java.util.Collections.singletonList(
                        format(r.lastTime, r.type,
                                "[repeated x" + r.count + " in ~"
                                + secs + "s, aggregated] "
                                + sample.replace('\n', ' '))));
        r.count = 1;
    }

    private static void flushDropped() {
        java.util.Map<String, Long> copy;
        synchronized (DROPPED) {
            if (DROPPED.isEmpty()) return;
            copy = new java.util.HashMap<String, Long>(DROPPED);
            DROPPED.clear();
        }
        for (java.util.Map.Entry<String, Long> en
                : copy.entrySet()) {
            File f = new File(en.getKey());
            String name = f.getName();
            String type = name.endsWith(".log")
                    ? name.substring(0, name.length() - 4) : name;
            appendEntries(f.getParentFile(), type,
                    java.util.Collections.singletonList(
                            format(System.currentTimeMillis(), type,
                                    "[log flood guard: "
                                    + en.getValue()
                                    + " entries dropped while the"
                                    + " queue was full]")));
        }
    }

    private static String format(long time, String type,
                                 String message) {
        String stamp = new SimpleDateFormat(
                "yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
                .format(new Date(time));
        StringBuilder sb = new StringBuilder(
                message.length() + 40);
        sb.append(stamp).append(" [").append(type).append("] ");
        int nl = message.indexOf('\n');
        if (nl < 0) {
            sb.append(message).append('\n');
        } else {
            sb.append(message.substring(0, nl)).append('\n');
            int from = nl + 1;
            while (from <= message.length()) {
                int next = message.indexOf('\n', from);
                if (next < 0) next = message.length();
                sb.append("    ")
                        .append(message, from, next).append('\n');
                if (next == message.length()) break;
                from = next + 1;
            }
        }
        return sb.toString();
    }

    /** Append formatted entries to one log file (writer thread /
     *  sync path only), streaming-trimming to the cap first. */
    private static void appendEntries(File dir, String type,
            java.util.List<String> formatted) {
        synchronized (LOCK) {
            try {
                if (!dir.exists()) dir.mkdirs();
                File file = new File(dir, type + ".log");
                long cap = capFor(type);
                if (file.exists() && file.length() > cap)
                    trimTo(file, cap / 2);
                FileOutputStream out =
                        new FileOutputStream(file, true);
                for (String line : formatted)
                    out.write(line.getBytes("UTF-8"));
                out.close();
            } catch (Throwable ignored) {}
        }
    }

    /** Synchronous fsynced append for crash/stage records.
     *  Flushes the async queue first so ordering is preserved. */
    private static void writeEntrySync(File dir, String type,
                                       String message) {
        ensureWriter();
        java.util.concurrent.CountDownLatch barrier =
                new java.util.concurrent.CountDownLatch(1);
        if (QUEUE.offer(new Entry(barrier))) {
            try {
                barrier.await(50,
                        java.util.concurrent.TimeUnit.MILLISECONDS);
            } catch (Throwable ignored) {}
        }
        synchronized (LOCK) {
            try {
                if (!dir.exists()) dir.mkdirs();
                File file = new File(dir, type + ".log");
                long cap = capFor(type);
                if (file.exists() && file.length() > cap)
                    trimTo(file, cap / 2);
                FileOutputStream out =
                        new FileOutputStream(file, true);
                out.write(format(System.currentTimeMillis(), type,
                        truncateEntry(type, message))
                        .getBytes("UTF-8"));
                out.flush();
                try { out.getFD().sync(); }
                catch (Throwable ignored) {}
                out.close();
            } catch (Throwable ignored) {}
        }
    }

    /** Keep only the last keepBytes of file, streaming in 8 KB
     *  chunks via a temp file + rename. Never loads the file
     *  into memory, so an oversized legacy log is safe. */
    private static void trimTo(File file, long keepBytes) {
        File tmp = new File(file.getParentFile(),
                file.getName() + ".trim");
        try {
            long len = file.length();
            if (len <= keepBytes) return;
            java.io.RandomAccessFile in =
                    new java.io.RandomAccessFile(file, "r");
            long start = len - keepBytes;
            in.seek(start);
            // Align to the next line boundary.
            int c;
            while (start < len && (c = in.read()) != -1) {
                start++;
                if (c == '\n') break;
            }
            in.seek(start);
            FileOutputStream out = new FileOutputStream(tmp, false);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.close();
            in.close();
            if (!tmp.renameTo(file)) {
                // Fallback: copy back streaming, then delete tmp.
                FileInputStream tin = new FileInputStream(tmp);
                FileOutputStream fout =
                        new FileOutputStream(file, false);
                while ((n = tin.read(buf)) > 0)
                    fout.write(buf, 0, n);
                fout.close();
                tin.close();
                tmp.delete();
            }
        } catch (Throwable ignored) {
            try { tmp.delete(); } catch (Throwable ignored2) {}
        }
    }

    /**
     * Migrate/sanitize existing logs: stream-trim every type
     * that exceeds its cap (e.g. huge v42 logs) down to half the
     * cap. Safe to call repeatedly; call off the main thread.
     * Returns total bytes removed.
     */
    public static long sanitizeAll(Context ctx, String cloneId) {
        long removed = 0;
        synchronized (LOCK) {
            for (String type : TYPES) {
                File f = logFile(ctx, cloneId, type);
                long cap = capFor(type);
                if (f.exists() && f.length() > cap) {
                    long before = f.length();
                    trimTo(f, cap / 2);
                    removed += Math.max(0, before - f.length());
                }
            }
        }
        return removed;
    }

    private static byte[] readBytes(File file) throws Exception {
        // Only for small flag/stage files; log reads use readPage.
        FileInputStream in = new FileInputStream(file);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        long total = 0;
        while ((n = in.read(buf)) > 0) {
            total += n;
            if (total > 1024 * 1024) break;
            out.write(buf, 0, n);
        }
        in.close();
        return out.toByteArray();
    }

    /** One bounded page of a log file. */
    public static final class Page {
        public final String text;
        public final long startOffset; // byte offset of text start
        public final long fileSize;
        public final boolean hasOlder;
        Page(String text, long startOffset, long fileSize) {
            this.text = text;
            this.startOffset = startOffset;
            this.fileSize = fileSize;
            this.hasOlder = startOffset > 0;
        }
    }

    public static final int PAGE_BYTES = 48 * 1024;
    public static final int PAGE_LINES = 300;

    /**
     * Read at most PAGE_BYTES / PAGE_LINES ending at endOffset
     * (endOffset &lt;= 0 means end of file). Bounded memory and
     * bounded TextView size no matter how large the file is.
     */
    public static Page readPage(Context ctx, String cloneId,
                                String type, long endOffset) {
        if (ALL.equals(type)) {
            // Merged "all logs" view: newest tail of every type,
            // labelled by section. General stays its own type.
            StringBuilder sb = new StringBuilder();
            long total = 0;
            for (String t : TYPES) {
                if (ALL.equals(t)) continue;
                Page pg = readPage(ctx, cloneId, t, 0);
                total += pg.fileSize;
                sb.append("\n===== ").append(t)
                        .append(" =====\n");
                sb.append(pg.text.isEmpty()
                        ? "(empty)\n" : pg.text);
            }
            return new Page(sb.toString(), 0, total);
        }
        File file = logFile(ctx, cloneId, type);
        if (!file.exists()) return new Page("", 0, 0);
        long size = file.length();
        long end = endOffset <= 0 || endOffset > size
                ? size : endOffset;
        long start = Math.max(0, end - PAGE_BYTES);
        try {
            java.io.RandomAccessFile in =
                    new java.io.RandomAccessFile(file, "r");
            in.seek(start);
            if (start > 0) {
                int c;
                while (start < end && (c = in.read()) != -1) {
                    start++;
                    if (c == '\n') break;
                }
                in.seek(start);
            }
            int len = (int) Math.min(end - start, PAGE_BYTES);
            byte[] data = new byte[len];
            in.readFully(data);
            in.close();
            String text = new String(data, "UTF-8");
            // Cap rendered lines, keeping the newest ones.
            int lines = 0;
            for (int i = text.length() - 1; i >= 0; i--) {
                if (text.charAt(i) == '\n' && ++lines > PAGE_LINES) {
                    text = text.substring(i + 1);
                    break;
                }
            }
            return new Page(text, start, size);
        } catch (Throwable e) {
            return new Page("", 0, size);
        }
    }

    /**
     * Streamed search: scans the file line by line keeping only
     * the last PAGE_LINES matches. Bounded memory; call off the
     * main thread.
     */
    public static Page search(Context ctx, String cloneId,
                              String type, String queryLower) {
        if (ALL.equals(type)) {
            StringBuilder all = new StringBuilder();
            long total = 0;
            for (String t : TYPES) {
                if (ALL.equals(t)) continue;
                Page pg = search(ctx, cloneId, t, queryLower);
                total += pg.fileSize;
                if (!pg.text.isEmpty())
                    all.append("\n===== ").append(t)
                            .append(" =====\n").append(pg.text);
            }
            return new Page(all.toString(), 0, total);
        }
        File file = logFile(ctx, cloneId, type);
        if (!file.exists() || queryLower == null
                || queryLower.isEmpty())
            return readPage(ctx, cloneId, type, 0);
        long size = file.length();
        java.util.ArrayDeque<String> kept =
                new java.util.ArrayDeque<String>();
        try {
            java.io.BufferedReader reader =
                    new java.io.BufferedReader(
                            new java.io.InputStreamReader(
                                    new FileInputStream(file),
                                    "UTF-8"), 8192);
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.length() > 4096)
                    line = line.substring(0, 4096);
                if (line.toLowerCase(Locale.US)
                        .contains(queryLower)) {
                    kept.addLast(line);
                    if (kept.size() > PAGE_LINES)
                        kept.removeFirst();
                }
            }
            reader.close();
        } catch (Throwable ignored) {}
        StringBuilder sb = new StringBuilder();
        for (String line : kept) sb.append(line).append('\n');
        return new Page(sb.toString(), 0, size);
    }

    /** Bounded tail read (compat); never the whole huge file. */
    public static String read(Context ctx, String cloneId,
                              String type) {
        return readPage(ctx, cloneId, type, 0).text;
    }

    public static long size(Context ctx, String cloneId, String type) {
        if (ALL.equals(type)) {
            long total = 0;
            for (String t : TYPES)
                if (!ALL.equals(t)) total += size(ctx, cloneId, t);
            return total;
        }
        File file = logFile(ctx, cloneId, type);
        return file.exists() ? file.length() : 0;
    }

    public static void clear(Context ctx, String cloneId,
                             String type) {
        File file = logFile(ctx, cloneId, type);
        synchronized (GENERATIONS) {
            Integer g = GENERATIONS.get(file.getPath());
            GENERATIONS.put(file.getPath(),
                    g == null ? 1 : g + 1);
        }
        synchronized (LOCK) {
            try { file.delete(); } catch (Throwable ignored) {}
        }
    }

    public static void clearAll(Context ctx, String cloneId) {
        for (String type : TYPES)
            if (!ALL.equals(type)) clear(ctx, cloneId, type);
    }

    /**
     * Streamed export: writes all log types to outFile in 8 KB
     * chunks without holding them in memory. Returns bytes
     * written, or -1 on failure. Call off the main thread.
     */
    public static long exportToFile(Context ctx, String cloneId,
                                    String label, File outFile) {
        try {
            File parent = outFile.getParentFile();
            if (parent != null && !parent.exists())
                parent.mkdirs();
            java.io.BufferedOutputStream out =
                    new java.io.BufferedOutputStream(
                            new FileOutputStream(outFile, false));
            StringBuilder head = new StringBuilder();
            head.append("MDAuto clone logs / لاگ‌های کلون\n");
            head.append("Clone: ").append(label).append("\n");
            head.append("Exported: ").append(stamp()).append("\n");
            head.append("Internet: ")
                    .append(isInternetEnabled(ctx, cloneId)
                            ? "on" : "off").append("\n");
            out.write(head.toString().getBytes("UTF-8"));
            byte[] buf = new byte[8192];
            for (String type : TYPES) {
                if (ALL.equals(type)) continue;
                out.write(("\n===== " + type + " =====\n")
                        .getBytes("UTF-8"));
                File f = logFile(ctx, cloneId, type);
                if (!f.exists() || f.length() == 0) {
                    out.write("(empty)\n".getBytes("UTF-8"));
                    continue;
                }
                FileInputStream in = new FileInputStream(f);
                int n;
                while ((n = in.read(buf)) > 0)
                    out.write(buf, 0, n);
                in.close();
            }
            out.flush();
            out.close();
            return outFile.length();
        } catch (Throwable e) {
            return -1;
        }
    }

    // ==================================================================
    // Per-clone internet switch (flag file read by the slot proxy)
    // ==================================================================

    private static File internetFile(File cloneDir) {
        return new File(cloneDir, "internet.txt");
    }

    public static boolean isInternetEnabled(Context ctx,
                                            String cloneId) {
        return internetEnabledIn(VirtualClone.cloneDir(ctx, cloneId));
    }

    static boolean internetEnabledIn(File cloneDir) {
        try {
            File f = internetFile(cloneDir);
            if (!f.exists()) return true;
            String s = new String(readBytes(f), "UTF-8").trim();
            return !"off".equalsIgnoreCase(s);
        } catch (Exception e) {
            return true;
        }
    }

    public static void setInternetEnabled(Context ctx, String cloneId,
                                          boolean enabled) {
        try {
            File dir = VirtualClone.cloneDir(ctx, cloneId);
            if (!dir.exists()) dir.mkdirs();
            FileOutputStream out =
                    new FileOutputStream(internetFile(dir), false);
            out.write((enabled ? "on" : "off").getBytes("UTF-8"));
            out.close();
        } catch (Throwable ignored) {}
        log(ctx, cloneId, GENERAL, "Internet switched "
                + (enabled ? "ON" : "OFF") + " for this clone");
        log(ctx, cloneId, NETWORK, "Internet switched "
                + (enabled ? "ON" : "OFF")
                + " (proxy-enforced for HttpURLConnection/OkHttp; "
                + "raw sockets/native/WebView bypass)");
    }

    // ==================================================================
    // Clear data / clear cache
    // ==================================================================

    private static long dirSize(File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return f.length();
        long total = 0;
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) total += dirSize(k);
        return total;
    }

    private static File externalBase(Context ctx, String cloneId) {
        try {
            File ext = ctx.getExternalFilesDir(null);
            if (ext == null || ext.getParentFile() == null) return null;
            return new File(new File(ext.getParentFile(), "virtual"),
                    VirtualClone.sanitize(cloneId));
        } catch (Throwable e) {
            return null;
        }
    }

    private static File webViewDir(Context ctx, String cloneId) {
        try {
            return new File(ctx.getDataDir(),
                    "app_webview_vclone_"
                            + VirtualClone.sanitize(cloneId));
        } catch (Throwable e) {
            return null;
        }
    }

    /** Bytes of clone user data (everything except the virtual APK,
     *  native libs, logs and identity files). */
    public static long dataSize(Context ctx, String cloneId) {
        File dir = VirtualClone.cloneDir(ctx, cloneId);
        long total = 0;
        File[] kids = dir.listFiles();
        if (kids != null) for (File k : kids) {
            String name = k.getName();
            if (name.equals("apk") || name.equals("lib")
                    || name.equals("logs") || name.equals("icon.png")
                    || name.equals("meta.json")
                    || name.equals("internet.txt")) continue;
            total += dirSize(k);
        }
        total += dirSize(externalBase(ctx, cloneId));
        total += dirSize(webViewDir(ctx, cloneId));
        return total;
    }

    public static long cacheSize(Context ctx, String cloneId) {
        File dir = VirtualClone.cloneDir(ctx, cloneId);
        long total = dirSize(new File(dir, "cache"))
                + dirSize(new File(dir, "code_cache"));
        File ext = externalBase(ctx, cloneId);
        if (ext != null) total += dirSize(new File(ext, "cache"));
        File wv = webViewDir(ctx, cloneId);
        if (wv != null) {
            total += dirSize(new File(wv, "Cache"));
            total += dirSize(new File(wv, "Code Cache"));
        }
        return total;
    }

    /** Delete clone user data, keeping the virtual install, logs,
     *  icon and internet setting. Returns bytes freed. */
    public static long clearData(Context ctx, String cloneId) {
        long before = dataSize(ctx, cloneId);
        File dir = VirtualClone.cloneDir(ctx, cloneId);
        File[] kids = dir.listFiles();
        if (kids != null) for (File k : kids) {
            String name = k.getName();
            if (name.equals("apk") || name.equals("lib")
                    || name.equals("logs") || name.equals("icon.png")
                    || name.equals("meta.json")
                    || name.equals("internet.txt")) continue;
            VirtualClone.deleteRecursively(k);
        }
        File ext = externalBase(ctx, cloneId);
        if (ext != null) VirtualClone.deleteRecursively(ext);
        File wv = webViewDir(ctx, cloneId);
        if (wv != null) VirtualClone.deleteRecursively(wv);
        long freed = Math.max(0, before - dataSize(ctx, cloneId));
        log(ctx, cloneId, STORAGE, "Clone data cleared ("
                + freed + " bytes freed); virtual install and logs "
                + "kept");
        log(ctx, cloneId, GENERAL, "Clone data cleared ("
                + freed + " bytes freed)");
        return freed;
    }

    /** Delete clone caches only. Returns bytes freed. */
    public static long clearCache(Context ctx, String cloneId) {
        long before = cacheSize(ctx, cloneId);
        File dir = VirtualClone.cloneDir(ctx, cloneId);
        VirtualClone.deleteRecursively(new File(dir, "cache"));
        VirtualClone.deleteRecursively(new File(dir, "code_cache"));
        File ext = externalBase(ctx, cloneId);
        if (ext != null)
            VirtualClone.deleteRecursively(new File(ext, "cache"));
        File wv = webViewDir(ctx, cloneId);
        if (wv != null) {
            VirtualClone.deleteRecursively(new File(wv, "Cache"));
            VirtualClone.deleteRecursively(new File(wv, "Code Cache"));
        }
        long freed = Math.max(0, before - cacheSize(ctx, cloneId));
        log(ctx, cloneId, STORAGE, "Clone cache cleared ("
                + freed + " bytes freed)");
        return freed;
    }

    // ==================================================================
    // Slot-process binding + local logging / blocking proxy
    // ==================================================================

    /**
     * Called by the virtual engine when a clone is loaded in its
     * slot process: remember the clone for logBound(), start the
     * local proxy and point this process's http/https proxy
     * properties at it. No-op after the first successful start.
     */
    static synchronized void bindCloneProcess(final Context ctx,
                                              final String cloneId) {
        boundCloneId = cloneId;
        boundDir = VirtualClone.cloneDir(ctx, cloneId);
        // v43: shrink any oversized legacy logs off-thread so a
        // huge v42 log can never hang the clone or the log page.
        new Thread(new Runnable() {
            @Override public void run() {
                try { sanitizeAll(ctx, cloneId); }
                catch (Throwable ignored) {}
            }
        }, "vclone-log-sanitize").start();
        refreshBoundVerbose();
        ensureProxyIfNeeded();
    }

    /**
     * The local proxy changes the guest's observable network
     * environment (http.proxyHost=127.0.0.1). It is only needed
     * to enforce internet-off or to observe network traffic in
     * verbose mode; with internet on and verbose off the guest
     * keeps its direct network, exactly like the original app.
     */
    private static synchronized void ensureProxyIfNeeded() {
        if (proxyStarted || boundDir == null) return;
        if (boundVerbose || !internetEnabledIn(boundDir))
            startProxyLocked();
        else if (!proxyDecisionLogged) {
            proxyDecisionLogged = true;
            logBound(NETWORK, "Local clone proxy not started: "
                    + "internet ON and verbose OFF, guest network "
                    + "is direct");
        }
    }

    /** Caller holds the CloneLogs class lock. */
    private static void startProxyLocked() {
        if (proxyStarted) return;
        try {
            final ServerSocket server = new ServerSocket();
            server.bind(new InetSocketAddress(
                    InetAddress.getByName("127.0.0.1"), 0));
            int port = server.getLocalPort();
            System.setProperty("http.proxyHost", "127.0.0.1");
            System.setProperty("http.proxyPort",
                    String.valueOf(port));
            System.setProperty("https.proxyHost", "127.0.0.1");
            System.setProperty("https.proxyPort",
                    String.valueOf(port));
            System.setProperty("http.nonProxyHosts",
                    "localhost|127.*|[::1]");
            System.setProperty("https.nonProxyHosts",
                    "localhost|127.*|[::1]");
            proxyStarted = true;
            Thread accept = new Thread(() -> {
                while (true) {
                    try {
                        final Socket client = server.accept();
                        Thread worker = new Thread(
                                () -> handleProxy(client),
                                "vclone-proxy-conn");
                        worker.setDaemon(true);
                        worker.start();
                    } catch (Throwable e) {
                        return;
                    }
                }
            }, "vclone-proxy");
            accept.setDaemon(true);
            accept.start();
            logBound(NETWORK, "Local clone proxy started on "
                    + "127.0.0.1:" + port + "; internet is "
                    + (internetEnabledIn(boundDir) ? "ON" : "OFF")
                    + " for this clone");
        } catch (Throwable e) {
            logBound(NETWORK, "Local clone proxy could not start: "
                    + e + " (network logging/blocking unavailable "
                    + "in this process)");
        }
    }

    private static void handleProxy(Socket client) {
        long started = System.currentTimeMillis();
        Socket upstream = null;
        try {
            client.setSoTimeout(30000);
            BufferedInputStream cin = new BufferedInputStream(
                    client.getInputStream());
            String header = readHeader(cin);
            if (header == null || header.isEmpty()) {
                client.close();
                return;
            }
            String[] lines = header.split("\r\n|\n");
            String requestLine = lines.length > 0 ? lines[0] : "";
            String[] parts = requestLine.split(" ");
            String method = parts.length > 0 ? parts[0] : "?";
            String target = parts.length > 1 ? parts[1] : "?";
            boolean enabled = boundDir == null
                    || internetEnabledIn(boundDir);
            if (!enabled) {
                logBound(NETWORK, "BLOCKED (internet off) "
                        + method + " " + target);
                OutputStream out = client.getOutputStream();
                out.write(("HTTP/1.1 403 Forbidden\r\n"
                        + "Content-Length: 0\r\n"
                        + "Connection: close\r\n\r\n")
                        .getBytes("UTF-8"));
                out.flush();
                client.close();
                return;
            }
            if ("CONNECT".equalsIgnoreCase(method)) {
                String host = target;
                int port = 443;
                int colon = target.lastIndexOf(':');
                if (colon > 0) {
                    host = target.substring(0, colon);
                    try {
                        port = Integer.parseInt(
                                target.substring(colon + 1));
                    } catch (Exception ignored) {}
                }
                logBound(NETWORK, "CONNECT " + host + ":" + port
                        + " (HTTPS tunnel; payload encrypted)");
                if (verboseOn())
                verbose("network", "CONNECT", "out",
                        host + ":" + port, header,
                        "https tunnel, payload encrypted");
                upstream = connectUpstream(host, port);
                OutputStream cout = client.getOutputStream();
                cout.write(("HTTP/1.1 200 Connection Established"
                        + "\r\n\r\n").getBytes("UTF-8"));
                cout.flush();
                long[] counts = relay(client, cin, upstream,
                        null, null);
                logBound(NETWORK, "CONNECT " + host + ":" + port
                        + " closed: sent " + counts[0]
                        + " bytes, received " + counts[1]
                        + " bytes, " + (System.currentTimeMillis()
                                - started) + " ms");
            } else {
                // Plain HTTP absolute-URI request.
                String host = headerValue(lines, "Host");
                int port = 80;
                String path = target;
                String authority = null;
                int scheme = target.indexOf("://");
                if (scheme > 0) {
                    String rest = target.substring(scheme + 3);
                    int slash = rest.indexOf('/');
                    authority = slash >= 0
                            ? rest.substring(0, slash) : rest;
                    path = slash >= 0 ? rest.substring(slash) : "/";
                }
                if (authority != null && !authority.isEmpty())
                    host = authority;
                if (host != null) {
                    int colon = host.lastIndexOf(':');
                    if (colon > 0) {
                        try {
                            port = Integer.parseInt(
                                    host.substring(colon + 1));
                            host = host.substring(0, colon);
                        } catch (Exception ignored) {}
                    }
                }
                if (host == null || host.isEmpty()) {
                    client.close();
                    return;
                }
                StringBuilder reqLog = new StringBuilder();
                reqLog.append(method).append(' ').append(target);
                for (int i = 1; i < lines.length; i++)
                    if (!lines[i].isEmpty())
                        reqLog.append("\n  ").append(lines[i]);
                logBound(NETWORK, "REQUEST " + reqLog);
                if (verboseOn())
                verbose("network", "HTTP " + method, "out",
                        target, reqLog.toString(), "");
                upstream = connectUpstream(host, port);
                OutputStream uout = upstream.getOutputStream();
                StringBuilder forward = new StringBuilder();
                forward.append(method).append(' ').append(path)
                        .append(" HTTP/1.1\r\n");
                for (int i = 1; i < lines.length; i++) {
                    String line = lines[i];
                    if (line.isEmpty()) continue;
                    String lower = line.toLowerCase(Locale.US);
                    if (lower.startsWith("proxy-connection:")
                            || lower.startsWith("connection:"))
                        continue;
                    forward.append(line).append("\r\n");
                }
                forward.append("Connection: close\r\n\r\n");
                uout.write(forward.toString().getBytes("UTF-8"));
                uout.flush();
                ByteArrayOutputStream reqBody =
                        new ByteArrayOutputStream();
                ByteArrayOutputStream respHead =
                        new ByteArrayOutputStream();
                long[] counts = relay(client, cin, upstream,
                        reqBody, respHead);
                if (reqBody.size() > 0)
                    logBound(NETWORK, "REQUEST BODY " + method
                            + " " + target + " (" + counts[0]
                            + " bytes):\n" + preview(reqBody));
                if (verboseOn())
                verbose("network", "HTTP response", "in",
                        target, preview(respHead),
                        "sent=" + counts[0] + " received="
                                + counts[1] + " durMs="
                                + (System.currentTimeMillis()
                                        - started)
                                + " reqBody=" + preview(reqBody));
                logBound(NETWORK, "RESPONSE " + method + " "
                        + target + " (" + counts[1] + " bytes, "
                        + (System.currentTimeMillis() - started)
                        + " ms):\n" + preview(respHead));
            }
        } catch (Throwable e) {
            logBound(NETWORK, "Proxy connection failed: " + e);
        } finally {
            try { client.close(); } catch (Throwable ignored) {}
            if (upstream != null)
                try { upstream.close(); }
                catch (Throwable ignored) {}
        }
    }

    private static Socket connectUpstream(String host, int port)
            throws Exception {
        Socket socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), 15000);
        socket.setSoTimeout(60000);
        return socket;
    }

    private static String readHeader(BufferedInputStream in)
            throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int state = 0; // progress through \r\n\r\n
        int b;
        while ((b = in.read()) >= 0) {
            out.write(b);
            if (out.size() > 65536) break;
            if ((state == 0 || state == 2) && b == '\r') state++;
            else if ((state == 1 || state == 3) && b == '\n') {
                state++;
                if (state == 4) break;
            } else if (b == '\n' && out.size() >= 2) {
                // tolerate bare \n\n
                byte[] all = out.toByteArray();
                if (all[all.length - 2] == '\n') break;
                state = 0;
            } else {
                state = b == '\r' ? 1 : 0;
            }
        }
        if (out.size() == 0) return null;
        return new String(out.toByteArray(), "UTF-8");
    }

    private static String headerValue(String[] lines, String name) {
        String prefix = name.toLowerCase(Locale.US) + ":";
        for (String line : lines)
            if (line.toLowerCase(Locale.US).startsWith(prefix))
                return line.substring(prefix.length()).trim();
        return null;
    }

    /** Relay both directions; returns {clientToUpstream,
     *  upstreamToClient} byte counts. Optional capture buffers keep
     *  the first bytes of each direction for the log preview. */
    private static long[] relay(final Socket client,
            final InputStream cin, final Socket upstream,
            final ByteArrayOutputStream captureUp,
            final ByteArrayOutputStream captureDown) {
        final long[] counts = new long[2];
        Thread up = new Thread(() -> {
            counts[0] = pump(cin, upstream, captureUp);
        }, "vclone-proxy-up");
        up.setDaemon(true);
        up.start();
        try {
            counts[1] = pump(new BufferedInputStream(
                    upstream.getInputStream()), client, captureDown);
        } catch (Throwable ignored) {}
        try { client.close(); } catch (Throwable ignored) {}
        try { upstream.close(); } catch (Throwable ignored) {}
        try { up.join(2000); } catch (Throwable ignored) {}
        return counts;
    }

    private static long pump(InputStream in, Socket dest,
            ByteArrayOutputStream capture) {
        long total = 0;
        try {
            OutputStream out = dest.getOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                out.flush();
                total += n;
                if (capture != null && capture.size() < 8192) {
                    int keep = Math.min(n, 8192 - capture.size());
                    capture.write(buf, 0, keep);
                }
            }
        } catch (Throwable ignored) {}
        try { dest.shutdownOutput(); } catch (Throwable ignored) {}
        return total;
    }

    private static String preview(ByteArrayOutputStream captured) {
        try {
            String s = new String(captured.toByteArray(), "UTF-8");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c == '\n' || c == '\r' || c == '\t'
                        || (c >= 32 && c < 0xFFFE)) sb.append(c);
                else sb.append('.');
            }
            return sb.toString().trim();
        } catch (Exception e) {
            return "(binary)";
        }
    }

    // ==================================================================
    // NotificationManager wrapper (logs clone notifications)
    // ==================================================================

    /**
     * Wrap the real NotificationManager so notifications posted by
     * clone code are logged per clone. NotificationManager has no
     * accessible constructor, so the subclass instance is allocated
     * without a constructor and every method delegates; if that is
     * not possible on this Android version the real manager is
     * returned unchanged (notifications still work, just unlogged).
     */
    static NotificationManager wrapNotificationManager(
            NotificationManager real, String cloneId) {
        if (real == null) return null;
        try {
            Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
            Field theUnsafe = unsafeClass.getDeclaredField("theUnsafe");
            theUnsafe.setAccessible(true);
            Object unsafe = theUnsafe.get(null);
            Object wrapper = unsafeClass
                    .getMethod("allocateInstance", Class.class)
                    .invoke(unsafe, android.app.LoggingNotificationManager.class);
            Field delegate = android.app.LoggingNotificationManager.class
                    .getDeclaredField("delegate");
            delegate.setAccessible(true);
            delegate.set(wrapper, real);
            Field id = android.app.LoggingNotificationManager.class
                    .getDeclaredField("cloneId");
            id.setAccessible(true);
            id.set(wrapper, cloneId);
            return (NotificationManager) wrapper;
        } catch (Throwable e) {
            return real;
        }
    }

}
