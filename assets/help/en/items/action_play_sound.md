# Play sound

- Type: Action (`play_sound`)
- Category: media
- Parameter: ringtone, notification, alarm, bundled tone (chime_soft, chime_bright, bell_gentle, alarm_rise, alarm_pulse, notify_pop, notify_two_tone, success, warning, morning, tick, done), or audio file path
- Second parameter: Not used

## What it does

Add Play sound to a macro when you want this media step done automatically; steps run strictly top to bottom, so its position matters. Parameter: ringtone, notification, alarm, bundled tone (chime_soft, chime_bright, bell_gentle, alarm_rise, alarm_pulse, notify_pop, notify_two_tone, success, warning, morning, tick, done), or audio file path. Permissions: Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android. Example macro: trigger Time of day at 08:00, then Play sound with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Play sound: first field is ringtone, notification, alarm, bundled tone (chime_soft, chime_bright, bell_gentle, alarm_rise, alarm_pulse, notify_pop, notify_two_tone, success, warning, morning, tick, done), or audio file path. The second field is not used for this item, so leave it empty. A relative path is resolved under Download/MDAuto.

## Permissions

Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android.

## Example

Example macro: trigger Time of day at 08:00, then Play sound with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Play sound after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. A relative path is resolved under Download/MDAuto.

## If it does not work

If Play sound fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: ringtone, notification, alarm, bundled tone (chime_soft, chime_bright, bell_gentle, alarm_rise, alarm_pulse, notify_pop, notify_two_tone, success, warning, morning, tick, done), or audio file path.
