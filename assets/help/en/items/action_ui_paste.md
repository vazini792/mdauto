# Paste into UI field

- Type: Action (`ui_paste`)
- Category: screen-ui
- Parameter: Text to paste; empty = paste clipboard
- Second parameter: Not used

## What it does

Paste into UI field is an action step in screen and UI automation: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Text to paste; empty = paste clipboard. Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Time of day at 08:00, then Paste into UI field with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Paste into UI field: first field is Text to paste; empty = paste clipboard. The second field is not used for this item, so leave it empty. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Time of day at 08:00, then Paste into UI field with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Paste into UI field after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If Paste into UI field fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Text to paste; empty = paste clipboard.
