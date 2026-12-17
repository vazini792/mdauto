# Key event

- Type: Action (`key_event`)
- Category: screen-ui
- Parameter: Key name (back, home, recents, notifications, quicksettings, volume_up, enter...) or numeric key code
- Second parameter: Not used

## What it does

Key event is an action step in screen and UI automation: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Key name (back, home, recents, notifications, quicksettings, volume_up, enter...) or numeric key code. Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Time of day at 08:00, then Key event, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Key event: first field is Key name (back, home, recents, notifications, quicksettings, volume_up, enter...) or numeric key code. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Time of day at 08:00, then Key event, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Key event after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Key event fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Key name (back, home, recents, notifications, quicksettings, volume_up, enter...) or numeric key code.
