# Screenshot + OCR

- Type: Action (`screenshot_ocr`)
- Category: screen-ui
- Parameter: Variable for text (default ocr_text; needs watcher accessibility + tesseract)
- Second parameter: Not used

## What it does

Screenshot + OCR is an action step in screen and UI automation: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Variable for text (default ocr_text; needs watcher accessibility + tesseract). Permissions: Needs the MDAuto accessibility service (and, for screenshots, the capture consent Android shows); protected/password screens may appear blank. Example macro: trigger Time of day at 08:00, then Screenshot + OCR, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Screenshot + OCR: first field is Variable for text (default ocr_text; needs watcher accessibility + tesseract). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service (and, for screenshots, the capture consent Android shows); protected/password screens may appear blank.

## Example

Example macro: trigger Time of day at 08:00, then Screenshot + OCR, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Screenshot + OCR after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Screenshot + OCR fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Variable for text (default ocr_text; needs watcher accessibility + tesseract).
