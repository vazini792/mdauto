# MDAuto v36 notes (slim arm64 debug build)

## v35 on-device crash
Clone reached LaunchActivity resumed, then
ExceptionInInitializerError caused by SecurityException:
"Pkg com.mdauto cannot read channels for org.telegram.messenger"
at INotificationManager.getNotificationChannel
(NotificationManager.getNotificationChannel ->
LoggingNotificationManager). Also: "Clone error screen could not
start: ActivityNotFoundException explicit activity
{org.telegram.messenger/com.mdauto.VirtualClone$ErrorActivity}".

Root cause: NotificationManager passes the host op-package as
caller but the clone's original package as channel owner; the
system server validates the owner against the calling uid
(MDAuto's) and rejects. ErrorActivity intent was built with
new Intent(ctx, ...) where ctx.getPackageName() is the clone's
original package in the slot process.

## Fix (CloneIdentity.java / VirtualClone.java / CrashApp.java)
- installSystemServiceProxies(): in the slot process only, wrap
  ~38 system-service binder interfaces (INotificationManager,
  IAppOpsService, IAlarmManager, IJobScheduler, IClipboard,
  IAccountManager, IDevicePolicyManager, IPowerManager,
  IVibratorService, IWindowManager, IAudioService,
  ILocationManager, IConnectivityManager, IWifiManager,
  ISessionManager, IInputMethodManager, IUsageStatsManager,
  IShortcutService, IAppWidgetService, IContentService,
  IWallpaperManager, IPermissionManager, IRoleManager, search,
  print, telecom, telephony, bluetooth, nfc, camera, usb,
  storage, biometric, fingerprint, sensor-privacy,
  accessibility, display, input) in dynamic proxies rewriting
  package arguments (String/String[]/List/ComponentName/
  AttributionSource + package fields of LayoutParams, JobInfo,
  ShortcutInfo, WorkSource, Intent; mutated objects restored
  after the call) clone-original -> host for the system call
  only. Clone-facing package/version/authorities/original
  signing certificate hash unchanged.
- Installation: ServiceManager.sCache entry replaced with an
  IBinder proxy whose queryLocalInterface returns the service
  proxy (future Stub.asInterface calls), static service fields
  in manager holders repointed, and CloneContext.getSystemService
  patches every manager instance handed to clone code.
- Narrow safety net: a still-denied notification-channel
  read/create/delete returns a safe default instead of crashing
  the clone in a static initializer (logged).
- ErrorActivity (and CrashApp.CrashActivity) now addressed with
  an explicit host component com.mdauto/... .

## Slim arm64 debug variant
User request while debugging: only Termux arm64-v8a to reduce
size/download. build.sh MDAUTO_SLIM_ARM64=1 excludes
bootstrap-armeabi-v7a/x86/x86_64.zip and their libtermux.so at
build time only; project assets untouched, plain ./build.sh
still builds the full multi-arch APK. Asset name
MDAuto-v36-arm64.apk, versionCode 43, versionName 36.0, same
package/signing as v35, installs over v35 preserving
data/python/clones. Not device-tested.

## Build verification
MDAuto-v36-arm64.apk: 94,162,095 bytes (84,476,478 bytes /
~47% smaller than v35's 178,638,573), SHA256
27884153b6e4ae0eb01b60e7f218ac2ee2b4b8e431667aa34e12b78ff99205ff.
apksigner verify OK (v2+v3), certificate SHA-256 identical to
v35 (c0fda52e...60eb), zipalign -c OK, aapt badging
com.mdauto versionCode 43 versionName 36.0 minSdk 24 target 28.
APK contains only assets/bootstrap-arm64-v8a.zip +
lib/arm64-v8a/libtermux.so (armeabi-v7a/x86/x86_64 absent);
6 dex files, 24,118 class_defs (v35: 24,116). GitHub release
v36 asset size/digest verified identical to local.
