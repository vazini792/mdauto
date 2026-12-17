#!/usr/bin/env python3
"""v31 clone black-screen crash-loop fix test.

Static source checks for the root-cause fix (IActivityManager
proxy install via superclass-walking reflection, calling-package
rewrite original->host for system-server calls, provider-map /
process-name variants, hidden-API exemption, base ContextImpl
keeping host op package) and a simulation of the crash-loop
guard (record / backoff / dedupe / clear-on-resume-or-retry).
"""
import os, sys

ROOT = os.path.join(os.path.dirname(__file__), "..")
fails = []
def check(name, cond):
    print(("PASS " if cond else "FAIL ") + name)
    if not cond: fails.append(name)

ci = open(os.path.join(ROOT, "src/com/mdauto/CloneIdentity.java")).read()
vc = open(os.path.join(ROOT, "src/com/mdauto/VirtualClone.java")).read()
mf = open(os.path.join(ROOT, "AndroidManifest.xml")).read()

# --- proxy installation robustness ---
check("hidden-API exemption present", "setHiddenApiExemptions" in ci)
check("findMethodAny walks superclasses",
      "findMethodAny" in ci and "c = c.getSuperclass()" in ci)
check("no getDeclaredMethod(\"get\") on singleton (v30 bug)",
      'getDeclaredMethod(\n                    "get")' not in ci
      and 'singleton.getClass()\n                    .getDeclaredMethod("get")' not in ci)
check("AM singleton field variants",
      all(x in ci for x in ["IActivityManagerSingleton",
          "sActivityManagerSingleton", "gDefault", "sDefault"]))
check("ATM proxy installed", "IActivityTaskManager" in ci
      and "installActivityTaskManagerProxy" in ci)
check("proxy install verified by re-read",
      "installed and verified" in ci)
check("PM sPackageManager force-init",
      'findMethodAny(atClass, "getPackageManager")' in ci)

# --- calling-package rewrite ---
check("rewriteCallingPackage orig->host",
      "rewriteCallingPackage" in ci and "copy[i] = HOST_PKG" in ci)
check("getContentProvider clone-authority intercept",
      "cloneProviderHolder" in ci
      and '"getContentProvider".equals(name)' in ci)
check("destructive target methods not redirected",
      "DESTRUCTIVE_TARGET_METHODS" in ci
      and "killBackgroundProcesses" in ci)
check("AttributionSource rewrite", "rewriteAttributionSource" in ci)
check("AM call rewrites before delegate",
      "delegate(original, method,\n                rewriteCallingPackage(e, name, args))" in ci)

# --- identity unchanged for clone ---
check("base ContextImpl keeps host op/base package",
      'trySet(base, "mOpPackageName", HOST_PKG, done)' in ci
      and 'trySet(base, "mBasePackageName", HOST_PKG, done)' in ci)
check("no orig op-package swap left",
      'trySet(base, "mOpPackageName", e.origPkg' not in ci)
check("LoadedApk package still original",
      'trySet(loadedApk, "mPackageName", e.origPkg, done)' in ci)
check("identity report v31", "Clone identity (v31)" in ci)

# --- provider map / process name variants ---
check("ProviderKey constructed by types",
      "constructByTypes(keyClass, authority" in ci)
check("provider map field variants",
      "mProviderMapByAuthority" in ci and "mLocalProvidersByName" in ci)
check("process-name field variants",
      all(x in ci for x in ["sCurrentProcessName", "sProcessName"]))

# --- crash-loop guard ---
check("guard constants", "CRASH_LOOP_THRESHOLD = 3" in vc
      and "CRASH_BACKOFF_MS = 45000L" in vc)
check("handleCrash records + dedupes + clear task",
      "recordCloneCrash(ctx, cloneId)" in vc
      and "errorScreenShownRecently" in vc
      and "FLAG_ACTIVITY_CLEAR_TASK" in vc)
check("newActivity refuses relaunch in backoff",
      "cloneCrashLooping(hostCtx, cloneId)" in vc
      and "return new StubErrorActivity()" in vc)
check("resume clears guard", "clearCloneCrashGuard(hostCtx, loaded.cloneId)" in vc)
check("retry clears guard", "clearCloneCrashGuard(activity, cloneId)" in vc)
check("proxies installed before identity swap",
      vc.index("CloneIdentity.installBinderProxies(e);")
      < vc.index("swapHostLoadedApkResources(e);"))

# --- version ---
check("versionCode 38 / versionName 31.0",
      'android:versionCode="38"' in mf
      and 'android:versionName="31.0"' in mf)

# --- guard simulation (mirrors Java logic) ---
WINDOW, BACKOFF, THRESH = 120_000, 45_000, 3
def looping(times, now):
    recent = [t for t in times if now - t < WINDOW]
    return len(recent) >= THRESH and now - max(recent) < BACKOFF
t0 = 1_000_000
check("sim: 2 crashes not looping", not looping([t0, t0+1000], t0+2000))
check("sim: 3 crashes looping", looping([t0, t0+1000, t0+2000], t0+3000))
check("sim: backoff expiry allows relaunch",
      not looping([t0, t0+1000, t0+2000], t0+2000+BACKOFF+1))
check("sim: old crashes outside window ignored",
      not looping([t0, t0+1000, t0+2000], t0+WINDOW+5000))

print("ALL PASS" if not fails else f"{len(fails)} FAILURES: {fails}")
sys.exit(1 if fails else 0)
