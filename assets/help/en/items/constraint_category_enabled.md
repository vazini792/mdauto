# Category enabled

- Type: Constraint (`category_enabled`)
- Category: macro-control
- Parameter: Category name; optional |off
- Second parameter: Not used

## What it does

Category enabled guards a macro with a macro control condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: Category name; optional |off. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint Category enabled, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Category enabled: first field is Category name; optional |off. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint Category enabled, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If the macro seems to do nothing, Category enabled may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Category name; optional |off).
