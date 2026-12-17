# Shizuku shell

- Type: Action (`shizuku_shell`)
- Category: terminal-code
- Parameter: Command to run via Shizuku rish
- Second parameter: Optional: variable for output

## What it does

Add Shizuku shell to a macro when you want this terminal and code step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Command to run via Shizuku rish. Second parameter: Optional: variable for output. Permissions: Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked. Example macro: trigger Time of day at 08:00, then Shizuku shell, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Shizuku shell: first field is Command to run via Shizuku rish. Second field is Optional: variable for output. Enter the value in exactly the format the hint shows.

## Permissions

Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked.

## Example

Example macro: trigger Time of day at 08:00, then Shizuku shell, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Shizuku shell after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Shizuku shell fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Command to run via Shizuku rish.
