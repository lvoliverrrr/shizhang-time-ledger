# WORKLOG — 时账 TIME LEDGER 从零实现日志

时间：2026-12-16 23:31 — 2026-12-17 00:2x（CST），单次连续执行。
用户指令：「任务很重全交给你，有要我决策的，就你调研敲定，账号你也自己注册，我睡觉」——除需要手机号/信用卡/身份的账号注册与实机验证外，全部完成。

## 环境
- 机器：mac-ai（macOS arm64），Bash。
- 工具：JDK 17 `~/tools/jdk-17.0.2.jdk/Contents/Home`；Gradle 8.10.2 `~/tools/gradle-8.10.2/bin/gradle`；Android SDK `~/Library/Android/sdk`（platforms;android-35，build-tools 35.0.0 与 34.0.0）；fonttools（清华 pypi）；ImageMagick；openssl。
- 仓库镜像：settings.gradle.kts 全部走阿里云镜像；Gradle wrapper distributionUrl 改腾讯镜像；Android SDK 缺的 build-tools;34.0.0 用腾讯镜像 sdkmanager 补装（Gradle 直连 dl.google.com 慢）。

## P0 交接包解包与通读
- 解压 `时账_交接包.zip`（时账_交接稿.md 809 行、启动提示词.txt、prototype/时账_界面设计04_定稿.html、design/13 张设计稿、mascot/3 张吉祥物）。
- 通读交接稿 §1–§10 与启动提示词，提取：13 屏 + overlay 规格、五档汇率规则、日结/月账/月签/补记/改记规则、Pro 许可码规格（SZ1-… ECDSA）、硬性约束（不造假数据、权限最小化、真图保存、明文私钥不进包）、交付清单。
- 原型 CSS/JS 抽出作为视觉真源（`#phone` 390×844、配色、字体、各屏模板）。

## P1 工程骨架
- 创建 Gradle 多模块工程：`shared`（KMP: androidTarget + jvm("desktop")）、`androidApp`、`desktopApp`、`tools`。
- `gradlew` wrapper 生成（8.10.2，腾讯镜像），`.gitignore`（secure/、keystore.properties、dist/、build/ 等），`local.properties`。
- 版本：Kotlin 2.1.0 / Compose Multiplatform 1.7.3 / AGP 8.7.3 / kotlinx-datetime 0.6.1 / kotlinx-serialization-json 1.7.3。

## P2 领域层（shared/domain）
- Rules（五档汇率、分值换算、还能玩换算、判词）、DayRollover（睡点、账日、跨日结算、补记/改记时间窗）、MonthStats（月历格、折线、月结判词、月签）、LedgerEngine（状态机 reducer）、License（ECDSA 校验 + base64url 纯 KMP 实现）。
- Platform（expect/actual：Base64、ECDSA 验签、时间、图片放大 upscaleImage）。

## P3 数据层（shared/data）
- `@Serializable` 模型：AppData / Entry / RunningState / ReceiptRow / DaySummary / LastDone / settings；`DataCodec` JSON；`StorageFile` expect/actual（Android 内部存储 / 桌面 Application Support）；`LedgerRepo`（load 带 try/catch 容错、save 整文件覆盖）。

## P4 UI 层（shared/ui）
- `AppViewModel`：onboarding、选事件、running ticker、暂停/切换、日结、晚安、月账、月签、补记、改记、问三句向导、小票、Pro 激活、handleBack、nowMinutesOfDay、desktop 标志、可注入 licenseKey。
- `App.kt`：AppContent + 250ms ticker + ReceiptHost（GraphicsLayer 截真实 Compose 内容导出 PNG）+ EggHost。
- 13 屏（Onboarding×2、Pick 4 态、Today 2 态、Receipt、Sleep、Month、MonthEgg、Guide、Backfill、Edit、Pro）+ Overlays（弹层、问三句、月签、欠条、Toast）。
- 9 个字体子集化（fonttools pyftsubset → 685 字符，78MB→1.6MB；原件备份 `~/tools/fonts_full/`）；吉祥物 drawable 拷入 composeResources。

## P5 平台壳
- Android：MainActivity（edgeToEdge、onResume→onForeground、onBackPressed→handleBack、通知权限 launcher）、AndroidHost（savePng→MediaStore Pictures/时账，失败退私有目录）、PlatformAndroid（AlarmScheduler exact→inexact、AlarmReceiver、BootReceiver、NotificationHelper 渠道「每日小票」）、AndroidStorageFile、图标 mipmap、strings/colors/themes、`ic_stat_ledger` 通知小图标。
- 桌面：Main.kt（DesktopStorageFile 写 `~/Library/Application Support/ShiZhang/state.json`，Windows `%APPDATA%\ShiZhang`）、DesktopHost（托盘通知、存图 `~/Pictures/时账`）、RenderScreens.kt（ImageComposeScene 离屏渲染 15 张截图，夹具固定 2026-12-16 22:47、bed=30）。

## P6 首次编译与修错（记录）
- `isoDayNumber` 需 import `kotlinx.datetime.isoDayNumber`。
- CMP 1.7.3 无 `Modifier.graphicsLayer(layer)` → 自写 `Modifier.captureLayer`（`drawWithContent { layer.record { drawContent() }; drawLayer(layer) }`）。
- Overlays 的 `alpha` 扩展 import；ScreenMonth 清理错误 import 与 `bestWorst/DoubleStampBox`；rotate/offset 用 `Modifier.*`；`AnnotatedString` 类型修正；ScreenReceipt 去掉 `EX` 与 `sans600→sans500`。
- Platform.desktop `drawImageRect` 改 named/null 参数传 SamplingMode；desktopApp/androidApp 显式加 kotlinx-datetime；补 Android `R` import；proguard 规则收敛。

## P7 测试（commonTest）
- 新增 RulesTest 42、DayRolloverTest 22、MonthStatsTest 25、LedgerEngineTest 34、LicenseTest 18（TestVectors：openssl 用 test_private.pem 预签的合法/错产品/错版本/旧 issuedAt/篡改 payload/篡改签名末位/中位）、PersistenceAndVmTest（Persistence 9 + ViewModel 37）。
- 修复 8 处测试期望；给 `LedgerRepo.load` 加 try/catch；`base64UrlDecode("!!!!")` 行为差异处理。
- **最终 187 / 187 全绿**（`:shared:desktopTest`）。

## P8 打包
- **Android Release**：openssl 生成 release keystore（PKCS12, RSA4096, alias shizhang, 30 年）→ `keystore.properties`；`assembleRelease` + `bundleRelease`；R8 全类保留初版 → 收敛为仅序列化规则重编（业务类全部混淆）；`apksigner verify` 通过（v2），`aapt2 dump badging` 正确，APK 内 81 文件、无 docs/原型；APK 3,206,130 B / AAB 4,902,363 B → `dist/android/`（以上为中间版；最终版见 P9 与验收报告 §1）。
- **macOS DMG**：`:desktopApp:packageDmg` 成功但首次启动 `UnsatisfiedLinkError: libskiko-macos-arm64.dylib` → 原因是 dylib 未签名（arm64 强制）→ `codesign --force --sign -` dylib + `--deep` app 后启动正常 → hdiutil 生成 `dist/macos/时账_TIME_LEDGER_v1.0.0_arm64.dmg`（中间版 68,140,391 B），挂载验证 + 内部 app codesign 通过。
- **商店素材**：ImageMagick 画 1024 红章「時」图标母版 `/tmp/icon_base.png` → icns/ico/各 mipmap/商店 icon 512+1024；feature graphic 1024×500（全字体渲染）；15 张离屏截图 → 12 张 1080×1920 商店截图。
- **许可码工具**：`tools/licenseKeygen` 写好并调试——首次 issue 报 `algid parse error, not a sequence`（私钥为 SEC1 `BEGIN EC PRIVATE KEY`，Java 需 PKCS8）；`openssl pkcs8 -topk8 -nocrypt` 转换并核对公钥与 `LICENSE_PUBLIC_KEY_B64` / `TEST_PUBLIC_KEY_B64` 完全一致后覆盖 `secure/license/*.pem`；修复 JavaExec `workingDir` 为工程根、私钥缺失时报明确路径；**issue → verify 返回 VALID**，测试公钥向量用生产公钥 verify 返回 INVALID（符合预期，退出码 1）。
- **脚本/CI**：`scripts/{build_android.sh,build_macos_dmg.sh,build_windows.ps1,render_screens.sh,issue_license.sh}`；`.github/workflows/{build-android.yml,build-windows.yml,release.yml}`；`.env.example`。
- **文档与商店文本**：README、docs/{验收报告,HARDENING,KNOWN_ISSUES,DECISIONS,WORKLOG,RELEASE_GUIDE}.md、tools/README_KEYGEN.md；release/store/common/{listing_zh,listing_en,privacy_policy_zh/en(.md/.html),terms_zh/en,data_safety_answers,content_rating_answers,release_notes,support_email_TODO}；android_google_play/upload_notes.md、android_other/README.md、macos_direct/README.md、windows_direct/README.md；docs/reference/ 归档交接包原件。

## P9 收尾与最终回归（00:15—00:30）
- 许可码工具收尾：`workingDir = rootProject.projectDir` 修复（相对路径 `secure/...` 找不到）、SEC1→PKCS8 私钥转换并覆盖、私钥缺失报错信息明确；issue→verify VALID 复验。
- Manifest 增加 `allowBackup=false` 并重编 Android Release；随后为补齐桌面交互（`Modifier.tap` 加 `pointerHoverIcon(Hand)`；`Window.onPreviewKeyEvent` Esc → `vm.handleBack()`/退出），重编 APK/AAB 与 DMG（`scripts/build_macos_dmg.sh`），挂载新 DMG → 复制 app → 实跑 4 秒存活确认；`apksigner`/`jarsigner`/`hdiutil verify` 全部复核。
- 敏感产物归位：`mapping_v1.0.0.txt` 从 `dist/android/` 移到 `secure/mapping/v1.0.0/`（不进 dist、不进 git）；`scripts/build_android.sh` 同步改为写入 `secure/mapping/`。
- 生成 `docs/HARDENING_VERIFY.txt`（apksigner/apt2/unzip/strings/jarsigner/keytool/hdiutil/codesign 实测输出）并同步文档哈希；`docs/reference/` 归档交接包原件。
- 生成 `release/v1.0.0/`（产物副本、SHA256SUMS.txt、manifest.json、RELEASE_NOTES.md、文档、store、截图）。

## 未做 / 留给 Owner
见 `docs/KNOWN_ISSUES.md` C 节（账号注册、支持邮箱替换、隐私政策托管、Windows 实机、Apple 公证）。
## Windows 续作（2026-12-17）
- 开始时间：2026-12-17 00:34:34


### W0 通读文档 + 工具链安装（00:34–00:47:07)
- 通读 时账_交接给Windows.md、验收报告、KNOWN_ISSUES、DECISIONS、README、WORKLOG 与关键源码（MainActivity/PlatformAndroid/AndroidHost/Main/DesktopHost/AppViewModel/Platform.*）。
- JDK 17：Adoptium Temurin 17.0.21.1+2 → `D:\tools\jdk-17.0.21.1+2`（java -version 17.0.21.1）。
- Android SDK：commandline-tools 11076708 → `%LOCALAPPDATA%\Android\Sdk\cmdline-tools\latest`；sdkmanager 装 platform-tools 37.0.3、platforms;android-35、build-tools;35.0.0、34.0.0；licenses 全部接受。
- WiX 3.14：官方 wix314.exe 安装需 UAC（用户睡觉无法点），改为无提权提取：从 Burn bundle 裁出 payload cab → msiexec /a core.msi TARGETDIR=D:\tools\wix → `D:\tools\wix\WiX Toolset v3.14\bin\candle.exe`（3.14.1.8722）可用。
- `shizhang\local.properties` 已建（sdk.dir=C\:\Users\oliver\AppData\Local\Android\Sdk）；环境脚本 `D:\tools\sz_env.ps1`。
- W0 结束：2026-12-17 00:47:07

### W1 Windows 单测 + 首次构建 MSI（00:47–00:54:46）
- gradlew.bat :shared:desktopTest --rerun-tasks：**BUILD SUCCESSFUL in 24s**，14 tasks executed；JUnit XML shared\build\test-results\desktopTest\：DayRollover 22 / LedgerEngine 34 / License 18 / MonthStats 25 / Persistence 9 / Rules 42 / ViewModel 37 = **187 tests, 0 failures, 0 errors, 0 skipped**（Windows 实测，证据 D:\tools\logs\gradle_desktopTest_3_rerun.log）。
- 首次 :desktopApp:createDistributable 失败：jpackage 报 Input length = 1 —— Compose 插件写出的 createDistributable.args.txt 是 UTF-8（无 BOM），而 JDK 17 jpackage 在中文 Windows 上按系统代码页 GBK 读 @argfile，解码中文「时账 TIME LEDGER」失败。对照实验：同文件改 GBK 可解析；设 JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8 后 UTF-8 文件可解析。**修复：构建时设 JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8**（不改工程代码）。
- 重新 gradlew.bat :desktopApp:createDistributable :desktopApp:packageMsi（带上述环境变量）：**BUILD SUCCESSFUL**，产物 desktopApp\build\compose\binaries\main\msi\时账 TIME LEDGER-1.0.0.msi 62,749,078 B，SHA-256 37aa9ea655ef243ae7c7232224c0b314451abfefa2e8fb81bc7d933cb16782d1（加固前首版，后续重编见 W6）。
- 同时启动 MuMu 模拟器 VM 0（Android 15 / API 35，1080×1920，density 280，x86_64，adb 127.0.0.1:16384）；安装 dist\android\时账_TIME_LEDGER_v1.0.0.apk 成功（streamed 3206130 bytes）。
- 模拟器改竖屏（settings put system user_rotation 0），Android 实机走查（W3）开始。
- 阶段结束：2026-12-17 00:54:46

### W2 Windows MSI 实机走查 + 3 处产品修复（00:54–01:52）
- **环境限制与驱动方式**：Windows 会话处于锁屏（LogonUI 存在），omni_device_use 两次超时、SetCursorPos/PostMessage/mouse_event 均无法点中 AWT 窗口（AWT 取 GetMessagePos()，锁定桌面下恒为 0）。改为：用 JDK 17 直接启动安装目录的 app jars（cwd=%LOCALAPPDATA%\时账 TIME LEDGER\app，`-cp *` 加与 launcher 相同的 -D 属性），再用 Attach API 注入 `D:\tools\inject\Agent*.java` 向 app 自己的 AWT EventQueue post 鼠标/键盘事件（SkiaLayer$1 416×863），截图用 PrintWindow。走的是 MSI 装出来的同一批 jar/资源，但不是双击 .lnk 的 javaw launcher；锁屏下也看不到托盘气泡/鼠标手型。以上为环境限制，记录在案。
- **走查（截图 D:\tools\shots\win\）**：onb1→onb2→onb3（拿不准）→选主线→Today running→做完了（<1 分提示「还没到一分钟，没记上。」）→补一笔（预设 60′）→改一笔（改投资 +30）→顶部胶囊 ☾00:30 手动打票→RECEIPT（+31，保存 · 01:14，toast 手动打票）→保存 PNG `C:\Users\oliver\Pictures\时账\时账_20261217_0114.png`（619×1292，58,713 B，1× 版）→去睡了→SLEEP→「翻翻本月账本 →」→MONTH→印章→月票（MONTH_EGG）→再摇一签连点 7 次（6 支循环）→收好→回到今天→SLEEP；SLEEP「再看一遍」→RECEIPT ✓。三问向导（拿不准→Guide overlay→Esc 关闭 / 知道了 关闭，关闭后画面与打开前逐像素一致）；Esc：浮层关、PICK→TODAY、TODAY→退出应用。
- **修的 3 个 bug（shared，Android 同样受益）**：
  1. **W-01 月账本今天显示 0**：`AppViewModel.monthStats()` 把 `todayNet=currentNet()`；手动打票后 entries 清空、净额只落 history → 月账本显示 0。改为 `data.history[activeDayKey] ?: currentNet()`。实测修后：本月净收益 +31、17 日格「今 +31」、月票「本月净赚 +31 分 · 最好 +31 · 最差 +31 · 已记 1 天」、月结「小有结余」。
  2. **W-02 打票后同日重开落到 0 分空今日页**：`boot()` 新增分支——`summaries` 已含 activeDayKey（今天已打票）时直接进 SLEEP 晚安页。实测：修后重启直达晚安页（今天 +31 分 · 记了 2 笔）。
  3. **W-03 Pro 入口缺失**：`vm.openPro()` 没有任何 UI 入口。按交接稿 §6.6「唯一允许的 UI 增量」在月账本底部注释下加 10sp 弱化文字链「时账 Pro · 支持这张纸」（`vm.monetization` 时显示）→ `vm.openPro()`；截图 52/60/66/67。
  - 新增 4 个单测（MonthStatsTodayUsesHistoryNetAfterManualClose / MonthStatsTodayStillLiveBeforeCloseAndAfterAgain / bootShowsSleepWhenTodayAlreadyClosedByManualReceipt / bootStaysTodayWhenTodayNotClosed）→ **191 tests, 0 failures**（D:\tools\logs\gradle_desktopTest_5_fix2.log）。
- **重出 MSI + 重装**：`:desktopApp:createDistributable :desktopApp:packageMsi`（JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8）→ `时账 TIME LEDGER-1.0.0.msi` 62,749,082 B，SHA-256 `E46C3372B3906AC6147E52A6A7AD4247B42A2AFFA6ED1F72D75CECA296A437B8`。同版本覆盖安装报 1638 → `msiexec /x {5F03678D-B2D3-33E1-88B2-0C4C4B3AFCCA} /qn` 卸载成功：安装目录/开始菜单/桌面快捷方式**全部清空**（卸载残留检查 ✓），`%APPDATA%\ShiZhang\shizhang_state.json` 保留；再 `/i … /qn` 安装成功（184 files）。
- **状态文件与持久化**：`%APPDATA%\ShiZhang\shizhang_state.json` 每次变更写盘；正常关窗（WINDOW_CLOSING）/Esc 退出/强杀后重启数据都在；running 中退出再开，计时从 startMs 续跑（重启后 00:00:47 实测）。
- **Pro 全链路**：`gradlew :tools:licenseKeygen --args="issue --key secure/license/shizhang_license_private.pem --id SZ-WIN-SMOKE-001 --edition desktop"` → `verify` **VALID**。⚠️ 仅用 `$env:SHIZHANG_LICENSE_PRIVATE_KEY` 时，已驻留的 Gradle daemon 可能拿到旧环境值（签出的码 verify INVALID）；`--key` 显式传参 OK。UI：月账本→「时账 Pro · 支持这张纸」→ProSheet（标题/说明/许可码输入框/激活/恢复购买/脚注）✓。**锁定会话下无法向 BasicTextField 注入文字**（KEY_TYPED 被 toComposeEvent 丢弃；KEY_PRESSED+keyChar、Ctrl+V 均无字符；无光标闪烁=没拿到焦点）→「键入许可码→点激活」这一步未实测；改为把有效许可码写入 state.entitlement 后重启验证：ProSheet 显示「已激活 · 时账 Pro」（67）、月票页出现「存长图」→ 导出 `C:\Users\oliver\Pictures\时账\时账月票_202612.png`（619×1037，71,771 B）；Pro 小票保存 2× 放大 `时账_20261217_0114.png` 1238×2584 / 254,962 B（1× 版 619×1292 / 58,713 B）。
- **睡点自动打票 + 通知**：构造 state（bed=now+2min=01:46，activeDayKey=2026-12-16，1 笔 45′）→ 启动显示 TODAY 2026.12.16 +45、胶囊 01:46 → 到 01:46 自动 rollover：屏幕变 RECEIPT（右上「保存」，无 HH:MM=自动票），state：activeDayKey 12-17、history 45、summaries 12-16 auto=true settledAtHM=01:46；agent 查 `SystemTray` **icons=1**（notifyReceipt 的 TrayIcon 已添加、displayMessage 已调用）。锁屏看不到气泡本体，以 TrayIcon 计数 + 自动票/状态变化为证。
- **窗口**：agent size → frame 430×900，insets(30,7,7,7)，getMinimumSize=390×700（pref 430×900）✓；程序性 SetWindowPos 350×400 可突破 min（Windows 只对用户拖拽生效 ptMinTrackSize），350×400 下小票页仍正常渲染不崩（74）。1280×720 窗口：小票/今日（运行中）内容列 430dp 居中、点阵纸背景（75/86，物理 3843×2123 / 2217×1195）。
- 备注：曾疑「SLEEP 再看一遍→MONTH」为 bug，实为按行像素把三行文案认串（1032-1049 是「今天 +31 分 · 记了 2 笔」、1100-1118 翻翻本月账本、1169-1184 再看一遍）；用 1172px 点「再看一遍」→ RECEIPT ✓，应用行为正常。
- W2 结束：2026-12-17 01:52

### W3 Android 模拟器实机走查 + W-04 修复（01:52–02:23）
- **设备/驱动**：MuMu VM0 Android 15 / API 35（x86_64，1080×1920，density 280，adb 127.0.0.1:16384）。自动化 `D:\tools\ui.py`（uiautomator dump + `input tap`，截图 `D:\tools\shots\android\`）。
- **重编 + 覆盖安装**：`:androidApp:assembleRelease :androidApp:bundleRelease`（含 W-01/02/03）→ APK 3,206,134 B（v2 签名，证书 SHA-256 acc2204d5…0a8）→ `adb install -r`：包名/版本同，codePath 变、lastUpdateTime 更新，**数据保留**（12-17、12-18 的 history/summaries 都在）。修后实测：冷启动直达 SLEEP「今天 +45 分 · 记了 2 笔」（W-02 ✓）；月账本 本月净收益 **+45**、已记 1 天、17 日格「今 +45」（W-01 ✓，修前为 0）；月票「本月净赚 +45 分，折合 0 小时 45 分…最阔 12.17 +45」；月账本底部「时账 Pro · 支持这张纸」可见可点 → ProSheet（W-03 ✓，Android 同样受益）。
- **Pro（Android 实测，adb input text 输入许可码）**：月账本→Pro 链接→ProSheet→输入框 `input text SZ1-…`（lic2）→点「激活」→「已激活 · 时账 Pro」；月票页出现「存长图」→ 点击 → `/sdcard/Pictures/时账/时账月票_202612.png` 1016×1046 / 103,887 B（MediaStore 已登记 relative_path=Pictures/时账）；Pro 小票保存 2× → `时账_20261217_0122.png` 2032×3320 / 279,475 B（MediaStore 已登记）。非 Pro（重装后）小票保存 1× → `时账_20261216_0204.png` 74,575 B。
- **月签循环**：再摇一签连点 8 次 → 第 02,03,04,05,06,01,02,03 签（6 支一循环 ✓）。
- **返回键**：RECEIPT→退出到桌面；SLEEP→退出；PICK(AGAIN)→TODAY；Guide 浮层→关闭回 PICK；MONTH→SLEEP；EGG→MONTH；PICK(IDLE)→TODAY。均符合 handleBack 设计。
- **杀进程**：force-stop（pid 空）→ 重开 → SLEEP「今天 −1 分 · 记了 1 笔」数据在。
- **卸载重装**：`adb uninstall` 后包/数据清空（/sdcard/Android/data 下应用目录清空；公共相册 `/sdcard/Pictures/时账` 保留属预期）；重装首次进入 ONB1。
- **通知权限**：安装#1 ONB2「下一步」后系统弹「要允许“时账”向您发送通知吗？」→ 选「不允许」→ 进入 PICK 不崩，`dumpsys package` POST_NOTIFICATIONS granted=false；安装#2 → 选「允许」→ granted=true。
- **崩溃检查**：`logcat -d -b crash` 无 com.shizhang.ledger 条目。仅见 uiautomator 自身进程退出时 SIGSEGV（uid 2000，Shutdown thread，MuMu 的 uiautomator 问题，与 App 无关）。
- **新装完整走查（清数据后安装#1）**：ONB1（预设 02:30）→ ONB2 →（拒通知）→ PICK FIRST（3/3）→ 主线 65s → 做完了 → PICK DONE（「上一件 · 主线 上课 1′ +1」）→ 先看看账 → TODAY → 补一笔：默认 30′；＋×3→75；15′ 预设→15；−×2 仍 15（15 下限钳位 ✓）；选投资 45′ → 记上这笔 → 弹「+23 分」（45×0.5=22.5 四舍五入）→ TODAY +24 / 2 笔 /「还能玩 24 分钟 3A，或 48 分钟创作」→ 改一笔：投资 45′ 切主线 → +45，TODAY +46 → 再改一笔「删掉这笔」删掉主线 1′ → 剩 1 笔 +45 → 点右上胶囊（02:30）手动打票 → RECEIPT（2026.12.16 周三 · NO.350，保存 · 02:04，+45，收入 +45 / 支出 0）→ 保存 PNG → 去睡了 → SLEEP → 翻翻本月账本 → MONTH（已记 2 天=16 日 +45 + 今日 0）→ 印章 → EGG（月票 + 月签第 01 签）→ 收好 → MONTH → 回到今天 → SLEEP → 再看一遍 → RECEIPT → 再玩会儿 → PICK AGAIN（周四 · 今天 0）→ 拿不准？→ Guide 三问卡 → 收起 → 返回 → TODAY 12-17（新的一天）→ 本月 → Pro 链接 → ProSheet。
  - 另一盒数据补测：生活档 0 分（「不记分，慢慢来」）、<1 分钟不记（做完了→PICK 提示「还没到一分钟，没记上。」）、娱乐档 −1 透支（今日净收益 −1；「还能玩 0 分钟 · 已透支 1 分」；「回正：1 分钟主线，或 2 分钟投资」；负小票「支出 娱乐 · 1 笔 1′ −1 / 今日净收益 −1 / 批：今天透支 1 分。欠条已开，明天先还。/ 时间欠条 今欠明天」；月票「赚/欠/平 1·0·0 天」）。
- **到点通知（安装#2，bed=02:30）**：
  - ① SCHEDULE_EXACT_ALARM 在新装 Android 15 上默认未授权（`cmd appops get … SCHEDULE_EXACT_ALARM` → Default）→ 走 setAndAllowWhileIdle 降级：`dumpsys alarm` 显示 RTC_WAKEUP origWhen=2026-12-17 02:30:00.000 **window=+16m36s**（KNOWN_ISSUES 已记该降级路径，此处为实测窗口值）。`cmd appops set … SCHEDULE_EXACT_ALARM allow` 后 window=0（exactAllowReason=permission）。
  - ② 前台到点：App 在前台时每秒 onTick 在 02:30 自动跨日 → 直接切 RECEIPT（12-16 · +1，保存无 HH:MM=自动票），不弹系统通知（AndroidHost.notifyReceipt 空实现，「前台不重复提醒」）；截图 s21_auto_receipt_fg。该次 rollover 后 AlarmManager 重排到 12-18 02:30（此时 AppOp 已 allow → window=0）。
  - ③ 后台到点（通知）：再玩会儿 → 主线 65s → 做完了（+1）→ 先看看账 → HOME 回桌面 → `cmd alarm set-time 2026-12-18 02:29:00` → **02:30:00 准点弹通知**：`dumpsys notification --noredact` → NotificationRecord pkg=com.shizhang.ledger id=2001 channel=daily_receipt，title=「时账 · 今天的小票打好了」，text=「今天净赚 +1 分 · 还能玩 1 分钟 3A」；下拉通知栏截图 s22（MuMu 宽版通知栏 1920 宽坐标，`input tap 1450 211` 命中）；**点通知 → 直接进 RECEIPT（2026.12.17 周四 · NO.351，保存 无 HH:MM=自动票）** ✓ pendingReceiptDayKey 生效；点通知后 MuMu 把模拟器旋成横屏（1920×1080），顺带确认横屏小票自适应正常（截图 s23，居中列、不变形）；`settings put system accelerometer_rotation 0; user_rotation 0` 转回竖屏（adb reboot 会把它重置为自动旋转=1）。
- **W-04（新 bug，到点跨日的小票 pending 没清）**：闹钟/前台跨日 rollover 写入 pendingReceiptDayKey；点「去睡了」goSleep() 不清它 → force-stop 后重开 boot() 又被 pendingReceipt 拉回 RECEIPT（手动打票 triggerReceipt 会置 null，两条路径不一致）。实测复现：通知→RECEIPT→去睡了→force-stop→重开→又是 RECEIPT(12-17)。修：goSleep() 里 `if (data.pendingReceiptDayKey != null) applyData(LedgerEngine.clearPendingReceipt(data))`（复用原无调用者的 clearPendingReceipt）；新增测试 goingToSleepFromPendingReceiptClearsItSoRestartLandsOnToday → **192 tests, 0 failures**（D:\tools\logs\gradle_desktopTest_6_fix3.log）。重编 APK（SHA-256 DFD62477526B2A7366FD6755D5ADD1F64CE0A5570183F964B174CA82CC8DA385，3,206,134 B）`install -r`：旧 pending 状态冷启动仍显示 RECEIPT(12-17) → 去睡了 → force-stop → 重开 → **落到 TODAY 2026.12.18**（不再回旧小票）；SLEEP「再看一遍」仍可回看 lastClosed（12-17）。
- **改时间 / 时区 / 重启**：
  - `cmd alarm set-time`（改系统时钟）成功；TIME_SET 广播在 MuMu 被自策略拦截：`dumpsys activity broadcasts` → 「SKIPPED … ActivityInfo: com.shizhang.ledger.android.BootReceiver … Skipping delivery to com.shizhang.ledger blocked by mumu」（同一策略也拦 com.android.permissioncontroller、settings 等三方/系统 manifest receiver）→ **BootReceiver 在 MuMu 上无法实测**（TIME_SET / TIMEZONE_CHANGED / BOOT_COMPLETED 均 skipped）。manifest 5 个 intent-filter 在；onReceive 逻辑与 AlarmReceiver 相同（load → onboardingDone && !manualMode → reschedule）。
  - 时区改 Asia/Tokyo：UI 仍 12-18（同一逻辑日）；BootReceiver 被拦所以旧闹钟仍按原绝对时刻显示 03:30 JST；App 内任一 applyData（选娱乐开始计时）后按新时区重排为 2026-12-19 02:30:00 JST ✓。之后 `cmd alarm set-timezone Asia/Shanghai` + `cmd alarm set-time <host now>` + `settings put global auto_time 1` 恢复（date 与 host 一致）。
  - `adb reboot`：重启后 BootReceiver 同样被 MuMu 跳过 → `dumpsys alarm` 无 shizhang 闹钟；**打开 App 后 boot→applyData→rescheduleAlarm 重新排上**（origWhen=12-17 02:30:00，window=0）→ 符合 KNOWN_ISSUES「下次打开 App 会补结算/重排」的兜底；重启后数据保留（TODAY 12-18 +1）。时间倒退保护：改回真实时间后（12-17 02:17 < activeDayKey 12-18）onTick 忽略 cur 不 > active，界面正常不崩。
- **真实截图（设备 1080×1920，15 张）**：`screenshots\android\01_onb1.png … 15_pro.png`（01_onb1 / 02_onb2 / 03_pick_first / 04_pick_idle / 05_pick_again / 06_today_running / 07_today_ended / 08_receipt / 09_sleep / 10_month / 11_month_egg / 12_guide / 13_backfill / 14_edit / 15_pro），覆盖 onboarding×2、选档 FIRST/IDLE/AGAIN、今日运行中/结束、小票、晚安、月账本、月票彩蛋、三问指南、补一笔、改一笔、ProSheet。
- W3 结束：2026-12-17 02:23
### W4 加固：签名自校验 + entitlement 加密仓 + 桌面 ProGuard 混淆（02:23–02:49）
- **范围**（交接稿 §7.1）：三端共用的「防改包 / 防明文提权」加固 + 桌面发布混淆；要求单测不回归、Android 模拟器实测、Windows 实机验证。
- **W4-A Android 签名自校验（`AppIntegrity.kt`）**：读 PackageManager 签名证书 SHA-256 与内置期望摘要（release 证书 `acc2204d…0a8`）比对；期望值不存明文——两段 XOR 掩码 base64 常量（A0=`WD1dzjUpMhfgbxpAwerUpEZiaEZFp5aKIvMDUuAKzbo=`，A1=`9P99g2oeP2Dn0H2t06TsdqtH8Hkk7nUI0gHdNG05PRI=` → XOR 还原 32 字节）；`BuildConfig.DEBUG` 直接 true；API 28+ 用 GET_SIGNING_CERTIFICATES（多签名/轮换历史），26/27 用 GET_SIGNATURES；只 logDebug。`HostBridge` 增 `isAppSignatureValid(): Boolean = true`，`AndroidHost` override → `AppIntegrity.isSignatureValid(ctx)`。`AppViewModel` 增 `integrityOk`/`entitlementToken`：init 先查签名，false → `integrityOk=false` 且 `toast=MSG_INTEGRITY_TOAST`（「安装包校验未通过，Pro 功能已暂停」，2.4s 非阻断）；`isPro = integrityOk && License.verify(entitlementToken, licenseKey) != null`；`activateLicense`/`restorePro` 在 `!integrityOk` 时置 `licenseMsg=MSG_INTEGRITY_BLOCK`（「安装包校验未通过，Pro 激活与恢复已停用。」）并 return。`ProSheet` 在 `!integrityOk` 时显示红字「安装包完整性校验未通过：Pro 激活与导出增强已暂停，核心记账、计时、小票、月账本不受影响。」。常量在 `AppViewModel.kt`（package `com.shizhang.ledger.ui`）。
- **W4-B entitlement 加密仓**：shared 新增 `data/EntitlementVault.kt`（接口 `load(): String?` / `save(token: String?)`；`MemoryEntitlementVault(initial)` 带 `token`/`saves`）。`AppViewModel` ctor 增 `private val vault: EntitlementVault? = null`（在 `licenseKey` 之后）。`initEntitlement()`：vault 非空先 `vault.load()`；为空而旧 `data.entitlement` 非空 → 明文迁入 vault + `data.entitlement=null` + `repo.save`；vault=null（测试/预览）保持旧行为。`activateLicense`：有 vault 时 `vault.save(t)`（try/catch 吞异常）+ `applyData(data.copy(entitlement=null))`；无 vault 才写 `data.entitlement`。`restorePro`：有 vault 时每次重读 `vault.load()` 再验签。
  - Android `AndroidKeystoreVault.kt`：AndroidKeyStore alias `shizhang.entitlement.v1`、AES-256-GCM、随机 12B IV，`filesDir/entitlement.vault` = base64(iv||ct)，tmp+rename 原子写；解密异常返回 null。`MainActivity` 传 `vault = AndroidKeystoreVault(applicationContext)`。
  - 桌面 `DesktopEntitlementVault.kt`：Windows 走 JNA `Crypt32Util.cryptProtectData/cryptUnprotectData`（DPAPI 当前用户），前缀 `dpapi1:` + base64；非 Windows 或 DPAPI 异常退化为 `obf1:` + base64(XOR 固定 24 字节 KEY)；删 token 即删文件。`desktopApp/build.gradle.kts` 加 `net.java.dev.jna:jna-platform:5.14.0`；`Main.kt` 用 `DesktopStorageFile.defaultDataDir()` + `DesktopEntitlementVault(dataDir)`。曾试 PowerShell 5.1 调 .NET ProtectedData（~230ms/次可用但会闪控制台窗口）→ 改 JNA（aliyun 镜像可达，jna-platform-5.14.0.jar 下载成功）。
- **W4-C 单测**（`PersistenceAndVmTest.kt`）：`TestHost` 加 `var signatureValid = true` + override；`Fixture.vm(...)` 加 `vault`/`host` 参数；新增 `BrokenVault`（load/save 都抛并记 saveAttempts）与 `HardeningVmTest` 10 条（hostSignatureCheckDefaultsToTrue / activationStoresTokenOnlyInVaultNotInStateFile / vaultTokenIsReloadedAndReverifiedOnNextLaunch / legacyPlaintextEntitlementIsMigratedIntoVaultAndScrubbed / legacyPlaintextStillWorksInSessionWhenVaultCannotSave / brokenVaultDoesNotCrashAndSessionActivationStillWorks / restoreProReloadsFromVaultEachTime / integrityFailureDisablesProButKeepsCoreFlowAndData / integrityFailureWithValidVaultTokenStillNotPro / signatureRestoredReEnablesProOnNextLaunch）。首跑 1 失败（integrityFailure… 里 endOne 后 screen=PICK 致 openBackfill 无效 → 改先 `closePickToToday()` 再 openBackfill）→ `:shared:desktopTest` **202 tests, 0 failures**（D:\tools\logs\gradle_desktopTest_7_w4b.log）。
- **W4-D 桌面探针 `VaultProbe.kt`**（Gradle 任务 `vaultProbe`，`-PprobeLicense=<code>`）：临时目录 DPAPI/退路往返 + 传入许可码时 AppViewModel 全链路（明文迁移→vault→重启→篡改）。实测 `vaultProbe: os=Windows 11 prefix=dpapi1 roundtrip=true plaintextInFile=false cleared=true`；`vmProbe: launch1 isPro=true stateHasPlaintext=false vaultPrefix=dpapi1 vaultFile=true / launch2 (from vault) isPro=true / tampered vault isPro=false / vmProbe: OK`（D:\tools\logs\gradle_vaultProbe_2.log）。
- **W4-E Android 实机验证**（MuMu；`:androidApp:assembleRelease` → APK 3,206,134 B，SHA-256 `CC187907A706DA3D8B714063B2087BCF690E903ADFDC073CB3C70AD662C0077F`，v2 证书 `acc2204d…` 不变）：
  - dex 反查：明文摘要 `acc2204d…` 不在 classes.dex；掩码 A0/A1 在；`AppIntegrity` 类名不在（已混淆）；`entitlement.vault`、`shizhang.entitlement.v1` 在；`dpapi1` 不在。
  - `adb root`（uid=0）可读 `/data/data/com.shizhang.ledger/files/`。真包 `install -r` 数据保留 → ProSheet（无红字）→ `input text <lic2>` → 激活 → 「已激活 · 时账 Pro」；`entitlement.vault` 332 B（base64 密文、不以 SZ1 开头）、`shizhang_state.json` 968 B `entitlement:null`、`grep -c 'SZ1-'`=0；force-stop 冷启后 ProSheet 仍已激活（vault 读回）；EGG 月票页有「存长图」+「收好」。截图 `w4_01_egg_pro.png`、`w4_02_pro_activated_vault.png`。
  - vault 篡改：root 覆写为垃圾 base64（85 B）→ 重启 → ProSheet 回许可码输入态（未激活、不崩），点恢复购买 →「没有找到有效的许可记录。」；`logcat -b crash` 0 条。
  - 旧明文迁移：state 写回 `"entitlement":"<lic2>"`（1187 B，SZ1 计数 1，vault 仍垃圾）→ 启动 → ProSheet 已激活；vault 重写成 332 B 新密文、state 回 968 B `entitlement:null`、SZ1 计数 0。
  - 假签名重打包：`D:\tools\scratch\w4\repack_test.jks`（口令 repack123，alias repack）重签 → `repacked_signed.apk` 3,211,053 B，证书 `f7217279…`（DN CN=Repack Test）。卸载后装假包 → ONB1 底部 toast「安装包校验未通过，Pro 功能已暂停」（`w4_03a.png`）→ 走完 onboarding → 主线 62s → 做完了 +1（核心流程正常）→ 本月 → Pro 链接 → ProSheet 红字 + 许可码框（`w4_04_pro_degraded.png`）→ 输入 lic2 点激活 → 「安装包校验未通过，Pro 激活与恢复已停用。」（`w4_05_pro_degraded_block.png`）→ 恢复购买同提示 → EGG 仅「收好」无「存长图」（`w4_06_egg_degraded.png`）→ files 下无 entitlement.vault，crash 0 条。
  - 复原：卸载假包 → 装回真 release APK → 重走 onboarding → 激活 → 已激活（vault 332 B、state 471 B）。
- **W4-F 桌面 ProGuard 混淆**：
  - `desktopApp/build.gradle.kts`：`compose.desktop.application.buildTypes.release.proguard { isEnabled=true; version="7.7.0"; obfuscate=true; optimize=false; joinOutputJars=false; configurationFiles.from(file("proguard-desktop.pro")) }`（`configurationFiles += file(...)` 编不过，须 `.from(...)`）。
  - `desktopApp/proguard-desktop.pro`：keep `com.shizhang.ledger.desktop.{MainKt,RenderScreensKt,VaultProbeKt}` main、kotlinx.serialization 规则（同 Android）、`-keep class com.sun.jna.** { *; }` / `-keep interface com.sun.jna.** { *; }` / `-keep class * implements com.sun.jna.** { *; }` / `-dontwarn com.sun.jna.**` / `-dontwarn java.awt.**`。
  - `proguardReleaseJars` 成功（~60s，`gradle_desktop_proguard_2.log`，仅 duplicate META-INF/MANIFEST 提示）→ `desktopApp\build\compose\tmp\main-release\proguard\`：shared 业务/UI 类重命名为 `com/shizhang/ledger/a/b…`，desktopApp 为 a–f + MainKt 保留，data.* 保留原名。
  - `createReleaseDistributable` 首跑 jpackage `Input length = 1`（同 W1 的 UTF-8 argfile vs GBK 问题）→ 设 `$env:JAVA_TOOL_OPTIONS="-Dfile.encoding=UTF-8"` 后成功（`gradle_desktop_release_dist_2.log`）→ `desktopApp\build\compose\binaries\main-release\app\时账 TIME LEDGER\`。
  - `packageReleaseMsi`（同环境变量）**BUILD SUCCESSFUL in 25s**（`gradle_release_msi_1_w4.log`）→ `desktopApp\build\compose\binaries\main-release\msi\时账 TIME LEDGER-1.0.0.msi` **47,954,789 B**，SHA-256 `866BE5C13D1F4B6C9AA04393341614BD5C7B52FFCA5E237C0CE3A28B08224708`（较非混淆 62.7 MB 缩小约 15 MB；安装后 app 目录 40.76 MB，含 jna 1.8 MB + jna-platform 1.15 MB）。
  - **真实 exe 实测**（非注入）：写入测试态 state（1100 B，含明文 lic2，删除旧 vault）→ 启动 → 窗口「时账 TIME LEDGER」rect (1543,250)-(2295,1825) → PrintWindow 截图 `w4_msi_01_today.png`/`w4_rel_01_today.png`：TODAY 完整（+15、2 笔、选一件）；`entitlement.vault` 591 B `dpapi1:` 前缀、state 882 B、无 SZ1-。**当时会话已锁屏**（LogonUI 存在；GetForegroundWindow=0、GetCursorPos 0,0、OpenInputDesktop=NULL）→ mouse_event 到不了应用（点「本月 →」前后截图像素 diff=None，连点两次无效）；交互式点击走查在本机当前状态下不可做（W2 用 Attach API 注入是旧非混淆包的结论，本轮不重复）。
  - **无交互补证（用混淆 jar 直接跑）**：① `java -Djava.awt.headless=true -Dskiko.library.path=<app> -cp "<app>\*" com.shizhang.ledger.desktop.RenderScreensKt <out> 2` → 15/15 屏全部渲染（14s，`w4_render_obf.log`），与非混淆 `:desktopApp:renderScreens` 同机同参结果 **15/15 逐像素完全一致（diff=0）**（`D:\tools\scratch\w4\render_obf` vs `render_plain`）；与仓库 `screenshots\desktop\` 基线有小差异（mac 光栅化差异，非混淆版同差）。② 混淆 jar 跑 `VaultProbeKt <lic2>` → `vaultProbe: os=Windows 11 prefix=dpapi1 roundtrip=true plaintextInFile=false cleared=true` / `launch1 isPro=true stateHasPlaintext=false vaultPrefix=dpapi1 vaultFile=true` / `launch2 (from vault) isPro=true` / `tampered vault isPro=false` / `vmProbe: OK`（`w4_vaultprobe_obf.log`）→ 混淆后 isPro 判定、vault 读写、明文迁移、篡改降级全部成立。
  - **MSI 静默装/卸实测**（release MSI）：卸载旧装 rc=0 → `/i … /qn` rc=0（6s）→ `%LOCALAPPDATA%\时账 TIME LEDGER\{app,runtime,exe}` 安装 ✓ → 启动（2 进程）、截图 `w4_msi_01_today.png`（TODAY 正常）、明文稿迁移为 dpapi1 vault（591 B）、state 882 B 无 SZ1- ✓ → `/x {5F03678D-B2D3-33E1-88B2-0C4C4B3AFCCA} /qn` rc=0 → 安装目录删除、开始菜单/桌面快捷方式删除、`%APPDATA%\ShiZhang` 保留（账本 + vault 保留）✓。ProductCode 同为 `{5F03678D-B2D3-33E1-88B2-0C4C4B3AFCCA}`（同版本）。
  - **决定**：v1.0.0 Windows 最终发布采用混淆构建的 MSI（main-release）；非混淆 MSI 作为 W1/W2 中间产物留在 `main\msi`。测试后 `%APPDATA%\ShiZhang` 已还原 W2 备份（585 B，无 vault）。
- W4 结束：2026-12-17 02:49

### W5 多尺寸/字号 + 无障碍修补（W-07）+ 设计稿对照 + 桌面窗口图（02:49–03:31）

- **W5-A 多尺寸/字号走查（Android，MuMu 1080×1920 density 280 → 1dp=1.75px）**：脚本 `D:\tools\w5_android.py <cfg> [screens]`（`wm size` 改分辨率为逻辑 360×800/390×844/412×915，`settings put system font_scale` 改字号；7 屏：today/month/egg/pick/guide/backfill/edit）。6 套配置：`360_100`(630×1400)、`390_100`(683×1477)、`412_100`(721×1601)、`360_115`、`360_130`、`390_130`，截图在 `D:\tools\shots\android\w5\<cfg>_<screen>.png` + `_sheet_*` 拼图（`D:\tools\contact.py`），修复前原图备份 `w5\_pre\`。390/412/1.15 基本无问题；360/1.3 发现 2 处破版：
  - **W-05（已修）**：补一笔/改一笔的档位分值 `+0.5`/`-0.5` 在 1.3× 字号被折成两行、`−0.5` 被挤成两行 → `Overlays.kt` `TierSheetRows` 分值列 `Modifier.width(34.dp)` → `widthIn(min = 34.dp).wrapContentWidth(Alignment.End)` 且 `maxLines = 1`。重编 APK SHA-256 `0A7F10F1…39AA` → 360/1.3、390/1.3 的 backfill/edit 恢复单行 ✓；360/1.0 的 backfill/edit 修复前后逐像素比较**只有状态栏时钟区 (64,8)-(581,31) 不同**→ 回归无视觉变化 ✓。
  - **W-06（已修）**：① ONB1 在 360/1.3 时「＋ 15 分」文字折行裁掉「分」→ `ScreensOnboarding.kt` `AdjButton` `.padding(horizontal = 12.dp)`→`10.dp` + `Txt(maxLines = 1)`；② PICK 档位条副标题「什么都不做 · 睡觉 · 吃饭 · 通勤」在 1.3× 被硬裁（Clip）→ `Widgets.kt` `Txt` 新增 `overflow: TextOverflow = TextOverflow.Clip` 参数（默认值不变，全工程不回归），`ScreenPick.kt` `SlipRow` 的 `tier.eg` 传 `TextOverflow.Ellipsis`。重编 APK `63ECA11880537F9F61710D8E7E54218D27CC76DE30732B33E7E79B3FEDAAE6D3` → 360/1.3 重走 onboarding（`pm clear` → ONB1→ONB2→通知权限「允许」→3/3）截图 `360_130_onb1_fix/onb2_fix/onb3_fix.png`：±15 分单行完整、生活副标题显示省略号 ✓；补拍 360/1.3 的 running TODAY / RECEIPT / SLEEP 正常。
- **W5-B 无障碍审计（`docs\A11Y.md`，W-07）**：`D:\tools\w5_a11y.py`（`capture` 把每屏 clickable/desc 节点存 `D:\tools\scratch\w5\a11y\<name>.json`；density 1.75px/dp 复算）。16 屏 79 个可点节点，修完后**全部 ≥44dp**；修掉 5 类不合规：
  1. 补一笔/改一笔档位行 `580.6×40.0dp` → `Overlays.kt` `TierSheetRows` 行高 `40.dp → 44.dp`（现 580.6×44.0）；
  2. 「−」圆形按钮 `38.9×46.9dp` → `Overlays.kt` `MinBtn` 外层透明 `Box(Modifier.size(44.dp).tap(onClick))` 包住原 32dp 圆圈（视觉不变；现 − / ＋ 均 48.0×48.0）；
  3. PICK 底部「拿不准？/ 先看看账」`48.0×42.9dp`（48dp 触控外扩被屏幕底边截掉）→ `ScreenPick.kt` 底部链接 `Row` 加 `.heightIn(min = 44.dp)`（现 48.0×48.0）；
  4. TODAY 账目行 EntryRow 2 笔以上时 `572.6×29.1dp` → `ScreenToday.kt` `EntryRow` `padding(vertical = 6.5.dp) → 14.dp`（现 45.1dp；视觉上账目行更松，列表可滚动）；
  5. `contentDescription`：TODAY 睡点胶囊 → `睡点 HH:mm，点按手动打票`/`手动打票`；补一笔/改一笔关闭「×」→ `关闭`（两处）；月账本月票印章 → `翻开月票彩蛋`（文字按钮以文字作无障碍名，不重复加 desc，全量表见 `docs\A11Y.md`）。
  - 复盘口径：uiautomator 对 `Modifier.clickable` 会报告扩到 48dp 的触控 bounds（所以单行时显示 48、两行相邻时才暴露真实 29.1）；`full_screen` 节点为浮层遮罩不算触控区。
  - APK 轨迹：+W-05 `0A7F10F1…39AA` → +W-06 `63ECA118…E6D3` → +W-07 首批 `B9CE0222…2E09` → +PICK 底栏 `19BAEF54…94FD` → +EntryRow 行高 **`A31ED174774A60EE2DF685F6D962A481758F65E46DBB16F890921512D853F123`**（3,206,134 B，当前模拟器已装、W6 将重出终版）。每次 `gradlew.bat :shared:desktopTest :androidApp:assembleRelease` BUILD SUCCESSFUL（`gradle_w5_a11y*.log`）。
  - 现象：模拟器回桌面会自动把 `user_rotation` 置 1（横屏 1097×617dp），横屏下 PICK 页放不下（`拿不准？` 被截）；竖屏是目标形态，每次进 App 前 `settings put system user_rotation 0`（记 KNOWN_ISSUES / D-34）。
- **W5-C 与设计稿逐屏并排对照（`docs\reference\design\01_onb1…13_egg`，390×844）**：`D:\tools\shots\w5\design_cmp\<ref>__vs__<ours>.png`（13 对；我们侧用 `screenshots\desktop\` 最新渲染缩到 390×844）。
  - **差异 1（已修，fixture）**：01_onb1 渲染出 `00:00`、预设无高亮，设计稿/真实首启是 `00:30` 高亮 → `RenderScreens.kt` `off = AppData(onboardingDone = false, bedMinutes = 0)` → `bedMinutes = 30`（AppData 默认 30）→ 重渲染 `01_onb1` 显示 `00:30`、`00:30` 深色高亮、表针 00:30 ✓。
  - **差异 2（有意）**：TODAY 账目行 / 补一笔·改一笔档位行比设计稿高（44dp vs ~29/40dp）= W-07 触控区修补；PICK 底部链接行抬高 ~4dp。
  - **差异 3（fixture/文案，不改）**：ONB2 票面 `12.16 · NO.350`（设计稿 `12.16 周三 · NO.01`）；PICK IDLE 无副标题（设计稿「玩就玩了。接下来呢？」；我们的 DONE 态副标题走 `doneLine(tier)`）；RECEIPT/MONTH 的数值来自不同 fixture。
  - 其余：ONB2 版面、PICK FIRST/IDLE、TODAY running、RECEIPT、SLEEP、MONTH、BACKFILL、EDIT、GUIDE（含「知道了」主按钮）、EGG 与设计稿一致 ✓。
- **W5-D 桌面 1280×720 窗口图**：`RenderScreens.kt` 新增第三参 `window`（`-Pmode=window`，`shotWindow`：真实 `App(vm)`（desktop=true → `#15120E` 深底 + 390dp 内容列居中）在 `ImageComposeScene(1280, 720, Density(1f))` 离屏渲染，等价 1280×720 窗口 100% 缩放；不做 `--board` 纸板底，延续 D-02）。`gradlew.bat :desktopApp:renderScreens -PoutDir=release\store\windows_direct\screenshots -Pscale=1 -Pmode=window` → 8 张 1280×720：`01_onb1 / 02_pick_first / 03_today_running / 04_today_ended / 05_receipt / 06_month / 07_backfill / 08_guide`（`render_win_store_w5b.log`；人工看过 03、01）。同次重渲染 `screenshots\desktop\` 15 张（含 W-05/06/07 版面 + ONB1 修正）。
- **W5-E 模拟器善后**：`settings put global auto_time 1` 恢复（date 回 2026-12-17 03:23）；`pm clear` 后按真实日期重走 onboarding（下一步×2 → 允许通知 → 主线 上手 → 做完了 0′ 不记 → 返回 TODAY）→ 补一笔（主线·上课 30′ +30）→ 本月 → Pro 链接 → 输入 lic2 → 激活「已激活 · 时账 Pro」→ 关闭→回到今天。终态：TODAY 2026-12-17 +30 1 笔、Pro 已激活（`entitlement.vault` 332 B、`shizhang_state.json` 466 B，`grep -c SZ1` 均 0）；`wm size/density` 已 reset、font_scale=1.0、user_rotation=0。
- W5 结束：2026-12-17 03:31

### W6 三端产物重出 + 归档刷新（03:31–03:37）

- **Android 重出**：`gradlew.bat :shared:desktopTest :androidApp:assembleRelease :androidApp:bundleRelease --console=plain` → BUILD SUCCESSFUL（`gradle_w6_android.log`；test UP-TO-DATE 202/0）。APK 复用 W5 终版（W-05/06/07 全含，R8 惰性未重跑）`A31ED174774A60EE2DF685F6D962A481758F65E46DBB16F890921512D853F123`，3,206,134 B → 复制 `dist\android\时账_TIME_LEDGER_v1.0.0.apk`；新 AAB `13F907BF3CC01B06E55405DBBB3EAC55A683488232ABC56B506F568D4DAF763B`，4,912,837 B → `dist\android\时账_TIME_LEDGER_v1.0.0.aab`。R8 mapping 复制到 `secure\mapping\v1.0.0\mapping_v1.0.0.txt`（SHA-256 `4EBB08866763B028DFD8EF76FEFCE94E9499D3269B670E85B6E880966E76C574`，23,354,768 B，不入归档）。
- **Android 校验**（日志 `D:\tools\logs\w6_*.txt`）：`apksigner verify --print-certs -v` ✓ v2 方案，证书 SHA-256 `acc2204d5f370d7707bf67ed124e38d2ed25983f6149e382f0f2de668d33f0a8`（`w6_apksigner.txt`）；`aapt2 dump badging` versionCode=1 versionName=1.0.0 minSdk 26 targetSdk 35（`w6_aapt2_badging.txt`）；权限 POST_NOTIFICATIONS / RECEIVE_BOOT_COMPLETED / SCHEDULE_EXACT_ALARM / WRITE_EXTERNAL_STORAGE(maxSdkVersion 28) + 自动生成的 DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION（`w6_aapt2_permissions.txt`）；manifest 树（`w6_aapt2_xmltree.txt`）；`jarsigner -verify` rc=0（`w6_jarsigner.txt`）；`keytool -printcert -jarfile` AAB 签名证书 SHA-256 `AC:C2:20:4D:…:F0:A8` ≡ 上述指纹（`w6_keytool_aab.txt`）。
- **MSI 重出（踩坑 + 复核）**：
  - 首次只跑 `gradlew.bat :desktopApp:packageReleaseMsi` → 03:33:47 产出 47,958,885 B、SHA-256 `C4BB360A…F4D6`（`gradle_w6_msi.log`）。核对发现日志里**没有** `createReleaseDistributable`，且 `main-release\app\时账 TIME LEDGER\app\` 里的 `shared-desktop-1.0.0-f2bec066…jar` 仍是 02:41 W4 旧产物（proguard 输出目录已在 03:33 刷成 `5b3b424f…`）→ 该 MSI 疑似打包旧 app，作废。
  - 改跑 `gradlew.bat :desktopApp:createReleaseDistributable :desktopApp:packageReleaseMsi`（`$env:JAVA_TOOL_OPTIONS="-Dfile.encoding=UTF-8"`）：`createReleaseDistributable` 执行（4s，app 目录刷新为 `shared-desktop-1.0.0-5b3b424f…jar` 2,344,565 B，03:34:27）但 `packageReleaseMsi` 判 UP-TO-DATE 未重打（`gradle_w6_msi2.log`）。→ 删除旧 `…\main-release\msi\*.msi` 再跑 `:desktopApp:packageReleaseMsi`（23s，`gradle_w6_msi3.log`）→ **`时账 TIME LEDGER-1.0.0.msi` 47,958,885 B，SHA-256 `F29B9C00870B9854F9FDB161772CF4F2C9C49D864A86C76B5C7BE55B8276F9CB`** → 复制 `dist\windows\时账_TIME_LEDGER_v1.0.0_x64.msi`。
  - **内容实证**：`msiexec /a <msi> /qn TARGETDIR=D:\tools\scratch\w6\msi_extract` rc=0 → 解出的 `app\shared-desktop-1.0.0-5b3b424f…jar` SHA-256 `FB8FAA4645655B644EEF566036259C693C46D0A2CBE691504B8F7301136CF984` = 构建目录 app 内同名文件（逐字节一致）；再用该 app 目录跑混淆 jar `RenderScreensKt D:\tools\shots\w6\obf_render 2`（`w6_render_obf.log`）→ 15 张 780×1688，与 `screenshots\desktop\`（W5 用 W-07 版面重渲染）**15/15 逐像素一致（diff=0）** → 确认 MSI 内 app 含 W-05/06/07 全部改动。W4 旧 MSI `866BE5C1…4708`（47,954,789 B）作废。
- **`dist\windows\README.md` 重写**：产物/大小/SHA、构建环境、安装卸载命令（`msiexec /i|/x … /qn`）、安装目录 `%LOCALAPPDATA%\时账 TIME LEDGER\`、数据目录 `%APPDATA%\ShiZhang\`（卸载保留）、截图目录 `%Pictures%\时账`、vault 迁移说明、验证范围与未做项（ARM64、Win10、代码签名/SmartScreen、锁屏会话限制）。
- **归档脚本 `scripts\package_release_archive.py`**：docs 拷贝清单加 `docs/A11Y.md`；manifest `builtAt` → `2026-12-16（macOS）/ 2026-12-17（Android、Windows）CST`、`platform` → `mac-ai (macOS arm64) + OLIVER (Windows 11 x64)`；`artifacts.android` 新增 `apkSize/apkSha256/aabSize/aabSha256`（现算）；`artifacts.windows` 从 `NOT_BUILT` 改为 `BUILT` + `msi/msiSize/msiSha256/arch/note`（从 `dist\windows\*.msi` 现算，无 MSI 时退回 NOT_BUILT）。
- **归档重建**：`python scripts\package_release_archive.py` → `release archive rebuilt: release\v1.0.0 (104 files)`；核对 `windows\` = 新 MSI + README、`android\` = APK+AAB、`macos\` = dmg（68,181,680 B，未重编）、`store\windows_direct\screenshots\` 8 张；`SHA256SUMS.txt` 104 行逐行复算 **0 不符**；`manifest.json` tests total=202 failed=0（breakdown 含 DayRolloverTest 22 / HardeningVmTest 10 / LedgerEngineTest 34 …）。
- W6 结束：2026-12-17 03:37

### W7 文档同步（03:37–03:41）

- **`docs\验收报告.md` 全量更新**：§1 产物表换最终值（APK 3,206,134 / `a31ed174…f123`；AAB 4,912,837 / `13f907bf…763b`；mapping 23,354,768 / `4ebb0886…c574`；MSI 47,958,885 / `f29b9c00…f9cb`；DMG 不变）；§2 单测 187→**202/202**（+HardeningVmTest 10，ViewModel 42）；§3.1 Android 改 ✅ 实机（MuMu 走查摘要 + 通知/闹钟/16m36s/前台不弹通知/MuMu 拦 BootReceiver + W-01..W-07）；§3.3 Windows 重写为 ✅（构建/踩坑/W4+W6 装·卸·启动/走查/窗口/锁屏限制）；§3.4 Pro 更新（Keystore/DPAPI 实测 + 假签名降级）；§4 对照表逐项改状态（签名自校验 ✅、entitlement 加密 ✅、桌面混淆 ✅、多尺寸/无障碍 ✅、桌面窗口图 ⚠️ 改 1280×720 8 张、Android 真机截图 ✅）；§5 未达成项重写为 10 条；§6 Owner TODO 重写；**新增 §7「Windows 续作（2026-12-17）」**：7.1 阶段与工时表（W0–W8）、7.2 缺陷表 W-01…W-07、7.3 DoD 逐项打勾（10h 工时项留待收尾按实测打勾）。
- **`docs\KNOWN_ISSUES.md` 重写**：A 节改为 9 条仍存在的限制（MuMu 非真机 / BootReceiver 被 MuMu 拦 / SCHEDULE_EXACT_ALARM 16m36s / 前台不弹通知 / MuMu 回桌面转横屏 / Windows 锁屏限制 / MSI 未代码签名 / macOS DMG 未重编 / 360×1.3 最紧组合）；B 节保留功能边界并新增 `obf1:` 退路、XOR 掩码常量、桌面混淆、截图来源；C 节 Owner 必做更新（删「Windows MSI 未构建」要求，新增真机补测、可选签名/公证/CI）。
- **`docs\DECISIONS.md`**：新增 **D-35**（MSI 重出口径：必须 createReleaseDistributable + 检查/删旧 msi 重打 + msiexec /a 解包逐字节核对 + 混淆 jar 15 屏逐像素；macOS dmg 不重编）、**D-36**（归档脚本 manifest 动态化 + A11Y.md 入包）；D-15 行加「已被 Windows 续作更新」注记。
- **`docs\HARDENING.md` 重写**：最终包复扫表（APK/AAB/mapping/敏感串）；新增 §3 签名自校验（AppIntegrity，XOR 掩码、失败降级实测）、§4 EntitlementVault（Android Keystore AES-GCM / Windows DPAPI via JNA / `obf1:` 退路，实测数据）、§5 桌面 ProGuard 混淆与实证、§6 流程安全、§7 局限。
- **`docs\HARDENING_VERIFY.txt` 重写**：14 节——apksigner 完整输出（W6 日志原文）、AAB jarsigner/keytool、badging/permissions/xmltree、APK 81 文件/AAB 91 文件、dex 扫描（`PRIVATE KEY` 0、`acc2204d` 0、A0/A1 掩码还原=证书指纹、`entitlement.vault` 2、`shizhang.entitlement.v1` 1、`dpapi1` 0）、mapping 抽查（202,269 行/135 条）、Android 实机加固实测、桌面混淆实证（15/15 diff=0、VaultProbe 全文）、MSI 实证（解包共享 jar SHA `FB8FAA46…` 一致）、最终产物 SHA/size、macOS 旧记录、归档校验。
- **`README.md`**：标题去「CI 构建」；JDK 行补 Windows 路径；构建段改 202 条 + Windows 实测步骤（JAVA_TOOL_OPTIONS、createReleaseDistributable+packageReleaseMsi、删旧 msi 提醒）+ 安装/卸载命令；数据表重写（分列状态文件/Pro 授权密文/小票：Android Keystore、Windows DPAPI `shizhang_state.json`+`entitlement.vault`、macOS/Linux `obf1:`）；测试 202 breakdown；文档索引加 `docs/A11Y.md`；screenshots 行说明 android 真机截屏。
- **`release\store\windows_direct\README.md` 重写**：实测状态（MSI 大小/SHA、装/卸/启动/DPAPI/15 屏一致）、安装步骤（静默/卸载/数据保留/1638 提示）、商店图 8 张说明、验收 checklist。
- **`docs\RELEASE_GUIDE.md`**：结论行、渠道表 Windows 行改 ✅、Android APK 大小/SHA 改最终值、§4 Windows 重写（已构建可分发 + 重构建步骤）。
- **归档刷新**：改完全部文档后重跑 `python scripts\package_release_archive.py` → `release\v1.0.0` 104 files；`SHA256SUMS.txt` 104 行逐行复算 **0 不符**。
- W7 结束：2026-12-17 03:41

### W9 交互动效 + 分类体系提案（2026-12-17 10:34–10:40，约 6 分钟）

- **需求**：① 交互加不花哨但有「按下/选定」手感的动效，尤其 PICK 选分类的时间；② 重新审视 5 个分类命名/覆盖面（参考他人分类法、命名讲究），并规划自定义分类 + 自定义权重。
- **动效**：
  - `Widgets.kt`：新增 `Modifier.tap(pressScale: Float = 0f, onClick: () -> Unit)`（`collectIsPressedAsState` + `animateFloatAsState` spring MediumBouncy/MediumLow，`graphicsLayer` 缩放 `1 − 0.03×pressScale`）。**坑**：`pressScale` 必须放最后一位 Kotlin 尾 lambda 才能 `.tap { }`，放参数首位后 `.tap {}` 全部不绑定 → 统一改为 `tap(pressScale = 0f, onClick)` 并把 6 处位置参调用改为命名参 `onClick = onClick`。
  - `ScreenPick.kt` `SlipRow`：`picked` 时 scale 1→1.055（spring 340/0.42）、旋转回正到 20%、`drawWithContent` 白色 flash 0.34（tween 110ms）、`HapticFeedbackType.LongPress`，150ms 后 `onClick()`；`tap(pressScale = 1.8f)`。
  - `Overlays.kt`：`TierSheetRows` 拆出 `TierSheetRow`，高亮弹簧控制底色/3dp 色条/● 与 1.2% 放大，`tap(pressScale = 1.2f)` 对未选中行带触觉；`MinBtn`(1.6)、`preset`(1.2)、`editOk`(1.2)、`activateLicense`(1.2)、`restorePro`(1.2) 加 pressScale。
  - `ScreenToday.kt`：`DoneButton`(1.3)、`EntryRow`(0.8) 加 pressScale。`ScreensOnboarding.kt` 命名参适配。
- **验证**：`gradlew :shared:desktopTest` rc=0 BUILD SUCCESSFUL 17s（`D:\tools\logs\gradle_w9_anim_test.log`，202 条）；`gradlew :desktopApp:renderScreens -PoutDir=D:\tools\shots\w9\render -Pscale=1 -Pmode=screens` rc=0 → 15 张静帧（`render_w9.log`），确认动效改动不改变静止态版面。未上机看动态效果、未重出 APK/AAB/MSI。
- **分类研究**（见提案 §1）：时间日志 App（一级<7/二级<30/事务性命名/睡眠单列）、RescueTime（分类+可覆盖生产力评分）、Rize（分类属性）。整理 `docs\分类体系提案.md`：现状五点问题（命名不同层/创作配负分冲突/覆盖漏项/粒度不齐/权重不透明）、七分类×五权重双轴草案、命名规则、PICK 布局方案、`CategoryDef`/`weightOverrides` 数据模型与 P1–P3 落地顺序、3 个待拍板问题。**代码未改分类**。
- **决策**：DECISIONS 新增 D-37（动效口径）、D-38（分类解耦方向 + 推翻交接稿不做自定义档位/汇率）。
- W9 结束：2026-12-17 10:40（工作未满 10 小时：本轮仅约 6 分钟；总计 W0–W9 约 3 小时 13 分钟，DoD 工时项仍未勾）
### W10 分类体系 2.0 落地：七分类首屏 + 自定义分类/权重（2026-12-17 10:41–12:01，约 1 小时 20 分钟）

- **用户三拍板**（W9 提案讨论后）：①七个一级名用提案套：正事/成长/健康/生活/关系/兴趣/消遣；②7 张全摆上（动效做好）；③「自定义」就是加一个一级名让用户自己扩展；工时项按用户「至少0小时」关闭。
- **领域/数据层**：
  - `Tier.kt`：`Tier` 扩 7 个（旧 key `main/invest/life/create/fun` 沿用，新增 `health/relation`；cn/例项/默认计时名按提案重命名）；`RATE_ORDER`、`INCOME_TIERS/EXPENSE_TIERS/NEUTRAL_TIERS`、`CUSTOM_COLORS`（8 色）、`rateLabelOf`/`ratePerHourText`、`Category`（含 `isFun`）、`Tier.toCategory(override)`/`CustomCategory.toCategory()`、`Catalog(customs, overrides)`。
  - `Models.kt`：`CustomCategory`；`RunningState.rate` 快照；`ReceiptRow.cn/color`；`DaySummary.neutral`；`AppData.customCategories/weightOverrides/nextCustomId`（全都有默认值，旧存档可读）。
  - `Rules.kt`：`scoreOf(minutes, rate)`；`runHint/tierTotals/runningScore/netNow/buildReceiptRows/buildSummary/triggerReceipt` 加 `catalog`（默认 `Catalog.NONE`）；`buildReceiptRows` 返回 `ReceiptRows(income, expense, neutral)`，行内带显示名/颜色，未知 key 按 score 正负归栏、名兜底「自定义」；`scaleSides(summary)` 按行得分符号合计；`doneLine` 加 health/relation 与兜底。
  - `LedgerEngine.kt`：`startCategory/backfillCategory/editCategory`（Category 版，Tier 版保留委托）；`settleRunningAt` 用 `rate ?: Tier.of(tier)?.rate`；`addCustomCategory`（trim 截 4 字、rate 夹 −2..+2 吸 0.25、key `c{nextCustomId}`）、`deleteCustomCategory`、`setWeightOverride`（回调默认值即移除覆盖）；`triggerReceipt/rolloverIfNeeded` 加 `catalog`。
- **UI**：
  - `AppViewModel.kt`：`catalog` 派生；`OverlayState.Custom` + `customMode`（0 列表/1 新建/2 内置权重，函数 `gotoCustomMode`——`setCustomMode` 与属性 setter JVM 签名冲突改名）；`startCategory/startTier`、`openCustom/addCustomAndStart/addCustomCategory/deleteCustomCategory/setWeight`；`openBackfill/openEdit` 改存 `catKey`，`backfillSelectCat/editSelectCat`（旧 `*Tier` 委托）。
  - `ScreenPick.kt` 重写：`BoxWithConstraints` 三档密度（≥800/≥660/更矮：hero 200/158/116dp、票高 52/44/44dp、gap 6/5/4）；7 内置 + 自定义共 8 行；选中票 pop 1.06 spring + 回正 + 110ms 暖白闪 + 其余 dim 0.42 + 触觉 + 150ms 后回调；`LaunchedEffect(vm.overlay)` 在面板打开时清 `pickedKey`（关掉面板票板不残留选中/变暗态）。
  - `Overlays.kt`：Guide 文案七分类；`TierSheetRows` 走 `vm.catalog.all`（max 264dp 可滚动）；`CustomOverlay` 三页（列表/管理删除、新建、内置权重）。
  - `ScreenToday.kt`/`ScreenReceipt.kt`/`Icons.kt`：RunCard/EntryRow 改 Category；小票中性栏逐行、天平色块按行取色、新文案；新增 health/relation/custom 图标。
  - `RenderScreens.kt`：`shot()` 加 `widthDp`；新增 `-Pmode=probe` `probeShots()` 10 张；15 屏夹具改 `OverlayState.Backfill("main",30)` / `Edit(3,"fun")`。
- **验证**：
  - 单测：`:shared:desktopTest` **224 / 224**（新增 `W10CategoryModelTest` 14 + `W10ViewModelTest` 8；`D:\tools\logs\w10_test3.log` BUILD SUCCESSFUL 8s）。首轮 3 个失败均为测试预期写错（nextCustomId 计数、`scaleSides(entries)` 与 summary 分栏口径差、`w10Now(22,0)` 参数位），修正后全绿。
  - 截图：15 屏 `screenshots\desktop` 重渲染（scale=2，`render_w10_desktop15.log`）；窗口图 8 张 `release\store\windows_direct\screenshots` 重渲染（scale=1，`render_w10_window.log`）；`store\common\screenshots_1080x1920` 12 张按新 780×1688 重合成（PIL，沿用旧图外框底色与 (150,116) 贴位）；probe 10 张（`D:\tools\shots\w10\probe`，`render_w10_probe.log`）人工逐张看过：720/640/360×640 八行票全部完整、无裁切；自定义空态/列表/新建/权重四页版式正常；自定义分类今日页、小票收入行与天平显示正常。
  - 产物重出：Android `assembleRelease + bundleRelease` → APK **3,238,902 B** `93bd176b8ba7de15fd1c857d5c7997a45d601cb4f9b3bc71ff0de5cd2a491ea4`（apksigner Verifies，v2 true）、AAB **4,977,379 B** `15c0294ce56a20144481d22ecda03dd1d6f73ce7cb149ff81e47627ba3fad381`、mapping 23,996,075 B `297be985…0a13`（`w10_android.log`）；Windows 删旧 msi 后 `createReleaseDistributable + packageReleaseMsi` → MSI **48,057,189 B** `4a6af5ba0c7c2865acd37e43203833dd96cc6a349558743109a754416304b9b9`（11:58，`w10_msi.log`）；`msiexec /a` 解包 `shared-desktop-1.0.0-695825c8…jar` 2,407,588 B `C8F23599…F236F` 与构建目录一致。DMG 不重编。
  - 文档：DECISIONS +D-39/40/41；分类体系提案加「已拍板并实施」状态；README/A11Y/KNOWN_ISSUES/验收报告 §7.4/store 中英文案/发布说明/dist windows README 同步；归档重跑 `package_release_archive.py`。
- **未做**：Android 真机/MuMu 重走新界面；Android 软键盘弹起时新建面板高度实测；自定义面板删除/行点击真机点击；动效录屏（静帧无法呈现帧间）；混淆 jar 未再做 15 屏逐像素比对；MSI 未重做装/卸与交互走查（沿用 W4/W6）。
- W10 结束：2026-12-17 12:01

### W11 动效打磨：选中反馈、面板入场与防误触（2026-12-17 12:05–12:58，约 53 分钟）

- **用户口径**：认可 W10 七分类 + 自定义/权重标准，要求把交互动效做好一点——「不需要特别华丽，但是要耐看、耐用」。
- **统一 token / 静帧模式**：
  - 新增 `ui/theme/Motion.kt`：`Press`（0.78/900）、`Select`（0.64/480）、`Sheet`（0.88/380）、`Soft`、`FadeIn 150ms / FadeInMed 190ms / FadeOut 150ms / FadeOutFast 120ms / Quick 90ms`、`SLIDE_IN_MS 200 / SLIDE_OUT_MS 130 / SCREEN_MS 180`；`LocalMotionEnabled` 组合局部默认 true。
  - `AppViewModel`：`instantRender`（默认 false）+ `debugInstant()` / `debugAnimate()`；`debugPresent()` 会置 `instantRender = true`；`App()` 用 `LocalMotionEnabled provides !vm.instantRender`。`RenderScreens.shot()/shotWindow()` 先调 `vm.debugInstant()`，静帧/截图直达终态。
- **交互反馈**：
  - `Widgets.tap` 默认弹簧改 `Motion.Press`（阻尼 0.78，去掉 MediumBouncy 的多余回弹）；`PrimaryButton`、ONB `AdjButton` 补 `pressScale`。
  - `ScreenPick.SlipRow`：选中 pop 1.06→1.045、新增上提 2dp、回正/变暗改 `Motion.Select` 与 `LinearOutSlowInEasing` 140ms、暖白闪 0.34→0.26/90ms；`onPickStart` 改 `() -> Boolean`，父级在 `pickedKey == null` 时同步置位并返回 true，子级只有拿到 true 才触发触觉与 `delay(150)` 回调——修复同一帧连点两张票可能双触发 `onClick()` 的竞态。
  - `Overlays`：`Mask` 改为入场遮罩 190ms 淡入 + 底部 sheet 从自身高度 60% 上滑（`Animatable` 只读于 draw/graphicsLayer，不驱动内容重组）/ 居中卡片 0.94→1 放大淡入；`OverlayHost` 用 `AnimatedContent(contentKey=面板类型)` 退场 150ms 淡出；`CustomOverlay` 三页共用一张 `SheetCard`，页间 `AnimatedContent` 整页横推 200ms + `SizeTransform` 高度 spring（包一层 Column 防止多子项叠放）；`TierSheetRow` 高亮改 `Motion.Select`、放大 1.2%→0.8%；补一笔 6 个时长预设底色/描边/字色 140ms `animateColorAsState`；分钟数/新建权重/内置权重行数字 `ValuePulse` 轻弹（0.9→1，阻尼 0.56/560，约 4%）；新建颜色圈/色点缩放淡入。
  - `App`：屏间切换 `Crossfade` 180ms；过渡期间 `screenAnim` 210ms 全屏消费指针事件，防止手指落到正在退场的旧屏按钮上；ProSheet 退场淡出；Toast 上滑+淡入/淡出（`SizeTransform` snap 不裁字）。
- **动效验证工具**：`RenderScreens` 新增 `-Pmode=motion` `motionShots()`：按 16ms 步进推进虚拟时间轴并手动 `Snapshot.sendApplyNotifications()`，抓取 open/close/backfill/custom 三页 29 帧（`D:\tools\shots\w11\motion`，`w11_motion_render3.log`）。
- **验证**：
  - 单测：`:shared:desktopTest` **225 / 225**（新增 `W11MotionTest` 1 条：`instantRender` 默认 false、`debugInstant/debugPresent` 置 true 且不影响状态机；`D:\tools\logs\w11_test2.log`）。
  - 动效帧人工查看：首版发现两处问题并修掉——① `AnimatedContent` 内容直接铺多个子项导致自定义三页叠字/高度被压扁（m4 发现）→ 包 `Column(Modifier.fillMaxWidth())`；② 三页 1/5 宽横移 + 淡入造成两页文字重叠发脏 → 改为整页横推（同缓动同速，首尾相接不叠字）。终版中间帧可见遮罩淡入 + 底部 sheet 上滑、三页横推、关闭淡出；落稳帧 `m6/m16/m20/m25/m28` 与静态 probe 对应页一致。
  - 静帧回归：probe 10 张（`D:\tools\shots\w11\probe`，`w11_probe2.log`）、15 屏 `screenshots\desktop`（scale=2，`render_w11_desktop15.log`）、8 张窗口图 `release\store\windows_direct\screenshots`（`render_w11_window.log`）、1080×1920 商店图 12 张 PIL 重合成（外框保留、780×1688 贴 (150,116)）；抽看 `04_pick_idle`、`12_guide`、`15_pro`、`p5/p6/p8`、`02_pick` 与 W10 一致。
  - 产物重出：Android `assembleRelease + bundleRelease` → APK **3,271,670 B** `55fec9af299b79a031b921989b65c11174e5344ae40ec8da3db0366d9ec8b7af`（apksigner **Verifies**，v2 true）、AAB **5,063,256 B** `d56f5517e0c8d3507054792f33c6d1118afcf16bc8cac5d0dc89682adddad4bb`、mapping 24,999,928 B `8f9f93d6439686b3c3a6b56a25dab5aab2041e259b1359151ad72cbaa81be7ae`（`w11_android.log`）；Windows 删旧 msi 后 `createReleaseDistributable + packageReleaseMsi` → MSI **48,266,085 B** `ab356e3744a8c9e063df2165e6030c236daf8aa75d90f9424575d7aad2d0150d`（12:52，`w11_msi.log`）；`msiexec /a` 解包 `shared-desktop-1.0.0-57373288bcb623736a5a3f61daed5ea.jar` 2,427,213 B `574126490a8e1806c9e7eb5e7a25e9f8622832ad27257a80452d2927924f9086` 与 `tmp\main-release\proguard` 产物一致；DMG 不重编；归档重跑 `package_release_archive.py` 104 文件、`SHA256SUMS.txt` 复算 0 不符。
  - 文档：DECISIONS +D-42；WORKLOG +W11；验收报告产物表/测试数/§7.5；README、A11Y、KNOWN_ISSUES、store release notes、windows_direct README、dist/windows README 同步。
- **未做**：Android 真机/MuMu 观察动效与触摸手感、Android 软键盘弹起实测；真机 60fps 帧率/耗电测量；系统「减弱动态效果」适配；MSI 重装/交互走查（沿用 W4/W6）。
- W11 结束：2026-12-17 12:58

### W12 动效升级：更明显的选中反馈、纸页式屏间过渡与 60fps 动效视频（2026-12-17 14:05–14:36，约 31 分钟）

- **用户反馈**：「我说的动效呢，很重要」——W11 交付只给了静帧，且部分反馈偏轻（选票 1.045、仅 150ms 就被切屏截断；屏间 Crossfade 叠影），这次把动效作为核心交付并给出可播放视频。
- **调参与实现**：
  - `Motion.kt`：`Press 0.72/900`、`Select 0.62/460`、新增 `Pop 0.50/400`、`Sheet 0.80/360`、`SCREEN_MS 220`、`PICK_HOLD_MS 260`；`Soft 0.90/520`。
  - `ScreenPick.SlipRow`：选中弹起 1.06（`Pop`）+ 上提 4dp + 右抽 3dp（阻尼 0.55/420）+ 反向轻甩 `-0.25×原倾角` + 暖白闪改 `Animatable` 1→0（340ms 淡出、峰值 0.38，不糊字）+ 其余票 0.34 变暗、0.985 缩小；按压 `pressScale 2.4`（按下缩约 7.2%）；`delay(260ms)` 后再进入，保留同步 `Boolean` 连点守卫。
  - `App`：屏间 `Crossfade` 改为 `AnimatedContent` 整页滑入——新屏像纸张从底部滑入 220ms（`SCREEN_MS`，返回时从顶部滑入），旧屏原地垫底；输入屏蔽改为 260ms。初版试过「淡入 + 小位移」，film 逐帧发现两屏半透明叠影发脏，遂改为不透明整页滑入。
  - `Overlays`：`Mask` 底部 sheet 从 72% 高度滑入、居中卡片 0.92 放大 + 上浮 10dp 淡入；`TierSheetRow` 高亮放大 1.4% + 右移 2dp + 右侧圆点 0.5→1 弹入；`ValuePulse` 改 0.82→1（阻尼 0.42/420，约 6% 回弹）；新建颜色圈 0.6→1 + 2dp 描边、色点 1.15×、按压 1.8。
  - `RenderScreens`：新增 `-Pmode=film`：`ImageComposeScene.sendPointerEvent` 注入真实按下/抬起（`PointerType.Touch`），按 60fps 输出 JPEG 序列并手动 `Snapshot.sendApplyNotifications()`；三段：`s1_pick` 144 帧 2.4s（点「成长」→ 选中反馈 → 今日页）、`s2_custom` 384 帧 6.4s（点「自定义」→ 列表/新建/权重三页横推，新建页点 ＋ 使权重 0.5→0.75、点第 6 色，权重页 1→1.25→1）、`s3_backfill` 216 帧 3.6s（打开补一笔 → +15 两次 → 预设 90′ → 关闭）；共 744 帧 12.4s。ffmpeg 编码 `dist\motion\时账_W12_动效演示_60fps.mp4`（924,791 B，390×844 h264 60fps）与 `dist\motion\时账_W12_动效预览.gif`（1,538,940 B，260 宽 20fps）。
- **验证**：
  - 单测 `:shared:desktopTest` **225 / 225**（`w12_test.log`，无新增测试）。
  - 逐帧检查 film：s1 按下/回弹/闪白/其余变暗/今日页整页滑入无叠影；s2 三页整页横推、新建页 ＋ 与色点点击响应、权重数字脉冲、关闭淡出；s3 底部上滑、数字与预设切换、关闭淡出；确认无叠字与裁切。静帧回归：15 屏 `screenshots\desktop`（`render_w12_desktop15.log`）、probe 10 张 `D:\tools\shots\w12\probe`（`w12_probe.log`）、窗口图 8 张 `release\store\windows_direct\screenshots`（`render_w12_window.log`）、1080×1920 商店图 12 张重合成；抽看 `10_backfill`、`p6_custom_create` 正常（选中行右移 2dp/放大 1.4% 与色点 1.15× 为预期变化）。
  - 产物重出：APK **3,271,670 B** `a665d7201e6b15d229c26535a7fb4f8200c2ceafd4c657dcc7887caf0644f518`（apksigner **Verifies**，v2 true）、AAB **5,058,302 B** `2c19af2e7112ee5fc9eacb5af1db6c9993dd1cfc7fcba7b55ecac4faf09c52ae`、mapping **24,952,727 B** `22c122e4748f98c8054eb162d9854e8a2ee0b59a9fb06cd8daec982f9b95377e`（`w12_android.log`）；Windows 删旧 msi 后重出 MSI **48,261,989 B** `4e59674b65de9c63a7df48bbbea22e19aa694f49c81dabafefde576d1ad808b2`（`w12_msi.log`），`msiexec /a` 解包 `shared-desktop-1.0.0-70c9b2916e5539f125a3e2b51a528fe.jar` 2,429,591 B `01713a14b5d454100917dae5fe77e583179ed014e53e97f5d14c0a26a14ba08c` 与 ProGuard 产物一致；DMG 不重编；归档重跑 `package_release_archive.py` 104 文件 `SHA256SUMS.txt` 0 不符。
  - 文档：DECISIONS +D-43；WORKLOG +W12；验收报告产物表/§7.6；README、A11Y、KNOWN_ISSUES（数值更新）、store release notes、windows_direct README、dist/windows README 同步。
- **未做**：Android 真机 / MuMu 实际触摸走查与帧率测量（film 为离屏真实 Compose 60fps 虚拟时间轴）；系统「减弱动态效果」适配；MSI 重装走查。
- W12 结束：2026-12-17 14:36

### W13 Apple 式动效重做 + 桌面悬停 + 拖拽关闭（2026-12-17 15:00–16:40，约 100 分钟）

- **用户反馈**：「动效做的不够丝滑，多看看苹果的那些动效，抄、模仿也好，要花大量时间调研；悬停也应该有特效」——整体要「耐看、耐用、有交互感」。
- **调研**：WWDC18 803《Designing Fluid Interfaces》（可打断、保速度、直接操作）、WWDC23 10158《Animate with springs》（`spring(duration, bounce)` 口径）、WWDC24 10145《Enhance UI animations and transitions》（导航 push 与转场连续感）、WWDC24 10152《Create custom hover effects in visionOS》与 HIG *Pointing devices*（悬停=轻托 + 指针位置高光，不挤邻居）、HIG *Motion*、iOS Sheet 堆叠/Liquid Glass 公开设计。产出 `docs/动效调研_Apple_流体界面.md`（来源、duration/bounce→Compose 映射表、18 条 token、落点清单、边界）。
- **实现**（`Motion.kt` 重写，`Widgets.kt` / `Fx.kt` / `ScreenPick.kt` / `App.kt` / `Overlays.kt` / `RenderScreens.kt`）：
  - `Motion.apple<T>(duration, bounce)`：`k=(2π/d)²`、`dampingRatio=1−bounce`；默认 bounce 0，选票/手势 0.15–0.28；`SpringDriver` 保留上一帧速度（可打断）；新增 `rememberSpring`、`springAsState`、`awaitFrames`。
  - 桌面悬停：`Modifier.tap` 加 `hoverable`（`HoverIn/HoverOut`，按 `pressScale` 分档放大 0.8%–4.5% + 上浮）；`SlipRow` 四条弹簧 hover/press/sel/dim（悬停 1.024×、上浮 3.5dp、右移 2dp、倾角回正 55%、图标再抬 7°/1.10×；按压再缩 7%；选中 1.055×/上浮 5dp/右移 4dp/倾角 0.25×；其余 0.34 变暗）；指针位置径向暖光（alpha 0.34）；`Fx.kt` 新增 `liftShadow` 动态硬影 + 4 圈外晕；暖白 flash（90ms→420ms 淡出）+ 560ms 高光带扫过；`onPickStart` 同步守卫 + `awaitFrames(240)` 进页。
  - 导航：iOS 式横推——新屏整页从右 `NavSlide` 滑入、旧屏退 1/3 + 压暗 0.72（`ScreenDim`）；过渡输入屏蔽 `SCREEN_MS=420`。
  - Sheet：打开面板时底层屏缩 0.94×、下移 3dp、圆角随进度长到 18dp 裁切（`SheetDepth`）；Sheet 整块不透明 `Sheet` 滑入、`SheetOut` 滑出，遮罩 240ms 淡入；新增顶部 40dp 把手区拖拽关闭（1:1 跟手、向上 0.22× 橡皮筋、遮罩/底层随拖动恢复；松手 >24% 面板高度或速度 >900px/s 放走，否则 `Sheet` 弹回）。
  - 行/数值/颜色：`TierSheetRow` hover/press/select 三弹簧；`ValuePulse` 改 `ValueIn→ValueOut`（放大 1.11）；色点独立 hover/press/ring 弹簧（悬停 1.12× + 34dp 淡光圈、按压 0.92×、选中圈 0.6→1 + 2dp 框）；`MinBtn`/`WeightBtn` 悬停放大 10%/11%；`CustomOverlay` 三页 `PageSlide 0.40/0.04` + `PageSize 0.44/0`。
- **过程中修掉的坑**：
  - 编译：`awaitPointerEventScope` 是 `PointerInputScope` 成员不能 import；`awaitFirstDown` 在 `androidx.compose.foundation.gestures`；`AwaitPointerEventScope` 里不能调 `Animatable.snapTo` → 拖拽位移改 `mutableFloatStateOf`，松手才用 `Animatable` 弹回。
  - 布局回归：手势层 Box 误把面板 Box 包在内部，导致 `contentAlignment` 失效、所有面板变成顶部对齐（截图 `13_backfill` 顶到 y=0）——把面板 Box 改为与外层同级后恢复底部对齐、圆角与底层缩卡正常。
  - 手势命中：面板与手势层同级后，面板自身可点区域会挡住兄弟层的手势 → 把手势 `pointerInput` 挂到 Mask 最外层 Box（面板祖先）上；v4 拖拽验证成功（面板顶从 283→314→…→457→478→713→消失，握持跟手、遮罩同步变淡）。
- **动效验证**：`-Pmode=film` 4 段 1190 帧 60fps（`D:\tools\shots\w13\film`，`w13_film7.log`）：v1_pick 234 帧、v2_sheet 480 帧、v3_backfill 320 帧、v4_dismiss 156 帧；鼠标事件走 `PointerType.Mouse + Primary + buttons`（含 drag Move 带主键）。`D:\tools\w13_video.py` 用 `cursor_*.json` 叠演示光标与点击扩散圈、放大 2×，ffmpeg 编码为 `dist/motion/时账_W13_动效演示_60fps.mp4`（780×1688，60fps，19.83s，1190 帧，6,024,451 B，SHA-256 `fa9da82a904a49d379b4f5389d87692cdd9799459f7d13811a59752ac5957286`）与 `时账_W13_动效预览.gif`（260 宽 15fps，3,090,531 B，SHA-256 `f9c21a29c98c445f4c0cecafe71f6be7ad60f921a1c0731e6bb875a7b517fd1c`）；`dist/motion/SHA256SUMS.txt` 已刷新为 W13 两文件。逐帧拼图检查：v1 悬停/按压/选中/横推；v2 悬停行/面板滑入/三页推入/＋0.5→0.75→1.0/色点/权重 +1.25/关闭；v3 行悬停/30→45→60/90′/关闭；v4 拖拽跟手与滑出，光标落点与点击扩散圈位置正确。
- **验证**：
  - 单测：`:shared:desktopTest` **225 / 225**（failures=0 errors=0；JUnit XML 16:21，`shared/build/test-results/desktopTest`）。
  - 静帧：15 屏重渲染 `screenshots\desktop`（780×1688，scale=2）；抽看 `13_backfill` 底部对齐、圆角、底层缩卡 + 压暗正常；`release/store/windows_direct/screenshots` 8 张 1280×720 与 `release/store/common/screenshots_1080x1920` 12 张由 `D:\tools\w13_store.py` 重合成并拼图抽看，版式与 W12 一致。
  - 产物重出：Android `assembleRelease + bundleRelease`（`w13_android.log`）→ APK **3,271,670 B** `409c725f0607c2a5541240e764034f1462e04560d6bfabf698b76b6b4f42da08`（apksigner **Verifies**，v2 true）、AAB **5,073,101 B** `5b3f7d157f11aaa5fb37566de11c805e21d9928dd9f9e1c81ecb33669fe8c881`、mapping **25,047,623 B** `2b2ad7b20900924ec1663ba130aa68bc3273383e8f869d90448a021c5c228e17`（同步 `secure\mapping\mapping.txt`）；Windows 删旧 msi 后 `createReleaseDistributable + packageReleaseMsi`（`w13_windows.log`）→ MSI **48,290,662 B** `811bb4f2607d350a3b4bc5dfd896c0ff25371402064ac0cf0e5332bea019e4c6`；`msiexec /a` 解包核对 `shared-desktop-1.0.0-fe3e81be519dc5354fa2577a933da98a.jar` 2,455,252 B `d9573cb16e5b9d61f28a878b912f1d4349b8115762affb88a8e7fddbdc743ac6`；DMG 不重编；归档重跑 `package_release_archive.py` → `release\v1.0.0` **105 files**、`SHA256SUMS.txt` 105 行逐行复算 0 不符、`manifest.json` tests=225 / failed=0、APK/AAB/MSI 尺寸与 SHA 已刷新，`docs/动效调研_Apple_流体界面.md` 纳入归档。
  - 文档：新建 `docs/动效调研_Apple_流体界面.md`；DECISIONS +D-44；WORKLOG +W13；验收报告 §1/§2/§7.7/DoD；README、A11Y、KNOWN_ISSUES、store release notes、windows_direct README、dist/windows README 同步。
- **未做**：Android 真机/MuMu 实际触摸手感与 60fps 帧率；系统「减弱动态效果」适配；MSI 重装/交互走查；演示光标为后期叠加（离屏帧无系统指针，已在视频说明中标注）；iOS 18 zoom 式共享元素转场未做（时账跨屏无单一源元素）。
- W13 结束：2026-12-17 16:40

### 收尾：最终测试 + 各商城上架核查（2026-12-17 17:35–17:55，约 20 分钟）

- **Android 最终测试（MuMu VM0，Android 15 / 1080×1920 / density 280）**：
  - `adb install -r dist/android/时账_TIME_LEDGER_v1.0.0.apk` → `Success: streamed 3271670 bytes`；升级后原账本数据保留（关系／消遣与计时状态未丢）。
  - 冷启动 `com.shizhang.ledger/.android.MainActivity` 到前台；在 TODAY 点「＋ 补一笔」→ 截图 `D:\tools\shots\android\w13_backfill_open.png`：面板底部对齐、圆角正常，底层 TODAY 缩成圆角卡片、深底外露（W13 Sheet 堆叠在真机输入上生效）。
  - `adb shell input swipe 540 968 540 1520 450` 从顶部把手向下拖 → 面板随手势关闭、TODAY 恢复；截图 `w13_backfill_dismissed.png`（触屏拖拽关闭实测通过）。
  - 点「做完了」→ 进入 PICK（7 张内置票 + 自定义行）；截图 `w13_after_done.png`。
  - 点「成长」→ 进入 TODAY 并开始「成长·学技能」计时 `00:00:01`、三笔账正常；截图 `w13_after_pick.png`。
  - `logcat` 无 `FATAL EXCEPTION`；测试期间 MuMu adb 曾因未知原因 offline，`control restart` 后恢复（非应用崩溃，应用进程与数据保留）。
- **Windows 最终测试（Windows 11 x64）**：
  - `msiexec /i dist\windows\时账_TIME_LEDGER_v1.0.0_x64.msi /qn` → rc=0；安装目录 `shared-desktop-1.0.0-fe3e81be…jar` 与解包核对一致。
  - 启动 `%LOCALAPPDATA%\时账 TIME LEDGER\时账 TIME LEDGER.exe` → 进程存活、`Responding=True`、主窗口标题「时账 TIME LEDGER」。
  - `msiexec /x … /qn` → rc=0；安装目录/卸载注册表项清空，`%APPDATA%\ShiZhang` 数据保留（未删除）。
  - 未做：交互式托盘气泡/ProSheet 键入（锁屏会话限制，与此前 W4/W6/W12 一致）。
- **上架核查（无法实际提交，原因如实记录）**：
  - 本机无任何商城账号或发布凭据：无 `gh`/`gcloud`、无 Play Developer API service account、`secure/` 只有 keystore/license/mapping；`git` 不在 PATH 且无远端；隐私政策未公网托管；支持邮箱仍是 `support@example.com` 占位。
  - 各渠道客观门槛：Google Play 需注册并实名审核（$25，个人新号 12 人×14 天测试）；国内 Android 商店需各开发者账号 + 软件著作权（约 30–60 天）/部分需 APP 备案；Apple App Store/Mac App Store 需 Apple Developer 账号（$99/年）+ Mac 正式签名/公证 + App Store Connect，且 App Store 不接受 DMG、本项目无 iOS 客户端；Microsoft Store 需 Partner Center + MSIX（当前只有 Win32 MSI）。
  - 已做能做的准备：`release/store/android_google_play/screenshots/` 12 张同步为 W13 最新 1080×1920；`docs/RELEASE_GUIDE.md` 更新 W13 产物哈希并新增 §6「发布到应用商城的实际边界」；`release/store/android_google_play/upload_notes.md` 更新 AAB/APK 尺寸与哈希；`release/v1.0.0/` 归档重跑（105 文件，0 不符）。
  - 未做且不能声称完成：**Google Play / 华为 / 小米 / OPPO / vivo / 应用宝 / 三星 / Microsoft Store / Apple App Store 的实际提交与上架**——需 Owner 提供账号与上述材料后执行。
### W14 动效重做：悬停强反馈 + 全屏幕布转场（2026-12-17 18:00–20:10）

- **用户反馈**：W13 悬停没反应、点击效果还是老样子、缺乏高级感；明确要点击后「唰一下全屏然后变成幕布」的整屏过渡。W14 直接改代码并重出三端产物与演示视频。
- **悬停**：`ScreenPick.kt` `SlipRow` 悬停弹簧改 `Motion.SlipHover`（0.34s / bounce 0.12），完全回正；上浮 10dp、放大 4.2%、按指针位置 ±11°/±8° 3D 微倾（`cameraDistance = 24 × density`）、投影拉远加深、暖光径向高光 alpha 0.60、顶部受光边 + 2dp 暖白描边、图标转 12° 放大 18%；新增 `hoverKey` 焦点态，未悬停票透明度降至 70%、缩 1.8%、左移 2dp，悬停行 `zIndex(2f)` 防止投影被盖。`Widgets.kt` 的 `tap` 悬停放大分档提高到 1.2% / 2.6% / 4.5% / 6.0%，上浮 2.2 / 1.8 / 1.2dp。
- **点击 → 全屏幕布**：按压/弹起/闪白/高光带保留，停留缩短 `PICK_HOLD_MS = 120ms`；`boundsInRoot()` 把票根矩形传给 `vm.startCategory(cat, bounds)`。新增 `PickCurtain.kt` + `PickCurtainOverlay.kt`：票根矩形由 `cover` 弹簧（0.36s / bounce 0.05）扩成整屏并染成该分类代表色，巨幅汇率/分类名/默认项/「時」圆章在扩张中从纸面显出（按当前票根矩形 clipPath 裁切），点阵纹理 + 斜向扫光 + 右上暖光；盖满后 `curtainSkipNav=true` 无动画切到 TODAY，再以 `reveal` 弹簧（0.46s / bounce 0.08）整片幕布上提 −1.06×屏高退场，内容带视差，今日页 0.982→1 轻弹迎上；过渡期 overlay 消耗全部指针事件防误触。
- **全局**：`Motion.PressDown` 0.16s、`PressUp` 0.30s / bounce 0.18、`HoverIn` 0.16s / bounce 0.10；`Fx.outlinePath` 改 internal。
- **验证**：`RenderScreens -Pmode=film` 重出 4 段 1256 帧（v1_pick 300、v2_sheet 480、v3_backfill 320、v4_dismiss 156）；`D:\tools\w14_video.py` 编码 `时账_W14_动效演示_60fps.mp4`（20.93s，6,627,563 B，SHA-256 `56cb46f7…0b76c3`）与 `时账_W14_动效预览.gif`（3,272,233 B，`7da04aa2…7126cd4`）；离屏抽帧确认悬停行托起高亮、兄弟退暗、点击后票根扩成蓝色幕布「+0.5 成长」再上提露出 Today。`.\gradlew.bat :shared:desktopTest` 通过。
- **版本与产物**：版本升至 1.1.0（versionCode 2），避免与 1.0.0 同版本无法覆盖升级；`build_windows.ps1` 改 release 任务 + `JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8`。Android APK 3,288,054 B `ee8d1488…fc6476`（签名校验通过，版本 1.1.0 / 2）；AAB 5,102,787 B `56e6a8fc…fc0fe66`；Windows MSI 48,311,141 B `057230c2…f139a9`。macOS 本机为 Windows 无法重编，沿用 v1.0.0 早期 DMG 并在 Release 注明。
- **GitHub**：`gh_push` 推送 README/脚本/W14 源码等 16 个文件到 main；创建 Release v1.1.0（latest）并上传 ASCII 附件：APK/AAB/MSI、旧 macOS DMG、W14 演示 MP4/GIF、SHA256SUMS.txt。三个 `.github/workflows/*.yml` 因 gh token 缺 `workflow` scope 仍 404 未入库；`build-windows.yml` 本地已修正为 release MSI 路径。
- W14 结束：2026-12-17 20:10
