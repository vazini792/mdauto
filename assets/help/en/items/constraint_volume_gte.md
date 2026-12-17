# Media volume at least %

- Type: Constraint (`volume_gte`)
- Category: other
- Parameter: Percent 0-100
- Second parameter: Not used

## What it does

Media volume at least % guards a macro with a general automation condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: Percent 0-100. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint Media volume at least % with parameter 50, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Media volume at least %: first field is Percent 0-100. The second field is not used for this item, so leave it empty. Percent values must stay between 0 and 100.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint Media volume at least % with parameter 50, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Percent values must stay between 0 and 100.

## If it does not work

If the macro seems to do nothing, Media volume at least % may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Percent 0-100).
