# Send data SMS

- Type: Action (`send_data_sms`)
- Category: phone-messages
- Parameter: number|port, e.g. 09120000000|8901
- Second parameter: Text payload

## What it does

Send data SMS does this phone and messages job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: number|port, e.g. 09120000000|8901. Second parameter: Text payload. Permissions: Needs SMS permission; sending may cost money depending on your plan, so test with your own number first. Example macro: trigger Time of day at 08:00, then Send data SMS with parameter 09120000000|8901, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Send data SMS: first field is number|port, e.g. 09120000000|8901. Second field is Text payload. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Needs SMS permission; sending may cost money depending on your plan, so test with your own number first.

## Example

Example macro: trigger Time of day at 08:00, then Send data SMS with parameter 09120000000|8901, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Send data SMS after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Send data SMS fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: number|port, e.g. 09120000000|8901.
