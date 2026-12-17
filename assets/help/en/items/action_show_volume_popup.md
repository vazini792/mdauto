# Show volume popup

- Type: Action (`show_volume_popup`)
- Category: display-sound
- Parameter: Optional stream: media, ring, alarm, notification, call, system
- Second parameter: Not used

## What it does

Show volume popup does this display and sound job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Optional stream: media, ring, alarm, notification, call, system. Permissions: Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes. Example macro: trigger Time of day at 08:00, then Show volume popup, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Show volume popup: first field is Optional stream: media, ring, alarm, notification, call, system. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes.

## Example

Example macro: trigger Time of day at 08:00, then Show volume popup, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Show volume popup after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Show volume popup fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Optional stream: media, ring, alarm, notification, call, system.
