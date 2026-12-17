# حسگرها

راهنمای دسته MDAuto: 15 تریگر، 0 اکشن، 6 محدودیت. پارامترها طبق راهنمای ویرایشگرند و {متغیر} در پارامترهای متنی کار می‌کند.

## تریگرها

- **هدفون وصل‌شد در** (`headset_plugged`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: هدفون وصل‌شد در. با این تنظیمش کنید: پارامتر لازم نیست.
- **هدفون جداشد** (`headset_unplugged`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: هدفون جداشد. تنظیم: پارامتر لازم نیست.
- **دستگاه تکان‌خورد** (`shake`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: دستگاه تکان‌خورد. پارامتر: اختیاری: قدرت آستانه, مثلاً 18 (پیش‌فرض).
- **نور بالای لوکس** (`light_above`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: نور بالای لوکس. با این تنظیمش کنید: لوکس, مثلاً 100.
- **نور پایین لوکس** (`light_below`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: نور پایین لوکس. با این تنظیمش کنید: لوکس, مثلاً 100.
- **مجاورت نزدیک** (`proximity_near`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: مجاورت نزدیک. تنظیم: پارامتر لازم نیست.
- **مجاورت دور** (`proximity_far`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: مجاورت دور. پارامتر: پارامتر لازم نیست.
- **چرخاندن رو بالا** (`flip_face_up`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: چرخاندن رو بالا. تنظیم: پارامتر لازم نیست.
- **چرخاندن رو پایین** (`flip_face_down`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: چرخاندن رو پایین. با این تنظیمش کنید: پارامتر لازم نیست.
- **جهت عمودی** (`orientation_portrait`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: جهت عمودی. با این تنظیمش کنید: پارامتر لازم نیست.
- **جهت افقی** (`orientation_landscape`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: جهت افقی. با این تنظیمش کنید: پارامتر لازم نیست.
- **حسگر آستانه** (`sensor_threshold`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: حسگر آستانه. تنظیم: حسگر|بالای|مقدار یا حسگر|پایین|مقدار یا حسگر|range|min|max; اختیاری |componentIndex (حسگر: نور, مجاورت, accelerometer, gyroscope, magnetic, pressure, humidity, دما, step, gravity, rotation, یا نوع شماره).
- **تغییر زاویه تاشو** (`fold_angle_changed`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: تغییر زاویه تاشو. پارامتر: اختیاری: درجه آستانه crossing, مثلاً 90.
- **تشخیص فعالیت** (`activity_recognition_changed`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: تشخیص فعالیت. پارامتر: still, walking, driving, یا خالی (accelerometer heuristic, no پخش سرویس‌ها).
- **تشخیص احتمالی خواب** (`sleep_detected`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: تشخیص احتمالی خواب. پارامتر: دقیقه still با صفحه خاموش, مثلاً 60 (heuristic).

## محدودیت‌ها

- **مقایسه نور محیط** (`light_level`) — ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: مقایسه نور محیط. تنظیم: op|لوکس, مثلاً >|100 (one-shot حسگر خواندن).
- **نزدیک/دور حسگر مجاورت** (`proximity_state`) — ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: نزدیک/دور حسگر مجاورت. تنظیم: نزدیک یا دور (one-shot حسگر خواندن).
- **مقایسه مقدار حسگر** (`sensor_value`) — ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: مقایسه مقدار حسگر. تنظیم: حسگر|op|مقدار, اختیاری |componentIndex.
- **جهت دستگاه** (`device_orientation_is`) — محدودیت — جلوی ماکرو را می‌گیرد مگر این برقرار باشد: جهت دستگاه. با این تنظیمش کنید: رو_بالا, رو_پایین, عمودی, افقی.
- **مقایسه زاویه تاشو** (`fold_angle_is`) — ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: مقایسه زاویه تاشو. تنظیم: op|درجه, مثلاً >|90 (hinge حسگر where present).
- **فعالیت فعلی** (`activity_is`) — محدودیت — جلوی ماکرو را می‌گیرد مگر این برقرار باشد: فعالیت فعلی. با این تنظیمش کنید: still, walking, driving (accelerometer heuristic).

<!-- v8 item pages -->
## صفحه راهنمای موردها

- [هدفون وصل‌شد در](items/trigger_headset_plugged.md) (`trigger_headset_plugged`)
- [هدفون جداشد](items/trigger_headset_unplugged.md) (`trigger_headset_unplugged`)
- [دستگاه تکان‌خورد](items/trigger_shake.md) (`trigger_shake`)
- [نور بالای لوکس](items/trigger_light_above.md) (`trigger_light_above`)
- [نور پایین لوکس](items/trigger_light_below.md) (`trigger_light_below`)
- [مجاورت نزدیک](items/trigger_proximity_near.md) (`trigger_proximity_near`)
- [مجاورت دور](items/trigger_proximity_far.md) (`trigger_proximity_far`)
- [چرخاندن رو بالا](items/trigger_flip_face_up.md) (`trigger_flip_face_up`)
- [چرخاندن رو پایین](items/trigger_flip_face_down.md) (`trigger_flip_face_down`)
- [جهت عمودی](items/trigger_orientation_portrait.md) (`trigger_orientation_portrait`)
- [جهت افقی](items/trigger_orientation_landscape.md) (`trigger_orientation_landscape`)
- [حسگر آستانه](items/trigger_sensor_threshold.md) (`trigger_sensor_threshold`)
- [تغییر زاویه تاشو](items/trigger_fold_angle_changed.md) (`trigger_fold_angle_changed`)
- [تشخیص فعالیت](items/trigger_activity_recognition_changed.md) (`trigger_activity_recognition_changed`)
- [تشخیص احتمالی خواب](items/trigger_sleep_detected.md) (`trigger_sleep_detected`)
- [مقایسه نور محیط](items/constraint_light_level.md) (`constraint_light_level`)
- [نزدیک/دور حسگر مجاورت](items/constraint_proximity_state.md) (`constraint_proximity_state`)
- [مقایسه مقدار حسگر](items/constraint_sensor_value.md) (`constraint_sensor_value`)
- [جهت دستگاه](items/constraint_device_orientation_is.md) (`constraint_device_orientation_is`)
- [مقایسه زاویه تاشو](items/constraint_fold_angle_is.md) (`constraint_fold_angle_is`)
- [فعالیت فعلی](items/constraint_activity_is.md) (`constraint_activity_is`)
