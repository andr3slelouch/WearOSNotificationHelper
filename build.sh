#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Builds NotifPopup.apk with plain Android SDK tools (no Gradle needed).
set -euo pipefail
cd "$(dirname "$0")"

find_sdk() {
  for d in "${ANDROID_SDK:-}" "${ANDROID_SDK_ROOT:-}" "${ANDROID_HOME:-}" "$HOME/Android/Sdk" "$HOME/Library/Android/sdk"; do
    if [ -n "$d" ] && [ -d "$d/platforms" ] && [ -d "$d/build-tools" ]; then echo "$d"; return; fi
  done
  echo "Android SDK not found. Set ANDROID_SDK to a folder containing platforms/ and build-tools/." >&2
  exit 1
}
SDK="$(find_sdk)"
BT="$SDK/build-tools/$(ls "$SDK/build-tools" | sort -V | tail -1)"
JAR="$SDK/platforms/$(ls "$SDK/platforms" | sort -V | tail -1)/android.jar"
echo "Using $BT and $JAR"

rm -rf build && mkdir -p build/classes build/dex
"$BT/aapt2" link -o build/base.apk -I "$JAR" --manifest AndroidManifest.xml
javac -nowarn -source 11 -target 11 -classpath "$JAR" -d build/classes $(find src -name '*.java') 2>&1 \
  | grep -vE 'bootstrap classpath|deprecat' || true
"$BT/d8" --release --min-api 30 --lib "$JAR" --output build/dex $(find build/classes -name '*.class')
cp build/base.apk build/unsigned.apk
(cd build/dex && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk

# Signing: uses KEYSTORE/KEYSTORE_PASS/KEY_ALIAS if set, otherwise the standard Android debug key.
KS="${KEYSTORE:-$HOME/.android/debug.keystore}"
PASS="${KEYSTORE_PASS:-android}"
ALIAS="${KEY_ALIAS:-androiddebugkey}"
if [ ! -f "$KS" ]; then
  mkdir -p "$(dirname "$KS")"
  keytool -genkeypair -keystore "$KS" -storepass "$PASS" -keypass "$PASS" -alias "$ALIAS" \
    -dname "CN=Android Debug,O=Android,C=US" -keyalg RSA -keysize 2048 -validity 10000
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass "pass:$PASS" --ks-key-alias "$ALIAS" --out NotifPopup.apk build/aligned.apk
rm -f NotifPopup.apk.idsig
echo "Built $(pwd)/NotifPopup.apk"
