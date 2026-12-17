# MQTT topic value is

- Type: Constraint (`mqtt_topic_value_is`)
- Category: connectivity
- Parameter: host:port|topic|expected, optional |user|password (retained message)
- Second parameter: Not used

## What it does

MQTT topic value is is a constraint in connectivity: the macro only runs if this condition is true at the moment the trigger fires. Several constraints must all pass. Parameter: host:port|topic|expected, optional |user|password (retained message). Permissions: Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone. Example macro: trigger Time of day at 22:00, constraint MQTT topic value is, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure MQTT topic value is: first field is host:port|topic|expected, optional |user|password (retained message). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone.

## Example

Example macro: trigger Time of day at 22:00, constraint MQTT topic value is, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If the macro seems to do nothing, MQTT topic value is may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (host:port|topic|expected, optional |user|password (retained message)).
