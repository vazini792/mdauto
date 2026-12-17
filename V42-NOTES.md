# v42 notes (2026-12-15)

Clone permissions aligned exactly to the DO Multiple Space
pattern (deep scan in DO-PERMISSION-AUDIT-V42.md; original
MDAuto code/theme, no proprietary code/texts/native libs).

DO logic found:
- Dangerous list is a fixed 24 (+3 Bluetooth from SDK 31) = 27;
  host-requestable set = host manifest (200) intersected with it.
- checkPermission (IAM/IPM/IPermissionManager) answers granted
  virtually for ACCOUNT_MANAGER, any non-android.permission.*
  permission, a listed dangerous permission the host does not
  declare, HIDE_OVERLAY_WINDOWS held by host + requested by
  clone, and 18 GMS/system/Huawei packages. Otherwise the real
  host grant. INTERACT_ACROSS_USERS(_FULL) always denied.
- Clone-initiated requestPermissions is NOT intercepted: the
  framework intent passes to the system permission controller,
  the system dialog grants/denies the host, result returns to
  the clone with its own request code. No virtual dialog, no
  per-clone denial, no permission center, no per-clone grant DB
  (PackageUserState is 3 booleans; grants are host system state
  shared by all clones).
- Pre-launch: forced list from remote config, in-APK default
  READ_PHONE_STATE only, guide dialog first time / rationale,
  request 101, launch continues granted or denied. One-time
  POST_NOTIFICATIONS (4201) at loading. Legacy targetSdk<23
  clones: dangerous set requested at process creation via a
  translucent stub (999), 30 s wait, result ignored. Modern
  clones get no all-permissions pre-launch prompt.
- Special access: settings package: intents rewritten to host.

v41 deviations fixed (10): virtual Allow/Deny dialog removed,
per-clone denial recording/effect removed (registry data left
untouched, never applied), permission center removed from menu
and code, all-missing pre-launch prompt replaced by forced
READ_PHONE_STATE + guide, one-time POST_NOTIFICATIONS added,
legacy target<23 path added, virtual-grant rule completed,
check rule applied in Context/PM + IPM + IAM + permissionmgr
layers, settings intents rewritten to host package.
Preserved: 100 slots, exact clone identity, per-clone
logs/internet/clear, terminal/python, 210 distinct manifest
permissions (211 badging lines).

APK: MDAuto-v42-arm64.apk (slim arm64-v8a Termux only),
versionCode 49, versionName 42.0, 94,313,833 bytes, SHA256
b0c7c9e22e0bcf9011f6a17ebd3a9dce840a580a307bc9eeff10ff370d7b6e94.
Same package com.mdauto and same signing certificate as v41
(SHA-256 c0fda52e...60eb, verified on both finished APKs);
zipalign ok; minSdk 24 / targetSdk 28; only
assets/bootstrap-arm64-v8a.zip + lib/arm64-v8a present;
PermissionCenterActivity and CloneV39$PermissionActivity absent
from manifest and dex. GitHub release v42 asset size/digest
match local file. Installs over v41 preserving
clones/data/python/hosts. Not device-tested.
