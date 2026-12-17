# MDAuto v20 (versionCode 27, versionName 20.0)

- APK: your_files/MDAuto-v20.apk, 178,491,117 bytes,
  SHA256 920e9a7858a128838c3643236bb68a650b7be322056aa8004bb8539789bd9055
- Same signing certificate as v19
  (c0fda52e894a227de29a08e43b14252e9d6dfd605a02759b8d350672e64760eb),
  apksigner v2+v3 verified, zipalign ok, aapt com.mdauto 27/20.0,
  minSdk 24 targetSdk 28. Installs over v19 preserving data.
- GitHub release v20 uploaded; returned size/digest match local.
- Source re-read directly from the Termius 7.10.0 decompile:
  TerminalLongPressArrowDragDetector, ArrowGestureLevel
  (APPEAR 1.2/2.2), ArrowRepeatIntervals (0/900/300/100ms),
  TerminalViewGestureController, TerminalView arrow dispatch.
  Detector constants in v19 already matched the source exactly
  (10dp ACTIVE, metric 2x dominant, /110dp, frac>0.6 rounds up
  +55dp bonus, 200ms suppression after speed 1, 13dp-metric
  peak hysteresis + 100ms cooldown/re-anchor, ties vertical,
  direction change resets accumulators, second finger cancels
  only while ARMED). Slow-drag entry distances simulated from
  the source formula: speed 1 ~33.5dp, level 2 ~44.5dp,
  speed 2 ~66.5dp, level 3 ~72dp, speed 3 ~94dp; faster drags
  enter later because the 200ms suppression subtracts more
  distance. Chevron level therefore intentionally appears
  before the matching repeat speed.
- Up/Down in the source are plain Up/Down arrow keys (APP
  variant in application-cursor mode), same as Left/Right;
  never scrollback or PageUp/PageDown. Every arrow first snaps
  the view to the bottom if scrolled up.
- Deviations fixed in v20 (integration, not detector math):
  1. Gesture arrows now snap to scrollback bottom before
     sending (was missing, so Up/Down could look dead while
     scrolled up).
  2. Gesture arrows are plain keys: Ctrl/Alt toggle state no
     longer modifies them, and repeats no longer clear
     modifiers or churn requestFocus (panel arrows unchanged).
  3. Touch lock from finger-down (parent intercept disallowed
     + full-area system-gesture exclusion on API 29+), released
     on up/cancel, on scroll slop, and on second-finger cancel
     while ARMED; was only set after long-press with no system
     gesture exclusion, so edge drags could be stolen.
  4. Repeat chain reads the current speed interval each tick;
     overlay redraws only when direction/level/progress change
     beyond 0.001, like the source notification dedup.
- Visible three-dot + settings gear, scrollable bottom bar,
  LTR chrome, session X/back detach and AI card untouched.
- Not device-tested yet; user retest: long-press drag in four
  directions, farther for speed tiers, Up/Down shell history,
  alternate screen (less/vim), drag while scrolled up.
