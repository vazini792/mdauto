# Compare value

- Type: Constraint (`compare_value`)
- Category: other
- Parameter: left|op|right; {var} works on both sides
- Second parameter: Not used

## What it does

Use the Compare value constraint to narrow a macro down: the trigger may fire often, but the actions run only while this general automation condition holds. Parameter: left|op|right; {var} works on both sides. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint Compare value, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Compare value: first field is left|op|right; {var} works on both sides. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint Compare value, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Write the |-separated parts in exactly that order, with no spaces around the |. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If the macro seems to do nothing, Compare value may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (left|op|right; {var} works on both sides).
