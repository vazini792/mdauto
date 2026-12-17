# Speak text (tracked)

- Type: Action (`speak_tracked`)
- Category: display-sound
- Parameter: Text to speak (speaking constraint tracks this action)
- Second parameter: Not used

## What it does

Add Speak text (tracked) to a macro when you want this display and sound step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Text to speak (speaking constraint tracks this action). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Speak text (tracked) with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Speak text (tracked): first field is Text to speak (speaking constraint tracks this action). The second field is not used for this item, so leave it empty. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Speak text (tracked) with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Speak text (tracked) after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If Speak text (tracked) fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Text to speak (speaking constraint tracks this action).
