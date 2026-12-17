# MDAuto v16 (versionCode 22, versionName 16.0)
- APK: your_files/MDAuto-v16.apk, 178,491,117 bytes,
  SHA256 094833a03135701248773aac4a9041dd67bad190ca41f335718cb599054eddd0
- v15: 178,474,733 bytes; growth +16,384 bytes (dex chrome code,
  zip alignment). No artificial size, no copied Termius assets;
  all icons drawn by own IconView code.
- Terminal chrome from user screenshots: single top row (back
  chevron rounded button, session pills active green tint with
  mark+name+X / inactive dark, + new session, download/SFTP);
  bottom bar wand, ***, {}, paperclip, shift/tab two-line, Ctrl
  underlined, keyboard/... right cell.
- Back (button or system) detaches UI only: sessions keep running
  in the foreground service, reopening reattaches to the same
  active session. A session closes only via its pill X, exit, or
  explicit close/stop-all.
- Wand opens the green "Convert text to command with AI" card
  (example placeholder, wand generate button). Conversion is
  on-device rule/template logic (TerminalV16.java, fa/en, no
  network, no fake cloud AI); result is editable, Insert puts it
  in the terminal for review, Run inserts + Enter, Copy copies.
- Keyboard/... cycle: keyboard icon shows soft keyboard -> ...;
  ... hides keyboard and expands the grid panel (arrows,
  Alt/Tab/Insert/Delete, Home/PgUp/PgDn/End, symbol rows, gear
  replaces Ctrl, teal ...); teal ... collapses back to the
  keyboard icon. All 64 default keys + AC + custom keys remain
  in the panel below the screenshot rows.
- Selection: COPY PASTE SELECT ALL / PASTE SELECT SELECT ALL
  uppercase dark menu, solid green highlight, green teardrop
  handles.
- Verified: apksigner v2+v3, same cert as v15, zipalign, aapt
  com.mdauto 22/16.0. Not device-tested yet.
