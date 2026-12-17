# Floating text

- Type: Action (`floating_text`)
- Category: display-sound
- Parameter: Text to show (needs overlay permission)
- Second parameter: Optional: macro name/id to run on tap

## What it does

Floating text is an action step in display and sound: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Text to show (needs overlay permission). Second parameter: Optional: macro name/id to run on tap. Permissions: Needs the draw-over-other-apps (overlay) permission. Example macro: trigger Time of day at 08:00, then Floating text with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Floating text: first field is Text to show (needs overlay permission). Second field is Optional: macro name/id to run on tap. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

Needs the draw-over-other-apps (overlay) permission.

## Example

Example macro: trigger Time of day at 08:00, then Floating text with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Floating text after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If Floating text fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Text to show (needs overlay permission).
