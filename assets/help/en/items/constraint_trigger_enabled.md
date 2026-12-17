# Trigger enabled

- Type: Constraint (`trigger_enabled`)
- Category: macro-control
- Parameter: Trigger id or macro name:trigger id; optional |off
- Second parameter: Not used

## What it does

Trigger enabled is a constraint in macro control: the macro only runs if this condition is true at the moment the trigger fires. Several constraints must all pass. Parameter: Trigger id or macro name:trigger id; optional |off. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint Trigger enabled, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Trigger enabled: first field is Trigger id or macro name:trigger id; optional |off. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint Trigger enabled, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If the macro seems to do nothing, Trigger enabled may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Trigger id or macro name:trigger id; optional |off).
