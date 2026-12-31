#!/bin/sh
# Builds the signed Radpa APK without Gradle/AndroidX: aapt2 -> javac -> R8 -> align -> apksigner.
# Pure framework Java, no native code. Runs on the aarch64 sandbox toolchain in /workspace/work/android.
# Signing key is referenced by path only (never copied/printed):
#   SIGN_KS (default /workspace/work/signing/sivr-release.jks, falls back to /workspace/work/bookee/signing/), alias sivr, password file .pass next to it.
set -e
cd $(dirname $0)
VERSION_NAME=0.3.1
VERSION_CODE=4
T=${TOOLS:-/workspace/work/android}
JAVA=${JAVA_BIN:-$T/jdk/bin}; AAPT2=${AAPT2:-$T/armtools/build-tools/aapt2}
AJAR=${AJAR:-$T/plat/android-36/android.jar}; LIB=${LIB:-$T/bt/android-16}
if [ -z "$SIGN_KS" ]; then
  if [ -f /workspace/work/signing/sivr-release.jks ]; then SIGN_KS=/workspace/work/signing/sivr-release.jks; SIGN_PASS=${SIGN_PASS:-/workspace/work/signing/.pass}
  else SIGN_KS=/workspace/work/bookee/signing/sivr-release.jks; SIGN_PASS=${SIGN_PASS:-/workspace/work/bookee/signing/.pass}; fi
fi
SIGN_ALIAS=${SIGN_ALIAS:-sivr}
OUT=${OUT:-dist/radpa-$VERSION_NAME.apk}

sh test/run.sh

rm -rf build/res build/gen build/classes build/dex build/*.apk build/classes.jar && mkdir -p build/res build/gen build/classes build/dex dist
$AAPT2 compile --dir res -o build/res/res.zip
$AAPT2 link -I $AJAR --manifest AndroidManifest.xml --min-sdk-version 26 --target-sdk-version 36 \
  --version-code $VERSION_CODE --version-name $VERSION_NAME -A assets --no-compress-regex '\.(ttf)$' \
  --proguard build/aapt-rules.txt -o build/base.apk --java build/gen build/res/res.zip
$JAVA/javac -source 8 -target 8 -encoding UTF-8 -nowarn -Xlint:-options -classpath $AJAR -d build/classes $(find src build/gen -name "*.java")
(cd build/classes && $JAVA/jar cf ../classes.jar .)
$JAVA/java -Xmx2g -cp $LIB/d8.jar com.android.tools.r8.R8 --release --min-api 26 --lib $AJAR \
  --pg-conf proguard-rules.pro --pg-conf build/aapt-rules.txt --output build/dex build/classes.jar
cp build/base.apk build/unsigned.apk
(cd build/dex && zip -q ../unsigned.apk classes*.dex)
python3 tools/align.py build/unsigned.apk build/aligned.apk
$JAVA/java -jar $LIB/apksigner.jar sign --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --ks $SIGN_KS --ks-key-alias $SIGN_ALIAS --ks-pass file:$SIGN_PASS --out $OUT build/aligned.apk
rm -f $OUT.idsig
$JAVA/java -jar $LIB/apksigner.jar verify -v $OUT | head -6
ls -la $OUT
