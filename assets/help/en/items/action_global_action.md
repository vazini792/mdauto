# Global action (back/home/...)

- Type: Action (`global_action`)
- Category: screen-ui
- Parameter: back, home, recents, notifications, quicksettings, split
- Second parameter: Not used

## What it does

Global action (back/home/...) does this screen and UI automation job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: back, home, recents, notifications, quicksettings, split. Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Time of day at 08:00, then Global action (back/home/...), then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Global action (back/home/...): first field is back, home, recents, notifications, quicksettings, split. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Time of day at 08:00, then Global action (back/home/...), then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Global action (back/home/...) after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Global action (back/home/...) fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: back, home, recents, notifications, quicksettings, split.
