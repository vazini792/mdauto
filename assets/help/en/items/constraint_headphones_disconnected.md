# Headphones not connected

- Type: Constraint (`headphones_disconnected`)
- Category: other
- Parameter: No parameter needed
- Second parameter: Not used

## What it does

Use the Headphones not connected constraint to narrow a macro down: the trigger may fire often, but the actions run only while this general automation condition holds. Parameter: No parameter needed. Permissions: Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes. Example macro: trigger Time of day at 22:00, constraint Headphones not connected with no parameter, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Headphones not connected: first field is No parameter needed. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes.

## Example

Example macro: trigger Time of day at 22:00, constraint Headphones not connected with no parameter, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Enter the value in exactly the format the hint shows.

## If it does not work

If the macro seems to do nothing, Headphones not connected may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (No parameter needed).
