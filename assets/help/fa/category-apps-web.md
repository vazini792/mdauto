# برنامه‌ها و وب

راهنمای دسته MDAuto: 0 تریگر، 16 اکشن، 0 محدودیت. پارامترها طبق راهنمای ویرایشگرند و {متغیر} در پارامترهای متنی کار می‌کند.

## اکشن‌ها

- **بازکردن برنامه** (`open_app`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: بازکردن برنامه. با این تنظیمش کنید: نام پکیج, مثلاً com.termux.
- **بازکردن برنامه اکتیویتی** (`open_activity`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: بازکردن برنامه اکتیویتی. پارامتر: component package/class, مثلاً com.اندروید.تنظیمات/.تنظیمات.
- **بازکردن نشانی** (`open_url`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: بازکردن نشانی. با این تنظیمش کنید: https://.
- **HTTP گرفتن** (`http_get`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: HTTP گرفتن. پارامتر: https://. فیلد دوم: اختیاری: متغیر برای پاسخ body.
- **HTTP درخواست (POST/گذاشتن/...)** (`http_request`) — این گام را به‌ترتیب اجرا می‌کند: HTTP درخواست (POST/گذاشتن/...). تنظیم: https://. فیلد دوم: خط1: METHOD  خط2: var=نام (اختیاری)  then Header: مقدار خطها, blank خط, body.
- **Compose ایمیل** (`email`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: Compose ایمیل. با این تنظیمش کنید: Recipient نشانی. فیلد دوم: subject|body.
- **اشتراک‌گذاری متن** (`share_text`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: اشتراک‌گذاری متن. پارامتر: متن به اشتراک‌گذاری. فیلد دوم: اختیاری: subject.
- **اتصال بررسی** (`connectivity_check`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: اتصال بررسی. پارامتر: اختیاری: میزبان/site به reach, مثلاً www.google.com; خالی بررسیها شبکه state. فیلد دوم: متغیر برای نتیجه (پیش‌فرض اتصال).
- **UDP ارسال** (`udp_send`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: UDP ارسال. با این تنظیمش کنید: میزبان:port. فیلد دوم: پیام به ارسال.
- **MQTT انتشار** (`mqtt_publish`) — این گام را به‌ترتیب اجرا می‌کند: MQTT انتشار. تنظیم: میزبان:port|موضوع. فیلد دوم: داده; اختیاری first خط user=... pass=... then داده.
- **خانه دستیار** (`home_assistant`) — این گام را به‌ترتیب اجرا می‌کند: خانه دستیار. تنظیم: baseUrl|domain.سرویس|token. فیلد دوم: اختیاری: JSON داده.
- **مخاطب ازطریق برنامه** (`contact_via_app`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: مخاطب ازطریق برنامه. با این تنظیمش کنید: whatsapp, telegram, سیگنال, یا پیامک. فیلد دوم: شماره تلفن|اختیاری پیام.
- **اجرای میانبر** (`launch_shortcut`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: اجرای میانبر. پارامتر: میانبر id از MDAuto, یا package|میانبر id (other برنامه‌ها restricted).
- **بارگذاری فایل** (`upload_file`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: بارگذاری فایل. با این تنظیمش کنید: https://... upload نشانی. فیلد دوم: فایل مسیر; اختیاری |fieldName|متغیر.
- **متن هوش مصنوعی** (`ai_text`) — این گام را به‌ترتیب اجرا می‌کند: متن هوش مصنوعی. تنظیم: حالت|endpoint|model|apiKey-or-{var}  حالت: query, rewrite, summarise, proofread, translate:fa. فیلد دوم: ورودی متن; اختیاری آخرین خط var=نام.
- **رسانه هوش مصنوعی** (`ai_extended`) — این گام را به‌ترتیب اجرا می‌کند: رسانه هوش مصنوعی. تنظیم: حالت|endpoint|model|apiKey-or-{var}  حالت: describe_تصویر, تولید_تصویر, transcribe, summarise_ماکروها. فیلد دوم: ورودی: تصویر/صدا مسیر, prompt, یا خالی; اختیاری |متغیر یا آخرین خط var=نام.

<!-- v8 item pages -->
## صفحه راهنمای موردها

- [بازکردن برنامه](items/action_open_app.md) (`action_open_app`)
- [بازکردن برنامه اکتیویتی](items/action_open_activity.md) (`action_open_activity`)
- [بازکردن نشانی](items/action_open_url.md) (`action_open_url`)
- [HTTP گرفتن](items/action_http_get.md) (`action_http_get`)
- [HTTP درخواست (POST/گذاشتن/...)](items/action_http_request.md) (`action_http_request`)
- [Compose ایمیل](items/action_email.md) (`action_email`)
- [اشتراک‌گذاری متن](items/action_share_text.md) (`action_share_text`)
- [اتصال بررسی](items/action_connectivity_check.md) (`action_connectivity_check`)
- [UDP ارسال](items/action_udp_send.md) (`action_udp_send`)
- [MQTT انتشار](items/action_mqtt_publish.md) (`action_mqtt_publish`)
- [خانه دستیار](items/action_home_assistant.md) (`action_home_assistant`)
- [مخاطب ازطریق برنامه](items/action_contact_via_app.md) (`action_contact_via_app`)
- [اجرای میانبر](items/action_launch_shortcut.md) (`action_launch_shortcut`)
- [بارگذاری فایل](items/action_upload_file.md) (`action_upload_file`)
- [متن هوش مصنوعی](items/action_ai_text.md) (`action_ai_text`)
- [رسانه هوش مصنوعی](items/action_ai_extended.md) (`action_ai_extended`)
