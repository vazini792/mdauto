# v43 notes (2026-12-15)

## Multi Parallel source study
- File: Multi Parallel.zip from pixeldrain 5hhzhuQT, 32,998,614
  bytes, SHA256 dcde9ff354e22daed882213af922d72a4d298283c97d8d88229509ecbbe63bc9;
  jadx decompile output (sources/ + smali/ +
  resources/, 29,050 entries, ANDROID-RECONSTRUCTION.txt: 116 method
  reconstructions failed, 2,408 engine errors), NOT original source,
  no Gradle project.
- App: Multi Parallel, package multi.parallel.dualspace.cloner,
  versionName 4.0.30.0628, versionCode 4030, minSdk 21,
  targetSdk 34. Manifest: 237 activities, 119 services, 14
  receivers, 107 providers, 189 permissions, processes :x +
  :p0..:p99 (100 slots).
- License: proprietary. No LICENSE for the app's own code; strings
  say "2020 Multi Parallel Team. All rights reserved", VIP/premium
  purchase strings present. This copy is also modded/re-signed:
  META-INF/EDITOR.RSA signer and bin.mt.signature classes
  (signature-killer family), same tamper pattern as the DO copy.
  Conclusion: NOT open source, cannot be used directly like Termux.
  Pattern/architecture study only; MDAuto implementation is own
  code, no proprietary code/native/text copied.
- DO vs Multi Parallel: same engine family. Both carry
  com.polestar.clone + libspc-native.so (VirtualApp-derived
  SuperClone), 100 stub slots :p0-:p99 plus :x engine process,
  stub activity/dialog/service/provider per slot. DO 4.68 is the
  newer sibling (targetSdk 36, minSdk 24, 200 permissions, 263
  readable polestar classes incl. domultiple UI, external
  activity-result/account-chooser stubs); Multi Parallel 4.0.30 is
  older (targetSdk 34, minSdk 21, 189 permissions, 105 readable
  polestar classes, older AgentActivity/CloneAgentService agent
  pattern that DO dropped). No new mechanism in Multi Parallel
  that DO lacks for our current issues; ambiguities resolve in
  DO's favor (already implemented through v42).
- Key shared trait relevant to the hang: neither reference does
  verbose per-event file logging on the clone hot path
  (permission/provider/storage proxies). That logging is MDAuto's
  own v26 addition and was the hang source.

## Clone log hang: root cause
1. Every proxy-observed event (checkPermission family, provider,
   storage, lifecycle) was appended synchronously on the caller's
   thread - often the clone main thread - file open/write/close
   per entry under one global lock. A busy clone (Telegram)
   generates thousands of such events.
2. trim() read the entire log file into memory once it passed
   512 KB, on that same caller thread.
3. Log page read the whole file and rendered it in one TextView;
   search split/filtered the whole body per keystroke on the UI
   thread; copy/export concatenated all 7 logs into one String /
   clipboard / share intent.
4. refreshMeta() walked the whole clone data/cache tree
   recursively on the UI thread on every log-page refresh.

## Fix (own code, CloneLogs + CloneLogsActivity)
- Async bounded queue (1,024 entries) + single daemon writer
  thread, batched appends; log()/logBound() never block the
  clone. Queue-full entries are counted and summarized in-file
  ("log flood guard: N entries dropped"), never back-pressure.
- Repeat aggregation: same message template (digit runs
  collapsed) within a 10 s window is written once, then one
  "[repeated xN in ~Ts, aggregated]" summary line. Aggregation
  map bounded at 256 templates.
- Per-type caps: general/network/crash 256 KB, lifecycle 128 KB,
  permission/storage/notification 64 KB (total ~1.1 MB/clone).
  Rotation keeps the newest half via streaming 8 KB-chunk
  tail-trim (temp file + rename), never whole-file in memory.
- Per-entry cap: 8 KB (crash 32 KB) with truncation marker.
- Existing oversized logs: sanitizeAll() stream-trims every
  type over its cap; runs off-thread when the log page opens
  and when a clone binds in its slot process.
- Log UI: paged tail read only (<=48 KB, <=300 lines) loaded
  off-thread with stale-result generation guard; Older/Newest
  paging; search streamed line-by-line keeping last 300
  matches, debounced 300 ms; copy copies only the displayed
  page; export streams all types to a cache file in 8 KB
  chunks and shares the file URI; meta sizes computed
  off-thread.
- Clear bumps a per-file generation so queued entries cannot
  resurrect a cleared log.
- Crash/stage sync path preserved: queue barrier flush (2 s
  max) then fsynced append, so ordering + durability unchanged.

## Preserved
Clone identity package/hash/signature/authorities unchanged,
100 slots, DO permission logic (v42), Telegram path, per-clone
logs/internet toggle/clear data/cache, slim arm64-v8a-only
Termux bootstrap. versionCode 50, versionName 43.0.

APK: MDAuto-v43-arm64.apk (slim arm64-v8a Termux only),
versionCode 50, versionName 43.0, 94,313,833 bytes, SHA256
5dad997aa809433211d85e99ba9f4a8aa7c52f6ed0e981faf16005a82751bfc3.
Same package com.mdauto and same signing certificate as v42
(SHA-256 c0fda52e...60eb, verified on both finished APKs);
apksigner v2/v3 verify ok; zipalign ok; minSdk 24 /
targetSdk 28; only assets/bootstrap-arm64-v8a.zip +
lib/arm64-v8a present; new log-writer strings present in dex.
GitHub release v43 asset size/digest match local file.
Installs over v42 preserving clones/data/python/hosts.
Not device-tested.
