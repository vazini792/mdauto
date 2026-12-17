# Regex replace

- Type: Action (`regex_replace`)
- Category: files-data
- Parameter: Input text
- Second parameter: Line1 pattern, Line2 replacement ($1 ok), Line3 variable (optional)

## What it does

Regex replace does this files and data job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Input text. Second parameter: Line1 pattern, Line2 replacement ($1 ok), Line3 variable (optional). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Regex replace, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Regex replace: first field is Input text. Second field is Line1 pattern, Line2 replacement ($1 ok), Line3 variable (optional). Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Regex replace, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Regex replace after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Regex replace fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Input text.
