# AI media (image/transcribe/...)

- Type: Action (`ai_extended`)
- Category: apps-web
- Parameter: mode|endpoint|model|apiKey-or-{var}  mode: describe_image, generate_image, transcribe, summarise_macros
- Second parameter: Input: image/audio path, prompt, or empty; optional |variable or last line var=name

## What it does

Add AI media (image/transcribe/...) to a macro when you want this apps and web step done automatically; steps run strictly top to bottom, so its position matters. Parameter: mode|endpoint|model|apiKey-or-{var}  mode: describe_image, generate_image, transcribe, summarise_macros. Second parameter: Input: image/audio path, prompt, or empty; optional |variable or last line var=name. Permissions: Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone. Example macro: trigger Time of day at 08:00, then AI media (image/transcribe/...), then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure AI media (image/transcribe/...): first field is mode|endpoint|model|apiKey-or-{var}  mode: describe_image, generate_image, transcribe, summarise_macros. Second field is Input: image/audio path, prompt, or empty; optional |variable or last line var=name. Write the |-separated parts in exactly that order, with no spaces around the |. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone.

## Example

Example macro: trigger Time of day at 08:00, then AI media (image/transcribe/...), then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put AI media (image/transcribe/...) after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If AI media (image/transcribe/...) fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: mode|endpoint|model|apiKey-or-{var}  mode: describe_image, generate_image, transcribe, summarise_macros.
