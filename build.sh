#!/usr/bin/env bash
# Builds the APK without Gradle: aapt2 -> javac -> d8 -> zipalign -> apksigner.
# Requires: Android SDK with build-tools >= 35 and platforms/android-35, JDK 17+.
set -euo pipefail
cd "$(dirname "$0")"

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/android-sdk}}"
BUILD_TOOLS="${BUILD_TOOLS:-35.0.0}"
COMPILE_SDK="${COMPILE_SDK:-35}"

BT="$SDK/build-tools/$BUILD_TOOLS"
PLATFORM="$SDK/platforms/android-$COMPILE_SDK/android.jar"
PKG="app.freeclip.console"
# Optional signing material: point KEYSTORE at a real keystore (CI decodes one from secrets).
KEYSTORE="${KEYSTORE:-}"
KS_PASS="${KS_PASS:-android}"
KEY_ALIAS="${KEY_ALIAS:-freeclip}"
KEY_PASS="${KEY_PASS:-android}"
OUT_NAME="${OUT_NAME:-freeclip-console.apk}"
PKG_PATH="${PKG//.//}"   # app.freeclip.console -> app/freeclip/console
SRC="src/$PKG_PATH"
KS="debug.p12"

[ -x "$BT/aapt2" ] || { echo "aapt2 not found under $BT (set ANDROID_HOME)"; exit 1; }
[ -f "$PLATFORM" ] || { echo "android.jar not found: $PLATFORM"; exit 1; }

rm -rf build && mkdir -p build/classes build/dex build/gen

# Resources (also regenerates the R class into build/gen)
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/base.apk -I "$PLATFORM" --manifest AndroidManifest.xml \
  -R build/res.zip --auto-add-overlay --java build/gen

# Java -> classes (no Gradle, no external deps)
javac --release 17 -encoding UTF-8 -cp "$PLATFORM" -d build/classes \
  "$SRC"/*.java "build/gen/$PKG_PATH/R.java"

# Dalvik bytecode
"$BT/d8" --min-api 31 --lib "$PLATFORM" --output build/dex "build/classes/$PKG_PATH"/*.class

# Package + align + sign
cp build/base.apk build/unsigned.apk
(cd build/dex && zip -q -X ../unsigned.apk classes.dex)
"$BT/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk

if [ -n "$KEYSTORE" ]; then
  KS="$KEYSTORE"
  [ -f "$KS" ] || { echo "KEYSTORE not found: $KS"; exit 1; }
else
  KS="debug.p12"
  if [ ! -f "$KS" ]; then
    keytool -genkeypair -keystore "$KS" -storepass android -keypass android \
      -alias freeclip -dname CN=FreeClipConsole -keyalg RSA -keysize 2048 -validity 3650 \
      >build/keygen.log 2>&1
    chmod 600 "$KS"
    echo "Generated local debug keystore: $KS (never commit it)"
  fi
  KS_PASS=android KEY_PASS=android KEY_ALIAS=freeclip
fi

"$BT/apksigner" sign --ks "$KS" --ks-pass "pass:$KS_PASS" --ks-key-alias "$KEY_ALIAS" \
  --key-pass "pass:$KEY_PASS" --out "build/$OUT_NAME" build/aligned.apk
"$BT/apksigner" verify --print-certs "build/$OUT_NAME" | head -3
echo "Built build/$OUT_NAME"
