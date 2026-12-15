#!/bin/bash
# Build PantauCCTV APK manual (tanpa Gradle): aapt2 -> javac -> d8 -> zipalign -> apksigner
set -e
SDK=~/workspace/android-sdk
export JAVA_HOME=$SDK/jdk17
export PATH=$JAVA_HOME/bin:$PATH
APK=~/workspace/pantau-cctv-apk
BT=$SDK/build-tools/34.0.0
AJAR=$SDK/platforms/android-34/android.jar
BUILD=$APK/build
rm -rf $BUILD && mkdir -p $BUILD/gen $BUILD/classes $BUILD/dex

echo "== aapt2 compile =="
$BT/aapt2 compile --dir $APK/app/src/main/res -o $BUILD/compiled.zip

echo "== aapt2 link =="
$BT/aapt2 link -o $BUILD/base.apk \
  -I $AJAR \
  -A $APK/app/src/main/assets \
  --manifest $APK/app/src/main/AndroidManifest.xml \
  --min-sdk-version 24 --target-sdk-version 34 \
  --version-code 37 --version-name "1.36" \
  --java $BUILD/gen $BUILD/compiled.zip

echo "== javac =="
find $APK/app/src/main/java $BUILD/gen -name "*.java" > $BUILD/srcs.txt
javac -encoding UTF-8 -source 17 -target 17 -cp $AJAR -d $BUILD/classes @$BUILD/srcs.txt

echo "== d8 =="
$BT/d8 --lib $AJAR --min-api 24 --output $BUILD/dex \
  $(find $BUILD/classes -name "*.class")

echo "== tambah dex + zipalign =="
cp $BUILD/base.apk $BUILD/unaligned.apk
cd $BUILD/dex && zip -q -j $BUILD/unaligned.apk classes.dex && cd -
$BT/zipalign -f 4 $BUILD/unaligned.apk $BUILD/aligned.apk

echo "== keystore + sign =="
if [ ! -f $APK/debug.keystore ]; then
  keytool -genkeypair -keystore $APK/debug.keystore -alias pantau \
    -keyalg RSA -keysize 2048 -validity 10950 \
    -storepass android -keypass android \
    -dname "CN=PantauCCTV, OU=Pantau, O=PantauCCTV, L=Makassar, C=ID" 2>/dev/null
fi
$BT/apksigner sign --v1-signing-enabled true --v2-signing-enabled true \
  --ks $APK/debug.keystore --ks-pass pass:android \
  --key-pass pass:android --out ~/workspace/pantau-cctv.apk $BUILD/aligned.apk

echo "== verifikasi =="
$BT/apksigner verify --print-certs ~/workspace/pantau-cctv.apk | head -4
ls -lh ~/workspace/pantau-cctv.apk
