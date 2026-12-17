package com.mdauto;

import android.app.Activity;
import android.app.Application;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.os.Process;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.StringWriter;

/** Startup crash reporter: if anything throws before/without a screen,
 *  show the stack trace on screen (separate :crash process) instead of
 *  silently closing, and save it to files/crash-latest.txt. */
public class CrashApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        // v25: in a clone slot process (:p0..:p99) install the
        // virtual-space instrumentation hook; skip MDAuto-only
        // initialisation there.
        boolean cloneProcess = false;
        try {
            cloneProcess = VirtualClone.isCloneProcess(this);
            VirtualClone.installInstrumentation(this);
        } catch (Throwable ignored) {}
        if (!cloneProcess) {
            // v12: register Shizuku binder/permission listeners early.
            try { V12Shizuku.init(this); } catch (Throwable ignored) {}
            // v33: record any silent clone-process death (native
            // crash / system kill) into that clone's crash log
            // even if the user never opens the clone section;
            // the clone section shows it on screen.
            try {
                new Thread(() -> {
                    try { Thread.sleep(1500); }
                    catch (Throwable ignored) {}
                    VirtualClone.checkCloneProcessDeaths(
                            getApplicationContext());
                    // v39: virtual server (:x) + daemon for
                    // clone alarm/job/message revival.
                    CloneV39.ensureDaemon(getApplicationContext());
                }, "vclone-death-check").start();
            } catch (Throwable ignored) {}
        }
        final Thread.UncaughtExceptionHandler prev =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            // v25: clone-process crashes show the clone error screen.
            try {
                if (VirtualClone.handleCrash(this, error)) {
                    Process.killProcess(Process.myPid());
                    System.exit(10);
                    return;
                }
            } catch (Throwable ignored) {}
            try {
                StringWriter sw = new StringWriter();
                error.printStackTrace(new PrintWriter(sw));
                String trace = sw.toString();
                try {
                    // v33: fsync so the record survives the kill.
                    File f = new File(getFilesDir(), "crash-latest.txt");
                    java.io.FileOutputStream out =
                            new java.io.FileOutputStream(f);
                    out.write(trace.getBytes("UTF-8"));
                    out.flush();
                    try { out.getFD().sync(); }
                    catch (Throwable ignored) {}
                    out.close();
                } catch (Exception ignored) {}
                // v36: explicit host component (in a clone slot
                // process getPackageName() may present the
                // clone's original package, which would make
                // this explicit intent unresolvable).
                Intent i = new Intent();
                i.setComponent(new ComponentName("com.mdauto",
                        CrashActivity.class.getName()));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                i.putExtra("trace", trace);
                startActivity(i);
            } catch (Exception ignored) {
                if (prev != null) prev.uncaughtException(thread, error);
            }
            Process.killProcess(Process.myPid());
            System.exit(10);
        });
    }

    public static class CrashActivity extends Activity {
        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            String trace = getIntent().getStringExtra("trace");
            TextView tv = new TextView(this);
            tv.setText("MDAuto crash report / گزارش کرش\n"
                    + "Please screenshot this and send it.\n"
                    + "لطفاً از این صفحه اسکرین‌شات بگیر و بفرست.\n\n"
                    + (trace == null ? "(no trace)" : trace));
            tv.setTextSize(12);
            tv.setPadding(Ui.dp(this, 16), Ui.dp(this, 16),
                Ui.dp(this, 16), Ui.dp(this, 16));
            tv.setTextIsSelectable(true);
            ScrollView sv = new ScrollView(this);
            sv.addView(tv);
            setContentView(sv);
        }
    }
}
