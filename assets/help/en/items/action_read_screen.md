# Read screen

- Type: Action (`read_screen`)
- Category: screen-ui
- Parameter: Variable for screen text (default screen_text; needs Accessibility)
- Second parameter: Not used

## What it does

Read screen does this screen and UI automation job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Variable for screen text (default screen_text; needs Accessibility). Permissions: Needs the MDAuto accessibility service (and, for screenshots, the capture consent Android shows); protected/password screens may appear blank. Example macro: trigger Time of day at 08:00, then Read screen, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Read screen: first field is Variable for screen text (default screen_text; needs Accessibility). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service (and, for screenshots, the capture consent Android shows); protected/password screens may appear blank.

## Example

Example macro: trigger Time of day at 08:00, then Read screen, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Read screen after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Read screen fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Variable for screen text (default screen_text; needs Accessibility).
