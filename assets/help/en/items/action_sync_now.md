# Sync now

- Type: Action (`sync_now`)
- Category: device-settings
- Parameter: Optional: sync authority, e.g. com.android.calendar
- Second parameter: Not used

## What it does

Add Sync now to a macro when you want this device settings step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Optional: sync authority, e.g. com.android.calendar. Permissions: Needs calendar permission to read or add events. Example macro: trigger Time of day at 08:00, then Sync now with parameter com.android.calendar, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Sync now: first field is Optional: sync authority, e.g. com.android.calendar. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs calendar permission to read or add events.

## Example

Example macro: trigger Time of day at 08:00, then Sync now with parameter com.android.calendar, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Sync now after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Sync now fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Optional: sync authority, e.g. com.android.calendar.
