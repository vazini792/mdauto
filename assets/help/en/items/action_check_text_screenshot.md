# Check text in screenshot

- Type: Action (`check_text_screenshot`)
- Category: screen-ui
- Parameter: Text contains, or re:regex (needs watcher accessibility + tesseract)
- Second parameter: Optional: variable for true/false (default text_in_screenshot)

## What it does

Check text in screenshot does this screen and UI automation job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Text contains, or re:regex (needs watcher accessibility + tesseract). Second parameter: Optional: variable for true/false (default text_in_screenshot). Permissions: Needs the MDAuto accessibility service (and, for screenshots, the capture consent Android shows); protected/password screens may appear blank. Example macro: trigger Time of day at 08:00, then Check text in screenshot with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Check text in screenshot: first field is Text contains, or re:regex (needs watcher accessibility + tesseract). Second field is Optional: variable for true/false (default text_in_screenshot). Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. In regex mode, test the pattern against a sample text first. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

Needs the MDAuto accessibility service (and, for screenshots, the capture consent Android shows); protected/password screens may appear blank.

## Example

Example macro: trigger Time of day at 08:00, then Check text in screenshot with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Check text in screenshot after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. In regex mode, test the pattern against a sample text first. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If Check text in screenshot fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Text contains, or re:regex (needs watcher accessibility + tesseract).
