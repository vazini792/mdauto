# MDAuto v9 — libraries report (worker 2/3)

Scope delivered: `libs/` (25 new jars + 2 res-overlays +
`pdfbox-assets/` + `V9-MANIFEST-SNIPPET.xml`),
`src/com/mdauto/V9Lib.java` (1,741 lines),
`src/com/mdauto/V9Engine.java` (678 lines, 24 new actions),
NOTICE entries 19–28, and **one minimal hook line in Engine.java**
(default case: `if (V9Engine.isV9Action(a.type)) return
V9Engine.run(ctx, m, a, vars);` before the V6 check). No res/,
assets/, manifest or other Java files touched. No MacroDroid code,
dex, native files or assets were extracted or copied; the reference
app was used only as a package-name inventory (below). Every library
was fetched from its original Maven Central / Google Maven / JitPack
source and checksum-verified (published SHA-1, except the two
JitPack-only artifacts where SHA-256 was recorded at download).
No new native libraries: all additions are pure Java; the only `.so`
files remain `libtermux.so` × 4 ABIs. Coverage/importer untouched
(354/357, 447/451 — new actions are additive ids, no existing id
changed).

## Libraries added in v9 (each wired to a real action)

| Library | Version | Source | Licence | Jar bytes | Powers in MDAuto | Same family in MacroDroid inventory? |
|---|---|---|---|---|---|---|
| PDFBox-Android (`com.tom-roush:pdfbox-android`) | 2.0.27.0 | Maven Central AAR, SHA-1 `65a2f2b1…` | Apache-2.0 | 1,756,101 + 4,634,456 assets | `pdf_create` (TTF embed for Persian), `pdf_extract_text`, `pdf_info` | No |
| JSch mwiede fork (`com.github.mwiede:jsch`) | 0.2.21 | Maven Central, SHA-1 `ac5a98df…` | Revised BSD (+JZlib BSD, jBCrypt ISC) | 544,897 | `ssh_exec` (password/key, exit+output vars) | No |
| Apache Commons Net | 3.11.1 | Maven Central, SHA-1 `f0689b01…` | Apache-2.0 | 325,395 | `ftp_transfer` upload/download/list/delete/mkdir, FTPS+passive | Partial (commons-io/codec/logging present, not commons-net) |
| Eclipse Paho MQTTv3 | 1.2.5 | Maven Central, SHA-1 `1546cfc7…` | EPL-1.0 / EDL-1.0 | 241,861 | `mqtt_publish_qos` (QoS 0–2, retained, `ssl://` TLS, auth), `mqtt_wait_message` — beyond V4 hand-rolled QoS-0 publish / V5 subscribe | No (MQTT feature exists there; library not in inventory) |
| OkHttp WebSocket | 4.12.0 (already bundled) | Maven Central (v7) | Apache-2.0 | 0 new | `websocket_send` (+reply), `websocket_listen` — Java-WebSocket not needed, OkHttp already ships WS (`okhttp3/internal/ws` also in inventory) | Yes — OkHttp |
| MPAndroidChart | 3.1.0 | JitPack AAR (not on Maven Central), SHA-256 `56cd113c…` | Apache-2.0 | 396,096 | `chart_image_pro` multi-series grouped bar/line/pie PNG (V5 own-Canvas `create_chart` remains) | Yes — `com.github.mikephil.charting` |
| OpenCSV | 5.9 | Maven Central, SHA-1 `284ea0b6…` | Apache-2.0 | 240,388 | `csv_read`, `csv_write`, `csv_to_json` (header-aware) | No |
| Commons Lang3 / BeanUtils / Collections4 / Text / Logging (OpenCSV closure) | 3.13.0 / 1.9.4 / 4.4 / 1.11.0 / 1.2 | Maven Central, SHA-1 verified | Apache-2.0 | 632,267 / 246,918 / 751,914 / 246,659 / 61,829 | Text powers `text_escape` (html/xml/java/csv/json ±un); lang3 is used by OpenCSV core classes; beanutils/collections4/logging are OpenCSV runtime deps (like Room-as-WorkManager-dep in v8) | Partial — commons-io/codec/logging in inventory |
| usb-serial-for-android | 3.7.3 | JitPack AAR (not on Maven Central), SHA-256 `1d91f76a…` | MIT | 62,388 | `usb_serial_list`, `usb_serial_send` (dynamic permission receiver, baud, reply read) | No |
| jsoup | 1.18.1 | Maven Central, SHA-1 `cb7cd991…` | MIT | 452,949 | `html_extract` (URL/file/raw HTML, CSS selector, text/html/attr) | Yes — `org.jsoup` |
| JavaMail android-mail + activation | 1.6.7 | Maven Central, SHA-1 `7b4b267c…`/`be2313e8…` | CDDL-1.1 / GPLv2+CE | 661,498 + 72,660 | `smtp_send` (SSL/STARTTLS, attachment, UTF-8 subject/body) | Yes — `javax.mail`/`com.sun.mail` (+ maildroidx wrapper there) |
| AndroidX media3 (common, exoplayer, datasource, extractor, decoder, container, database, exoplayer-hls) | 1.4.1 | Google Maven AARs, SHA-1 verified | Apache-2.0 | 3,224,666 total | `media_stream` play/pause/resume/stop/seek/speed/volume/state; HLS via reflective `HlsMediaSource` (hls module present), MP4/MP3/AAC etc. In-process player on main looper, no service | Yes — `androidx.media3.*` incl. exoplayer |
| AndroidX Palette | 1.0.0 | Google Maven, SHA-1 `4083c20d…` | Apache-2.0 | 23,184 | `image_palette` (vibrant/muted/dominant JSON + vars) | Yes — `androidx.palette` |
| AndroidX Biometric | 1.1.0 | Google Maven, SHA-1 `3d4d3a88…` | Apache-2.0 | 81,084 + res | `biometric_prompt` + `V9Lib.biometricPrompt(FragmentActivity,…)` for screens; status via BiometricManager | Yes — `androidx.biometric` |
| Own image filters (no library) | — | Original MDAuto code | — | — | `image_filter` chain: grayscale/sepia/invert/brightness/contrast/saturation/blur (separable box)/sharpen (convolution)/resize/rotate/flip/crop | n/a (OpenCV there — see excluded) |
| Own XLSX reader/writer (no library) | — | Original MDAuto code | — | — | `spreadsheet_write`/`spreadsheet_read` (.xlsx inline-string/number sheets, shared-strings read; .csv via OpenCSV) | n/a |

Already-bundled same-family libraries from earlier versions (for the
inventory comparison): AndroidX core/fragment/activity/recyclerview/
lifecycle/room/work/savedstate/sqlite/startup/tracing/exifinterface/
annotation/collection/customview/vectordrawable (v8), Glide (v8),
OkHttp+Okio (v7), Gson (v7), ZXing core (v5), Rhino (v8; inventory
also has `com.faendir.rhino_android` wrapper), osmdroid (v8),
Kotlin stdlib + coroutines (v7/v8). All from original sources,
licences in NOTICE entries 4–18.

## MacroDroid inventory libraries deliberately excluded

Inventory = package directory names in the decompile + SCAN-REPORT.md
only; nothing was copied out of that APK.

| Inventory family | Reason excluded |
|---|---|
| Ads/mediation: `com.google.ads`, `com.admob`, `ads_mobile_sdk`, `com.facebook.ads`, `com.bytedance.adsdk`, `com.inmobi`, `com.yandex.mobile.ads`, `com.monetization.ads`, `com.iab.omid`, `agency.tango` intro/ads | Proprietary ads SDKs; user instruction + no ads in MDAuto |
| Analytics/attribution: `io.appmetrica.analytics`, `com.tiktok.appevents`, `com.apm.insight`, `crashguard`, Yandex Varioqub | Proprietary analytics/telemetry |
| Firebase / Play services / ML Kit: `com.google.firebase`, `com.google.mlkit`, `com.google.android.gms` family, `androidx.credentials.playservices` | Proprietary Google binaries (ML Kit already rejected in v8 with evidence); OCR/barcode covered by Tesseract data + ZXing |
| Billing/licensing/anti-piracy: `com.android.billingclient`, `com.android.vending.licensing`, `com.github.javiersantos.piracychecker`, TikTok IAP | Play billing/licence checks not applicable to MDAuto |
| Vendor SDKs: Huawei, Samsung, Tencent Soter, Bytedance PAG/VK, GIPHY SDK | Proprietary / service-specific, no macro feature |
| Compose + Material3 + AppCompat + Navigation + Glance + DataStore + PreferenceX + FlexibleAdapter + MaterialDialogs + Landscapist/Fresco/Picasso/Lottie/Sora editor/Markwon | UI-layer libraries for the screens partition; AppCompat/Material already proven unlinkable in the manual aapt2 pipeline (v8 notes: styleable conflict, theme requirements). Glide/RecyclerView already cover image/list needs. Lottie also pulls AppCompat |
| CameraX (`androidx.camera.*`), Android Auto (`androidx.car.app`), Window, WebKit, Browser/custom-tabs, Emoji2, SlidingPane/ViewPager2/Transition/SwipeRefresh/ConstraintLayout/CoordinatorLayout/CardView/DrawerLayout | AAR+res+manifest-heavy UI/platform modules; existing camera/widget actions cover the catalog; adding them without a screen to power them would be padding. Revisit if screens worker needs one |
| OpenCV (`org.opencv`), TensorFlow Lite (`org.tensorflow.lite`), Zipline, SQLDelight, Dagger, EventBus, RxJava, Retrofit, Jackson, Guava, Protobuf, Tink, libphonenumber, NanoHTTPD (`fi.iki.elonen`), BeanShell (`bsh`), EvalEx, AltBeacon, Shizuku API, libsu, RootTools, Splitties, LeakCanary | Open-source but either native-huge (OpenCV/TFLite), duplicate an existing wired capability (Rhino JS, OkHttp/Gson, hand-rolled HTTP server, BC crypto, framework SQLite, root/Shizuku shell actions), or internal plumbing with no user-facing action (DI/EventBus/Rx). Adding them unused would be artificial padding |

## Evaluated and skipped (task list)

- **Apache POI** — rejected on size: poi 5.2.5 jar alone 2,976,945
  bytes, poi-ooxml 2,027,116, plus xmlbeans/commons-compress/
  curvesapi/commons-io closure (>8 MB jars) and Android
  incompatibilities (AWT/XML APIs). OpenCSV (240 KB) + own XLSX
  reader/writer covers spreadsheet macros instead.
- **iTextG** — AGPLv3; PDFBox-Android (Apache-2.0) chosen instead.
  PDFBox's bcpkix/bcutil deps are *not* bundled (only
  `PublicKeySecurityHandler` references them — verified by class
  scan); existing bcprov-jdk18on 1.78.1 satisfies the rest.
  Public-key-encrypted PDFs will fail with a clear error path.
- **Vosk offline speech** — skipped on size, measured: small English
  model zip 41,205,931 bytes, small Persian model 53,431,220 bytes
  (94.6 MB together, before the vosk-android native libraries per
  ABI), far over the <40 MB budget for both languages. Models are
  Apache-2.0, so this is purely size. System speech recognizer
  (`voice_input`) remains; revisit if a <40 MB fa+en pair appears.
- **Java-WebSocket** — unnecessary: OkHttp (already bundled) ships a
  WebSocket client; used directly, zero dex cost.
- **media3-ui / media3-session** — not added: no video surface or
  MediaSession service in this partition; audio/stream playback
  works in-process. Screens worker can add ui later (same AAR
  extraction pattern).

## Build integration (integrator: exact changes)

1. **Classpath/dex: no build.sh change needed** — build.sh already
   globs `libs/*.jar` for javac and d8 (excluding only
   annotations-13.0.jar). The 25 new jars are picked up automatically.
2. **Resources**: two new overlays `libs/res-overlay/media3-exoplayer/`
   (81 files) and `libs/res-overlay/biometric-1.1.0/` (96 files) are
   compiled by the existing overlay loop, but the aapt2 link
   `--extra-packages` list must gain
   `androidx.biometric:androidx.media3.exoplayer` so their `R`
   classes are generated. Verified: full compile+link simulation in
   /tmp with the extended list succeeds and generates both R.java.
3. **PDFBox assets**: copy `libs/pdfbox-assets/assets/com/tom_roush/…`
   into the APK as `assets/com/tom_roush/…` (112 files, 4,634,456
   bytes uncompressed; same pattern as tessdata). E.g. add to the
   assemble step:
   `mkdir -p assets/com && cp -r libs/pdfbox-assets/assets/com/tom_roush assets/com/ && zip -q -r build/unsigned.apk assets/com`
   (and remove `assets/com` afterwards if the tree must stay clean).
   Without these assets, standard-font PDF creation/text extraction
   of non-embedded fonts fails at runtime.
4. **Manifest**: merge `libs/V9-MANIFEST-SNIPPET.xml`
   (USE_FINGERPRINT ≤API27, optional usb.host feature). INTERNET,
   ACCESS_NETWORK_STATE, USE_BIOMETRIC already declared. No new
   components.
5. **Picker/catalog wiring** (screens/integrator): add
   `V9Engine.ACTION_IDS` to `Macro.ACTIONS` (concat like V5/V6),
   consult `V9Engine.label/labelFa/category/actionHints` in
   `Macro.actionLabel`/picker, and register `V9Engine.schema(id)`
   fields in ItemConfig (FieldSpec mirrors ItemConfig.Field:
   key/type/target/labels). Until then actions still run via the
   Engine hook (templates/import/manual JSON), they just don't
   appear in the picker. Engine action count becomes 222+24=246.
6. **Size impact**: new jars 10,022,754 bytes; d8 of new jars + V9
   classes alone = 8.7 MB dex (single-dex test; in the full
   multidex build expect roughly +8–9 MB dex over v8's 6.81 MiB).
   Res overlays +724 KB source, PDFBox assets +4.63 MB
   (compressible in APK). No new `.so` for any ABI.

## Verification performed

- SHA-1 of every Maven Central / Google Maven artifact matched the
  published checksum; JitPack artifacts' SHA-256 recorded above.
- `javac -source 8 -target 8` of V9Lib+V9Engine against android.jar
  + all `libs/*.jar` + v8 classes: **clean** (deprecation note only).
- Duplicate-class scan across all 70 jars: 17,702 classes, 0 real
  duplicates (only multi-release `module-info.class`).
- d8 `--min-api 24` over V9 classes + 25 new jars: succeeds,
  8.7 MB dex, only benign commons-logging InnerClasses infos.
- aapt2 compile of app res + all 23 overlays and link with extended
  `--extra-packages`: succeeds, both new R.java generated.
- Desktop JVM smoke test with shipped jars: OpenCSV write/read/
  header-JSON round-trip, own XLSX write (valid zip structure),
  Commons Text html/json escape+unescape, jsoup selector extraction
  — all passed.
- Not verified: on-device runtime (no device here). Known risks:
  biometric prompt needs a FragmentActivity context (macro-context
  runs report status + guidance; screens should call
  `V9Lib.biometricPrompt`), gated to API 28+ because the library's
  pre-28 dialog needs AppCompat; MPAndroidChart rendering hops to
  the main thread; media3 player is in-process (process death stops
  playback; no foreground service/notification in this partition);
  PDF standard fonts are WinAnsi (Persian PDF text needs the TTF
  font parameter); SSH host-key checking is off unless `strict` is
  passed (documented in hint); USB permission dialog waits ≤30 s.
