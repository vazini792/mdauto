# Run action block

- Type: Action (`run_block`)
- Category: macro-control
- Parameter: Action block name or id
- Second parameter: Optional inputs: a=1,b={x} and outputs after ';' e.g. a=1; out: result=answer

## What it does

Add Run action block to a macro when you want this macro control step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Action block name or id. Second parameter: Optional inputs: a=1,b={x} and outputs after ';' e.g. a=1; out: result=answer. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Run action block, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Run action block: first field is Action block name or id. Second field is Optional inputs: a=1,b={x} and outputs after ';' e.g. a=1; out: result=answer. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Run action block, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Run action block after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Run action block fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Action block name or id.
