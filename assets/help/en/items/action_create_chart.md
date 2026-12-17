# Create chart image

- Type: Action (`create_chart`)
- Category: files-data
- Parameter: type|title|label=value,label2=value2  type: bar, line, pie
- Second parameter: Optional: output PNG path|variable; add |show to display

## What it does

Create chart image is an action step in files and data: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: type|title|label=value,label2=value2  type: bar, line, pie. Second parameter: Optional: output PNG path|variable; add |show to display. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Create chart image, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Create chart image: first field is type|title|label=value,label2=value2  type: bar, line, pie. Second field is Optional: output PNG path|variable; add |show to display. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Create chart image, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Create chart image after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Create chart image fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: type|title|label=value,label2=value2  type: bar, line, pie.
