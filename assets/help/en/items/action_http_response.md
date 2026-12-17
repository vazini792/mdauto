# HTTP server / webhook response

- Type: Action (`http_response`)
- Category: connectivity
- Parameter: Response text/JSON for the pending webhook/HTTP request
- Second parameter: Optional: HTTP status code, e.g. 200

## What it does

HTTP server / webhook response is an action step in connectivity: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Response text/JSON for the pending webhook/HTTP request. Second parameter: Optional: HTTP status code, e.g. 200. Permissions: Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone. Example macro: trigger Time of day at 08:00, then HTTP server / webhook response, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure HTTP server / webhook response: first field is Response text/JSON for the pending webhook/HTTP request. Second field is Optional: HTTP status code, e.g. 200. Enter the value in exactly the format the hint shows.

## Permissions

Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone.

## Example

Example macro: trigger Time of day at 08:00, then HTTP server / webhook response, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put HTTP server / webhook response after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If HTTP server / webhook response fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Response text/JSON for the pending webhook/HTTP request.
