# Set volume stream

- Type: Action (`volume_stream`)
- Category: display-sound
- Parameter: stream|percent, stream: media, ring, alarm, notification, call, system; add |show
- Second parameter: Not used

## What it does

Add Set volume stream to a macro when you want this display and sound step done automatically; steps run strictly top to bottom, so its position matters. Parameter: stream|percent, stream: media, ring, alarm, notification, call, system; add |show. Permissions: Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes. Example macro: trigger Time of day at 08:00, then Set volume stream, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Set volume stream: first field is stream|percent, stream: media, ring, alarm, notification, call, system; add |show. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes.

## Example

Example macro: trigger Time of day at 08:00, then Set volume stream, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Set volume stream after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Set volume stream fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: stream|percent, stream: media, ring, alarm, notification, call, system; add |show.
