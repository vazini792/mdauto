# NFC off

- Type: Constraint (`nfc_off`)
- Category: other
- Parameter: No parameter needed
- Second parameter: Not used

## What it does

Use the NFC off constraint to narrow a macro down: the trigger may fire often, but the actions run only while this general automation condition holds. Parameter: No parameter needed. Permissions: Needs NFC switched on; the tag must be held close to the phone NFC area. Example macro: trigger Time of day at 22:00, constraint NFC off with no parameter, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure NFC off: first field is No parameter needed. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs NFC switched on; the tag must be held close to the phone NFC area.

## Example

Example macro: trigger Time of day at 22:00, constraint NFC off with no parameter, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Enter the value in exactly the format the hint shows.

## If it does not work

If the macro seems to do nothing, NFC off may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (No parameter needed).
