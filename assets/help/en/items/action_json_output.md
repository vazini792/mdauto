# Build JSON output

- Type: Action (`json_output`)
- Category: files-data
- Parameter: key=value lines (numbers/true/false/{...}/[...] typed; {var} works), or a JSON object to re-emit
- Second parameter: Optional: variable, or variable|file path

## What it does

Build JSON output does this files and data job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: key=value lines (numbers/true/false/{...}/[...] typed; {var} works), or a JSON object to re-emit. Second parameter: Optional: variable, or variable|file path. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Build JSON output, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Build JSON output: first field is key=value lines (numbers/true/false/{...}/[...] typed; {var} works), or a JSON object to re-emit. Second field is Optional: variable, or variable|file path. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Build JSON output, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Build JSON output after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If Build JSON output fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: key=value lines (numbers/true/false/{...}/[...] typed; {var} works), or a JSON object to re-emit.
