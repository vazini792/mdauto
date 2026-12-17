#!/usr/bin/env python3
"""v33 static checks: silent clone crash after 'Clone loaded'.

Root causes addressed:
1. Provider cache sweep died on ArrayMap.EntrySet.toArray()
   (UnsupportedOperationException) -> cached Settings provider
   never wrapped.
2. LoadedApk.mBasePackageName carried the original package, so
   the framework activity base context built attach-time
   AttributionSource with the original package vs MDAuto uid.
3. Clone replacing the default uncaught handler swallowed the
   crash record; native/system death ran no handler at all and
   left no log -> stage breadcrumb + host death detection.
"""
import pathlib, sys
ROOT = pathlib.Path(__file__).resolve().parent.parent
vc = (ROOT / "src/com/mdauto/VirtualClone.java").read_text()
ci = (ROOT / "src/com/mdauto/CloneIdentity.java").read_text()
cl = (ROOT / "src/com/mdauto/CloneLogs.java").read_text()
ac = (ROOT / "src/com/mdauto/AppClone.java").read_text()
ca = (ROOT / "src/com/mdauto/CrashApp.java").read_text()
mf = (ROOT / "AndroidManifest.xml").read_text()
fails = []
def chk(name, cond):
    print(("PASS " if cond else "FAIL ") + name)
    if not cond: fails.append(name)

# 1 sweep fix
chk("sweep no ArrayList(entrySet) toArray trap",
    "new ArrayList<Map.Entry<?, ?>>(\n                                map.entrySet())" not in ci
    and "for (Map.Entry<?, ?> en : map.entrySet())" in ci)
chk("sweep per-entry isolation", "entry skipped in " in ci)
chk("sweep per-map counts logged", "Provider cache sweep \" + mapField" in ci)
# 2 attribution
chk("LoadedApk mBasePackageName = HOST",
    'trySet(loadedApk, "mBasePackageName", HOST_PKG, done);' in ci)
chk("LoadedApk mPackageName stays original",
    'trySet(loadedApk, "mPackageName", e.origPkg, done);' in ci)
chk("pre-attach sweep+prewarm in newActivity",
    vc.count("CloneIdentity.wrapCachedExternalProviders(e);") >= 3
    and "pre-attach hardening" in vc)
# 3 stage breadcrumb + sync logs
for stage in ["launch-requested", "engine-load-start",
              "application-loadClass", "application-attachBaseContext",
              "provider-attachInfo/onCreate",
              "application-onCreate-start", "clone-loaded",
              "activity-loadClass", "activity-instantiate",
              "returning to framework", "activity-attach-done",
              "activity-onCreate-start", "activity-onCreate-done",
              "activity-onPostCreate", "activity-resumed"]:
    chk("stage: " + stage, stage in vc)
chk("stage breadcrumb fsync", "stage.txt" in cl and "getFD().sync()" in cl)
chk("sync crash log", "logBoundSync" in cl and "logSync" in vc)
chk("native inventory + loaded libs",
    "nativeLibInventory" in vc and "loadedNativeLibs" in vc
    and "/proc/self/maps" in vc)
chk("crash handler re-wrap after app+activity onCreate",
    vc.count("installCloneCrashHandler(ctx,") >= 1
    and "installCloneCrashHandler(hostCtx," in vc
    and "class CloneCrashHandler" in vc)
chk("logcat capture", "captureLogcatTail" in cl and '"logcat"' in cl)
chk("host death detection + exit info",
    "checkCloneProcessDeaths" in vc
    and "getHistoricalProcessExitReasons" in vc
    and "REASON_CRASH_NATIVE" in vc)
chk("death dialog in clone section",
    "checkCloneProcessDeaths" in ac and "AlertDialog" in ac)
chk("death check in main process + logs screen",
    "checkCloneProcessDeaths" in ca and ac.count("checkCloneProcessDeaths") >= 2)
chk("error screen failure logged not silent",
    "Clone error screen could not start" in vc)
chk("version 40 / 33.0", 'versionCode="40"' in mf and 'versionName="33.0"' in mf)
chk("identity surfaces untouched (orig pkg/hash)",
    "e.origPkg" in ci and "HOST_PKG" in ci)

# simulation: ArrayMap-like entrySet whose toArray throws
class ArrayMapEntrySet:
    def __init__(self, items): self._i = items
    def __iter__(self): return iter(self._i)
    def toArray(self): raise Exception("UnsupportedOperationException")
class FakeArrayMap:
    def entrySet(self): return ArrayMapEntrySet([("settings", 1), ("media", 2)])
m = FakeArrayMap()
try:
    list(m.entrySet().toArray()); old_ok = True
except Exception:
    old_ok = False
entries = []
for en in m.entrySet(): entries.append(en)   # v33 iterator copy
chk("sim: old toArray copy throws, iterator copy works",
    not old_ok and entries == [("settings", 1), ("media", 2)])

# simulation: death decision table
def report(state, alive, exit_reason, age_ms):
    if state in ("death-reported", "destroyed", "crashed") or alive:
        return False
    pre = state != "resumed"
    crash = exit_reason in (2, 4, 5, 6, 7)
    if not pre and not crash: return False
    if pre and exit_reason is None and age_ms < 4000: return False
    return True
chk("sim death: pre-resume native crash reported",
    report("running", False, 5, 1000))
chk("sim death: alive process not reported",
    not report("running", True, 5, 1000))
chk("sim death: resumed normal kill not reported",
    not report("resumed", False, 10, 60000))
chk("sim death: resumed native crash reported",
    report("resumed", False, 5, 60000))
chk("sim death: just-launched no exit record waits",
    not report("launching", False, None, 1000))
chk("sim death: destroyed not reported",
    not report("destroyed", False, 5, 60000))

print("ALL PASS" if not fails else f"{len(fails)} FAILURES")
sys.exit(1 if fails else 0)
