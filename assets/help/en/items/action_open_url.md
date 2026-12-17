# Open URL

- Type: Action (`open_url`)
- Category: apps-web
- Parameter: https://...
- Second parameter: Not used

## What it does

Open URL is an action step in apps and web: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: https://.... Permissions: Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone. Example macro: trigger Time of day at 08:00, then Open URL with parameter https://example.com, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Open URL: first field is https://.... The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone.

## Example

Example macro: trigger Time of day at 08:00, then Open URL with parameter https://example.com, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Open URL after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Open URL fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: https://....
