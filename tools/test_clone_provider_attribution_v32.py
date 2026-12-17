#!/usr/bin/env python3
"""v32 provider-attribution fix test: static source checks +
crash-guard simulation (threshold 2, slot-keyed, backoff)."""
import os, time
ROOT = os.path.join(os.path.dirname(__file__), "..")
fails = []
def check(name, cond):
    print(("PASS " if cond else "FAIL ") + name)
    if not cond: fails.append(name)

ci = open(os.path.join(ROOT, "src/com/mdauto/CloneIdentity.java")).read()
vc = open(os.path.join(ROOT, "src/com/mdauto/VirtualClone.java")).read()
mf = open(os.path.join(ROOT, "AndroidManifest.xml")).read()

check("IContentProvider proxy wrapper", "wrapExternalProvider" in ci
      and '"android.content.IContentProvider"' in ci)
check("holder wrap on getContentProvider result",
      "wrapProviderHolder(e, result)" in ci)
check("clone-own authority skipped",
      "isCloneOwnAuthority" in ci
      and "e.providersByAuthority.containsKey(authority)" in ci)
check("stub/host provider skipped",
      "HOST_PKG.equals(providerPackage)" in ci)
check("attribution rewrite chain+tag+uid",
      "getNext" in ci and "setNext" in ci
      and "setAttributionTag" in ci)
check("attribution field fallback", '"mPackageName"' in ci
      and "mutate" in ci)
check("legacy calling-pkg first arg rewrite",
      "i == 0 && e.origPkg.equals(arg)" in ci)
check("provider cache sweep", "wrapCachedExternalProviders" in ci
      and '"mProviderMap"' in ci and '"mLocalProvidersByName"' in ci)
check("settings prewarm before swap",
      vc.index("prewarmSettingsProvider(e)")
      < vc.index("swapHostLoadedApkResources(e);"))
check("prewarm uses host context + Settings caches",
      "e.hostCtx.getContentResolver()" in ci
      and "Settings.Global.getString" in ci
      and "Settings.Secure.getString" in ci
      and "Settings.System.getString" in ci)
check("base context attribution sanitized",
      "sanitizeBaseContextAttribution" in ci
      and '"mAttributionSource", null' in ci)
check("fixup sanitizes + sweeps",
      "sanitizeBaseContextAttribution(e," in vc)
check("identity unchanged: CloneContext orig pkg/op",
      "public String getPackageName() {\n            return engine.origPkg;" in vc
      and "public String getOpPackageName() {\n            return engine.origPkg;" in vc)
check("identity report v32", "Clone identity (v32)" in ci)
check("version 39/32.0", 'versionCode="39"' in mf
      and 'versionName="32.0"' in mf)
check("crash threshold 2 backoff 90s",
      "CRASH_LOOP_THRESHOLD = 2" in vc
      and "CRASH_BACKOFF_MS = 90000L" in vc)
check("slot-keyed guard", '"slot" + slot' in vc
      and "cloneCrashLoopingSlot(hostCtx, slot)" in vc)
check("remove clone task on crash",
      "removeCloneTasks(ctx, slot, cloneId)" in vc
      and "finishAndRemoveTask" in vc)
check("error screen once dedupe kept",
      "errorScreenShownRecently" in vc)

# guard simulation mirroring the Java logic
WINDOW, BACKOFF, THRESH = 120000, 90000, 2
def looping(times, now):
    recent = [t for t in times if now - t < WINDOW]
    return len(recent) >= THRESH and now - max(recent) < BACKOFF
t0 = 1_000_000
check("sim: 1 crash relaunches", not looping([t0], t0 + 1000))
check("sim: 2nd crash stops loop", looping([t0, t0 + 3000], t0 + 4000))
check("sim: backoff expiry allows retry",
      not looping([t0, t0 + 3000], t0 + 3000 + BACKOFF + 1))
check("sim: old crashes outside window ignored",
      not looping([t0, t0 + 1000], t0 + WINDOW + BACKOFF))

print("ALL PASS" if not fails else f"{len(fails)} FAILURES")
raise SystemExit(1 if fails else 0)
