#!/bin/bash
set -e
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"; BT=$SDK/build-tools/34.0.0; JAR=$SDK/platforms/android-34/android.jar
export JAVA_HOME="${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}"; export PATH=$JAVA_HOME/bin:$PATH
OUT=build/sleek-installer-v3.5.0.apk
rm -rf build; mkdir -p build/classes build/gen
$BT/aapt2 compile --dir res -o build/res.zip
$BT/aapt2 link -o build/unsigned.apk -I $JAR --manifest AndroidManifest.xml build/res.zip --java build/gen
find src build/gen -name "*.java" > build/sources.txt
javac -encoding UTF-8 -source 17 -target 17 -cp $JAR -d build/classes @build/sources.txt
$BT/d8 --lib $JAR --output build $(find build/classes -name "*.class")
cd build && zip -q unsigned.apk classes.dex && cd ..
$BT/zipalign -f 4 build/unsigned.apk build/aligned.apk
[ -f debug.keystore ] || keytool -genkeypair -keystore debug.keystore -alias sir -keyalg RSA -keysize 2048 -validity 10000 -storepass android -keypass android -dname "CN=Cali,O=Sleek"
$BT/apksigner sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android --out "$OUT" build/aligned.apk
$BT/apksigner verify --verbose "$OUT"
$BT/aapt2 dump badging "$OUT" | head -8
$BT/aapt2 dump permissions "$OUT"
ls -l "$OUT"; sha256sum "$OUT"
