# Samsung Routines

- Type: Action (`samsung_routine`)
- Category: device-settings
- Parameter: Routine name/id (Samsung devices only; best-effort intent)
- Second parameter: Not used

## What it does

Samsung Routines is an action step in device settings: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Routine name/id (Samsung devices only; best-effort intent). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Samsung Routines, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Samsung Routines: first field is Routine name/id (Samsung devices only; best-effort intent). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Samsung Routines, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Samsung Routines after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Samsung Routines fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Routine name/id (Samsung devices only; best-effort intent).
