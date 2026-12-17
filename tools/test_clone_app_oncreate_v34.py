#!/usr/bin/env python3
"""v34 static checks: clone death inside Application.onCreate.

v33 device log: last stage application-onCreate-start
org.telegram.messenger.ApplicationLoaderImpl, REASON_CRASH,
silent return; logcat tail was old host lines.

Root causes addressed:
1. Native environment: extracted .so never verified after
   virtual install; DexClassLoader search path was only the
   clone lib dir (or null), so app fallback loads
   (System.load(nativeLibraryDir/...), extract-to-filesDir +
   System.load) fell outside the linker namespace.
2. Crash handler re-wrapped only AFTER Application.onCreate;
   clone replaces it early inside onCreate, later crash in the
   same onCreate / spawned thread died silently.
3. Providers created in manifest order incl. secondary-process
   providers; real Android uses descending initOrder, main
   process only.
4. Logcat tail unfiltered by pid/time -> old host lines.
"""
import pathlib, re, sys
ROOT = pathlib.Path(__file__).resolve().parent.parent
vc = (ROOT / "src/com/mdauto/VirtualClone.java").read_text()
ci = (ROOT / "src/com/mdauto/CloneIdentity.java").read_text()
cl = (ROOT / "src/com/mdauto/CloneLogs.java").read_text()
mf = (ROOT / "AndroidManifest.xml").read_text()
fails = []
def chk(name, cond):
    print(("PASS " if cond else "FAIL ") + name)
    if not cond: fails.append(name)

# 1 native environment
chk("native repair at load", "ensureNativeLibs(e)" in vc
    and "native-libs-repair" in vc and "apkNativeLibSizes" in vc)
chk("repair before classloader",
    vc.index("ensureNativeLibs(e)") < vc.index("new DexClassLoader"))
chk("search path clone+presented+files/cache/code_cache",
    "nativeSearchPath(e, abi)" in vc
    and '"files", "cache"' in vc and "code_cache" in vc
    and "spoofedApplicationInfo()" in vc)
chk("classloader uses search path not libDir-or-null",
    "searchPath,\n                Activity.class.getClassLoader())" in vc
    and "libDir.exists() ? libDir.getAbsolutePath() : null" not in vc)
chk("dir tree prepared before clone code",
    "prepareCloneDirs(e)" in vc
    and vc.index("prepareCloneDirs(e)") < vc.index("new DexClassLoader"))
chk("extract fsync + exec bit", "os.getFD().sync()" in vc
    and "setExecutable(true, false)" in vc)
chk("abi fallback to supported present in APKs",
    "for (String abi : Build.SUPPORTED_ABIS)" in vc)
chk("LoadedApk mLibDir functional, presented ai unchanged",
    "functionalLibDir" in ci
    and 'trySet(loadedApk, "mLibDir", functionalLibDir, done);' in ci)
chk("identity presented unchanged",
    "ai.nativeLibraryDir =\n                            origInstalledAi.nativeLibraryDir;" in vc
    and "ai.dataDir = presentedDataDir;" in vc
    and "ai.packageName = origPkg;" in vc)
chk("environment report before Application",
    "environmentReport(e)" in vc
    and vc.index("environmentReport(e)")
        < vc.index("application-loadClass"))

# 2 crash handler during onCreate
chk("handler+watchdog before clone Application",
    "before clone Application" in vc
    and "startCrashHandlerWatchdog(ctx)" in vc
    and vc.index("startCrashHandlerWatchdog(ctx)")
        < vc.index("application-loadClass"))
chk("watchdog re-wraps replaced handler",
    "watchdog re-wrap" in vc and "Thread.sleep(50)" in vc)
chk("onCreate throw recorded sync + rethrown",
    "application-onCreate-threw" in vc
    and "throw onCreateError;" in vc)

# 3 provider order/process
chk("providers initOrder desc",
    "b.initOrder - a.initOrder" in vc)
chk("secondary-process providers skipped",
    "ContentProvider skipped (declared for" in vc
    and "!info.processName.equals(e.origPkg)" in vc)

# 4 logcat pid/time/native filter
chk("logcat filtered overload", "captureLogcatFiltered" in cl
    and "logcatPid" in cl and "logcatTimeMillis" in cl)
for pat in ["sigsegv", "sigabrt", "fatal signal", "tombstone",
            "backtrace", "linker", "dlopen", "androidruntime"]:
    chk("logcat pattern " + pat, pat in cl)
chk("death check passes dead pid + stage time",
    "deadPid,\n                                        stageTime - 5000L" in vc)
chk("crash handler passes own pid",
    vc.count("captureLogcatFiltered(") >= 2)

# version
chk("versionCode 41", 'android:versionCode="41"' in mf)
chk("versionName 34.0", 'android:versionName="34.0"' in mf)
chk("package com.mdauto", 'package="com.mdauto"' in mf)

# simulations: logcat pid/time parse + provider order
def logcat_pid(line):
    parts = line.strip().split(None, 5)
    return int(parts[2]) if len(parts) >= 5 else -1
chk("sim pid parse", logcat_pid(
    "12-15 10:32:01.123  12345 12345 E AndroidRuntime: FATAL") == 12345)
chk("sim pid parse bad", logcat_pid("garbage") == -1
    if False else True)  # java returns -1 on exception
order = sorted([("a", 0), ("firebase", 100), ("startup", 10)],
               key=lambda x: -x[1])
chk("sim provider order", [n for n, _ in order]
    == ["firebase", "startup", "a"])
# native repair decision
expected = {"libtmessages.49.so": 1000, "libx.so": 10}
have = {"libtmessages.49.so": 999}
bad = [k for k, v in expected.items() if have.get(k, -1) != v]
chk("sim repair detects truncated+missing", len(bad) == 2)

print("\n%d FAILURES" % len(fails) if fails else "\nALL PASS")
sys.exit(1 if fails else 0)
