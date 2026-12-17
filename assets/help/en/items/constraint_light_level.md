# Light level compares

- Type: Constraint (`light_level`)
- Category: sensors
- Parameter: op|lux, e.g. >|100 (one-shot sensor read)
- Second parameter: Not used

## What it does

Light level compares is a constraint in sensors: the macro only runs if this condition is true at the moment the trigger fires. Several constraints must all pass. Parameter: op|lux, e.g. >|100 (one-shot sensor read). Permissions: Uses built-in sensors; no runtime permission on most phones, but results vary with how the phone is held or pocketed. Example macro: trigger Time of day at 22:00, constraint Light level compares with parameter >|100 (one-shot sensor read, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Light level compares: first field is op|lux, e.g. >|100 (one-shot sensor read). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Uses built-in sensors; no runtime permission on most phones, but results vary with how the phone is held or pocketed.

## Example

Example macro: trigger Time of day at 22:00, constraint Light level compares with parameter >|100 (one-shot sensor read, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If the macro seems to do nothing, Light level compares may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (op|lux, e.g. >|100 (one-shot sensor read)).
