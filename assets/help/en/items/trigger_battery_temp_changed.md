# Battery temperature changed

- Type: Trigger (`battery_temp_changed`)
- Category: device-battery
- Parameter: Optional: variable for temperature
- Second parameter: Not used

## What it does

Battery temperature changed starts a macro when this device and battery event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Optional: variable for temperature. Permissions: Battery state is readable without special permission; exempt MDAuto from battery optimisation so background triggers are not delayed. Example macro: trigger Battery temperature changed, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Battery temperature changed: first field is Optional: variable for temperature. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Battery state is readable without special permission; exempt MDAuto from battery optimisation so background triggers are not delayed.

## Example

Example macro: trigger Battery temperature changed, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Battery temperature changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: variable for temperature) really matches the event. The run log shows each firing and each skipped constraint.
