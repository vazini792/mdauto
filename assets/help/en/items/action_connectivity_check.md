# Connectivity check

- Type: Action (`connectivity_check`)
- Category: apps-web
- Parameter: Optional: host/site to reach, e.g. www.google.com; empty checks network state
- Second parameter: Variable for result (default connectivity)

## What it does

Connectivity check does this apps and web job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Optional: host/site to reach, e.g. www.google.com; empty checks network state. Second parameter: Variable for result (default connectivity). Permissions: Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone. Example macro: trigger Time of day at 08:00, then Connectivity check with parameter www.google.com, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Connectivity check: first field is Optional: host/site to reach, e.g. www.google.com; empty checks network state. Second field is Variable for result (default connectivity). Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs internet/network access; the server, token or endpoint you enter must be reachable from the phone.

## Example

Example macro: trigger Time of day at 08:00, then Connectivity check with parameter www.google.com, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Connectivity check after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Connectivity check fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Optional: host/site to reach, e.g. www.google.com; empty checks network state.
