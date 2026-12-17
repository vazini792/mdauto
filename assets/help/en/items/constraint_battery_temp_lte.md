# Battery temp at most °C

- Type: Constraint (`battery_temp_lte`)
- Category: other
- Parameter: Degrees Celsius
- Second parameter: Not used

## What it does

Use the Battery temp at most °C constraint to narrow a macro down: the trigger may fire often, but the actions run only while this general automation condition holds. Parameter: Degrees Celsius. Permissions: Battery state is readable without special permission; exempt MDAuto from battery optimisation so background triggers are not delayed. Example macro: trigger Time of day at 22:00, constraint Battery temp at most °C, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Battery temp at most °C: first field is Degrees Celsius. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Battery state is readable without special permission; exempt MDAuto from battery optimisation so background triggers are not delayed.

## Example

Example macro: trigger Time of day at 22:00, constraint Battery temp at most °C, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Enter the value in exactly the format the hint shows.

## If it does not work

If the macro seems to do nothing, Battery temp at most °C may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Degrees Celsius).
