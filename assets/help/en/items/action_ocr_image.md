# OCR image file

- Type: Action (`ocr_image`)
- Category: files-data
- Parameter: Image path (relative = Download/MDAuto)
- Second parameter: Variable for text (default ocr_text; needs tesseract in terminal)

## What it does

OCR image file does this files and data job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Image path (relative = Download/MDAuto). Second parameter: Variable for text (default ocr_text; needs tesseract in terminal). Permissions: Needs the MDAuto accessibility service (and, for screenshots, the capture consent Android shows); protected/password screens may appear blank. Example macro: trigger Time of day at 08:00, then OCR image file with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure OCR image file: first field is Image path (relative = Download/MDAuto). Second field is Variable for text (default ocr_text; needs tesseract in terminal). A relative path is resolved under Download/MDAuto.

## Permissions

Needs the MDAuto accessibility service (and, for screenshots, the capture consent Android shows); protected/password screens may appear blank.

## Example

Example macro: trigger Time of day at 08:00, then OCR image file with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put OCR image file after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. A relative path is resolved under Download/MDAuto.

## If it does not work

If OCR image file fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Image path (relative = Download/MDAuto).
