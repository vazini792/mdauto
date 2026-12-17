# Press Back/Home/Recents

- Type: Action (`press_system_button`)
- Category: screen-ui
- Parameter: back, home, recents, notifications, quicksettings, split (needs Accessibility)
- Second parameter: Not used

## What it does

Press Back/Home/Recents is an action step in screen and UI automation: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: back, home, recents, notifications, quicksettings, split (needs Accessibility). Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Time of day at 08:00, then Press Back/Home/Recents, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Press Back/Home/Recents: first field is back, home, recents, notifications, quicksettings, split (needs Accessibility). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Time of day at 08:00, then Press Back/Home/Recents, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Press Back/Home/Recents after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Press Back/Home/Recents fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: back, home, recents, notifications, quicksettings, split (needs Accessibility).
