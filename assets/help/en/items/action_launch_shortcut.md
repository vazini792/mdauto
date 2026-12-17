# Launch shortcut

- Type: Action (`launch_shortcut`)
- Category: apps-web
- Parameter: Shortcut id of MDAuto, or package|shortcut id (other apps restricted)
- Second parameter: Not used

## What it does

Launch shortcut does this apps and web job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Shortcut id of MDAuto, or package|shortcut id (other apps restricted). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Launch shortcut, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Launch shortcut: first field is Shortcut id of MDAuto, or package|shortcut id (other apps restricted). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Launch shortcut, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Launch shortcut after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Launch shortcut fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Shortcut id of MDAuto, or package|shortcut id (other apps restricted).
