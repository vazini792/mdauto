# Repeat previous action

- Type: Action (`repeat_previous`)
- Category: macro-control
- Parameter: Repeat the action above this one N more times (max 100)
- Second parameter: Not used

## What it does

Repeat previous action does this macro control job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Repeat the action above this one N more times (max 100). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Repeat previous action, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Repeat previous action: first field is Repeat the action above this one N more times (max 100). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Repeat previous action, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Repeat previous action after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Repeat previous action fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Repeat the action above this one N more times (max 100).
