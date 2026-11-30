#!/usr/bin/env bash
# Builds and signs the release APK (and AAB for Google Play).
# apksigner and jarsigner ask for the signing key's password themselves; it is never stored.
set -euo pipefail
cd "$(dirname "$0")"

KEY="${QRMAGIC_KEY:-$HOME/qrmagic-android-keys/qrmagic-upload.jks}"
ALIAS=qrmagic
[ -f "$KEY" ] || { echo "Signing key not found at $KEY (set QRMAGIC_KEY=/path/to/key)"; exit 1; }

# Use the JDK and Android SDK that Bubblewrap installed, if present.
CFG="$HOME/.bubblewrap/config.json"
cfg() { sed -n "s/.*\"$1\" *: *\"\([^\"]*\)\".*/\1/p" "$CFG"; }
if [ -f "$CFG" ]; then
  JDK="$(cfg jdkPath)"; SDK="$(cfg androidSdkPath)"
  [ -x "$JDK/bin/java" ] && export JAVA_HOME="$JDK" PATH="$JDK/bin:$PATH"
  [ -d "$SDK" ] && export ANDROID_HOME="${ANDROID_HOME:-$SDK}"
fi
: "${ANDROID_HOME:?Set ANDROID_HOME to your Android SDK folder}"
TOOLS="$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)"

./gradlew --no-daemon assembleRelease bundleRelease

VERSION="$(sed -n 's/.*versionName "\(.*\)".*/\1/p' app/build.gradle)"
OUT="qrmagic-$VERSION.apk"
"$TOOLS/zipalign" -f -p 4 app/build/outputs/apk/release/app-release-unsigned.apk "$OUT"
echo "Signing the APK..."
"$TOOLS/apksigner" sign --ks "$KEY" --ks-key-alias "$ALIAS" "$OUT"
"$TOOLS/apksigner" verify --print-certs "$OUT"
cp app/build/outputs/bundle/release/app-release.aab "qrmagic-$VERSION.aab"
echo "Signing the Play bundle..."
jarsigner -keystore "$KEY" "qrmagic-$VERSION.aab" "$ALIAS"
echo "Done: $PWD/$OUT and $PWD/qrmagic-$VERSION.aab"
