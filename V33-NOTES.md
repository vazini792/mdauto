# MDAuto v33 — silent clone crash after "Clone loaded"

User log on v32: identity correct, Application.onCreate done,
"Clone loaded: 23 activities, 31 services, 6 providers, 25
receivers", then silent return to MDAuto, no crash log.
"Provider cache sweep failed: UnsupportedOperationException"
twice earlier.

## Audit / root causes found

1. **Sweep never ran.** ActivityThread provider maps are
   `android.util.ArrayMap`; `ArrayMap.EntrySet.toArray()` throws
   `UnsupportedOperationException` by design, and
   `new ArrayList<>(map.entrySet())` calls `toArray()`. The v32
   sweep died on its first map both times, so the cached
   Settings provider was never wrapped with host attribution.
2. **Attach-time attribution still original.**
   `LoadedApk.mBasePackageName` was set to the original package;
   `ContextImpl.createActivityContext` copies it into the
   activity base context, and PhoneWindow/ContentResolver build
   the `AttributionSource` validated against MDAuto's uid from
   it during `Activity.attach` — before `callActivityOnCreate`/
   fixup can sanitize anything. Now host package (framework
   surface only; `mPackageName`, ApplicationInfo, CloneContext,
   clone PackageManager, authorities, version and original
   signing-certificate hash unchanged).
3. **Silent-death paths.** Clone apps replace the default
   uncaught handler in Application/activity onCreate, so later
   Java crashes never reached `handleCrash`; native/system
   death runs no handler at all. Also lifecycle/crash went to
   separate logs, so the general log naturally stopped at
   "Clone loaded".

## Fix + logging

- Sweep copies entries through the iterator, per-entry
  isolation, per-map counts logged.
- Pre-attach hardening in `newActivity` before returning the
  activity: sweep + Settings pre-warm + sweep + host-base
  attribution sanitize + TCCL, so attach sees host attribution.
- Stage breadcrumb (`logs/stage.txt`, fsynced before each risky
  step) + `STAGE [...]` lines in the general log: launch,
  engine load, dex/native inventory, identity install,
  Application loadClass/instantiate/attachBaseContext, each
  provider loadClass + attachInfo/onCreate, Application
  onCreate start/done, clone-loaded, activity loadClass
  (static init/native), instantiate, returning-to-framework
  (next: Activity.attach), attach-done/fixup, onCreate
  start/done, onPostCreate, onResume/resumed, destroyed,
  crashed. Native lib inventory + `/proc/self/maps` loaded-.so
  snapshots after Application.onCreate, before activity
  loadClass, after activity onCreate.
- Crash handler re-wrapped after clone Application.onCreate
  and activity onCreate (previous handler logged, not
  delegated); crash/stage writes fsynced; own-uid logcat tail
  captured into crash log; error-screen launch failure logged
  instead of swallowed.
- Host-side silent-death detection (`checkCloneProcessDeaths`)
  from main-process start, clone-section resume (dialog shown)
  and clone-logs resume: breadcrumb state + slot process
  liveness + `ApplicationExitInfo` (API 30+, reason/status/
  description incl. REASON_CRASH_NATIVE/REASON_SIGNALED) +
  logcat tail written to crash/general logs, reported once,
  crash-loop guard fed. No silent return.

## Build / delivery

- Size 178,638,573 bytes (same as v32; zip alignment), SHA256
  fe635313e9cf4b383a185b03989c91eddf0e0b16533949a1b1d18ed76103b393.
  Package com.mdauto, versionCode 40, versionName 33.0, minSdk
  24, targetSdk 28, same signing cert as v32 (SHA-256
  c0fda52e894a227de29a08e43b14252e9d6dfd605a02759b8d350672e64760eb,
  apksigner v2+v3 verify), zipalign OK, aapt badging OK;
  installs over v32 preserving clones/data/logs/python/hosts.
  Entries 2,136, dex 6, class_defs 24,114 (v32: 24,107); new
  v33 methods/strings confirmed in shipped dex.
- Download: https://github.com/vazini792/mdauto/releases/download/v33/MDAuto-v33.apk
  (GitHub asset size/digest verified identical to local file).
- Test: tools/test_clone_silent_crash_v33.py — 38 static checks
  + sweep/death-decision simulations. ALL PASS.
- Not run on a real phone yet. Retest: install over v32 ->
  launch existing Telegram clone -> general log should show
  STAGE lines through activity-resumed and Telegram should
  open. If it still dies: open clone section (death dialog) and
  send general+crash logs; last STAGE line + exit record names
  the exact death point.
