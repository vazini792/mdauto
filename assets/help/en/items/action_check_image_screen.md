# Check image on screen

- Type: Action (`check_image_screen`)
- Category: screen-ui
- Parameter: Template image path (relative = Download/MDAuto; needs watcher accessibility)
- Second parameter: Optional: thresholdPercent|variable (default 85|image_on_screen)

## What it does

Check image on screen is an action step in screen and UI automation: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Template image path (relative = Download/MDAuto; needs watcher accessibility). Second parameter: Optional: thresholdPercent|variable (default 85|image_on_screen). Permissions: Needs the MDAuto accessibility service (and, for screenshots, the capture consent Android shows); protected/password screens may appear blank. Example macro: trigger Time of day at 08:00, then Check image on screen with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Check image on screen: first field is Template image path (relative = Download/MDAuto; needs watcher accessibility). Second field is Optional: thresholdPercent|variable (default 85|image_on_screen). A relative path is resolved under Download/MDAuto.

## Permissions

Needs the MDAuto accessibility service (and, for screenshots, the capture consent Android shows); protected/password screens may appear blank.

## Example

Example macro: trigger Time of day at 08:00, then Check image on screen with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Check image on screen after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. A relative path is resolved under Download/MDAuto.

## If it does not work

If Check image on screen fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Template image path (relative = Download/MDAuto; needs watcher accessibility).
