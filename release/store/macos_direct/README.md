# macOS 直接分发（官网 / GitHub Releases / 网盘）

## 产物
- `dist/macos/时账_TIME_LEDGER_v1.0.0_arm64.dmg`（68 MB，Apple Silicon arm64；内含 .app 与 Applications 链接）
- 说明：当前为 **ad-hoc 签名**（未做 Apple Developer ID 签名与公证）。

## 用户安装步骤（写入发布页）
1. 打开 DMG，把「时账 TIME LEDGER」拖入 Applications。
2. 首次打开若提示"无法验证开发者"：右键 App → 打开 → 再点「打开」；或终端执行 `xattr -dr com.apple.quarantine "/Applications/时账 TIME LEDGER.app"`。
3. 卸载：删除 App 即可；数据在 `~/Library/Application Support/ShiZhang/state.json`，一并删除即清空。
4. 保存的小票在 `~/Pictures/时账/`。

## 正式发布前建议（Owner）
- 用 Apple Developer（$99/年）做 Developer ID Application 签名 + `notarytool` 公证 + `stapler staple`，消除 Gatekeeper 提示（脚本 `scripts/build_macos_dmg.sh` 已预留思路，接入证书即可）。
- 系统要求：macOS 12+（arm64）；Intel 机器需在 x64 环境运行 `:desktopApp:packageDmg` 另出 x64 包。

## 分发渠道
- GitHub Releases（`release.yml` 打 tag 自动 draft release）
- 官网/Notion/爱发电/Lemon Squeezy（可卖 Pro 许可码）
