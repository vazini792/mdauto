# Signal level compares

- Type: Constraint (`signal_level`)
- Category: connectivity
- Parameter: op|level0-4, e.g. >=|2
- Second parameter: Not used

## What it does

Use the Signal level compares constraint to narrow a macro down: the trigger may fire often, but the actions run only while this connectivity condition holds. Parameter: op|level0-4, e.g. >=|2. Permissions: Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why. Example macro: trigger Time of day at 22:00, constraint Signal level compares with parameter >=|2, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Signal level compares: first field is op|level0-4, e.g. >=|2. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why.

## Example

Example macro: trigger Time of day at 22:00, constraint Signal level compares with parameter >=|2, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If the macro seems to do nothing, Signal level compares may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (op|level0-4, e.g. >=|2).
