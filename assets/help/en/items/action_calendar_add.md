# Add calendar event

- Type: Action (`calendar_add`)
- Category: variables-logic
- Parameter: Event title
- Second parameter: yyyy-MM-dd HH:mm|durationMinutes (direct insert if permission granted, else editor opens)

## What it does

Add Add calendar event to a macro when you want this variables and logic step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Event title. Second parameter: yyyy-MM-dd HH:mm|durationMinutes (direct insert if permission granted, else editor opens). Permissions: Needs calendar permission to read or add events. Example macro: trigger Time of day at 08:00, then Add calendar event, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Add calendar event: first field is Event title. Second field is yyyy-MM-dd HH:mm|durationMinutes (direct insert if permission granted, else editor opens). Enter the value in exactly the format the hint shows.

## Permissions

Needs calendar permission to read or add events.

## Example

Example macro: trigger Time of day at 08:00, then Add calendar event, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Add calendar event after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Add calendar event fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Event title.
