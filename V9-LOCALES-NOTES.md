# MDAuto v9 — locales to full depth + templates + help names

Date: 2026-12-14. Worker 1/3 partition (locales + materials). No Java,
manifest, libs/ or build.sh edited. No APK built (aapt2 compile of `res/`
to /tmp only, see Validation).

## Result

- Every locale directory now has **6,353 string keys** — the full
  English/Persian set (6,329) plus 24 new v9 sound/wallpaper name keys
  added to *all* locales so depth stays uniform.
- The 34 shallower locales went 3,436 → 6,353 keys (+2,917 each:
  2,893 previously missing + 24 new). Existing keys were preserved
  byte-for-byte; new keys are appended in a marked
  `MDAuto v9 full-depth strings` block at the end of each file
  (key *set* identical to base; order of the appended block follows
  base order, but it sits after the pre-existing keys).
- RTL locales present and full-depth: `values-fa`, `values-ar`,
  `values-ur`, `values-he`. Language picker list in
  `SettingsExtras.LANGUAGES` already covers all 36 languages
  (incl. `id` → `values-in`, `he`, `zh-CN`/`zh-TW`); no Java change
  needed for locale selection.
- Total `strings.xml` payload: 55.5 MB across 38 dirs (`res/` 26 MB →
  57 MB). This is real translated text, not padding; how much survives
  into the APK depends on aapt2 resource compression at link time.

| directory | keys | bytes |
|---|---:|---:|
| values | 6353 | 1509155 |
| values-ar | 6353 | 1446251 |
| values-bg | 6353 | 1787412 |
| values-bn | 6353 | 2148252 |
| values-ca | 6353 | 1255261 |
| values-cs | 6353 | 1284673 |
| values-de | 6353 | 1277381 |
| values-el | 6353 | 1913569 |
| values-en-rGB | 6353 | 1509154 |
| values-en-rUS | 6353 | 1509153 |
| values-es | 6353 | 1263927 |
| values-fa | 6353 | 2207993 |
| values-fr | 6353 | 1318444 |
| values-he | 6353 | 1424487 |
| values-hi | 6353 | 2007203 |
| values-hu | 6353 | 1311697 |
| values-in | 6353 | 1238538 |
| values-it | 6353 | 1270263 |
| values-ja | 6353 | 1368614 |
| values-kk | 6353 | 1803429 |
| values-ko | 6353 | 1352239 |
| values-lt | 6353 | 1315722 |
| values-ms | 6353 | 1247216 |
| values-nl | 6353 | 1242148 |
| values-pl | 6353 | 1280348 |
| values-pt | 6353 | 1260420 |
| values-ro | 6353 | 1314094 |
| values-ru | 6353 | 1823348 |
| values-sk | 6353 | 1276447 |
| values-sv | 6353 | 1242236 |
| values-th | 6353 | 2059865 |
| values-tr | 6353 | 1310376 |
| values-uk | 6353 | 1752340 |
| values-ur | 6353 | 1535788 |
| values-vi | 6353 | 1375608 |
| values-zh | 6353 | 1124515 |
| values-zh-rCN | 6353 | 1124522 |
| values-zh-rTW | 6353 | 1127430 |

## How the translations were produced (own materials only)

Script-assisted translation from MDAuto's own English strings, in the
same spirit as the v7 dictionary approach, but much deeper:

- Authored core glossaries for all 34 locales (~475 entries each after
  merging): function words, UI verbs/nouns, category and
  sound/wallpaper vocabulary, high-frequency sentence words. Written
  for MDAuto; nothing copied from any other app.
- Plus the project's existing v7 glossary, plus a word dictionary
  aligned from each locale's own pre-existing item-name/UI strings
  (short true-parallel pairs only; long frame descriptions were
  excluded after testing showed alignment noise there).
- Word-by-word application with morphology stripping
  (plural/-ing/-ed/-ly/-er/-est/-ness/un-/re-), article dropping,
  capitalisation, and no-space joining for ja/zh/th.
- Protected verbatim: `{variable}` tokens, `%1$d`-style specifiers,
  URLs, package names, `Download/MDAuto` paths, file names, and
  technical/proper terms (MDAuto, Android, Termux, Wi-Fi, SMS, NFC,
  GPS, USB, VPN, HTTP, QR, MQTT, Bluetooth, Python, …).
- Item `_config`/`_error`/`_tip` strings insert the locale's existing
  translated item name; `weekday_*`/`month_*` are authored standard
  names; `tplcat_*`, `sound_v7_*`, `wallpaper_v7_*` and the new
  `sound_v9_*`/`wallpaper_v9_*` names are glossary-translated
  (en/fa authored directly).
- `formatted="false"` mirrored from the English file per key, and
  apostrophes single-escaped, so aapt2 accepts every file.

Coverage per locale: ~76% of word tokens translated by dictionary,
~10% dropped articles, ~14% kept (technical terms, proper names,
template names, and words outside the glossary). Only 14–25 of the
2,917 added strings per locale are byte-identical to English
(format-only or name-only strings).

Honest quality note: this is glossary-based translation, not
native-speaker prose. Short UI strings, item names, settings labels
and template/setup text read well; long help/description sentences
are understandable but grammatically rough (word order follows
English). Native-speaker review per language is still recommended
before a public release, exactly as noted for v6/v7. DeepL was
checked and is not connected in this workspace, so no external
translation service was used and no text left the machine.

## Templates: 158 → 254

`assets/templates.json` (version 4, 648 KB): 96 new original
templates (`v9-*`) across all 17 categories (Daily 24, Battery 20,
Network 17, Phone 15, Media 19, Focus 16, Location 6, Terminal 16,
Tools 38, Safety 22, Alerts 9, Study 8, Work 8, Travel 8, Home 10,
Health 12, Car 6). Same JSON schema as existing entries, including
`descriptionLong/descriptionLongFa`, `setup/setupFa`, `needsFa`
(Persian trigger/action/category names taken from the fa strings)
and `keywords`. All arrive disabled; placeholders (coordinates,
numbers, keywords, SSIDs) are called out in the description/setup.

The new set uses the wider catalogue: calendar, sensors, webhook,
file-changed, tile/widget/floating-button, macro-error and
variable-changed triggers; chart, zip, OCR, voice input, stopwatch,
persistent/floating text, app/notification icon, export and
terminal actions. Across the whole library: 57 distinct triggers,
73 distinct actions, 6 distinct constraints — every id verified
present as a string literal in the Java sources, and every template
icon resolves to an existing drawable (including new `ic_v9_*`).

## Help

- New `assets/help/locales.json` (1.0 MB): all 508 item names
  (trigger/action/constraint) in all 38 locale directories, keyed
  `<kind>_<id>` matching `assets/help/en/items/<kind>_<id>.md`.
- The help centre currently reads `assets/help/{en,fa}` item pages
  and falls back to English for other languages (V8Screens /
  MainActivity), so per-locale help *pages* would not be read
  without a Java change. `locales.json` is the data a future help
  centre needs to show/search item names in the user's language
  without duplicating 508 pages × 34 locales. **Worker 3 follow-up:**
  wire `help/locales.json` into help search/display.
- en/fa `sounds-and-wallpapers.md` and `templates.md` updated with
  v9 counts; `assets/help/index.md` notes the additions. Help tree:
  1,119 files (was 1,112).

## Validation

- All 398 XML files under `res/` parse as XML; every locale has
  6,353 keys, no duplicates, no missing/extra keys vs base, no
  empty strings.
- Placeholder multisets (`%…`, `{…}`) of every added string match
  the English source exactly (asserted during generation). A few
  pre-existing v7/v8 description strings in non-en/fa locales omit
  `{webhook_name}`-style tokens vs English — pre-existing, untouched.
- `aapt2 compile --dir res` (toolchain in
  `macrodroid-termux-merge/tools/android-15`, output to /tmp)
  succeeds for the whole resource tree. First attempt caught
  double-escaped apostrophes and missing `formatted="false"` in the
  appended blocks; both fixed and recompiled clean.
- `templates.json`, `help/index.json`, `help/locales.json` parse as
  JSON; template schema/ids/icons/disabled-state checked as above.
- APK not built, per partition instructions.
