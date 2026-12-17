# Check pixel colour

- Type: Action (`check_pixel_color`)
- Category: screen-ui
- Parameter: x,y in pixels or percent, e.g. 50%,50% (needs watcher accessibility)
- Second parameter: Optional: #RRGGBB|tolerance|variable (default tolerance 24, var pixel_match; {pixel_color} set)

## What it does

Check pixel colour does this screen and UI automation job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: x,y in pixels or percent, e.g. 50%,50% (needs watcher accessibility). Second parameter: Optional: #RRGGBB|tolerance|variable (default tolerance 24, var pixel_match; {pixel_color} set). Permissions: Needs the MDAuto accessibility service (and, for screenshots, the capture consent Android shows); protected/password screens may appear blank. Example macro: trigger Time of day at 08:00, then Check pixel colour with parameter 50%,50% (needs watcher accessibility, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Check pixel colour: first field is x,y in pixels or percent, e.g. 50%,50% (needs watcher accessibility). Second field is Optional: #RRGGBB|tolerance|variable (default tolerance 24, var pixel_match; {pixel_color} set). Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service (and, for screenshots, the capture consent Android shows); protected/password screens may appear blank.

## Example

Example macro: trigger Time of day at 08:00, then Check pixel colour with parameter 50%,50% (needs watcher accessibility, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Check pixel colour after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Check pixel colour fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: x,y in pixels or percent, e.g. 50%,50% (needs watcher accessibility).
