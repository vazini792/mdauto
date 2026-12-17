# Set UI text field

- Type: Action (`ui_set_text`)
- Category: screen-ui
- Parameter: Field text or id:view_id; empty = focused field
- Second parameter: Text to set

## What it does

Set UI text field does this screen and UI automation job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Field text or id:view_id; empty = focused field. Second parameter: Text to set. Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Time of day at 08:00, then Set UI text field, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Set UI text field: first field is Field text or id:view_id; empty = focused field. Second field is Text to set. Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Time of day at 08:00, then Set UI text field, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Set UI text field after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Set UI text field fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Field text or id:view_id; empty = focused field.
