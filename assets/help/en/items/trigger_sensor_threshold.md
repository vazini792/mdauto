# Sensor threshold

- Type: Trigger (`sensor_threshold`)
- Category: sensors
- Parameter: sensor|above|value or sensor|below|value or sensor|range|min|max; optional |componentIndex (sensor: light, proximity, accelerometer, gyroscope, magnetic, pressure, humidity, temperature, step, gravity, rotation, or TYPE number)
- Second parameter: Not used

## What it does

As a trigger, Sensor threshold watches for this sensors event and runs the macro actions in order as soon as it occurs. Parameter: sensor|above|value or sensor|below|value or sensor|range|min|max; optional |componentIndex (sensor: light, proximity, accelerometer, gyroscope, magnetic, pressure, humidity, temperature, step, gravity, rotation, or TYPE number). Permissions: Changing system display/sound settings needs the modify-system-settings permission; some makers restrict parts of it. Example macro: trigger Sensor threshold, then add a short Vibrate so you feel it worked. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Sensor threshold: first field is sensor|above|value or sensor|below|value or sensor|range|min|max; optional |componentIndex (sensor: light, proximity, accelerometer, gyroscope, magnetic, pressure, humidity, temperature, step, gravity, rotation, or TYPE number). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Changing system display/sound settings needs the modify-system-settings permission; some makers restrict parts of it.

## Example

Example macro: trigger Sensor threshold, then add a short Vibrate so you feel it worked. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Sensor threshold never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (sensor|above|value or sensor|below|value or sensor|range|min|max; optional |componentIndex (sensor: light, proximity, accelerometer, gyroscope, magnetic, pressure, humidity, temperature, step, gravity, rotation, or TYPE number)) really matches the event. The run log shows each firing and each skipped constraint.
