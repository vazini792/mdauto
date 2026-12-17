# MDAuto v6 — UI locales expanded 12 → 36

Date: 2026-12-14. Scope honoured: only new `res/values-*/strings.xml` directories
plus this report were written. No Java, manifest, `build.sh`, or existing locale
file was edited.

## Result

- Before: 12 locale dirs — `values` (en), `values-fa`, `values-ar`, `values-tr`,
  `values-ur`, `values-hi`, `values-es`, `values-de`, `values-fr`, `values-ru`,
  `values-zh`, `values-ja`, each 202 keys.
- After: **38 dirs**, covering the 36 target locales from the scan plus the
  default `values` (en) and the pre-existing generic `values-zh` (kept untouched;
  it also serves as fallback for other Chinese variants).
- **26 new directories created**, every one with all **202 keys**, same key order
  as `res/values/strings.xml`.

## New directories (26)

Fresh own translations (23):
`values-bg` (Bulgarian), `values-bn` (Bengali), `values-ca` (Catalan),
`values-cs` (Czech), `values-el` (Greek), `values-he` (Hebrew, RTL),
`values-hu` (Hungarian), `values-in` (Indonesian), `values-it` (Italian),
`values-kk` (Kazakh), `values-ko` (Korean), `values-lt` (Lithuanian),
`values-ms` (Malay), `values-nl` (Dutch), `values-pl` (Polish),
`values-pt` (Portuguese), `values-ro` (Romanian), `values-sk` (Slovak),
`values-sv` (Swedish), `values-th` (Thai), `values-uk` (Ukrainian),
`values-vi` (Vietnamese), `values-zh-rTW` (Chinese Traditional, Taiwan).

Derived (3):
- `values-en-rGB` — full copy of base; base already uses British spellings
  (centre / optimisation / recognised), so only the header comment and the
  quoted `copy_suffix` differ.
- `values-en-rUS` — base with US spellings: recognised→recognized,
  centre→center, optimisation→optimization (the only three British spellings
  in the base file), plus header/quoted `copy_suffix`.
- `values-zh-rCN` — verbatim copy of the existing `values-zh` Simplified
  translation (only the header comment differs); `values-zh` itself untouched.

## Target-36 mapping

en-US=`values-en-rUS`, en-GB=`values-en-rGB`, ar, bg, bn, ca, cs, de, el, es,
fa, fr, he, hi, hu, id, it, ja, kk, ko, lt, ms, nl, pl, pt, ro, ru, sk, sv,
th, tr, uk, ur, vi, zh-CN=`values-zh-rCN`, zh-TW=`values-zh-rTW` — all present.

Legacy-alias notes (Android resource qualifiers):
- Hebrew: scan code `he` (legacy `iw`). Created `values-he`; modern Android
  (API 24+, this app's min) resolves `he` correctly and also maps legacy `iw`
  device locales to it. No `values-iw` needed.
- Indonesian: scan code `id` (legacy `in`). Created `values-in`, which is the
  qualifier Android expects for Indonesian (there is no `values-id` support in
  aapt2 resource resolution for this language); `id` device locales map to `in`.

RTL: `ar`, `fa`, `ur` already existed; `he` added as a full RTL translation
(Hebrew script throughout, format specifiers kept LTR as in the other RTL
files). `copy_suffix` follows the existing ar/ur convention: quoted with a
leading space (`" עותק"`).

## Conventions kept

- `app_name` = `MDAuto` and `tab_termux` = `Termux` unchanged in every locale;
  `language_english` = `English`, `language_persian` = `فارسی` unchanged;
  `settings_language` = "<native word for language> / Language", matching the
  existing locales.
- Format specifiers (`%1$d`, `%2$s`, …), `{variable}` tokens, and literal `\n`
  escapes preserved exactly per key.
- Apostrophes/quotes Android-escaped (`\'`, `\"`); `copy_suffix` quoted to
  preserve its leading space, as in the existing non-English locales.
- Header comment in each new file names the language and notes 202 keys.

## How generated

Authored translation tables (202 strings per locale, aligned to base key order)
fed through a generator script (`/tmp/gen_locales.py`, scratch — not part of the
project tree) that XML/Android-escapes values and asserts, before writing:
202 values, no empty strings, placeholder/`{var}`/`\n` multisets identical to
base for every key, and refuses to overwrite any existing directory.

## Validation

1. Generator assertions: all 26 new locales passed (202 keys, placeholders match).
2. Independent re-check over **all 38 dirs**: every `strings.xml` parses as XML,
   key list identical to base (names and order), 202 keys each, and
   `%n$d/%n$s` + `{var}` + `\n` counts match base per key. Zero errors.
3. Real toolchain check: `aapt2 compile --dir res` (toolchain from
   `macrodroid-termux-merge/tools/android-15`, output to `/tmp`) — **succeeded**
   for the whole `res/` tree. (First attempt caught a double-escaped apostrophe
   in the two derived English files, from the base file's pre-escaped
   `MDAuto\'s`; escaper fixed, new dirs regenerated, recompile clean.)

Not done (out of scope): full APK build / on-device check, and any language-picker
UI wiring — if the settings language list is hard-coded in Java, it will need the
new locales added there by whoever owns that file. Native-speaker review of the
23 new translations is recommended before release; they are complete and
consistent but not professionally proofread.
