# Battery saver off

- Type: Trigger (`battery_saver_off`)
- Category: device-battery
- Parameter: No parameter needed
- Second parameter: Not used

## What it does

Battery saver off starts a macro when this device and battery event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: No parameter needed. Permissions: Battery state is readable without special permission; exempt MDAuto from battery optimisation so background triggers are not delayed. Example macro: trigger Battery saver off with no parameter, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Battery saver off: first field is No parameter needed. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Battery state is readable without special permission; exempt MDAuto from battery optimisation so background triggers are not delayed.

## Example

Example macro: trigger Battery saver off with no parameter, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Battery saver off never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (No parameter needed) really matches the event. The run log shows each firing and each skipped constraint.
