# Termius vs MDAuto v13.2 — Terminal Gap Audit (for v14)

Date: 2026-12-14. Sources: `TERMIUS-SCAN-REPORT.md` (Termius 7.10.0, jadx
decompile zip, spot-verified: 64 theme JSONs, 9 terminal fonts in
`assets/fonts/`, `res/xml/preferences.xml`, `res/xml/shortcuts.xml`) and
MDAuto v13.2 project code (`AndroidManifest.xml` versionCode 19 /
versionName 13.2). No build was run; this is a code audit only.

MDAuto terminal code audited:

- `src/com/mdauto/TerminalHub.java` (3,633 lines): `TerminalHub` data/command
  builders, `HubActivity` (drawer sections), `SftpActivity` (JSch browser).
- `src/com/mdauto/TerminalActivity.java` (2,183 lines): Termux-view sessions,
  tabs, extra-keys bar, selection bar, settings application, biometric lock.
  Note: legacy `showHosts()/showHostEditor()/connectToHost()/showSettings()/
  showLogs()` (lines ~1356–1865) have no callers outside themselves — dead
  code, not counted as features.
- `src/com/mdauto/TerminalThemes.java` (411 lines): 64 schemes.
- `AndroidManifest.xml`: `TerminalActivity`, `TerminalHub$HubActivity`,
  `TerminalHub$SftpActivity` (all `exported=false`); no terminal service,
  receiver, widget or tile. `res/xml/shortcuts.xml`: 3 static shortcuts
  (macros / terminal / dashboard). `assets/fonts/`: 5 bundled fonts.
  `libs/jsch-0.2.21.jar`, `libs/usb-serial-for-android-3.7.3.jar` (serial lib
  is used only by macro actions in `V9Lib.java`, not by the terminal).
- Data: SharedPreferences `terminal_settings` (JSON arrays `hosts`,
  `groups`, `identities`, `pf_rules`, `snippets`, `snippet_packages`,
  `custom_keys`; private keys in `files/terminal_keys/<id>.key` mode 0600).
  No other source file references `terminal_settings`, so app backup/restore
  does not cover terminal data.

Architecture difference that shapes many gaps: Termius has a native
SSH/SFTP/terminal core with live session objects; MDAuto runs OpenSSH /
Mosh / Telnet as shell commands inside the embedded Termux bootstrap
(`buildConnectCommand`, `buildForwardCommand`, `buildSftpCommand` in
`TerminalHub.java`) plus a JSch SFTP browser. Consequences: passwords are
prompted by `ssh` itself and never stored (good), but there is no live
session object to stop a forward, show connection state, approve a host
key in a dialog, or keep sessions alive in a foreground service.

Legend: ✅ Implemented (functional equivalent) · ◐ Partial (exists but
limited, settings-only, or flag-only) · ❌ Missing (absent or labelled
unsupported in UI via `unsupportedNote()`).

## Summary counts

| Section | Rows | ✅ | ◐ | ❌ |
|---|---|---|---|---|
| A. Hosts & groups | 23 | 10 | 8 | 5 |
| B. Keychain / identities | 20 | 6 | 4 | 10 |
| C. Port forwarding | 13 | 7 | 5 | 1 |
| D. Snippets | 13 | 6 | 2 | 5 |
| E. Known hosts | 11 | 6 | 3 | 2 |
| F. SFTP | 21 | 10 | 4 | 7 |
| G. Themes & fonts | 14 | 7 | 4 | 3 |
| H. Settings (35 Termius options) | 35 | 11 | 7 | 17 |
| I. Terminal bars / keys / selection / logs / sessions | 25 | 13 | 4 | 8 |
| J. Navigation / drawer | 8 | 1 | 5 | 2 |
| K. Connection types | 11 | 6 | 4 | 1 |
| L. Security | 15 | 4 | 2 | 9 |
| M. Notifications / widgets / shortcuts | 8 | 0 | 1 | 7 |
| N. Import / export | 12 | 4 | 0 | 8 |
| **Total** | **229** | **91** | **53** | **85** |

Reading the total honestly: of the 85 missing, roughly half are account /
cloud / team / hardware features (sign-in, vault sync, team, 2FA account,
YubiKey, WebAuthn, certificates, PQC, diagnostics, rate/share prompts)
that MDAuto deliberately should not clone. The feasible, high-value gaps
are concentrated in import/export, SFTP depth, host/group inheritance,
real stop/state for port forwarding, session persistence/notification,
and wiring settings that are currently stored but inert (cursor speed,
autocomplete, volume/shake, private-data view).

---

## A. Hosts & groups

Evidence: `HubActivity.renderHosts/hostEditor/groupEditor/hostMenu/
duplicateHost/toggleFavorite/connectHost`, `TerminalHub.resolveHost/
touchHost/buildConnectCommand`.

| # | Feature (Termius) | Status | MDAuto evidence / gap |
|---|---|---|---|
| A1 | Host CRUD (label, address, port, username) | ✅ | `hostEditor()` full form, port validation 0–65535 |
| A2 | Host search | ✅ | `searchField()` + `matches()` over label/host/user/tags |
| A3 | Sort by name / date | ✅ | `hostSort` name/recent/favorites cycle button |
| A4 | Duplicate host | ✅ | `duplicateHost()` (new id, uses reset) |
| A5 | Delete host (confirm) | ✅ | `hostMenu()` case 6 |
| A6 | Connect / connect via SFTP from host menu | ✅ | `hostMenu()` SSH, JSch SFTP, terminal SFTP |
| A7 | Groups CRUD with member count | ✅ | `groupEditor()`, groups listed above hosts |
| A8 | Nested groups (`parentGroup`) | ❌ | flat `groups[]` only, no parent field |
| A9 | Group→host inheritance | ◐ | `resolveHost()` inherits only username, identityId, key, theme, port; not auth fully, proxy, env, startup, charset, font, cursor |
| A10 | Tags (Tag/TagHost entities, filter) | ◐ | free-text `tags` field, searchable; no tag list/filter chips/manage |
| A11 | OS icon + auto-detect OS | ❌ | `unsupportedNote("Detect OS / import shell history")` in settings |
| A12 | Use count + last connected | ◐ | `touchHost()` stores `uses`+`lastConnected`; list shows last date, never shows uses |
| A13 | Per-host backspace type | ❌ | no field |
| A14 | Per-host colour scheme | ◐ | host/group `theme` exists, but applying it overwrites global `theme_id` (`TerminalActivity.onActivityResult` hub_theme) — not per-session |
| A15 | Per-host charset / font size / cursor blink | ❌ | global only |
| A16 | Environment variables per host | ✅ | `env` multi-line → remote `export …; exec $SHELL -l` |
| A17 | Startup snippet per host | ◐ | free-text `startup` command; no snippet picker |
| A18 | Jump host / host chaining | ◐ | single `jumpId` → `ssh -J user@host:port`; no chain list, jump host's own key/identity not passed |
| A19 | Proxy HTTP / SOCKS4 / SOCKS5 per host | ◐ | `proxy` URL → `nc -X` ProxyCommand; no proxy auth, no proxy entity, ignored by JSch SFTP |
| A20 | Quick Connect with suggestions | ◐ | parses `user@host:port` and connects; no history/suggestions, not saved |
| A21 | Multi-select contextual actions (bulk delete/move/change group) | ❌ | single-item `⋮` menu only |
| A22 | Favorite hosts | ✅ | MDAuto extra: `favorite` flag + ★ + sort mode |
| A23 | Host notes | ✅ | MDAuto extra: `notes` field in editor (not shown in list) |

## B. Keychain / identities

Evidence: `renderKeychain/identityMenu/identityEditor/generateKeyDialog/
pasteKeyDialog/saveIdentity/showPublicKey`, `identityKeyFile/chmod 0600`.

| # | Feature | Status | Evidence / gap |
|---|---|---|---|
| B1 | Identity CRUD (label, username) | ◐ | create via generate/paste/import; edit only label+username |
| B2 | Stored password in identity | ❌ | by design: passwords never stored, prompted by ssh/JSch |
| B3 | Generate Ed25519 | ✅ | JSch `KeyPair.ED25519` in `generateKeyDialog()` |
| B4 | Generate RSA | ◐ | RSA 3072 only (no 2048/4096 choice) |
| B5 | Generate ECDSA | ◐ | ECDSA 256 only (no 384/521) |
| B6 | Passphrase on generated key | ✅ | optional passphrase field → encrypted private key |
| B7 | Paste private key | ✅ | `pasteKeyDialog()` (requires "PRIVATE KEY") |
| B8 | Import key from file | ✅ | `ACTION_OPEN_DOCUMENT` (4101); label fixed "Imported key", no prompt |
| B9 | Public key view + copy | ✅ | `showPublicKey()`, derived via JSch when missing |
| B10 | Export private key | ❌ | no export/share of `.key` file |
| B11 | Export/share public key as file | ◐ | copy to clipboard only |
| B12 | Reveal/conceal/replace passphrase, private, public (contextual menus) | ❌ | identity menu = public key / edit / delete only |
| B13 | SSH certificate paste/attach | ❌ | no certificate field |
| B14 | Biometric SSH key | ❌ | app-lock biometric exists, key-bound biometric does not |
| B15 | WebAuthn / FIDO key | ❌ | absent |
| B16 | YubiKey (NFC/USB) | ❌ | absent (NFC permission exists for macros) |
| B17 | Multi-key identity | ❌ | one key per identity |
| B18 | Attached-hosts list per key | ❌ | no reverse lookup UI |
| B19 | Key fingerprint display | ❌ | SHA256 fingerprint exists for known hosts, not identities |
| B20 | Delete identity + key files | ✅ | removes JSON entry and `.key`/`.pub` |

## C. Port forwarding

Evidence: `renderForwarding/ruleEditor/ruleMenu/startRule`,
`buildForwardCommand()` (`ssh -N -L/-R/-D`, `ExitOnForwardFailure=yes`).

| # | Feature | Status | Evidence / gap |
|---|---|---|---|
| C1 | Local forwarding | ✅ | `-L bindAddr:bindPort:destHost:destPort` |
| C2 | Remote forwarding | ✅ | `-R …` |
| C3 | Dynamic (SOCKS) forwarding | ✅ | `-D bindAddr:bindPort` |
| C4 | Label, bind address/port, destination, host picker | ✅ | `ruleEditor()` with validation |
| C5 | Rule search | ✅ | label/destHost |
| C6 | Edit / duplicate / delete rule | ✅ | `ruleMenu()` |
| C7 | Start rule | ✅ | opens session tab running `ssh -N …` |
| C8 | Stop rule | ◐ | only flips `running=false` + toast "Ctrl-C"; ssh keeps running until tab closed |
| C9 | Auto-forwarding on connect/boot | ❌ | no `autoForwarding` field |
| C10 | Guided wizard (per-type pages) | ◐ | single form for all types; dest fields shown even for dynamic |
| C11 | Truthful running state | ◐ | stored flag can lie after ssh exits/fails |
| C12 | Several rules at once | ◐ | possible as separate tabs; no combined view/state |
| C13 | Bind-address safety (gateway ports warning) | ◐ | free-text bindAddr, default 127.0.0.1, no warning for 0.0.0.0 |

## D. Snippets

Evidence: `renderSnippets/snippetMenu/runSnippet/dispatchSnippet/
snippetEditor/packageEditor`.

| # | Feature | Status | Evidence / gap |
|---|---|---|---|
| D1 | Snippet CRUD + script editor | ✅ | `snippetEditor()` |
| D2 | Snippet search | ✅ | label + script |
| D3 | Variables with run-time prompt | ✅ | `{{var}}` regex, one field per variable |
| D4 | Variable defaults / types / validation | ❌ | plain text fields, empty allowed |
| D5 | Execute in current / new session | ✅ | `snippetMenu()` both modes |
| D6 | Close after run | ◐ | appends `exit` — closes the shell, not just the snippet |
| D7 | Snippet packages (grouping) | ✅ | `snippet_packages[]` CRUD + counts |
| D8 | Package store / sharing | ❌ | local packages only |
| D9 | Attach snippet to host / startup snippet | ◐ | host has free-text startup, no snippet reference |
| D10 | Create snippet from command history | ❌ | no history capture |
| D11 | Duplicate / copy snippet | ✅ | `snippetMenu()` |
| D12 | Sort snippets | ❌ | insertion order only |
| D13 | Run on multiple hosts | ❌ | single session dispatch |

## E. Known hosts

Evidence: `knownHostsFile()` = `home/.ssh/known_hosts`,
`knownHostLines/fingerprintOf/renderKnownHosts`, `strict_host_key` pref
wired into `sshOptions()` and JSch config.

| # | Feature | Status | Evidence / gap |
|---|---|---|---|
| E1 | List known hosts | ✅ | parses real OpenSSH `known_hosts` |
| E2 | SHA256 fingerprint display | ✅ | `fingerprintOf()` |
| E3 | Delete entry | ✅ | rewrites file without the line |
| E4 | Add known host to Hosts | ✅ | "+ Hosts" opens prefilled `hostEditor()` (incl. `[host]:port`) |
| E5 | Search | ✅ | hostname + key type |
| E6 | Strict host-key checking toggle | ✅ | `StrictHostKeyChecking=yes` vs `accept-new`, SSH + SFTP |
| E7 | Approve-fingerprint dialog on first connect | ◐ | ssh prompts in-terminal; JSch SFTP has no dialog (accept-new/yes only) |
| E8 | Marker (`@cert-authority`) + comment display | ◐ | marker offset parsed; comment/marker not shown |
| E9 | Hashed hostnames | ◐ | shown as "(hashed host)", deletable, cannot add-to-hosts |
| E10 | Import / export known_hosts | ❌ | no file import/export UI |
| E11 | Edit entry | ❌ | delete + re-add only |

## F. SFTP

Evidence: `SftpActivity` (JSch `ChannelSftp`), `renderSftpPicker`,
`buildSftpCommand()` terminal fallback.

| # | Feature | Status | Evidence / gap |
|---|---|---|---|
| F1 | Host picker (SSH hosts, search) | ✅ | `renderSftpPicker()` |
| F2 | Connect with password | ✅ | password field, never stored |
| F3 | Connect with key + passphrase | ✅ | identity/key path + passphrase field |
| F4 | Directory listing, dirs first, name sort | ✅ | `listDir()/showEntries()` |
| F5 | Navigate into / up | ✅ | folder button + Up |
| F6 | Download file | ✅ | to `sftp_download_dir` (default `home/Downloads`) |
| F7 | Upload file (document picker) | ✅ | `ACTION_OPEN_DOCUMENT` (4201), keeps display name |
| F8 | New folder | ✅ | `mkdirDialog()` |
| F9 | Rename | ✅ | `renameDialog()` |
| F10 | Delete file / folder | ◐ | `rm` / `rmdir` — non-empty folders fail, no recursive delete |
| F11 | Edit remote text file | ❌ | no viewer/editor |
| F12 | Transfer queue, progress %, cancel | ❌ | indeterminate spinner only, one op at a time |
| F13 | Multi-select operations | ❌ | single-entry menu (rename/delete) |
| F14 | Sort options (name/date/size) | ❌ | fixed dirs-first name sort |
| F15 | Filter/search in directory | ❌ | no filter field |
| F16 | File details (date, permissions, chmod) | ◐ | size only (`humanSize`); no mtime/permissions |
| F17 | Private data view / clear | ◐ | Clear exists (`sftp_private` dir); View missing, dir otherwise unused |
| F18 | Jump host / proxy for SFTP | ❌ | JSch session ignores `jumpId`/`proxy` (terminal sftp honors them) |
| F19 | Host-key approval dialog | ◐ | known_hosts file + strict flag; no fingerprint prompt |
| F20 | Path jump / bookmarks | ❌ | path shown as text, not editable |
| F21 | Terminal `sftp` fallback session | ✅ | `buildSftpCommand()` from host menu and picker |

## G. Themes & fonts

Evidence: `TerminalThemes.ALL` (64 `new Scheme`), `renderThemes()`,
settings font row in `renderSettings()`, `assets/fonts/` (JetBrains Mono,
Noto Sans Mono, Vazirmatn, Noto Sans, Noto Naskh Arabic — all OFL).

| # | Feature | Status | Evidence / gap |
|---|---|---|---|
| G1 | 64 colour schemes (bg/fg/cursor/selection/UI + 16 ANSI) | ✅ | all 64 palettes present; defaults renamed MDAuto Dark/Light |
| G2 | Theme preview + apply | ✅ | preview card with sample text + 16 ANSI dots, tap to apply |
| G3 | Theme search | ✅ | `searchField()` in themes section |
| G4 | Favorite themes | ✅ | MDAuto extra: ★ + `favorite_themes` pref (no favorites-only filter) |
| G5 | Per-host / per-group theme | ◐ | stored and inherited, but applying overwrites the global theme |
| G6 | Custom theme editor | ❌ | no create/edit scheme |
| G7 | Import / export theme | ❌ | no JSON import/export |
| G8 | Auto light/dark following system | ❌ | manual selection only |
| G9 | Terminal fonts (Termius: 9 mono) | ◐ | 2 bundled mono (JetBrains Mono, Noto Sans Mono) + Vazirmatn/Noto/Naskh + system mono/serif/sans = 8 choices, fewer true mono faces |
| G10 | Font size control | ✅ | slider 12–96px + pinch + A−/A+ (Termius: 4–21) |
| G11 | Pinch-to-zoom font | ✅ | `onScale()` gated by `pinch_zoom` |
| G12 | Cursor style (block/underline/bar) + blink | ✅ | `cursor_style`, `cursor_blink` applied to view/emulator |
| G13 | Selection colour from theme | ◐ | scheme stores `selection`, terminal inverts fg/bg instead; selection bar uses accent |
| G14 | Chrome colours derived from scheme | ◐ | `bar()/surface()/text()/accent()` derived; not the studied terminalUI tint in all places |

## H. Settings — all 35 Termius options mapped

Evidence: `HubActivity.renderSettings()` (categories Terminal, Appearance,
Keyboard, Connection, SFTP, Notifications, Security, Logs, About) +
`TerminalActivity.loadSettings/applyTheme/onBell/onScale/checkAppLock`.
Termius defaults from scan §10.

| # | Termius option (category) | Status | MDAuto equivalent / gap |
|---|---|---|---|
| H1 | Sign in (Account) | ❌ | no account |
| H2 | Team online (Account) | ❌ | no team |
| H3 | Notifications inbox (Account) | ❌ | no in-app inbox |
| H4 | Join Discord (Account) | ❌ | absent (deliberate) |
| H5 | Font & colours (Terminal) | ✅ | themes section + font family/size |
| H6 | Terminal type (xterm-256color) | ✅ | `term_type` 6 choices → `TERM` env |
| H7 | Hotkeys settings (use_ctrl) | ◐ | Ctrl/Alt one-shot vs lock + back=Escape; no hotkey editor/bindings |
| H8 | Customize keyboard | ◐ | add/delete custom keys; no reorder, grouping, or layout editor |
| H9 | Back buffer size (1000) | ✅ | `scrollback_rows` 100–20000, default 2000, new sessions |
| H10 | Bell settings (off/sound/vibrate/both) | ✅ | `bell_mode` + `onBell()` tone/vibrate |
| H11 | Enable autocomplete (on) | ◐ | toggle only shows AC key that sends TAB; no dictionary/history popup |
| H12 | Pinch to zoom (on) | ✅ | `pinch_zoom` |
| H13 | Cursor speed (125) | ❌ | slider stored (`cursor_speed`) + labelled unsupported; swipe-cursor gesture absent |
| H14 | Prevent sleeping | ✅ | `keep_screen_on` → `FLAG_KEEP_SCREEN_ON` |
| H15 | Experimental keyboard support | ✅ | `char_based_input` → `shouldEnforceCharBasedInput()` |
| H16 | View private data (SFTP) | ❌ | only Clear exists |
| H17 | Clear private data (SFTP) | ✅ | deletes `files/sftp_private` |
| H18 | Keep-alive interval (60) | ✅ | `keepalive_interval` → `ServerAliveInterval` |
| H19 | Keep-alive max count (1) | ✅ | `keepalive_count` → `ServerAliveCountMax` |
| H20 | Post-Quantum Key Exchange (on) | ❌ | labelled unsupported |
| H21 | Detect OS (on) | ❌ | labelled unsupported |
| H22 | Import shell history (on) | ❌ | labelled unsupported |
| H23 | Change notification settings | ✅ | opens system app-notification settings (but see M1: no session notification to configure) |
| H24 | Biometric unlock | ◐ | `app_lock` biometric prompt on terminal entry; no PIN fallback, hub/SFTP not gated |
| H25 | PIN code and Pattern lock | ❌ | absent |
| H26 | Logs storage | ◐ | enable + max lines + export; plain-text pref, not encrypted per-session storage |
| H27 | Send diagnostic data (on) | ❌ | no toggle (and no diagnostics sent) |
| H28 | Allow screenshots timer (181) | ◐ | `allow_screenshots` on/off → `FLAG_SECURE`; no timed allowance |
| H29 | Volume up action | ❌ | labelled unsupported |
| H30 | Volume down action | ❌ | labelled unsupported |
| H31 | Shake action | ❌ | labelled unsupported |
| H32 | Rate app (About) | ❌ | absent |
| H33 | More about / visit site (About) | ❌ | absent |
| H34 | Help & feedback (About) | ◐ | About text + licences dialog only |
| H35 | Debug panel (About) | ❌ | absent |

MDAuto-only settings beyond the 35: encoding/locale (`term_locale`),
extra-keys bar visibility, compression (`-C`), agent forwarding (`-A`,
global), strict host key, connect timeout, SFTP download dir, clear logs,
clear all keys, log category filters. These are implemented and wired
except where noted above.

## I. Terminal bars, extra keys, selection, logs, sessions

Evidence: `TerminalActivity.buildTopBar/buildSessionTabsRow/
buildSelectionBar/populateExtraKeys/showMoreKeys/sendNamedKey/addRepeat/
copySelection/copyAllText/onBell`, `TerminalHub.log/renderLogs`.

| # | Feature | Status | Evidence / gap |
|---|---|---|---|
| I1 | Top/tab bar 50dp | ✅ | `buildTopBar()` 50dp + session tabs row |
| I2 | Multiple session tabs, switch | ✅ | `sessions` list, `switchSession()` |
| I3 | Close tab (long-press + confirm, overflow) | ✅ | `confirmCloseSession/closeSession` |
| I4 | Rename / clone tab | ❌ | label fixed at creation |
| I5 | Extra-keys bar 50×38dp keys | ✅ | `extraKeyButton()` exactly 50dp×38dp, scrollable |
| I6 | ESC/TAB/arrows/Home/End/PgUp/PgDn/Ins/Del | ✅ | main row |
| I7 | F1–F20 | ✅ | more-keys grid; F13–F20 as xterm shifted sequences |
| I8 | 19 Ctrl combinations | ✅ | `ctrlComboLabels()` ^A…^\\ |
| I9 | Symbol keys (Termius 30) | ✅ | 32 symbols in row and grid |
| I10 | Ctrl/Alt toggles, latched state colour | ✅ | teal modifier colour, one-shot or lock mode |
| I11 | AC (autocomplete) key | ◐ | sends TAB only |
| I12 | User custom keys in bar + grid | ✅ | `custom_keys[]` rendered in both |
| I13 | Long-press repeat | ◐ | arrows/nav/ESC/TAB repeat (400ms→80ms); symbols/custom/F-keys do not |
| I14 | Hide-keyboard / Close / Fullscreen keys | ❌ | not in bar or grid |
| I15 | Shift+Tab key | ❌ | absent |
| I16 | Snippets / SFTP / Paste / Paste-password / AI action keys | ◐ | SNIP + PASTE present; SFTP, paste-password, AI absent |
| I17 | Selection toolbar Copy/Paste/Select/Select all | ✅ | 38dp `selectionBar` + Done; long-press selection via Termux view |
| I18 | Selection rendering in theme colour | ◐ | fg/bg inversion, scheme `selection` unused |
| I19 | Swipe-to-move-cursor gesture + speed | ❌ | absent; speed setting inert (H13) |
| I20 | Scrollback viewing | ✅ | Termux view transcript |
| I21 | Categorised logs: search, filter, copy, export, clear | ✅ | `renderLogs()` 12 category filters |
| I22 | Encrypted per-session log files | ❌ | single plain-text `session_log` pref, capped lines |
| I23 | Sessions survive leaving terminal (foreground service) | ❌ | sessions live in `TerminalActivity`; no service/notification, closing activity ends them |
| I24 | Autocomplete popup (dictionary + history) | ❌ | AC = TAB only |
| I25 | Command-history UI | ❌ | shell history only inside session |

## J. Navigation / drawer

Evidence: `HubActivity.SECTIONS` (hosts, terminals, sftp, pf, snippets,
keychain, known, themes, settings, logs), `renderDrawer()` rail/drawer.

| # | Feature | Status | Evidence / gap |
|---|---|---|---|
| J1 | Drawer with 8 sections | ✅ | all 8 + Settings + Logs (10) |
| J2 | Drawer bottom: Settings + Support & feedback | ◐ | Settings is a section; no support/feedback entry |
| J3 | Search in lists | ◐ | hosts/SFTP/PF/snippets/keychain/known/themes/logs; not terminals/settings |
| J4 | Bottom bar Search + Sort | ◐ | sort only on hosts; no bottom app bar |
| J5 | Multi-select contextual menus | ❌ | single-item menus everywhere |
| J6 | Tablet two-pane layout | ◐ | 168dp drawer ≥600dp, 56dp icon rail below; no list+detail two-pane |
| J7 | Terminal onboarding | ❌ | none (app-level onboarding exists elsewhere) |
| J8 | Terminals section = live connections list | ◐ | label snapshot (`session_snapshot`) + recent hosts; rows not tappable to switch/close |

## K. Connection types

Evidence: `buildConnectCommand()` connType ssh/telnet/local/mosh,
`sshOptions()`, host editor connection spinner.

| # | Feature | Status | Evidence / gap |
|---|---|---|---|
| K1 | SSH | ✅ | OpenSSH in bootstrap, auto `pkg install openssh` |
| K2 | Telnet | ✅ | `pkg install inetutils`, port default 23 |
| K3 | Local shell | ✅ | full Termux bootstrap session |
| K4 | Mosh | ◐ | `pkg install mosh`, `mosh --ssh="ssh -p N"`; identity/jump/proxy/env/startup and mosh-server command ignored |
| K5 | Serial (USB) | ❌ | `usb-serial-for-android` present for macro actions (`V9Lib`), no serial terminal/host type |
| K6 | Proxy HTTP/SOCKS4/SOCKS5 | ◐ | see A19 |
| K7 | Jump host | ◐ | see A18 |
| K8 | Agent forwarding | ◐ | global `-A` toggle; no per-host, no agent key storage |
| K9 | Compression | ✅ | global `-C` / JSch zlib (MDAuto extra) |
| K10 | Keep-alive | ✅ | see H18/H19 (SSH command; JSch SFTP keep-alive not set) |
| K11 | Strict host-key check | ✅ | see E6 |

## L. Security

| # | Feature | Status | Evidence / gap |
|---|---|---|---|
| L1 | Passwords never stored | ✅ | prompted by ssh / SFTP field only |
| L2 | Private keys in app-private files, 0600 | ✅ | `terminal_keys/<id>.key`, `chmod 0600` |
| L3 | Key passphrase prompt | ✅ | ssh in-terminal; SFTP passphrase field |
| L4 | Biometric app lock | ◐ | terminal entry only, no fallback (H24) |
| L5 | PIN lock | ❌ | absent |
| L6 | Pattern lock | ❌ | absent |
| L7 | Screenshot/screen-record block | ◐ | on/off `FLAG_SECURE`, no timer (H28) |
| L8 | Encrypted vault / cloud sync | ❌ | no account/sync |
| L9 | Master password | ❌ | absent |
| L10 | Account 2FA/TOTP | ❌ | absent |
| L11 | SSH certificates | ❌ | see B13 |
| L12 | FIDO/WebAuthn/YubiKey | ❌ | see B15/B16 |
| L13 | Known-host verification | ✅ | E6/E7 |
| L14 | Encrypted session logs | ❌ | I22 |
| L15 | Diagnostics opt-out | ❌ | H27 (nothing sent, but no control shown) |

## M. Notifications, widgets, shortcuts

Evidence: manifest (no terminal service/receiver/widget/tile),
`res/xml/shortcuts.xml`, macro widgets/tiles in `V7Components`/`V12Widgets`
(not terminal).

| # | Feature | Status | Evidence / gap |
|---|---|---|---|
| M1 | Active-connections notification | ❌ | no notification posted by terminal code |
| M2 | Foreground service keeping sessions | ❌ | I23 |
| M3 | Launcher Quick Connect shortcut | ◐ | static "terminal" shortcut opens terminal, not quick-connect |
| M4 | Dynamic per-host shortcuts | ❌ | static shortcuts only |
| M5 | Home-screen widget (hosts/sessions) | ❌ | macro widgets only |
| M6 | Quick-settings tile for terminal | ❌ | macro tiles only |
| M7 | Share text to active terminal | ❌ | no `ACTION_SEND` target activity |
| M8 | Reconnect / auto-forward after boot | ❌ | no boot handling for terminal |

## N. Import / export

| # | Feature | Status | Evidence / gap |
|---|---|---|---|
| N1 | Import from `~/.ssh/config` | ❌ | no parser |
| N2 | Quick import (paste host list) | ❌ | quick-connect single host only |
| N3 | Export/import hosts+groups (JSON) | ❌ | data only in prefs |
| N4 | Import private key file | ✅ | B8 |
| N5 | Export private/public key files | ❌ | B10/B11 (copy public only) |
| N6 | Import/export snippets+packages | ❌ | absent |
| N7 | Import/export themes | ❌ | G7 |
| N8 | Import/export known_hosts | ❌ | E10 |
| N9 | Terminal backup/restore (all terminal data) | ❌ | `terminal_settings` untouched by app backup code |
| N10 | Export logs | ✅ | share intent / clipboard fallback |
| N11 | SFTP download/upload | ✅ | F6/F7 |
| N12 | Copy public key | ✅ | B9 |

---

## Prioritized implementation list for one release (v14)

Feasible in one release with own code/texts (no Termius code, assets,
fonts or texts copied; palettes already rebuilt as data, defaults renamed).
Ordered by user value ÷ effort/risk. Items 1–10 are the recommended v14
scope; 11–14 stretch; 15+ explicitly deferred.

1. **Terminal data export/import (N3, N6, N9, E10)** — one JSON bundle
   (hosts, groups, identities metadata, pf_rules, snippets, packages,
   custom_keys, settings, known_hosts text; private keys only behind an
   explicit opt-in + passphrase encryption) via document picker/share.
   Biggest safety win: today terminal data has no backup path at all.
2. **`~/.ssh/config` import (N1, N2)** — parse Host/HostName/User/Port/
   IdentityFile/ProxyJump/ProxyCommand into hosts; also accept pasted
   config text. Pure parser + preview list, no new dependency.
3. **Real port-forward stop + truthful state (C8, C11)** — run forwards
   under a tracked session/PID (or JSch `setPortForwardingL/R` in-process)
   so Stop actually stops and state reflects the process; add
   `autoForwarding` flag (C9) started on terminal open.
4. **Session persistence + active-session notification (I23, M1, M2)** —
   foreground service holding sessions with a notification listing tabs
   and a stop action; Terminals section rows become tappable
   switch/close (J8). Largest item; do it as its own step with on-device
   test.
5. **SFTP depth pack (F11, F14, F15, F16, F20)** — remote text
   view/edit (download→edit→upload), sort by name/date/size, in-dir
   filter, mtime/permissions display, editable path field. All JSch
   `ChannelSftp` calls already available.
6. **SFTP jump/proxy + host-key dialog (F18, F19, E7)** — JSch
   `ProxySOCKS5/ProxyHTTP` and jump via `setPortForwardingL` tunnel;
   fingerprint approval dialog using the existing `fingerprintOf()`.
7. **Host/group inheritance completion (A9, A14, A15, D9)** — inherit
   proxy/env/startup/auth; per-host charset/font-size/cursor-blink;
   startup-snippet picker; per-session theme instead of overwriting
   global `theme_id`.
8. **Wire inert settings (H11, H13, H29–H31, F17)** — swipe-cursor
   gesture using `cursor_speed`; volume-key actions (e.g. font size /
   extra-keys toggle) and shake action with sensitivity; SFTP private
   data view; autocomplete popup from shell history file + bundled
   wordlist (assets/data already has wordlists) replacing TAB-only AC.
9. **Keychain completion (B10, B11, B18, B19, B4/B5)** — export
   private key (with confirm + biometric gate), share public key file,
   attached-hosts list, identity fingerprint, RSA/ECDSA size choices,
   import-key label prompt.
10. **Extra-keys completion (I13–I16, H8)** — Shift+Tab, hide-keyboard,
    SFTP and paste actions in bar/grid; repeat on symbols/custom keys;
    reorder custom keys in customize dialog.
11. **PIN lock fallback (H25, L5)** — own PIN pad gating hub + terminal,
    biometric as alternative; timed screenshot allowance (H28).
12. **Serial terminal (K5)** — host type "serial" using the already
    bundled `usb-serial-for-android` (baud/data/stop/parity fields,
    bridge port I/O to a session view). Medium risk, needs hardware test.
13. **Dynamic host shortcuts + share-to-terminal (M4, M7)** —
    `ShortcutManager` dynamic shortcuts for favorite hosts; exported
    share-target activity writing text into the active session.
14. **Custom theme editor + theme import/export (G6, G7, G13)** — edit
    bg/fg/cursor/selection/ANSI with preview, JSON import/export, and
    actually use scheme `selection` colour in the terminal view.
15. **Deferred / do-not-clone**: account sign-in, team/vault cloud sync,
    master password, account 2FA, Discord/rate prompts, diagnostics
    toggle, PQC KEX (depends on OpenSSH build in bootstrap), OS
    detection/history import (privacy-sensitive, low value), SSH
    certificates, biometric keys, WebAuthn/FIDO, YubiKey, multi-key —
    keep labelled unsupported in UI rather than fake buttons, as v10–v13
    already do.

Suggested v14 acceptance checks: export→wipe→import round-trip preserves
hosts/groups/snippets/rules/settings; ssh-config import preview matches
file; PF stop frees the local port; SFTP edit round-trips a text file;
session survives leaving and re-entering terminal with notification
visible; swipe-cursor and volume actions work on device; no regression
in bootstrap install, tabs, extra keys, or theme apply.

---

## v14 result (2026-12-14, versionCode 20 / versionName 14.0)

Implemented with own code/texts/icons patterned on the logic above;
no Termius code/assets/fonts/texts copied, no ads, no artificial
size, package/name unchanged, installs over v13.2 (same signing
certificate, verified). Strings: +119 keys in base and fa (6,658
each); the other 36 locales received the same keys in English
(6,645 each) pending translation.

| Section | Rows | ✅ before→after | ◐ before→after | ❌ before→after |
|---|---|---|---|---|
| A. Hosts & groups | 23 | 10→21 | 8→2 | 5→0 |
| B. Keychain / identities | 20 | 6→12 | 4→1 | 10→7 |
| C. Port forwarding | 13 | 7→11 | 5→2 | 1→0 |
| D. Snippets | 13 | 6→10 | 2→2 | 5→1 |
| E. Known hosts | 11 | 6→10 | 3→1 | 2→0 |
| F. SFTP | 21 | 10→19 | 4→1 | 7→1 |
| G. Themes & fonts | 14 | 7→11 | 4→3 | 3→0 |
| H. Settings | 35 | 11→21 | 7→4 | 17→10 |
| I. Bars / keys / sessions | 25 | 13→23 | 4→2 | 8→0 |
| J. Navigation / drawer | 8 | 1→2 | 5→6 | 2→0 |
| K. Connection types | 11 | 6→9 | 4→2 | 1→0 |
| L. Security | 15 | 4→8 | 2→1 | 9→6 |
| M. Notifications / shortcuts | 8 | 0→5 | 1→2 | 7→1 |
| N. Import / export | 12 | 4→12 | 0→0 | 8→0 |
| **Total** | **229** | **91→174** | **53→29** | **85→26** |

What landed, by audit item: data bundle export/import JSON with
opt-in AES-256-GCM/PBKDF2-encrypted private keys, merge/replace and
preview (N3/N6/N9/E10); ~/.ssh/config import from home file, picked
file or paste with preview checkboxes and ProxyJump resolution
(N1/N2); real port-forward stop/state via recorded ssh pid
(exec-wrapped, /proc-verified), autoForwarding on terminal open,
bind-address warning (C8/C9/C11/C13); foreground service +
active-session notification with stop-all, sessions survive leaving
the activity (static store + updateTerminalSessionClient), tappable
Terminals rows switch/close (I23/M1/M2/J8); SFTP remote text
edit (512 KB cap), sort name/date/size, in-folder filter,
mtime/permissions/uid details + chmod, editable path, recursive
delete, transfer progress %, jump-host tunnel and HTTP/SOCKS4/5
proxy with auth, host-key fingerprint approval dialog, keep-alive
(F10/F11/F14–F20/K10); nested groups and full inheritance
(proxy/auth/env/startup/charset/font/cursor/backspace/agent/
compression/startup-snippet), per-host charset/font-size/font/
cursor-blink, per-session theme that no longer overwrites the
global theme, startup-snippet picker, jump chain (up to 3) with
single-jump key via ProxyCommand, proxy auth via ncat, mosh honoring
identity/jump/proxy/env/startup, serial host type (A8/A9/A13–A15/
A17–A19/K4–K8); swipe-cursor (two-finger, cursor_speed), volume
up/down and shake actions, autocomplete popup from shell history +
hosts + snippets + common commands, SFTP private-data view
(H8/H11/H13/H16/H29–H31/I19/I24); keychain export private key with
warning, share public key file, attached-hosts list, SHA256
fingerprint, RSA 2048/3072/4096 and ECDSA 256/384/521, import label
prompt (B4/B5/B8/B10/B11/B18/B19); Shift+Tab, hide-keyboard, SFTP
and paste keys in bar and grid, long-press repeat on
symbols/custom/F-action keys, custom-key reorder (I13–I16/H8);
PIN lock gating terminal+hub+SFTP+serial with biometric
alternative, timed screenshot allowance, encrypted-at-rest session
log via AndroidKeyStore (H24/H25/H28/I22/L4/L5/L7/L14); dynamic
launcher shortcuts for favorite hosts via an exported trampoline,
share-text-to-terminal target (M4/M7); custom theme editor
(bg/fg/cursor/selection/16 ANSI), theme JSON import/export,
favorites-only filter, follow-system light/dark, selection bar in
scheme selection colour (G5–G8/G13); tag filter chips, multi-select
bulk delete/move-to-group, uses count, host icon, quick-connect
history, snippet sort, {{var=default}} defaults, run snippet on
multiple hosts, snippet from command history, known-hosts
import/export/edit with marker/comment display, tab rename/clone,
command-history UI (A10/A12/A20/A21/D4/D9/D10/D12/D13/E7/E8/E10/
E11/I4/I25).

Still missing (26), honestly labelled unsupported in UI where
applicable: stored identity password (by design), key
reveal/replace-passphrase UI, SSH certificates, biometric keys,
WebAuthn/FIDO, YubiKey, multi-key identities (B2/B12–B17);
snippet package store (D8); SFTP multi-select (F13); account
sign-in, team, notifications inbox, Discord, PQC KEX, OS detection,
shell-history import, rate/visit prompts, debug panel
(H1–H4/H20–H22/H32/H33/H35); pattern lock, encrypted cloud vault,
master password, account 2FA, certificates, FIDO/YubiKey
(L6/L8–L12); hosts/sessions home-screen widget (M5).
Still partial (29): manual host icon without OS auto-detect (A11),
jump-chain per-hop keys (A18), identity edit label/username only
(B1), PF guided wizard and combined multi-rule view (C10/C12),
snippet variable types/validation and close-after-run semantics
(D4/D6), hashed known hosts (E9), SFTP transfer queue/cancel
(F12), bundled mono font count, selection rendering inside the
Termux renderer (inverts fg/bg; bar uses scheme colour), chrome
tint coverage (G9/G13/G14), hotkey editor (H7), PIN without
pattern (H25), diagnostics label only (H27), help/feedback (H34),
paste-password/AI action keys (I16), drawer support entry, search
in terminals/settings, bottom sort bar, multi-select outside hosts,
tablet two-pane, terminal onboarding note (J2–J7), agent key
storage (K8), diagnostics opt-out label (L15), quick-connect
shortcut, boot reconnect (M3/M8).

Not device-tested yet: install-over-v13.2 data preservation,
session survival + notification, PF stop freeing the port, SFTP
jump/proxy/host-key dialog against a real server, serial hardware,
PIN gate, dynamic shortcuts, share target, swipe/volume/shake.
