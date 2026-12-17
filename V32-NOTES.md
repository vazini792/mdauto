# MDAuto v32 — clone provider attribution fix

User log on v31: identity correct (package
`org.telegram.messenger`, original hash/signature), AM/ATM/PM
proxies installed, but crash loop
`SecurityException: Package org.telegram.messenger does not
belong to 10637` at `ContentProviderProxy.call` ->
`Settings.NameValueCache.getStringForUser` -> `PhoneWindow`
`Activity.attach`; remote `AppOpsManager.checkPackage` /
`SettingsProvider.getCallingApplicationInfoOrThrow`.

## Root cause

v31 rewrote the calling package on IActivityManager /
IActivityTaskManager / IPackageManager calls, so
`getContentProvider` itself passed. But the subsequent provider
call never goes through those proxies: ContentResolver builds an
`AttributionSource` from the activity base ContextImpl (package =
original, created from the swapped LoadedApk) and passes it
straight to `IContentProvider.call/query/...`
(ContentProviderProxy). SettingsProvider validates that
attribution package against the calling uid (MDAuto's) and
throws during `Activity.attach` -> `PhoneWindow.<init>`, before
`onCreate`/fixup. The crash-loop guard also only engaged after
3 crashes, was keyed only by clone id (unresolvable in the
crashing process = guard mismatch), and never removed the clone
task, so the system kept relaunching the stub record.

Reference pattern (DO Multiple Space decompile in
`~/workspace/clone-source`, studied only, no code copied):
provider traffic is mediated by stub/proxy providers so the
system only ever sees the host identity, while the clone-facing
identity stays the original package. Reimplemented here in own
code at the IContentProvider boundary.

## Fix

- `wrapExternalProvider`: dynamic proxy over the external
  `IContentProvider` returned in the `ContentProviderHolder`
  from `getContentProvider`/`getContentProviderExternal`.
  Every call/query/insert/update/delete/batch/openFile/etc.
  rewrites an `AttributionSource` (uid/tag/next-chain preserved,
  Builder rebuild with field-mutation fallback) or legacy
  first-arg calling-package String from the original package to
  `com.mdauto` before delegating. `asBinder`/equals/hashCode
  keep real identity semantics.
- Clone's own providers are NOT wrapped: original authorities
  stay in-process with original authority/attribution; MDAuto
  stub providers routing into the clone are also untouched.
  Only system/external providers get host attribution.
- `wrapCachedExternalProviders`: sweeps ActivityThread
  `mProviderMap`/`mProviderMapByAuthority`/
  `mLocalProvidersByName`, wrapping cached external
  ProviderClientRecords (record + holder) acquired before the
  proxies existed. Runs after binder-proxy install, after
  provider-map install, and in activity fixup.
- `prewarmSettingsProvider`: before the identity swap, queries
  common Global/Secure/System keys through the HOST context,
  acquiring/wrapping the settings provider and filling
  `Settings.NameValueCache`, so the attach-time PhoneWindow
  query is cache-served or goes through the wrapped provider.
- `sanitizeBaseContextAttribution`: framework base ContextImpl
  `mBasePackageName`/`mOpPackageName` -> host,
  `mAttributionSource` cleared (host base at swap time, activity
  base in fixup). Clone-facing identity unchanged:
  `CloneContext.getPackageName()/getOpPackageName()`, LoadedApk/
  ApplicationInfo/PackageManager answers, original authorities,
  version and original signing-certificate hash all still
  present the original package exactly.
- Crash guard actually stops the loop: threshold 3 -> 2 crashes,
  backoff 45 s -> 90 s persisted, guard keyed by clone id AND
  slot (`slot<N>`, checked in `newActivity`, cleared together on
  resume/retry), `handleCrash` removes the clone task
  (`finishAndRemoveTask`) before showing the error screen once
  (deduplicated). Explicit Retry still clears the guard.

## Build / delivery

- Size 178,638,573 bytes (v31: 178,622,189; +16,384 zip
  alignment block, no filler), SHA256
  8f633ed4e7fb0ed33e65c4a561406def2ae8b699715b5cad93013b4027ad814b.
  Package com.mdauto, versionCode 39, versionName 32.0, minSdk
  24, targetSdk 28, same signing cert as v31 (SHA-256
  c0fda52e894a227de29a08e43b14252e9d6dfd605a02759b8d350672e64760eb,
  apksigner v2+v3 verify), zipalign OK; installs over v31
  preserving clones/data/logs/python/hosts. Entries 2,136,
  dex 6, class_defs 24,107 (v31: 24,106; +1 anonymous handler);
  new v32 methods confirmed in shipped dex.
- Download: https://github.com/vazini792/mdauto/releases/download/v32/MDAuto-v32.apk
  (GitHub asset size/digest verified identical to local file).
- Test: tools/test_clone_provider_attribution_v32.py — 19
  static source checks + crash-guard simulation. ALL PASS.
- Not run on a real phone yet. Retest: install over v31 ->
  launch the existing Telegram clone -> clone general log should
  show "Settings provider pre-warmed", "Provider cache sweep",
  "IContentProvider proxy installed for external authority
  settings", "Clone identity (v32)" with
  package=org.telegram.messenger and the original signature
  sha256; Telegram should open instead of the crash loop. If it
  still crashes, the loop must stop after the 2nd crash with the
  error screen shown once — send the clone crash/general log.
