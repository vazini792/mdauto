# v39 notes (2026-12-15)

DO-alignment round 2: the 1 partial + 16 remaining deviations from
DO-ALIGNMENT-AUDIT-V38.md. Full per-item status in
DO-ALIGNMENT-AUDIT-V39.md (5 done, 7 partial, 5 deliberate).

Implemented with MDAuto's own code (CloneV39.java + native/
mdauto_redirect.c); no proprietary DO code/native/text/assets.
Telegram v37/v38 path preserved: everything fail-open, native PLT
redirect opt-in per clone (default off), chooser interception only
when the clone is involved, virtual accounts/location/permission
denial inactive until configured.

- 32 slots (:p0..:p31); 202 distinct manifest permissions.
- Virtual server :x (Messenger IPC + ProxyCP provider + persisted
  state) and daemon FGS in :x; boot/package-replaced revival.
- Alarm/Job/PendingIntent virtualization via host stubs; alarms
  persisted and re-armed after reboot; jobs held by the system.
- Virtual Chooser / RequestPermission / AccountChooser activities;
  GMS sign-in bridge (host identity limit documented).
- Per-clone virtual accounts (SQLite), virtual location (menu),
  virtual permission denial.
- Native path redirection: path map + symlink farm + env always;
  own PLT/GOT redirect library (15,288 bytes, arm64) opt-in.
- SQLite registry dual-write (registry.db) with JSON backup and
  rebuild-from-DB; dex pre-warm (oat helper).
- Own AppComponentFactory + networkSecurityConfig.
- Slim arm64-v8a build only in the APK; other-arch project
  materials untouched.

APK: MDAuto-v39-arm64.apk, versionCode 46, versionName 39.0,
94,231,913 bytes, SHA256
8e9b8fc5b31acfbc194188941e657f6235e4fb4298294a921ab31f87e5112083.
Same package com.mdauto and same signing certificate as v38
(SHA-256 c0fda52e...60eb); installs over v38 preserving
clones/data/python/hosts. Not device-tested.
