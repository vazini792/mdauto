# Fold angle compares

- Type: Constraint (`fold_angle_is`)
- Category: sensors
- Parameter: op|degrees, e.g. >|90 (hinge sensor where present)
- Second parameter: Not used

## What it does

Use the Fold angle compares constraint to narrow a macro down: the trigger may fire often, but the actions run only while this sensors condition holds. Parameter: op|degrees, e.g. >|90 (hinge sensor where present). Permissions: Uses built-in sensors; no runtime permission on most phones, but results vary with how the phone is held or pocketed. Example macro: trigger Time of day at 22:00, constraint Fold angle compares with parameter >|90 (hinge sensor where present, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Fold angle compares: first field is op|degrees, e.g. >|90 (hinge sensor where present). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Uses built-in sensors; no runtime permission on most phones, but results vary with how the phone is held or pocketed.

## Example

Example macro: trigger Time of day at 22:00, constraint Fold angle compares with parameter >|90 (hinge sensor where present, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If the macro seems to do nothing, Fold angle compares may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (op|degrees, e.g. >|90 (hinge sensor where present)).
