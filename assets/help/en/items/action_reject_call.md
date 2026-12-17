# Reject / end call

- Type: Action (`reject_call`)
- Category: phone-messages
- Parameter: No parameter needed (may need privileged access on some devices)
- Second parameter: Not used

## What it does

Reject / end call is an action step in phone and messages: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: No parameter needed (may need privileged access on some devices). Permissions: Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes. Example macro: trigger Time of day at 08:00, then Reject / end call with no parameter, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Reject / end call: first field is No parameter needed (may need privileged access on some devices). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes.

## Example

Example macro: trigger Time of day at 08:00, then Reject / end call with no parameter, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Reject / end call after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Reject / end call fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: No parameter needed (may need privileged access on some devices).
