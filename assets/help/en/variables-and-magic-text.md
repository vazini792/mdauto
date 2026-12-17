# Variables and magic text

Write `{name}` in any parameter and MDAuto substitutes the current value when the action runs.

- Your variables: created by Set variable / Math, edited in the Variables screen. Paths like `user.name` and `items[0]` work.
- Built-in values: `{battery}`, `{date}`, `{time}`, `{wifi_ssid}`, `{clipboard}`, `{device_model}` and many more (see the magic-text strings / Variables help).
- Trigger values: some triggers supply extras such as `{sms_sender}` and `{sms_body}`.
- Comparisons use `name|op|value` with ==, !=, contains, >, <, >=, <=.
