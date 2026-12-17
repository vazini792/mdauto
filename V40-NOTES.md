# v40 notes (2026-12-15)

Clone slots completed to 100 (user request: "اسلات‌ها را کامل کن";
DO Multiple Space reference has 100 slots, v39 had 32).

- 100 slot processes :p0..:p99, each with the same 16 stub
  components as before: 3 stub activities (normal/dialog/
  translucent), 4 stub services, 8 stub providers
  (authorities com.mdauto.vstubN_0..7), 1 stub receiver.
  Total stub components 1600 (was 512); manifest totals:
  369 activities (+7 aliases), 435 services, 804 providers,
  140 receivers = 1755 components (was 667).
- Existing slots 0..31 are byte-identical in the manifest and
  unchanged in code (diff vs v39: only SLOTS 32->100, version,
  comments/texts, and the added slots 32..99). Existing clones
  keep their slot index, data, session and identity
  (package/hash/signature/authorities exactly the original app;
  Telegram path untouched).
- Allocation/freeing were already slot-index generic:
  assignSlot returns the lowest free slot and -1 when full
  (callers show a clear "all 100 clone slots are used" error,
  never a silent shared slot); close/delete/clear/refresh kill
  exactly that clone's slot process via its registry slot;
  daemon (:x) / alarm / job / PendingIntent revival builds stub
  component names from the registry slot, so slots 32..99 revive
  the same way. Per-clone logs/internet/clear are keyed by clone
  id, unaffected.
- Size impact: source manifest 218,642 -> 523,703 bytes;
  binary manifest in APK 230,544 -> 505,808 bytes; whole APK
  only +65,536 bytes vs v39 (compressed). No runtime cost for
  unused slots: processes start on demand only; install-time
  package parsing sees ~1088 more components.
- Slim arm64-v8a Termux only, as in v39 (other archs not
  restored).

APK: MDAuto-v40-arm64.apk, versionCode 47, versionName 40.0,
94,297,449 bytes, SHA256
f3d7f70b68c4c05c8371744fb95f917ccb51c167b8b3293fd5333292c0b3629d.
Same package com.mdauto and same signing certificate as v39
(SHA-256 c0fda52e...60eb, verified on the finished APK);
zipalign ok; installs over v39 preserving clones/data/python/
hosts. Not device-tested.
