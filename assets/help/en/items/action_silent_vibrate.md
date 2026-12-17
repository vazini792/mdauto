# Silent-mode vibration

- Type: Action (`silent_vibrate`)
- Category: display-sound
- Parameter: on = vibrate mode, off = silent mode
- Second parameter: Not used

## What it does

Silent-mode vibration does this display and sound job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: on = vibrate mode, off = silent mode. Permissions: Changing Do Not Disturb needs DND policy access granted to MDAuto. Example macro: trigger Time of day at 08:00, then Silent-mode vibration, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Silent-mode vibration: first field is on = vibrate mode, off = silent mode. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Changing Do Not Disturb needs DND policy access granted to MDAuto.

## Example

Example macro: trigger Time of day at 08:00, then Silent-mode vibration, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Silent-mode vibration after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Silent-mode vibration fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: on = vibrate mode, off = silent mode.
