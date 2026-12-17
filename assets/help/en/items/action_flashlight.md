# Flashlight on/off

- Type: Action (`flashlight`)
- Category: display-sound
- Parameter: on, off, or empty to toggle
- Second parameter: Not used

## What it does

Flashlight on/off is an action step in display and sound: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: on, off, or empty to toggle. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Flashlight on/off with parameter on, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Flashlight on/off: first field is on, off, or empty to toggle. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Flashlight on/off with parameter on, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Flashlight on/off after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Flashlight on/off fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: on, off, or empty to toggle.
