# Generate QR code

- Type: Action (`qr_generate`)
- Category: files-data
- Parameter: Text/URL to encode (needs Python + qrcode package in Termux tab)
- Second parameter: Optional: variable for saved PNG path

## What it does

Add Generate QR code to a macro when you want this files and data step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Text/URL to encode (needs Python + qrcode package in Termux tab). Second parameter: Optional: variable for saved PNG path. Permissions: Needs camera permission; another app using the camera at the same moment will make it fail. Example macro: trigger Time of day at 08:00, then Generate QR code with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Generate QR code: first field is Text/URL to encode (needs Python + qrcode package in Termux tab). Second field is Optional: variable for saved PNG path. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

Needs camera permission; another app using the camera at the same moment will make it fail.

## Example

Example macro: trigger Time of day at 08:00, then Generate QR code with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Generate QR code after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If Generate QR code fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Text/URL to encode (needs Python + qrcode package in Termux tab).
