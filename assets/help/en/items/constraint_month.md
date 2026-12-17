# Month

- Type: Constraint (`month`)
- Category: other
- Parameter: Month(s) 1-12, comma-separated
- Second parameter: Not used

## What it does

Use the Month constraint to narrow a macro down: the trigger may fire often, but the actions run only while this general automation condition holds. Parameter: Month(s) 1-12, comma-separated. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint Month, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Month: first field is Month(s) 1-12, comma-separated. The second field is not used for this item, so leave it empty. Separate several values with commas.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint Month, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Separate several values with commas.

## If it does not work

If the macro seems to do nothing, Month may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Month(s) 1-12, comma-separated).
