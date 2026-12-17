# Open call log

- Type: Action (`open_call_log`)
- Category: phone-messages
- Parameter: No parameter needed
- Second parameter: Not used

## What it does

Add Open call log to a macro when you want this phone and messages step done automatically; steps run strictly top to bottom, so its position matters. Parameter: No parameter needed. Permissions: Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes. Example macro: trigger Time of day at 08:00, then Open call log with no parameter, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Open call log: first field is No parameter needed. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes.

## Example

Example macro: trigger Time of day at 08:00, then Open call log with no parameter, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Open call log after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Open call log fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: No parameter needed.
