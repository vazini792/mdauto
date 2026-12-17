# Tile state

- Type: Action (`tile_state`)
- Category: device-settings
- Parameter: Macro name/id for quick-settings tile; optional |on, |off, |inactive, |label=Text
- Second parameter: Not used

## What it does

Tile state is an action step in device settings: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Macro name/id for quick-settings tile; optional |on, |off, |inactive, |label=Text. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Tile state with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Tile state: first field is Macro name/id for quick-settings tile; optional |on, |off, |inactive, |label=Text. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Tile state with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Tile state after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If Tile state fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Macro name/id for quick-settings tile; optional |on, |off, |inactive, |label=Text.
