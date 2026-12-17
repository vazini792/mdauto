# Device orientation is

- Type: Constraint (`device_orientation_is`)
- Category: sensors
- Parameter: face_up, face_down, portrait, landscape
- Second parameter: Not used

## What it does

Device orientation is guards a macro with a sensors condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: face_up, face_down, portrait, landscape. Permissions: Uses built-in sensors; no runtime permission on most phones, but results vary with how the phone is held or pocketed. Example macro: trigger Time of day at 22:00, constraint Device orientation is, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Device orientation is: first field is face_up, face_down, portrait, landscape. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Uses built-in sensors; no runtime permission on most phones, but results vary with how the phone is held or pocketed.

## Example

Example macro: trigger Time of day at 22:00, constraint Device orientation is, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Enter the value in exactly the format the hint shows.

## If it does not work

If the macro seems to do nothing, Device orientation is may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (face_up, face_down, portrait, landscape).
