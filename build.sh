#!/bin/bash
# MDAuto build pipeline: aapt2 -> javac -> d8 (multidex) -> zipalign -> apksigner.
set -euo pipefail
cd "$(dirname "$0")"
ROOT=~/workspace/macrodroid-termux-merge
TOOLS=$ROOT/tools
TERMUX_SRC=$ROOT/attempt2/termux-src/termux-app
export JAVA_HOME=$TOOLS/jdk
export PATH=$TOOLS/jdk/bin:$TOOLS/android-15:$PATH

rm -rf build gen && mkdir -p build/classes build/dexdir gen
# 1. Resources (app + library overlays) + manifest
aapt2 compile --dir res -o build/res.zip
for d in libs/res-overlay/*/; do
  aapt2 compile --dir "$d/res" -o "build/$(basename "$d")-res.zip"
done
aapt2 link -o build/base.apk -I $TOOLS/android-35/android.jar \
  --manifest AndroidManifest.xml --java gen \
  --extra-packages androidx.activity:androidx.annotation.experimental:androidx.core:androidx.customview.poolingcontainer:androidx.fragment:com.bumptech.glide:androidx.lifecycle.livedata:androidx.lifecycle.livedata.core:androidx.lifecycle.runtime:androidx.lifecycle.service:androidx.lifecycle.viewmodel:androidx.lifecycle.viewmodel.savedstate:org.osmdroid.library:androidx.recyclerview:androidx.room:androidx.savedstate:androidx.sqlite.db:androidx.sqlite.db.framework:androidx.startup:androidx.tracing:androidx.work:androidx.biometric:androidx.media3.exoplayer:androidx.appcompat:androidx.cursoradapter:androidx.drawerlayout:androidx.emoji2:androidx.loader:androidx.appcompat.resources \
  build/res.zip build/*-res.zip

# 2. Java sources
find $TERMUX_SRC/terminal-emulator/src/main/java \
     $TERMUX_SRC/terminal-view/src/main/java -name '*.java' > build/sources.txt
find src gen -name '*.java' >> build/sources.txt
CP=$(ls libs/*.jar | paste -sd:)
javac -source 8 -target 8 -encoding UTF-8 \
  -cp $TOOLS/android-35/android.jar:$CP -d build/classes @build/sources.txt

# 3. Dex (multidex; exclude hand-written annotation stubs only)
find build/classes -name '*.class' ! -path 'build/classes/androidx/annotation/*' | sort > build/dex-inputs.txt
DEXJARS=$(ls libs/*.jar | grep -v annotations-13.0.jar)
d8 --lib $TOOLS/android-35/android.jar --min-api 24 --output build/dexdir @build/dex-inputs.txt $DEXJARS

# 4. Assemble
cp build/base.apk build/unsigned.apk
cd build/dexdir && zip -q ../unsigned.apk classes*.dex && cd ../..
# v43 slim debug variant: MDAUTO_SLIM_ARM64=1 keeps only the
# arm64-v8a Termux bootstrap/native lib (other-arch assets stay
# in the project untouched; a plain ./build.sh still builds the
# full multi-arch APK).
if [ "${MDAUTO_SLIM_ARM64:-0}" = "1" ]; then
  APK_NAME=MDAuto-v43-arm64.apk
  zip -q -0 build/unsigned.apk \
    assets/bootstrap-arm64-v8a.zip \
    lib/arm64-v8a/libtermux.so \
    lib/arm64-v8a/libmdauto_redirect.so \
    lib/arm64-v8a/libmdauto_jnitrace.so
else
  APK_NAME=MDAuto-v43.apk
  zip -q -0 build/unsigned.apk \
    assets/bootstrap-arm64-v8a.zip assets/bootstrap-armeabi-v7a.zip \
    assets/bootstrap-x86_64.zip assets/bootstrap-x86.zip \
    lib/arm64-v8a/libtermux.so lib/arm64-v8a/libmdauto_redirect.so \
    lib/arm64-v8a/libmdauto_jnitrace.so \
    lib/armeabi-v7a/libtermux.so \
    lib/x86_64/libtermux.so lib/x86/libtermux.so
fi
zip -q -r build/unsigned.apk assets/templates.json assets/help assets/data assets/fonts
(cd libs/pdfbox-assets && zip -q -r ../../build/unsigned.apk assets/com/tom_roush)
mkdir -p assets/tessdata
cp -f libs/tessdata/eng.traineddata libs/tessdata/fas.traineddata assets/tessdata/
zip -q build/unsigned.apk assets/tessdata/eng.traineddata assets/tessdata/fas.traineddata

# 5. Align + sign
zipalign -f -p 4 build/unsigned.apk build/aligned.apk
apksigner sign --ks mdauto.keystore --ks-pass pass:mdauto123 \
  --ks-key-alias mdauto --key-pass pass:mdauto123 \
  --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false \
  --out "build/$APK_NAME" build/aligned.apk
apksigner verify --verbose "build/$APK_NAME"
zipalign -c -p 4 "build/$APK_NAME"
mkdir -p ~/workspace/your_files
cp "build/$APK_NAME" ~/workspace/your_files/"$APK_NAME"
echo "OK build/$APK_NAME $(stat -c%s "build/$APK_NAME") bytes"
sha256sum "build/$APK_NAME"
