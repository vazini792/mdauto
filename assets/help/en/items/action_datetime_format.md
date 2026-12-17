# Date/time to variable

- Type: Action (`datetime_format`)
- Category: variables-logic
- Parameter: Pattern, e.g. yyyy-MM-dd HH:mm
- Second parameter: Variable (default datetime)

## What it does

Date/time to variable does this variables and logic job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Pattern, e.g. yyyy-MM-dd HH:mm. Second parameter: Variable (default datetime). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Date/time to variable with parameter yyyy-MM-dd HH:mm, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Date/time to variable: first field is Pattern, e.g. yyyy-MM-dd HH:mm. Second field is Variable (default datetime). Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Date/time to variable with parameter yyyy-MM-dd HH:mm, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Date/time to variable after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Date/time to variable fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Pattern, e.g. yyyy-MM-dd HH:mm.
