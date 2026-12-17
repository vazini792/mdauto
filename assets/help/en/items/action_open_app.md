# Open app

- Type: Action (`open_app`)
- Category: apps-web
- Parameter: Package name, e.g. com.termux
- Second parameter: Not used

## What it does

Open app is an action step in apps and web: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Package name, e.g. com.termux. Permissions: Runs in the embedded terminal environment; install extra packages first with pkg in the Termux tab if your code needs them. Example macro: trigger Time of day at 08:00, then Open app with parameter com.termux, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Open app: first field is Package name, e.g. com.termux. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Runs in the embedded terminal environment; install extra packages first with pkg in the Termux tab if your code needs them.

## Example

Example macro: trigger Time of day at 08:00, then Open app with parameter com.termux, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Open app after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Open app fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Package name, e.g. com.termux.
