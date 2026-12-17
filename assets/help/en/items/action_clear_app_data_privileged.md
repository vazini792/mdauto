# Clear app data (privileged)

- Type: Action (`clear_app_data_privileged`)
- Category: device-settings
- Parameter: Package name (needs Shizuku/root/device-owner)
- Second parameter: Not used

## What it does

Clear app data (privileged) is an action step in device settings: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Package name (needs Shizuku/root/device-owner). Permissions: Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked. Example macro: trigger Time of day at 08:00, then Clear app data (privileged) with parameter com.example.app, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Clear app data (privileged): first field is Package name (needs Shizuku/root/device-owner). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked.

## Example

Example macro: trigger Time of day at 08:00, then Clear app data (privileged) with parameter com.example.app, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Clear app data (privileged) after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Clear app data (privileged) fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Package name (needs Shizuku/root/device-owner).
