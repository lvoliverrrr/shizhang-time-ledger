# KNOWN ISSUES — 时账 TIME LEDGER v1.0.0

日期：2026-12-16（初版）／2026-12-17（Windows 续作更新）　原则：如实标注，不造假、不隐藏。

## A. 未完全验证 / 环境限制（Windows 续作后仍存在的）

1. **Android 实机验证在 MuMu 模拟器（Android 15 / API 35，x86_64，1080×1920，density 280）完成，非真机**。真机上的厂商省电策略、通知样式未测；模拟器系统镜像与真机可能有差异。已实测（详见 WORKLOG W3/W4/W5）：安装/冷启动/onboarding/五档/计时/小票四态/保存 PNG（MediaStore `Pictures/时账`）/晚安页/月账本/月票彩蛋/月签循环/补一笔/改一笔/三问卡/返回键/杀进程重开/卸载重装/通知权限允许与拒绝/到点通知（前台、后台）/时区变更/时钟回拨。
2. **MuMu 拦截 manifest receiver 广播 → `BootReceiver` 无法直接实测**：`dumpsys activity broadcasts` 显示 `BOOT_COMPLETED` / `TIME_SET` / `TIMEZONE_CHANGED` 均被 `blocked by mumu`（同一策略也拦系统组件）。已验证兜底路径：重启/改时间后**打开 App** → `boot()` → `applyData` → `rescheduleAlarm` 重新排上闹钟（`origWhen` 正确、`window=0`）。真机上 `BootReceiver` 的重排需 Owner 用真机补测。
3. **Android 14+ `SCHEDULE_EXACT_ALARM` 默认未授权（AppOp Default）**：此时走 `setAndAllowWhileIdle` 降级，`dumpsys alarm` 实测 `window=+16m36s`（可能晚到约 16.5 分钟）；`cmd appops set com.shizhang.ledger SCHEDULE_EXACT_ALARM allow` 后 `window=0` 准点。应用内未引导用户去系统设置开精确闹钟（如实记录）。
4. **前台到点不弹系统通知**：App 在前台时每秒 ticker 到点自动跨日直接切 RECEIPT（自动票，无 HH:MM），不弹通知（`AndroidHost.notifyReceipt` 空实现，「前台不重复提醒」）；后台/杀进程后由 `AlarmReceiver` 弹「每日小票」通知（已实测，`id=2001 channel=daily_receipt`）。桌面端同为应用运行时仅托盘通知（见 B.7）。
5. **MuMu 回桌面会把 `user_rotation` 置 1（横屏 1097×617dp）**：横屏下 PICK 页放不下（底部链接被截），竖屏是设计目标形态；未在 Manifest 锁 `screenOrientation`，横屏仅为附带现象。每次进 App 前脚本会 `settings put system user_rotation 0`（D-34）。
6. **Windows 会话锁屏（LogonUI）限制**：鼠标/键盘注入到不了 AWT 窗口。W2 的完整交互走查（点击/键入/Esc/浮窗）用「JDK 启动安装目录 app jars + Attach API 注入」在**非混淆**构建完成；W4 起混淆 MSI 上只做了无交互补证（真实 exe 启动+PrintWindow 截图、混淆 jar `RenderScreensKt` 15 屏与非混淆逐像素一致、`VaultProbeKt` DPAPI 全链路、静默装/卸+残留检查）。混淆包的真实鼠标/托盘气泡/ProSheet 键入未见人工操作；`DesktopHost` 托盘 `SystemTray icons=1` 为通知调用证据。
7. **Windows MSI 未代码签名**（无 Authenticode 证书）：首次运行可能弹 SmartScreen「更多信息 → 仍要运行」。安装为每用户（无需管理员），同版本覆盖安装报 1638 需先卸载。
8. **macOS DMG 未随 Windows 续作重编**：仍是 mac 上原版（SHA-256 未变），不含 W-01…W-07 与加固改动（`shared` 源码已含）；且为 ad-hoc 签名、未公证（Gatekeeper 需右键→打开）。
9. **360dp×1.3 为已验证的最紧组合**（W-05/W-06 修复后通过）；更窄屏幕/更大字号未验证未支持。**W10 七分类 + 自定义面板**只在 390×844 / 390×720 / 390×640 / 360×640 离屏静帧验证，未用 MuMu 实机重走；新建自定义面板在 Android 软键盘弹起时的高度适配、自定义面板行点击/删除未在真机验证。**W11/W12/W13 动效**通过离屏 60fps 虚拟时间轴帧验证：W11 `-Pmode=motion` 29 张关键帧，W12 744 帧、W13 4 段 1190 帧（19.8s，鼠标进入/移动/按下/抬起/拖拽事件走真实 Compose 指针路径，输出 `dist/motion/时账_W13_动效演示_60fps.mp4` 与 GIF，演示光标为后期叠加）并经逐帧人工拼图检查；未在 Android 真机/MuMu 观察动态观感、触摸手感与真实帧率，未做低端机性能/耗电 profiling。桌面悬停只在 `hoverable` 路径的 `SlipRow`/色点/行/`tap` 控件上有；文本链接与滚动列表无额外悬停。

## B. 功能边界 / 有意简化

10. **Pro 许可码**：`edition`、`issuedAt` 不参与放行判断，无有效期字段；同一条码可在多台设备激活（无联网校验）。详见 `tools/README_KEYGEN.md`。
11. **无 Play Billing / 应用内购买**：Pro 仅离线许可码激活（`docs/DECISIONS.md` D-06）。
12. **Android 闹钟无 WorkManager 兜底**：极端省电/厂商杀后台可能导致睡点通知不弹；下次打开 App 会补结算（ticker/前台检查）。见 D-03。
13. **桌面端到点提醒只在应用运行时生效**（托盘通知）；应用未运行时下次启动补结算。见 D-05。
14. **跨日结算**：以 `activeDayKey` 为账日；睡点后、次日首次交互前的数据仍归前一账日（符合"一天一张票"语义）。
15. **单文件 JSON 持久化**：无迁移框架（仅 `version=1` 字段）；写入为整文件覆盖。W10 新增 `customCategories/weightOverrides/nextCustomId` 与 `RunningState.rate`、`ReceiptRow.cn/color`、`DaySummary.neutral` 均有默认值，旧存档直接可读（已单测）。
16. **字体已子集化到 685 字**：用户输入的自定义项目名若含生僻字可能回退系统字体，不影响使用。
17. **桌面端非 Windows 退路 vault 前缀 `obf1:` 是混淆信封（固定 KEY XOR+base64）而非加密**：仅 Windows 走 DPAPI（`dpapi1:`）、Android 走 Keystore（AES-256-GCM）；该退路只在非 Windows 平台或无 DPAPI 时使用。
18. **Android 签名自校验的期望摘要以两段 XOR 掩码常量内置**：将来若更换 keystore 必须同步更新掩码常量（D-24）；当前对应 release 证书 `acc2204d…0a8`。
19. **桌面 ProGuard 混淆（`main-release`）**：保留 `MainKt/RenderScreensKt/VaultProbeKt`、kotlinx.serialization 与 JNA 规则；`data.*` 保留原名，其余业务/UI 类改短名。已在混淆 jar 上实测 15 屏渲染逐像素一致 + VaultProbe 全链路。
20. **4× 高清导出** = 截取真实界面位图后 2× 双线性放大（非矢量重排），见 D-08。
21. **截图来源**：`screenshots/desktop` 15 张 780×1688 为真实 Compose 离屏渲染；`screenshots/android` 15 张 1080×1920 为 MuMu 设备截屏；商店用 1080×1920 合成图来自离屏渲染；`release/store/windows_direct/screenshots` 8 张 1280×720 为离屏窗口渲染（D-33）。
22. **`docs/reference/`** 内为交接包原件的副本（原型 HTML、设计稿、吉祥物、交接稿），仅供追溯，不参与构建。
23. **自定义分类边界（W10）**：名字去空白截 4 字；权重 −2.0…+2.0 步进 0.25（每分钟得分）；颜色 8 选 1；图标固定用加号（不做图标选择、不填默认计时名与例项，默认计时名 = 分类名）；删除分类不删历史条目，历史小票/月账本按旧得分计，小票行名兜底「自定义」；自定义分类不参与「3A/兴趣」专有文案，只按权重正负归入收入/支出/中性栏。自定义分类不限数量、免费。
24. **动效边界（W11–W13）**：动效集中在按压（Apple `PressDown/PressUp` 弹簧，按下缩约 3.6%–7%）、悬停（`SlipRow` 1.024× 上浮 3.5dp + 指针暖光 + 动态投影；`tap` 分档微放大；色点 1.12×；行 +0.6%）、选票（四条弹簧 + 暖白闪 + 560ms 高光带 + 其余票 0.34 变暗，停留 240ms 后进页）、面板（底层屏缩 0.94× 圆角卡片；Sheet 不透明 `Sheet` 弹簧上滑、`SheetOut` 滑出；顶部 40dp 把手向下拖拽关闭：>24% 高度或 >900px/s 放走，向上 0.22× 橡皮筋，否则 `Sheet` 弹回）、iOS 式横推（旧屏退 1/3 压暗到 0.72）、数值 `ValuePulse`（放大 1.11→带 0.28 bounce 回落）与颜色 140ms 渐变；只动 `graphicsLayer`/alpha/绘制属性，不动布局与语义树，无无限循环。**未适配系统「移除动画 / 减弱动态效果」**（Android animator scale=0 或 Windows 关闭动画时仍会播放）。屏间横推期间 420ms 全屏屏蔽点按，这期间快速连点会被吞掉一次，属于有意行为。PICK 选票 240ms 延迟进入已用同步 `pickedKey` 守卫，同一帧连点两张票只认第一张。

## C. 发布前 Owner 必做（不能由 AI 代办）

25. 注册 Google Play 开发者账号（$25，需手机号+信用卡+身份验证）并按 `release/store/android_google_play/upload_notes.md` 走完上架；国内 Android 渠道见 `release/store/android_other/README.md`。
26. 把 `support@example.com` 占位符替换为真实支持邮箱（出现位置：`release/store/common/privacy_policy_zh/en.md|html`、`terms_zh/en.md`、`support_email_TODO.md`）。
27. 把隐私政策 HTML 托管为 https 链接后填入 Play Console。
28. 把 `secure/keystore`、`secure/license`、`secure/mapping` 离线备份（丢失无法更新 APK / 无法签发许可码）。
29. 真机装 `dist/android/时账_TIME_LEDGER_v1.0.0.apk` 补测一次（重点：重启/改时间/时区后的闹钟重排、真机通知；W10 七分类+自定义面板、W11 动效手感与帧率实机走一遍）。
30. （可选）购买 Windows 代码签名证书给 MSI 签名；购买 Apple Developer 做 macOS 签名+公证（并重编 dmg 以包含本轮 shared 修复）。
31. （可选）推 GitHub 配 Secrets 跑一次 CI（本轮未在 GitHub 上实跑，见 W8）。