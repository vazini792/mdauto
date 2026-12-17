# Terminate running macros

- Type: Action (`terminate_running`)
- Category: macro-control
- Parameter: Macro name/id; empty = all other running macros
- Second parameter: Not used

## What it does

Terminate running macros does this macro control job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Macro name/id; empty = all other running macros. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Terminate running macros with parameter My macro, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Terminate running macros: first field is Macro name/id; empty = all other running macros. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Terminate running macros with parameter My macro, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Terminate running macros after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Terminate running macros fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Macro name/id; empty = all other running macros.
