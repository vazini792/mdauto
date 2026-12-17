# Auto rotate

- Type: Constraint (`auto_rotate`)
- Category: other
- Parameter: No parameter needed
- Second parameter: Not used

## What it does

Use the Auto rotate constraint to narrow a macro down: the trigger may fire often, but the actions run only while this general automation condition holds. Parameter: No parameter needed. Permissions: Changing system display/sound settings needs the modify-system-settings permission; some makers restrict parts of it. Example macro: trigger Time of day at 22:00, constraint Auto rotate with no parameter, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Auto rotate: first field is No parameter needed. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Changing system display/sound settings needs the modify-system-settings permission; some makers restrict parts of it.

## Example

Example macro: trigger Time of day at 22:00, constraint Auto rotate with no parameter, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Enter the value in exactly the format the hint shows.

## If it does not work

If the macro seems to do nothing, Auto rotate may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (No parameter needed).
