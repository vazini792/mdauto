# System setting

- Type: Constraint (`system_setting`)
- Category: other
- Parameter: table:key=value or table:key|op|value (table: system, secure, global; op: == != contains > <)
- Second parameter: Not used

## What it does

Use the System setting constraint to narrow a macro down: the trigger may fire often, but the actions run only while this general automation condition holds. Parameter: table:key=value or table:key|op|value (table: system, secure, global; op: == != contains > <). Permissions: Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked. Example macro: trigger Time of day at 22:00, constraint System setting, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure System setting: first field is table:key=value or table:key|op|value (table: system, secure, global; op: == != contains > <). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## Permissions

Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked.

## Example

Example macro: trigger Time of day at 22:00, constraint System setting, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## If it does not work

If the macro seems to do nothing, System setting may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (table:key=value or table:key|op|value (table: system, secure, global; op: == != contains > <)).
