# HTTP request (POST/PUT/...)

- Type: Action (`http_request`)
- Category: apps-web
- Parameter: https://...
- Second parameter: Line1: METHOD  Line2: var=name (optional)  then Header: value lines, blank line, body

## What it does

Add HTTP request (POST/PUT/...) to a macro when you want this apps and web step done automatically; steps run strictly top to bottom, so its position matters. Parameter: https://.... Second parameter: Line1: METHOD  Line2: var=name (optional)  then Header: value lines, blank line, body. Permissions: Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone. Example macro: trigger Time of day at 08:00, then HTTP request (POST/PUT/...) with parameter https://example.com, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure HTTP request (POST/PUT/...): first field is https://.... Second field is Line1: METHOD  Line2: var=name (optional)  then Header: value lines, blank line, body. Enter the value in exactly the format the hint shows.

## Permissions

Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone.

## Example

Example macro: trigger Time of day at 08:00, then HTTP request (POST/PUT/...) with parameter https://example.com, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put HTTP request (POST/PUT/...) after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If HTTP request (POST/PUT/...) fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: https://....
