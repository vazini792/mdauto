# Block touches

- Type: Action (`block_touches`)
- Category: screen-ui
- Parameter: on or off (auto-off after timeout for safety; needs overlay)
- Second parameter: Optional: seconds before auto-off (default 30, max 300)

## What it does

Block touches does this screen and UI automation job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: on or off (auto-off after timeout for safety; needs overlay). Second parameter: Optional: seconds before auto-off (default 30, max 300). Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Time of day at 08:00, then Block touches, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Block touches: first field is on or off (auto-off after timeout for safety; needs overlay). Second field is Optional: seconds before auto-off (default 30, max 300). Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Time of day at 08:00, then Block touches, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Block touches after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Block touches fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: on or off (auto-off after timeout for safety; needs overlay).
