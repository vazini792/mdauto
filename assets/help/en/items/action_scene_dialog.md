# Scene dialog (text + buttons)

- Type: Action (`scene_dialog`)
- Category: screen-ui
- Parameter: Text to show (title|text also works)
- Second parameter: Buttons|variable, e.g. Yes,No,Maybe|choice (default OK,Cancel|scene_result)

## What it does

Add Scene dialog (text + buttons) to a macro when you want this screen and UI automation step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Text to show (title|text also works). Second parameter: Buttons|variable, e.g. Yes,No,Maybe|choice (default OK,Cancel|scene_result). Permissions: Needs the draw-over-other-apps (overlay) permission. Example macro: trigger Time of day at 08:00, then Scene dialog (text + buttons) with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Scene dialog (text + buttons): first field is Text to show (title|text also works). Second field is Buttons|variable, e.g. Yes,No,Maybe|choice (default OK,Cancel|scene_result). Write the |-separated parts in exactly that order, with no spaces around the |. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

Needs the draw-over-other-apps (overlay) permission.

## Example

Example macro: trigger Time of day at 08:00, then Scene dialog (text + buttons) with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Scene dialog (text + buttons) after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If Scene dialog (text + buttons) fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Text to show (title|text also works).
