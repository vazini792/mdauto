# Accessibility on

- Type: Constraint (`accessibility_on`)
- Category: other
- Parameter: No parameter needed
- Second parameter: Not used

## What it does

Accessibility on guards a macro with a general automation condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: No parameter needed. Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Time of day at 22:00, constraint Accessibility on with no parameter, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Accessibility on: first field is No parameter needed. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Time of day at 22:00, constraint Accessibility on with no parameter, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Enter the value in exactly the format the hint shows.

## If it does not work

If the macro seems to do nothing, Accessibility on may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (No parameter needed).
