# MDAuto v8 — libraries report

Scope delivered: `libs/` (39 new jars + `res-overlay/` + `tessdata/` +
`V8-MANIFEST-SNIPPET.xml`), `src/com/mdauto/V8Lib.java`,
`src/com/mdauto/V8Map.java`, NOTICE entries 11–18. No other files touched.
Every artifact below was downloaded from Maven Central / Google Maven and
its published `.sha1` verified before extraction (AARs: `classes.jar` →
`libs/<name>-<version>.jar`, `res/` + `AndroidManifest.xml` →
`libs/res-overlay/<name>/`, both unmodified). No new native libraries:
**native libs per ABI = none** (all additions are pure Java; the only
`.so` files in the APK remain the existing `libtermux.so` × 4 ABIs).

## Libraries wired (each called from V8Lib/V8Map — no unused jars)

| Library | Version | Licence | Jar size | Feature in V8Lib/V8Map |
|---|---|---|---|---|
| Rhino (`org.mozilla:rhino`) | 1.7.15 | MPL-2.0 | 1,407,735 | `evalJs`/`checkJs`: ES6 interpreted JS, MDAuto variables in scope (typed), changed globals written back via `Vars.set`, `mdauto` bridge (getVar/setVar/magic/log/toast/shell/runMacro/now), `print()`, instruction-count deadline |
| Bouncy Castle (`bcprov-jdk18on`) | 1.78.1 | BC licence (MIT-style) | 8,324,412 | `hashHex` (SHA-256/512, SHA3-256/512), `hmacSha256Hex`, `bcryptHash/Check`, `aesGcmEncrypt/Decrypt` (AES-256-GCM + PBKDF2-HMAC-SHA256 120k, self-describing Base64 blob), `rsaGenerateKeyPair/Encrypt/Decrypt` (OAEP-SHA256), `rsaSign/Verify` (PSS-SHA256), `ed25519GenerateKeyPair/Sign/Verify`, `randomHex`, guarded `registerBcProvider()` |
| osmdroid (`osmdroid-android`) | 6.1.18 | Apache-2.0 | 552,688 + 73 res files | `V8Map` activity: OSM tile map, tap/long-press to pick, marker, geofence circle, my-location; statics `makeMapView/addGeofenceCircle/addTrack/distanceM` |
| Glide (+gifdecoder, disklrucache) | 4.16.0 | BSD/MIT/Apache-2.0 | 784,201 + 18,582 + 19,977 | `loadImage` (URL/file/content, disk cache, centre-crop), `fetchBitmap` (wallpaper), `preloadImage`, `clearImageCaches` |
| AndroidX RecyclerView | 1.3.2 | Apache-2.0 | 419,008 | `MacroAdapter`, `makeMacroList` |
| AndroidX core | 1.12.0 | Apache-2.0 | 1,323,431 | `notifyCompat` (NotificationCompat + channel); also Glide/RecyclerView/WorkManager dependency |
| AndroidX exifinterface | 1.3.7 | Apache-2.0 | 64,486 | `exifSummary` (datetime, GPS, make/model) |
| AndroidX WorkManager (`work-runtime`) | 2.9.0 | Apache-2.0 | 683,276 | `PruneWorker`, `MacroRunWorker`, `schedulePeriodicPrune`, `scheduleMacroRun` (delay/network/charging constraints), `cancelScheduledWork` |
| Framework SQLite (no library) | — | — | — | `V8Lib.Db`: `macros`/`run_log`/`vars` tables with indexes, `syncMacros`, indexed `queryMacros` search, `addLog/queryLog/pruneLog`, var get/set, `stats` |
| Tesseract `tessdata_fast` eng+fas | main | Apache-2.0 | 4,544,588 total | `installTessdata`, `tesseractBinary`, `ocrImage` (runs `$PREFIX/bin/tesseract`, `--tessdata-dir`, eng/fas/eng+fas) |

Transitive runtime jars (not called directly, required by the above;
all Apache-2.0, SHA-1 verified): androidx-activity 1.8.2,
annotation 1.7.0 (`annotation-jvm` artifact), annotation-experimental
1.3.1, collection 1.3.0 (`collection-jvm`), concurrent-futures 1.1.0,
customview 1.1.0, customview-poolingcontainer 1.0.0, fragment 1.6.2,
lifecycle-{common,runtime,viewmodel,viewmodel-savedstate,livedata,
livedata-core,service} 2.6.2, resourceinspection-annotation 1.0.1,
room-{runtime,common} 2.6.1, savedstate 1.2.1, sqlite{,-framework}
2.4.0, startup-runtime 1.1.1, tracing 1.1.0, vectordrawable{,-animated}
1.1.0, versionedparcelable 1.1.1, kotlinx-coroutines-{android,core-jvm}
1.7.3, listenablefuture 1.0. Room/SQLite AndroidX jars are present only
because WorkManager depends on them; MDAuto's own DB uses framework
SQLite because Room needs annotation processing, which the manual
pipeline cannot run (see below).

## Build integration (integrator: exact changes to build.sh)

1. **Resources.** Compile each overlay dir and link with
   `--extra-packages` so every library `R` class is generated (extracted
   `classes.jar`s contain no `R.class`; bytecode references e.g.
   `org/osmdroid/library/R$drawable`, `com/bumptech/glide/R$id`):
   ```bash
   aapt2 compile --dir res -o build/res.zip
   for d in libs/res-overlay/*/; do
     aapt2 compile --dir "$d/res" -o "build/$(basename $d)-res.zip"
   done
   aapt2 link -o build/base.apk -I $TOOLS/android-35/android.jar \
     --manifest AndroidManifest.xml --java gen \
     --extra-packages androidx.activity:androidx.annotation.experimental:androidx.core:androidx.customview.poolingcontainer:androidx.fragment:com.bumptech.glide:androidx.lifecycle.livedata:androidx.lifecycle.livedata.core:androidx.lifecycle.runtime:androidx.lifecycle.service:androidx.lifecycle.viewmodel:androidx.lifecycle.viewmodel.savedstate:org.osmdroid.library:androidx.recyclerview:androidx.room:androidx.savedstate:androidx.sqlite.db:androidx.sqlite.db.framework:androidx.startup:androidx.tracing:androidx.work \
     build/res.zip build/*-res.zip
   ```
   Verified: this link succeeds against the current `res/` + manifest
   (21 overlay dirs, 287 files, base.apk 5.7 MB) and generates all 21
   library `R.java` files under `gen/`.
2. **javac classpath** = existing list **plus every new jar**:
   `libs/rhino-1.7.15.jar:libs/bcprov-jdk18on-1.78.1.jar:libs/osmdroid-android-6.1.18.jar:libs/glide-4.16.0.jar:libs/glide-gifdecoder-4.16.0.jar:libs/glide-disklrucache-4.16.0.jar:libs/recyclerview-1.3.2.jar:libs/work-runtime-2.9.0.jar:` + all `libs/androidx-*.jar` + `libs/kotlinx-coroutines-android-1.7.3.jar:libs/kotlinx-coroutines-core-jvm-1.7.3.jar:libs/listenablefuture-1.0.jar`.
   (i.e. `$(ls libs/*.jar | paste -sd: -)` works; keep
   `annotations-13.0.jar` compile-only as today.)
3. **Dex inputs** = compiled classes + the same jar list **except**
   `annotations-13.0.jar`. Two changes vs v7:
   - The v7 exclusion `! -path 'build/classes/androidx/*'` must narrow to
     `! -path 'build/classes/androidx/annotation/*'` (the hand-written
     stubs in `src/androidx/annotation/`, now duplicated by the real
     annotation jar) — otherwise the generated AndroidX `R` classes are
     dropped and Glide/RecyclerView/WorkManager crash with
     `NoClassDefFoundError: androidx/.../R`. (Or delete the 3 stub files.)
   - Output is now **multidex**: `d8 --output build/dexdir ...` produced
     `classes.dex` 3.9 MB + `classes2.dex` 12 MB + `classes3.dex` 1.9 MB
     in my test. Zip **all** `build/dexdir/classes*.dex` into the APK
     (minSdk 24 = native multidex, no support library needed).
4. **Assets**: add `assets/tessdata/eng.traineddata` and
   `assets/tessdata/fas.traineddata` to the APK zip step, sourced from
   `libs/tessdata/` (e.g. `cd libs && zip ../build/unsigned.apk
   tessdata/eng.traineddata tessdata/fas.traineddata` then rename the
   entries to `assets/tessdata/...`, or copy into `assets/tessdata/`
   first). `V8Lib.installTessdata` reads them from `assets/tessdata/`.
5. **Manifest**: paste `libs/V8-MANIFEST-SNIPPET.xml` inside
   `<application>` (V8Map activity, WorkManager services/receivers,
   `androidx.startup.InitializationProvider` with
   `com.mdauto.androidx-startup` authority + WorkManagerInitializer
   meta-data, Room `MultiInstanceInvalidationService`). No new
   permissions needed (WAKE_LOCK / ACCESS_NETWORK_STATE /
   RECEIVE_BOOT_COMPLETED / FOREGROUND_SERVICE / INTERNET already
   declared). Verified: aapt2 link with the snippet inserted succeeds.
6. **APK size impact**: dex ≈ +15 MB (BC is the bulk), res overlay
   ≈ +0.5 MB, tessdata +4.5 MB. No new `.so` for any ABI.

## Verification performed

- SHA-1 of every downloaded artifact matched the published checksum
  (Rhino `39e53f8e…`, BC `39e9e453…`, osmdroid AAR `6565c233…`, Glide
  AAR `b9613dcb…`, RecyclerView `e1d76099…`, WorkManager `f8ad8e56…`,
  etc.; tessdata SHA-256 in NOTICE entry 18).
- `javac -source 8 -target 8` of `V8Lib.java` + `V8Map.java` against
  android.jar + all `libs/*.jar`: **clean** (4 benign warnings).
- Full-pipeline simulation in /tmp: all app sources + Termux sources +
  generated R (86 files, 646 classes) compile clean; `d8 --min-api 24`
  over classes + all jars succeeds, 3 dex files, no missing-class
  warnings. Duplicate-class scan across all jars: 11,935 classes, 0 dups.
- Desktop JVM smoke test with the shipped jars: Rhino ES6 arrow
  functions/template literals evaluate (`sum=12`); BC AES-256-GCM +
  PBKDF2 encrypt/decrypt round-trips.
- Not verified: on-device runtime (no device here). Known runtime risks
  below.

## Evaluated and rejected, with evidence

- **ML Kit text recognition 16.0.1 + barcode scanning 17.3.0** —
  downloaded and inspected, **not bundled**: ML Kit is proprietary
  Google software, violating the open-source-only rule. It is also
  heavy in this pipeline: the two AARs alone are 1.38 MB + 9.90 MB
  (barcode: `libbarhopper_v3.so` 4.9/3.2/6.1/5.9 MB for
  arm64/armeabi-v7a/x86/x86_64 + 3 `.tflite` models; text: 21 model
  assets), and the transitive closure is ~20 more artifacts including
  `text-recognition-bundled-common` (17.96 MB native AAR),
  play-services-{base,basement,tasks,mlkit-*}, mlkit
  {common,vision-common,vision-interfaces,barcode-scanning-common},
  Firebase components/encoders and Google datatransport telemetry, plus
  appcompat — each needing manifest merging. OCR is instead covered by
  Tesseract data (eng+fas) + terminal binary; barcode/QR remains the
  existing ZXing. Note the bundled Latin OCR model would not read
  Persian anyway; tessdata `fas` does.
- **AppCompat 1.6.1 / Material 1.11.0** — downloaded (1.14 MB / 2.29 MB
  AARs; 415 / 533 res files; classes.jar 765 KB / 1.86 MB) but **not
  bundled**: `aapt2 link` of app res + appcompat res + material res
  fails in the manual pipeline —
  `error: resource 'styleable/SearchView' has a conflicting value`
  (material `values.xml:8195` vs appcompat `values.xml:2615`); AGP's
  resource merger normally resolves this. Their POM closure is also
  15–20 artifacts (emoji2, drawerlayout, cardview, coordinatorlayout,
  constraintlayout, transition, viewpager2, …) and AppCompat widgets
  require `Theme.AppCompat` + `AppCompatActivity`, which the app does
  not use. RecyclerView/core/fragment/lifecycle (above) are the
  AndroidX subset that actually compiles and links here.
- **Room for MDAuto's own DB** — Room runtime is in libs only as a
  WorkManager dependency. Using Room directly needs its annotation
  processor to generate `*_Impl` classes; the manual javac pipeline has
  no annotation-processing step configured, so `V8Lib.Db` uses framework
  `SQLiteOpenHelper` instead (real indexes/transactions, no codegen).

## Gotchas found (already handled / flagged)

- `androidx.annotation:annotation:1.7.0` and
  `androidx.collection:collection:1.3.0` plain jars are Kotlin
  multiplatform metadata with **zero classes**; the `-jvm` artifacts
  (`annotation-jvm`, `collection-jvm`) are the real jars and are what
  sits in `libs/` under the plain names.
- Glide without annotation processing: no `GlideApp`/`GeneratedAppGlideModule`;
  `Glide.with(Context)` initialises with defaults (one log warning).
  Fine for our use; do not reference `GlideApp`.
- Bouncy Castle on Android: the platform ships a stripped BC provider
  under the same `org.bouncycastle.*` packages, so JCE provider
  registration can be shadowed — hence all crypto uses the lightweight
  API directly, and `registerBcProvider()` is guarded/optional.
- Rhino must stay interpreted (`setOptimizationLevel(-1)`): Android
  cannot define Rhino's compiled classes. ES6 via `VERSION_ES6`.
- WorkManager's `WorkDatabase_Impl` etc. are prebuilt inside its AAR
  (no codegen needed), but it will not initialise until the manifest
  snippet (step 5) is merged; `WorkManager.getInstance` throws before
  that.
- osmdroid tile downloads need the user agent set in
  `V8Map.initOsmdroid` (OSM tile policy) and INTERNET (already declared).
