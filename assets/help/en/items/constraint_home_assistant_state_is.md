# Home Assistant state is

- Type: Constraint (`home_assistant_state_is`)
- Category: connectivity
- Parameter: baseUrl|entity_id|token|expectedState
- Second parameter: Not used

## What it does

Use the Home Assistant state is constraint to narrow a macro down: the trigger may fire often, but the actions run only while this connectivity condition holds. Parameter: baseUrl|entity_id|token|expectedState. Permissions: Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone. Example macro: trigger Time of day at 22:00, constraint Home Assistant state is, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Home Assistant state is: first field is baseUrl|entity_id|token|expectedState. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone.

## Example

Example macro: trigger Time of day at 22:00, constraint Home Assistant state is, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If the macro seems to do nothing, Home Assistant state is may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (baseUrl|entity_id|token|expectedState).
