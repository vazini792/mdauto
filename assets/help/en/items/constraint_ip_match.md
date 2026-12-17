# IP address matches

- Type: Constraint (`ip_match`)
- Category: other
- Parameter: IP address or prefix contains
- Second parameter: Not used

## What it does

Use the IP address matches constraint to narrow a macro down: the trigger may fire often, but the actions run only while this general automation condition holds. Parameter: IP address or prefix contains. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint IP address matches, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure IP address matches: first field is IP address or prefix contains. The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint IP address matches, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## If it does not work

If the macro seems to do nothing, IP address matches may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (IP address or prefix contains).
