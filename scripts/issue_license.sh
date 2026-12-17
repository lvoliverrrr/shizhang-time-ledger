#!/usr/bin/env bash
# 签发一枚离线 Pro 许可码（仅在本机操作；私钥永不进安装包）
# 用法：scripts/issue_license.sh [--id 订单号或用户号] [--edition desktop|android|all] [--days 有效天数，默认不限]
# 验证：scripts/issue_license.sh verify SZ1-...
set -euo pipefail
cd "$(dirname "$0")/.."
GRADLE=${GRADLE:-./gradlew}
export SHIZHANG_LICENSE_PRIVATE_KEY=${SHIZHANG_LICENSE_PRIVATE_KEY:-secure/license/shizhang_license_private.pem}
# 未写子命令（如 --id SZ-001）时默认 issue
ARGS="$*"
case "${1:-}" in
  ""|-*) ARGS="issue $ARGS" ;;
esac
$GRADLE :tools:licenseKeygen --console=plain -q --args="$ARGS"
