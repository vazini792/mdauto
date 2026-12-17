# Quick tile state is

- Type: Constraint (`tile_state_is`)
- Category: system
- Parameter: on, off, inactive, or label contains
- Second parameter: Not used

## What it does

Quick tile state is is a constraint in system state: the macro only runs if this condition is true at the moment the trigger fires. Several constraints must all pass. Parameter: on, off, inactive, or label contains. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint Quick tile state is with parameter on, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Quick tile state is: first field is on, off, inactive, or label contains. The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint Quick tile state is with parameter on, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## If it does not work

If the macro seems to do nothing, Quick tile state is may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (on, off, inactive, or label contains).
