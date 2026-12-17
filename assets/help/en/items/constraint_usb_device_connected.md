# USB device connected

- Type: Constraint (`usb_device_connected`)
- Category: connectivity
- Parameter: Optional: device name/vendor id contains
- Second parameter: Not used

## What it does

USB device connected guards a macro with a connectivity condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: Optional: device name/vendor id contains. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint USB device connected, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure USB device connected: first field is Optional: device name/vendor id contains. The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint USB device connected, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If the macro seems to do nothing, USB device connected may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Optional: device name/vendor id contains).
