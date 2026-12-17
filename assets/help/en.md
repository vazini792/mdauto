# MDAuto help

MDAuto is an automation app: you describe **when** something should happen
and **what** the phone should do, and MDAuto watches for that moment and
runs your steps. It also contains a real Linux terminal (the Termux tab),
so macros can run shell commands and Python.

Everything in this guide uses MDAuto's own screens and wording.

## The pieces of a macro

A macro has four parts:

- **Name and category** — how you find it later. Categories are just
  labels; you can invent your own.
- **Trigger** — the event that starts the macro: a time of day, the
  battery dropping, Wi-Fi connecting, an SMS arriving, a shake, and many
  more. Some triggers take a parameter, for example the percentage for a
  battery trigger or a keyword for an SMS trigger.
- **Actions** — the steps, run strictly from top to bottom: show a
  message, vibrate, change volume or brightness, open an app or a web
  page, speak text, send an SMS, run shell or Python, set a variable,
  wait, and so on.
- **Constraints** — optional conditions that must *all* be true at the
  moment the trigger fires, such as "only on weekdays", "only while
  charging" or "only between 22:00 and 07:00". If any constraint fails,
  the macro does not run.

A macro also has an on/off switch. Switched-off macros never run from
their trigger, but you can still test-run them by hand.

## Creating your first macro

1. Tap **New macro** (Home quick actions, or the + button).
2. Give it a name, for example "Low battery warning".
3. Tap the trigger row and pick one, for example *Battery below %*, then
   set its parameter (20).
4. Tap **Add action** and pick, for example, *Notification*, then type
   the text. You can use variables in the text (see below):
   `Battery is low: {battery}%`.
5. Optionally add constraints.
6. Tap **Save macro**, then **Test run now** to see it work immediately.
   Test runs ignore constraints on purpose.

The **Templates** tab is a shortcut: pick a ready-made macro, add it,
then edit the details. Templates are added switched off, so nothing runs
until you review and enable them. A few templates contain placeholders
(a place's coordinates, an app package name, a phone number) — edit
those before switching the macro on.

## Variables and magic text

Variables are named values your macros can read and write. Write
`{name}` inside any action parameter and MDAuto substitutes the current
value when the action runs.

- Your own variables live in the **Variables** screen (drawer). The
  *Set variable* and *Math* actions create and update them.
- Built-in values include `{date}`, `{time}`, `{datetime}`, `{battery}`,
  `{now}`, `{wifi_ssid}`, `{device_model}`, `{clipboard}` and many more.
- Triggers fill in their own values, for example `{sms_sender}` and
  `{sms_body}` for an SMS trigger, `{notification_text}` for a
  notification trigger, `{call_number}` for call triggers,
  `{launched_app}` for the app-launched trigger and `{nfc_id}` for NFC.
- Structured values work too: a variable can hold a list or a small
  dictionary, addressed like `{user.name}` or `{items[0]}`.

Example: a counter macro with trigger *Manual*, action *Math* with
expression `{count}+1` saved into `count`, then a *Toast* saying
`Count is now {count}`.

## Logic: if, loops and action blocks

- **If / Else / End If** actions run the steps between them only when a
  condition holds, for example battery at least 50 or a variable equal
  to some value.
- **Loop / End loop** repeats steps a number of times, while a condition
  holds, or once per item of a list variable. Inside the loop,
  `{loop_index}`, `{loop_count}` and `{loop_item}` are set for you.
- **Wait** pauses between steps; decimals are allowed (0.5 seconds).
- **Action blocks** (drawer) are reusable groups of actions with named
  inputs and outputs. Build a block once, then run it from many macros
  with the *Run action block* action instead of copying steps around.

## The terminal tab

The **Termux** tab is a full Linux terminal inside MDAuto, with its own
home directory and package manager:

- The first time you open it, setup runs for a little while. Let it
  finish before typing.
- Install tools with `pkg install ...`, for example `pkg install python`.
- The **Python setup** helper on the Home tab tells you whether Python
  is ready and can run a small hello test.
- Macro actions can use the same environment: the *Shell command* action
  runs a command and can save its output into a variable, the *Python*
  action runs Python code, and the *Termux command* action targets the
  embedded environment explicitly. Output variables let later actions
  (a toast, a file write, an SMS) use the result.

The terminal environment is separate from any Termux app you may also
have installed; files and packages are not shared between them.

## Import, export and backup

- **Export** (drawer, Import / Export) saves your macros and variables
  as JSON — to a file you choose, as shared text, or into
  `Download/MDAuto`.
- **Import** reads such a file (or pasted JSON) and *adds* the macros to
  yours; existing macros are kept, and the import report tells you how
  many arrived. Macro JSON exported from other automation apps is also
  recognised where possible, with a report of anything that could not be
  converted.
- A full **backup** additionally includes your settings (language, theme,
  accent, widget/tile choices), so restoring it on a fresh install brings
  everything back. Restore can merge into what you have or replace it.
- Keep a backup somewhere safe before experimenting with big imports.

## Permissions

MDAuto only needs the access your macros actually use. The
**Permissions** centre (drawer) lists each one, shows whether it is on,
and opens the matching system page when you tap a row:

- **Runtime permissions** — SMS, calls, location, calendar, contacts,
  microphone and similar, granted in a batch or one by one.
- **Accessibility service** — lets macros tap buttons, fill text fields,
  take screenshots and lock the screen.
- **Notification access** — needed for the notification trigger and for
  clearing or reading notifications.
- **Usage access** — needed to notice which app was launched.
- **Display over other apps** — floating buttons and overlay text.
- **Modify system settings** — brightness and screen-timeout actions.
- **Ignore battery optimisation** — keeps triggers reliable while
  MDAuto is in the background. Recommended if time triggers ever fire
  late.
- **Exact alarms** — time-of-day triggers fire on the minute.
- **Do Not Disturb access** — needed for the Do Not Disturb action.
- **Device admin** — a lock-screen fallback; only the lock policy is
  used, nothing else.
- **Background location** — location triggers while the app is closed.

If a macro does nothing, check in this order: is it switched on, did the
trigger really happen, do its constraints all hold, and does it have the
permission its trigger or actions need? The **Run log** (drawer) records
recent runs and their results.

## Settings

- **Language** — MDAuto ships with English, Persian and a range of other
  UI languages; switching recreates the screen in the new language.
- **Theme** — dark, light, or follow the system.
- **Accent colour** — pick the highlight colour used across the app.
- **Sounds** — MDAuto includes its own notification and alarm tones; the
  *Play sound* action can play them by name (for example `chime_soft`
  or `alarm_rise`) as well as the system ringtone, notification and
  alarm sounds, or an audio file.
- **Shortcuts** — home-screen widget and quick-settings tile can run a
  macro you choose; a floating button can do the same from any app.

## Good habits

- Start from a template and change one thing at a time.
- Test-run after every edit; watch the run log.
- Give macros clear names and categories before the list grows.
- Be careful with actions that send messages, make calls or delete
  files: test them with your own number and harmless paths first.
- Export a backup before large changes.
