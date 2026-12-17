# Logic AND/OR/NOT

- Type: Constraint (`logic`)
- Category: variables-logic
- Parameter: e.g. wifi_connected AND NOT screen_off; leaves: constraintId[:param], parentheses ok
- Second parameter: Not used

## What it does

Logic AND/OR/NOT guards a macro with a variables and logic condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: e.g. wifi_connected AND NOT screen_off; leaves: constraintId[:param], parentheses ok. Permissions: Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why. Example macro: trigger Time of day at 22:00, constraint Logic AND/OR/NOT with parameter wifi_connected AND NOT screen_off, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Logic AND/OR/NOT: first field is e.g. wifi_connected AND NOT screen_off; leaves: constraintId[:param], parentheses ok. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why.

## Example

Example macro: trigger Time of day at 22:00, constraint Logic AND/OR/NOT with parameter wifi_connected AND NOT screen_off, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Enter the value in exactly the format the hint shows.

## If it does not work

If the macro seems to do nothing, Logic AND/OR/NOT may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (e.g. wifi_connected AND NOT screen_off; leaves: constraintId[:param], parentheses ok).
