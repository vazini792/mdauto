# Stopwatch

- Type: Action (`stopwatch`)
- Category: device-settings
- Parameter: start, pause, reset, reset_start, or variable name to read elapsed ms
- Second parameter: Not used

## What it does

Stopwatch is an action step in device settings: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: start, pause, reset, reset_start, or variable name to read elapsed ms. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Stopwatch, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Stopwatch: first field is start, pause, reset, reset_start, or variable name to read elapsed ms. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Stopwatch, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Stopwatch after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Stopwatch fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: start, pause, reset, reset_start, or variable name to read elapsed ms.
