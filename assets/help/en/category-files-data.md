# Files and data

MDAuto category guide: 0 triggers, 23 actions, 0 constraints. Parameters follow the editor hints; {variables} work in text parameters.

## Actions

- **Write file** (`file_write`) — Action — when the macro reaches this step it does: Write file. Configure it with: Path (relative = Download/MDAuto/...); prefix append: to append. Second field: Text to write.
- **Read file to variable** (`file_read`) — Add this action to make the macro do: Read file to variable. Parameter: Path. Second field: Variable for contents.
- **Delete file** (`file_delete`) — Action — when the macro reaches this step it does: Delete file. Configure it with: Path.
- **Copy file** (`file_copy`) — Runs this step in order: Copy file. Setup: source|destination paths.
- **Zip file/folder** (`zip`) — Runs this step in order: Zip file/folder. Setup: source path|destination .zip path.
- **Unzip archive** (`unzip`) — Add this action to make the macro do: Unzip archive. Parameter: zip path|destination folder.
- **Parse JSON path** (`json_parse`) — Add this action to make the macro do: Parse JSON path. Parameter: JSON text or {variable}. Second field: path|variable, e.g. data.items.0.name|result.
- **Regex replace** (`regex_replace`) — Action — when the macro reaches this step it does: Regex replace. Configure it with: Input text. Second field: Line1 pattern, Line2 replacement ($1 ok), Line3 variable (optional).
- **Installed apps** (`installed_apps`) — Runs this step in order: Installed apps. Setup: Variable for app list (default installed_apps). Second field: Optional: all to include system apps.
- **Wi-Fi scan** (`wifi_scan`) — Add this action to make the macro do: Wi-Fi scan. Parameter: Variable for networks (default wifi_networks; needs location permission).
- **Data used** (`data_used`) — Add this action to make the macro do: Data used. Parameter: Variable for usage (default data_used_bytes). Second field: Optional: days, or days|cellular/wifi/all|bytes/kb/mb/gb.
- **Sensor read** (`sensor_read`) — Runs this step in order: Sensor read. Setup: sensor or sensor|variable (light, proximity, accelerometer, gyroscope, magnetic, pressure, humidity, temperature, step, gravity, rotation, or TYPE number).
- **Sound level** (`sound_level`) — Add this action to make the macro do: Sound level. Parameter: Variable for dB level (default sound_level_db; needs microphone permission). Second field: Optional: capture milliseconds.
- **Force location** (`force_location`) — Runs this step in order: Force location. Setup: Variable for lat,lon (default location). Second field: Optional: timeout seconds.
- **Encrypt text** (`encrypt_text`) — Action — when the macro reaches this step it does: Encrypt text. Configure it with: passphrase|text. Second field: Variable for result (default encrypted).
- **Decrypt text** (`decrypt_text`) — Runs this step in order: Decrypt text. Setup: passphrase|encrypted-text. Second field: Variable for result (default decrypted).
- **Get calendar** (`get_calendar`) — Add this action to make the macro do: Get calendar. Parameter: Optional: days ahead, e.g. 7. Second field: Variable for events (default calendar_events).
- **Generate QR code** (`qr_generate`) — Action — when the macro reaches this step it does: Generate QR code. Configure it with: Text/URL to encode (needs Python + qrcode package in Termux tab). Second field: Optional: variable for saved PNG path.
- **OCR image file** (`ocr_image`) — Action — when the macro reaches this step it does: OCR image file. Configure it with: Image path (relative = Download/MDAuto). Second field: Variable for text (default ocr_text; needs tesseract in terminal).
- **Create chart image** (`create_chart`) — Add this action to make the macro do: Create chart image. Parameter: type|title|label=value,label2=value2  type: bar, line, pie. Second field: Optional: output PNG path|variable; add |show to display.
- **Export macros to file** (`export_macros`) — Action — when the macro reaches this step it does: Export macros to file. Configure it with: File path (relative = Download/MDAuto). Second field: Optional: variable for result.
- **Import macros from file** (`import_macros`) — Runs this step in order: Import macros from file. Setup: File path (relative = Download/MDAuto; MDAuto or foreign macro JSON). Second field: Optional: variable for import summary.
- **Build JSON output** (`json_output`) — Add this action to make the macro do: Build JSON output. Parameter: key=value lines (numbers/true/false/{...}/[...] typed; {var} works), or a JSON object to re-emit. Second field: Optional: variable, or variable|file path.

<!-- v8 item pages -->
## Item help pages

- [Write file](items/action_file_write.md) (`action_file_write`)
- [Read file to variable](items/action_file_read.md) (`action_file_read`)
- [Delete file](items/action_file_delete.md) (`action_file_delete`)
- [Copy file](items/action_file_copy.md) (`action_file_copy`)
- [Zip file/folder](items/action_zip.md) (`action_zip`)
- [Unzip archive](items/action_unzip.md) (`action_unzip`)
- [Parse JSON path](items/action_json_parse.md) (`action_json_parse`)
- [Regex replace](items/action_regex_replace.md) (`action_regex_replace`)
- [Installed apps](items/action_installed_apps.md) (`action_installed_apps`)
- [Wi-Fi scan](items/action_wifi_scan.md) (`action_wifi_scan`)
- [Data used](items/action_data_used.md) (`action_data_used`)
- [Sensor read](items/action_sensor_read.md) (`action_sensor_read`)
- [Sound level](items/action_sound_level.md) (`action_sound_level`)
- [Force location](items/action_force_location.md) (`action_force_location`)
- [Encrypt text](items/action_encrypt_text.md) (`action_encrypt_text`)
- [Decrypt text](items/action_decrypt_text.md) (`action_decrypt_text`)
- [Get calendar](items/action_get_calendar.md) (`action_get_calendar`)
- [Generate QR code](items/action_qr_generate.md) (`action_qr_generate`)
- [OCR image file](items/action_ocr_image.md) (`action_ocr_image`)
- [Create chart image](items/action_create_chart.md) (`action_create_chart`)
- [Export macros to file](items/action_export_macros.md) (`action_export_macros`)
- [Import macros from file](items/action_import_macros.md) (`action_import_macros`)
- [Build JSON output](items/action_json_output.md) (`action_json_output`)
