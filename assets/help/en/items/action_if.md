# If (start block)

- Type: Action (`if`)
- Category: variables-logic
- Parameter: name|op|value (op: == != contains > < >= <=), or a condition like battery_gte:50, wifi_connected, screen_on
- Second parameter: Actions until Else/End If run only when true

## What it does

Add If (start block) to a macro when you want this variables and logic step done automatically; steps run strictly top to bottom, so its position matters. Parameter: name|op|value (op: == != contains > < >= <=), or a condition like battery_gte:50, wifi_connected, screen_on. Second parameter: Actions until Else/End If run only when true. Permissions: Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why. Example macro: trigger Time of day at 08:00, then If (start block), then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure If (start block): first field is name|op|value (op: == != contains > < >= <=), or a condition like battery_gte:50, wifi_connected, screen_on. Second field is Actions until Else/End If run only when true. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## Permissions

Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why.

## Example

Example macro: trigger Time of day at 08:00, then If (start block), then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put If (start block) after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## If it does not work

If If (start block) fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: name|op|value (op: == != contains > < >= <=), or a condition like battery_gte:50, wifi_connected, screen_on.
