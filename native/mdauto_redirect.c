/*
 * MDAuto native path redirector (original MDAuto code, v39).
 *
 * Purpose: inside a clone slot process, native code of the clone
 * that opens the original app's presented paths (for example
 * /data/user/0/<original package>/files/...) must reach the
 * clone's isolated directory instead. The Java layer already
 * redirects Context paths; this library covers the clone's own
 * native libraries.
 *
 * Mechanism (own implementation of the standard PLT/GOT
 * technique): when loaded, read a small config file named by the
 * MDAUTO_REDIRECT_CONFIG environment variable (presented->physical
 * path mappings + the clone native-lib directory), scan
 * /proc/self/maps for shared libraries loaded from the clone lib
 * directory, parse each ELF's PLT relocations and repoint GOT
 * slots for file APIs (open/openat/stat/access/mkdir/unlink/
 * rename/readlink/dlopen/...) at the redirectors below. The
 * dlopen redirector re-scans after every load so libraries the
 * clone loads later are patched too. Only clone libraries are
 * patched; libc/framework code is untouched. Every failure is
 * fail-open: the original function is called with the original
 * path.
 *
 * No code from any other app is used. Built freestanding against
 * bionic libc/libdl symbol names only.
 */

typedef unsigned long size_t;
typedef long ssize_t;
typedef unsigned int mode_t;
typedef unsigned long uintptr_t;
typedef unsigned long uint64_t;
typedef unsigned int uint32_t;
typedef unsigned short uint16_t;
typedef long off_t;
typedef int pid_t;

#define NULL ((void *)0)
#define O_CREAT 0100
#define O_TMPFILE 020000000
#define AT_FDCWD (-100)
#define PROT_READ 1
#define PROT_WRITE 2
#define PROT_EXEC 4
#define RTLD_NEXT ((void *)-1L)
#define RTLD_NOW 2

extern void *malloc(size_t);
extern void free(void *);
extern size_t strlen(const char *);
extern int strcmp(const char *, const char *);
extern int strncmp(const char *, const char *, size_t);
extern char *strcpy(char *, const char *);
extern char *strncpy(char *, const char *, size_t);
extern char *strchr(const char *, int);
extern char *strstr(const char *, const char *);
extern void *memcpy(void *, const void *, size_t);
extern void *memset(void *, int, size_t);
extern int memcmp(const void *, const void *, size_t);
extern void *memmove(void *, const void *, size_t);
extern char *getenv(const char *);
extern int *__errno(void);
extern int mprotect(void *, size_t, int);
extern int getpagesize(void);
extern void *dlsym(void *, const char *);
extern void *dlopen(const char *, int);

/* Real libc entry points, resolved before any patching. */
static int (*real_open)(const char *, int, ...);
static int (*real_openat)(int, const char *, int, ...);
static int (*real_stat)(const char *, void *);
static int (*real_lstat)(const char *, void *);
static int (*real_fstatat)(int, const char *, void *, int);
static int (*real_access)(const char *, int);
static int (*real_faccessat)(int, const char *, int, int);
static int (*real_mkdir)(const char *, mode_t);
static int (*real_mkdirat)(int, const char *, mode_t);
static int (*real_unlink)(const char *);
static int (*real_unlinkat)(int, const char *, int);
static int (*real_rename)(const char *, const char *);
static int (*real_renameat)(int, const char *, int, const char *);
static int (*real_renameat2)(int, const char *, int, const char *,
        unsigned int);
static ssize_t (*real_readlink)(const char *, char *, size_t);
static ssize_t (*real_readlinkat)(int, const char *, char *, size_t);
static void *(*real_fopen)(const char *, const char *);
static void *(*real_opendir)(const char *);
static int (*real_chmod)(const char *, mode_t);
static int (*real_chown)(const char *, unsigned int, unsigned int);
static int (*real_lchown)(const char *, unsigned int, unsigned int);
static int (*real_truncate)(const char *, off_t);
static int (*real_symlink)(const char *, const char *);
static int (*real_link)(const char *, const char *);
static int (*real_execve)(const char *, char *const *, char *const *);
static void *(*real_dlopen)(const char *, int);
static const char *(*real_dlerror)(void);
static int (*real_creat)(const char *, mode_t);
static int (*real_mknod)(const char *, mode_t, unsigned long);
static int (*real_mkfifo)(const char *, mode_t);
static ssize_t (*real_read)(int, void *, size_t);
static void *(*real_fdopen)(int, const char *);
static int (*real_getpid)(void);
static ssize_t (*real_write)(int, const void *, size_t);
static int (*real_close)(int);

#define MAX_MAPS 32
static char map_from[MAX_MAPS][512];
static char map_to[MAX_MAPS][512];
static int map_count;
static char clone_lib_dir[512];
static char proc_name[256];
static char host_pkg[256];
static char tmp_dir[512];
static char log_path[512];
static int patched_total;
static volatile int patch_lock;

static void patch_lock_acquire(void) {
    while (__sync_lock_test_and_set(&patch_lock, 1)) {}
}
static void patch_lock_release(void) {
    __sync_lock_release(&patch_lock);
}

#define MAX_PATCHED_FILES 128
static char patched_files[MAX_PATCHED_FILES][512];
static int patched_file_count;

static void log_line(const char *s) {
    if (!log_path[0] || !real_open) return;
    int fd = real_open(log_path, 0101 /*O_WRONLY|O_CREAT*/ | 02000,
            0600);
    if (fd < 0) return;
    real_write(fd, s, strlen(s));
    real_write(fd, "\n", 1);
    real_close(fd);
}

static void log_num(const char *prefix, long value) {
    char buf[256];
    size_t n = 0;
    while (prefix[n] && n < 200) { buf[n] = prefix[n]; n++; }
    char digits[24];
    int d = 0;
    long v = value;
    if (v == 0) digits[d++] = '0';
    while (v > 0 && d < 20) {
        digits[d++] = (char)('0' + (v % 10));
        v /= 10;
    }
    while (d > 0 && n < 250) buf[n++] = digits[--d];
    buf[n] = 0;
    log_line(buf);
}


static void log_slot(const char *name, unsigned long rel) {
    char buf[256];
    size_t n = 0;
    const char *prefix = "  GOT slot ";
    while (prefix[n] && n < 200) { buf[n] = prefix[n]; n++; }
    size_t i = 0;
    while (name[i] && n < 220) buf[n++] = name[i++];
    const char *mid = " rel=0x";
    i = 0;
    while (mid[i] && n < 240) buf[n++] = mid[i++];
    char hex[20];
    int d = 0;
    if (rel == 0) hex[d++] = '0';
    while (rel > 0 && d < 16) {
        int digit = (int)(rel & 0xf);
        hex[d++] = (char)(digit < 10 ? '0' + digit
                : 'a' + digit - 10);
        rel >>= 4;
    }
    while (d > 0 && n < 250) buf[n++] = hex[--d];
    buf[n] = 0;
    log_line(buf);
}

/* Redirect one path. Returns a malloc'd replacement or NULL when
 * the path needs no redirection. */
static char *redirect_alloc(const char *path) {
    if (!path || path[0] != '/') return NULL;
    int best = -1;
    size_t best_len = 0;
    for (int i = 0; i < map_count; i++) {
        size_t len = strlen(map_from[i]);
        if (len == 0) continue;
        if (strncmp(path, map_from[i], len) == 0
                && (path[len] == 0 || path[len] == '/')
                && len > best_len) {
            best = i;
            best_len = len;
        }
    }
    if (best < 0) return NULL;
    const char *rest = path + best_len;
    size_t need = strlen(map_to[best]) + strlen(rest) + 1;
    char *out = (char *)malloc(need);
    if (!out) return NULL;
    strcpy(out, map_to[best]);
    strcpy(out + strlen(map_to[best]), rest);
    return out;
}

/* Public helper (also used by tests): write redirected path. */
int mdauto_redirect_path(const char *path, char *out, size_t out_len) {
    char *r = redirect_alloc(path);
    const char *src = r ? r : path;
    if (!src || !out || out_len == 0) { free(r); return -1; }
    size_t n = strlen(src);
    if (n >= out_len) n = out_len - 1;
    memcpy(out, src, n);
    out[n] = 0;
    free(r);
    return r ? 1 : 0;
}

#define REDIRECT1(call_expr, path)                                     \
    do {                                                               \
        char *r_ = redirect_alloc(path);                               \
        if (r_) {                                                      \
            int saved_ = *__errno();                                   \
            __typeof__(call_expr) result_ = (call_expr);               \
            (void)saved_;                                              \
            free(r_);                                                  \
            return result_;                                            \
        }                                                              \
    } while (0)

/* The redirectors. Each falls through to the real function with
 * the original path when no mapping applies. */

/* ---- /proc/self presentation ----
 * Clone native code reading /proc/self/cmdline|maps|status
 * must see the guest process, not com.mdauto:pN, and maps
 * must not carry libmdauto_redirect or host paths. The
 * filtered content is materialised in an unlinked temp file
 * under the clone dir (config TMPDIR) and its fd returned;
 * fail-open to the real file on any error. Only libraries
 * already PLT-patched (clone libs) see this, same scope as
 * the path redirect. */
static int proc_kind(const char *path) {
    if (!path || !proc_name[0]) return 0;
    const char *rest = NULL;
    if (strncmp(path, "/proc/self/", 11) == 0) rest = path + 11;
    else if (strncmp(path, "/proc/", 6) == 0 && real_getpid) {
        char pidbuf[32]; int pid = real_getpid(); int d = 0;
        char rev[16];
        if (pid == 0) rev[d++] = '0';
        while (pid > 0 && d < 15) { rev[d++] = '0' + pid % 10; pid /= 10; }
        int i = 0;
        while (d > 0) pidbuf[i++] = rev[--d];
        pidbuf[i++] = '/'; pidbuf[i] = 0;
        if (strncmp(path + 6, pidbuf, i) == 0) rest = path + 6 + i;
    }
    if (!rest) return 0;
    if (strcmp(rest, "cmdline") == 0) return 1;
    if (strcmp(rest, "maps") == 0) return 2;
    if (strcmp(rest, "status") == 0) return 3;
    return 0;
}

static char *replace_all(const char *in, size_t len,
        const char *from, const char *to, size_t *out_len) {
    size_t fl = strlen(from), tl = strlen(to);
    if (fl == 0) return NULL;
    size_t cap = len + 1024, n = 0;
    char *out = (char *)malloc(cap);
    if (!out) return NULL;
    for (size_t i = 0; i < len;) {
        if (i + fl <= len && memcmp(in + i, from, fl) == 0) {
            if (n + tl + 1 > cap) { cap = (cap + tl) * 2;
                char *grown = (char *)malloc(cap);
                if (!grown) { free(out); return NULL; }
                memcpy(grown, out, n); free(out); out = grown; }
            memcpy(out + n, to, tl); n += tl; i += fl;
        } else {
            if (n + 2 > cap) { cap *= 2;
                char *grown = (char *)malloc(cap);
                if (!grown) { free(out); return NULL; }
                memcpy(grown, out, n); free(out); out = grown; }
            out[n++] = in[i++];
        }
    }
    *out_len = n;
    return out;
}

static int proc_filtered_fd(const char *path, int kind) {
    if (!tmp_dir[0]) return -1;
    int fd = real_open(path, 0);
    if (fd < 0) return -1;
    size_t cap = 262144, total = 0;
    char *buf = (char *)malloc(cap);
    if (!buf) { real_close(fd); return -1; }
    ssize_t n;
    while ((n = real_read(fd, buf + total, cap - total)) > 0) {
        total += (size_t)n;
        if (total == cap) {
            cap *= 2;
            char *grown = (char *)malloc(cap);
            if (!grown) { free(buf); real_close(fd); return -1; }
            memcpy(grown, buf, total); free(buf); buf = grown;
        }
    }
    real_close(fd);
    char *out = buf; size_t out_len = total;
    if (kind == 1) {
        /* cmdline: first NUL token is the process name */
        /* Whole cmdline is the guest process name; keeping
           trailing host tokens leaked the slot identity
           (architecture audit 2026-12-17). */
        size_t nl = strlen(proc_name);
        out = (char *)malloc(nl + 1);
        if (!out) { free(buf); return -1; }
        memcpy(out, proc_name, nl);
        out[nl] = 0;
        out_len = nl + 1;
        free(buf);
    } else {
        /* physical clone paths -> presented paths first, so
           guest APK/lib/data lines read exactly as in a real
           install of the guest app */
        for (int i = 0; i < map_count; i++) {
            size_t nl2;
            char *rep = replace_all(out, out_len, map_to[i],
                    map_from[i], &nl2);
            if (rep) { free(out); out = rep; out_len = nl2; }
        }
        if (kind == 2) {
            /* maps: drop every remaining host line (our own
               redirect library, the host base.apk and any
               unmapped slot path). Substituting the guest
               package name into the host base.apk path, as
               before, left a second base.apk in the view and
               native APK/certificate lookup could open the
               host APK instead of the guest's. */
            size_t w = 0;
            for (size_t r = 0; r < out_len;) {
                size_t e = r;
                while (e < out_len && out[e] != '\n') e++;
                if (e < out_len) e++;
                int drop = 0;
                const char *needles[2] = {
                    "libmdauto_redirect", host_pkg};
                for (int k = 0; k < 2 && !drop; k++) {
                    const char *needle = needles[k];
                    size_t ndl = strlen(needle);
                    if (ndl == 0) continue;
                    for (size_t i = r; i + ndl <= e; i++)
                        if (memcmp(out + i, needle, ndl)
                                == 0) {
                            drop = 1; break;
                        }
                }
                if (!drop) {
                    memmove(out + w, out + r, e - r);
                    w += e - r;
                }
                r = e;
            }
            out_len = w;
        } else if (host_pkg[0]) {
            size_t nl2;
            char *rep = replace_all(out, out_len, host_pkg,
                    proc_name, &nl2);
            if (rep) { free(out); out = rep; out_len = nl2; }
        }
        if (kind == 3) {
            /* status Name: is the comm, capped at 15 chars */
            if (out_len > 6 && memcmp(out, "Name:\t", 6) == 0) {
                size_t e = 6;
                while (e < out_len && out[e] != '\n') e++;
                size_t nl = strlen(proc_name);
                if (nl > 15) nl = 15;
                char *rep = (char *)malloc(6 + nl
                        + (out_len - e) + 1);
                if (rep) {
                    memcpy(rep, "Name:\t", 6);
                    memcpy(rep + 6, proc_name, nl);
                    memcpy(rep + 6 + nl, out + e, out_len - e);
                    free(out); out = rep;
                    out_len = 6 + nl + (out_len - e);
                }
            }
        }
    }
    static int counter;
    char tmp[640];
    size_t tl = strlen(tmp_dir);
    memcpy(tmp, tmp_dir, tl);
    const char *suffix = "/.procview";
    strcpy(tmp + tl, suffix);
    size_t sl = strlen(tmp);
    int c = ++counter;
    char digits[16]; int d = 0;
    if (c == 0) digits[d++] = '0';
    while (c > 0 && d < 15) { digits[d++] = '0' + c % 10; c /= 10; }
    while (d > 0 && sl < sizeof(tmp) - 1) tmp[sl++] = digits[--d];
    tmp[sl] = 0;
    int tfd = real_open(tmp, 0101 | 01000 /*O_WRONLY|O_CREAT|O_TRUNC*/,
            0600);
    if (tfd < 0) { free(out); return -1; }
    size_t written = 0;
    while (written < out_len) {
        ssize_t wn = real_write(tfd, out + written,
                out_len - written);
        if (wn <= 0) break;
        written += (size_t)wn;
    }
    real_close(tfd);
    free(out);
    int rfd = real_open(tmp, 0);
    if (real_unlink) real_unlink(tmp);
    return rfd;
}

static int hook_open(const char *path, int flags, ...) {
    mode_t mode = 0;
    if ((flags & O_CREAT) || (flags & O_TMPFILE) == O_TMPFILE) {
        __builtin_va_list ap;
        __builtin_va_start(ap, flags);
        mode = __builtin_va_arg(ap, mode_t);
        __builtin_va_end(ap);
    }
    int kind = proc_kind(path);
    if (kind && (flags & 03) == 0) {
        int pfd = proc_filtered_fd(path, kind);
        if (pfd >= 0) return pfd;
    }
    char *r = redirect_alloc(path);
    int fd = real_open(r ? r : path, flags, mode);
    free(r);
    return fd;
}
static int hook_openat(int dirfd, const char *path, int flags, ...) {
    mode_t mode = 0;
    if ((flags & O_CREAT) || (flags & O_TMPFILE) == O_TMPFILE) {
        __builtin_va_list ap;
        __builtin_va_start(ap, flags);
        mode = __builtin_va_arg(ap, mode_t);
        __builtin_va_end(ap);
    }
    if (dirfd == AT_FDCWD && (flags & 03) == 0) {
        int kind = proc_kind(path);
        if (kind) {
            int pfd = proc_filtered_fd(path, kind);
            if (pfd >= 0) return pfd;
        }
    }
    char *r = (dirfd == AT_FDCWD) ? redirect_alloc(path) : NULL;
    int fd = real_openat(dirfd, r ? r : path, flags, mode);
    free(r);
    return fd;
}
static int hook_stat(const char *path, void *st) {
    char *r = redirect_alloc(path);
    int v = real_stat(r ? r : path, st);
    free(r);
    return v;
}
static int hook_lstat(const char *path, void *st) {
    char *r = redirect_alloc(path);
    int v = real_lstat(r ? r : path, st);
    free(r);
    return v;
}
static int hook_fstatat(int dirfd, const char *path, void *st,
        int flags) {
    char *r = (dirfd == AT_FDCWD) ? redirect_alloc(path) : NULL;
    int v = real_fstatat(dirfd, r ? r : path, st, flags);
    free(r);
    return v;
}
static int hook_access(const char *path, int mode) {
    char *r = redirect_alloc(path);
    int v = real_access(r ? r : path, mode);
    free(r);
    return v;
}
static int hook_faccessat(int dirfd, const char *path, int mode,
        int flags) {
    char *r = (dirfd == AT_FDCWD) ? redirect_alloc(path) : NULL;
    int v = real_faccessat(dirfd, r ? r : path, mode, flags);
    free(r);
    return v;
}
static int hook_mkdir(const char *path, mode_t mode) {
    char *r = redirect_alloc(path);
    int v = real_mkdir(r ? r : path, mode);
    free(r);
    return v;
}
static int hook_mkdirat(int dirfd, const char *path, mode_t mode) {
    char *r = (dirfd == AT_FDCWD) ? redirect_alloc(path) : NULL;
    int v = real_mkdirat(dirfd, r ? r : path, mode);
    free(r);
    return v;
}
static int hook_unlink(const char *path) {
    char *r = redirect_alloc(path);
    int v = real_unlink(r ? r : path);
    free(r);
    return v;
}
static int hook_unlinkat(int dirfd, const char *path, int flags) {
    char *r = (dirfd == AT_FDCWD) ? redirect_alloc(path) : NULL;
    int v = real_unlinkat(dirfd, r ? r : path, flags);
    free(r);
    return v;
}
static int hook_rename(const char *oldp, const char *newp) {
    char *ro = redirect_alloc(oldp);
    char *rn = redirect_alloc(newp);
    int v = real_rename(ro ? ro : oldp, rn ? rn : newp);
    free(ro); free(rn);
    return v;
}
static int hook_renameat(int od, const char *oldp, int nd,
        const char *newp) {
    char *ro = (od == AT_FDCWD) ? redirect_alloc(oldp) : NULL;
    char *rn = (nd == AT_FDCWD) ? redirect_alloc(newp) : NULL;
    int v = real_renameat(od, ro ? ro : oldp, nd, rn ? rn : newp);
    free(ro); free(rn);
    return v;
}
static int hook_renameat2(int od, const char *oldp, int nd,
        const char *newp, unsigned int flags) {
    char *ro = (od == AT_FDCWD) ? redirect_alloc(oldp) : NULL;
    char *rn = (nd == AT_FDCWD) ? redirect_alloc(newp) : NULL;
    int v = real_renameat2
            ? real_renameat2(od, ro ? ro : oldp, nd,
                    rn ? rn : newp, flags)
            : real_renameat(od, ro ? ro : oldp, nd, rn ? rn : newp);
    free(ro); free(rn);
    return v;
}
static ssize_t hook_readlink(const char *path, char *buf,
        size_t size) {
    char *r = redirect_alloc(path);
    ssize_t v = real_readlink(r ? r : path, buf, size);
    free(r);
    return v;
}
static ssize_t hook_readlinkat(int dirfd, const char *path,
        char *buf, size_t size) {
    char *r = (dirfd == AT_FDCWD) ? redirect_alloc(path) : NULL;
    ssize_t v = real_readlinkat(dirfd, r ? r : path, buf, size);
    free(r);
    return v;
}
static void *hook_fopen(const char *path, const char *mode) {
    int kind = proc_kind(path);
    if (kind && mode && mode[0] == 'r' && real_fdopen) {
        int pfd = proc_filtered_fd(path, kind);
        if (pfd >= 0) return real_fdopen(pfd, mode);
    }
    char *r = redirect_alloc(path);
    void *v = real_fopen(r ? r : path, mode);
    free(r);
    return v;
}
static void *hook_opendir(const char *path) {
    char *r = redirect_alloc(path);
    void *v = real_opendir(r ? r : path);
    free(r);
    return v;
}
static int hook_chmod(const char *path, mode_t mode) {
    char *r = redirect_alloc(path);
    int v = real_chmod(r ? r : path, mode);
    free(r);
    return v;
}
static int hook_chown(const char *path, unsigned int uid,
        unsigned int gid) {
    char *r = redirect_alloc(path);
    int v = real_chown(r ? r : path, uid, gid);
    free(r);
    return v;
}
static int hook_lchown(const char *path, unsigned int uid,
        unsigned int gid) {
    char *r = redirect_alloc(path);
    int v = real_lchown(r ? r : path, uid, gid);
    free(r);
    return v;
}
static int hook_truncate(const char *path, off_t len) {
    char *r = redirect_alloc(path);
    int v = real_truncate(r ? r : path, len);
    free(r);
    return v;
}
static int hook_symlink(const char *target, const char *linkpath) {
    char *rt = redirect_alloc(target);
    char *rl = redirect_alloc(linkpath);
    int v = real_symlink(rt ? rt : target, rl ? rl : linkpath);
    free(rt); free(rl);
    return v;
}
static int hook_link(const char *oldp, const char *newp) {
    char *ro = redirect_alloc(oldp);
    char *rn = redirect_alloc(newp);
    int v = real_link(ro ? ro : oldp, rn ? rn : newp);
    free(ro); free(rn);
    return v;
}
static int hook_execve(const char *path, char *const argv[],
        char *const envp[]) {
    char *r = redirect_alloc(path);
    int v = real_execve(r ? r : path, argv, envp);
    free(r);
    return v;
}
static int hook_creat(const char *path, mode_t mode) {
    char *r = redirect_alloc(path);
    int v = real_creat(r ? r : path, mode);
    free(r);
    return v;
}
static int hook_mknod(const char *path, mode_t mode,
        unsigned long dev) {
    char *r = redirect_alloc(path);
    int v = real_mknod(r ? r : path, mode, dev);
    free(r);
    return v;
}
static int hook_mkfifo(const char *path, mode_t mode) {
    char *r = redirect_alloc(path);
    int v = real_mkfifo(r ? r : path, mode);
    free(r);
    return v;
}

static void patch_loaded_clone_libs(void);

static void *hook_dlopen(const char *path, int flags) {
    char *r = redirect_alloc(path);
    void *handle = real_dlopen(r ? r : path, flags);
    free(r);
    if (handle) patch_loaded_clone_libs();
    return handle;
}

struct hook_entry {
    const char *name;
    void *fn;
};

static const struct hook_entry hooks[] = {
    {"open", (void *)hook_open},
    {"open64", (void *)hook_open},
    {"__open_2", (void *)hook_open},
    {"openat", (void *)hook_openat},
    {"openat64", (void *)hook_openat},
    {"__openat_2", (void *)hook_openat},
    {"stat", (void *)hook_stat},
    {"stat64", (void *)hook_stat},
    {"lstat", (void *)hook_lstat},
    {"lstat64", (void *)hook_lstat},
    {"fstatat", (void *)hook_fstatat},
    {"fstatat64", (void *)hook_fstatat},
    {"access", (void *)hook_access},
    {"faccessat", (void *)hook_faccessat},
    {"mkdir", (void *)hook_mkdir},
    {"mkdirat", (void *)hook_mkdirat},
    {"unlink", (void *)hook_unlink},
    {"unlinkat", (void *)hook_unlinkat},
    {"rename", (void *)hook_rename},
    {"renameat", (void *)hook_renameat},
    {"renameat2", (void *)hook_renameat2},
    {"readlink", (void *)hook_readlink},
    {"readlinkat", (void *)hook_readlinkat},
    {"fopen", (void *)hook_fopen},
    {"fopen64", (void *)hook_fopen},
    {"opendir", (void *)hook_opendir},
    {"chmod", (void *)hook_chmod},
    {"chown", (void *)hook_chown},
    {"lchown", (void *)hook_lchown},
    {"truncate", (void *)hook_truncate},
    {"truncate64", (void *)hook_truncate},
    {"symlink", (void *)hook_symlink},
    {"link", (void *)hook_link},
    {"execve", (void *)hook_execve},
    {"creat", (void *)hook_creat},
    {"creat64", (void *)hook_creat},
    {"mknod", (void *)hook_mknod},
    {"mkfifo", (void *)hook_mkfifo},
    {"dlopen", (void *)hook_dlopen},
    {NULL, NULL}
};

static void *hook_for(const char *name) {
    for (int i = 0; hooks[i].name; i++)
        if (strcmp(name, hooks[i].name) == 0) return hooks[i].fn;
    return NULL;
}

/* ---- ELF64 parsing (own definitions) ---- */
struct elf64_ehdr {
    unsigned char e_ident[16];
    uint16_t e_type, e_machine;
    uint32_t e_version;
    uint64_t e_entry, e_phoff, e_shoff;
    uint32_t e_flags;
    uint16_t e_ehsize, e_phentsize, e_phnum;
    uint16_t e_shentsize, e_shnum, e_shstrndx;
};
struct elf64_phdr {
    uint32_t p_type, p_flags;
    uint64_t p_offset, p_vaddr, p_paddr;
    uint64_t p_filesz, p_memsz, p_align;
};
struct elf64_dyn {
    long d_tag;
    uint64_t d_val;
};
struct elf64_sym {
    uint32_t st_name;
    unsigned char st_info, st_other;
    uint16_t st_shndx;
    uint64_t st_value, st_size;
};
struct elf64_rela {
    uint64_t r_offset;
    uint64_t r_info;
    long r_addend;
};

#define PT_LOAD 1
#define PT_DYNAMIC 2
#define DT_NULL 0
#define DT_PLTRELSZ 2
#define DT_STRTAB 5
#define DT_SYMTAB 6
#define DT_RELA 7
#define DT_RELASZ 8
#define DT_JMPREL 23
#define R_AARCH64_GLOB_DAT 1025
#define R_AARCH64_JUMP_SLOT 1026

static int patch_library(uintptr_t base, const char *path) {
    struct elf64_ehdr *eh = (struct elf64_ehdr *)base;
    if (eh->e_ident[0] != 0x7f || eh->e_ident[1] != 'E'
            || eh->e_ident[2] != 'L' || eh->e_ident[3] != 'F'
            || eh->e_ident[4] != 2 /*ELFCLASS64*/)
        return 0;
    struct elf64_phdr *ph =
            (struct elf64_phdr *)(base + eh->e_phoff);
    uintptr_t load_bias = base;
    struct elf64_dyn *dyn = NULL;
    for (int i = 0; i < eh->e_phnum; i++) {
        if (ph[i].p_type == PT_LOAD && ph[i].p_offset == 0) {
            uintptr_t mask = (uintptr_t)getpagesize() - 1;
            load_bias = base - (ph[i].p_vaddr & ~mask);
        }
    }
    for (int i = 0; i < eh->e_phnum; i++) {
        if (ph[i].p_type == PT_DYNAMIC)
            dyn = (struct elf64_dyn *)(load_bias + ph[i].p_vaddr);
    }
    if (!dyn) return 0;
    const char *strtab = NULL;
    struct elf64_sym *symtab = NULL;
    struct elf64_rela *jmprel = NULL;
    struct elf64_rela *rela = NULL;
    uint64_t jmprel_sz = 0, rela_sz = 0;
    for (struct elf64_dyn *d = dyn; d->d_tag != DT_NULL; d++) {
        switch (d->d_tag) {
            case DT_STRTAB:
                strtab = (const char *)(load_bias + d->d_val);
                break;
            case DT_SYMTAB:
                symtab = (struct elf64_sym *)(load_bias + d->d_val);
                break;
            case DT_JMPREL:
                jmprel = (struct elf64_rela *)(load_bias + d->d_val);
                break;
            case DT_PLTRELSZ: jmprel_sz = d->d_val; break;
            case DT_RELA:
                rela = (struct elf64_rela *)(load_bias + d->d_val);
                break;
            case DT_RELASZ: rela_sz = d->d_val; break;
        }
    }
    if (!strtab || !symtab) return 0;
    int patched = 0;
    struct elf64_rela *tables[2] = {jmprel, rela};
    uint64_t sizes[2] = {jmprel_sz, rela_sz};
    long page = getpagesize();
    for (int t = 0; t < 2; t++) {
        if (!tables[t]) continue;
        uint64_t count = sizes[t] / sizeof(struct elf64_rela);
        for (uint64_t i = 0; i < count; i++) {
            struct elf64_rela *rel = &tables[t][i];
            uint32_t type = (uint32_t)(rel->r_info & 0xffffffffUL);
            if (type != R_AARCH64_JUMP_SLOT
                    && type != R_AARCH64_GLOB_DAT)
                continue;
            uint32_t sym = (uint32_t)(rel->r_info >> 32);
            const char *name = strtab + symtab[sym].st_name;
            void *hook = hook_for(name);
            if (!hook) continue;
            void **slot = (void **)(load_bias + rel->r_offset);
            if (*slot == hook) continue;
            uintptr_t page_start =
                    (uintptr_t)slot & ~((uintptr_t)page - 1);
            /* Restore the segment's original permissions,
               never force PROT_READ: .got.plt is normally
               RW and downgrading the page can fault the
               lazy-binding resolver or later linker writes
               to other slots in the same page, and shows as
               an anomalous maps entry (audit P0.3). */
            int orig_prot = PROT_READ;
            for (int k = 0; k < eh->e_phnum; k++) {
                if (ph[k].p_type != PT_LOAD) continue;
                uintptr_t seg_start = load_bias + ph[k].p_vaddr;
                uintptr_t seg_end = seg_start + ph[k].p_memsz;
                if ((uintptr_t)slot >= seg_start
                        && (uintptr_t)slot < seg_end) {
                    orig_prot = 0;
                    if (ph[k].p_flags & 4) orig_prot |= PROT_READ;
                    if (ph[k].p_flags & 2) orig_prot |= PROT_WRITE;
                    if (ph[k].p_flags & 1) orig_prot |= PROT_EXEC;
                    break;
                }
            }
            if (mprotect((void *)page_start, (size_t)page,
                    PROT_READ | PROT_WRITE) != 0)
                continue;
            *slot = hook;
            mprotect((void *)page_start, (size_t)page,
                    orig_prot);
            /* Slot address relative to library base: lets
               the log prove no slot outside the import GOT
               was rewritten (tgnet globals live in .got;
               static analysis 2026-12-17). */
            log_slot(name, (unsigned long)(
                    (uintptr_t)slot - load_bias));
            patched++;
        }
    }
    if (patched > 0) {
        log_line(path);
        log_num("  GOT slots patched: ", patched);
    }
    return patched;
}

static int already_patched(const char *path) {
    for (int i = 0; i < patched_file_count; i++)
        if (strcmp(patched_files[i], path) == 0) return 1;
    return 0;
}

static unsigned long parse_hex(const char *s) {
    unsigned long v = 0;
    while (*s) {
        char c = *s;
        unsigned long digit;
        if (c >= '0' && c <= '9') digit = (unsigned long)(c - '0');
        else if (c >= 'a' && c <= 'f')
            digit = (unsigned long)(c - 'a' + 10);
        else if (c >= 'A' && c <= 'F')
            digit = (unsigned long)(c - 'A' + 10);
        else break;
        v = (v << 4) | digit;
        s++;
    }
    return v;
}

static void patch_loaded_clone_libs(void) {
    if (!clone_lib_dir[0]) return;
    patch_lock_acquire();
    int fd = real_open("/proc/self/maps", 0 /*O_RDONLY*/);
    if (fd < 0) { patch_lock_release(); return; }
    static char buf[1048576];
    size_t total = 0;
    ssize_t n;
    while (total < sizeof(buf) - 1
            && (n = real_read(fd, buf + total,
                    sizeof(buf) - 1 - total)) > 0)
        total += (size_t)n;
    real_close(fd);
    buf[total] = 0;

    char *line = buf;
    while (line && *line) {
        char *next = strchr(line, '\n');
        if (next) *next = 0;
        /* line: start-end perms offset dev inode pathname */
        char *path = strchr(line, '/');
        if (path) {
            size_t plen = strlen(path);
            if (plen > 10
                    && strcmp(path + plen - 10, " (deleted)")
                            == 0)
                path[plen - 10] = 0;
        }
        if (path && strstr(path, clone_lib_dir) == path
                && strstr(path, ".so")) {
            /* offset field: third token; base mapping has
             * offset 00000000 */
            char *p = line;
            int spaces = 0;
            while (*p && spaces < 2) {
                if (*p == ' ') spaces++;
                p++;
            }
            unsigned long offset = parse_hex(p);
            unsigned long map_start = parse_hex(line);
            char patch_key[560];
            {
                size_t kl = 0;
                const char *pre = "base=";
                while (pre[kl]) { patch_key[kl] = pre[kl]; kl++; }
                char hex[20]; int hd = 0;
                unsigned long v = map_start;
                if (v == 0) hex[hd++] = '0';
                while (v > 0 && hd < 16) {
                    int digit = (int)(v & 0xf);
                    hex[hd++] = (char)(digit < 10
                            ? '0' + digit : 'a' + digit - 10);
                    v >>= 4;
                }
                while (hd > 0 && kl < 40)
                    patch_key[kl++] = hex[--hd];
                patch_key[kl++] = ' ';
                size_t pi = 0;
                while (path[pi] && kl < sizeof(patch_key) - 1)
                    patch_key[kl++] = path[pi++];
                patch_key[kl] = 0;
            }
            if (offset == 0
                    && !already_patched(patch_key)) {
                uintptr_t base = (uintptr_t)parse_hex(line);
                int patched = patch_library(base, path);
                patched_total += patched;
                if (patched_file_count < MAX_PATCHED_FILES) {
                    strncpy(patched_files[patched_file_count],
                            patch_key, 511);
                    patched_files[patched_file_count][511] = 0;
                    patched_file_count++;
                }
            }
        }
        line = next ? next + 1 : NULL;
    }
    patch_lock_release();
}

static void resolve_reals(void) {
    real_open = dlsym(RTLD_NEXT, "open");
    real_openat = dlsym(RTLD_NEXT, "openat");
    real_stat = dlsym(RTLD_NEXT, "stat");
    real_lstat = dlsym(RTLD_NEXT, "lstat");
    real_fstatat = dlsym(RTLD_NEXT, "fstatat");
    real_access = dlsym(RTLD_NEXT, "access");
    real_faccessat = dlsym(RTLD_NEXT, "faccessat");
    real_mkdir = dlsym(RTLD_NEXT, "mkdir");
    real_mkdirat = dlsym(RTLD_NEXT, "mkdirat");
    real_unlink = dlsym(RTLD_NEXT, "unlink");
    real_unlinkat = dlsym(RTLD_NEXT, "unlinkat");
    real_rename = dlsym(RTLD_NEXT, "rename");
    real_renameat = dlsym(RTLD_NEXT, "renameat");
    real_renameat2 = dlsym(RTLD_NEXT, "renameat2");
    real_readlink = dlsym(RTLD_NEXT, "readlink");
    real_readlinkat = dlsym(RTLD_NEXT, "readlinkat");
    real_fopen = dlsym(RTLD_NEXT, "fopen");
    real_opendir = dlsym(RTLD_NEXT, "opendir");
    real_chmod = dlsym(RTLD_NEXT, "chmod");
    real_chown = dlsym(RTLD_NEXT, "chown");
    real_lchown = dlsym(RTLD_NEXT, "lchown");
    real_truncate = dlsym(RTLD_NEXT, "truncate");
    real_symlink = dlsym(RTLD_NEXT, "symlink");
    real_link = dlsym(RTLD_NEXT, "link");
    real_execve = dlsym(RTLD_NEXT, "execve");
    real_dlopen = dlsym(RTLD_NEXT, "dlopen");
    real_dlerror = dlsym(RTLD_NEXT, "dlerror");
    real_creat = dlsym(RTLD_NEXT, "creat");
    real_mknod = dlsym(RTLD_NEXT, "mknod");
    real_mkfifo = dlsym(RTLD_NEXT, "mkfifo");
    real_read = dlsym(RTLD_NEXT, "read");
    real_write = dlsym(RTLD_NEXT, "write");
    real_close = dlsym(RTLD_NEXT, "close");
    real_fdopen = dlsym(RTLD_NEXT, "fdopen");
    real_getpid = dlsym(RTLD_NEXT, "getpid");
    if (!real_dlopen) {
        void *libdl = dlopen("libdl.so", RTLD_NOW);
        if (libdl) real_dlopen = dlsym(libdl, "dlopen");
    }
}

/* Config file lines (tab separated):
 *   LIBDIR\t<clone native lib dir>
 *   PROCNAME\t<guest process/package name>
 *   HOSTPKG\t<host package name>
 *   TMPDIR\t<clone dir for filtered /proc views>
 *   LOG\t<log file>
 *   MAP\t<presented>\t<physical>
 */
static void load_config(const char *config_path) {
    int fd = real_open(config_path, 0);
    if (fd < 0) return;
    static char buf[65536];
    size_t total = 0;
    ssize_t n;
    while (total < sizeof(buf) - 1
            && (n = real_read(fd, buf + total,
                    sizeof(buf) - 1 - total)) > 0)
        total += (size_t)n;
    real_close(fd);
    buf[total] = 0;
    char *line = buf;
    while (line && *line) {
        char *next = strchr(line, '\n');
        if (next) *next = 0;
        char *tab1 = strchr(line, '\t');
        if (tab1) {
            *tab1 = 0;
            char *rest = tab1 + 1;
            if (strcmp(line, "LIBDIR") == 0) {
                strncpy(clone_lib_dir, rest, 511);
                clone_lib_dir[511] = 0;
            } else if (strcmp(line, "PROCNAME") == 0) {
                strncpy(proc_name, rest, 255);
                proc_name[255] = 0;
            } else if (strcmp(line, "HOSTPKG") == 0) {
                strncpy(host_pkg, rest, 255);
                host_pkg[255] = 0;
            } else if (strcmp(line, "TMPDIR") == 0) {
                strncpy(tmp_dir, rest, 511);
                tmp_dir[511] = 0;
            } else if (strcmp(line, "LOG") == 0) {
                strncpy(log_path, rest, 511);
                log_path[511] = 0;
            } else if (strcmp(line, "MAP") == 0
                    && map_count < MAX_MAPS) {
                char *tab2 = strchr(rest, '\t');
                if (tab2) {
                    *tab2 = 0;
                    strncpy(map_from[map_count], rest, 511);
                    map_from[map_count][511] = 0;
                    strncpy(map_to[map_count], tab2 + 1, 511);
                    map_to[map_count][511] = 0;
                    map_count++;
                }
            }
        }
        line = next ? next + 1 : NULL;
    }
}

__attribute__((constructor))
static void mdauto_redirect_init(void) {
    resolve_reals();
    if (!real_open || !real_read) return;
    const char *config = getenv("MDAUTO_REDIRECT_CONFIG");
    if (!config || !config[0]) return;
    load_config(config);
    if (map_count == 0) return;
    log_line("MDAuto native redirect: config loaded");
    log_num("  mappings: ", map_count);
    patch_loaded_clone_libs();
    log_num("MDAuto native redirect: total GOT slots patched: ",
            patched_total);
}

int mdauto_redirect_patched_count(void) {
    return patched_total;
}

int mdauto_redirect_rescan(void) {
    patch_loaded_clone_libs();
    log_num("MDAuto native redirect rescan: total GOT slots "
            "patched: ", patched_total);
    return patched_total;
}


/* dlopen one guest library and GOT-patch it before ART calls
   its JNI_OnLoad. Plain dlopen runs only constructors; the
   guest's later System.loadLibrary triggers JNI_OnLoad with
   the redirectors already installed, so identity reads inside
   JNI_OnLoad (cmdline/maps/APK) see the presented guest
   identity. Returns total patched GOT slots, or -1 when the
   dlopen itself failed. */
int Java_com_mdauto_CloneV39_nativePreloadPatch(
        void *env, void *clazz, void *pathObj) {
    (void)clazz;
    if (!env || !pathObj || !real_dlopen) return -1;
    void **vtable = *(void ***)env;
    typedef const char *(*get_utf_fn)(void *, void *, void *);
    typedef void (*rel_utf_fn)(void *, void *, const char *);
    get_utf_fn get_utf = (get_utf_fn)vtable[169];
    rel_utf_fn rel_utf = (rel_utf_fn)vtable[170];
    const char *path = get_utf(env, pathObj, 0);
    if (!path) return -1;
    log_line("preload+patch dlopen:");
    log_line(path);
    void *handle = real_dlopen(path, RTLD_NOW);
    if (!handle) {
        log_line("preload+patch dlopen FAILED");
        if (real_dlerror) {
            const char *err = real_dlerror();
            if (err) log_line(err);
        }
        rel_utf(env, pathObj, path);
        return -1;
    }
    patch_loaded_clone_libs();
    log_num("preload+patch done, total GOT slots patched: ",
            patched_total);
    rel_utf(env, pathObj, path);
    return patched_total;
}

/* JNI vtable indices (jni.h): ExceptionCheck=228,
   ExceptionClear=17, GetStaticMethodID=113. Resolve
   ConnectionsManager.getInitFlags()I exactly as tgnet's
   registrar does; code 83 log proved mid==null at the
   CallStaticIntMethodV crash, so record whether the lookup
   itself succeeds from our library. */
int Java_com_mdauto_CloneV39_nativeProbeGetInitFlags(
        void *env, void *clazz, void *guestClass) {
    (void)clazz;
    if (!env || !guestClass) return -1;
    void **vtable = *(void ***)env;
    typedef void *(*get_mid_fn)(void *, void *,
            const char *, const char *);
    typedef int (*check_fn)(void *);
    typedef void (*clear_fn)(void *);
    get_mid_fn get_mid = (get_mid_fn)vtable[113];
    check_fn check = (check_fn)vtable[228];
    clear_fn clear = (clear_fn)vtable[17];
    void *mid = get_mid(env, guestClass, "getInitFlags", "()I");
    int pending = check(env);
    if (pending) clear(env);
    log_line(mid ? "probe getInitFlags mid=ok"
            : "probe getInitFlags mid=null");
    return mid ? 1 : 0;
}


int Java_com_mdauto_CloneV39_nativeProbeMethod(
        void *env, void *clazz, void *guestClass,
        void *nameObj, void *sigObj) {
    (void)clazz;
    if (!env || !guestClass || !nameObj || !sigObj) return -1;
    void **vtable = *(void ***)env;
    typedef const char *(*get_utf_fn)(void *, void *, void *);
    typedef void (*rel_utf_fn)(void *, void *, const char *);
    typedef void *(*get_mid_fn)(void *, void *,
            const char *, const char *);
    typedef int (*check_fn)(void *);
    typedef void (*clear_fn)(void *);
    get_utf_fn get_utf = (get_utf_fn)vtable[169];
    rel_utf_fn rel_utf = (rel_utf_fn)vtable[170];
    get_mid_fn get_mid = (get_mid_fn)vtable[113];
    check_fn check = (check_fn)vtable[228];
    clear_fn clear = (clear_fn)vtable[17];
    const char *name = get_utf(env, nameObj, 0);
    const char *sig = get_utf(env, sigObj, 0);
    void *mid = (name && sig)
            ? get_mid(env, guestClass, name, sig) : 0;
    int pending = check(env);
    if (pending) clear(env);
    if (name) rel_utf(env, nameObj, name);
    if (sig) rel_utf(env, sigObj, sig);
    return mid ? 1 : 0;
}

int Java_com_mdauto_CloneV39_nativeRedirectRescan(void *env,
        void *clazz) {
    (void)env;
    (void)clazz;
    return mdauto_redirect_rescan();
}
