# Else if confirmed

- Type: Action (`else_if_confirmed`)
- Category: variables-logic
- Parameter: Confirmation message (only asked if no earlier branch ran)
- Second parameter: Optional: variable for ok/cancel

## What it does

Else if confirmed does this variables and logic job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Confirmation message (only asked if no earlier branch ran). Second parameter: Optional: variable for ok/cancel. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Else if confirmed, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Else if confirmed: first field is Confirmation message (only asked if no earlier branch ran). Second field is Optional: variable for ok/cancel. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Else if confirmed, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Else if confirmed after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Else if confirmed fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Confirmation message (only asked if no earlier branch ran).
