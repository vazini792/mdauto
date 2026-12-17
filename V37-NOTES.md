# MDAuto v37 notes (slim arm64 debug build)

## v36 on-device crash
Notification-channel crash fixed; Telegram clone LaunchActivity
resumed, then crashed on a Telegram background thread with
UnsupportedOperationException: "getPackageInfo not implemented in
subclass" (PackageManager.getPackageInfo).

Root cause: ClonePackageManager implemented the int-flag
PackageManager overloads, but not the API 33+ flag-object
overloads (getPackageInfo(String, PackageInfoFlags) etc.). The
framework base class implements those by throwing
UnsupportedOperationException("... not implemented in subclass"),
so any modern app using the flag-object form crashed the clone.

## Fix (CloneIdentity.java, ClonePackageManager)
Implemented the complete remaining PackageManager surface
(64 new overrides), audited against the API 35 android.jar:
after the change all 159 public PackageManager methods are
declared in ClonePackageManager (verified with javap on the
compiled class; only the constructor is absent), so no
PackageManager call from clone code can hit the base-class
"not implemented in subclass" throw.

- Flag-object overloads (API 33+): getPackageInfo(String /
  VersionedPackage, PackageInfoFlags), getApplicationInfo
  (ApplicationInfoFlags), getActivityInfo / getReceiverInfo /
  getServiceInfo / getProviderInfo / resolveContentProvider /
  queryContentProviders (ComponentInfoFlags), getInstalledPackages
  / getPackagesHoldingPermissions / getSharedLibraries /
  getPackageArchiveInfo / getPackageGids / getPackageUid
  (PackageInfoFlags), getInstalledApplications
  (ApplicationInfoFlags), resolveActivity / resolveService /
  queryIntentActivities / queryIntentServices /
  queryIntentContentProviders / queryBroadcastReceivers /
  queryIntentActivityOptions(List form) (ResolveInfoFlags),
  getResourcesForApplication(ApplicationInfo, Configuration).
  Clone package answered from the virtual record (original
  package/version/signature/components/authorities unchanged),
  host package hidden (NameNotFound / filtered from lists),
  other packages delegate to the real PackageManager with the
  original flag object, falling back to the int-flag form if
  the real implementation ever lacks the overload.
- hasSigningCertificate(String/int, byte[], int): clone checked
  against its original signatures (raw X.509 and SHA-256 forms),
  host hidden, others delegate with manual fallback.
- getInstallSourceInfo (original's install source; synthesized
  from the recorded installer if the original app is gone),
  isPackageSuspended(String)/(), getSuspendedPackageAppExtras,
  isPackageStopped, isAppArchivable, getArchivedPackage,
  relinquishUpdateOwnership, isDeviceUpgrading,
  getSyntheticAppDetailsActivityEnabled,
  getLaunchIntentSenderForPackage.
- Permissions: getPlatformPermissionsForGroup,
  getGroupOfPlatformPermission,
  get/add/removeWhitelistedRestrictedPermission,
  set/isAutoRevokeWhitelisted(String) and (), 
  getBackgroundPermissionOptionLabel (clone mapped to host
  grants, host hidden).
- getInstalledModules, setComponentEnabledSettings(List)
  (routed through the virtual per-component state),
  requestChecksums (original APK checksums = clone's; empty
  callback instead of crash if original gone),
  isDefaultApplicationIcon, setMimeGroup/getMimeGroup
  (virtual per-clone map, host untouched), getProperty x2,
  queryApplication/Activity/Provider/Receiver/ServiceProperty
  (host filtered), canPackageQuery x2, parseAndroidManifest.
Every delegation that could throw UnsupportedOperationException
from a subclass implementation has a sensible fallback
(int-flag form, empty list/set, false, or NameNotFound where
that is the documented semantics).

## Slim arm64 debug variant
Same as v36: MDAUTO_SLIM_ARM64=1 keeps only
assets/bootstrap-arm64-v8a.zip + lib/arm64-v8a/libtermux.so in
the APK; other-arch assets remain in the project untouched and
a plain ./build.sh still builds the full multi-arch APK.
Asset name MDAuto-v37-arm64.apk, versionCode 44, versionName
37.0, same package/signing as v36, installs over v36 preserving
clones/data/python/hosts. Not device-tested.

## Build verification
MDAuto-v37-arm64.apk: 94,162,095 bytes (exactly the same size
as v36 slim; the added dex code was absorbed by APK signing/
alignment padding - classes.dex grew, class distribution across
the 6 dex files shifted), SHA256
7e0b75f5b67f1022f27ab0dfae25cfd22d64d3fdaed7128b7fc8bdf9497a9a24.
apksigner verify OK (v2+v3), certificate SHA-256 identical to
v36 (c0fda52e...60eb), zipalign -c OK, aapt badging com.mdauto
versionCode 44 versionName 37.0 minSdk 24 target 28. APK
contains only assets/bootstrap-arm64-v8a.zip +
lib/arm64-v8a/libtermux.so (armeabi-v7a/x86/x86_64 absent);
6 dex files; PackageInfoFlags reference confirmed present in
classes5.dex (absent in v36). GitHub release v37 asset
size/digest verified identical to local.
