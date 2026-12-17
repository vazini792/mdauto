# Heads-up notifications on/off

- Type: Action (`heads_up_notifications`)
- Category: display-sound
- Parameter: on, off, or toggle (applies to MDAuto macro notifications)
- Second parameter: Not used

## What it does

Add Heads-up notifications on/off to a macro when you want this display and sound step done automatically; steps run strictly top to bottom, so its position matters. Parameter: on, off, or toggle (applies to MDAuto macro notifications). Permissions: Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android. Example macro: trigger Time of day at 08:00, then Heads-up notifications on/off with parameter on, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Heads-up notifications on/off: first field is on, off, or toggle (applies to MDAuto macro notifications). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android.

## Example

Example macro: trigger Time of day at 08:00, then Heads-up notifications on/off with parameter on, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Heads-up notifications on/off after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Heads-up notifications on/off fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: on, off, or toggle (applies to MDAuto macro notifications).
