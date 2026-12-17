# Python script

- Type: Action (`python`)
- Category: terminal-code
- Parameter: Python code
- Second parameter: Optional: variable for output

## What it does

Python script does this terminal and code job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Python code. Second parameter: Optional: variable for output. Permissions: Runs in the embedded terminal environment; install extra packages first with pkg in the Termux tab if your code needs them. Example macro: trigger Time of day at 08:00, then Python script, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Python script: first field is Python code. Second field is Optional: variable for output. Enter the value in exactly the format the hint shows.

## Permissions

Runs in the embedded terminal environment; install extra packages first with pkg in the Termux tab if your code needs them.

## Example

Example macro: trigger Time of day at 08:00, then Python script, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Python script after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Python script fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Python code.
