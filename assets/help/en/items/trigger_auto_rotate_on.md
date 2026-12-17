# Auto rotate on

- Type: Trigger (`auto_rotate_on`)
- Category: device-battery
- Parameter: No parameter needed
- Second parameter: Not used

## What it does

As a trigger, Auto rotate on watches for this device and battery event and runs the macro actions in order as soon as it occurs. Parameter: No parameter needed. Permissions: Changing system display/sound settings needs the modify-system-settings permission; some makers restrict parts of it. Example macro: trigger Auto rotate on with no parameter, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Auto rotate on: first field is No parameter needed. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Changing system display/sound settings needs the modify-system-settings permission; some makers restrict parts of it.

## Example

Example macro: trigger Auto rotate on with no parameter, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Auto rotate on never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (No parameter needed) really matches the event. The run log shows each firing and each skipped constraint.
