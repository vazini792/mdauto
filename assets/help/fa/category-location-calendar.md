# مکان و تقویم

راهنمای دسته MDAuto: 9 تریگر، 2 اکشن، 2 محدودیت. پارامترها طبق راهنمای ویرایشگرند و {متغیر} در پارامترهای متنی کار می‌کند.

## تریگرها

- **ورود مکان شعاع** (`location_enter`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: ورود مکان شعاع. تنظیم: lat,lon,radiusMeters مثلاً 35.6892,51.3890,200.
- **خروج مکان شعاع** (`location_exit`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: خروج مکان شعاع. پارامتر: lat,lon,radiusMeters مثلاً 35.6892,51.3890,200.
- **تقویم رویداد شروع به‌زودی** (`calendar_soon`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: تقویم رویداد شروع به‌زودی. تنظیم: دقیقه before|اختیاری title-contains, مثلاً 15.
- **NFC برچسب اسکن‌شد** (`nfc_tag`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: NFC برچسب اسکن‌شد. پارامتر: اختیاری: برچسب id یا متن شامل.
- **GPS/مکان روشن** (`gps_on`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: GPS/مکان روشن. با این تنظیمش کنید: پارامتر لازم نیست.
- **GPS/مکان خاموش** (`gps_off`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: GPS/مکان خاموش. پارامتر: پارامتر لازم نیست.
- **عکس گرفته‌شد** (`photo_taken`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: عکس گرفته‌شد. با این تنظیمش کنید: پارامتر لازم نیست.
- **شرایط آب‌وهوا** (`weather_changed`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: شرایط آب‌وهوا. با این تنظیمش کنید: lat,lon|پاک‌کردن/cloudy/rain/snow/storm/fog (Open-Meteo, no کلید).
- **پایان رویداد تقویم** (`calendar_event_ended`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: پایان رویداد تقویم. با این تنظیمش کنید: اختیاری: title شامل (نیاز به تقویم permission).

## اکشن‌ها

- **تنظیم نرخ به‌روزرسانی مکان** (`set_location_update_rate`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: تنظیم نرخ به‌روزرسانی مکان. با این تنظیمش کنید: ثانیه بین مکان updates, مثلاً 30; اختیاری |metres.
- **اشتراک‌گذاری مکان** (`share_location`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: اشتراک‌گذاری مکان. با این تنظیمش کنید: اختیاری: متن before the maps پیوند. فیلد دوم: اختیاری: برنامه package به اشتراک‌گذاری با directly.

## محدودیت‌ها

- **داخل/خارج محدوده جغرافیایی** (`geofence_state`) — محدودیت — جلوی ماکرو را می‌گیرد مگر این برقرار باشد: داخل/خارج محدوده جغرافیایی. با این تنظیمش کنید: lat,lon,radiusMeters|inside یا |outside.
- **آب‌وهوا** (`weather_is`) — این محدودیت را اضافه کنید تا ماکرو فقط در این حالت مجاز باشد: آب‌وهوا. پارامتر: lat,lon|پاک‌کردن/cloudy/rain/snow/storm/fog (cached 15 min).

<!-- v8 item pages -->
## صفحه راهنمای موردها

- [ورود مکان شعاع](items/trigger_location_enter.md) (`trigger_location_enter`)
- [خروج مکان شعاع](items/trigger_location_exit.md) (`trigger_location_exit`)
- [تقویم رویداد شروع به‌زودی](items/trigger_calendar_soon.md) (`trigger_calendar_soon`)
- [NFC برچسب اسکن‌شد](items/trigger_nfc_tag.md) (`trigger_nfc_tag`)
- [GPS/مکان روشن](items/trigger_gps_on.md) (`trigger_gps_on`)
- [GPS/مکان خاموش](items/trigger_gps_off.md) (`trigger_gps_off`)
- [عکس گرفته‌شد](items/trigger_photo_taken.md) (`trigger_photo_taken`)
- [شرایط آب‌وهوا](items/trigger_weather_changed.md) (`trigger_weather_changed`)
- [پایان رویداد تقویم](items/trigger_calendar_event_ended.md) (`trigger_calendar_event_ended`)
- [تنظیم نرخ به‌روزرسانی مکان](items/action_set_location_update_rate.md) (`action_set_location_update_rate`)
- [اشتراک‌گذاری مکان](items/action_share_location.md) (`action_share_location`)
- [داخل/خارج محدوده جغرافیایی](items/constraint_geofence_state.md) (`constraint_geofence_state`)
- [آب‌وهوا](items/constraint_weather_is.md) (`constraint_weather_is`)
