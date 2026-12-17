# Notification present

- Type: Constraint (`notification_present`)
- Category: apps-notifications
- Parameter: Optional: package|text-contains (needs Notification access)
- Second parameter: Not used

## What it does

Notification present is a constraint in apps and notifications: the macro only runs if this condition is true at the moment the trigger fires. Several constraints must all pass. Parameter: Optional: package|text-contains (needs Notification access). Permissions: Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android. Example macro: trigger Time of day at 22:00, constraint Notification present, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Notification present: first field is Optional: package|text-contains (needs Notification access). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android.

## Example

Example macro: trigger Time of day at 22:00, constraint Notification present, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If the macro seems to do nothing, Notification present may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Optional: package|text-contains (needs Notification access)).
