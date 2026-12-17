# Send Wear OS bridge message

- Type: Action (`wear_bridge_send`)
- Category: connectivity
- Parameter: path|data, e.g. /mdauto/notify|Hello watch; or token:secret to set the incoming-token check
- Second parameter: Optional: companion package (explicit broadcast)

## What it does

Send Wear OS bridge message does this connectivity job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: path|data, e.g. /mdauto/notify|Hello watch; or token:secret to set the incoming-token check. Second parameter: Optional: companion package (explicit broadcast). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Send Wear OS bridge message with parameter /mdauto/notify|Hello watch, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Send Wear OS bridge message: first field is path|data, e.g. /mdauto/notify|Hello watch; or token:secret to set the incoming-token check. Second field is Optional: companion package (explicit broadcast). Write the |-separated parts in exactly that order, with no spaces around the |. A relative path is resolved under Download/MDAuto.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Send Wear OS bridge message with parameter /mdauto/notify|Hello watch, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Send Wear OS bridge message after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |. A relative path is resolved under Download/MDAuto.

## If it does not work

If Send Wear OS bridge message fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: path|data, e.g. /mdauto/notify|Hello watch; or token:secret to set the incoming-token check.
