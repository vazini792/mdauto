# USB tethering on

- Type: Constraint (`usb_tethering_on`)
- Category: connectivity
- Parameter: Optional: off
- Second parameter: Not used

## What it does

USB tethering on guards a macro with a connectivity condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: Optional: off. Permissions: Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why. Example macro: trigger Time of day at 22:00, constraint USB tethering on, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure USB tethering on: first field is Optional: off. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why.

## Example

Example macro: trigger Time of day at 22:00, constraint USB tethering on, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If the macro seems to do nothing, USB tethering on may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Optional: off).
