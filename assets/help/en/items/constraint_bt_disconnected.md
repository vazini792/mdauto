# Bluetooth not connected

- Type: Constraint (`bt_disconnected`)
- Category: other
- Parameter: Optional: device name contains
- Second parameter: Not used

## What it does

Use the Bluetooth not connected constraint to narrow a macro down: the trigger may fire often, but the actions run only while this general automation condition holds. Parameter: Optional: device name contains. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint Bluetooth not connected, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Bluetooth not connected: first field is Optional: device name contains. The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint Bluetooth not connected, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If the macro seems to do nothing, Bluetooth not connected may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Optional: device name contains).
