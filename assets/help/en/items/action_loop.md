# Loop (start block)

- Type: Action (`loop`)
- Category: variables-logic
- Parameter: Count e.g. 5, or while:name|op|value, or foreach:item|arrayVar (also foreach:item in arrayVar)
- Second parameter: {loop_index} {loop_count} {loop_item} are set inside

## What it does

Loop (start block) does this variables and logic job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Count e.g. 5, or while:name|op|value, or foreach:item|arrayVar (also foreach:item in arrayVar). Second parameter: {loop_index} {loop_count} {loop_item} are set inside. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Loop (start block) with parameter 5, or while:name|op|value, or foreach:item|arrayVar (also foreach:item in arrayVar, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Loop (start block): first field is Count e.g. 5, or while:name|op|value, or foreach:item|arrayVar (also foreach:item in arrayVar). Second field is {loop_index} {loop_count} {loop_item} are set inside. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Loop (start block) with parameter 5, or while:name|op|value, or foreach:item|arrayVar (also foreach:item in arrayVar, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Loop (start block) after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Loop (start block) fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Count e.g. 5, or while:name|op|value, or foreach:item|arrayVar (also foreach:item in arrayVar).
