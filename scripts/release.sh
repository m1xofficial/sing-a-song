#!/usr/bin/env bash
# Builds the app and signs it with the permanent key.
# Usage: scripts/release.sh FOLDER_WITH_THE_KEY   (holds release.jks and password.txt)
set -euo pipefail
key=$(cd "${1:?Give the folder that holds release.jks and password.txt}" && pwd)
cd "$(dirname "$0")/.."
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK folder}"
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)

./gradlew testDebugUnitTest assembleRelease
version=$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' app/build.gradle.kts)
out=app/build/outputs/sing-a-song-$version.apk

# lineage.bin proves that the first test key (up to 0.3) handed over to the permanent one,
# so phones accept this as an update. It holds no secrets.
"$tools/apksigner" sign --ks "$key/release.jks" --ks-key-alias sing-a-song --ks-pass "file:$key/password.txt" \
    --lineage signing/lineage.bin --rotation-min-sdk-version 28 \
    --v1-signing-enabled false --v2-signing-enabled false --v3-signing-enabled true \
    --out "$out" app/build/outputs/apk/release/app-release-unsigned.apk
"$tools/apksigner" verify --verbose --print-certs "$out"
echo "Ready: $out"
