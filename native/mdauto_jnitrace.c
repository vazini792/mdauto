#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif
// mdauto_jnitrace.c - JNI lookup tracer v3 (never calls JNI with a pending exception).
// Wraps the JNIEnv function table of the CALLING thread so every
// FindClass / GetMethodID / GetStaticMethodID / GetFieldID / GetStaticFieldID /
// RegisterNatives made by a library's JNI_OnLoad is logged with its real
// name + signature and result. A NULL lookup also logs the pending
// NoSuchMethodError text (it contains class + name + signature).
// Usage (same thread that loads the lib): nativeStart(); load; nativeStop(); nativeDrain().
#include <jni.h>
#include <pthread.h>
#include <stdio.h>
#include <string.h>
#include <stdlib.h>
#include <stdarg.h>
#include <android/log.h>
#include <stdint.h>
#include <dlfcn.h>
#include <unistd.h>
#include <sys/uio.h>
#include <errno.h>

#define TAG "MDAutoJniTrace"
#define RING_SZ (128 * 1024)

static char g_ring[RING_SZ];
static size_t g_len = 0;
static pthread_mutex_t g_mu = PTHREAD_MUTEX_INITIALIZER;

static __thread const struct JNINativeInterface *t_orig = NULL;
static __thread struct JNINativeInterface *t_copy = NULL;
static __thread int t_busy = 0;


// Where does an address live? "lib+0xoff" (static data/code of a .so) or "heap/stack".
static void where(const void *p, char *out, size_t cap) {
    Dl_info di;
    if (p && dladdr(p, &di) && di.dli_fname && di.dli_fbase) {
        const char *b = strrchr(di.dli_fname, '/');
        snprintf(out, cap, "%s+0x%lx", b ? b + 1 : di.dli_fname,
                 (unsigned long)((const char *)p - (const char *)di.dli_fbase));
    } else snprintf(out, cap, "heap/stack");
}

// Crash-free copy of a C string from an arbitrary pointer. Returns length or -1 (unreadable).
static int safe_cstr(const void *p, char *out, size_t cap) {
    size_t n = 0;
    if (!p) return -1;
    while (n + 1 < cap) {
        size_t pg = 4096 - ((uintptr_t)((const char *)p + n) & 4095);
        size_t want = cap - 1 - n;
        if (want > pg) want = pg;
        struct iovec l = { out + n, want }, r = { (void *)((const char *)p + n), want };
        ssize_t got = process_vm_readv(getpid(), &l, 1, &r, 1, 0);
        if (got <= 0) { out[n] = 0; return n ? (int)n : -1; }
        for (ssize_t i = 0; i < got; i++) if (out[n + i] == 0) return (int)(n + i);
        n += (size_t)got;
    }
    out[n] = 0;
    return (int)n;
}

static void hex48(const char *s, int len, char *out, size_t cap) {
    size_t o = 0;
    for (int i = 0; i < len && i < 48 && o + 3 < cap; i++) o += (size_t)snprintf(out + o, cap - o, "%02x", (unsigned char)s[i]);
    out[o] = 0;
}

static int printable(const char *s, int len) {
    for (int i = 0; i < len; i++) { unsigned char c = (unsigned char)s[i]; if (c < 0x20 || c > 0x7e) return 0; }
    return 1;
}

#define CALLER_WHERE(buf) where(__builtin_return_address(0), buf, sizeof(buf))

static void tlog(const char *fmt, ...) {
    char line[1024];
    va_list ap;
    va_start(ap, fmt);
    int n = vsnprintf(line, sizeof(line) - 2, fmt, ap);
    va_end(ap);
    if (n < 0) return;
    if (n > (int)sizeof(line) - 2) n = (int)sizeof(line) - 2;
    line[n++] = '\n';
    line[n] = 0;
    __android_log_write(ANDROID_LOG_INFO, TAG, line);
    pthread_mutex_lock(&g_mu);
    if (g_len + (size_t)n < RING_SZ) {
        memcpy(g_ring + g_len, line, (size_t)n);
        g_len += (size_t)n;
    }
    pthread_mutex_unlock(&g_mu);
}

// Text of the pending exception (if any); leaves the exception pending.
static void pending_exc_text(JNIEnv *env, char *out, size_t cap) {
    out[0] = 0;
    const struct JNINativeInterface *o = t_orig;
    jthrowable t = o->ExceptionOccurred(env);
    if (!t) return;
    o->ExceptionClear(env);
    jclass thr = o->FindClass(env, "java/lang/Throwable");
    if (thr) {
        jmethodID ts = o->GetMethodID(env, thr, "toString", "()Ljava/lang/String;");
        if (ts) {
            jstring s = (jstring)o->CallObjectMethod(env, t, ts);
            if (s) {
                const char *u = o->GetStringUTFChars(env, s, NULL);
                if (u) { snprintf(out, cap, "%s", u); o->ReleaseStringUTFChars(env, s, u); }
                o->DeleteLocalRef(env, s);
            }
        }
        o->DeleteLocalRef(env, thr);
    }
    o->ExceptionClear(env);
    o->Throw(env, t);
    o->DeleteLocalRef(env, t);
}

static void class_name(JNIEnv *env, jclass c, char *out, size_t cap);

// Describe the pending exception and (optionally) a class. No JNI lookup is ever
// made while an exception is pending; the exception is re-thrown at the end.
static void describe_failure(JNIEnv *env, jclass c, char *ex, size_t excap, char *cn, size_t cncap) {
    const struct JNINativeInterface *o = t_orig;
    pending_exc_text(env, ex, excap);
    jthrowable t = o->ExceptionOccurred(env);
    if (t) o->ExceptionClear(env);
    class_name(env, c, cn, cncap);
    o->ExceptionClear(env);
    if (t) { o->Throw(env, t); o->DeleteLocalRef(env, t); }
}

// Printable string as is; anything else as len/hex/origin.
static void show(const char *p, char *out, size_t cap) {
    char buf[256]; int len = safe_cstr(p, buf, sizeof(buf));
    char w[160]; where(p, w, sizeof(w));
    if (len < 0) snprintf(out, cap, "<unreadable ptr=%p in=%s>", (const void *)p, w);
    else if (printable(buf, len)) snprintf(out, cap, "%s", buf);
    else { char hx[200]; hex48(buf, len, hx, sizeof(hx));
           snprintf(out, cap, "<GARBAGE len=%d hex=%s ptr=%p in=%s>", len, hx, (const void *)p, w); }
}

static void class_name(JNIEnv *env, jclass c, char *out, size_t cap) {
    snprintf(out, cap, "?");
    const struct JNINativeInterface *o = t_orig;
    if (!c) return;
    jclass cc = o->FindClass(env, "java/lang/Class");
    if (!cc) { o->ExceptionClear(env); return; }
    jmethodID gn = o->GetMethodID(env, cc, "getName", "()Ljava/lang/String;");
    if (gn) {
        jstring s = (jstring)o->CallObjectMethod(env, c, gn);
        if (s) {
            const char *u = o->GetStringUTFChars(env, s, NULL);
            if (u) { snprintf(out, cap, "%s", u); o->ReleaseStringUTFChars(env, s, u); }
            o->DeleteLocalRef(env, s);
        }
    }
    o->DeleteLocalRef(env, cc);
}

static jclass H_FindClass(JNIEnv *env, const char *name) {
    char caller[160]; CALLER_WHERE(caller);
    if (t_busy) return t_orig->FindClass(env, name);
    char buf[256]; int len = safe_cstr(name, buf, sizeof(buf));
    if (len < 0) {
        char w[160]; where(name, w, sizeof(w));
        tlog("FindClass <UNREADABLE ptr=%p %s> caller=%s -> returning NULL", (const void *)name, w, caller);
        return NULL;
    }
    int ok_name = printable(buf, len);
    jclass r = t_orig->FindClass(env, ok_name ? buf : "mdauto/GarbageName");
    t_busy = 1;
    if (ok_name) {
        if (r) tlog("FindClass %s = ok  caller=%s", buf, caller);
        else { char ex[512]; pending_exc_text(env, ex, sizeof(ex)); tlog("FindClass %s = NULL !!! %s caller=%s", buf, ex, caller); }
    } else {
        char hx[200], w[160]; hex48(buf, len, hx, sizeof(hx)); where(name, w, sizeof(w));
        tlog("FindClass GARBAGE len=%d hex=%s ptr=%p in=%s caller=%s", len, hx, (const void *)name, w, caller);
    }
    t_busy = 0;
    return r;
}

#define DEF_ID_HOOK(HNAME, ONAME, RET, LABEL)                                         \
static RET HNAME(JNIEnv *env, jclass c, const char *name, const char *sig) {          \
    char caller[160]; CALLER_WHERE(caller);                                           \
    RET r = t_orig->ONAME(env, c, name, sig);                                         \
    if (t_busy) return r;                                                             \
    t_busy = 1;                                                                       \
    char nm[512], sg[512];                                                            \
    show(name, nm, sizeof(nm)); show(sig, sg, sizeof(sg));                            \
    if (r) tlog(LABEL " %s %s = ok  caller=%s", nm, sg, caller);                      \
    else {                                                                            \
        char ex[512], cn[256];                                                        \
        describe_failure(env, c, ex, sizeof(ex), cn, sizeof(cn));                     \
        tlog(LABEL " %s = NULL caller=%s", cn, caller);                               \
        tlog("   name=%s", nm);                                                       \
        tlog("   sig=%s", sg);                                                        \
        tlog("   exc=%s", ex);                                                        \
    }                                                                                 \
    t_busy = 0;                                                                       \
    return r;                                                                         \
}

DEF_ID_HOOK(H_GetMethodID, GetMethodID, jmethodID, "GetMethodID")
DEF_ID_HOOK(H_GetStaticMethodID, GetStaticMethodID, jmethodID, "GetStaticMethodID")
DEF_ID_HOOK(H_GetFieldID, GetFieldID, jfieldID, "GetFieldID")
DEF_ID_HOOK(H_GetStaticFieldID, GetStaticFieldID, jfieldID, "GetStaticFieldID")

static jint H_RegisterNatives(JNIEnv *env, jclass c, const JNINativeMethod *m, jint n) {
    jint r = t_orig->RegisterNatives(env, c, m, n);
    if (t_busy) return r;
    t_busy = 1;
    char cn[256];
    char ex[512];
    describe_failure(env, c, ex, sizeof(ex), cn, sizeof(cn));
    if (r == 0) tlog("RegisterNatives %s n=%d = ok", cn, (int)n);
    else {
        tlog("RegisterNatives %s n=%d = FAIL(%d) !!! %s", cn, (int)n, (int)r, ex);
        for (jint i = 0; i < n && i < 64; i++)
            tlog("   native %s %s", m[i].name, m[i].signature);
    }
    t_busy = 0;
    return r;
}


static const char *H_GetStringUTFChars(JNIEnv *env, jstring s, jboolean *isCopy) {
    const char *r = t_orig->GetStringUTFChars(env, s, isCopy);
    if (t_busy) return r;
    char caller[160]; CALLER_WHERE(caller);
    char buf[200]; int len = r ? safe_cstr(r, buf, sizeof(buf)) : -1;
    if (len >= 0) { if (!printable(buf, len)) snprintf(buf, sizeof(buf), "<non-printable len=%d>", len);
        tlog("GetStringUTFChars = \"%s\" caller=%s", buf, caller); }
    return r;
}

static jstring H_NewStringUTF(JNIEnv *env, const char *s) {
    char caller[160]; CALLER_WHERE(caller);
    if (!t_busy) {
        char buf[200]; int len = safe_cstr(s, buf, sizeof(buf));
        if (len >= 0) { if (!printable(buf, len)) snprintf(buf, sizeof(buf), "<non-printable len=%d>", len);
            tlog("NewStringUTF \"%s\" caller=%s", buf, caller); }
    }
    return t_orig->NewStringUTF(env, s);
}

JNIEXPORT void JNICALL Java_com_mdauto_JniTrace_nativeStart(JNIEnv *env, jclass cls) {
    (void)cls;
    if (t_copy) return;
    t_orig = *env;
    t_copy = (struct JNINativeInterface *)malloc(sizeof(struct JNINativeInterface));
    if (!t_copy) return;
    memcpy(t_copy, t_orig, sizeof(struct JNINativeInterface));
    t_copy->FindClass = H_FindClass;
    t_copy->GetMethodID = H_GetMethodID;
    t_copy->GetStaticMethodID = H_GetStaticMethodID;
    t_copy->GetFieldID = H_GetFieldID;
    t_copy->GetStaticFieldID = H_GetStaticFieldID;
    t_copy->RegisterNatives = H_RegisterNatives;
    t_copy->GetStringUTFChars = H_GetStringUTFChars;
    t_copy->NewStringUTF = H_NewStringUTF;
    *(const struct JNINativeInterface **)env = t_copy;
    tlog("--- jnitrace start ---");
}

JNIEXPORT void JNICALL Java_com_mdauto_JniTrace_nativeStop(JNIEnv *env, jclass cls) {
    (void)cls;
    if (!t_copy) return;
    *(const struct JNINativeInterface **)env = t_orig;
    tlog("--- jnitrace stop ---");
    free(t_copy);
    t_copy = NULL;
    t_orig = NULL;
}

JNIEXPORT jstring JNICALL Java_com_mdauto_JniTrace_nativeDrain(JNIEnv *env, jclass cls) {
    (void)cls;
    char *copy = NULL;
    pthread_mutex_lock(&g_mu);
    copy = (char *)malloc(g_len + 1);
    if (copy) { memcpy(copy, g_ring, g_len); copy[g_len] = 0; }
    g_len = 0;
    pthread_mutex_unlock(&g_mu);
    if (!copy) return (*env)->NewStringUTF(env, "");
    jstring s = (*env)->NewStringUTF(env, copy);
    free(copy);
    return s;
}
