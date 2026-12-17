# رسانه

راهنمای دسته MDAuto: 4 تریگر، 7 اکشن، 0 محدودیت. پارامترها طبق راهنمای ویرایشگرند و {متغیر} در پارامترهای متنی کار می‌کند.

## تریگرها

- **پخش/توقف موسیقی** (`music_playing_changed`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: پخش/توقف موسیقی. تنظیم: درحال‌پخش, مکث, یا خالی (media sessions need اعلان access).
- **تغییر قطعه رسانه‌ای** (`media_track_changed`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: تغییر قطعه رسانه‌ای. پارامتر: اختیاری: title/artist شامل (نیاز به اعلان access).
- **فشردن دکمه رسانه** (`media_button_pressed`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: فشردن دکمه رسانه. با این تنظیمش کنید: اختیاری: پخش, مکث, بعدی, قبلی, توقف (own media session; may گرفتن دکمه‌ها از players).
- **تغییر پخش Spotify** (`spotify_playback_changed`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: تغییر پخش Spotify. پارامتر: درحال‌پخش, مکث, قطعه, یا خالی (Spotify broadcasts).

## اکشن‌ها

- **ضبط صدا** (`record_audio`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: ضبط صدا. با این تنظیمش کنید: ثانیه, مثلاً 10. فیلد دوم: اختیاری: خروجی فایل مسیر.
- **گرفتن عکس (دوربین برنامه)** (`take_photo`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: گرفتن عکس (دوربین برنامه). پارامتر: بدون پارامتر; بازکردنها دوربین برنامه به confirm.
- **پخش صدا** (`play_sound`) — این گام را به‌ترتیب اجرا می‌کند: پخش صدا. تنظیم: زنگ‌خور, اعلان, هشدار, bundled tone (chime_soft, chime_bright, bell_gentle, هشدار_rise, هشدار_pulse, notify_pop, notify_two_tone, success, warning, morning, tick, done), یا صدا فایل مسیر.
- **Media پخش/مکث/بعدی/قبلی** (`media_control`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: Media پخش/مکث/بعدی/قبلی. پارامتر: پخش, مکث, تغییر, بعدی, قبلی, توقف.
- **بازکردن آخرین عکس** (`open_last_photo`) — این گام را به‌ترتیب اجرا می‌کند: بازکردن آخرین عکس. تنظیم: اختیاری: نام پکیج از viewer برنامه.
- **ضبط ویدیو** (`record_video`) — این گام را به‌ترتیب اجرا می‌کند: ضبط ویدیو. تنظیم: اختیاری: max ثانیه, مثلاً 10. فیلد دوم: اختیاری: متغیر برای نتیجه.
- **خواندن QR/بارکد** (`read_qr`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: خواندن QR/بارکد. پارامتر: متغیر برای نتیجه (پیش‌فرض qr_متن). فیلد دوم: اختیاری: تصویر مسیر به decode instead از scanning.

<!-- v8 item pages -->
## صفحه راهنمای موردها

- [پخش/توقف موسیقی](items/trigger_music_playing_changed.md) (`trigger_music_playing_changed`)
- [تغییر قطعه رسانه‌ای](items/trigger_media_track_changed.md) (`trigger_media_track_changed`)
- [فشردن دکمه رسانه](items/trigger_media_button_pressed.md) (`trigger_media_button_pressed`)
- [تغییر پخش Spotify](items/trigger_spotify_playback_changed.md) (`trigger_spotify_playback_changed`)
- [ضبط صدا](items/action_record_audio.md) (`action_record_audio`)
- [گرفتن عکس (دوربین برنامه)](items/action_take_photo.md) (`action_take_photo`)
- [پخش صدا](items/action_play_sound.md) (`action_play_sound`)
- [Media پخش/مکث/بعدی/قبلی](items/action_media_control.md) (`action_media_control`)
- [بازکردن آخرین عکس](items/action_open_last_photo.md) (`action_open_last_photo`)
- [ضبط ویدیو](items/action_record_video.md) (`action_record_video`)
- [خواندن QR/بارکد](items/action_read_qr.md) (`action_read_qr`)
