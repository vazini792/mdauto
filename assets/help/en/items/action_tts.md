# Speak text

- Type: Action (`tts`)
- Category: display-sound
- Parameter: Text. {var} {date} {time} {battery} work
- Second parameter: Not used

## What it does

Speak text is an action step in display and sound: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Text. {var} {date} {time} {battery} work. Permissions: Battery state is readable without special permission; exempt MDAuto from battery optimisation so background triggers are not delayed. Example macro: trigger Time of day at 08:00, then Speak text with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Speak text: first field is Text. {var} {date} {time} {battery} work. The second field is not used for this item, so leave it empty. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

Battery state is readable without special permission; exempt MDAuto from battery optimisation so background triggers are not delayed.

## Example

Example macro: trigger Time of day at 08:00, then Speak text with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Speak text after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If Speak text fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Text. {var} {date} {time} {battery} work.
