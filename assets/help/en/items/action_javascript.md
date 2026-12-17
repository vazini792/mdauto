# Javascript

- Type: Action (`javascript`)
- Category: terminal-code
- Parameter: JavaScript code; final expression/return value is the result. setVariable(name,value) is available
- Second parameter: Optional: variable for result

## What it does

Javascript is an action step in terminal and code: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: JavaScript code; final expression/return value is the result. setVariable(name,value) is available. Second parameter: Optional: variable for result. Permissions: Runs in the embedded terminal environment; install extra packages first with pkg in the Termux tab if your code needs them. Example macro: trigger Time of day at 08:00, then Javascript, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Javascript: first field is JavaScript code; final expression/return value is the result. setVariable(name,value) is available. Second field is Optional: variable for result. Enter the value in exactly the format the hint shows.

## Permissions

Runs in the embedded terminal environment; install extra packages first with pkg in the Termux tab if your code needs them.

## Example

Example macro: trigger Time of day at 08:00, then Javascript, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Javascript after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Javascript fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: JavaScript code; final expression/return value is the result. setVariable(name,value) is available.
