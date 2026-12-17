# Home Assistant state changed

- Type: Trigger (`home_assistant_state_changed`)
- Category: connectivity
- Parameter: baseUrl|entity_id|token, optional |state
- Second parameter: Not used

## What it does

As a trigger, Home Assistant state changed watches for this connectivity event and runs the macro actions in order as soon as it occurs. Parameter: baseUrl|entity_id|token, optional |state. Permissions: Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone. Example macro: trigger Home Assistant state changed, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Home Assistant state changed: first field is baseUrl|entity_id|token, optional |state. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone.

## Example

Example macro: trigger Home Assistant state changed, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Home Assistant state changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (baseUrl|entity_id|token, optional |state) really matches the event. The run log shows each firing and each skipped constraint.
