# MDAuto v15 (versionCode 21, versionName 15.0)
- APK: your_files/MDAuto-v15.apk, 178,474,733 bytes,
  SHA256 f62ef14fb16e82d01485ae6a8d86f6d2820ad086e2ff698a6b4c25fa72c4a4b9
- v14: 177,478,023 bytes; growth +996,710 bytes = 6 OFL mono fonts
  (+941,888 compressed), dex +42,331, resources/strings/widget rest.
  No artificial size, no empty files, no copied Termius assets.
- Gap rows 229: 174/29/26 -> 207 complete / 5 partial / 17 absent
  (deliberate account/cloud/team/hardware + no password storage).
- New: TerminalV15.java interaction overlay (250/500ms long-press,
  directional drag 10dp, 900/300/100ms, 13dp hysteresis, selection
  +/-3 chars / Paste mode, handles, 50ms edge auto-scroll, floating
  Copy/Paste/Select/Select all, double-tap Tab, URL tap, stepped
  pinch 1.25/0.8, row scroll+fling, two-finger fling), extra-keys
  default 64 order, 3-state Ctrl/Alt, fire-on-UP, 500ms+cursor-speed
  repeat, 15 action exceptions; SFTP multi-select + queue/cancel/
  conflict; keychain reveal/conceal/replace + certificate; PF wizard
  + running view; per-hop jump keys; typed snippet vars one-by-one;
  close-after modes; list unification; tablet two-pane; hotkeys;
  pattern lock; help/onboarding/diagnostics; quick connect; widget;
  internal ssh-agent; OS detection with consent; PQC probe; boot
  forwards opt-in; unified chrome colours.
- Verified: apksigner v2+v3, same cert as v14, zipalign, aapt
  com.mdauto 21/15.0, classes 23,607 -> 23,722 (+115), GitHub release
  v15 size/digest match. Not device-tested yet.
