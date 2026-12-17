# MDAuto v34 — clone death inside Application.onCreate

User log on v33: last stage `application-onCreate-start
org.telegram.messenger.ApplicationLoaderImpl`, system
REASON_CRASH, silent return; logcat tail was old host lines.

## Audit (Telegram ApplicationLoader.onCreate needs)
NativeLoader chain: System.loadLibrary("tmessages.<ver>") ->
extracted cache in filesDir -> extract from APK sourceDir +
System.load(filesDir/...) -> final loadLibrary. Also fallback
System.load(applicationInfo.nativeLibraryDir/...). Providers
(FirebaseInitProvider initOrder=100, AndroidX Startup, ML Kit)
must be created in descending initOrder, main process only.
Clone replaces the default uncaught handler early in onCreate.
DO/VirtualApp reference (architecture only, no code copied)
uses a native IO redirect so presented paths resolve to the
isolated physical paths; MDAuto has no native hook, so
functional dirs/search paths are widened instead and presented
identity stays exactly the original's.

## Root causes fixed
1. Native environment: extracted .so files were never verified
   after virtual install (stale/truncated/missing split libs
   reached onCreate), and the DexClassLoader native search
   path was only the clone lib dir (or null), so every
   fallback load above fell outside the linker namespace
   ("library not accessible for the namespace") inside
   onCreate. Now: verify name+exact size against copied
   base+split APKs at every load, re-extract + fsync + exec
   bit when bad, ABI fallback to first supported ABI present;
   search path = clone lib dir, presented original
   nativeLibraryDir, isolated files/cache/code_cache/no_backup;
   full isolated dir tree (files/cache/code_cache/databases/
   shared_prefs/external/obb) pre-created; LoadedApk.mLibDir
   functional clone lib dir (presented
   ApplicationInfo.nativeLibraryDir unchanged).
2. Crash handler was re-wrapped only AFTER Application.onCreate
   returned; clone replaces it early inside onCreate, so a
   crash later in the same onCreate or on a spawned thread
   died silently (REASON_CRASH, no log). Now handler +
   50 ms watchdog re-wrap installed before any clone code,
   for the life of the slot process; onCreate throw recorded
   synchronously (stage application-onCreate-threw + stack +
   loaded native libs + filtered logcat) and rethrown to the
   error screen.
3. Providers were created in manifest order including
   secondary-process (:push) providers. Now descending
   initOrder, main-process only, order logged.
4. Logcat tail unfiltered by pid/time. Now
   captureLogcatFiltered(pid, sinceMillis): dead/own pid lines
   plus fresh AndroidRuntime/FATAL/SIGSEGV/SIGABRT/fatal
   signal/tombstone/backtrace/linker/dlopen/UnsatisfiedLink/
   libc/DEBUG lines; host death check passes dead pid + stage
   time.
5. Presented-vs-physical environment report + provider order +
   native verify/search-path logged (fsync) before clone code.
   Process-name presentation also writes Application cached
   field variants.

Identity unchanged: package org.telegram.messenger (example),
version, signing hash/signature, authorities, presented
sourceDir/nativeLibraryDir/dataDir exactly the original's;
only system/external attribution is the host package. Clone
still runs inside MDAuto virtual space, not a separate APK.

## Build / delivery
- Size 178,638,573 bytes (same as v33; zip alignment), SHA256
  9544f50b50df6a4303b4c53a3e882fa59993237f3c4fd6fd913cde558c960694.
  Package com.mdauto, versionCode 41, versionName 34.0, minSdk
  24, targetSdk 28, same signing cert as v33 (SHA-256
  c0fda52e894a227de29a08e43b14252e9d6dfd605a02759b8d350672e64760eb,
  apksigner v2+v3 verify), zipalign OK, aapt badging OK;
  installs over v33 preserving clones/data/logs/python/hosts.
  Entries 2,136, dex 6, class_defs 24,116 (v33: 24,114); new
  v34 methods/strings confirmed in shipped dex.
- Download: https://github.com/vazini792/mdauto/releases/download/v34/MDAuto-v34.apk
  (GitHub asset size/digest verified identical to local file).
- Test: tools/test_clone_app_oncreate_v34.py — 38 checks
  (static + simulations). ALL PASS. v33 suite: only the old
  version check fails, as expected.
- Not run on a real phone yet. Honest limits: no native IO
  redirect (presented dataDir/sourceDir paths constructed
  directly by clone/native code, /proc/self/cmdline slot name,
  Environment external-storage original-package path are not
  redirected); GMS push/login, banking/signature-environment
  checks may still fail.
- Retest: install over v33 -> launch existing Telegram clone
  (no need to delete/re-add; native repair runs at load) ->
  general log should show native-libs-verify, environment
  report, provider order, application-onCreate-done,
  clone-loaded, activity-resumed and Telegram should open.
  If it still dies: send general+crash logs; last STAGE line
  (e.g. application-onCreate-threw / native-libs-repair) +
  filtered logcat + exit record names the exact death point.
