# اسکن سورس کلونینگ (DO Multiple Space)

تاریخ اسکن: 2026-12-15 — فقط گزارش؛ پروژه MDAuto دست‌کاری نشد.

## ۱) فایل دانلودشده

- منبع: https://pixeldrain.com/u/Ff4QJGFN
- مسیر محلی: `~/workspace/clone-source/download.bin`
- اندازه: 51,076,836 بایت (48.7 MiB)
- SHA256: `f8dfb1e9afd7316742ea43456503201b08eddedf78fb5f957719e8d28480d882`
- نوع واقعی: **ZIP خروجی دی‌کامپایل jadx از یک APK**، نه سورس اصلی و نه پروژه Gradle/Android Studio. هیچ `build.gradle`، `settings.gradle`، سورس Kotlin یا ماژول‌بندی اصلی وجود ندارد.
- محتوا: 45,585 ورودی، حجم بازشده 228,274,030 بایت:
  - `sources/` : ‏22,214 فایل `.java` (66.1 MB) — خروجی jadx
  - `smali/` : ‏22,456 فایل `.smali` (137.2 MB)
  - `resources/` : ‏913 فایل (5.7 MB) — مانیفست دی‌کدشده، res، assets، lib
  - `ANDROID-RECONSTRUCTION.txt` + `jadx-report.json`
- کیفیت بازسازی jadx (نسخه `1.5.6-overproduction.1`): از 113,665 متد، 90,521 تولیدشده، 15,715 منتشرنشده (inlined/synthetic)، 6,918 بدون بدنه بایت‌کد، **511 متد ناموفق**؛ 12,557 خطا و 940 هشدار. خود فایل هشدار می‌دهد Java تولیدشده معادل معنایی قطعی نیست.
- APK اصلی سه dex داشته: `classes.dex` (13,131 کلاس)، `classes2.dex` (9,008)، `classes3.dex` (فقط 8 کلاس — بخش تزریقی، پایین را ببینید).

## ۲) هویت، منشأ، دست‌کاری و لایسنس

- نام برنامه: **DO Multiple Space** (`app_name`)، پکیج `do.multiple.cloner`
- نسخه: `4.68.00.1130`، versionCode ‏46800، minSdk ‏24، targetSdk/compileSdk ‏36 (Android 16)
- سازنده طبق رشته‌ها و Terms داخل assets: **RiverStone Tech** («2019 RiverStone Tech. All rights reserved»)؛ گواهی اصلی جاسازی‌شده در کد هم به نام RiverStone Tech (2019 تا 2044) است.
- **این نسخه رسمی نیست؛ APK دست‌کاری و دوباره امضاشده است:**
  - امضاکننده فعلی (`META-INF/ANDROID.RSA`): گواهی عمومی **Android test key** ‏(CN=Android, ‏2008–2035)، نه کلید RiverStone.
  - `classes3.dex` فقط شامل `bin.mt.signature.KillerApplication` (از پروژه ApkSignatureKillerEx، لینک GitHub داخل خود کلاس) و ۷ کلاس `org.lsposed.hiddenapibypass` است.
  - `androidx.multidex.MultiDexApplication` پچ شده تا از `KillerApplication` ارث ببرد؛ این کد امضای اصلی را به برنامه جعل می‌کند (`killPM`/`killOpen`) تا بررسی امضا رد شود.
  - نتیجه: به این بیلد نمی‌شود به‌عنوان مرجع سالم اعتماد کامل کرد؛ ممکن است پچ‌های دیگری هم داشته باشد که از دی‌کامپایل دیده نمی‌شوند.
- لایسنس: **اختصاصی/بسته (proprietary)**. هیچ فایل LICENSE برای کد خود برنامه نیست؛ Terms داخل assets صریحاً حقوق مالکیت فکری را برای RiverStone Tech محفوظ می‌داند. فقط کتابخانه‌های شخص ثالث لایسنس‌های خودشان را دارند (مثلاً فایل‌های LICENSE مربوط به AndroidX در META-INF).
- رد منشأ موتور: در رشته‌های `libspc-native.so` مسیر بیلد دیده می‌شود:
  `/Users/guojia/StudioProjects/SuperClone/VirtualApp/libmultiple/...`
  یعنی موتور از خانواده **VirtualApp** (فضای مجازی/کانتینر) مشتق شده و ماژول داخلی‌اش `libmultiple` نام داشته. این استنتاج از مسیر بیلد است، نه سند لایسنس؛ وضعیت حقوقی مشتق‌بودن از داخل فایل قابل اثبات نیست.

## ۳) ساختار کد

- 499 پکیج Java/Smali. بزرگ‌ترین‌ها:
  - `io` : ‏11,576 کلاس Java (11,813 smali) — **کد خود برنامه + موتور کلونینگ + بخشی از کتابخانه‌ها، همه با نام‌های کوتاه مبهم‌شده (obfuscated)** در یک پکیج تخت. جداسازی تمیز «موتور» از «UI» از روی این خروجی ممکن نیست.
  - `ads_mobile_sdk` : ‏3,741 کلاس — SDK تبلیغات گوگل (نام پکیج هم مبهم‌سازی شده)
  - `com.google.*` : ‏2,654 (GMS، Firebase، Guava ‏707، Protobuf، Tink، Cronet ‏`org.chromium` ‏148)
  - `androidx.*` : ‏2,919 (Compose ‏1,993، DataStore ‏157، AppCompat ‏115، Lifecycle ‏69، WorkManager ‏51، Room ‏17 و…)
  - `kotlin` ‏241 + `kotlinx.coroutines` ‏401 + serialization ‏10
  - `com.polestar.*` : ‏263 کلاس با نام خوانا (بخش مبهم‌نشده) — اسکلت قابل‌مشاهده برنامه و موتور:
    - `com.polestar.domultiple` ‏(UI: ‏84 کلاس در `components/ui`، ویجت‌ها 26+9 قفل+4 درگ، db ‏4، task ‏8، گیرنده‌ها 4)
    - `com.polestar.clone` ‏(موتور: client/stub ‏25، server/am ‏16، remote ‏11، hook/base ‏6، pm/installer ‏6، accounts ‏3، vloc ‏3، job/location/vs هرکدام 1 و…)
    - `com.polestar.task.network` ‏11 (مدل‌های شبکه تسک/جایزه)، `com.polestar.ad` ‏3، `imageloader` ‏2
  - بقیه: Gson ‏84، greenDAO ‏65 (`org.greenrobot`)، Billing ‏79، Play core ‏36، OkHttp ‏16 + Okio ‏12، Retrofit فقط 1 کلاس باقی‌مانده، `mirror` ‏2 کلاس کمکی رفلکشن.
- معماری: Application اصلی `com.polestar.domultiple.PolestarApp` (از MultiDexApplication پچ‌شده) در `attachBaseContext` موتور `VirtualCore` را بالا می‌آورد. UI عمدتاً View/XML سنتی است (117 لی‌اوت) ولی Compose/Material3 هم داخل APK هست (بخش‌هایی مثل VIP احتمالاً Compose؛ از روی لی‌اوت‌ها قطعی نیست). دیتابیس کلون‌ها greenDAO است (`CloneModelDao`) و Room هم به‌عنوان وابستگی حضور دارد.
- بیلد اصلی با Gradle بوده (`app-metadata.properties`: ‏Android Gradle Plugin ‏8.10.0؛ flavour ‏`primaryPlayRelease` از نام kotlin_module دیده می‌شود) ولی هیچ‌کدام از فایل‌های بیلد در این ZIP نیست.

## ۴) مکانیزم کلونینگ (قلب کار)

فضای مجازی کامل (virtual space / container) به سبک VirtualApp، نه ساخت APK بازبسته‌بندی‌شده و نه multi-user سیستمی:

- **۱۰۰ اسلات پروسه مجازی**: پروسه‌های `:p0` تا `:p99` به‌علاوه پروسه موتور `:x`. برای هر اسلات در مانیفست از پیش ثبت شده:
  - 100 × `StubActivity.C0..C99` + ‏100 × `StubDialog.C0..C99` (اکتیویتی‌های جایگزین/استاب)
  - 100 × `StubService.S0..S99`
  - 100 × `StubCP.C0..C99` (ContentProvider استاب، authority ‏`do.multiple.cloner.virtual_stub_N`)
  - به‌علاوه `ProxyCP` در `:p100` و `BinderProvider` در `:x` برای IPC با سرور مجازی.
- **سرور مجازی داخل خود برنامه**: `clone/server` شامل مدیریت اکتیویتی (`am/ActivityStack`)، مدیریت پکیج و نصب مجازی (`pm`، پارسر پکیج `VPackage`، نصاب سشن‌محور)، حساب‌های مجازی (`accounts/VAccount`)، JobScheduler مجازی، مکان مجازی (`location/VirtualLocationService` با مدل‌های `VCell/VLocation/VWifi`) و پیکربندی VS. کاربر مجازی با `VUserHandle/VUserInfo` مدل شده.
- **هوک لایه Java**: `clone/client/hook` با انوتیشن‌های `@Inject/@SkipInject` و پروکسی‌های سرویس سیستمی (تنها نمونه با نام خوانا: `LockSettingsStub`؛ بقیه داخل `io` مبهم‌اند). شواهد ارجاع به `IActivityManager`، `IPackageManager`، `ActivityThread`، `LoadedApk`، `Instrumentation` در کد مبهم دیده می‌شود — یعنی جایگزینی Binder/سرویس‌های فریم‌ورک و بارگذاری Application کلون داخل پروسه استاب.
- **هوک نیتیو و redirect مسیر فایل**: `libspc-native.so` ‏(973,720 بایت، فقط arm64-v8a) با `NativeEngine`:
  - متدهای نیتیو: `nativeHook`، `nativeHookNative`، `nativeRedirect`، `nativeReadOnly`، `nativeWhiteList`، `nativeGetRedirectedPath`، `nativeGetDeclaredField/Method` (دور زدن محدودیت hidden API)، `nativeMark`، `nativeCheck`.
  - نمادها: `A64HookFunction/MSHookFunction` (inline hook ‏ARM64)، `IOUniformer::redirect/readOnly/whiteList/query/restore`، هوک `open/openat/stat/access/mkdirat/unlinkat/renameat/readlinkat/execve/dlopen` و جایگزینی متدهای `java.io.UnixFileSystem`؛ رشته‌های تشخیصی برای API 37 و «Android 10 Qualcomm» نشان می‌دهد موتور برای نسخه‌های جدید اندروید به‌روز نگه داشته شده.
  - همچنین جایگزینی `AudioRecord/MediaRecorder` نیتیو و بررسی امضا (`check_signature_sha1`) در نمادها دیده می‌شود.
- **حساب و انتخاب‌گر**: اکتیویتی‌های استاب `VirtualAccountChooserActivity`، `ChooseAccountTypeActivity`، `ChooserActivity/ResolverActivity` (انتخاب‌گر Intent داخل فضای مجازی)، `RequestPermissionActivity` (مجوزهای کلون)، `StubPendingActivity/Service/Receiver` (PendingIntent مجازی)، `DaemonService` (زنده نگه‌داشتن برای دریافت پیام کلون‌ها)، `ExternalActivityResultService`، `ShortcutHandleActivity`.
- پشتیبانی Google Play Services داخل کلون (حالت Lite برای خاموش‌کردنش)، `DelegateApplication64Bit` و رشته «64Bit support plugin» برای کلون‌های ۶۴بیتی، `Oat` helper برای بهینه‌سازی dex کلون.

## ۵) کامپوننت‌های مانیفست

- 233 اکتیویتی (200 استاب اسلات + 20 اکتیویتی UI خود برنامه + 8 استاب عمومی `:x` + 5 کتابخانه‌ای)، 116 سرویس (100 استاب + AppMonitorService + ‏Daemon/StubPending/StubJob/ExternalActivityResult + کتابخانه‌ای)، 16 گیرنده (Crash/Refer/Wake/PackageChange + StubPending + کتابخانه‌ای)، 104 پرووایدر (100 استاب + ProxyCP + BinderProvider + Firebase/Startup).
- اکتیویتی‌های UI: Splash، Home، AddClone، Shortcut، Notification، Settings، CustomizeSetting، CustomizeIcon، LockSettings، LockPasswordSetting، AppLock، Vip، Faq، Feedback، About، WebView، AppLoading، CloneLaunchFailure و ۲ اکتیویتی تبلیغاتی.
- Application: ‏`largeHeap`، ‏`requestLegacyExternalStorage` و `preserveLegacyExternalStorage`، ‏`extractNativeLibs=false`، ‏`supportsRtl=true`.
- **200 مجوز** درخواست شده — عملاً «همه مجوزهای ممکن» تا کلون‌ها هر مجوزی خواستند پوشش داده شود: شامل مجوزهای خطرناک/سیستمی مثل `QUERY_ALL_PACKAGES`، `PACKAGE_USAGE_STATS`، `SYSTEM_ALERT_WINDOW`، `READ_LOGS`، `MOUNT_UNMOUNT_FILESYSTEMS`، `CLEAR_APP_USER_DATA`، حساب‌ها (`AUTHENTICATE_ACCOUNTS` و ده‌ها مجوز `GOOGLE_AUTH.*`)، لانچرها و badge ده‌ها برند (Samsung/Huawei/Oppo/HTC/Sony و…)، پیام‌رسانی/تماس/تقویم/مخاطب/مکان/دوربین/میکروفون/بلوتوث/NFC و… تنها مجوز تعریف‌شده خود برنامه `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` ‏(signature) است. 4 uses-feature اختیاری (camera/telephony/wifi/autofocus).

## ۶) قابلیت‌ها و UI (از رشته‌ها، لی‌اوت‌ها و کلاس‌ها)

- صفحه اصلی: گرید کلون‌ها با درگ‌وجابه‌جایی (DragController/DragLayer)، انیمیشن حذف (ExplosionField)، نوار عملکرد باریک (narrow function bar/card)، بنر/تبلیغ بومی، «DO Booster» در رشته‌ها.
- افزودن کلون: دو بخش «Hot Cloned» (لیست پیکربندی‌شده از راه دور؛ در Remote Config پیش‌فرض نام‌هایی مثل WhatsApp/Instagram/Facebook/Messenger/LINE و… هست) و «More Supported»، انتخاب چندتایی و ساخت دسته‌ای («Creating Clones…»)، جست‌وجو.
- محدودیت کلون در نسخه رایگان: آستانه پیش‌فرض Remote Config ‏`conf_clone_limit_threshold=6` با راهبرد soft paywall؛ کلون اضافه با ویدیوی جایزه‌ای یا VIP («Unlimited clones»). این اعداد پیکربندی پیش‌فرض‌اند و از سرور قابل تغییرند.
- سفارشی‌سازی هر کلون (`CustomizeAppData`): برچسب دلخواه (پیش‌فرض «نام+»)، آیکن با تنظیم Hue/Saturation/Lightness و نشان (badge) روشن/خاموش، اعلان روشن/خاموش به‌ازای هر کلون، قفل به‌ازای هر کلون — ذخیره در SharedPreferences جداگانه هر اسلات.
- تنظیمات (از `settings_activity_layout`): حذف تبلیغات/VIP، اعلان کلون‌ها (کلی + به‌ازای هر اپ + لینک تنظیمات سیستم)، Privacy Locker، Customization، Shortcut (افزودن خودکار میانبر هنگام کلون)، Quick Switch (تعویض سریع از نوار اعلان)، Lite Mode (خاموش‌کردن GMS داخل کلون برای مصرف کمتر)، Rate Us، About.
- Privacy Locker: الگوی قفل (LockPatternView، حداقل ۴ نقطه)، اثر انگشت، فاصله قفل مجدد (Re-Lock Interval)، فعال‌سازی به‌ازای هر اپ، بازیابی رمز با مخاطب.
- اعلان‌ها: فوروارد اعلان کلون‌ها، Quick Switch notification، Daemon برای دریافت پیام در پس‌زمینه («Receiving messages for clones»).
- میانبر لانچر برای هر کلون، صفحه خطای اجرای کلون (Retry/Feedback/Back to home)، FAQ ‏۷ سؤال، Feedback داخلی، WebView، بررسی به‌روزرسانی، اشتراک VIP (ماهانه/۳ماهه/سالانه/مادام‌العمر، تریال) با Play Billing، تبلیغات گسترده (AdMob/Ads SDK گوگل، rewarded، interstitial، native) و Firebase (Analytics/Crashlytics/Remote Config/Messaging).
- زبان‌ها: 380 رشته پیش‌فرض (شامل رشته‌های کتابخانه‌ها)؛ حدود ۷۰ پوشه `values-*`؛ ترجمه نسبتاً کامل (~300+ رشته) برای ar/de/es/fr/it/ja/ko/ms/pt/ru/th/tr/vi/zh و…؛ فارسی (`values-fa`) فقط 147 رشته دارد (پوشش ناقص، عمدتاً رشته‌های کتابخانه‌ای). RTL پشتیبانی می‌شود.

## ۷) کتابخانه‌ها (نسخه دقیق فقط جایی که داخل فایل هست)

- Kotlin + Coroutines + Serialization، Jetpack Compose/Material3، AndroidX (AppCompat, Lifecycle, WorkManager, Room, DataStore, RecyclerView, Browser, WebKit, Window, Emoji2, ProfileInstaller, Multidex…) — 58 فایل `kotlin_module` در META-INF؛ **نسخه دقیق بیشترشان از داخل APK قابل خواندن نیست** (فایل versions وجود ندارد) و حدس زده نمی‌شود.
- Google: GMS/Measurement، Firebase (Common/Config/Crashlytics/Installations)، Play Billing (متا‌دیتای نسخه در مانیفست هست ولی مقدارش در خروجی عددی نیست)، Play Core، Cronet، Guava، Protobuf، Tink، Consent SDK.
- شخص ثالث: Gson، OkHttp/Okio، greenDAO، HiddenApiBypass ‏(LSPosed، فقط در بخش تزریقی)، facebook `fbjni` داخل موتور نیتیو (از مسیرها و نمادها).
- نیتیو: فقط `arm64-v8a` — ‏`libspc-native.so` ‏(موتور، 974KB) + ۵ کتابخانه Crashlytics + `libandroidx.graphics.path.so`. هیچ نسخه 32بیتی/x86 نیست؛ روی دستگاه/امولاتور غیر arm64 موتور کار نمی‌کند.
- Assets: فقط `privacy_policy.html`، `term_of_service.html` و baseline profile ‏(`dexopt/baseline.prof`). هیچ مدل/دیتای دیگری نیست.

## ۸) چه چیزی اختصاصی است و چه چیزی را می‌شود با کد خودمان ساخت

- اختصاصی و غیرقابل کپی: کل کد `com.polestar.*` و بخش مبهم `io.*`، موتور نیتیو `libspc-native.so`، آیکن‌ها/متن‌ها/لی‌اوت‌ها، پیکربندی‌های Remote Config و کلیدهای Firebase/تبلیغات داخل برنامه. استفاده مستقیم از این‌ها در MDAuto یعنی کپی محصول دیگری و علاوه بر آن، این بیلد دست‌کاری‌شده و امضاشکسته است.
- قابل پیاده‌سازی با کد خودمان (ایده/معماری، نه کد): الگوی کلی فضای مجازی — استاب‌های ازپیش‌ثبت‌شده در مانیفست، پروسه به‌ازای اسلات، سرور مجازی IPC، redirect مسیر داده، هوک سرویس‌های فریم‌ورک — و همه قابلیت‌های سطح UI (گرید کلون، سفارشی‌سازی آیکن/برچسب، قفل الگویی، اعلان به‌ازای اپ، میانبر، Quick Switch). کتابخانه‌های متن‌بازش (AndroidX/Kotlin/Gson/OkHttp/greenDAO/HiddenApiBypass) را می‌شود از منبع رسمی گرفت.
- واقعیت مقیاس: موتور این برنامه حاصل سال‌ها کار و نگهداری مداوم برای هر نسخه اندروید است (شواهد API 37 و Qualcomm در نیتیو). بازنویسی معادل از صفر، پروژه‌ای چندماهه با شکنندگی بالا در برابر به‌روزرسانی اندروید و برنامه‌های مقصد (بانکی/پیام‌رسان با تشخیص محیط مجازی) است؛ نسخه «کوچک و سریع» آن وجود ندارد.

## ۹) امکان‌پذیری در بیلد دستی MDAuto ‏(aapt2/javac/d8 بدون Gradle)

- بخش UI جاوایی (گرید، تنظیمات، قفل، سفارشی‌سازی) با javac دستی شدنی است، به شرط آوردن jarهای لازم (AndroidX و… استخراج از AAR) و تولید R با aapt2؛ ولی Compose/Kotlin با javac خالی کامپایل نمی‌شود (kotlinc و کامپایلر Compose لازم است) — پس یا UI کلونینگ کاملاً Java/View نوشته شود یا زنجیره بیلد گسترش یابد.
- مانیفست با صدها استاب (`:p0..:p99`) را می‌شود با اسکریپت تولید کرد و aapt2 قبولش می‌کند؛ multidex و d8 هم با حجم کد بالا شدنی است ولی زمان و حافظه بیلد دستی زیاد می‌شود.
- موتور نیتیو به NDK و کامپایل C/C++ جدا نیاز دارد و خروجی `.so` باید داخل APK گذاشته شود؛ در بیلد فعلی MDAuto چنین مرحله‌ای نیست. فقط arm64 بودن یعنی روی گوشی‌های 32بیتی کلونینگ کار نمی‌کند.
- ناسازگاری مهم: MDAuto ‏targetSdk ‏28 است (به‌خاطر ترمینال) ولی این موتور targetSdk ‏36/minSdk ‏24 است و رفتارهایش (مجوزها، foreground service، hidden API، redirect فایل) به target و نسخه اندروید حساس‌اند؛ انتقال ایده به target ‏28 رفتار متفاوتی می‌دهد و باید روی دستگاه واقعی تست شود، از روی این اسکن قابل تضمین نیست.
- مجوزهای ۲۰۰تایی این برنامه را نباید عیناً به MDAuto آورد؛ برای انتشار (به‌خصوص Play) هرکدام توجیه می‌خواهد و بیشترشان فقط برای پوشش کلون‌ها هستند.

## ۱۰) محدودیت‌های صادقانه این اسکن

- برنامه اجرا یا روی دستگاه تست نشد؛ همه نتیجه‌ها از مانیفست، منابع، رشته‌ها، نام کلاس‌ها و نمادهای نیتیو است.
- چون کد اصلی مبهم‌سازی شده و در `io.*` ادغام است، فهرست دقیق پروکسی‌های هوک، منطق دقیق محدودیت کلون و جزئیات UI داخل کد (مثل نوار عملکرد صفحه اصلی) از این خروجی به‌طور کامل قابل بازیابی نیست؛ 511 متد هم اصلاً بازسازی نشده‌اند.
- نسخه دقیق بیشتر کتابخانه‌ها داخل فایل ثبت نشده و گزارش نشده تا حدس زده نشود.
- این بیلد دست‌کاری‌شده است (امضای تست + SignatureKiller)؛ ممکن است با نسخه رسمی فروشگاه تفاوت‌هایی داشته باشد.
