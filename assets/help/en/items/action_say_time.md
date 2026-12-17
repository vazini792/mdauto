# Say time

- Type: Action (`say_time`)
- Category: display-sound
- Parameter: Optional: 12h or 24h
- Second parameter: Not used

## What it does

Add Say time to a macro when you want this display and sound step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Optional: 12h or 24h. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Say time, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Say time: first field is Optional: 12h or 24h. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Say time, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Say time after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Say time fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Optional: 12h or 24h.
