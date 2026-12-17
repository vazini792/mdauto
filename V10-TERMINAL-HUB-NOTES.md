# MDAuto v10 — Termius-patterned terminal hub

Own code/texts/icons patterned on the structure/logic in
TERMIUS-SCAN-REPORT.md. No Termius code, assets or fonts copied;
the two default schemes are renamed MDAuto Dark / MDAuto Light.

## Files
- `src/com/mdauto/TerminalHub.java` (3600 lines, new): drawer hub
  (Hosts, Terminals, SFTP, Port Forwarding, Snippets, Keychain,
  Known Hosts, Themes, Settings, Logs) + JSch SFTP browser.
- `src/com/mdauto/TerminalThemes.java` (411 lines, new): all 64
  studied palettes (bg/fg/cursor/selection/UI tint + 16 ANSI),
  chrome colours derived, v9.4 theme-index migration.
- `src/com/mdauto/TerminalActivity.java` (1898 -> 2183 lines):
  hub entry (☰/Hosts/Snippets/Settings + overflow Themes/SFTP/Logs),
  result-command execution, settings re-apply on return/resume,
  grouped extra keys (50x38dp, F1-F20, 19 Ctrl combos, 30 symbols,
  arrows/nav, AC, custom keys, long-press repeat), bundled-font
  picker support, bell sound/vibrate/both, pinch toggle, cursor
  blink, TERM/locale from settings, biometric app lock, session
  snapshot for the Terminals section.
- Strings: +173 keys x 38 locales (6526 each, parity kept);
  Persian translations in values-fa, English fallback elsewhere.
- Manifest: versionCode 14, versionName 10.0, Hub/Sftp activities
  exported=false. build.sh outputs MDAuto-v10.apk to your_files.

## Data (SharedPreferences terminal_settings, v9.4 hosts migrate)
hosts[] (id added, auth/connType defaults), groups[] with
inheritance (username/port/identity/key/theme), identities[]
(private keys in files/terminal_keys/<id>.key 0600, .pub beside),
pf_rules[], snippets[] + snippet_packages[], custom_keys[],
favorite_themes, categorized session_log. Passwords never stored.

## Honest partials / unsupported (labelled in UI)
- Serial and Mosh-server options, YubiKey/WebAuthn, certificates,
  vault/team sync, PQC KEX, detect-OS/history import, volume-key
  and shake actions, swipe-cursor speed: not implemented.
- Port-forwarding Stop marks the rule stopped; the ssh session is
  ended with Ctrl-C / closing its tab.
- SFTP is a basic functional browser (list/download/upload/mkdir/
  rename/delete), no editor or transfer queue.
- Terminals section lists session labels snapshot; sessions live
  in TerminalActivity tabs.

## Verification (off-device)
- Build: aapt2 -> javac -> d8 -> zipalign -> apksigner (build.sh).
- MDAuto-v10.apk 177,117,323 bytes,
  SHA256 7cb13304036b805ff8e524f7a553c73bf4353ba44c775367af2feec9ea3ee4b3
- apksigner v2+v3 true; cert SHA256 c0fda52e... identical to v9.4
  (installs over v9.4 preserving data/home). zipalign -c ok.
- aapt badging: com.mdauto versionCode 14 versionName 10.0,
  minSdk 24 targetSdk 28.
- Dex: 6 dex, 23,188 defined classes (+129 vs v9.4 23,059);
  missing-class audit: 163 referenced-but-missing both builds,
  0 new, 0 missing AndroidX, SafeIterableMap defined.
- 4 bootstraps + 4 libtermux.so present, sizes unchanged.
- Size delta vs v9.4: +196,608 bytes = resources.arsc +179,988
  (173 strings x 38 locales) + dex stored +20,768. No artificial size.
- Not tested on a real phone yet.
