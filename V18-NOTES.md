# MDAuto v18 (versionCode 24, versionName 18.0)

- APK: your_files/MDAuto-v18.apk, 178,491,117 bytes (same byte
  size as v17 by zip-alignment coincidence; classes5.dex grew
  176 bytes, same 2,136 entries / 1,265 assets / 4 native libs),
  SHA256 2cb7cf62ac2c429605db98752322c93f01251a3823d98ff9e6b8e514711ac98d
- Same signing certificate as v17
  (c0fda52e894a227de29a08e43b14252e9d6dfd605a02759b8d350672e64760eb),
  apksigner v2+v3 verified, zipalign ok, aapt com.mdauto 24/18.0,
  minSdk 24 targetSdk 28. Installs over v17 preserving data.
- GitHub release v18 uploaded; returned size/digest match local.
- Fixes vs v17 screenshot (user correction applied: gear size
  was correct, the other top buttons were too big):
  - Back/+/download shrunk 42x48dp -> 34x38dp rounded buttons
    (radius 12dp) with glyphs in a 22dp content box, the same
    scale as the unchanged gear (36dp wide, same padding/glyph).
    Top bar 60 -> 52dp tall.
  - Session pill 48 -> 38dp tall, radius 19dp (fully rounded
    both ends), X fully inside with padding; name max width is
    computed from screen width (width-259dp: 61/101/152dp at
    320/360/411dp) and ellipsizes, so the pill is never clipped
    square by the + button. Session scroll clipToPadding off
    with end padding/gaps between all top buttons.
  - Three-dot: 34dp wide x 48dp touch height, 18sp glyph in
    the gear's scale, always visible; gear always visible.
  - Bottom bar cells 50 -> 44dp and keyboard cell 52 -> 48dp,
    so wand/***/{}/clip/shift-tab/Ctrl/Alt (308dp) fit fully
    before the keyboard cell at 360/411dp; row end padding
    16dp + clipToPadding off so last keys scroll fully clear
    at 320dp. Bar remains horizontally scrollable, LTR.
  - All features kept visible; selection/long-press logic,
    back-detach, pill X close, AI card unchanged.
- Not device-tested yet; user retest needed on the same
  terminal page (pill/X, gear vs +/download size, Alt, dots).
