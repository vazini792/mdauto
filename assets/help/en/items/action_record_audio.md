# Record audio

- Type: Action (`record_audio`)
- Category: media
- Parameter: Seconds, e.g. 10
- Second parameter: Optional: output file path

## What it does

Record audio is an action step in media: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Seconds, e.g. 10. Second parameter: Optional: output file path. Permissions: Needs microphone permission; Android shows a privacy indicator while recording. Example macro: trigger Time of day at 08:00, then Record audio with parameter 10, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Record audio: first field is Seconds, e.g. 10. Second field is Optional: output file path. Enter the value in exactly the format the hint shows.

## Permissions

Needs microphone permission; Android shows a privacy indicator while recording.

## Example

Example macro: trigger Time of day at 08:00, then Record audio with parameter 10, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Record audio after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Record audio fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Seconds, e.g. 10.
