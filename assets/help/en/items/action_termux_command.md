# Termux command

- Type: Action (`termux_command`)
- Category: terminal-code
- Parameter: Command for embedded Termux bootstrap
- Second parameter: Optional: external to send to installed Termux; or variable name for output

## What it does

Add Termux command to a macro when you want this terminal and code step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Command for embedded Termux bootstrap. Second parameter: Optional: external to send to installed Termux; or variable name for output. Permissions: Runs in the embedded terminal environment; install extra packages first with pkg in the Termux tab if your code needs them. Example macro: trigger Time of day at 08:00, then Termux command, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Termux command: first field is Command for embedded Termux bootstrap. Second field is Optional: external to send to installed Termux; or variable name for output. Enter the value in exactly the format the hint shows.

## Permissions

Runs in the embedded terminal environment; install extra packages first with pkg in the Termux tab if your code needs them.

## Example

Example macro: trigger Time of day at 08:00, then Termux command, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Termux command after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Termux command fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Command for embedded Termux bootstrap.
