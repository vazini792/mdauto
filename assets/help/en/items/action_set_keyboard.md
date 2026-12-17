# Set keyboard/IME

- Type: Action (`set_keyboard`)
- Category: device-settings
- Parameter: IME id, or picker (silent switch needs ADB/Shizuku/root)
- Second parameter: Not used

## What it does

Add Set keyboard/IME to a macro when you want this device settings step done automatically; steps run strictly top to bottom, so its position matters. Parameter: IME id, or picker (silent switch needs ADB/Shizuku/root). Permissions: Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked. Example macro: trigger Time of day at 08:00, then Set keyboard/IME, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Set keyboard/IME: first field is IME id, or picker (silent switch needs ADB/Shizuku/root). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked.

## Example

Example macro: trigger Time of day at 08:00, then Set keyboard/IME, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Set keyboard/IME after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Set keyboard/IME fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: IME id, or picker (silent switch needs ADB/Shizuku/root).
