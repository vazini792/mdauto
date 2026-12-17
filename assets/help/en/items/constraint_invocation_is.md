# Invoked by trigger

- Type: Constraint (`invocation_is`)
- Category: macro-control
- Parameter: Trigger id, manual, or comma-separated ids
- Second parameter: Not used

## What it does

Invoked by trigger is a constraint in macro control: the macro only runs if this condition is true at the moment the trigger fires. Several constraints must all pass. Parameter: Trigger id, manual, or comma-separated ids. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint Invoked by trigger, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Invoked by trigger: first field is Trigger id, manual, or comma-separated ids. The second field is not used for this item, so leave it empty. Separate several values with commas.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint Invoked by trigger, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Separate several values with commas.

## If it does not work

If the macro seems to do nothing, Invoked by trigger may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Trigger id, manual, or comma-separated ids).
