# MCP request received

- Type: Trigger (`mcp_request`)
- Category: connectivity
- Parameter: Optional: port (default 8766); reply with mcp_respond action
- Second parameter: Not used

## What it does

As a trigger, MCP request received watches for this connectivity event and runs the macro actions in order as soon as it occurs. Parameter: Optional: port (default 8766); reply with mcp_respond action. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger MCP request received, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure MCP request received: first field is Optional: port (default 8766); reply with mcp_respond action. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger MCP request received, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If MCP request received never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: port (default 8766); reply with mcp_respond action) really matches the event. The run log shows each firing and each skipped constraint.
