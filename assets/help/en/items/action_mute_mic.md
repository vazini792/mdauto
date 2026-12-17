# Mute mic

- Type: Action (`mute_mic`)
- Category: display-sound
- Parameter: on = mute, off = unmute, empty = toggle
- Second parameter: Not used

## What it does

Mute mic does this display and sound job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: on = mute, off = unmute, empty = toggle. Permissions: Needs microphone permission; Android shows a privacy indicator while recording. Example macro: trigger Time of day at 08:00, then Mute mic, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Mute mic: first field is on = mute, off = unmute, empty = toggle. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs microphone permission; Android shows a privacy indicator while recording.

## Example

Example macro: trigger Time of day at 08:00, then Mute mic, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Mute mic after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Mute mic fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: on = mute, off = unmute, empty = toggle.
