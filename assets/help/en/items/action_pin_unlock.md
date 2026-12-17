# PIN unlock (accessibility)

- Type: Action (`pin_unlock`)
- Category: device-settings
- Parameter: PIN digits (only while lock screen shows; needs watcher accessibility)
- Second parameter: Not used

## What it does

Add PIN unlock (accessibility) to a macro when you want this device settings step done automatically; steps run strictly top to bottom, so its position matters. Parameter: PIN digits (only while lock screen shows; needs watcher accessibility). Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Time of day at 08:00, then PIN unlock (accessibility), then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure PIN unlock (accessibility): first field is PIN digits (only while lock screen shows; needs watcher accessibility). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Time of day at 08:00, then PIN unlock (accessibility), then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put PIN unlock (accessibility) after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If PIN unlock (accessibility) fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: PIN digits (only while lock screen shows; needs watcher accessibility).
