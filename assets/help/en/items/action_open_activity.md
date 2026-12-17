# Open app activity

- Type: Action (`open_activity`)
- Category: apps-web
- Parameter: component package/class, e.g. com.android.settings/.Settings
- Second parameter: Not used

## What it does

Open app activity does this apps and web job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: component package/class, e.g. com.android.settings/.Settings. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Open app activity with parameter com.android.settings/.Settings, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Open app activity: first field is component package/class, e.g. com.android.settings/.Settings. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Open app activity with parameter com.android.settings/.Settings, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Open app activity after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Open app activity fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: component package/class, e.g. com.android.settings/.Settings.
