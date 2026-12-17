# Forward SMS

- Type: Action (`forward_sms`)
- Category: phone-messages
- Parameter: Destination phone number
- Second parameter: Optional: message (empty = last received SMS body)

## What it does

Forward SMS is an action step in phone and messages: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Destination phone number. Second parameter: Optional: message (empty = last received SMS body). Permissions: Needs SMS permission; sending may cost money depending on your plan, so test with your own number first. Example macro: trigger Time of day at 08:00, then Forward SMS with parameter your own number, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Forward SMS: first field is Destination phone number. Second field is Optional: message (empty = last received SMS body). Enter the value in exactly the format the hint shows.

## Permissions

Needs SMS permission; sending may cost money depending on your plan, so test with your own number first.

## Example

Example macro: trigger Time of day at 08:00, then Forward SMS with parameter your own number, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Forward SMS after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Forward SMS fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Destination phone number.
