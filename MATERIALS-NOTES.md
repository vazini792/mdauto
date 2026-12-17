# MDAuto v5 — Materials notes (subagent B)

All content here is original MDAuto material: own template wording, own
geometric icon designs, synthesised tones, own translations and help text.
Nothing was copied from MacroDroid (no assets, icons or text). Similar
*format/patterns* only, per the Pepsi/Coca-Cola model.

No existing Java file was edited. `MainActivity.java`, `Engine.java`,
`MonitorService.java`, `Importer.java`, `V5.java` etc. are untouched; the
two new Java files are additive and the coordinator wires them in.

## Inventory

| Area | Files | Count | Size |
|---|---|---|---|
| Template library | `assets/templates.json` | 68 templates, 11 categories | 53,212 B |
| Template loader | `src/com/mdauto/TemplatesData.java` | 1 | ~7.4 KB |
| Icons | `res/drawable/ic_*.xml` (vector) | 78 | ~77 KB total |
| Sounds | `res/raw/mdauto_*.wav` | 12 tones | ~716 KB total |
| Locales | `res/values-{ar,tr,ur,hi,es,de,fr,ru,zh,ja}/strings.xml` | 10 locales × 202/202 keys | ~161 KB total |
| Help | `assets/help/en.md`, `assets/help/fa.md` | 2 | 8,090 B / 13,265 B |
| Settings extras | `src/com/mdauto/SettingsExtras.java` | 1 | ~15.7 KB |
| Generators | `tools/materials/` (templates/icons/sounds + locale data/writer) | — | ~128 KB |

## 1. Templates (`assets/templates.json` + `TemplatesData.java`)

Existing templates were hardcoded in `MainActivity.templates()` (10
entries), so per instructions MainActivity was **not** edited; instead the
library is data-driven and a loader is provided.

- 68 original templates: Daily 8, Battery 7, Network 6, Phone 6, Media 6,
  Focus 6, Location 3, Terminal 6, Tools 10, Safety 8, Alerts 2.
- Each entry: `id`, `name`, `category`, `icon` (drawable name),
  `description`, `enabledByDefault: false`, `needs` (permission/setup
  notes), and `macro` — an object in exactly the shape
  `Macro.fromJson` reads (`name/category/trigger/triggerParam/actions[]/
  constraints[]/enabled/kind`).
- Every trigger/action/constraint id was validated against the
  `TRIGGERS`/`ACTIONS`/`CONSTRAINTS` arrays parsed out of `Macro.java`;
  parameters follow the formats in `Macro.triggerParamHint` /
  `actionParamHints` / `constraintParamHint`.
- Templates are added **disabled** (`TemplateEntry.toMacro()` assigns a
  fresh UUID and `enabled=false`): several are starters with placeholders
  (coordinates, `com.example.app`, empty SMS number) and must be edited
  before enabling. Descriptions say so.
- `TemplatesData`: `load(ctx)` (cached, empty list if asset missing —
  never crashes), `parse(json)`, `categories(entries)`,
  `filter(entries, category, query)`, `TemplateEntry.toMacro()`,
  `iconResId(ctx)`, `actionTypes()` for list summaries.

**Coordinator wiring:** replace `MainActivity.templates()` usage with
`TemplatesData.load(this)`; render name/category/description/icon/needs;
"Add macro" = `Store.add(this, entry.toMacro())`, "Use and edit" =
`editing = entry.toMacro()`. Keep or drop the 10 hardcoded ones (the JSON
library supersets their ideas with own wording).

## 2. Icons (`res/drawable/`, 78 vector drawables)

Original simple geometric stroke icons, 24×24 viewport, 1.8 stroke, round
caps/joins, brand teal `#2EC4B6` stroke, transparent fill. Tintable via
`ImageView` tint/colorFilter. All compile under aapt2 (see Validation).

Categories (18): `ic_cat_time`, `ic_cat_battery`, `ic_cat_connectivity`,
`ic_cat_phone`, `ic_cat_apps`, `ic_cat_sensors`, `ic_cat_location`,
`ic_cat_system`, `ic_cat_display_sound`, `ic_cat_web`, `ic_cat_terminal`,
`ic_cat_settings`, `ic_cat_screen_ui`, `ic_cat_files`,
`ic_cat_variables`, `ic_cat_media`, `ic_cat_macro_control`,
`ic_cat_other`.

Triggers/actions/general (60): `ic_trigger_bolt`, `ic_action_play`,
`ic_bell`, `ic_vibrate`, `ic_flashlight`, `ic_sms`, `ic_call`,
`ic_bluetooth`, `ic_headphones`, `ic_shake`, `ic_sun`, `ic_moon`,
`ic_nfc`, `ic_calendar`, `ic_camera`, `ic_mic`, `ic_clipboard`,
`ic_volume`, `ic_brightness`, `ic_lock`, `ic_screenshot`, `ic_wait`,
`ic_var`, `ic_loop`, `ic_if`, `ic_http`, `ic_file_write`, `ic_zip`,
`ic_qr`, `ic_alarm`, `ic_dnd`, `ic_airplane`, `ic_usb`, `ic_shield`,
`ic_home`, `ic_search`, `ic_plus`, `ic_check`, `ic_warning`, `ic_star`,
`ic_heart`, `ic_music`, `ic_wifi_off`, `ic_eye`, `ic_key`, `ic_mail`,
`ic_share`, `ic_download`, `ic_upload`, `ic_trash`, `ic_edit`, `ic_copy`,
`ic_language`, `ic_palette`, `ic_backup`, `ic_help`, `ic_log`,
`ic_block`, `ic_widget`, `ic_tile`.

Every template's `icon` resolves to one of these (checked).

## 3. Sounds (`res/raw/`, 12 tones)

Original tones synthesised in Python (sine + harmonics, exponential
decay envelopes; no samples): 22,050 Hz, 16-bit mono WAV.

| Resource | Character | Length |
|---|---|---|
| `mdauto_chime_soft` | two-note bell chime | 1.18 s |
| `mdauto_chime_bright` | three-note bright chime | 1.14 s |
| `mdauto_bell_gentle` | low gentle bell | 1.75 s |
| `mdauto_alarm_rise` | rising 8-note alarm | 1.99 s |
| `mdauto_alarm_pulse` | pulsing alarm ×2 | 3.30 s |
| `mdauto_notify_pop` | short pop | 0.37 s |
| `mdauto_notify_two_tone` | two-tone notification | 0.70 s |
| `mdauto_success` | rising arpeggio | 1.29 s |
| `mdauto_warning` | three-note warning | 1.23 s |
| `mdauto_morning` | morning melody | 2.40 s |
| `mdauto_tick` | single tick | 0.09 s |
| `mdauto_done` | two-note done | 0.76 s |

`SettingsExtras.SOUND_NAMES`/`SOUND_LABELS` list them;
`SettingsExtras.playSound(ctx, "chime_soft")` plays by name (prefix
optional). **Coordinator wiring:** in Engine's `play_sound` action, check
`SettingsExtras.soundResId(ctx, spec) != 0` before the file-path fallback
so macros can use these names. WAV was chosen over OGG to avoid an encoder
dependency; total ~716 KB. If APK size matters, re-encode to OGG later —
resource names stay the same.

## 4. Locales (10 new, full coverage)

`values-ar` (Arabic), `values-tr` (Turkish), `values-ur` (Urdu),
`values-hi` (Hindi), `values-es` (Spanish), `values-de` (German),
`values-fr` (French), `values-ru` (Russian), `values-zh` (Simplified
Chinese), `values-ja` (Japanese).

- **202/202 keys each**, same order as `res/values/strings.xml`; own
  translations. Format specifiers (`%1$d`, `%1$s`, …) verified identical
  per key; `\n` escapes and the leading-space `copy_suffix` preserved
  (quoted-string form); apostrophes/quotes escaped for aapt.
- With existing `values` (en) and `values-fa`, the app now ships 12 UI
  languages. `SettingsExtras.LANGUAGES` lists code + native display name
  for a language picker.
- Caveat: translations are complete and format-safe but have not had
  native-speaker review; a quick review pass per language is worthwhile
  before release. Brand/technical terms (MDAuto, Termux, Python, JSON,
  SMS, NFC) intentionally kept.

**Coordinator wiring (required):** `MainActivity.attachBaseContext`
currently maps everything to en/fa. Replace its body with
`super.attachBaseContext(SettingsExtras.wrapLocale(base));` and build the
language picker from `SettingsExtras.LANGUAGES` +
`SettingsExtras.setLanguage(...)`, then `recreate()`. RTL (ar/ur/fa) is
handled by `setLayoutDirection` in `wrapLocale`, and the manifest
already declares `android:supportsRtl="true"` (verified).

## 5. Help (`assets/help/en.md`, `assets/help/fa.md`)

Own wording, parallel structure in English and Persian: macro anatomy
(trigger/actions/constraints), first macro walkthrough, templates,
variables/magic text, if/loops/action blocks, terminal tab + Python,
import/export/backup, every permission in the permissions centre and when
it is needed, settings (language/theme/accent/sounds/shortcuts),
troubleshooting order, good habits.

**Coordinator wiring:** a Help screen/row that reads
`assets/help/<lang>.md` (fall back to `en.md`) and renders it (plain
TextView with light markdown handling is enough). Requires assets
packaging (below).

## 6. Settings parity (`SettingsExtras.java`, UI-free)

Implemented separably; coordinator adds Settings rows:

- **Theme** light/dark/system: `themeMode/setThemeMode/isDark`,
  `palette(ctx)` returns bg/card/card2/text/muted/accent/accentDark/
  danger + `onAccent()`. Dark palette exactly matches MainActivity's
  current hardcoded colours, so switching MainActivity's colour constants
  to palette fields changes nothing in dark mode. Default remains dark.
- **Accent colour**: 8 presets (`ACCENTS`/`ACCENT_NAMES`, teal first =
  current brand), `accent/setAccent`; palette already reflects it.
- **Language**: `LANGUAGES`, `language/setLanguage`, `wrapLocale`.
- **Sounds**: name list + `playSound/stopSound` (see §3).
- **Backup/restore**: `exportBackup(ctx)` → one JSON document
  (`app/kind/version/exportedAt/macros/variables/settings{ui,extras}`),
  a superset of `Store.exportJson`. `restoreBackup(ctx, json, replace)`
  merges (id collisions get fresh UUIDs) or replaces macros+variables,
  applies settings either way, returns counts/error in `RestoreResult`.
  Typed pref dump skips the editor draft. `writeBackupFile` helper.
  Caller should `recreate()` + reschedule alarms/restart monitor after a
  restore that applied settings.
- Prefs live in the existing `mdauto_ui` file (`theme_mode`,
  `accent_color`, existing `lang`), so backups capture UI settings in one
  place; `extras` prefs (widget/tile/overlay macro choices) included too.

Suggested Settings screen order (parity design): Language → Theme →
Accent colour → Sounds (tap to preview) → Backup (export file/share,
restore merge/replace with confirm) → Shortcuts (existing) → Restart
monitor (existing) → Help → About/notices (existing).

## ⚠️ Build packaging (coordinator must fix)

`build.sh` step 4 only zips `assets/bootstrap-aarch64.zip` and the native
lib into the APK. **`assets/templates.json` and `assets/help/*.md` will
not be in the APK** until the build adds them, e.g.:

```sh
zip -q build/unsigned.apk assets/templates.json assets/help/en.md assets/help/fa.md
```

(or zip the whole `assets/` tree). `res/drawable`, `res/raw` and the new
`values-*` folders need no build change — aapt2 picks them up from `res/`.

## Validation performed

- Python: all `res/**/*.xml` parse; `templates.json` parses (68 entries,
  unique ids); every template trigger/action/constraint id exists in
  `Macro.java` arrays; every template icon exists; each locale has
  exactly the 202 base keys in order with identical format specifiers;
  all 12 WAVs open with expected rate/duration.
- `aapt2 compile --dir res` + `aapt2 link` against android-35: **OK**
  (base.apk 932,311 B; R.java gains 78 `ic_*` drawables + 12 `mdauto_*`
  raw sounds). This also proves vector-drawable syntax and string
  escaping (including quoted leading-space strings) are accepted.
- `javac -source 8` of all `src/` + Termux libs + generated R.java:
  **OK** with `V5.java` excluded — at validation time the other agent's
  `V5.java` was mid-write and did not parse ("reached end of file");
  that file is theirs and was not touched. `TemplatesData` and
  `SettingsExtras` compile cleanly.
- Not tested on-device: template rendering, sound playback, RTL layout,
  light-theme contrast. Needs a device pass after coordinator wiring.

## Regenerating

`tools/materials/generate_templates_icons_sounds.py` regenerates
templates/icons/sounds; `tools/materials/generate_locales.py` (data in
`tools/materials/locales/`) regenerates the 10 locale files. Edit data
there, not the generated outputs, then re-run validation.
