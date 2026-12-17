# Foreground app

- Type: Constraint (`foreground_app`)
- Category: other
- Parameter: Package name contains (needs Usage access)
- Second parameter: Not used

## What it does

Use the Foreground app constraint to narrow a macro down: the trigger may fire often, but the actions run only while this general automation condition holds. Parameter: Package name contains (needs Usage access). Permissions: Needs usage access to see which app is in front or how much data was used. Example macro: trigger Time of day at 22:00, constraint Foreground app with parameter com.example.app, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Foreground app: first field is Package name contains (needs Usage access). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## Permissions

Needs usage access to see which app is in front or how much data was used.

## Example

Example macro: trigger Time of day at 22:00, constraint Foreground app with parameter com.example.app, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## If it does not work

If the macro seems to do nothing, Foreground app may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Package name contains (needs Usage access)).
