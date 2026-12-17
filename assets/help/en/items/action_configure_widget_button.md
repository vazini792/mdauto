# Configure widget button

- Type: Action (`configure_widget_button`)
- Category: system
- Parameter: Macro name/id the widget button runs
- Second parameter: Optional: widget id (empty = all widgets)

## What it does

Configure widget button is an action step in system state: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Macro name/id the widget button runs. Second parameter: Optional: widget id (empty = all widgets). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Configure widget button with parameter My macro, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Configure widget button: first field is Macro name/id the widget button runs. Second field is Optional: widget id (empty = all widgets). Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Configure widget button with parameter My macro, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Configure widget button after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Configure widget button fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Macro name/id the widget button runs.
