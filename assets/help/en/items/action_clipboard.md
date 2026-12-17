# Copy to clipboard

- Type: Action (`clipboard`)
- Category: variables-logic
- Parameter: Text. {var} {date} {time} {battery} work
- Second parameter: Not used

## What it does

Copy to clipboard does this variables and logic job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Text. {var} {date} {time} {battery} work. Permissions: Battery state is readable without special permission; exempt MDAuto from battery optimisation so background triggers are not delayed. Example macro: trigger Time of day at 08:00, then Copy to clipboard with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Copy to clipboard: first field is Text. {var} {date} {time} {battery} work. The second field is not used for this item, so leave it empty. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

Battery state is readable without special permission; exempt MDAuto from battery optimisation so background triggers are not delayed.

## Example

Example macro: trigger Time of day at 08:00, then Copy to clipboard with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Copy to clipboard after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If Copy to clipboard fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Text. {var} {date} {time} {battery} work.
