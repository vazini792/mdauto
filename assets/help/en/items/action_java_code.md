# Run Java code

- Type: Action (`java_code`)
- Category: terminal-code
- Parameter: Java source (class Main) or single-file code; needs JDK in terminal (pkg install openjdk)
- Second parameter: Optional: variable for output

## What it does

Add Run Java code to a macro when you want this terminal and code step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Java source (class Main) or single-file code; needs JDK in terminal (pkg install openjdk). Second parameter: Optional: variable for output. Permissions: Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto. Example macro: trigger Time of day at 08:00, then Run Java code, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Run Java code: first field is Java source (class Main) or single-file code; needs JDK in terminal (pkg install openjdk). Second field is Optional: variable for output. Enter the value in exactly the format the hint shows.

## Permissions

Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto.

## Example

Example macro: trigger Time of day at 08:00, then Run Java code, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Run Java code after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Run Java code fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Java source (class Main) or single-file code; needs JDK in terminal (pkg install openjdk).
