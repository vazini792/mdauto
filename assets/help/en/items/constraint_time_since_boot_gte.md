# Time since boot at least minutes

- Type: Constraint (`time_since_boot_gte`)
- Category: other
- Parameter: Minutes
- Second parameter: Not used

## What it does

Time since boot at least minutes guards a macro with a general automation condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: Minutes. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint Time since boot at least minutes with parameter 15, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Time since boot at least minutes: first field is Minutes. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint Time since boot at least minutes with parameter 15, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Enter the value in exactly the format the hint shows.

## If it does not work

If the macro seems to do nothing, Time since boot at least minutes may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Minutes).
