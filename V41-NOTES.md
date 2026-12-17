# v41 notes (2026-12-15)

Clone permission granting fixed end to end (user v37 Telegram log:
many permissions denied, MDAuto never asked/granted).

- Manifest permissions: source 202 -> 210 distinct, finished APK
  203 -> 211 uses-permission (aapt badging; +1 library-overlay
  entry in both). Added the legitimately declarable missing
  normal-level ones: com.google.android.c2dm.permission.RECEIVE,
  com.google.android.providers.gsf.permission.READ_GSERVICES,
  com.android.vending.BILLING, com.google.android.gms.permission
  .AD_ID, com.google.android.finsky.permission
  .BIND_GET_INSTALL_REFERRER_SERVICE,
  me.everything.badger.permission.BADGE_COUNT_READ/WRITE,
  com.android.launcher.permission.UNINSTALL_SHORTCUT.
  Signature/vendor permissions of other apps are not declared.
- New ClonePerms: classifies every permission the clone's own
  APK requests (archive base+splits, installed original fallback)
  as granted / virtual / runtime-missing / special-missing /
  denied-for-this-clone / ungrantable signature / undefined
  vendor / install-time denied.
- Per-clone permission center (clone menu -> Permissions):
  summary counts, grant-all-missing, per-permission grant and
  deny-for-this-clone, special-access deep links (overlay,
  install packages, all-files, notification listener,
  notifications, exact alarm, battery, usage access, write
  settings, DND, full-screen intent as applicable), honest
  virtual and cannot-be-granted sections. Grants go to MDAuto
  (host uid) and are used by the clone; stated in the UI.
- Runtime requestPermissions from a clone activity: forwarded
  to the host PermissionActivity, which now requests only the
  dangerous subset through the real system dialog and returns
  results in framework extras format so the clone's
  onRequestPermissionsResult fires with its own request code.
  Previously signature/normal permissions were mixed into the
  request and system denials were recorded as per-clone denials
  (poisoning later grants); both fixed.
- Pre-launch prompt: launching a clone with missing runtime
  permissions offers Grant and open / Open anyway / Cancel,
  with a per-clone don't-ask-again. Background launches are
  unchanged and never blocked.
- Safe virtual answers inside the clone (checkSelfPermission /
  checkPermission / checkCalling* / PackageManager
  .checkPermission / requestedPermissionsFlags): the clone's
  own signature permissions (e.g. Telegram MAPS_RECEIVE and
  DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION), launcher badge
  permissions, READ_CLIPBOARD. Dangerous permissions are never
  faked. Per-clone denial still wins over real and virtual.
- Honest limits: INTERACT_ACROSS_USERS(_FULL),
  READ_DEVICE_CONFIG and other signature/system/vendor
  permissions can never be granted to MDAuto; the center and
  the clone permission log mark them as such. Clone identity
  (package/hash/signature/version/authorities) unchanged;
  100 slots, per-clone logs/internet/clear preserved.
- Clone-load permission log now reports counts: granted /
  virtual / missing-but-grantable / cannot-be-granted, with a
  per-permission classification line.

APK: MDAuto-v41-arm64.apk (slim arm64-v8a Termux only, as v40),
versionCode 48, versionName 41.0, 94,313,833 bytes, SHA256
e1ee496ea8532cb16a0895ca4ca9e9d47f8c404c6ccd4759515bccaceb197720.
Same package com.mdauto and same signing certificate as v40
(SHA-256 c0fda52e...60eb, verified on the finished APK);
zipalign ok; minSdk 24 / targetSdk 28; only
assets/bootstrap-arm64-v8a.zip + lib/arm64-v8a present.
Installs over v40 preserving clones/data/python/hosts.
Not device-tested.
