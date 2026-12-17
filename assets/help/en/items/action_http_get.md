# HTTP GET

- Type: Action (`http_get`)
- Category: apps-web
- Parameter: https://...
- Second parameter: Optional: variable for response body

## What it does

HTTP GET is an action step in apps and web: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: https://.... Second parameter: Optional: variable for response body. Permissions: Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone. Example macro: trigger Time of day at 08:00, then HTTP GET with parameter https://example.com, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure HTTP GET: first field is https://.... Second field is Optional: variable for response body. Enter the value in exactly the format the hint shows.

## Permissions

Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone.

## Example

Example macro: trigger Time of day at 08:00, then HTTP GET with parameter https://example.com, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put HTTP GET after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If HTTP GET fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: https://....
