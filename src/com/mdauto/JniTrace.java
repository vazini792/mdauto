package com.mdauto;

/** JNI lookup tracer (code 91). Start/stop MUST run on the same thread that loads the library. */
public final class JniTrace {
    private JniTrace() {}

    private static volatile boolean loaded;
    private static volatile boolean failed;

    private static boolean ensure() {
        if (loaded) return true;
        if (failed) return false;
        try {
            System.loadLibrary("mdauto_jnitrace");
            loaded = true;
        } catch (Throwable t) {
            failed = true;
        }
        return loaded;
    }

    /** Wraps the calling thread's JNIEnv. Returns false if the trace lib is unavailable. */
    public static boolean start() {
        if (!ensure()) return false;
        nativeStart();
        return true;
    }

    public static void stop() {
        if (loaded) nativeStop();
    }

    /** All trace lines since the last drain. */
    public static String drain() {
        return loaded ? nativeDrain() : "";
    }

    private static native void nativeStart();
    private static native void nativeStop();
    private static native String nativeDrain();
}
