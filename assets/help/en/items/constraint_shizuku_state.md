# Shizuku state

- Type: Constraint (`shizuku_state`)
- Category: system
- Parameter: running, installed, stopped
- Second parameter: Not used

## What it does

Use the Shizuku state constraint to narrow a macro down: the trigger may fire often, but the actions run only while this system state condition holds. Parameter: running, installed, stopped. Permissions: Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked. Example macro: trigger Time of day at 22:00, constraint Shizuku state, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Shizuku state: first field is running, installed, stopped. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked.

## Example

Example macro: trigger Time of day at 22:00, constraint Shizuku state, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Enter the value in exactly the format the hint shows.

## If it does not work

If the macro seems to do nothing, Shizuku state may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (running, installed, stopped).
