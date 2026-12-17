# Device rooted

- Type: Constraint (`is_rooted`)
- Category: system
- Parameter: Optional: off (su binary/root shell detection)
- Second parameter: Not used

## What it does

Device rooted guards a macro with a system state condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: Optional: off (su binary/root shell detection). Permissions: Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked. Example macro: trigger Time of day at 22:00, constraint Device rooted, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Device rooted: first field is Optional: off (su binary/root shell detection). The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked.

## Example

Example macro: trigger Time of day at 22:00, constraint Device rooted, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If the macro seems to do nothing, Device rooted may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Optional: off (su binary/root shell detection)).
