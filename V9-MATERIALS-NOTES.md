# MDAuto v9 — materials: icons, wallpapers, sounds, illustrations

Date: 2026-12-14. Worker 1/3 partition (locales + materials). No Java,
manifest, libs/ or build.sh edited. All geometry, palettes and tone
sequences are original MDAuto materials (Pepsi/Coca-Cola model: same
kind of catalogue, own design). No copied assets, no padding files —
every file below is a usable icon/wallpaper/sound/illustration.

## Counts

| material | v8 | v9 added | v9 total |
|---|---:|---:|---:|
| icons (`res/drawable/ic_*`) | 217 | 89 | **306** |
| wallpapers (`res/drawable/wp_*`) | 12 | 12 | **24** |
| sounds (`res/raw/mdauto_*.wav`) | 24 | 12 | **36** |
| onboarding illustrations (`illus_onboard_*`) | 0 | 6 | **6** |
| drawable files total | 229 | 107 | 336 |

Added bytes: ~771 KB total (icons/wallpapers/illustrations ~110 KB of
vector XML; sounds ~661 KB of WAV). New string keys
`sound_v9_*`/`wallpaper_v9_*` (24) were added to every locale —
see V9-LOCALES-NOTES.md.

## Icons — 89 new `ic_v9_*` (outline, 24dp vector)

Anchor, atom, backpack, barcode, basket, bridge, brush, bug, bus,
cake, calculator, candle, capsule, carrot, castle, chart, coin,
crown, cube, dice, door, drum, factory, feather, flag, flask, gauge,
glasses, guitar, hammer, helmet, hourglass, lamp, layers,
lighthouse, magnet, medal, megaphone, microscope, mouse, notebook,
owl, parachute, pencil, piggy, pill, pizza, planet, plug, popcorn,
printer, puzzle, pyramid, radio, rainbow, recycle, refrigerator,
ruler, scissors, seedling, server, ship, shoe, signpost, snowman,
sofa, solar, stadium, stairs, stethoscope, submarine, suitcase,
target, taxi, telescope, tent, tornado, tractor, train, trophy,
truck, tv, turtle, violin, volcano, whale, windmill, window, zipper.

Same construction as the v7 set (stroke paths, round caps/joins,
rotating 8-colour palette), but 89 distinct concepts as outline icons
rather than outline/fill pairs, for more picker variety per byte.

**Picker wiring: automatic.** `V8Screens.PickerActivity.showIcons()`
enumerates `ic_*` drawables by R reflection, so all 306 icons appear
with no Java change.

## Wallpapers — 12 new `wp_v9_*` (gradient layer-lists)

Aurora, canyon, coral, glacier, lagoon, lavender, magma, meadow,
nebula, peach, rainforest, sandstone. Three-stop linear gradients at
varied angles with offset translucent ovals (and a bottom band on
every third), following the v7 wallpaper construction with new
palettes/layouts.

**Picker wiring: automatic.** `showWallpapers()` merges its
hardcoded `WALLPAPERS` list with every `wp_*` drawable found by R
reflection, so all 24 wallpapers appear with no Java change.

## Sounds — 12 new `mdauto_v9_*.wav` (synthesised, 22.05 kHz mono)

Aurora arpeggio, brook, comet, dawn chorus, ember, festival,
glacier bell, harbor, ink drop, jasmine, kite, lantern. Each is a
distinct authored note sequence (0.7–1.8 s) rendered with sine /
triangle / bell (inharmonic partials) / soft-square voices and
per-note envelopes, matching the existing bundled-tone format.

**Picker wiring: NOT automatic — worker 3 follow-up.** Sounds are
hardcoded in two places:
- `SettingsExtras.SOUND_NAMES`/`SOUND_LABELS` (12 original tones) —
  also the only list `soundResId()`/`playSound()` consult, so
  `play_sound` by name cannot reach v7/v9 tones today.
- `V8Screens.PickerActivity.EXTRA_SOUNDS` (the 12 v7 tones).

Add the 12 `mdauto_v9_*` names to `EXTRA_SOUNDS` for the picker,
and ideally append all v7+v9 names to `SOUND_NAMES` (labels are in
the `sound_v7_*`/`sound_v9_*` string resources in every locale) so
macros can play them by name. No other change needed; the picker
already resolves raw resources by name and skips missing ones.

## Onboarding illustrations — 6 new `illus_onboard_*`

Welcome (phone + bolt), trigger (clock), actions (step list + play),
constraints (shield + check), templates (cards), terminal (window +
prompt). 240×180 multi-colour vectors on soft backgrounds, own
geometry. The `illus_` prefix deliberately keeps them out of the
`ic_*` icon picker.

**Wiring: not referenced yet — worker 3 follow-up.** Point the
onboarding screens at `illus_onboard_welcome/trigger/actions/
constraints/templates/terminal` (e.g. via `drawableId(name)` /
`getIdentifier`), one per onboarding page theme.

## Validation

- All 107 new drawable XML files parse; whole `res/` tree passes
  `aapt2 compile --dir res` (output to /tmp; APK not built).
- All 12 new WAVs open as 22,050 Hz mono 16-bit with expected
  durations.
- Template icons referencing `ic_v9_*` resolve (checked in
  V9-LOCALES-NOTES.md validation).
