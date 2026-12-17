# Answer incoming call

- Type: Action (`answer_call`)
- Category: phone-messages
- Parameter: No parameter needed (needs Answer phone calls permission)
- Second parameter: Not used

## What it does

Answer incoming call does this phone and messages job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: No parameter needed (needs Answer phone calls permission). Permissions: Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes. Example macro: trigger Time of day at 08:00, then Answer incoming call with no parameter, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Answer incoming call: first field is No parameter needed (needs Answer phone calls permission). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes.

## Example

Example macro: trigger Time of day at 08:00, then Answer incoming call with no parameter, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Answer incoming call after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Answer incoming call fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: No parameter needed (needs Answer phone calls permission).
