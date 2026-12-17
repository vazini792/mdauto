# Change app icon

- Type: Action (`set_app_icon`)
- Category: display-sound
- Parameter: default, bolt, dark, light, star, heart, terminal, or list
- Second parameter: Optional: variable for current/list result

## What it does

Change app icon does this display and sound job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: default, bolt, dark, light, star, heart, terminal, or list. Second parameter: Optional: variable for current/list result. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Change app icon, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Change app icon: first field is default, bolt, dark, light, star, heart, terminal, or list. Second field is Optional: variable for current/list result. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Change app icon, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Change app icon after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Change app icon fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: default, bolt, dark, light, star, heart, terminal, or list.
