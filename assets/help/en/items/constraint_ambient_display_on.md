# Ambient display on

- Type: Constraint (`ambient_display_on`)
- Category: device-battery
- Parameter: Optional: off
- Second parameter: Not used

## What it does

Ambient display on is a constraint in device and battery: the macro only runs if this condition is true at the moment the trigger fires. Several constraints must all pass. Parameter: Optional: off. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint Ambient display on, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Ambient display on: first field is Optional: off. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint Ambient display on, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If the macro seems to do nothing, Ambient display on may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Optional: off).
