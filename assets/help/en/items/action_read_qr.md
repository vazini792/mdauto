# Read QR/barcode

- Type: Action (`read_qr`)
- Category: media
- Parameter: Variable for result (default qr_text)
- Second parameter: Optional: image path to decode instead of scanning

## What it does

Read QR/barcode is an action step in media: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Variable for result (default qr_text). Second parameter: Optional: image path to decode instead of scanning. Permissions: Needs camera permission; another app using the camera at the same moment will make it fail. Example macro: trigger Time of day at 08:00, then Read QR/barcode, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Read QR/barcode: first field is Variable for result (default qr_text). Second field is Optional: image path to decode instead of scanning. Enter the value in exactly the format the hint shows.

## Permissions

Needs camera permission; another app using the camera at the same moment will make it fail.

## Example

Example macro: trigger Time of day at 08:00, then Read QR/barcode, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Read QR/barcode after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Read QR/barcode fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Variable for result (default qr_text).
