# Compose email

- Type: Action (`email`)
- Category: apps-web
- Parameter: Recipient address
- Second parameter: subject|body

## What it does

Add Compose email to a macro when you want this apps and web step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Recipient address. Second parameter: subject|body. Permissions: Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone. Example macro: trigger Time of day at 08:00, then Compose email, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Compose email: first field is Recipient address. Second field is subject|body. Enter the value in exactly the format the hint shows.

## Permissions

Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone.

## Example

Example macro: trigger Time of day at 08:00, then Compose email, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Compose email after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Compose email fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Recipient address.
