# Look up contact

- Type: Action (`contacts_lookup`)
- Category: variables-logic
- Parameter: Contact name contains
- Second parameter: Variable for result (default contact_result)

## What it does

Look up contact does this variables and logic job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Contact name contains. Second parameter: Variable for result (default contact_result). Permissions: Needs contacts permission to look people up. Example macro: trigger Time of day at 08:00, then Look up contact, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Look up contact: first field is Contact name contains. Second field is Variable for result (default contact_result). Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## Permissions

Needs contacts permission to look people up.

## Example

Example macro: trigger Time of day at 08:00, then Look up contact, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Look up contact after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## If it does not work

If Look up contact fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Contact name contains.
