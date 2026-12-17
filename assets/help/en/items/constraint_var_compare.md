# Variable compares

- Type: Constraint (`var_compare`)
- Category: other
- Parameter: name|op|value, op: == != contains > < >= <=
- Second parameter: Not used

## What it does

Variable compares guards a macro with a general automation condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: name|op|value, op: == != contains > < >= <=. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint Variable compares, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Variable compares: first field is name|op|value, op: == != contains > < >= <=. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint Variable compares, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## If it does not work

If the macro seems to do nothing, Variable compares may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (name|op|value, op: == != contains > < >= <=).
