# Do Not Disturb on

- Type: Constraint (`dnd_on`)
- Category: other
- Parameter: Optional: priority, silence, alarms, or any
- Second parameter: Not used

## What it does

Use the Do Not Disturb on constraint to narrow a macro down: the trigger may fire often, but the actions run only while this general automation condition holds. Parameter: Optional: priority, silence, alarms, or any. Permissions: Changing Do Not Disturb needs DND policy access granted to MDAuto. Example macro: trigger Time of day at 22:00, constraint Do Not Disturb on, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Do Not Disturb on: first field is Optional: priority, silence, alarms, or any. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Changing Do Not Disturb needs DND policy access granted to MDAuto.

## Example

Example macro: trigger Time of day at 22:00, constraint Do Not Disturb on, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If the macro seems to do nothing, Do Not Disturb on may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Optional: priority, silence, alarms, or any).
