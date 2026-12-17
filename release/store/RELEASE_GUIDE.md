# RELEASE_GUIDE — 时账 TIME LEDGER v1.0.0 发布指南

面向 Owner 的可执行上架/分发手册。结论先行：**代码、产物、物料、文档已全部就绪；剩下的是必须由你本人完成的账号注册、少量占位符替换和两次真机/Windows 冒烟。**

## 0. 先说结论：现在就能做什么

| 渠道 | 现在能不能发 | 还差什么 | 预计耗时 | 费用 |
|---|---|---|---|---|
| Android 侧载 / GitHub Releases（APK） | ✅ 立刻 | 无 | 5 分钟 | 0 |
| macOS DMG（官网/GitHub Releases/网盘） | ✅ 立刻 | 无（ad-hoc 签名需用户右键打开） | 5 分钟 | 0 |
| Google Play（AAB） | ⏳ 需账号 | 注册 Play 开发者、换支持邮箱、托管隐私政策 | 注册 1–3 天审核 + 上架 30–45 分钟 | $25 一次性 |
| Windows MSI | ⏳ 需 Windows/CI | 推 GitHub tag 或 Windows 上跑脚本；做一次冒烟 | 15–30 分钟 | 0 |
| 国内 Android 商店 | ⏳ | 软著（个人）、各渠道开发者账号 | 1–2 小时（不含软著 30–60 天） | 0–300 元/渠道 |
| macOS 正式签名+公证 | 可选 | Apple Developer 账号 | 30 分钟 | $99/年 |
| Pro 许可码售卖 | ✅ 工具已就绪 | 选一个收款渠道（爱发电等） | 10 分钟 | 0–手续费 |

## 1. 通用准备（必做，10 分钟）

1. **备份 `secure/`**：`secure/keystore/shizhang-release.jks`（APK 更新密钥）、`secure/license/*.pem`（许可码签发密钥）、`secure/keystore/README_CREDENTIALS.txt`（密码与证书指纹）。拷到 U 盘/密码管理器，**不要提交 git**。
2. **换支持邮箱**：全局搜索 `support@example.com`（`release/store/common/` 下 4 个文件），替换为你的真实邮箱。
3. **托管隐私政策**：把 `release/store/common/privacy_policy_zh.html`（和 en）放到任意 https 静态托管（GitHub Pages / Cloudflare Pages），记下 URL。
4. **做一次人工冒烟**：
   - macOS：安装 `dist/macos/时账_TIME_LEDGER_v1.0.0_arm64.dmg`，走 onboarding → 选一件事 → 看今日净额 → 改睡点触发打票 → 保存小票 → 看月账。
   - Android：`adb install dist/android/时账_TIME_LEDGER_v1.0.0.apk`，重复上面 + 拒绝/允许通知权限各一次 + 杀进程后重开确认账没丢 + 重启手机确认闹钟重排（详见 `docs/KNOWN_ISSUES.md` A.1）。
5. **（推荐）初始化 git 并推送 GitHub**：`.gitignore` 已排除 `secure/`、`keystore.properties`、`local.properties`、`dist/`。推 tag `v1.0.0` 会触发 `release.yml` 三端构建并创建 **draft** Release。
   - 推之前先在 GitHub 仓库 Settings → Secrets 配置：`KEYSTORE_BASE64`（`base64 < secure/keystore/shizhang-release.jks`）、`KEYSTORE_PASSWORD`、`KEY_ALIAS=shizhang`、`KEY_PASSWORD`。

## 2. Android

### 2.1 立刻可发：APK 侧载 / GitHub Releases
- 产物：`dist/android/时账_TIME_LEDGER_v1.0.0.apk`（3,206,130 B，已签名、R8 混淆）
- 校验：`SHA256 = a20112476f907b1d58c2aedee0394103d283e18408a192438573feb77b56d21a`（与 `release/v1.0.0/SHA256SUMS.txt` 一致）
- 将 APK、`release/store/common/privacy_policy_zh.html`、`listing_zh.md`、`release_notes.md` 一起作为 GitHub Release 附件即可。

### 2.2 Google Play（需账号）
完整步骤见 `release/store/android_google_play/upload_notes.md`（含物料清单、数据安全答案、内容分级答案、发布轨道、Pro 支付方案 A/B）。
- 上传 `dist/android/时账_TIME_LEDGER_v1.0.0.aab` + `secure/mapping/v1.0.0/mapping_v1.0.0.txt`
- 包名 `com.shizhang.ledger`，versionCode 1
- 账号费用 $25（一次性）；个人新账号需 12 名测试者连续 14 天；组织账号无需。

### 2.3 国内各渠道
见 `release/store/android_other/README.md`（同一 APK、隐私声明、内购、软著）。

## 3. macOS

- 产物：`dist/macos/时账_TIME_LEDGER_v1.0.0_arm64.dmg`（68,181,680 B）
- `SHA256 = 73a32bb3fa9f38cb4028e01c48044d5c801fe11f6d86170e499cd37dd275122f`
- 用户说明见 `release/store/macos_direct/README.md`（右键-打开 / `xattr -dr com.apple.quarantine`）。
- 重新打包：`bash scripts/build_macos_dmg.sh`（**不要**用 `:desktopApp:packageDmg` 直接产物，会因 skiko dylib 未签名在 arm64 上崩溃）。
- 可选正式化：Apple Developer（$99/年）→ Developer ID Application 签名 + `notarytool` 公证 + `stapler staple`；把证书名传入 `codesign --sign "Developer ID Application: ..."` 替换脚本中的 `-`。
- Intel Mac：需在 x64 机器上执行 `:desktopApp:packageDmg` 另出 x64 包（本机未做）。

## 4. Windows

- 本机不能交叉构建 MSI。两条路径任选：
  1. **GitHub Actions**：在 GitHub 推送后手动 Run workflow `build-windows`（或等 `release.yml`），下载 artifact `shizhang-windows-msi`，放到 `dist/windows/时账_TIME_LEDGER_v1.0.0_x64.msi` 并在 Windows 上装一次确认。
  2. **本地 Windows**：在 Windows 10/11 + JDK 17 下，工程根目录执行 `.\scripts\build_windows.ps1`。
- 用户说明见 `release/store/windows_direct/README.md`。
- 可选代码签名：买 OV/EV 证书，用 `signtool` 对 MSI 签名（未签名时 SmartScreen 会提示）。

## 5. Pro 许可码（现在就能卖）

```bash
bash scripts/issue_license.sh --id <订单号> --edition all
# 输出一行 license: SZ1-... ，发给买家，在 App「关于 → 许可码」粘贴激活
bash scripts/issue_license.sh verify "SZ1-..."   # 自检
```
- 零开发销售闭环：爱发电 / 微信收款 / Lemon Squeezy / Gumroad 下单 → 手动发码。
- 详见 `tools/README_KEYGEN.md`。

## 6. GitHub 仓库设置（若公开）
- 仓库建议名 `shizhang-time-ledger`，Private 或 Public 均可（`secure/` 已忽略，推前 `git status` 确认不包含 `secure/`、`keystore.properties`、`local.properties`、`dist/`）。
- Actions 已配：`build-android.yml`（push/PR，tag 时签包）、`build-windows.yml`、`release.yml`（tag `v*` → 三端 + draft release）。
- 打 tag：`git tag v1.0.0 && git push origin v1.0.0`。

## 7. 红线（不要做）
- 不要在任何公开渠道（Issue、仓库、文档、App 内）上传 `secure/` 里的私钥、keystore 或密码。
- 不要买评/刷评；不要在商店文案里堆砌竞品名；不要伪造截图或测试结果。
- 不要在 macOS 上用 `:desktopApp:packageDmg` 的直接产物分发（本机验证会崩，务必用 `scripts/build_macos_dmg.sh`）。
- 不要把测试公钥 `TEST_PUBLIC_KEY_B64` 或 `licenseKey` 测试注入路径用于生产激活。

## 8. 版本号规则（下一次发版）
- Android：`androidApp/build.gradle.kts` → `versionCode += 1`，`versionName = "1.0.1"`。
- 桌面：`desktopApp/build.gradle.kts` → `packageVersion`。
- 打新 tag `v1.0.1`，重新跑三个 `scripts/build_*`，更新 `release/store/common/release_notes.md` 和 `release/v1.0.1/`。