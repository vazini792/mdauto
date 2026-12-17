# MDAuto app setting

- Type: Action (`app_setting`)
- Category: macro-control
- Parameter: automation=on/off, monitor=restart, open=settings/accessibility/notifications/usage/overlay/admin
- Second parameter: Not used

## What it does

Add MDAuto app setting to a macro when you want this macro control step done automatically; steps run strictly top to bottom, so its position matters. Parameter: automation=on/off, monitor=restart, open=settings/accessibility/notifications/usage/overlay/admin. Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Time of day at 08:00, then MDAuto app setting, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure MDAuto app setting: first field is automation=on/off, monitor=restart, open=settings/accessibility/notifications/usage/overlay/admin. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Time of day at 08:00, then MDAuto app setting, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put MDAuto app setting after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If MDAuto app setting fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: automation=on/off, monitor=restart, open=settings/accessibility/notifications/usage/overlay/admin.
