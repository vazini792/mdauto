# Set hotspot on/off

- Type: Action (`set_hotspot`)
- Category: device-settings
- Parameter: on, off, or local (local-only hotspot is public API)
- Second parameter: Optional: SSID|password for local hotspot

## What it does

Set hotspot on/off does this device settings job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: on, off, or local (local-only hotspot is public API). Second parameter: Optional: SSID|password for local hotspot. Permissions: Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why. Example macro: trigger Time of day at 08:00, then Set hotspot on/off with parameter on, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Set hotspot on/off: first field is on, off, or local (local-only hotspot is public API). Second field is Optional: SSID|password for local hotspot. Enter the value in exactly the format the hint shows.

## Permissions

Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why.

## Example

Example macro: trigger Time of day at 08:00, then Set hotspot on/off with parameter on, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Set hotspot on/off after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Set hotspot on/off fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: on, off, or local (local-only hotspot is public API).
