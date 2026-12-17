# MQTT publish

- Type: Action (`mqtt_publish`)
- Category: apps-web
- Parameter: host:port|topic
- Second parameter: Payload; optional first line user=... pass=... then payload

## What it does

MQTT publish is an action step in apps and web: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: host:port|topic. Second parameter: Payload; optional first line user=... pass=... then payload. Permissions: Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone. Example macro: trigger Time of day at 08:00, then MQTT publish, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure MQTT publish: first field is host:port|topic. Second field is Payload; optional first line user=... pass=... then payload. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone.

## Example

Example macro: trigger Time of day at 08:00, then MQTT publish, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put MQTT publish after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If MQTT publish fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: host:port|topic.
