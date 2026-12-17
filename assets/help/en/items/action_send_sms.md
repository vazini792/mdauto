# Send SMS

- Type: Action (`send_sms`)
- Category: phone-messages
- Parameter: Phone number
- Second parameter: Message text

## What it does

Add Send SMS to a macro when you want this phone and messages step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Phone number. Second parameter: Message text. Permissions: Needs SMS permission; sending may cost money depending on your plan, so test with your own number first. Example macro: trigger Time of day at 08:00, then Send SMS with parameter your own number, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Send SMS: first field is Phone number. Second field is Message text. Enter the value in exactly the format the hint shows.

## Permissions

Needs SMS permission; sending may cost money depending on your plan, so test with your own number first.

## Example

Example macro: trigger Time of day at 08:00, then Send SMS with parameter your own number, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Send SMS after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Send SMS fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Phone number.
