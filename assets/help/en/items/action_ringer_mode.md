# Ringer mode

- Type: Action (`ringer_mode`)
- Category: display-sound
- Parameter: normal, vibrate, or silent
- Second parameter: Not used

## What it does

Ringer mode does this display and sound job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: normal, vibrate, or silent. Permissions: Changing Do Not Disturb needs DND policy access granted to MDAuto. Example macro: trigger Time of day at 08:00, then Ringer mode, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Ringer mode: first field is normal, vibrate, or silent. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Changing Do Not Disturb needs DND policy access granted to MDAuto.

## Example

Example macro: trigger Time of day at 08:00, then Ringer mode, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Ringer mode after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Ringer mode fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: normal, vibrate, or silent.
