# Battery temp above

- Type: Trigger (`battery_temp_above`)
- Category: device-battery
- Parameter: Degrees Celsius, e.g. 40
- Second parameter: Not used

## What it does

Battery temp above is the starting point for device and battery automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Degrees Celsius, e.g. 40. Permissions: Battery state is readable without special permission; exempt MDAuto from battery optimisation so background triggers are not delayed. Example macro: trigger Battery temp above with parameter 40, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Battery temp above: first field is Degrees Celsius, e.g. 40. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Battery state is readable without special permission; exempt MDAuto from battery optimisation so background triggers are not delayed.

## Example

Example macro: trigger Battery temp above with parameter 40, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Battery temp above never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Degrees Celsius, e.g. 40) really matches the event. The run log shows each firing and each skipped constraint.
