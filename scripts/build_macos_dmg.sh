#!/usr/bin/env bash
# 时账 TIME LEDGER — macOS arm64 DMG 构建
# 注意：jpackage 生成的 libskiko-macos-arm64.dylib 默认未签名，Apple Silicon 上 dlopen 会失败；
#       本脚本在 createDistributable 之后对 dylib 与 .app 做 ad-hoc 重签，再用 hdiutil 打包。
set -euo pipefail
cd "$(dirname "$0")/.."
GRADLE=${GRADLE:-./gradlew}

$GRADLE :desktopApp:createDistributable --console=plain

APP="desktopApp/build/compose/binaries/main/app/时账 TIME LEDGER.app"
codesign --force --sign - "$APP/Contents/app/libskiko-macos-arm64.dylib"
codesign --force --deep --sign - "$APP"
codesign -v "$APP"

rm -rf /tmp/shizhang_dmgroot && mkdir -p /tmp/shizhang_dmgroot
cp -R "$APP" /tmp/shizhang_dmgroot/
ln -s /Applications /tmp/shizhang_dmgroot/Applications
mkdir -p dist/macos
hdiutil create -volname "时账 TIME LEDGER" -srcfolder /tmp/shizhang_dmgroot -ov -format UDZO -imagekey zlib-level=9 \
  "dist/macos/时账_TIME_LEDGER_v1.0.0_arm64.dmg"
shasum -a 256 "dist/macos/时账_TIME_LEDGER_v1.0.0_arm64.dmg"
