# Show dialog (OK/Cancel)

- Type: Action (`dialog`)
- Category: display-sound
- Parameter: Message
- Second parameter: Variable for ok/cancel (default dialog_result)

## What it does

Add Show dialog (OK/Cancel) to a macro when you want this display and sound step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Message. Second parameter: Variable for ok/cancel (default dialog_result). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Show dialog (OK/Cancel) with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Show dialog (OK/Cancel): first field is Message. Second field is Variable for ok/cancel (default dialog_result). Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Show dialog (OK/Cancel) with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Show dialog (OK/Cancel) after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Show dialog (OK/Cancel) fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Message.
