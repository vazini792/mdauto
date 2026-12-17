# Toggle accessibility service

- Type: Action (`accessibility_service_toggle`)
- Category: device-settings
- Parameter: Component|on or |off (needs ADB/Shizuku/root grant)
- Second parameter: Not used

## What it does

Add Toggle accessibility service to a macro when you want this device settings step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Component|on or |off (needs ADB/Shizuku/root grant). Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Time of day at 08:00, then Toggle accessibility service, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Toggle accessibility service: first field is Component|on or |off (needs ADB/Shizuku/root grant). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Time of day at 08:00, then Toggle accessibility service, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Toggle accessibility service after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Toggle accessibility service fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Component|on or |off (needs ADB/Shizuku/root grant).
