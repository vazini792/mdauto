# Contact via app

- Type: Action (`contact_via_app`)
- Category: apps-web
- Parameter: whatsapp, telegram, signal, or sms
- Second parameter: phone number|optional message

## What it does

Contact via app does this apps and web job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: whatsapp, telegram, signal, or sms. Second parameter: phone number|optional message. Permissions: Needs contacts permission to look people up. Example macro: trigger Time of day at 08:00, then Contact via app, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Contact via app: first field is whatsapp, telegram, signal, or sms. Second field is phone number|optional message. Enter the value in exactly the format the hint shows.

## Permissions

Needs contacts permission to look people up.

## Example

Example macro: trigger Time of day at 08:00, then Contact via app, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Contact via app after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Contact via app fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: whatsapp, telegram, signal, or sms.
