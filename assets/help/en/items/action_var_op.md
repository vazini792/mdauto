# Array/dictionary operation

- Type: Action (`var_op`)
- Category: variables-logic
- Parameter: Variable or path, e.g. items or user.tags
- Second parameter: push:value, pop, shift, unshift:value, remove:keyOrIndex, clear, sort, reverse, join:, , length, keys - add |variable to save pop/join/length result

## What it does

Add Array/dictionary operation to a macro when you want this variables and logic step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Variable or path, e.g. items or user.tags. Second parameter: push:value, pop, shift, unshift:value, remove:keyOrIndex, clear, sort, reverse, join:, , length, keys - add |variable to save pop/join/length result. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Array/dictionary operation with parameter items or user.tags, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Array/dictionary operation: first field is Variable or path, e.g. items or user.tags. Second field is push:value, pop, shift, unshift:value, remove:keyOrIndex, clear, sort, reverse, join:, , length, keys - add |variable to save pop/join/length result. A relative path is resolved under Download/MDAuto.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Array/dictionary operation with parameter items or user.tags, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Array/dictionary operation after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. A relative path is resolved under Download/MDAuto.

## If it does not work

If Array/dictionary operation fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Variable or path, e.g. items or user.tags.
