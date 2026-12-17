# Get calendar

- Type: Action (`get_calendar`)
- Category: files-data
- Parameter: Optional: days ahead, e.g. 7
- Second parameter: Variable for events (default calendar_events)

## What it does

Add Get calendar to a macro when you want this files and data step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Optional: days ahead, e.g. 7. Second parameter: Variable for events (default calendar_events). Permissions: Needs calendar permission to read or add events. Example macro: trigger Time of day at 08:00, then Get calendar with parameter 7, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Get calendar: first field is Optional: days ahead, e.g. 7. Second field is Variable for events (default calendar_events). Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs calendar permission to read or add events.

## Example

Example macro: trigger Time of day at 08:00, then Get calendar with parameter 7, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Get calendar after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Get calendar fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Optional: days ahead, e.g. 7.
