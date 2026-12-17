# Send intent

- Type: Action (`send_intent`)
- Category: system
- Parameter: action|package-or-component|key=value,key2=value2; optional segments: data=URI, type=MIME, category=...
- Second parameter: broadcast (default), activity, or service

## What it does

Send intent does this system state job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: action|package-or-component|key=value,key2=value2; optional segments: data=URI, type=MIME, category=.... Second parameter: broadcast (default), activity, or service. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Send intent, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Send intent: first field is action|package-or-component|key=value,key2=value2; optional segments: data=URI, type=MIME, category=.... Second field is broadcast (default), activity, or service. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Send intent, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Send intent after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Send intent fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: action|package-or-component|key=value,key2=value2; optional segments: data=URI, type=MIME, category=....
