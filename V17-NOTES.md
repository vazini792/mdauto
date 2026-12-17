# MDAuto v17 (versionCode 23, versionName 17.0)

- APK: your_files/MDAuto-v17.apk, 178,491,117 bytes (same byte
  size as v16 by zip-alignment coincidence; dex grew 3,920 bytes),
  SHA256 84a6e84295a4a9debb95227beb488f76f390926eaa8ecdf58777994fdfcd92b2
- Same signing certificate as v16
  (c0fda52e894a227de29a08e43b14252e9d6dfd605a02759b8d350672e64760eb),
  apksigner v2+v3 verified, zipalign ok, aapt com.mdauto 23/17.0,
  minSdk 24 targetSdk 28. Installs over v16 preserving data.
- Fixes vs v16 device screenshots:
  - Terminal chrome forced LTR (root/top/bottom/pills/AI card/
    expanded panel; hub activities too): back chevron left,
    session pills, +, download, gear, corner three-dot right;
    bottom wand, ***, {}, paperclip, shift/tab, Ctrl left-to-right
    with keyboard/... fixed at the right end.
  - Chrome text/icons neutral white/light-gray (Scheme.text() no
    longer returns the green theme foreground); green only for
    active session pill, terminal text/cursor, selection and
    latched modifiers. Icon glyphs redrawn smaller/thinner
    (~20-24dp in 42x48dp rounded buttons, radius 16dp).
  - Settings gear and corner three-dot (⋮) always visible in the
    top chrome; gear no longer hides in the expanded panel or
    replaces Ctrl; overflow no longer long-press-only.
  - Bottom extra-keys bar horizontally scrollable again: 50dp
    cells, wand/***/{}/clip/shift-tab/Ctrl/Alt/Esc/Tab/arrows
    then all remaining 64-key defaults, AC and custom keys;
    expanded grid panel retained unchanged in content.
  - Long-press drag overlay: ~96dp translucent dark rounded
    square with four light arrows, active direction highlighted,
    speed dots; giant green circle removed.
  - AI card compacted to screenshot proportions (16.5sp title,
    48dp input, small wand button right, LTR input/result).
    Conversion fallback fixed: سلام/hello -> echo 'سلام';
    unknown -> editable "# No command found ..." comment, never
    a broken apropos/man command. monitor disk usage still
    -> watch -n 2 df -h (standalone-tested).
- Interaction logic unchanged: 250ms long-press, selection menus
  and green handles/highlight, drag speeds, double-tap Tab,
  pinch font, Ctrl/Alt three-state, session X / back-detach,
  keyboard three-state toggle.
- Not device-tested yet; user retest needed (RTL Persian UI,
  scroll the bottom bar, gear/⋮ visibility, drag overlay, AI card
  with سلام).
