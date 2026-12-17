# Clear call log

- Type: Action (`clear_call_log`)
- Category: phone-messages
- Parameter: Optional: number contains; empty = all (needs call-log write access)
- Second parameter: Not used

## What it does

Clear call log is an action step in phone and messages: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Optional: number contains; empty = all (needs call-log write access). Permissions: Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes. Example macro: trigger Time of day at 08:00, then Clear call log, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Clear call log: first field is Optional: number contains; empty = all (needs call-log write access). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes.

## Example

Example macro: trigger Time of day at 08:00, then Clear call log, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Clear call log after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Clear call log fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Optional: number contains; empty = all (needs call-log write access).
