# MQTT message received

- Type: Trigger (`mqtt_message`)
- Category: connectivity
- Parameter: host:port|topic, optional |user|password ({mqtt_payload} set)
- Second parameter: Not used

## What it does

MQTT message received is the starting point for connectivity automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: host:port|topic, optional |user|password ({mqtt_payload} set). Permissions: Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone. Example macro: trigger MQTT message received, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure MQTT message received: first field is host:port|topic, optional |user|password ({mqtt_payload} set). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone.

## Example

Example macro: trigger MQTT message received, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Write the |-separated parts in exactly that order, with no spaces around the |. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If MQTT message received never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (host:port|topic, optional |user|password ({mqtt_payload} set)) really matches the event. The run log shows each firing and each skipped constraint.
