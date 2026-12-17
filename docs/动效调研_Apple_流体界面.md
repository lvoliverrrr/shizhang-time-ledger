# 动效调研：Apple 流体界面（W13）

> 目的：用户认为 W12 的动效「不够丝滑」，要求大量调研并直接模仿 Apple 做得成功的动效，桌面端还要有鼠标悬停特效，整体「耐看、耐用、有交互感」。本文记录调研来源、从 Apple 公开资料里提炼的规则、换算到 Compose 的参数口径，以及每一条落在「时账」哪个控件上。

## 1. 调研来源

| 资料 | 关键内容 | 用在时账哪里 |
|---|---|---|
| WWDC18 803 *Designing Fluid Interfaces* https://developer.apple.com/videos/play/wwdc2018/803/ | 界面要「可打断」：手势中途改主意、松手按速度接续；交互跟手（直接操作）；反馈在手指按下时就开始；不要用固定时长卡住手势 | 选票弹簧保留速度（`SpringDriver` 显式传 `initialVelocity`）；Sheet 拖拽直接跟手、松手按速度投射；`SlipRow` 按下即压、松手弹起 |
| WWDC23 10158 *Animate with springs* https://developer.apple.com/videos/play/wwdc2023/10158/ | 用 `spring(duration, bounce)` 思考而不是刚度/阻尼：duration 是「大致多久落定」，bounce 0 = 不弹、1 = 显著弹；大位移/大面积用更长 duration，小控件用短 duration；按压用短而低的 bounce，松手回弹用略高的 bounce | `Motion.kt` 重写为 `Motion.apple<T>(duration, bounce)`，全部 token 按 Apple 语义命名与取值（见 §2） |
| WWDC24 10145 *Enhance your UI animations and transitions* https://developer.apple.com/videos/play/wwdc2024/10145/ | 转场保持「同一元素在前后两个状态可见」的连续感；导航 push 是新视图从后缘滑入、旧视图退让；转场过程中依然可以抓住继续拖 | 屏间改为 iOS 导航式横推：新屏整页从右滑入，旧屏向左退 1/3 并压暗，不叠影；Sheet 堆叠时底层页面缩成圆角卡片 |
| WWDC24 10152 *Create custom hover effects in visionOS* https://developer.apple.com/videos/play/wwdc2024/10152/ 与 HIG *Pointing devices* https://developer.apple.com/design/human-interface-guidelines/pointing-devices | 悬停不是换一套外观，而是「轻托一下」：轻微放大、上移、投影加深、随指针位置的高光；只放大不会挤到邻居的元素（用 overlay/视觉层，不参与布局） | 桌面指针悬停：PICK 票 `SlipRow` 上浮 3.5dp + 缩放 1.024 + 暖光径向高光跟随指针 + 动态投影；通用 `tap` 控件按尺寸分档微放大（0.8%–4.5%）并上浮；自定义色点悬停放大 1.12× + 淡光圈 |
| Apple HIG *Motion* https://developer.apple.com/design/human-interface-guidelines/motion | 动效服务于理解与状态连续，克制、可预期、不喧宾夺主；避免无意义的循环动画 | 全部为一次性过渡，无循环动画；只动 `graphicsLayer` 与绘制属性，不重排布局 |
| iOS 26 Liquid Glass / Sheet 堆叠（公开设计资料） | Sheet 出现时底层内容后退、缩成圆角卡片并压暗；Sheet 圆角、把手、可拖拽关闭 | 打开任意面板时底层屏幕 0.94×、圆角 18dp、轻下移；底部 Sheet 整块不透明滑入，顶部 40dp 把手区可向下拖拽关闭 |

## 2. 参数换算口径

Apple 的 `spring(duration, bounce)` 在「质量 m = 1」下对应：

\[
k = \left(\frac{2\pi}{d}\right)^2,\qquad c = 1 - \frac{4\pi b}{d}\ \ (b \ge 0),\qquad \zeta = \frac{c}{2\sqrt{k}} = 1 - b
\]

Compose 直接取 `spring(dampingRatio = 1 − b, stiffness = k)`；位移/尺寸类弹簧（`NavSlide`、`PageSlide`、`PageSize`）用同一组参数泛型化。`Motion.apple(duration, bounce)` 封装这一换算，业务代码只写 Apple 口径：

| Token | duration (s) | bounce | 用在 | 直觉 |
|---|---|---|---|---|
| `PressDown` | 0.20 | 0.00 | 所有按下（`tap`、选票、行、圆钮） | 按下要快、不回弹 |
| `PressUp` | 0.34 | 0.16 | 所有松手 | 松手有一点「回弹的果冻感」但不晃 |
| `HoverIn` | 0.26 | 0.06 | 指针进入悬停 | 轻托，几乎不弹 |
| `HoverOut` | 0.34 | 0.00 | 指针离开 | 平顺放下 |
| `Select` | 0.38 | 0.18 | 票/行/色点选中 | 弹起一次到位 |
| `Pop` | 0.42 | 0.22 | 选票放大与上提 | 比 Select 更明显一点点 |
| `Sheet` | 0.44 | 0.08 | 底部 Sheet 入场、拖拽未过阈值回弹 | 大面积、短促收住 |
| `SheetOut` | 0.34 | 0.00 | Sheet 退场 | 走的时候不回头 |
| `Card` | 0.38 | 0.14 | 居中卡片入场 | 轻微过冲 |
| `SheetDepth` | 0.46 | 0.04 | 底层页面后退成卡片 | 慢半拍、稳重 |
| `Nav` | 0.42 | 0.05 | 屏间横推 | 整页位移，不弹跳 |
| `ValueIn` | 0.16 | 0.00 | 数字变化瞬间放大 1.11 | 快进 |
| `ValueOut` | 0.42 | 0.28 | 数字回落 | 带一点回弹落定 |
| `ScrimIn` | tween 240ms | — | 遮罩淡入 | 线性时间即可 |
| `ScreenDim` | tween 260ms | — | 旧屏压暗到 0.72 | 与新屏位移同段 |

原则：默认 bounce = 0（smooth）；只有「手势动量」与「选中反馈」给 0.15–0.28；同一个弹簧驱动缩放、位移、旋转、投影，避免各动各的。

## 3. 落点清单（W13 实际改动）

### 3.1 通用按压 / 悬停（`components/Widgets.kt` 的 `Modifier.tap`）

- 悬停：`hoverable` 驱动 `HoverIn/HoverOut`，按 `hoverGain` 档位放大（默认按 `pressScale` 分档：0.008 / 0.016 / 0.028 / 0.045），并上浮 0.8–1.6dp。
- 按压：`PressDown` 缩 `1 − 0.036 × pressScale`（1.6 档约 5.8%）并下沉 0.7dp；松手 `PressUp`。
- 所有视觉变化只在 `graphicsLayer` 中读弹簧值，不改布局、不挤动邻居——对应 HIG 的 pointer 悬停原则。

### 3.2 PICK 选票（`ui/screens/ScreenPick.kt` 的 `SlipRow`）

- 四条独立弹簧：`hover`（缩放 1.024、上浮 3.5dp、右移 2dp、倾斜回正 55%、图标再抬 7° 且 1.10×）、`press`（再缩 7%、下沉 2dp、影子收紧）、`sel`（弹到 1.055、上浮 5dp、右移 4dp、倾角收到 0.25×）、`dim`（其余票变暗到 0.34、0.985×）。
- 悬停暖光：`pointerInput` 记录指针局部坐标，`drawBehind` 里画径向渐变暖光（中心 alpha 0.34、半径 0.95 倍票宽），随指针移动——即 WWDC24 hover 的「指针位置高光」简化版。
- 动态投影：`Fx.kt` 新增 `liftShadow(color, shape, dx, dy, halo)`，随选中/悬停/按压实时读弹簧，画硬投影 + 4 圈描边外晕（halo）。
- 点击瞬间：暖白 flash（90ms 到峰值再 420ms 淡出）+ 560ms 线性高光带从左扫到右；`onPickStart` 同步守卫保留，`awaitFrames(240)` 后才进入下一屏（离屏渲染按帧时钟计时，避免 `delay` 被渲染耗时压缩）。

### 3.3 屏间与 Sheet 层级（`ui/App.kt`、`overlays/Overlays.kt`）

- iOS 导航式横推：前进时新屏整页从右滑入（`Nav` spring），旧屏左移 1/3 同时压暗到 72%（`ScreenDim`）；返回反向。全程不透明、无叠影；过渡期有全屏输入屏蔽。
- Sheet 堆叠：`sheetOpen` 时底层屏幕层整体缩放 0.94、下移 3dp、圆角随进度长到 18dp 并裁切，露出 `#15120E` 深底——打开面板时页面像 iOS Sheet 一样后退成一张卡片。
- Sheet 入场：遮罩淡入（240ms），面板整块不透明从底部 `Sheet` 弹簧滑入；不再做整层 alpha 淡入，避免半透明叠影。
- Sheet 拖拽关闭：顶部 40dp 把手区按下后直接跟手（向下 1:1，向上 0.22× 橡皮筋阻尼）；遮罩随拖动比例淡出、底层卡片随拖动恢复；松手位移 > 24% 面板高度或向下速度 > 900px/s 就交给 `onClick()` 用 `SheetOut` 滑出，否则用 `Sheet` 弹簧弹回。
- 自定义面板三页：整页横推 `PageSlide`（0.40s，bounce 0.04）+ 高度 `PageSize`（0.44s，bounce 0）。

### 3.4 行、数值与颜色（`Overlays.kt`）

- `TierSheetRow`（补一笔/改一笔/自定义列表）：悬停 +0.6% 缩放、上浮 1.5dp、半透明底；按压 −2.4%；选中 +1.4%、上浮 2dp、左色条从 0.62 长到 1.0、右侧圆点弹出；全部 `springAsState`，无条件组合切换。
- `ValuePulse`：数字先 `ValueIn` 放大 1.11，再 `ValueOut`（bounce 0.28）回落；替代原来的硬 `snapTo(0.82)`。
- 新建分类色点：每个色点独立 hover / press / ring 三条弹簧；悬停 1.12× + 34dp 淡光圈（alpha 0.34），按压 0.92×；选中圈 0.6→1 弹出并带 2dp 边框。
- `MinBtn` / `WeightBtn`：`tap(pressScale = 1.6, hoverGain = 0.10)` 一类的「按尺寸分档」悬停放大。

### 3.5 验证工具（`desktopApp/.../RenderScreens.kt`）

- `-Pmode=film` 重写为 4 段、1190 帧 @60fps（390×844）：
  1. `v1_pick`（234 帧）：鼠标悬停→移动→悬停→点击「成长」→ 选中弹起、其余变暗 → 横推进 TODAY。
  2. `v2_sheet`（480 帧）：悬停自定义行并点击 → 面板三页推入 → ＋ 改权重（+0.5→0.75）→ 点色点 → 返回再加（+1.0）→ 权重页 +1→+1.25 → 关闭回弹。
  3. `v3_backfill`（320 帧）：打开补一笔 → 悬停「成长」行 → ＋两次 30→45→60 →  preset 90′ → 关闭。
  4. `v4_dismiss`（156 帧）：打开补一笔 → 按住把手向下拖 174px（面板跟手、背景卡片回弹）→ 松手滑出。
- 离屏渲染没有系统指针，`FilmCursor` 写出 `cursor_*.json` 轨迹；`D:\tools\w13_video.py` 用 PIL 把演示光标与点击扩散圈按轨迹叠到放大 2× 的帧上，再 ffmpeg 编码为 60fps MP4 与 GIF。
- 关键坑（已记入 WORKLOG）：离屏 `ImageComposeScene` 的 `delay()` 走真实墙钟而每帧渲染耗时 >16ms，会压缩延迟；新增 `awaitFrames(ms)` 用 `withFrameNanos` 按帧时钟等待。鼠标事件必须用 `PointerType.Mouse + PointerButton.Primary + PointerButtons(isPrimaryPressed = true)` 才能触发 `hoverable/clickable` 的真实路径。

## 4. 未做 / 边界

- 未在 Android 真机 / MuMu 上观察真实触摸手感与 60fps 帧率；未适配系统「减弱动态效果」（Android animator scale=0 / Windows 关闭动画时仍会播放）。
- 未做 iOS 18 `zoom transition` 那种「同一元素从列表格变为新视图」的共享元素转场（时账是跨屏切换，没有对应的单一源元素）。
- 悬停只对桌面指针生效（Compose `hoverable`），触屏端无悬停态；PICK 票、行、`tap` 控件都有悬停反馈，文本链接与滚动列表未加额外悬停。