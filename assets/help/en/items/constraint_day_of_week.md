# Day of week

- Type: Constraint (`day_of_week`)
- Category: other
- Parameter: Days, e.g. Mon,Tue,Wed,Thu,Fri
- Second parameter: Not used

## What it does

Day of week guards a macro with a general automation condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: Days, e.g. Mon,Tue,Wed,Thu,Fri. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint Day of week with parameter Mon,Tue,Wed,Thu,Fri, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Day of week: first field is Days, e.g. Mon,Tue,Wed,Thu,Fri. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint Day of week with parameter Mon,Tue,Wed,Thu,Fri, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Enter the value in exactly the format the hint shows.

## If it does not work

If the macro seems to do nothing, Day of week may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Days, e.g. Mon,Tue,Wed,Thu,Fri).
