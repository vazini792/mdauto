# Set NFC on/off

- Type: Action (`set_nfc`)
- Category: device-settings
- Parameter: on or off (needs Shizuku/root; else opens settings)
- Second parameter: Not used

## What it does

Set NFC on/off does this device settings job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: on or off (needs Shizuku/root; else opens settings). Permissions: Needs NFC switched on; the tag must be held close to the phone NFC area. Example macro: trigger Time of day at 08:00, then Set NFC on/off, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Set NFC on/off: first field is on or off (needs Shizuku/root; else opens settings). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs NFC switched on; the tag must be held close to the phone NFC area.

## Example

Example macro: trigger Time of day at 08:00, then Set NFC on/off, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Set NFC on/off after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Set NFC on/off fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: on or off (needs Shizuku/root; else opens settings).
