# اتصال

راهنمای دسته MDAuto: 31 تریگر، 4 اکشن، 12 محدودیت. پارامترها طبق راهنمای ویرایشگرند و {متغیر} در پارامترهای متنی کار می‌کند.

## تریگرها

- **وای‌فای متصل** (`wifi_on`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: وای‌فای متصل. تنظیم: اختیاری: SSID شامل.
- **وای‌فای قطع** (`wifi_off`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: وای‌فای قطع. با این تنظیمش کنید: پارامتر لازم نیست.
- **بلوتوث دستگاه متصل** (`bluetooth_connected`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: بلوتوث دستگاه متصل. پارامتر: اختیاری: دستگاه نام شامل.
- **بلوتوث دستگاه قطع** (`bluetooth_disconnected`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: بلوتوث دستگاه قطع. با این تنظیمش کنید: اختیاری: دستگاه نام شامل.
- **هواپیما حالت روشن** (`airplane_on`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: هواپیما حالت روشن. پارامتر: پارامتر لازم نیست.
- **هواپیما حالت خاموش** (`airplane_off`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: هواپیما حالت خاموش. تنظیم: پارامتر لازم نیست.
- **Webhook / HTTP درخواست دریافت‌شد** (`webhook`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: Webhook / HTTP درخواست دریافت‌شد. با این تنظیمش کنید: port|مسیر|token, مثلاً 8765|/hook|secret (token اختیاری but recommended; فیلدها become {webhook_نام} متغیرها).
- **NFC روشن** (`nfc_on`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: NFC روشن. تنظیم: پارامتر لازم نیست.
- **NFC خاموش** (`nfc_off`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: NFC خاموش. با این تنظیمش کنید: پارامتر لازم نیست.
- **موبایل داده روشن** (`mobile_data_on`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: موبایل داده روشن. با این تنظیمش کنید: پارامتر لازم نیست.
- **موبایل داده خاموش** (`mobile_data_off`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: موبایل داده خاموش. پارامتر: پارامتر لازم نیست.
- **VPN روشن** (`vpn_on`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: VPN روشن. پارامتر: پارامتر لازم نیست.
- **VPN خاموش** (`vpn_off`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: VPN خاموش. تنظیم: پارامتر لازم نیست.
- **داده connection روشن** (`data_on`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: داده connection روشن. تنظیم: پارامتر لازم نیست.
- **داده connection خاموش** (`data_off`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: داده connection خاموش. با این تنظیمش کنید: پارامتر لازم نیست.
- **مشاهده بیکن بلوتوث** (`ble_beacon_seen`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: مشاهده بیکن بلوتوث. با این تنظیمش کنید: دستگاه نام, MAC, یا سرویس UUID شامل (نیاز به بلوتوث اسکن + مکان).
- **تغییر سیگنال موبایل** (`signal_changed`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: تغییر سیگنال موبایل. با این تنظیمش کنید: اختیاری: روشن, خاموش, یا minimum سطح 0-4.
- **تغییر رومینگ** (`roaming_changed`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: تغییر رومینگ. با این تنظیمش کنید: روشن, خاموش, یا خالی برای either.
- **تغییر نوع شبکه سلولی** (`cell_type_changed`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: تغییر نوع شبکه سلولی. تنظیم: اختیاری: 2g, 3g, 4g, 5g, یا خالی برای هر تغییر.
- **تغییر دکل سلولی** (`cell_tower_changed`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: تغییر دکل سلولی. تنظیم: اختیاری: سلولی id شامل (نیاز به مکان permission).
- **تغییر نوع اتصال شبکه** (`network_transport_changed`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: تغییر نوع اتصال شبکه. پارامتر: اختیاری: wifi, cellular, ethernet, vpn, none.
- **تغییر نشانی IP** (`ip_address_changed`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: تغییر نشانی IP. تنظیم: پارامتر لازم نیست.
- **روشن/خاموش شدن هات‌اسپات** (`hotspot_changed`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: روشن/خاموش شدن هات‌اسپات. با این تنظیمش کنید: روشن, خاموش, یا خالی (state خواندن may need Shizuku/روت روشن some دستگاهها).
- **روشن/خاموش شدن اشتراک USB** (`usb_tethering_changed`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: روشن/خاموش شدن اشتراک USB. پارامتر: روشن, خاموش, یا خالی برای either.
- **دریافت پیام MQTT** (`mqtt_message`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: دریافت پیام MQTT. تنظیم: میزبان:port|موضوع, اختیاری |user|password ({mqtt_داده} تنظیم).
- **تغییر وضعیت Home Assistant** (`home_assistant_state_changed`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: تغییر وضعیت Home Assistant. تنظیم: baseUrl|entity_id|token, اختیاری |state.
- **تغییر حالت خودرو** (`android_auto_changed`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: تغییر حالت خودرو. تنظیم: روشن, خاموش, یا خالی برای either.
- **آستانه مصرف داده** (`data_usage_threshold`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: آستانه مصرف داده. تنظیم: MB today, مثلاً 500 (نیاز به مصرف access; fires once per روز).
- **دریافت درخواست MCP** (`mcp_request`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: دریافت درخواست MCP. با این تنظیمش کنید: اختیاری: port (پیش‌فرض 8766); reply با mcp_respond اکشن.
- **دریافت رویداد ساعت** (`wear_event`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: دریافت رویداد ساعت. با این تنظیمش کنید: اختیاری: رویداد نام شامل (companion برنامه اینتنت).
- **دریافت پیام ساعت** (`wear_message_received`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: دریافت پیام ساعت. پارامتر: اختیاری: مسیر|data-contains (companion پل اینتنت).

## اکشن‌ها

- **پاسخ MCP** (`mcp_respond`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: پاسخ MCP. پارامتر: پاسخ متن/JSON برای the pending MCP درخواست.
- **ارسال به ساعت** (`wear_send`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: ارسال به ساعت. با این تنظیمش کنید: متن/پیام برای companion ساعت برنامه (اینتنت).
- **ارسال پیام پل ساعت** (`wear_bridge_send`) — این گام را به‌ترتیب اجرا می‌کند: ارسال پیام پل ساعت. تنظیم: مسیر|داده, مثلاً /mdauto/notify|Hello ساعت; یا token:secret به تنظیم the incoming-token بررسی. فیلد دوم: اختیاری: companion package (explicit broadcast).
- **پاسخ سرور HTTP / وب‌هوک** (`http_response`) — این گام را به‌ترتیب اجرا می‌کند: پاسخ سرور HTTP / وب‌هوک. تنظیم: پاسخ متن/JSON برای the pending webhook/HTTP درخواست. فیلد دوم: اختیاری: HTTP status کد, مثلاً 200.

## محدودیت‌ها

- **تطابق دکل سلولی** (`cell_tower_match`) — ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: تطابق دکل سلولی. تنظیم: سلولی id شامل (نیاز به مکان permission).
- **حالت خودرو فعال** (`android_auto_connected`) — این محدودیت را اضافه کنید تا ماکرو فقط در این حالت مجاز باشد: حالت خودرو فعال. پارامتر: اختیاری: خاموش.
- **دستگاه USB متصل** (`usb_device_connected`) — ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: دستگاه USB متصل. تنظیم: اختیاری: دستگاه نام/vendor id شامل.
- **اشتراک USB روشن** (`usb_tethering_on`) — محدودیت — جلوی ماکرو را می‌گیرد مگر این برقرار باشد: اشتراک USB روشن. با این تنظیمش کنید: اختیاری: خاموش.
- **هات‌اسپات روشن** (`hotspot_on`) — ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: هات‌اسپات روشن. تنظیم: اختیاری: خاموش (state خواندن may need ممتاز access).
- **مقایسه مصرف داده** (`data_used_amount`) — محدودیت — جلوی ماکرو را می‌گیرد مگر این برقرار باشد: مقایسه مصرف داده. با این تنظیمش کنید: روزها|op|MB, مثلاً 1|>|500 (نیاز به مصرف access).
- **وضعیت Home Assistant** (`home_assistant_state_is`) — محدودیت — جلوی ماکرو را می‌گیرد مگر این برقرار باشد: وضعیت Home Assistant. با این تنظیمش کنید: baseUrl|entity_id|token|expectedState.
- **مقدار موضوع MQTT** (`mqtt_topic_value_is`) — ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: مقدار موضوع MQTT. تنظیم: میزبان:port|موضوع|expected, اختیاری |user|password (retained پیام).
- **ساعت متصل** (`wear_connected`) — ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: ساعت متصل. تنظیم: اختیاری: دستگاه نام شامل (بلوتوث heuristic).
- **مقایسه سطح سیگنال** (`signal_level`) — ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: مقایسه سطح سیگنال. تنظیم: op|سطح0-4, مثلاً >=|2.
- **نوع اتصال شبکه** (`network_transport_is`) — ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: نوع اتصال شبکه. تنظیم: wifi, cellular, ethernet, vpn, none.
- **پل ساعت متصل** (`wear_bridge_connected`) — این محدودیت را اضافه کنید تا ماکرو فقط در این حالت مجاز باشد: پل ساعت متصل. پارامتر: اختیاری: ضربان تازگی دقیقه (پیش‌فرض 10), یا companion نام پکیج.

<!-- v8 item pages -->
## صفحه راهنمای موردها

- [وای‌فای متصل](items/trigger_wifi_on.md) (`trigger_wifi_on`)
- [وای‌فای قطع](items/trigger_wifi_off.md) (`trigger_wifi_off`)
- [بلوتوث دستگاه متصل](items/trigger_bluetooth_connected.md) (`trigger_bluetooth_connected`)
- [بلوتوث دستگاه قطع](items/trigger_bluetooth_disconnected.md) (`trigger_bluetooth_disconnected`)
- [هواپیما حالت روشن](items/trigger_airplane_on.md) (`trigger_airplane_on`)
- [هواپیما حالت خاموش](items/trigger_airplane_off.md) (`trigger_airplane_off`)
- [Webhook / HTTP درخواست دریافت‌شد](items/trigger_webhook.md) (`trigger_webhook`)
- [NFC روشن](items/trigger_nfc_on.md) (`trigger_nfc_on`)
- [NFC خاموش](items/trigger_nfc_off.md) (`trigger_nfc_off`)
- [موبایل داده روشن](items/trigger_mobile_data_on.md) (`trigger_mobile_data_on`)
- [موبایل داده خاموش](items/trigger_mobile_data_off.md) (`trigger_mobile_data_off`)
- [VPN روشن](items/trigger_vpn_on.md) (`trigger_vpn_on`)
- [VPN خاموش](items/trigger_vpn_off.md) (`trigger_vpn_off`)
- [داده connection روشن](items/trigger_data_on.md) (`trigger_data_on`)
- [داده connection خاموش](items/trigger_data_off.md) (`trigger_data_off`)
- [مشاهده بیکن بلوتوث](items/trigger_ble_beacon_seen.md) (`trigger_ble_beacon_seen`)
- [تغییر سیگنال موبایل](items/trigger_signal_changed.md) (`trigger_signal_changed`)
- [تغییر رومینگ](items/trigger_roaming_changed.md) (`trigger_roaming_changed`)
- [تغییر نوع شبکه سلولی](items/trigger_cell_type_changed.md) (`trigger_cell_type_changed`)
- [تغییر دکل سلولی](items/trigger_cell_tower_changed.md) (`trigger_cell_tower_changed`)
- [تغییر نوع اتصال شبکه](items/trigger_network_transport_changed.md) (`trigger_network_transport_changed`)
- [تغییر نشانی IP](items/trigger_ip_address_changed.md) (`trigger_ip_address_changed`)
- [روشن/خاموش شدن هات‌اسپات](items/trigger_hotspot_changed.md) (`trigger_hotspot_changed`)
- [روشن/خاموش شدن اشتراک USB](items/trigger_usb_tethering_changed.md) (`trigger_usb_tethering_changed`)
- [دریافت پیام MQTT](items/trigger_mqtt_message.md) (`trigger_mqtt_message`)
- [تغییر وضعیت Home Assistant](items/trigger_home_assistant_state_changed.md) (`trigger_home_assistant_state_changed`)
- [تغییر حالت خودرو](items/trigger_android_auto_changed.md) (`trigger_android_auto_changed`)
- [آستانه مصرف داده](items/trigger_data_usage_threshold.md) (`trigger_data_usage_threshold`)
- [دریافت درخواست MCP](items/trigger_mcp_request.md) (`trigger_mcp_request`)
- [دریافت رویداد ساعت](items/trigger_wear_event.md) (`trigger_wear_event`)
- [دریافت پیام ساعت](items/trigger_wear_message_received.md) (`trigger_wear_message_received`)
- [پاسخ MCP](items/action_mcp_respond.md) (`action_mcp_respond`)
- [ارسال به ساعت](items/action_wear_send.md) (`action_wear_send`)
- [ارسال پیام پل ساعت](items/action_wear_bridge_send.md) (`action_wear_bridge_send`)
- [پاسخ سرور HTTP / وب‌هوک](items/action_http_response.md) (`action_http_response`)
- [تطابق دکل سلولی](items/constraint_cell_tower_match.md) (`constraint_cell_tower_match`)
- [حالت خودرو فعال](items/constraint_android_auto_connected.md) (`constraint_android_auto_connected`)
- [دستگاه USB متصل](items/constraint_usb_device_connected.md) (`constraint_usb_device_connected`)
- [اشتراک USB روشن](items/constraint_usb_tethering_on.md) (`constraint_usb_tethering_on`)
- [هات‌اسپات روشن](items/constraint_hotspot_on.md) (`constraint_hotspot_on`)
- [مقایسه مصرف داده](items/constraint_data_used_amount.md) (`constraint_data_used_amount`)
- [وضعیت Home Assistant](items/constraint_home_assistant_state_is.md) (`constraint_home_assistant_state_is`)
- [مقدار موضوع MQTT](items/constraint_mqtt_topic_value_is.md) (`constraint_mqtt_topic_value_is`)
- [ساعت متصل](items/constraint_wear_connected.md) (`constraint_wear_connected`)
- [مقایسه سطح سیگنال](items/constraint_signal_level.md) (`constraint_signal_level`)
- [نوع اتصال شبکه](items/constraint_network_transport_is.md) (`constraint_network_transport_is`)
- [پل ساعت متصل](items/constraint_wear_bridge_connected.md) (`constraint_wear_bridge_connected`)
