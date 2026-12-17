# AI text (query/rewrite/translate/...)

- Type: Action (`ai_text`)
- Category: apps-web
- Parameter: mode|endpoint|model|apiKey-or-{var}  mode: query, rewrite, summarise, proofread, translate:fa
- Second parameter: Input text; optional last line var=name

## What it does

AI text (query/rewrite/translate/...) does this apps and web job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: mode|endpoint|model|apiKey-or-{var}  mode: query, rewrite, summarise, proofread, translate:fa. Second parameter: Input text; optional last line var=name. Permissions: Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone. Example macro: trigger Time of day at 08:00, then AI text (query/rewrite/translate/...), then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure AI text (query/rewrite/translate/...): first field is mode|endpoint|model|apiKey-or-{var}  mode: query, rewrite, summarise, proofread, translate:fa. Second field is Input text; optional last line var=name. Write the |-separated parts in exactly that order, with no spaces around the |. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone.

## Example

Example macro: trigger Time of day at 08:00, then AI text (query/rewrite/translate/...), then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put AI text (query/rewrite/translate/...) after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If AI text (query/rewrite/translate/...) fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: mode|endpoint|model|apiKey-or-{var}  mode: query, rewrite, summarise, proofread, translate:fa.
