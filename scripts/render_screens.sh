#!/usr/bin/env bash
# 用共享 Compose UI 离屏渲染 15 张真实界面截图到 screenshots/desktop（780x1688，scale=2）
set -euo pipefail
cd "$(dirname "$0")/.."
GRADLE=${GRADLE:-./gradlew}
$GRADLE :desktopApp:renderScreens --console=plain -Pscale=2 -PoutDir="$PWD/screenshots/desktop"
