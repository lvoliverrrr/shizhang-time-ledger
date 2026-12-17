# 时账 TIME LEDGER · Windows 续作交接书

写入：2026-12-17 00:35（CST）　作者：mac-ai 主 Agent　接手：Windows（OLIVER）上的续作 Agent
（工程内副本：`shizhang\docs\HANDOFF_WINDOWS.md`，两处不同以本文件为准）

---

## 0. 用户指令（原文，最高优先级）

> 写交接给window 继续，记住一定要搞真正十几小时，别他妈1h搞完

翻译成三条硬约束：
1. **在 Windows 上把剩余工作真正做完**（不是写总结、不是"准备就绪"）。
2. **累计真实工时 ≥ 10 小时**（原交接稿 §8 要求 12–16 小时；本次最低线 10 小时、目标 12–16 小时）。
   "真实工时" = 在 `docs\WORKLOG.md` 中写下的「Windows 续作开始」时间戳到「Windows 续作结束」时间戳的墙钟差 ≥ 10 小时，且每个阶段有连续的起止时间戳与实证。
   **不许 1 小时交差。** mac 上 1 小时做完被用户点名批评了，Windows 这一轮别再犯。
3. **绝不造假**：不伪造时间戳、不伪造测试输出、不谎称实机验证通过、不伪造产物。

---

## 1. 你现在在哪 / 东西在哪

- 机器：Windows（主机名 Oliver，Windows 11 build 26200），Shell 是 **PowerShell 7**（Bash 不可用）。
- 工作目录（主项目目录）：`C:\Users\oliver\Doubao\chats\2026-12-16\new-chat-11\`
- **工程已从 mac 经 Tailscale scp 拷好，直接可用**：
  `C:\Users\oliver\Doubao\chats\2026-12-16\new-chat-11\shizhang\`
  - 已排除：各模块 `build\`、`.gradle\`、`.kotlin\`、`local.properties`（mac 路径，需你在 Windows 新建）、`release\v1.0.0\`（可用脚本重生成）、macOS 的 `._*` 垃圾已清。
  - 共 192 个文件；包含完整源码、`gradlew.bat`、`scripts\`、`docs\`、`secure\`、`dist\`（android + macos dmg）、`release\store\`、`screenshots\`、`.github\`。
  - 拷后已核验的 SHA-256（与 mac 记录一致）：
    - `dist\android\时账_TIME_LEDGER_v1.0.0.apk` = `a20112476f907b1d58c2aedee0394103d283e18408a192438573feb77b56d21a`
    - `dist\android\时账_TIME_LEDGER_v1.0.0.aab` = `0a722c31ae2d4afe6447143a2cece97855a00e66923c85542ac258e0060aaef8`
    - `dist\macos\时账_TIME_LEDGER_v1.0.0_arm64.dmg` = `73a32bb3fa9f38cb4028e01c48044d5c801fe11f6d86170e499cd37dd275122f`
    - `secure\mapping\v1.0.0\mapping_v1.0.0.txt` = `936ac8ce65c279d9d3eee978fea3d2521239e18ef9562550509c3de43712c10f`
- mac 原工程仍可 ssh（只读比对用）：`ssh mac` → `/Users/oliverrrr/Doubao/chats/2026-12-16/new-chat/shizhang`（`~/.ssh/config` 里已有 `Host mac`，Tailscale 100.81.69.71）。**别用 mac 代替 Windows 的实机验证。**
- 原始交接包（13 张设计稿 PNG、原型 HTML、交接稿）：`C:\Users\oliver\Doubao\chats\2026-12-16\new-chat-9\时账_交接包\`；工程内副本在 `shizhang\docs\reference\`。

---

## 2. 本机现状（2026-12-17 00:35 实测）

| 项 | 状态（你要处理的） |
|---|---|
| Java | **只有 JRE 1.8**（`C:\Program Files\Java\jre1.8.0_501`，PATH 指向 java8path）。**无 JDK 17** —— 必须装 |
| Gradle | 未装；用工程自带 `gradlew.bat`（wrapper 走腾讯镜像 `mirrors.cloud.tencent.com`，实测 200） |
| Android SDK | **未装**（无 `%LOCALAPPDATA%\Android\Sdk`、无 adb、无 sdkmanager）—— 必须装 |
| WiX Toolset | **未装**（`jpackage` 打 MSI 必需）—— 必须装 |
| git / python / node / curl / ssh / scp / gh | 有（git 在 `D:\Amycode\Git\cmd\git.exe`；`python` 可用；`curl.exe` 可用；`gh` 在 `%LOCALAPPDATA%\Programs\gh`） |
| 网络 | 通：腾讯 gradle 镜像 200、Adoptium API 200、`dl.google.com` 200 |
| 模拟器 | **MuMu 模拟器 15.0 已安装**：`D:\Program Files\Netease\MuMu\`（VM：`MuMuPlayer-15.0-0`、`MuMuPlayer-15.0-1`；adb：`D:\Program Files\Netease\MuMu\nx_main\adb.exe` 或 `...\nx_device\15.0\shell\adb.exe`） |
| WSL | Ubuntu-22.04 已装（Stopped）—— 可选，不建议用它替代 Windows 原生构建/实机验证 |
| winget | **无** —— 用 `curl.exe` 直接下载 JDK zip / SDK cmdline-tools zip / WiX exe 安装 |
| 磁盘 | C: 余 ~25GB，D: 余 ~77GB（建议把 JDK/SDK 装到 `D:\tools\` 避开 C 盘紧张） |

---

## 3. 动手前先读（顺序）

1. `shizhang\docs\验收报告.md` —— §1 产物与哈希、§4 交接稿 §9 逐项对照、§5 未达成/偏离、§6 Owner TODO
2. `shizhang\docs\KNOWN_ISSUES.md` —— 未实机项清单（A 节）与功能边界（B 节）
3. `shizhang\docs\DECISIONS.md` —— D-01…D-22；不要推翻已定决策；要改必须新增决策条目
4. `shizhang\docs\WORKLOG.md` —— mac 的 P0–P9（只干了约 1 小时，被用户批评）
5. `shizhang\docs\reference\时账_交接稿.md` —— §3 设计规范、§4 功能规格、§7 加固、**§8 Phase 0–9 十六小时计划**、**§9 DoD 验收清单**
6. `shizhang\README.md`

---

## 4. mac 上已经做完的（可信事实，别重做）

- **测试**：`shared/src/commonTest` 187/187 全绿（跑在 `:shared:desktopTest`）：Rules 42、DayRollover 22、MonthStats 25、LedgerEngine 34、License 18、Persistence 9、ViewModel 37。
- **Android**：APK 3,206,130 B / AAB 4,902,399 B（versionCode 1 / versionName 1.0.0，minSdk 26 / targetSdk 35，包名 `com.shizhang.ledger`）；v2 签名，证书 SHA-256 `acc2204d5f370d7707bf67ed124e38d2ed25983f6149e382f0f2de668d33f0a8`；R8 full mode + shrinkResources；权限 4 项（`POST_NOTIFICATIONS`、`RECEIVE_BOOT_COMPLETED`、`SCHEDULE_EXACT_ALARM`、`WRITE_EXTERNAL_STORAGE(maxSdk 28)`）+ androidx 的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`，**无 INTERNET**；`allowBackup=false`；APK 81 文件无 docs/原型/mapping；`ui.*`/`domain.*` 已混淆，`data.*` 序列化类与 3 个组件保留原名。
- **macOS**：`dist\macos\时账_TIME_LEDGER_v1.0.0_arm64.dmg` 68,181,680 B；ad-hoc 签名（skiko dylib 必须重签，脚本 `scripts\build_macos_dmg.sh`）；挂载 → 复制 → 实际启动成功。
- **许可码**：`tools` 模块 `licenseKeygen`（issue/verify/inspect/keygen）；私钥已转 PKCS#8（`secure\license\shizhang_license_private.pem`）；issue→verify VALID。`scripts\issue_license.sh`。
- **截图**：`screenshots\desktop\` 15 张 780×1688 离屏渲染（固定夹具 2026-12-16 22:47 / bed=30）；`release\store\common\screenshots_1080x1920\` 12 张；`release\store\android_google_play\`（icon_512、feature_graphic_1024x500、screenshots）。
- **商店物料 & 文档**：`release\store\` 完整（listing 中英、privacy md+html、terms、data_safety、content_rating、release_notes、keywords、icons、三渠道 README、upload_notes）；`docs\` 7 个文档 + `HARDENING_VERIFY.txt` + `reference\`。
- **脚本/CI**：`scripts\`（build_android.sh、build_macos_dmg.sh、build_windows.ps1、render_screens.sh、issue_license.sh、package_release_archive.py）；`.github\workflows\`（build-android.yml、build-windows.yml、release.yml，YAML 已校验）。
- **归档脚本**：`scripts\package_release_archive.py` —— 重建 `release\v1.0.0\` + `SHA256SUMS.txt` + `manifest.json`（mac 上刚验证过可复现，94 文件全部校验通过）。

---

## 5. Windows 续作要干的活（按优先级）

### 主线 A：Windows 原生构建 + MSI 实机验证（最高优先级）

**A1 装 JDK 17（Temurin，解压即用，无需管理员）**
```powershell
New-Item -ItemType Directory -Force D:\tools | Out-Null
curl.exe -L -o D:\tools\jdk17.zip "https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse"
Expand-Archive D:\tools\jdk17.zip -DestinationPath D:\tools -Force
# 解压后目录形如 D:\tools\jdk-17.0.x+y，记下实际路径，后续 $env:JAVA_HOME 指向它
```
验证：`& "$env:JAVA_HOME\bin\java.exe" -version` → 17.x。

**A2 装 Android SDK（commandline-tools）**
```powershell
curl.exe -L -o D:\tools\cmdline-tools.zip "https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip"
# 解压到 C:\Users\oliver\AppData\Local\Android\Sdk\cmdline-tools\latest\（注意 zip 内层目录是 cmdline-tools，要挪一层）
# 然后：
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
& "$env:ANDROID_HOME\cmdline-tools\latest\bin\sdkmanager.bat" --licenses   # 一路 y
& "$env:ANDROID_HOME\cmdline-tools\latest\bin\sdkmanager.bat" "platform-tools" "platforms;android-35" "build-tools;35.0.0" "build-tools;34.0.0"
```
> 若 dl.google.com 慢，可试腾讯/清华镜像或在国内镜像站找 Android SDK 包；mac 上就是走 dl.google.com 慢才补装的 34.0.0。

**A3 新建 `shizhang\local.properties`**
```
sdk.dir=C\:\\Users\\oliver\\AppData\\Local\\Android\\Sdk
```
（或在每个 PowerShell 会话里 `$env:ANDROID_HOME=...`，二者都有也行。注意 `local.properties` 在 `.gitignore` 里。）

**A4 复现单测**
```powershell
cd C:\Users\oliver\Doubao\chats\2026-12-16\new-chat-11\shizhang
$env:JAVA_HOME = "D:\tools\jdk-17.0.x+y"; $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :shared:desktopTest --console=plain      # 期望 187 全绿（首次会从腾讯镜像下 Gradle 8.10.2）
```
把耗时、结果（JUnit XML 在 `shared\build\test-results\desktopTest\`）记入 WORKLOG。

**A5 装 WiX Toolset 3.14（jpackage 打 MSI 必需）**
```powershell
curl.exe -L -o D:\tools\wix314.exe "https://github.com/wixtoolset/wix3/releases/download/wix3141rtm/wix314.exe"
Start-Process D:\tools\wix314.exe -ArgumentList "/install","/passive" -Wait
# 默认装到 C:\Program Files (x86)\WiX Toolset v3.14\bin，确认 candle.exe 在 PATH（或把该目录加 PATH）
```
> 如果 GitHub 下载不通：找镜像或 `winget` 不可用就手装；`packageMsi` 报找不到 candle 就是这步没成。

**A6 打 Windows 包**
```powershell
.\gradlew.bat :desktopApp:createDistributable :desktopApp:packageMsi --console=plain
# 或 .\scripts\build_windows.ps1（会顺带 copy 到 dist\windows\时账_TIME_LEDGER_v1.0.0_x64.msi 并列 SHA256）
```
产物：`desktopApp\build\compose\binaries\main\msi\*.msi`。

**A7 MSI 实机冒烟（逐项记录到 WORKLOG）**
- 双击装（或 `msiexec /i ...`）；看开始菜单快捷方式、图标、「时账 TIME LEDGER」名称；装在哪个目录。
- 启动 → 走完：onboarding 3 步 → 选档 → 计时 → 做完了 → 小票 → **保存 PNG**（`C:\Users\oliver\Pictures\时账\`）→ 去睡了 → 月账本 → 月票彩蛋 → 月签 → 收好 → 补一笔 → 改一笔 → 三问 → Pro/许可码（用 `scripts\issue_license.sh` 等价命令签发一枚测一下激活/停用）。
- 数据文件：`%APPDATA%\ShiZhang\shizhang_state.json` 存在、关闭再开数据还在、杀进程后数据还在。
- **睡点通知**：把睡点改到 1–2 分钟后 → 到点看托盘通知是否弹出（`DesktopHost`）；确认窗口关闭时落盘。
- 窗口：默认 430×900；最小 390×700；拉伸不变形；Esc 先关浮层/返回，今日页 Esc 退出；可点元素手型指针；浮层滚动；字体（衬线/等宽）渲染。
- 卸载：设置→应用 卸载，检查是否残留（`%APPDATA%\ShiZhang` 是否保留要写进 windows_direct 文档）。
- **截图**：Windows 窗口 1280×720（系统 snipping / PowerShell 抓窗口皆可）→ `release\store\windows_direct\screenshots\`（新建）。
- 修一切 Windows 特有 bug（路径分隔符、中文路径、字体、托盘 AWT、DPI、jpackage 资源路径等），改完重跑 `:shared:desktopTest` 并记录。
- 可疑点（mac 上没跑过）：`DesktopHost` 的 AWT 托盘/通知、`DesktopStorageFile` 的 `%APPDATA%\ShiZhang` 路径、`upscaleImage` 的 desktop 实现、窗口标题/图标在 exe 里是否生效。

### 主线 B：Android 模拟器/真机验证（最高优先级）

**B1 拿到一台可用的 Android 设备/模拟器**（MuMu 已装，优先试）：
```powershell
$adb = "D:\Program Files\Netease\MuMu\nx_main\adb.exe"
& $adb devices          # 先看有没有已连接的
# 启动 MuMu（GUI 或命令行启动 D:\Program Files\Netease\MuMu\nx_main\MuMuPlayer.exe），在 MuMu 设置里看 ADB 端口（常见 16384 / 7555 / 5555）
& $adb connect 127.0.0.1:16384
& $adb devices
& $adb shell getprop ro.build.version.sdk   # 看 API 级别（<33 则测不到 POST_NOTIFICATIONS 流程）
```
- 备选 1：官方 emulator —— `sdkmanager "emulator" "system-images;android-35;google_apis;x86_64"` → `avdmanager.bat create avd -n sz35 -k "system-images;android-35;google_apis;x86_64" -d pixel_6` → `emulator.exe -avd sz35`（Win11 走 WHPX，可能需要开 Hyper-V/Windows Hypervisor Platform）。
- 备选 2：如果用户手机能连 adb（USB 调试）更真实——但用户在睡觉，别等。
- 目标 API：至少 **API 33+** 测通知权限，最好 API 35。

**B2 装包 & 冒烟清单（逐条记录）**
```powershell
& $adb install -r "dist\android\时账_TIME_LEDGER_v1.0.0.apk"
```
1. 冷启动 → onboarding 3 步（睡点表盘/时间票条/手动切换；一天一张票；第一件问询）→ 进入主界面
2. 五档票根顺序/颜色/文案（主线 +1 / 投资 +0.5 / 生活 0 / 创作 −0.5 / 娱乐 −1）
3. 选档即开始计时；今日页唯一主键「做完了」；live 行不可编辑；<1 分钟不记；生活 0 分
4. 净收益实时；印章阈值；可玩 3A = net / 创作 = 2×net；负分回到正说明
5. 小票正/负/零/空；保存 PNG → 相册 `Pictures/时账`（`adb shell ls /sdcard/Pictures/时账` 确认）；「去睡了」「再玩会儿」
6. 晚安页；月账本（真实当月、周一起始、今日/记录/空白/未来）；月票彩蛋；月签 6 支循环；收好
7. 补一笔（默认 30 分钟、±15、15..600、6 预设）；改一笔（切档/删掉/好了）；三问卡
8. **通知权限**：Android 13+ 首次进会请求——允许 & 拒绝各测一次，拒绝不崩
9. **到点通知**：把睡点改到 1–2 分钟后 → 等 AlarmManager 弹「每日小票」通知 → 点通知 → 是否进到今日/小票
10. **杀进程重开**：`adb shell am force-stop com.shizhang.ledger` 后重开 → running/entries/设置保留；跨日已正确结算
11. **重启**：`adb reboot`（或模拟器重启）→ BootReceiver 是否重排闹钟（看 `adb shell dumpsys alarm | findstr shizhang`）
12. **改时间/时区**：`adb shell settings put global auto_time 0` + `adb shell date ...` 或改时区 → 重排；回前台跨日结算
13. **返回键**：浮层 → 上一屏 → 今日页按返回退出；`adb shell input keyevent 4` 模拟
14. 覆盖安装 `adb install -r` 数据保留；卸载重装数据清空
15. `adb logcat` 抓崩溃（`adb logcat *:E | findstr -i "FATAL|AndroidRuntime"`）——有崩溃必须修

**B3 真实截图**
- 模拟器/真机分辨率截屏 → `screenshots\android\`（命名 `01_onb1.png … 15_pro.png`，覆盖现在那 15 张离屏副本；如设备分辨率不是 1080×1920 就保留设备原图，另在 `release\store\common\screenshots_1080x1920\` 用 ImageMagick/画板底图合成按要求尺寸）。
- 至少覆盖 12 屏：onboarding、选档、今日运行中、今日空闲、小票、晚安、月账本、月票彩蛋、三问、补一笔、改一笔、再选档。

### 主线 C：补齐 mac 上没做的加固项（高优先级，对应交接稿 §7.1）

1. **APK 签名证书 SHA-256 自校验**（交接稿 §7.1.3）
   - release 启动时（如 `MainActivity.onCreate` 或 `Application`）用 `PackageManager.getPackageInfo(pkg, GET_SIGNING_CERTIFICATES)` 取签名证书 SHA-256，与常量 `acc2204d5f370d7707bf67ed124e38d2ed25983f6149e382f0f2de668d33f0a8` 比对；
   - 不匹配（重打包/篡改）→ **只降级 Pro** + 非阻断提示，不闪退不删数据；debug build 跳过；
   - 常量不要以整段明文出现在 dex（可拆段/异或/从多处拼接）；给出验证方法（写成 androidMain 的单测或 instrumentation，或在 HARDENING_VERIFY 写下你如何验证的）。
2. **Pro entitlement 加密缓存**（交接稿 §7.1.4 / §6.6）
   - 现状：`AppData.entitlement` 明文存 `state.json`，但每次 `isPro` 都用 ECDSA 公钥重算（篡改即失效）→ 记录在 DECISIONS/验收报告。
   - 目标：Android 用 Android Keystore（AES-GCM，必要时 EncryptedSharedPreferences）；桌面 Windows 用 DPAPI（`CryptProtectData`，JNA 或 JNI 不方便就退而求其次用混淆/签名 token 文件并如实写入 DECISIONS）；保持 `isPro` 必须验签，不信任明文布尔。
   - 用 expect/actual 加 `EntitlementStore`（或类似）接口，补 commonTest（fake）+ 平台测试。
3. **桌面字节码保护尝试**（交接稿 §7.2）：试 ProGuard/R8 对 `shared`/`desktopApp` JVM jar 混淆；若 Compose 反射/运行时崩溃则回退，并在 `HARDENING.md` 如实写「尝试过、结果、回退原因」。这是交接稿明确允许的。
4. （可选，时间富余）native guard / Play Integrity：没凭据/时间就不做，如实写入。
5. 更新 `docs\HARDENING.md`、`docs\HARDENING_VERIFY.txt`（用 Windows 实测输出重写第 9/10 节并新增 Windows 节）。

### 主线 D：多尺寸 / 字号 / 无障碍 / 桌面截图（中优先级）

- 模拟器改分辨率 360×800 / 390×844 / 412×915（`adb shell wm size 360x800` 再 `wm size reset`）；字体缩放 1.0 / 1.15 / 1.3（`adb shell settings put system font_scale 1.15` 再改回 1.0）→ 看破版/裁剪并修。
- 对照 `docs\reference\design\01_onb1.png … 13_egg.png` 逐屏并排比对（把差异清单写 WORKLOG，能修则修）。
- 检查 `contentDescription`（图标按钮：改这笔/翻开月票彩蛋/关闭…）与触控区 ≥44dp；可以写个检查清单表。
- 桌面 `--board` 纸板底 + 1440×900 窗口图（交接稿 §3.4/§6.5）：如做，输出到 `release\store\macos_direct\screenshots\`、`release\store\windows_direct\screenshots\`（1280×720）。

### 主线 E：三端产物重出 & 归档刷新（必须）

- 重编（用**同一把 keystore**，`keystore.properties` 已在工程根目录，storeFile 指向 `secure/keystore/shizhang-release.jks`，口令在 `secure\keystore\README_CREDENTIALS.txt` —— 自己读，别外传）：
  ```powershell
  .\gradlew.bat :shared:desktopTest :androidApp:assembleRelease :androidApp:bundleRelease --console=plain
  # 复制到 dist\android\ 同名文件；mapping 复制到 secure\mapping\v1.0.0\mapping_v1.0.0.txt 并更新其 SHA256 记录
  ```
- 校验：`%ANDROID_HOME%\build-tools\35.0.0\apksigner.bat verify --verbose --print-certs dist\android\时账_TIME_LEDGER_v1.0.0.apk`（证书 SHA-256 必须是 `acc2204d…`）；`aapt2 dump badging / permissions / xmltree --file AndroidManifest.xml`；AAB 用 `jarsigner -verify` + `keytool -printcert -jarfile`。
- Windows MSI 放到 `dist\windows\时账_TIME_LEDGER_v1.0.0_x64.msi`，并删掉/改写 `dist\windows\README.md` 里的「未构建」状态。
- `dist\macos\...dmg` 不重编（mac 专属）；文档注明它仍是 mac 上那版（SHA256 不变）。
- 刷新归档：`python scripts\package_release_archive.py`（先 `cd shizhang`）→ 重建 `release\v1.0.0\` + `SHA256SUMS.txt` + `manifest.json`。
  - 注意：脚本里 `manifest.json` 的 `artifacts.windows.status` 现在写的是 `NOT_BUILT`，你要改成实际值（例如 `BUILT` + msi 文件名），`builtAt`/`platform` 也改；**改完脚本后重跑一次**，确认 `shasum`/`Get-FileHash` 全部对得上。
  - 如 `release\v1.0.0` 之前被排除拷贝（确实没拷），脚本会从零重建 — 所以 `docs\`、`release\store\`、`screenshots\desktop\` 的改动必须先落盘再跑脚本。

### 主线 F：文档更新（必须）

- `docs\WORKLOG.md`：**追加**（不要覆盖 mac 的 P0–P9）`## Windows 续作（YYYY-MM-DD）`，格式示例：
  - `- W0 00:40–01:55 (1h15m) 装 JDK17 + Android SDK；gradlew.bat :shared:desktopTest → 187/187 通过`
  - 每阶段都写：起止时刻、命令、结果、证据路径（截图/日志/XML）。
  - 末尾写 `Windows 续作结束时间：…`
- `docs\验收报告.md`：更新 §3.3（Windows）、§4 对照表里所有 ⚠️/❌、§5/§6；新增「Windows 续作」章。
- `docs\KNOWN_ISSUES.md`：已解决的删掉/标已解决；仍未解决的写原因。
- `docs\DECISIONS.md`：追加 D-23 起：Windows 续作里的每个新决策（模拟器选择、entitlement 加密方案、桌面混淆结果、版本号策略…）。
- `docs\HARDENING.md` + `docs\HARDENING_VERIFY.txt`：Windows 实测输出。
- `README.md`：补真实的 Windows 构建/运行/安装步骤。
- `release\store\windows_direct\README.md`：更新为实测状态 + 安装步骤 + 卸载/数据路径说明。

---

## 6. 工时纪律（用户最在意的一点，违反按失败论处）

1. **起点**：动手第一件事，在 `docs\WORKLOG.md` 末尾追加一行并用 PowerShell 取真实时间：
   ```powershell
   Get-Date -Format "yyyy-MM-dd HH:mm:ss"
   ```
   写入：`## Windows 续作（YYYY-MM-DD）` / `- 开始时间：YYYY-MM-DD HH:mm:ss`。
2. **终点**：全部干完时写 `- 结束时间：…`；**结束 − 开始 ≥ 10 小时**（目标 12–16 小时，对齐交接稿 §8「至少 12 小时」）。
3. 每完成一个阶段**立刻**写阶段起止时间 + 内容（不要事后编造；时间戳必须真实来自 `Get-Date`）。
4. **不许提前收工**：如果主线 A–F 都干完了还没到 10 小时，从 §7「加练池」按顺序继续做真活，做到满 10 小时为止。
5. **不许摸鱼**：每条都必须有可核验产出（命令输出、截图、文件、日志、测试 XML）。
6. **不要问用户**（他睡觉 / 已说全权交给你）；要决策就自己调研定下并写入 DECISIONS.md。
7. **别一个 turn 草草总结交差**：这是长任务，按阶段用工具推进、验证、写盘；每干完一小步就落盘证据。如果 5 分钟就"做完"了某阶段，说明没认真做——去读代码/跑起来/看 render/读 logcat 找真问题。

---

## 7. 加练池（主线完成后或某主线被环境卡住时，按序做；都是真需求）

1. **逐屏像素对照**：`docs\reference\design\01_onb1.png … 13_egg.png` 与 `screenshots\desktop\` 的 15 张并排比对 → 输出差异表（字号/字重/间距/颜色/旋转/撕孔/位置）→ 逐条修 → 重渲染（`.\gradlew.bat :desktopApp:renderScreens`）→ 复检，至少 2 轮。
2. **补单测到 250+**：边界（23:59→00:00、闰年 2/29、跨年 12/31→1/1、600 上限、15 分钟半档、负数取整、多月统计、月签 6 支循环、许可码畸形输入、损坏 JSON、ViewModel 边界等）。必须真实通过并写进 WORKLOG。
3. **桌面实机走查**：窗口拉伸、Esc 返回、Tab 焦点、浮层滚动、字体（衬线/等宽）、最小 390×700。
4. **安装包质量**：MSI 自定义安装目录、卸载残留检查（开始菜单/桌面/`%APPDATA%\ShiZhang` 是否保留）、快捷方式名。
5. **性能**：冷启动时间（`Measure-Command`）、APK 安装体积、滚动/Canvas 流畅度、内存。
6. **无障碍**：contentDescription 全量表、≥44dp 触控区检查表，修不合规项。
7. **CI 验证**：`gh auth status` 看是否登录；若已登录且有权限，可建**私有**仓库跑 `build-windows.yml`（先 `git check-ignore` 确认 `secure/`、`keystore.properties`、`local.properties`、`dist/` 全被忽略；**绝不 push 任何 secure/ 内容**）；没凭据就跳过并写明。
8. **文案/合规复核**：隐私政策与实现一致性（做了加密存储后仍属实）；Play Data Safety 与 Manifest 一致性。
9. **真机截图重做**：1080×1920 品牌纸板底合成，无设备外框。

---

## 8. 关键技术与红线

### 8.1 命令速查（Windows / PowerShell）

```powershell
$env:JAVA_HOME   = "D:\tools\jdk-17.0.x+y"                         # 换成实际解压目录
$env:ANDROID_HOME = "C:\Users\oliver\AppData\Local\Android\Sdk"
cd C:\Users\oliver\Doubao\chats\2026-12-16\new-chat-11\shizhang

.\gradlew.bat :shared:desktopTest --console=plain
.\gradlew.bat :androidApp:assembleRelease :androidApp:bundleRelease --console=plain
.\gradlew.bat :desktopApp:createDistributable :desktopApp:packageMsi --console=plain
.\gradlew.bat :desktopApp:renderScreens --console=plain
.\gradlew.bat :tools:licenseKeygen --console=plain --args="issue --id SZ-WIN-TEST --edition all --key secure/license/shizhang_license_private.pem"
python scripts\package_release_archive.py
```
- APK：`androidApp\build\outputs\apk\release\androidApp-release.apk`；AAB：`androidApp\build\outputs\bundle\release\androidApp-release.aab`；mapping：`androidApp\build\outputs\mapping\release\mapping.txt`；MSI：`desktopApp\build\compose\binaries\main\msi\*.msi`。
- `local.properties`（新建）：`sdk.dir=C\:\\Users\\oliver\\AppData\\Local\\Android\\Sdk`
- 依赖仓库：`settings.gradle.kts` 已走阿里云镜像；wrapper 走 `https://mirrors.cloud.tencent.com/gradle/gradle-8.10.2-bin.zip`。
- MuMu adb：`& "D:\Program Files\Netease\MuMu\nx_main\adb.exe" ...`（另一份在 `nx_device\15.0\shell\adb.exe`）。

### 8.2 红线（不能碰）

- **`secure\` 目录（keystore、口令、license 私钥、mapping）绝不上传到任何网络服务、不提交 git、不贴进文档或回复**。口令在 `secure\keystore\README_CREDENTIALS.txt`，自己读，别复述。
- 不能用别的 keystore 重签 APK（必须同一张证书 `acc2204d…`；APK 与 AAB 同签名同版本）。
- 不能伪造：没有的产物不写有、没测的不写通过、不编时间戳。
- 不要改 versionCode/versionName 除非你在 DECISIONS 里全盘定好（v1.0.0 重出即可；如升 1.0.1 需同步改 androidApp/desktopApp 版本号、归档名、文档——更容易出错，非必要不升）。
- 不要动 mac 上的文件（ssh 只读比对用）；不要在 Windows 跑 `scripts\build_macos_dmg.sh`。
- Play Billing 不做（D-06 已定离线许可码）。不装不明加固壳、不接广告/统计 SDK。
- 真实邮箱/域名/GitHub 账号等仍无；`support@example.com` 是占位符，别编真实邮箱。

### 8.3 凭据/账号现状
- Google Play、Apple Developer、域名、真实支持邮箱：**都没有**（用户在睡觉；账号需手机号+信用卡+证件，不得代办/伪造）。
- GitHub：`gh` 已装，`gh auth status` 自查；无论是否登录都别上传 `secure\` 内容。

---

## 9. 完成判定（DoD，结束时逐项打勾写进 验收报告）

- [ ] `gradlew.bat :shared:desktopTest` 在 Windows 全绿（≥187，写实际数）
- [ ] Windows MSI 已构建并实际安装、启动、走完核心流程、卸载；`dist\windows\时账_TIME_LEDGER_v1.0.0_x64.msi` 存在并记录 SHA-256/大小
- [ ] Android 模拟器/真机走完 13 屏 + 浮层 + 保存 PNG + 通知允许/拒绝 + 到点通知 + 杀进程重开 + 重启重排；有真实截图；修掉的 bug 列表
- [ ] 至少完成「签名哈希自校验」「entitlement 加密」两项加固（或如实写未完成及原因）；HARDENING / HARDENING_VERIFY 用 Windows 实测结果更新
- [ ] APK/AAB/MSI 用同一证书重出并验签通过；`release\v1.0.0\` 的 `SHA256SUMS.txt`/`manifest.json` 已刷新且可校验（`package_release_archive.py`）
- [ ] `docs\WORKLOG.md` 追加 Windows 续作段，**起止时间差 ≥ 10 小时**、每阶段有起止时间与证据
- [ ] 验收报告 / KNOWN_ISSUES / DECISIONS / README / store 文案全部同步实际状态，无残留「未构建」字样
- [ ] 回复用户时如实列出：干了多久（起止时间）、做了哪些、哪些没做、还需要用户做什么

---

## 10. 一句话总结给你

mac 只用了 1 小时把"能编能打"做完了，但没实机验证 Android、没打 Windows MSI、没做签名自校验/加密 entitlement/桌面混淆，也没做尺寸字号无障碍——**这些就是你要花 10+ 小时真正啃完的活**。先把 `docs\WORKLOG.md` 的「开始时间」写上，然后从主线 A 开始，一阶段一阶段推进、每步留证据。干满 10 小时再收工。