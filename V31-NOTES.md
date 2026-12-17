# MDAuto v31 — clone black-screen crash-loop fix

User log on v30: identity correct (package
`org.telegram.messenger`, original hash), but repeated crash
`SecurityException: Given calling package org.telegram.messenger
does not match caller's uid` (host uid) at
`IActivityManager.getContentProvider` -> Settings provider ->
`PhoneWindow.<init>` / `Activity.attach`. Also logged:
`IActivityManager proxy install failed NoSuchMethod
ActivityManager$1.get`, process-name swap failed
(`sCurrentProcessName`), ProviderKey constructor failed. Black
screen crash loop, error screen never shown.

## Root cause

1. The IActivityManager proxy never installed: `get()` is
   declared on `android.util.Singleton`, not on the anonymous
   subclass `ActivityManager$1`, and v30 used
   `getDeclaredMethod("get")` on the subclass. Hidden-API
   restrictions on the user's Android version also blocked the
   ProviderKey constructor and the `sCurrentProcessName` swap.
2. Even installed, the v30 AM proxy delegated with the original
   arguments and only rewrote results, so
   `getContentProvider(caller, callingPackage=org.telegram.messenger,
   "settings", ...)` reached the system server, which validates
   the calling package against the process uid (MDAuto's) and
   threw during `Activity.attach` -> `PhoneWindow.<init>`,
   before `onCreate`.
3. The framework base `ContextImpl` had `mBasePackageName` /
   `mOpPackageName` swapped to the original package, which is
   exactly where the Settings-provider query took its calling
   package from.
4. Crash in `attach` (before `onCreate`) killed the process,
   the system relaunched the same activity record, and nothing
   stopped the loop or surfaced the error screen.

## Fix (own code; reference method only: framework binder
## proxies rewrite the calling package to the host package for
## system-server calls, clone-facing identity unchanged)

- Hidden-API exemption for the slot process
  (`VMRuntime.setHiddenApiExemptions`, with double-reflection
  fallback), plus tolerant reflection everywhere: method/field
  lookup walks superclasses, singleton holder class/field
  variants (`IActivityManagerSingleton`,
  `sActivityManagerSingleton`, `ActivityManagerNative.gDefault`,
  `sDefault`; `mInstance`/`instance`), proxy install verified by
  re-reading the singleton. `IActivityTaskManager` proxy added
  for activity starts on newer Android. IPackageManager proxy
  force-initialises `sPackageManager` when null.
- Calling-package rewrite before delegating: any
  original-package String argument (and `AttributionSource`
  package) becomes the host package `com.mdauto` for
  system-server calls (`getContentProvider`, `startActivity`,
  `startService`, `bindService`, `registerReceiver`, ...).
  Target-package methods are excluded; destructive target calls
  (`killBackgroundProcesses`, `forceStopPackage`,
  `clearApplicationUserData`) aimed at the original package are
  ignored, never redirected at the host or the original app.
- `getContentProvider` for a clone authority is served by the
  clone provider in-process (reflective `ContentProviderHolder`)
  even if the provider-map install fails.
- Provider map: map-field variants (`mProviderMap`,
  `mProviderMapByAuthority`, `mLocalProvidersByName`),
  ProviderKey / ProviderClientRecord constructed by parameter
  type across constructor variants.
- Process-name presentation: field variants
  (`sCurrentProcessName`, `sProcessName`, `currentProcessName`)
  after hidden-API exemption; real slot name stays cached for
  slot detection.
- Base `ContextImpl` keeps the HOST package in
  `mBasePackageName`/`mOpPackageName` (safety net for the
  attach-time Settings query). Clone-facing identity is
  unchanged: `CloneContext.getPackageName()/getOpPackageName()`
  still return the original package, LoadedApk/ApplicationInfo/
  PackageManager answers still present the original package,
  version, components, authorities and original signing
  certificate hash. Nothing about the clone identity changed.
- Binder proxies now install before the LoadedApk/context
  identity swap.
- Crash-loop guard (persisted per clone in host storage):
  crashes counted in a 120 s window; `handleCrash` shows the
  main-process error screen once (deduplicated) with
  `CLEAR_TASK`; at 3 crashes the clone activity is not
  relaunched during a 45 s backoff — the error screen shows
  instead of a black-screen loop. Successful `onResume` or an
  explicit Retry tap clears the guard.

## Build / delivery

- Size 178,622,189 bytes (same as v30; zip padding absorbs the
  change, no filler), SHA256
  5ef417a025b519d304c6954ee15147f690c6bd4340b91cb221b2864243140fce.
  Package com.mdauto, versionCode 38, versionName 31.0, minSdk
  24, targetSdk 28, same signing cert as v30 (SHA-256
  c0fda52e894a227de29a08e43b14252e9d6dfd605a02759b8d350672e64760eb,
  apksigner v2+v3 verify), zipalign OK; installs over v30
  preserving clones/data/logs/python/hosts. Entries 2,136,
  dex 6, class_defs 24,106 (same as v30); new v31 methods
  confirmed in shipped dex.
- Download: https://github.com/vazini792/mdauto/releases/download/v31/MDAuto-v31.apk
  (GitHub asset size/digest verified identical to local file).
- Test: tools/test_clone_crashloop_v31.py — 31 static source
  checks + crash-guard simulation. ALL PASS.
- Not run on a real phone yet. Retest: install over v30 ->
  launch the existing Telegram clone -> clone general log
  should show hidden-API exemption, "IActivityManager proxy
  installed and verified", process-name presentation and
  "Clone identity (v31)" with package=org.telegram.messenger
  and the original signature sha256; Telegram should open
  instead of the black-screen loop. If it still crashes, the
  error screen must now appear once (no loop) — send the clone
  crash/general log.
