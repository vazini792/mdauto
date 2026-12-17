# Battery at least %

- Type: Constraint (`battery_gte`)
- Category: other
- Parameter: Percent, e.g. 50
- Second parameter: Not used

## What it does

Battery at least % is a constraint in general automation: the macro only runs if this condition is true at the moment the trigger fires. Several constraints must all pass. Parameter: Percent, e.g. 50. Permissions: Battery state is readable without special permission; exempt MDAuto from battery optimisation so background triggers are not delayed. Example macro: trigger Time of day at 22:00, constraint Battery at least % with parameter 50, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Battery at least %: first field is Percent, e.g. 50. The second field is not used for this item, so leave it empty. Percent values must stay between 0 and 100.

## Permissions

Battery state is readable without special permission; exempt MDAuto from battery optimisation so background triggers are not delayed.

## Example

Example macro: trigger Time of day at 22:00, constraint Battery at least % with parameter 50, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Percent values must stay between 0 and 100.

## If it does not work

If the macro seems to do nothing, Battery at least % may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Percent, e.g. 50).
