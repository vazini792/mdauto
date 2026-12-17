# Set language/locale

- Type: Action (`set_language`)
- Category: device-settings
- Parameter: Language tag, e.g. fa-IR (per-app; system needs privileged access)
- Second parameter: Optional: system for system locale attempt

## What it does

Set language/locale does this device settings job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Language tag, e.g. fa-IR (per-app; system needs privileged access). Second parameter: Optional: system for system locale attempt. Permissions: Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked. Example macro: trigger Time of day at 08:00, then Set language/locale with parameter fa-IR (per-app, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Set language/locale: first field is Language tag, e.g. fa-IR (per-app; system needs privileged access). Second field is Optional: system for system locale attempt. Enter the value in exactly the format the hint shows.

## Permissions

Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked.

## Example

Example macro: trigger Time of day at 08:00, then Set language/locale with parameter fa-IR (per-app, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Set language/locale after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Set language/locale fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Language tag, e.g. fa-IR (per-app; system needs privileged access).
