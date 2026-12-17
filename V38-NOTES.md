# MDAuto v38 notes (slim arm64, DO-alignment audit)

Full audit: DO-ALIGNMENT-AUDIT-V38.md — 24 deviations found
(3 critical, 7 high, 8 medium, 6 low); 7 fixed fully in v38,
1 partially (permissions), 16 remaining (5 deliberate omissions:
ads/VIP/Firebase, Compose, clone limit/paywall, targetSdk 28 for
the terminal, per-slot taskAffinity).

Fixed with MDAuto's own code (no DO code/native/text copied):
- Clone manifest broadcast receivers now receive implicit/system
  broadcasts: intent filters parsed from the clone's own binary
  AndroidManifest.xml, registered dynamically in the slot process
  after Application.onCreate (NOT_EXPORTED, fresh instance per
  broadcast, PendingResult handed over for goAsync, other-process/
  disabled/lite-blocked receivers skipped, failures logged).
- Stub activities carry the reference configChanges set +
  supportsPictureInPicture (36 stubs): rotation / night mode /
  locale / font scale no longer recreate the clone activity.
- Close-clone lifecycle: stopCloneProcess kills only the clone's
  slot process; new "Close clone" menu item; delete, clear-data
  and virtual-install refresh stop the running clone first.
- Slot exhaustion no longer silently shares a slot process
  between two clones; clear "all 12 slots used" error instead.
- PackageChangeReceiver (PACKAGE_ADDED/REPLACED/REMOVED): marks
  clones update-pending + writes to the clone general log; launch
  refresh (data kept) already existed. Original removed: clone
  keeps its virtual copy, logged.
- largeHeap + preserveLegacyExternalStorage on the application.
- 8 more clone-covering permissions (105 total vs reference 200;
  most of the gap is signature/launcher/Google-auth permissions
  that cannot be granted; modern runtime coverage is fuller).

Untouched v37 Telegram path: host attribution, notification
proxy, full 159-method PackageManager, provider initOrder,
native verify, crash watchdog, error screen. Per-clone logs,
internet toggle, clear data/cache and clone list kept. Clone
package/hash/signature/version/authorities unchanged.

## Build verification
MDAuto-v38-arm64.apk: 94,162,095 bytes (same size as v37 slim;
added dex/manifest absorbed by signing/alignment padding),
SHA256 bf347e91c08f2e60c1660ae90fcd74c3db6de5bb8a4cfef07f6f407a3d6d952d.
apksigner verify OK (v2+v3), certificate SHA-256 identical to v37
(c0fda52e...60eb), zipalign -c OK, aapt badging com.mdauto
versionCode 45 versionName 38.0 minSdk 24 target 28. Only
assets/bootstrap-arm64-v8a.zip + lib/arm64-v8a/libtermux.so;
6 dex files; new code strings confirmed in classes5.dex.
GitHub release v38 asset size/digest verified identical to local.
Not device-tested.
