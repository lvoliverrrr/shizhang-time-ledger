#!/usr/bin/env bash
# 时账 TIME LEDGER — Android 发布构建（macOS / Linux）
# 前置：JAVA_HOME=JDK17，Android SDK（platforms;android-35、build-tools;35.0.0 与 34.0.0）
#      工程根目录 keystore.properties（见 README「签名」）
set -euo pipefail
cd "$(dirname "$0")/.."
GRADLE=${GRADLE:-./gradlew}

$GRADLE :shared:desktopTest :androidApp:assembleRelease :androidApp:bundleRelease --console=plain

mkdir -p dist/android
cp androidApp/build/outputs/apk/release/androidApp-release.apk "dist/android/时账_TIME_LEDGER_v1.0.0.apk"
cp androidApp/build/outputs/bundle/release/androidApp-release.aab "dist/android/时账_TIME_LEDGER_v1.0.0.aab"
mkdir -p secure/mapping/v1.0.0
cp androidApp/build/outputs/mapping/release/mapping.txt secure/mapping/v1.0.0/mapping_v1.0.0.txt   # 敏感产物，不进 dist / 不进 git

BT=${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/Library/Android/sdk}}/build-tools/35.0.0
"$BT/apksigner" verify --verbose --print-certs "dist/android/时账_TIME_LEDGER_v1.0.0.apk" | head -20
"$BT/aapt2" dump badging "dist/android/时账_TIME_LEDGER_v1.0.0.apk" | head -12
shasum -a 256 dist/android/* | tee dist/android/SHA256SUMS.txt
