# Home assistant

- Type: Action (`home_assistant`)
- Category: apps-web
- Parameter: baseUrl|domain.service|token
- Second parameter: Optional: JSON data

## What it does

Add Home assistant to a macro when you want this apps and web step done automatically; steps run strictly top to bottom, so its position matters. Parameter: baseUrl|domain.service|token. Second parameter: Optional: JSON data. Permissions: Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone. Example macro: trigger Time of day at 08:00, then Home assistant, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Home assistant: first field is baseUrl|domain.service|token. Second field is Optional: JSON data. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone.

## Example

Example macro: trigger Time of day at 08:00, then Home assistant, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Home assistant after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Home assistant fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: baseUrl|domain.service|token.
