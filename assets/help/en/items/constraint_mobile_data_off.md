# Mobile data off

- Type: Constraint (`mobile_data_off`)
- Category: other
- Parameter: No parameter needed
- Second parameter: Not used

## What it does

Mobile data off guards a macro with a general automation condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: No parameter needed. Permissions: Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why. Example macro: trigger Time of day at 22:00, constraint Mobile data off with no parameter, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Mobile data off: first field is No parameter needed. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why.

## Example

Example macro: trigger Time of day at 22:00, constraint Mobile data off with no parameter, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Enter the value in exactly the format the hint shows.

## If it does not work

If the macro seems to do nothing, Mobile data off may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (No parameter needed).
