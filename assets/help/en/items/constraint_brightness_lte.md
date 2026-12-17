# Brightness at most %

- Type: Constraint (`brightness_lte`)
- Category: other
- Parameter: Percent 0-100
- Second parameter: Not used

## What it does

Brightness at most % guards a macro with a general automation condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: Percent 0-100. Permissions: Changing system display/sound settings needs the modify-system-settings permission; some makers restrict parts of it. Example macro: trigger Time of day at 22:00, constraint Brightness at most % with parameter 50, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Brightness at most %: first field is Percent 0-100. The second field is not used for this item, so leave it empty. Percent values must stay between 0 and 100.

## Permissions

Changing system display/sound settings needs the modify-system-settings permission; some makers restrict parts of it.

## Example

Example macro: trigger Time of day at 22:00, constraint Brightness at most % with parameter 50, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Percent values must stay between 0 and 100.

## If it does not work

If the macro seems to do nothing, Brightness at most % may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Percent 0-100).
