# Encrypt text

- Type: Action (`encrypt_text`)
- Category: files-data
- Parameter: passphrase|text
- Second parameter: Variable for result (default encrypted)

## What it does

Encrypt text is an action step in files and data: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: passphrase|text. Second parameter: Variable for result (default encrypted). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Encrypt text, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Encrypt text: first field is passphrase|text. Second field is Variable for result (default encrypted). Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Encrypt text, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Encrypt text after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Encrypt text fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: passphrase|text.
