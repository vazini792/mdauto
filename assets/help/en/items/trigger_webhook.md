# Webhook / HTTP request received

- Type: Trigger (`webhook`)
- Category: connectivity
- Parameter: port|path|token, e.g. 8765|/hook|secret (token optional but recommended; fields become {webhook_name} variables)
- Second parameter: Not used

## What it does

Webhook / HTTP request received is the starting point for connectivity automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: port|path|token, e.g. 8765|/hook|secret (token optional but recommended; fields become {webhook_name} variables). Permissions: Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone. Example macro: trigger Webhook / HTTP request received with parameter 8765|/hook|secret (token optional but recommended, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Webhook / HTTP request received: first field is port|path|token, e.g. 8765|/hook|secret (token optional but recommended; fields become {webhook_name} variables). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |. Variables and magic text such as {battery} and {time} are substituted when it runs. A relative path is resolved under Download/MDAuto.

## Permissions

Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone.

## Example

Example macro: trigger Webhook / HTTP request received with parameter 8765|/hook|secret (token optional but recommended, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Write the |-separated parts in exactly that order, with no spaces around the |. Variables and magic text such as {battery} and {time} are substituted when it runs. A relative path is resolved under Download/MDAuto.

## If it does not work

If Webhook / HTTP request received never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (port|path|token, e.g. 8765|/hook|secret (token optional but recommended; fields become {webhook_name} variables)) really matches the event. The run log shows each firing and each skipped constraint.
