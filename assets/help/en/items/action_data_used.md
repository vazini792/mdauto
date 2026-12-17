# Data used

- Type: Action (`data_used`)
- Category: files-data
- Parameter: Variable for usage (default data_used_bytes)
- Second parameter: Optional: days, or days|cellular/wifi/all|bytes/kb/mb/gb

## What it does

Data used does this files and data job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Variable for usage (default data_used_bytes). Second parameter: Optional: days, or days|cellular/wifi/all|bytes/kb/mb/gb. Permissions: Needs usage access to see which app is in front or how much data was used. Example macro: trigger Time of day at 08:00, then Data used, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Data used: first field is Variable for usage (default data_used_bytes). Second field is Optional: days, or days|cellular/wifi/all|bytes/kb/mb/gb. Enter the value in exactly the format the hint shows.

## Permissions

Needs usage access to see which app is in front or how much data was used.

## Example

Example macro: trigger Time of day at 08:00, then Data used, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Data used after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Data used fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Variable for usage (default data_used_bytes).
