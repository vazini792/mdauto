# Proximity near/far

- Type: Constraint (`proximity_state`)
- Category: sensors
- Parameter: near or far (one-shot sensor read)
- Second parameter: Not used

## What it does

Proximity near/far guards a macro with a sensors condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: near or far (one-shot sensor read). Permissions: Uses built-in sensors; no runtime permission on most phones, but results vary with how the phone is held or pocketed. Example macro: trigger Time of day at 22:00, constraint Proximity near/far, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Proximity near/far: first field is near or far (one-shot sensor read). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Uses built-in sensors; no runtime permission on most phones, but results vary with how the phone is held or pocketed.

## Example

Example macro: trigger Time of day at 22:00, constraint Proximity near/far, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Enter the value in exactly the format the hint shows.

## If it does not work

If the macro seems to do nothing, Proximity near/far may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (near or far (one-shot sensor read)).
