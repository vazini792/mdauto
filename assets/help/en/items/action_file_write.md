# Write file

- Type: Action (`file_write`)
- Category: files-data
- Parameter: Path (relative = Download/MDAuto/...); prefix append: to append
- Second parameter: Text to write

## What it does

Add Write file to a macro when you want this files and data step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Path (relative = Download/MDAuto/...); prefix append: to append. Second parameter: Text to write. Permissions: Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto. Example macro: trigger Time of day at 08:00, then Write file with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Write file: first field is Path (relative = Download/MDAuto/...); prefix append: to append. Second field is Text to write. A relative path is resolved under Download/MDAuto.

## Permissions

Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto.

## Example

Example macro: trigger Time of day at 08:00, then Write file with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Write file after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. A relative path is resolved under Download/MDAuto.

## If it does not work

If Write file fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Path (relative = Download/MDAuto/...); prefix append: to append.
