# Math expression

- Type: Action (`math`)
- Category: variables-logic
- Parameter: Expression, e.g. ({count}+1)*2
- Second parameter: Variable for result (default math_result)

## What it does

Add Math expression to a macro when you want this variables and logic step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Expression, e.g. ({count}+1)*2. Second parameter: Variable for result (default math_result). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Math expression with parameter ({count}+1, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Math expression: first field is Expression, e.g. ({count}+1)*2. Second field is Variable for result (default math_result). Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Math expression with parameter ({count}+1, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Math expression after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If Math expression fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Expression, e.g. ({count}+1)*2.
