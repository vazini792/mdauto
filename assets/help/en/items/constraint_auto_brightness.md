# Auto-brightness on

- Type: Constraint (`auto_brightness`)
- Category: other
- Parameter: Optional: off
- Second parameter: Not used

## What it does

Auto-brightness on is a constraint in general automation: the macro only runs if this condition is true at the moment the trigger fires. Several constraints must all pass. Parameter: Optional: off. Permissions: Changing system display/sound settings needs the modify-system-settings permission; some makers restrict parts of it. Example macro: trigger Time of day at 22:00, constraint Auto-brightness on, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Auto-brightness on: first field is Optional: off. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Changing system display/sound settings needs the modify-system-settings permission; some makers restrict parts of it.

## Example

Example macro: trigger Time of day at 22:00, constraint Auto-brightness on, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If the macro seems to do nothing, Auto-brightness on may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Optional: off).
