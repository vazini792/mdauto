# Voice input

- Type: Action (`voice_input`)
- Category: display-sound
- Parameter: Variable for recognized text (default voice_text)
- Second parameter: Optional: language tag, e.g. fa-IR

## What it does

Add Voice input to a macro when you want this display and sound step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Variable for recognized text (default voice_text). Second parameter: Optional: language tag, e.g. fa-IR. Permissions: Needs microphone permission; Android shows a privacy indicator while recording. Example macro: trigger Time of day at 08:00, then Voice input, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Voice input: first field is Variable for recognized text (default voice_text). Second field is Optional: language tag, e.g. fa-IR. Enter the value in exactly the format the hint shows.

## Permissions

Needs microphone permission; Android shows a privacy indicator while recording.

## Example

Example macro: trigger Time of day at 08:00, then Voice input, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Voice input after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Voice input fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Variable for recognized text (default voice_text).
