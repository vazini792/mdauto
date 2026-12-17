# Launcher in foreground

- Type: Constraint (`launcher_foreground`)
- Category: apps-notifications
- Parameter: No parameter needed (needs Usage access)
- Second parameter: Not used

## What it does

Use the Launcher in foreground constraint to narrow a macro down: the trigger may fire often, but the actions run only while this apps and notifications condition holds. Parameter: No parameter needed (needs Usage access). Permissions: Needs usage access to see which app is in front or how much data was used. Example macro: trigger Time of day at 22:00, constraint Launcher in foreground with no parameter, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Launcher in foreground: first field is No parameter needed (needs Usage access). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs usage access to see which app is in front or how much data was used.

## Example

Example macro: trigger Time of day at 22:00, constraint Launcher in foreground with no parameter, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Enter the value in exactly the format the hint shows.

## If it does not work

If the macro seems to do nothing, Launcher in foreground may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (No parameter needed (needs Usage access)).
