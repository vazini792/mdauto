# Disable/enable app

- Type: Action (`disable_app`)
- Category: device-settings
- Parameter: Package name|disable or |enable (needs Shizuku/root/device-owner)
- Second parameter: Not used

## What it does

Disable/enable app does this device settings job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Package name|disable or |enable (needs Shizuku/root/device-owner). Permissions: Needs Bluetooth permission; scanning for nearby devices also needs location on many Android versions. Example macro: trigger Time of day at 08:00, then Disable/enable app with parameter com.example.app, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Disable/enable app: first field is Package name|disable or |enable (needs Shizuku/root/device-owner). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Needs Bluetooth permission; scanning for nearby devices also needs location on many Android versions.

## Example

Example macro: trigger Time of day at 08:00, then Disable/enable app with parameter com.example.app, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Disable/enable app after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Disable/enable app fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Package name|disable or |enable (needs Shizuku/root/device-owner).
