# Notification volume compares

- Type: Constraint (`notification_volume`)
- Category: display-sound
- Parameter: Percent 0-100 (at least), or op|percent e.g. >=|50
- Second parameter: Not used

## What it does

Notification volume compares guards a macro with a display and sound condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: Percent 0-100 (at least), or op|percent e.g. >=|50. Permissions: Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android. Example macro: trigger Time of day at 22:00, constraint Notification volume compares with parameter >=|50, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Notification volume compares: first field is Percent 0-100 (at least), or op|percent e.g. >=|50. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |. Percent values must stay between 0 and 100.

## Permissions

Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android.

## Example

Example macro: trigger Time of day at 22:00, constraint Notification volume compares with parameter >=|50, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Write the |-separated parts in exactly that order, with no spaces around the |. Percent values must stay between 0 and 100.

## If it does not work

If the macro seems to do nothing, Notification volume compares may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Percent 0-100 (at least), or op|percent e.g. >=|50).
