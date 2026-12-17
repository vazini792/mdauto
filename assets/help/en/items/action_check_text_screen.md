# Check text screen

- Type: Action (`check_text_screen`)
- Category: screen-ui
- Parameter: Text to find on screen (needs Accessibility)
- Second parameter: Variable for true/false (default text_on_screen)

## What it does

Check text screen is an action step in screen and UI automation: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Text to find on screen (needs Accessibility). Second parameter: Variable for true/false (default text_on_screen). Permissions: Needs the MDAuto accessibility service (and, for screenshots, the capture consent Android shows); protected/password screens may appear blank. Example macro: trigger Time of day at 08:00, then Check text screen with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Check text screen: first field is Text to find on screen (needs Accessibility). Second field is Variable for true/false (default text_on_screen). Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

Needs the MDAuto accessibility service (and, for screenshots, the capture consent Android shows); protected/password screens may appear blank.

## Example

Example macro: trigger Time of day at 08:00, then Check text screen with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Check text screen after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If Check text screen fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Text to find on screen (needs Accessibility).
