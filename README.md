# 时账 TIME LEDGER

> 一天一张票，把时间当钱花。

Kotlin Multiplatform + Compose Multiplatform 的跨端时间记账应用：Android（APK/AAB）、Windows（MSI）、macOS（源码可构建 DMG）。
共享层（`shared`）包含全部领域逻辑、持久化与 13 屏 Compose UI；各端只写很薄的平台壳。

- 分类体系 2.0（W10）：PICK 首屏 7 张内置票（正事 / 成长 / 健康 / 生活 / 关系 / 兴趣 / 消遣）+ 第 8 行「自定义」一级入口；可自建分类（名字 / 权重 / 颜色）并给内置分类改权重，改动只存本机。
- 动效（W11→W14）：`Motion.kt` 按 Apple `spring(duration, bounce)` 口径实现；W14 重做悬停与点击反馈——桌面悬停上浮/放大/3D 微倾/暖光/投影拉远，点击分类票后票根弹簧扩成整屏分类色幕布，再上提退场露出今日页；只动 `graphicsLayer`/绘制属性，不改布局与语义树。调研见 `docs/动效调研_Apple_流体界面.md`。
- 视觉唯一真源：`docs/reference/prototype/时账_界面设计04_定稿.html`（及 `docs/reference/design/` 定稿图）。

## 下载与演示

- **GitHub Releases**（最新 v1.2.0 / W15）：<https://github.com/lvoliverrrr/shizhang-time-ledger/releases/latest>
  - Android：`shizhang-time-ledger-v1.2.0.apk`（侧载安装）、`shizhang-time-ledger-v1.2.0.aab`（应用商店上传）
  - Windows x64：`shizhang-time-ledger-v1.2.0-windows-x64.msi`
  - macOS：本次发布不附安装包（本机为 Windows；源码在仓库，可在 Mac 上运行 `scripts/build_macos_dmg.sh` 构建）
  - 动效演示：`time-ledger-w14-motion-demo-60fps.mp4`、`time-ledger-w14-motion-preview.gif`（W15 未改动视觉与动效）
  - 校验和：Release 附件 `SHA256SUMS.txt`

## W15 性能与耗电优化（v1.2.0 / versionCode 3）

针对「一开就是一整天」的常驻场景，P0 + P1 全部落地：

- **前后台门控**：`MainActivity.onResume/onPause` 切换 `AppViewModel.appActive`；退后台/息屏后 Compose ticker 完全停摆，零主线程唤醒。计时始终由 `startMs` 推算，回前台 `onForeground()` 一次补齐；跨日仍由 `AlarmManager.setExactAndAllowWhileIdle` 兜底。
- **时钟分层降频**：计时中按整秒边界 1Hz 更新，空闲时按整分钟边界 1/min 更新（原为全局 250ms / 4Hz 常驻）；新增分钟级 `minuteMs`，只在跨分钟或计时满整分钟时写入。
- **重组隔离**：TODAY 页只读分钟级状态；秒表拆成独立 `RunClock` 小 Composable 读秒，不再带着 `RunCard`/整页每秒重组；计时卡提示与流水行按分钟更新。
- **Catalog 缓存**：`AppViewModel.catalog` 只在 `data` 变化时重建（原每次读取都重新分配/排序/建 Map）；`updateData()` 统一维护缓存。
- **绘制缓存**：`Modifier.dotGrid` 按尺寸缓存点阵 Path；`hardShadow` / `liftShadow` 按形状与尺寸缓存轮廓 Path（悬停动画每帧复用）；`SvgPath` 用 `remember(pathData)` 缓存解析结果。
- **包体与裁剪**：Android release 继续启用 R8 minify + shrinkResources、baseline profile，且不新增权限或依赖；v1.2.0 APK 仍为 3,288,054 B。

MuMu 模拟器（Android 15，1080×1920 / density 280，同一台机器同条件 30 秒实测）：

| 场景 | v1.1.0（W14） | v1.2.0（W15） |
|---|---|---|
| 前台计时中 CPU | 10.67% | **0.37%**（约 1/29） |
| 前台计时中帧数 / 30s | 120（4Hz 全页重组） | **31**（仅秒表 1Hz） |
| Janky frames | 120（100%） | **0** |
| 帧耗时中位数 / 95 分位 | 26ms / 36ms | **5ms / 7ms** |
| 前台空闲 CPU（选档页） | — | **0.033%**（30s 仅 1 帧） |
| 退后台 30s CPU | 0.87% | **0.000%**（0 tick，Wake Locks size=0） |

> 说明：模拟器 CPU 占比是同环境相对值，不等同于真机毫安时；但前后版本同条件对比与后台零唤醒可直接复现。回前台后秒表与净收益已验证按真实经过时间补齐。

## 目录结构

```
shizhang/
├── shared/                 # KMP 共享模块：domain / data / ui / composeResources(fonts, drawables)
│   └── src/{commonMain,commonTest,androidMain,desktopMain}
├── androidApp/             # Android 壳：MainActivity、AlarmManager/通知、MediaStore 存图、R8 规则、图标
├── desktopApp/             # 桌面壳（macOS/Windows 共用）：Main、托盘通知、存图、离屏截图渲染、jpackage 配置
├── tools/                  # 离线许可码工具（licenseKeygen：keygen/issue/verify/inspect）
├── scripts/                # build_android.sh / build_macos_dmg.sh / build_windows.ps1 / issue_license.sh / render_screens.sh
├── dist/                   # 本地产物（gitignore）：android / windows / motion
├── docs/                   # 动效调研、分类体系提案、DECISIONS、reference（原型/定稿图/交接稿）
├── secure/                 # 私钥、keystore（gitignore，绝不进包、不进仓库）
├── .github/workflows/      # build-android.yml / build-windows.yml / release.yml（本地已备）
├── README.md
└── 时账_交接给Windows.md
```

## 版本矩阵

| 组件 | 版本 |
|---|---|
| Kotlin | 2.1.0 |
| Compose Multiplatform | 1.7.3 |
| AGP | 8.7.3 |
| kotlinx-datetime / kotlinx-serialization-json | 0.6.1 / 1.7.3 |
| Gradle | 8.10.2（wrapper） |
| JDK | 17（Windows：`D:\tools\jdk-17.0.21.1+2`） |
| Android compileSdk / targetSdk / minSdk | 35 / 35 / 26 |
| 应用 ID | `com.shizhang.ledger`，versionCode 3，versionName 1.2.0 |

## 构建

```bash
export JAVA_HOME=$HOME/tools/jdk-17.0.2.jdk/Contents/Home
export ANDROID_HOME=$HOME/Library/Android/sdk

# 1) 单元测试（225 条，commonTest 跑在 desktopTest 上）
./gradlew :shared:desktopTest --console=plain

# 2) Android 发布包（需 keystore.properties，见「签名」）
./gradlew :androidApp:assembleRelease :androidApp:bundleRelease --console=plain
bash scripts/build_android.sh        # 测试+打包+校验+复制到 dist/android，产物 v1.2.0

# 3) macOS DMG（在 Mac 上运行）
bash scripts/build_macos_dmg.sh

# 4) Windows MSI（Windows 10/11 + JDK17 + Android SDK + WiX 3.14）
#    $env:JAVA_TOOL_OPTIONS="-Dfile.encoding=UTF-8"     # jpackage 读 UTF-8 @argfile（中文名必需）
.\gradlew.bat :desktopApp:createReleaseDistributable :desktopApp:packageReleaseMsi --console=plain
#    → desktopApp\build\compose\binaries\main-release\msi\时账 TIME LEDGER-1.2.0.msi（ProGuard 混淆版）
#    或 scripts/build_windows.ps1 一键复制到 dist\windows\时账_TIME_LEDGER_v1.2.0_x64.msi

# 5) 许可码签发 / 验签
bash scripts/issue_license.sh --id SZ-20261216-0001 --edition all
bash scripts/issue_license.sh verify "SZ1-..."
```

### Windows 本机构建步骤（2026-12-18 实测）

```powershell
$env:JAVA_HOME    = "D:\tools\jdk-17.0.21.1+2"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
cd C:\Users\oliver\Doubao\chats\2026-12-16\new-chat-11\shizhang
.\gradlew.bat :shared:desktopTest --console=plain      # 225/225
.\gradlew.bat :androidApp:assembleRelease :androidApp:bundleRelease --console=plain
$env:JAVA_TOOL_OPTIONS = "-Dfile.encoding=UTF-8"
$env:PATH = "D:\tools\wix\WiX Toolset v3.14\bin;$env:PATH"
.\gradlew.bat :desktopApp:createReleaseDistributable :desktopApp:packageReleaseMsi --console=plain
```

- 安装/卸载：`msiexec /i dist\windows\时账_TIME_LEDGER_v1.2.0_x64.msi /qn`、`msiexec /x … /qn`；安装目录 `%LOCALAPPDATA%\时账 TIME LEDGER\`。

## 运行与数据位置

| 平台 | 状态文件 | Pro 授权密文 | 保存的小票 |
|---|---|---|---|
| Android | `/data/data/com.shizhang.ledger/files/shizhang_state.json` | `files/entitlement.vault`（Android Keystore AES-256-GCM） | MediaStore `Pictures/时账`（失败时退应用私有目录） |
| macOS | `~/Library/Application Support/ShiZhang/state.json` | 同目录 `entitlement.vault`（`obf1:` 混淆信封，非加密） | `~/Pictures/时账/` |
| Windows | `%APPDATA%\ShiZhang\shizhang_state.json` | `%APPDATA%\ShiZhang\entitlement.vault`（DPAPI `dpapi1:`，JNA） | `%USERPROFILE%\Pictures\时账\` |
| Linux（仅开发） | `~/.local/share/ShiZhang/state.json` | 同目录 `entitlement.vault`（`obf1:`） | `~/Pictures/时账/` |

桌面窗口默认 430×900（最小 390×700），内容列固定 390dp 宽居中于深色底；Esc 先关浮层/返回，今日页按 Esc 退出；可点击元素带手型指针。

## 签名与密钥

- **Android**：`secure/keystore/shizhang-release.jks`（PKCS12, RSA 4096, alias `shizhang`, 30 年）；`keystore.properties`（root，gitignore）指向它；密码与证书指纹见 `secure/keystore/README_CREDENTIALS.txt`。APK 证书 SHA-256：`acc2204d5f370d7707bf67ed124e38d2ed25983f6149e382f0f2de668d33f0a8`。
- **许可码**：生产私钥 `secure/license/shizhang_license_private.pem`（PKCS#8 EC P-256），对应公钥硬编码于 `shared/.../domain/Platform.kt` 的 `LICENSE_PUBLIC_KEY_B64`；测试密钥 `test_private.pem` 仅用于单测。详见 `tools/README_KEYGEN.md`。
- **凭据模板**：`.env.example`（不提交真实值）。**务必备份 `secure/`**。

## 测试

`shared/src/commonTest`：225 条全绿（`Rules 42 / DayRollover 22 / MonthStats 25 / LedgerEngine 34 / License 18 / Persistence 9 / ViewModel 42 / HardeningVmTest 10 / W10CategoryModelTest 14 / W10ViewModelTest 8 / W11MotionTest 1`）。

## 文档索引

| 文档 | 内容 |
|---|---|
| `docs/DECISIONS.md` | 历次自主决策及理由（含 W15 D-46 性能与耗电优化） |
| `docs/动效调研_Apple_流体界面.md` | Apple 流体界面 / 弹簧 / 悬停调研与落地方案 |
| `docs/分类体系提案.md` | 分类体系 2.0（7 内置 + 自定义 + 权重）提案与依据 |
| `docs/reference/时账_交接稿.md` | 原始需求与设计交接稿 |
| `docs/reference/prototype/时账_界面设计04_定稿.html` | 视觉唯一真源原型 |
| `时账_交接给Windows.md` | Windows 构建 / 发布 / 数据位置交接说明 |