# Battery above %

- Type: Trigger (`battery_high`)
- Category: device-battery
- Parameter: Percent, e.g. 20
- Second parameter: Not used

## What it does

Battery above % starts a macro when this device and battery event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Percent, e.g. 20. Permissions: Battery state is readable without special permission; exempt MDAuto from battery optimisation so background triggers are not delayed. Example macro: trigger Battery above % with parameter 20, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Battery above %: first field is Percent, e.g. 20. The second field is not used for this item, so leave it empty. Percent values must stay between 0 and 100.

## Permissions

Battery state is readable without special permission; exempt MDAuto from battery optimisation so background triggers are not delayed.

## Example

Example macro: trigger Battery above % with parameter 20, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Percent values must stay between 0 and 100.

## If it does not work

If Battery above % never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Percent, e.g. 20) really matches the event. The run log shows each firing and each skipped constraint.
