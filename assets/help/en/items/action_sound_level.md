# Sound level

- Type: Action (`sound_level`)
- Category: files-data
- Parameter: Variable for dB level (default sound_level_db; needs microphone permission)
- Second parameter: Optional: capture milliseconds

## What it does

Add Sound level to a macro when you want this files and data step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Variable for dB level (default sound_level_db; needs microphone permission). Second parameter: Optional: capture milliseconds. Permissions: Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes. Example macro: trigger Time of day at 08:00, then Sound level, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Sound level: first field is Variable for dB level (default sound_level_db; needs microphone permission). Second field is Optional: capture milliseconds. Enter the value in exactly the format the hint shows.

## Permissions

Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes.

## Example

Example macro: trigger Time of day at 08:00, then Sound level, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Sound level after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Sound level fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Variable for dB level (default sound_level_db; needs microphone permission).
