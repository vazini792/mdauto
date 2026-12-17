# MCP response

- Type: Action (`mcp_respond`)
- Category: connectivity
- Parameter: Response text/JSON for the pending MCP request
- Second parameter: Not used

## What it does

Add MCP response to a macro when you want this connectivity step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Response text/JSON for the pending MCP request. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then MCP response, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure MCP response: first field is Response text/JSON for the pending MCP request. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then MCP response, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put MCP response after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If MCP response fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Response text/JSON for the pending MCP request.
