# Wait (seconds)

- Type: Action (`wait`)
- Category: macro-control
- Parameter: Seconds, e.g. 5 (decimals ok)
- Second parameter: Not used

## What it does

Add Wait (seconds) to a macro when you want this macro control step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Seconds, e.g. 5 (decimals ok). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Wait (seconds) with parameter 5 (decimals ok, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Wait (seconds): first field is Seconds, e.g. 5 (decimals ok). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Wait (seconds) with parameter 5 (decimals ok, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Wait (seconds) after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Wait (seconds) fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Seconds, e.g. 5 (decimals ok).
