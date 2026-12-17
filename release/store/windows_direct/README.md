# Windows 直接分发（官网 / GitHub Releases / 网盘）

## 现状（实测）
- `dist/windows/时账_TIME_LEDGER_v1.0.0_x64.msi` 已在 Windows 11 x64 实机构建（jpackage + ProGuard 混淆版）：**48,290,662 B**，SHA-256 `811bb4f2607d350a3b4bc5dfd896c0ff25371402064ac0cf0e5332bea019e4c6`（W13 重出：Apple 式动效重做 + 桌面悬停 + Sheet 拖拽关闭，与 60fps 演示视频同源构建；七分类首屏 + 自定义面板自 W10 起）。
- 已在 Windows 实机完成：静默安装/卸载（`msiexec /i|/x … /qn`，rc=0，卸载后安装目录与开始菜单/桌面快捷方式清空、`%APPDATA%\ShiZhang` 保留）、真实 exe 启动、核心流程走查（W2，锁屏会话下用 Attach API 注入；见 `docs/WORKLOG.md` W1/W2/W4/W6）、DPAPI 授权密文迁移、混淆 jar 离屏渲染 15 屏与截图逐像素一致。
- 仍未做：MSI 代码签名（Authenticode）→ 首次运行可能出现 SmartScreen「更多信息 → 仍要运行」；ARM64/Windows 10 实机；锁屏下无法人工点托盘气泡（以 `SystemTray icons=1` 为证）。

## 用户安装（MSI）
1. 双击 `时账_TIME_LEDGER_v1.0.0_x64.msi` 安装（每用户安装，无需管理员）；或静默：`msiexec /i "时账_TIME_LEDGER_v1.0.0_x64.msi" /qn`。
2. 启动「时账 TIME LEDGER」（安装目录 `%LOCALAPPDATA%\时账 TIME LEDGER\`）；托盘区通知在应用运行时弹出（睡点到达时）。
3. 数据：`%APPDATA%\ShiZhang\shizhang_state.json`（账本状态）+ `%APPDATA%\ShiZhang\entitlement.vault`（Pro 授权 DPAPI 密文，绑定当前 Windows 用户）；小票保存到 `%USERPROFILE%\Pictures\时账\`。
4. 卸载：设置 → 应用 → 时账 TIME LEDGER → 卸载；或 `msiexec /x "时账_TIME_LEDGER_v1.0.0_x64.msi" /qn`。卸载**不删除** `%APPDATA%\ShiZhang` 的账本与授权。
5. 同版本覆盖安装会报 1638，请先卸载旧版再装。

## 商店/展示图
- `release/store/windows_direct/screenshots/01_onb1.png … 08_guide.png`：8 张 1280×720（共享 UI 离屏「窗口」渲染，深底 + 390dp 内容列居中，`docs/DECISIONS.md` D-33；W13 已重渲染；动效演示见 `dist/motion/时账_W13_动效演示_60fps.mp4`）。

## 验收状态
- [x] 代码与 macOS 共享同一 `desktopMain` 实现，225 条单测在 Windows 全绿（W1 187 → W4 202 → W10 224 → W11 225，W13 重跑 225）
- [x] Windows 实机构建 MSI（ProGuard 混淆 `main-release`）、静默安装/卸载、真实 exe 启动、数据持久化、DPAPI vault 迁移
- [x] 核心流程走查（W2：onboarding→选档→计时→小票保存 PNG→晚安→月账本→月票→补一笔→改一笔→三问→Pro/许可码/存长图；锁屏限制见 WORKLOG W2）
- [ ] 真机（非锁屏会话）人工点一遍托盘通知气泡与 ProSheet 键入
- [ ] 代码签名（EV/OV 证书需购买）