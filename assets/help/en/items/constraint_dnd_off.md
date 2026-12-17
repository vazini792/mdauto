# Do Not Disturb off

- Type: Constraint (`dnd_off`)
- Category: other
- Parameter: No parameter needed
- Second parameter: Not used

## What it does

Do Not Disturb off guards a macro with a general automation condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: No parameter needed. Permissions: Changing Do Not Disturb needs DND policy access granted to MDAuto. Example macro: trigger Time of day at 22:00, constraint Do Not Disturb off with no parameter, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Do Not Disturb off: first field is No parameter needed. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Changing Do Not Disturb needs DND policy access granted to MDAuto.

## Example

Example macro: trigger Time of day at 22:00, constraint Do Not Disturb off with no parameter, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Enter the value in exactly the format the hint shows.

## If it does not work

If the macro seems to do nothing, Do Not Disturb off may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (No parameter needed).
