# Terminal shared storage ready

- Type: Constraint (`shared_storage_ready`)
- Category: terminal-code
- Parameter: Optional: off
- Second parameter: Not used

## What it does

Use the Terminal shared storage ready constraint to narrow a macro down: the trigger may fire often, but the actions run only while this terminal and code condition holds. Parameter: Optional: off. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint Terminal shared storage ready, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Terminal shared storage ready: first field is Optional: off. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint Terminal shared storage ready, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If the macro seems to do nothing, Terminal shared storage ready may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Optional: off).
