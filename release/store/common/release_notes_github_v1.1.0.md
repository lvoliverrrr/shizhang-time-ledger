# 时账 TIME LEDGER v1.1.0 — W14 动效重做

一天一张票，把时间当钱花。Kotlin Multiplatform + Compose Multiplatform 的跨端时间记账应用（Android / Windows / macOS）。

这一版专门重做了交互动效：**桌面端悬停有明确反馈，点击分类票后会从票根「唰」地扩成一整屏分类色幕布，再整片向上提起，露出今日页。**

## 下载

| 平台 | 文件 | 说明 |
| --- | --- | --- |
| Android | `shizhang-time-ledger-v1.1.0.apk` | 直接安装（W14 最新构建，versionCode 2） |
| Android | `shizhang-time-ledger-v1.1.0.aab` | Google Play 上传包（W14 最新构建） |
| Windows x64 | `shizhang-time-ledger-v1.1.0-windows-x64.msi` | 双击安装（W14 最新构建） |
| 演示视频 | `time-ledger-w14-motion-demo-60fps.mp4`、`time-ledger-w14-motion-preview.gif` | W14 动效演示（60fps 离屏渲染 + 后期叠加演示光标，20.9s） |
| 校验 | `SHA256SUMS.txt` | 以上全部附件的 SHA-256 |

> 从 v1.0.0 升级：Windows 直接安装 v1.1.0 MSI 即可（版本号已从 1.0.0 升到 1.1.0，可以覆盖升级）；Android 安装包使用同一签名，可直接覆盖安装。

## W14 更新内容

- **悬停（桌面端鼠标）**：鼠标移上分类票时，票整张向上托起、放大约 4.2%，并随指针位置做 ±11°/±8° 的 3D 微倾；投影拉远加深、暖光径向高光铺开、顶部受光边和暖白描边亮起，图标微微旋转放大；同一时刻其他票退开变暗，让当前这张更聚焦。按钮、色点、列表行的悬停分档也加大到 1.2%–6.0%，不再「没反应」。
- **点击 → 全屏幕布**：点中一张分类票，票先按一下、弹起闪白（停留缩短到 120ms），随后票根的矩形以弹簧曲线扩张成整屏，纸色染成该分类的代表色；扩张过程中从纸面里显出巨幅汇率、分类名与默认权重（例如「+0.5 成长」），带点阵纹理、斜向扫光和右上暖光。盖满后无动画切到今日页，整片幕布再向上提起退场，内容带视差迎上，今日页从 0.982 轻弹回 1。
- **全局手感**：按压更快（0.16s），松手回弹更稳（0.30s / bounce 0.18），悬停进入更干脆（0.16s / bounce 0.10）；弹簧参数统一按 Apple `spring(duration, bounce)` 口径。
- 保留 v1.0.0 全部能力：七分类汇率计时（正事 / 成长 / 健康 / 生活 / 关系 / 兴趣 / 消遣）、第 8 行「自定义」一级入口（名字 / 权重 / 颜色自建，也可改内置分类权重）、今日净收益、日结小票、月账本、月票彩蛋与月签、睡点自动打票、PNG 小票导出、离线买断 Pro。

## 说明

- W14 演示视频由 Compose 离屏渲染真实指针事件（`hoverable` + `PointerType.Mouse`）逐帧输出 60fps 后编码；本机 Windows 真实窗口抓屏受桌面会话遮挡，未能额外录屏，但离屏走的是与桌面端相同的共享 UI 代码。
- 本版未提供 macOS 安装包：本机为 Windows，W14 未在 Mac 上重编；旧版 DMG 已从发布页移除，避免与最新动效版混淆。macOS 源码仍在仓库中，可在 Mac 上用 `scripts/build_macos_dmg.sh` 构建。

## English (brief)

v1.1.0 is the W14 motion redesign of TIME LEDGER.

- **Hover (desktop pointer):** the hovered ticket lifts ~10dp and scales ~4.2%, tilts slightly with pointer position, deepens its shadow, lights a warm radial highlight and top edge, and turns its icon; sibling tickets dim and recede.
- **Click → full-screen curtain:** after a short press/flash, the tapped ticket's rectangle springs out to fill the whole screen in that category's color, revealing the large rate and category name, then the whole curtain lifts away to reveal the Today screen with parallax.
- All v1.0.0 features remain: seven built-in categories plus a Custom entry (custom name/weight/color, editable weights), daily net result, receipts, monthly ledger, bedtime auto-receipt, PNG export and optional offline Pro.
- Android and Windows assets are the latest W14 builds (version 1.1.0 / versionCode 2). No macOS package is included in this release: the old v1.0.0 DMG has been removed from the release page so only the latest version is offered; the macOS source remains in the repo and can be built on a Mac with `scripts/build_macos_dmg.sh`. The demo video is a 60 fps offscreen render with a composited cursor overlay.