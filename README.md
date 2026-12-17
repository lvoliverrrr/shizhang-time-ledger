# 时账 TIME LEDGER

> 一天一张票，把时间当钱花。

Kotlin Multiplatform + Compose Multiplatform 的跨端时间记账应用：Android（APK/AAB）、macOS（DMG）、Windows（MSI）。
共享层（`shared`）包含全部领域逻辑、持久化与 13 屏 Compose UI；三端只写很薄的平台壳。
分类体系 2.0（W10）：PICK 首屏 7 张内置票（正事/成长/健康/生活/关系/兴趣/消遣）+ 第 8 行「自定义」一级入口；可自建分类（名字/权重/颜色）并给内置分类改权重，改动只存本机。
动效打磨（W11→W14）：`Motion.kt` 按 Apple `spring(duration, bounce)` 口径重写（WWDC23 / WWDC18 / WWDC24，见 `docs/动效调研_Apple_流体界面.md`）。W14 重做交互动效——桌面悬停（`SlipRow` 上浮 10dp、放大 4.2%、指针位置 ±11°/±8° 3D 微倾、投影拉远加深、暖光径向高光、顶部受光边与暖白描边、图标旋转放大，未悬停票退暗缩 1.8%；通用 `tap` 悬停分档 1.2%–6.0%）；点击分类票后先按压弹起闪白 120ms，再由票根矩形弹簧扩成整屏分类色幕布（巨幅汇率/分类名在扩张中从纸面显出，点阵纹理、斜向扫光、右上暖光），盖满后无动画切到今日页，整片幕布上提退场、内容带视差迎上，今日页 0.982→1 轻弹；Sheet 堆叠与拖拽关闭、`ValuePulse` 保留；只动 `graphicsLayer`/绘制属性，不改布局与语义树（D-42～D-45）。`RenderScreens -Pmode=film` 按 60fps 输出 4 段 1256 帧真实鼠标交互帧，并用 `D:\tools\w14_video.py` 叠演示光标后编码 `dist/motion/时账_W14_动效演示_60fps.mp4`。
视觉唯一真源：`docs/reference/时账_界面设计04_定稿.html` 的 `#phone` CSS/JS（原型拷贝自交接包 `prototype/`）。

## 下载与演示

- **GitHub Releases**（安装包与演示视频，最新为 v1.1.0 / W14）：<https://github.com/lvoliverrrr/shizhang-time-ledger/releases/latest>
  - Android：`shizhang-time-ledger-v1.1.0.apk`（侧载安装）、`shizhang-time-ledger-v1.1.0.aab`（Google Play 上传）
  - Windows x64：`shizhang-time-ledger-v1.1.0-windows-x64.msi`
  - macOS arm64：`shizhang-time-ledger-v1.0.0-macos-arm64.dmg`（较早的 v1.0.0 构建，未在 Mac 上重编 W14；ad-hoc 签名，需右键 → 打开）
  - 动效演示：`time-ledger-w14-motion-demo-60fps.mp4`（60fps，20.9s）、`time-ledger-w14-motion-preview.gif`
- 截图：`screenshots/desktop/`（15 屏 780×1688 离屏渲染）与 `release/store/`（1080×1920 商店图 12 张、Windows 1280×720 图 8 张）
- 发布说明与校验和：`release/store/common/release_notes_github_v1.1.0.md`、各 Release 附件中的 `SHA256SUMS.txt`

> 说明：Android 与 Windows 安装包为 W14 最新构建（v1.1.0 / versionCode 2，悬停强反馈 + 全屏幕布转场）；macOS DMG 为较早一次在 macOS 上构建的 v1.0.0 共享代码快照（W14 未在 Mac 上重编，官网/Release 上会注明）。

## 目录结构

```
shizhang/
├── shared/                 # KMP 共享模块：domain / data / ui / composeResources(fonts, drawables)
│   └── src/{commonMain,commonTest,androidMain,desktopMain}
├── androidApp/             # Android 壳：MainActivity、AlarmManager/通知、MediaStore 存图、R8 规则、图标
├── desktopApp/             # 桌面壳（macOS/Windows 共用）：Main、托盘通知、存图、离屏截图渲染、jpackage 配置
├── tools/                  # 离线许可码工具（licenseKeygen：keygen/issue/verify/inspect）
├── scripts/                # build_android.sh / build_macos_dmg.sh / build_windows.ps1 / issue_license.sh / render_screens.sh
├── release/                # 商店物料（store/）与归档（v1.0.0/）
├── dist/                   # 构建产物（gitignore）：dist/android、dist/macos、dist/windows
├── docs/                   # 验收报告、HARDENING、KNOWN_ISSUES、WORKLOG、DECISIONS、RELEASE_GUIDE、reference/
├── screenshots/            # desktop：共享 UI 离屏渲染 15 张（780×1688）；android：MuMu 设备截屏 15 张（1080×1920）
├── secure/                 # 私钥、keystore（gitignore，绝不进包、不进仓库）
├── .github/workflows/      # build-android.yml / build-windows.yml / release.yml
└── 验收报告.md 等（见 docs/，根目录仅 README.md）
```

## 版本矩阵

| 组件 | 版本 |
|---|---|
| Kotlin | 2.1.0 |
| Compose Multiplatform | 1.7.3 |
| AGP | 8.7.3 |
| kotlinx-datetime / kotlinx-serialization-json | 0.6.1 / 1.7.3 |
| Gradle | 8.10.2（wrapper 指向腾讯镜像） |
| JDK | 17（macOS：`~/tools/jdk-17.0.2.jdk/Contents/Home`；Windows：`D:\tools\jdk-17.0.21.1+2`） |
| Android compileSdk / targetSdk / minSdk | 35 / 35 / 26 |
| 应用 ID | `com.shizhang.ledger`，versionCode 2，versionName 1.1.0 |
| 依赖仓库 | 阿里云镜像优先（settings.gradle.kts） |

## 构建

```bash
export JAVA_HOME=$HOME/tools/jdk-17.0.2.jdk/Contents/Home
export ANDROID_HOME=$HOME/Library/Android/sdk
GRADLE=$HOME/tools/gradle-8.10.2/bin/gradle   # 或 ./gradlew

# 1) 单元测试（225 条，commonTest 跑在 desktopTest 上）
$GRADLE :shared:desktopTest --console=plain

# 2) Android 发布包（需 keystore.properties，见「签名」）
$GRADLE :androidApp:assembleRelease :androidApp:bundleRelease --console=plain
bash scripts/build_android.sh        # 一条龙：测试+打包+apksigner 校验+复制到 dist/android

# 3) macOS DMG（createDistributable → 重签 skiko dylib 与 app → hdiutil）
bash scripts/build_macos_dmg.sh      # 产物 dist/macos/时账_TIME_LEDGER_v1.1.0_arm64.dmg

# 4) Windows MSI（只能在 Windows 上跑；macOS 交叉打包不受支持）
#    Windows 10/11 + JDK17 + Android SDK + WiX 3.14：
#    $env:JAVA_TOOL_OPTIONS="-Dfile.encoding=UTF-8"     # jpackage 读 UTF-8 @argfile（中文名必需）
#    .\gradlew.bat :desktopApp:createReleaseDistributable :desktopApp:packageReleaseMsi --console=plain
#    → desktopApp\build\compose\binaries\main-release\msi\时账 TIME LEDGER-1.1.0.msi（ProGuard 混淆版）
#    ⚠ 若只跑 packageReleaseMsi 可能复用旧 app 目录 / 判 UP-TO-DATE：先删旧 msi 再跑，并按 docs\WORKLOG.md W6 解包核对
#    或 GitHub Actions：.github/workflows/build-windows.yml

# 5) 界面截图（真实 Compose UI 离屏渲染，15 张；-Pmode=window 为 1280×720 窗口图；-Pmode=probe 为自适应/自定义面板验证图 10 张；-Pmode=motion 为 W11 动效验证帧 29 张；-Pmode=film 为 W14 4 段 1256 帧 60fps 动效演示帧序列，叠演示光标脚本 D:\tools\w14_video.py）
bash scripts/render_screens.sh       # → screenshots/desktop/*.png

# 6) 许可码签发 / 验签
bash scripts/issue_license.sh --id SZ-20261216-0001 --edition all
bash scripts/issue_license.sh verify "SZ1-..."
```

### Windows 本机构建步骤（2026-12-17 实测）

```powershell
$env:JAVA_HOME    = "D:\tools\jdk-17.0.21.1+2"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
cd C:\Users\oliver\Doubao\chats\2026-12-16\new-chat-11\shizhang
.\gradlew.bat :shared:desktopTest --console=plain      # 225/225
.\gradlew.bat :androidApp:assembleRelease :androidApp:bundleRelease --console=plain
$env:JAVA_TOOL_OPTIONS = "-Dfile.encoding=UTF-8"
.\gradlew.bat :desktopApp:createReleaseDistributable :desktopApp:packageReleaseMsi --console=plain
```

- 环境脚本（JDK/SDK/WiX PATH）：`D:\tools\sz_env.ps1`。
- 安装/卸载：`msiexec /i dist\windows\时账_TIME_LEDGER_v1.1.0_x64.msi /qn`、`msiexec /x … /qn`；安装目录 `%LOCALAPPDATA%\时账 TIME LEDGER\`。

> **macOS 打包注意**：`packageDmg` 直接产出的 app 中 `libskiko-macos-arm64.dylib` 未签名，arm64 上会 `UnsatisfiedLinkError`。
> 必须用 `scripts/build_macos_dmg.sh`（createDistributable → `codesign --force --sign -` 该 dylib 与 `.app` → `hdiutil`）。

## 运行与数据位置

| 平台 | 状态文件 | Pro 授权密文 | 保存的小票 |
|---|---|---|---|
| Android | `/data/data/com.shizhang.ledger/files/shizhang_state.json` | `files/entitlement.vault`（Android Keystore AES-256-GCM） | MediaStore `Pictures/时账`（失败时退应用私有目录） |
| macOS | `~/Library/Application Support/ShiZhang/state.json` | 同目录 `entitlement.vault`（`obf1:` 混淆信封，非加密） | `~/Pictures/时账/` |
| Windows | `%APPDATA%\ShiZhang\shizhang_state.json` | `%APPDATA%\ShiZhang\entitlement.vault`（DPAPI `dpapi1:`，JNA） | `%USERPROFILE%\Pictures\时账\` |
| Linux（仅开发） | `~/.local/share/ShiZhang/state.json` | 同目录 `entitlement.vault`（`obf1:`） | `~/Pictures/时账/` |

桌面窗口默认 430×900（最小 390×700），内容列固定 390dp 宽居中于深色底，模拟手机比例；Esc 先关浮层/返回，今日页按 Esc 退出；可点击元素带手型指针。

## 签名与密钥

- **Android**：`secure/keystore/shizhang-release.jks`（PKCS12, RSA 4096, alias `shizhang`, 30 年）；`keystore.properties`（root，gitignore）指向它；密码与证书指纹见 `secure/keystore/README_CREDENTIALS.txt`。APK 证书 SHA-256：`acc2204d5f370d7707bf67ed124e38d2ed25983f6149e382f0f2de668d33f0a8`。
- **许可码**：生产私钥 `secure/license/shizhang_license_private.pem`（PKCS#8 EC P-256），对应公钥硬编码于 `shared/.../domain/Platform.kt` 的 `LICENSE_PUBLIC_KEY_B64`；测试密钥 `test_private.pem` 仅用于单测。详见 `tools/README_KEYGEN.md`。
- **凭据模板**：`.env.example`（不提交真实值）。**务必备份 `secure/`**。

## 测试

`shared/src/commonTest`：225 条全绿（`Rules 42 / DayRollover 22 / MonthStats 25 / LedgerEngine 34 / License 18 / Persistence 9 / ViewModel 42 / HardeningVmTest 10 / W10CategoryModelTest 14 / W10ViewModelTest 8 / W11MotionTest 1`）。
详见 `docs/验收报告.md`；Windows 实测输出与加固验证见 `docs/HARDENING_VERIFY.txt`、`docs/WORKLOG.md`（Windows 续作 W0–W8）。

## 文档索引

| 文档 | 内容 |
|---|---|
| `docs/验收报告.md` | 交接稿逐条验收对照、产物清单与校验和、未完成项 |
| `docs/HARDENING.md` | R8 混淆/裁剪/资源优化、签名校验、许可码安全与局限 |
| `docs/KNOWN_ISSUES.md` | 已知问题与未实机验证项（如实标注） |
| `docs/WORKLOG.md` | 本次从零实现的工作日志 |
| `docs/DECISIONS.md` | 所有自主决策及理由（含与交接稿的偏离） |
| `docs/RELEASE_GUIDE.md` | 三端发布指南、商店注册与上架步骤、成本、10 分钟收尾清单 |
| `docs/A11Y.md` | 无障碍审计：逐屏触控区 ≥44dp 表、contentDescription 全量、复现方法 |
| `tools/README_KEYGEN.md` | 许可码工具与销售流程 |
| `release/store/common/` | 商店文案、隐私政策、用户协议、数据安全与分级答案 |
| `release/v1.0.0/` | v1.0.0 归档（产物、SHA256SUMS、发布说明、商店物料、文档） |