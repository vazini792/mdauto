# Media volume at most %

- Type: Constraint (`volume_lte`)
- Category: other
- Parameter: Percent 0-100
- Second parameter: Not used

## What it does

Use the Media volume at most % constraint to narrow a macro down: the trigger may fire often, but the actions run only while this general automation condition holds. Parameter: Percent 0-100. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint Media volume at most % with parameter 50, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Media volume at most %: first field is Percent 0-100. The second field is not used for this item, so leave it empty. Percent values must stay between 0 and 100.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint Media volume at most % with parameter 50, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Percent values must stay between 0 and 100.

## If it does not work

If the macro seems to do nothing, Media volume at most % may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Percent 0-100).
