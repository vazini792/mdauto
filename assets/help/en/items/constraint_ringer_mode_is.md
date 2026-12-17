# Ringer mode is

- Type: Constraint (`ringer_mode_is`)
- Category: other
- Parameter: normal, vibrate, silent, or vibrate_or_silent
- Second parameter: Not used

## What it does

Ringer mode is is a constraint in general automation: the macro only runs if this condition is true at the moment the trigger fires. Several constraints must all pass. Parameter: normal, vibrate, silent, or vibrate_or_silent. Permissions: Changing Do Not Disturb needs DND policy access granted to MDAuto. Example macro: trigger Time of day at 22:00, constraint Ringer mode is, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Ringer mode is: first field is normal, vibrate, silent, or vibrate_or_silent. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Changing Do Not Disturb needs DND policy access granted to MDAuto.

## Example

Example macro: trigger Time of day at 22:00, constraint Ringer mode is, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Enter the value in exactly the format the hint shows.

## If it does not work

If the macro seems to do nothing, Ringer mode is may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (normal, vibrate, silent, or vibrate_or_silent).
