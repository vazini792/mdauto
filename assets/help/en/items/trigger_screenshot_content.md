# Screenshot content appears

- Type: Trigger (`screenshot_content`)
- Category: screen-ui
- Parameter: Text contains, optional |intervalSec|cooldownSec (min 15s; needs watcher accessibility + tesseract in terminal; prefix re: for regex)
- Second parameter: Not used

## What it does

Screenshot content appears starts a macro when this screen and UI automation event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Text contains, optional |intervalSec|cooldownSec (min 15s; needs watcher accessibility + tesseract in terminal; prefix re: for regex). Permissions: Needs the MDAuto accessibility service (and, for screenshots, the capture consent Android shows); protected/password screens may appear blank. Example macro: trigger Screenshot content appears with parameter Hello from MDAuto at {time}, then add a Toast confirming the step finished. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Screenshot content appears: first field is Text contains, optional |intervalSec|cooldownSec (min 15s; needs watcher accessibility + tesseract in terminal; prefix re: for regex). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. In regex mode, test the pattern against a sample text first. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

Needs the MDAuto accessibility service (and, for screenshots, the capture consent Android shows); protected/password screens may appear blank.

## Example

Example macro: trigger Screenshot content appears with parameter Hello from MDAuto at {time}, then add a Toast confirming the step finished. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. In regex mode, test the pattern against a sample text first. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If Screenshot content appears never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Text contains, optional |intervalSec|cooldownSec (min 15s; needs watcher accessibility + tesseract in terminal; prefix re: for regex)) really matches the event. The run log shows each firing and each skipped constraint.
