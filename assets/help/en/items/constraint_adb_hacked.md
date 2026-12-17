# ADB-granted secure settings

- Type: Constraint (`adb_hacked`)
- Category: system
- Parameter: Optional: off (WRITE_SECURE_SETTINGS granted)
- Second parameter: Not used

## What it does

ADB-granted secure settings is a constraint in system state: the macro only runs if this condition is true at the moment the trigger fires. Several constraints must all pass. Parameter: Optional: off (WRITE_SECURE_SETTINGS granted). Permissions: Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked. Example macro: trigger Time of day at 22:00, constraint ADB-granted secure settings, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure ADB-granted secure settings: first field is Optional: off (WRITE_SECURE_SETTINGS granted). The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked.

## Example

Example macro: trigger Time of day at 22:00, constraint ADB-granted secure settings, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If the macro seems to do nothing, ADB-granted secure settings may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Optional: off (WRITE_SECURE_SETTINGS granted)).
