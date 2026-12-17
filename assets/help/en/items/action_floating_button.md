# Floating button on/off

- Type: Action (`floating_button`)
- Category: screen-ui
- Parameter: on, off, or toggle
- Second parameter: Optional: macro name/id the button runs

## What it does

Floating button on/off is an action step in screen and UI automation: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: on, off, or toggle. Second parameter: Optional: macro name/id the button runs. Permissions: Needs the draw-over-other-apps (overlay) permission. Example macro: trigger Time of day at 08:00, then Floating button on/off with parameter on, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Floating button on/off: first field is on, off, or toggle. Second field is Optional: macro name/id the button runs. Enter the value in exactly the format the hint shows.

## Permissions

Needs the draw-over-other-apps (overlay) permission.

## Example

Example macro: trigger Time of day at 08:00, then Floating button on/off with parameter on, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Floating button on/off after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Floating button on/off fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: on, off, or toggle.
