# Animation overlay

- Type: Action (`animation_overlay`)
- Category: screen-ui
- Parameter: Text to animate (needs overlay permission)
- Second parameter: Optional: seconds|style (bounce, fade, pulse)

## What it does

Animation overlay does this screen and UI automation job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Text to animate (needs overlay permission). Second parameter: Optional: seconds|style (bounce, fade, pulse). Permissions: Needs the draw-over-other-apps (overlay) permission. Example macro: trigger Time of day at 08:00, then Animation overlay with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Animation overlay: first field is Text to animate (needs overlay permission). Second field is Optional: seconds|style (bounce, fade, pulse). Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

Needs the draw-over-other-apps (overlay) permission.

## Example

Example macro: trigger Time of day at 08:00, then Animation overlay with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Animation overlay after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If Animation overlay fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Text to animate (needs overlay permission).
