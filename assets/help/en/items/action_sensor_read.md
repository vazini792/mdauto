# Sensor read

- Type: Action (`sensor_read`)
- Category: files-data
- Parameter: sensor or sensor|variable (light, proximity, accelerometer, gyroscope, magnetic, pressure, humidity, temperature, step, gravity, rotation, or TYPE number)
- Second parameter: Not used

## What it does

Add Sensor read to a macro when you want this files and data step done automatically; steps run strictly top to bottom, so its position matters. Parameter: sensor or sensor|variable (light, proximity, accelerometer, gyroscope, magnetic, pressure, humidity, temperature, step, gravity, rotation, or TYPE number). Permissions: Changing system display/sound settings needs the modify-system-settings permission; some makers restrict parts of it. Example macro: trigger Time of day at 08:00, then Sensor read, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Sensor read: first field is sensor or sensor|variable (light, proximity, accelerometer, gyroscope, magnetic, pressure, humidity, temperature, step, gravity, rotation, or TYPE number). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Changing system display/sound settings needs the modify-system-settings permission; some makers restrict parts of it.

## Example

Example macro: trigger Time of day at 08:00, then Sensor read, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Sensor read after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Sensor read fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: sensor or sensor|variable (light, proximity, accelerometer, gyroscope, magnetic, pressure, humidity, temperature, step, gravity, rotation, or TYPE number).
