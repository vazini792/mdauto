# Reboot device

- Type: Action (`reboot_device`)
- Category: device-settings
- Parameter: Optional: recovery or bootloader (needs root/device-owner)
- Second parameter: Not used

## What it does

Add Reboot device to a macro when you want this device settings step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Optional: recovery or bootloader (needs root/device-owner). Permissions: Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked. Example macro: trigger Time of day at 08:00, then Reboot device, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Reboot device: first field is Optional: recovery or bootloader (needs root/device-owner). The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked.

## Example

Example macro: trigger Time of day at 08:00, then Reboot device, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Reboot device after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Reboot device fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Optional: recovery or bootloader (needs root/device-owner).
