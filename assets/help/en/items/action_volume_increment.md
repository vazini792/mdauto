# Volume up/down

- Type: Action (`volume_increment`)
- Category: display-sound
- Parameter: up or down; optional stream|up, e.g. notification|up
- Second parameter: Optional: steps (default 1); add |show for popup

## What it does

Volume up/down does this display and sound job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: up or down; optional stream|up, e.g. notification|up. Second parameter: Optional: steps (default 1); add |show for popup. Permissions: Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android. Example macro: trigger Time of day at 08:00, then Volume up/down with parameter notification|up, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Volume up/down: first field is up or down; optional stream|up, e.g. notification|up. Second field is Optional: steps (default 1); add |show for popup. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android.

## Example

Example macro: trigger Time of day at 08:00, then Volume up/down with parameter notification|up, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Volume up/down after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Volume up/down fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: up or down; optional stream|up, e.g. notification|up.
