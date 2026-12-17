# MDAuto v30 — clone identity fix (package/hash never change)

User report on v29 (screenshot): Telegram+ info dialog showed
original `org.telegram.messenger`, clone
`org.telegram.messenger.clone1`, data path
`/data/user/0/com.mdauto/files/virtual/clones/org.telegram.messenger.clone1`.
Requirement: package and hash must never change from the original,
exactly the DO Multiple Accounts method (virtual PM answers +
native path redirect; see V29-NOTES.md scan). Own code only.

## Root cause

The internal registry/storage key itself was the suffixed package
name (`orig + ".clone" + n`, generated in `AppClone.nextCloneId`).
That one string was the registry key, the clone directory name,
the external/WebView dir suffix, the shortcut id, the log-export
header and the info-dialog "Clone:" line — so a purely internal
key leaked as if the clone's package and data path had changed,
even though the v29 identity layer already presented the original
package/signature to clone code.

## Fix per surface

- **Internal key**: opaque `slot_<16 hex>` (`VirtualClone.newCloneKey`),
  never derived from the package, never presented as a package.
  Clone ordinal kept as a plain `number` field (badge/label).
  Grep: the legacy suffix now exists only in legacy recognition
  (`isLegacyCloneId`/`legacyNumber`) for migration/alias lookup.
- **Migration** (`migrateLegacyIdentity`, idempotent, runs before
  first registry/records read in every process): registry entries,
  SharedPreferences records, clone dirs, external virtual dirs and
  WebView dirs keyed by the legacy name are renamed to a
  deterministic opaque key (`slot_` + SHA-256(legacy|installedAt)
  prefix, so an interrupted migration re-runs to the same target;
  merge if target exists). Data, logs, icon, customization,
  internet setting preserved. Legacy string is not stored
  anywhere afterwards; old shortcuts/intents resolve by
  original package + clone number (`findRegistry` alias,
  `resolveCloneId`). Migration logged to the clone general log
  without the legacy string.
- **Info dialog**: only original specs — Package (original),
  Version, Signature SHA-256 (persisted at virtual install from
  the original PackageInfo `sigSha256`; pre-v30 clones fall back
  to reading the installed original), Data dir
  (`/data/user/0/<orig>`), Components, In virtual space. No clone
  line, no slot process, no physical path.
- **ApplicationInfo presented to clone**: `dataDir` =
  original's (`origDataDir` registry field, else
  `/data/user/0/<orig>`), `deviceProtectedDataDir` =
  `/data/user_de/0/<orig>`, credential-protected = presented
  dataDir (v29 already: package/process/class/theme/icon/label/
  meta-data/SDK/flags, original source/split/native paths when
  installed copy matches). Functional Context dirs
  (files/cache/databases/shared_prefs/external) still return the
  real isolated paths — now under the opaque key — because a
  presented path cannot be opened without the reference engine's
  native open/stat redirect.
- **getPackageCodePath/getPackageResourcePath**: presented
  original `sourceDir` (same-version installed copy), copied-APK
  path only as physical fallback when the original is gone/updated.
- **PackageManager / binder proxies / provider authorities /
  process name / installer / signatures**: unchanged from v29 —
  original package, original signing certificates (hash exactly
  the original's), original authorities, original process-name
  presentation, original installer; host hidden.
- **Logs**: export header and logs-screen subtitle show label +
  original package only; identity report is now "Clone identity
  (v30)" with presented dataDir and original-certificate SHA-256;
  load/error messages name the original package, never the key.
- **Shortcuts/notifications/quick-switch**: ids/extras carry the
  opaque key (internal), labels unchanged; old shortcuts resolve
  via alias. Notification attribution remains the host uid/package
  at system level (unchanged honest limit).
- All previous features kept: clone grid/list, 7 log types,
  internet toggle, clear data/cache, customization, lock, lite,
  terminal, etc. Nothing removed or hidden.

## Honest physical limits (unchanged, need native hooks)

- `Process.myUid()` is MDAuto's uid; `/proc/self/cmdline` and the
  system process list show `com.mdauto:pN` (Java-level process
  name presents the original).
- Functional file paths (getFilesDir etc.) are the real isolated
  paths under MDAuto storage with the opaque key; hardcoded
  absolute `/data/user/0/<orig>/...` opens in clone/native code
  are not redirected (no native inline-hook engine), so they
  would hit the original app's dir and be denied. Identity specs
  (ApplicationInfo.dataDir, info dialog, identity report) present
  the original path exactly.
- Notifications/permission prompts/AppOps/GMS identity are the
  host's at system level; banking/signature-environment checks
  reading uid/process/installer from the system may still refuse.
- 12 slots, stub multiplexing, manifest receivers, alarms/jobs:
  as v25–v29.

## Build / delivery

- Size 178,622,189 bytes (same as v29; zip padding absorbs the
  change, no filler), SHA256
  17bdbad5b6b352a7e1b200f3885107bf486e7842286b9c0435196013bcffea57.
  Package com.mdauto, versionCode 37, versionName 30.0, minSdk 24,
  targetSdk 28, same signing cert as v29 (SHA-256
  c0fda52e894a227de29a08e43b14252e9d6dfd605a02759b8d350672e64760eb,
  apksigner v2+v3 verify), zipalign OK; installs over v29
  preserving clones/data/logs/python/hosts. Entries 2,136,
  dex 6, class_defs 24,106 (same as v29).
- Download: https://github.com/vazini792/mdauto/releases/download/v30/MDAuto-v30.apk
  (GitHub asset size/digest verified identical to local file).
- Test: tools/test_clone_identity_v30.py — migration fixture
  simulating the existing Telegram clone (registry/records/dirs/
  external/WebView, data/logs/internet/icon) run twice:
  opaque key, byte-preserved data, idempotent, no legacy string
  stored, alias resolves; plus 14 static source checks. ALL PASS.
  Dexdump confirms migrateLegacyIdentity/newCloneKey/
  resolveCloneId/signatureSha256/presentedDataDir in shipped dex;
  no `.clone<digit>` string in dex.
- Not run on a real phone yet. Retest: install over v29 → open
  clone info (only original package/hash/data dir) → launch the
  existing Telegram clone (data/session intact) → clone general
  log shows identity-migration line + "Clone identity (v30)"
  report with package=org.telegram.messenger and original
  signature sha256.
