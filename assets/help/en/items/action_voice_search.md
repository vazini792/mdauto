# Voice search

- Type: Action (`voice_search`)
- Category: display-sound
- Parameter: Optional: language tag, e.g. fa-IR
- Second parameter: Not used

## What it does

Add Voice search to a macro when you want this display and sound step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Optional: language tag, e.g. fa-IR. Permissions: Needs microphone permission; Android shows a privacy indicator while recording. Example macro: trigger Time of day at 08:00, then Voice search with parameter fa-IR, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Voice search: first field is Optional: language tag, e.g. fa-IR. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs microphone permission; Android shows a privacy indicator while recording.

## Example

Example macro: trigger Time of day at 08:00, then Voice search with parameter fa-IR, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Voice search after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Voice search fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Optional: language tag, e.g. fa-IR.
