# Click UI element

- Type: Action (`ui_click`)
- Category: screen-ui
- Parameter: Visible text, or id:view_id (needs Accessibility)
- Second parameter: Not used

## What it does

Click UI element is an action step in screen and UI automation: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Visible text, or id:view_id (needs Accessibility). Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Time of day at 08:00, then Click UI element, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Click UI element: first field is Visible text, or id:view_id (needs Accessibility). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Time of day at 08:00, then Click UI element, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Click UI element after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Click UI element fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Visible text, or id:view_id (needs Accessibility).
