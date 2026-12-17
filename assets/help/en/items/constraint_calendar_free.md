# No calendar event now

- Type: Constraint (`calendar_free`)
- Category: other
- Parameter: Optional: title contains
- Second parameter: Not used

## What it does

Use the No calendar event now constraint to narrow a macro down: the trigger may fire often, but the actions run only while this general automation condition holds. Parameter: Optional: title contains. Permissions: Needs calendar permission to read or add events. Example macro: trigger Time of day at 22:00, constraint No calendar event now, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure No calendar event now: first field is Optional: title contains. The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs calendar permission to read or add events.

## Example

Example macro: trigger Time of day at 22:00, constraint No calendar event now, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If the macro seems to do nothing, No calendar event now may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Optional: title contains).
