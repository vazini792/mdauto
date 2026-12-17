# App notification settings

- Type: Action (`app_notification_settings`)
- Category: device-settings
- Parameter: Package name; add |on or |off to try changing it (may need Shizuku/root/ADB), empty state opens settings
- Second parameter: Not used

## What it does

Add App notification settings to a macro when you want this device settings step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Package name; add |on or |off to try changing it (may need Shizuku/root/ADB), empty state opens settings. Permissions: Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android. Example macro: trigger Time of day at 08:00, then App notification settings with parameter com.example.app, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure App notification settings: first field is Package name; add |on or |off to try changing it (may need Shizuku/root/ADB), empty state opens settings. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android.

## Example

Example macro: trigger Time of day at 08:00, then App notification settings with parameter com.example.app, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put App notification settings after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If App notification settings fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Package name; add |on or |off to try changing it (may need Shizuku/root/ADB), empty state opens settings.
