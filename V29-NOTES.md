# MDAuto v29 — clone identity preservation (deep scan + implementation)

User report on v28: the Telegram clone opens, but the logic/structure
differ from DO-Multiple-Accounts-Pro and it "does the work wrong":
when cloning, nothing of the app must change — even the cloned app's
package and specifications must not differ from the installed app,
exactly like the reference, with details.

## 1) Deep scan of the reference identity method

Source: DO Multiple Space 4.68 decompile already on disk
(`~/workspace/clone-source/download.bin`, 51,076,836 bytes, jadx ZIP:
22,214 Java + 22,456 smali files; see CLONE-SOURCE-SCAN.md). This
scan targeted only identity preservation. Counts/structure:

- Manifest: 233 activities / 116 services / 104 providers /
  16 receivers / 200 permissions; 100 slot processes `:p0..:p99`
  plus `:p100` (ProxyCP) and `:x` (engine server) = 102 processes;
  per slot 1 StubActivity + 1 StubDialog + 1 StubService + 1 StubCP
  (authority `do.multiple.cloner.virtual_stub_N`, 100 authorities).
- Readable engine skeleton `com.polestar.clone`: 99 Java files
  (client 38, server 35, remote 14, helper 4, os 2, root 6). The
  rest of the engine is obfuscated into the flat `io` package
  (11,576 Java files), so exact proxy inventories are recovered
  from interface/annotation/string evidence, not clean source.
- Virtual package manager: a full AIDL-style interface
  (`com.polestar.clone.server.IPackageManager`, 31 references in one
  interface file) with getPackageInfo / getApplicationInfo /
  getActivityInfo / getServiceInfo / getProviderInfo /
  getReceiverInfo / getInstalledPackages / queryIntentActivities /
  queryIntentServices / queryIntentReceivers /
  queryContentProviders / resolveIntent / resolveService /
  resolveCP / isClonedAuthority / getNameForUid / getPackagesForUid
  / getPackageUid / checkPermission / getComponentEnabledSetting.
  The server side (`server/pm`, parser `VPackage` 585 lines,
  `PackageSetting`, `PackageUserState`, session installer) parses
  the clone APK itself and answers from the virtual package record,
  so the clone sees its original package name, version, components,
  authorities and signatures — never the host package.
- Framework service proxies: hook base with `@Inject/@SkipInject`
  (13 `@Inject` files in `io`), 27 `InvocationHandler`
  implementations and 7 `Proxy.newProxyInstance` sites in `io`;
  evidence for IPackageManager (31 refs), IActivityManager
  (55 refs), ActivityThread (20), LoadedApk (11),
  mBoundApplication, mInitialApplication, mInstrumentation,
  sPackageManager. `VirtualCore` additionally lists 17 system
  service `$Stub` interfaces it special-cases (network stats,
  biometrics, NFC, cross-profile, UWB, NSD, UiMode, AppSearch…).
  The activity-manager proxy rewrites intents/components between
  stub and original, running-process/task answers, and provider
  acquisition (`getContentProvider`, `resolveContentProvider`,
  `isClonedAuthority`); the package-manager proxy rewrites every
  identity query above.
- Process/application binding: `bindApplication` is reimplemented
  client-side (12 refs): AppBindData/LoadedApk are rebuilt for the
  clone (package name, ApplicationInfo, data dir, class loader
  with clone dex merged), `mInitialApplication` becomes the clone
  Application, and a custom Instrumentation (347-line readable
  wrapper) swaps stub activities for clone activities. Virtual
  uid/pid/user are modelled (`VUserHandle`, `getVUid`, `getVPid`,
  `getBaseVUid`).
- Provider identity: StubCP per slot (384 lines) with
  `_VA_|_init_process_` / `_VA_|_query_process_` call protocol;
  the AM/PM proxies map original authority -> stub authority so
  clone code querying its original authority reaches the clone
  provider, while the provider itself sees the original authority.
- Data-path identity: native engine (`libspc-native.so`, arm64
  only, 12 native methods: nativeHook/nativeHookNative/
  nativeRedirect/nativeReadOnly/nativeWhiteList/
  nativeGetRedirectedPath/nativeMark/nativeCheck + hidden-API
  accessors) inline-hooks open/openat/stat/access/mkdirat/
  unlinkat/renameat/readlinkat/execve/dlopen and redirects
  `/data/data/<orig>`, `/data/user/0/<orig>`, `/data/user_de/0/…`,
  `/data/app/…` paths to the virtual data dir, so even native code
  and hardcoded paths see the original layout. `onGetUid` /
  `onGetCallingUid` / `onKillProcess` fake uid/process identity
  natively.
- Install/launch flow: virtual install parses the APK into a
  `VPackage` record persisted in `packages.ini`/`package-v5.ini`
  (server/pm), assigns a virtual user/slot, copies/extracts under
  the host's `virtual/` tree; launch binds the clone Application
  in a stub slot process through the proxies above. No system
  install, no package rename, no re-signing of the clone.

Proprietary boundary unchanged: no code, native library, texts,
icons or resources were copied. The patterns above (virtual PM
answers, binder proxies, provider authority mapping, LoadedApk
identity, dex merge) are reimplemented from scratch in
`CloneIdentity.java` + `VirtualClone.java`.

## 2) v28 deviations found (where the host identity leaked)

1. `CloneContext.getPackageManager()` was not overridden: clone
   code got the real PackageManager. `getPackageInfo(orig)` answered
   with the *original installed app's* record (original dataDir),
   `getPackageInfo("com.mdauto")` exposed the host,
   `getNameForUid(myUid)` / `getPackagesForUid(myUid)` said
   `com.mdauto`, `resolveContentProvider(origAuthority)` pointed at
   the original app, installed-package lists contained the host.
2. `getContentResolver()` was the host resolver with no authority
   routing: `content://<original authority>` queries from the clone
   reached the **original app's provider** (e.g. Telegram
   FileProvider), not the clone provider — wrong data, wrong app.
3. `getOpPackageName()` delegated to the host base context:
   `com.mdauto`.
4. `ApplicationInfo` spoofing was partial: sourceDir/split dirs
   were the copied APK paths under `com.mdauto` storage,
   nativeLibraryDir the extracted clone lib dir, no
   deviceProtectedDataDir, archive parse requested no signatures,
   so `PackageInfo.signatures/signingInfo` were absent; component
   infos carried an archive ApplicationInfo, not the spoofed one.
5. LoadedApk swap (v28) repointed only resources; `mPackageName`,
   `mApplicationInfo`, `mDataDir`, `mLibDir`, bind-data
   `appInfo/processName`, base-context package names and
   `mInitialApplication` stayed the host's, so framework-created
   contexts and `ActivityThread.currentApplication()` presented
   MDAuto. `Application.getProcessName()` said `com.mdauto:pN`.
6. No binder proxies: code bypassing the clone context (base
   context, framework helpers) saw host identity;
   `ActivityManager.getRunningAppProcesses()` showed
   `com.mdauto:pN` with pkgList `com.mdauto`.
7. Host class loader could not resolve clone classes; framework
   reflective loads by clone class name failed.
8. URI permission grants for clone authorities went to the
   original provider; stub `applyBatch` passed stub-authority Uris
   to the clone provider.

## 3) v29 implementation (own code, same method)

New `src/com/mdauto/CloneIdentity.java` (~1,900 lines) plus
VirtualClone wiring; installed before the clone Application and
providers are created, in the slot process only:

- **ClonePackageManager** (all abstract PackageManager methods):
  original package answered from the clone's parsed package —
  package name, versionCode/Name + longVersionCode, signatures and
  signing certificates (archive parse now requests
  GET_SIGNATURES/GET_SIGNING_CERTIFICATES/GET_CONFIGURATIONS),
  activities/services/providers/receivers with original package,
  process names (incl. `:suffix`), authorities and spoofed
  ApplicationInfo; requested permissions; firstInstall/lastUpdate
  and installer of the original; launch intent component
  `orig/launcher`; resolve/query results rewritten to clone
  component infos; `resolveContentProvider(original authority)`
  returns the clone provider info; `queryContentProviders(myUid)`
  returns clone providers; `getPackageUid(orig)` = real process
  uid; `getNameForUid/getPackagesForUid(myUid)` = original package;
  `checkPermission(perm, orig)` answered with the host grants the
  clone actually runs with; `checkSignatures` compares the clone's
  real signatures; component/application enabled settings are
  virtual (original app untouched); resources/icon/label/text/xml
  for the original package resolve from clone resources. The host
  package is hidden (NameNotFound / filtered from lists).
- **ApplicationInfo**: original package/process/class/theme/icon/
  label/meta-data/SDK/flags; original sourceDir/publicSourceDir/
  splitSourceDirs/splitNames/nativeLibraryDir when the installed
  copy is the same version (copied paths otherwise, e.g. original
  uninstalled — registry now persists the installed identity specs
  at virtual-install time); dataDir/deviceProtectedDataDir = the
  isolated clone dir; uid = real process uid; FLAG_INSTALLED set,
  FLAG_STOPPED cleared.
- **Provider map**: clone providers registered in
  `ActivityThread.mProviderMap` under their **original
  authorities**, so any ContentResolver in the process querying
  `content://<original authority>` reaches the clone provider
  in-process with the Uri authority unchanged. Stub authorities
  remain the external entry point; grants/checks for clone
  authorities are rewritten to the stub authority; stub
  `applyBatch` rewrites operation Uris back to the original
  authority.
- **Binder proxies**: `IPackageManager` dynamic proxy replaces
  `ActivityThread.sPackageManager` and the host PM's `mPM`;
  intercepts getPackageInfo/getApplicationInfo/component infos/
  resolveContentProvider/queryContentProviders/checkPermission/
  getPackageUid/getInstallerPackageName/installed lists for the
  original package (host hidden only to clone-code callers, so
  framework internals keep real values). `IActivityManager` proxy
  rewrites the own running-process entry (processName + pkgList =
  original), running services and memory state. Everything else
  delegates untouched; every install step is best-effort and logged
  to the clone logs, with the clone-context layer as fallback.
- **LoadedApk/bind identity**: mResDir/mSplitResDirs/mAssets
  (v28) + mPackageName, mApplicationInfo, mDataDir, mLibDir;
  registered under the original package in `mPackages`/
  `mResourcePackages`; AppBindData appInfo/processName; base
  ContextImpl mBasePackageName/mOpPackageName/mPackageInfo;
  `mInitialApplication` + LoadedApk.mApplication = clone
  Application; `sCurrentProcessName` = original package so
  `Application.getProcessName()` presents the original (real slot
  name cached first for slot detection; registry paths use the
  host files dir captured before the swap).
- **Dex merge**: clone dex elements + native lib dirs appended to
  the host PathClassLoader after host elements (stub classes keep
  loading from host dex; clone DexClassLoader remains loader of
  record for clone code).
- **CloneContext**: getPackageManager, getOpPackageName =
  original, attribution tag/context, createPackageContext(host)
  throws NameNotFound, URI-permission rewriting (above).
- **Identity report** written to the clone general log at load
  (package, version, SDKs, processName, uid vs original uid,
  source/split/native/data paths, class/theme/icon, signature
  count + SHA-256, installer, install/update times, component
  counts and authorities), plus a PM identity check line in the
  activity-fixup lifecycle log — so the on-device retest can verify
  specs from the clone logs screen without ADB.

## 4) Honest limits (unchanged where native hooks would be needed)

- `Process.myUid()` is MDAuto's uid (ApplicationInfo.uid matches
  it for internal consistency; original uid is logged). No native
  `onGetUid` hook.
- `/proc/self/cmdline` and the system process list still show
  `com.mdauto:pN`; only Java-level presentation
  (`Application.getProcessName`, running-process answers through
  the proxy, ApplicationInfo.processName) shows the original.
- dataDir path is the isolated clone directory under MDAuto
  storage, not `/data/data/<orig>`; no native path redirect, so
  hardcoded absolute paths in clone/native code are not rewritten.
- Notifications, runtime-permission prompts and AppOps attribution
  are made by the system under MDAuto's uid/package; Google Play
  services / Firebase identity is MDAuto's (push/sign-in may fail);
  banking/signature-environment checks that read uid, process or
  installer from the system (not from PackageManager answers) may
  still refuse.
- External processes resolving the original authority still reach
  the original app (correct separation); only in-process queries
  and the stub authorities reach the clone provider.
- 12 slots (vs reference 100), 4 stub services / 8 stub providers
  per slot multiplexed, clone multi-process components share the
  slot process, manifest receivers get no system broadcasts,
  alarms/PendingIntents/jobs created by clone code point at the
  original package — as in v25–v28.

## 5) Build / delivery

- Size 178,622,189 bytes (+16,384 vs v28; zip padding absorbs the
  identity-layer code, no filler), SHA256
  94dfcdf6ca0d55c9cd04ceec71bf89751593161bc040edefa3aada2bf6f129bb.
  Same package com.mdauto, versionCode 36, versionName 29.0,
  minSdk 24, targetSdk 28, same signing cert as v28 (SHA-256
  c0fda52e894a227de29a08e43b14252e9d6dfd605a02759b8d350672e64760eb,
  apksigner v2+v3 verify), zipalign OK; installs over v28
  preserving data/home/hosts/keys/installed packages and clones.
  Entries 2,136, dex 6 (same as v28), class_defs 24,106.
- Download: https://github.com/vazini792/mdauto/releases/download/v29/MDAuto-v29.apk
  (GitHub asset size/digest verified identical to local file).
- Test: tools/test_clone_identity_v29.py (identity-answer model +
  31 static source/manifest checks) ALL PASS; dexdump confirms
  CloneIdentity, ClonePackageManager, installBinderProxies,
  installProviderMap, mergeDexElements, swapLoadedApkIdentity and
  identityReport in the shipped dex, plus stub/clone/terminal
  classes. Not run on a real phone yet: user to install over v28,
  launch the existing Telegram clone, then check its general log
  for the "Clone identity (v29)" report and the lifecycle log
  pmPackageInfo line.
