# MDAuto v19 (versionCode 26, versionName 19.0)

- APK: your_files/MDAuto-v19.apk, 178,491,117 bytes,
  SHA256 3e0135265a3f32c3c4b4ea3fc720fc81675878d37cdcb1eb00c405e168a4b453
- Same signing certificate as v18.1
  (c0fda52e894a227de29a08e43b14252e9d6dfd605a02759b8d350672e64760eb),
  apksigner v2+v3 verified, zipalign ok, aapt com.mdauto 26/19.0,
  minSdk 24 targetSdk 28. Installs over v18.1 preserving data.
- GitHub release v19 uploaded; returned size/digest match local.
- Overflow crash fix: showOverflowMenu used negative Menu.add
  order values (-3..-1), which MenuBuilder rejects ("order does
  not contain a valid category"). Orders renumbered 0..17 keeping
  display order; audited whole project - this was the only
  Menu.add/PopupMenu site.
- Arrow-drag reworked to the studied source behaviour (own code):
  overlay fixed top-right (70dp, 12dp right / 8dp top margins,
  16dp radius), armed = four light arrows, active arrow green
  fill by progress at level 1, double/triple chevrons at levels
  2/3, other arrows dim. Detector: ACTIVE at 10dp dominant,
  metric = 2x dominant, value = (metric - suppressed + bonus) /
  110dp, fraction >0.6 rounds up + 55dp bonus (slow drag enters
  speeds at ~33/61/88dp), repeat 900/300/100ms with immediate
  first key, 200ms suppression after entering speed 1, level
  thresholds value 1.2/2.2, direction ties vertical, direction
  change resets accumulators, peak-drop >13dp hysteresis with
  100ms cooldown + re-anchor, second finger cancels only while
  ARMED (ignored during ACTIVE), release starts selection at the
  release point only if no speed ever fired.
- Other terminal gestures audited against scan section 5
  (250/500ms long-press, selection handles/menu, double-tap Tab,
  pinch 1.25/0.8, scroll/fling, two-finger Home/End/PgUp/PgDn):
  already matching, unchanged. Visible three-dot + settings gear,
  scrollable bottom bar, LTR chrome, session X/back detach and
  AI card untouched.
- Not device-tested yet; user retest: long-press drag in four
  directions + speed levels, three-dot menu opens.
