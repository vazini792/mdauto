# Hotspot on

- Type: Constraint (`hotspot_on`)
- Category: connectivity
- Parameter: Optional: off (state read may need privileged access)
- Second parameter: Not used

## What it does

Use the Hotspot on constraint to narrow a macro down: the trigger may fire often, but the actions run only while this connectivity condition holds. Parameter: Optional: off (state read may need privileged access). Permissions: Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked. Example macro: trigger Time of day at 22:00, constraint Hotspot on, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Hotspot on: first field is Optional: off (state read may need privileged access). The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked.

## Example

Example macro: trigger Time of day at 22:00, constraint Hotspot on, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If the macro seems to do nothing, Hotspot on may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Optional: off (state read may need privileged access)).
