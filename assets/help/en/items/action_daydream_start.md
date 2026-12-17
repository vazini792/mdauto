# Start screensaver

- Type: Action (`daydream_start`)
- Category: device-settings
- Parameter: No parameter needed (opens screensaver settings if direct start blocked)
- Second parameter: Not used

## What it does

Start screensaver is an action step in device settings: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: No parameter needed (opens screensaver settings if direct start blocked). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Start screensaver with no parameter, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Start screensaver: first field is No parameter needed (opens screensaver settings if direct start blocked). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Start screensaver with no parameter, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Start screensaver after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Start screensaver fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: No parameter needed (opens screensaver settings if direct start blocked).
