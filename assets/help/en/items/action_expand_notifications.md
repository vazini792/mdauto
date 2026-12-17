# Expand notifications

- Type: Action (`expand_notifications`)
- Category: device-settings
- Parameter: No parameter needed (needs Accessibility)
- Second parameter: Not used

## What it does

Expand notifications is an action step in device settings: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: No parameter needed (needs Accessibility). Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Time of day at 08:00, then Expand notifications with no parameter, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Expand notifications: first field is No parameter needed (needs Accessibility). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Time of day at 08:00, then Expand notifications with no parameter, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Expand notifications after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Expand notifications fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: No parameter needed (needs Accessibility).
