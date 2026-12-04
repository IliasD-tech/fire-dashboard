#!/bin/sh
# Builds out/tvhome.apk with the Android SDK's own tools, no Gradle.
# Build approach adapted from FireFrame (MIT, github.com/dyascj/FireFrame).
set -e
cd "$(dirname "$0")"
SDK=${ANDROID_HOME:-$ANDROID_SDK_ROOT}
BTV=$(ls "$SDK/build-tools" | sort -V | tail -1); BT=$SDK/build-tools/$BTV
PLAT=android-34; [ -d "$SDK/platforms/$PLAT" ] || PLAT=$(ls "$SDK/platforms" | grep -v -e beta -e ext | sort -V | tail -1); JAR=$SDK/platforms/$PLAT/android.jar
echo "Using build-tools $BTV, $PLAT"
rm -rf out; mkdir -p out/classes out/dex
"$BT/aapt2" compile --dir res -o out/res.zip
"$BT/aapt2" link -o out/base.apk -I "$JAR" --manifest AndroidManifest.xml --min-sdk-version 22 --target-sdk-version 30 out/res.zip
javac -nowarn -Xlint:-options -encoding UTF-8 -source 1.8 -target 1.8 -bootclasspath "$JAR" -d out/classes $(find src -name "*.java")
"$BT/d8" --min-api 22 --release --lib "$JAR" --output out/dex $(find out/classes -name '*.class')
cp out/base.apk out/unsigned.apk
(cd out/dex && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 out/unsigned.apk out/aligned.apk
[ -f key.jks ] || keytool -genkeypair -keystore key.jks -storepass tvhome1 -keypass tvhome1 -alias tvhome \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=TV Home" >/dev/null 2>&1
"$BT/apksigner" sign --ks key.jks --ks-pass pass:tvhome1 --out out/tvhome.apk out/aligned.apk
echo "Built out/tvhome.apk"
