# Shell command

- Type: Action (`shell`)
- Category: terminal-code
- Parameter: Shell command
- Second parameter: Optional: variable for output

## What it does

Add Shell command to a macro when you want this terminal and code step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Shell command. Second parameter: Optional: variable for output. Permissions: Runs in the embedded terminal environment; install extra packages first with pkg in the Termux tab if your code needs them. Example macro: trigger Time of day at 08:00, then Shell command, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Shell command: first field is Shell command. Second field is Optional: variable for output. Separate several values with commas.

## Permissions

Runs in the embedded terminal environment; install extra packages first with pkg in the Termux tab if your code needs them.

## Example

Example macro: trigger Time of day at 08:00, then Shell command, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Shell command after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Separate several values with commas.

## If it does not work

If Shell command fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Shell command.
