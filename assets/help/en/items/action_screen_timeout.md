# Screen timeout

- Type: Action (`screen_timeout`)
- Category: device-settings
- Parameter: Seconds until screen off, e.g. 120
- Second parameter: Not used

## What it does

Screen timeout does this device settings job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Seconds until screen off, e.g. 120. Permissions: Changing system display/sound settings needs the modify-system-settings permission; some makers restrict parts of it. Example macro: trigger Time of day at 08:00, then Screen timeout with parameter 120, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Screen timeout: first field is Seconds until screen off, e.g. 120. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Changing system display/sound settings needs the modify-system-settings permission; some makers restrict parts of it.

## Example

Example macro: trigger Time of day at 08:00, then Screen timeout with parameter 120, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Screen timeout after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Screen timeout fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Seconds until screen off, e.g. 120.
