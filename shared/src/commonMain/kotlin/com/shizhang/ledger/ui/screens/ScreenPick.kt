package com.shizhang.ledger.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.shizhang.ledger.domain.Category
import com.shizhang.ledger.domain.RATE_ORDER
import com.shizhang.ledger.domain.doneLine
import com.shizhang.ledger.domain.signed
import com.shizhang.ledger.domain.toCategory
import com.shizhang.ledger.domain.weekdayCn
import com.shizhang.ledger.generated.resources.Res
import com.shizhang.ledger.generated.resources.piao_ask
import com.shizhang.ledger.ui.AppViewModel
import com.shizhang.ledger.ui.PickMeta
import com.shizhang.ledger.ui.components.ScreenRoot
import com.shizhang.ledger.ui.components.SparkIcon
import com.shizhang.ledger.ui.components.Tape
import com.shizhang.ledger.ui.components.TierIcon
import com.shizhang.ledger.ui.components.TopBar
import com.shizhang.ledger.ui.components.Txt
import com.shizhang.ledger.ui.components.dashedBorder
import com.shizhang.ledger.ui.components.dottedUnderline
import com.shizhang.ledger.ui.components.hardShadow
import com.shizhang.ledger.ui.components.liftShadow
import com.shizhang.ledger.ui.components.outlinePath
import com.shizhang.ledger.ui.components.tap
import com.shizhang.ledger.ui.theme.AppFonts
import com.shizhang.ledger.ui.theme.C
import com.shizhang.ledger.ui.theme.LocalFonts
import com.shizhang.ledger.ui.theme.Motion
import com.shizhang.ledger.ui.theme.awaitFrames
import com.shizhang.ledger.ui.theme.springAsState
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

private data class SlipStyle(val indent: Dp, val trim: Dp, val rot: Float)

/** 票根板 7 个内置分类的错落排布（左缩进 / 右收进 / 倾角）。 */
private val BUILTIN_STYLES = listOf(
    SlipStyle(0.dp, 2.dp, -1.25f),   // 正事
    SlipStyle(14.dp, 8.dp, 1.05f),   // 成长
    SlipStyle(8.dp, 6.dp, -0.90f),   // 健康
    SlipStyle(22.dp, 22.dp, -0.80f), // 生活
    SlipStyle(12.dp, 12.dp, 0.95f),  // 关系
    SlipStyle(6.dp, 14.dp, 1.00f),   // 兴趣
    SlipStyle(2.dp, 4.dp, -1.15f),   // 消遣
)
private val CUSTOM_STYLE = SlipStyle(16.dp, 10.dp, 1.10f)

/** W10：按可用高度分三档密度，保证 7 张票 + 自定义入口在 390×844、1280×720（390×720）与 360×640 都不溢出。 */
private data class PickDims(
    val heroH: Dp,
    val slipH: Dp,
    val gap: Dp,
    val nameSp: Float,
    val egSp: Float,
    val heroTitleSp: Float,
    val heroSubSp: Float,
    val imageW: Dp,
    val bubbleW: Dp,
    val bubbleTop: Dp,
    val bubblePadH: Dp,
    val bubblePadV: Dp,
)

private fun pickDims(maxHeight: Dp): PickDims = when {
    maxHeight >= 800.dp -> PickDims(
        heroH = 200.dp, slipH = 52.dp, gap = 6.dp, nameSp = 18.5f, egSp = 8.3f,
        heroTitleSp = 25f, heroSubSp = 10.5f, imageW = 168.dp, bubbleW = 262.dp,
        bubbleTop = 12.dp, bubblePadH = 15.dp, bubblePadV = 13.dp,
    )
    maxHeight >= 660.dp -> PickDims(
        heroH = 158.dp, slipH = 44.dp, gap = 5.dp, nameSp = 17.5f, egSp = 8.0f,
        heroTitleSp = 23f, heroSubSp = 10f, imageW = 136.dp, bubbleW = 252.dp,
        bubbleTop = 8.dp, bubblePadH = 13.dp, bubblePadV = 10.dp,
    )
    else -> PickDims(
        heroH = 116.dp, slipH = 44.dp, gap = 4.dp, nameSp = 17f, egSp = 7.8f,
        heroTitleSp = 20.5f, heroSubSp = 9.5f, imageW = 100.dp, bubbleW = 236.dp,
        bubbleTop = 4.dp, bubblePadH = 11.dp, bubblePadV = 8.dp,
    )
}

@Composable
fun PickScreen(vm: AppViewModel) {
    val f = LocalFonts.current
    val meta = vm.pickMeta
    val data = vm.data
    val isOnb = meta == PickMeta.FIRST
    val dayKey = vm.activeDayKey
    val net = vm.currentNet()
    val catalog = vm.catalog
    val customs = catalog.custom

    val title: String
    var sub = ""
    var showLast = false
    when {
        isOnb -> { title = "现在，在做哪件？"; sub = "点一件，我就开始记。" }
        meta == PickMeta.AGAIN -> title = "新的一天，\n先做哪件？"
        meta == PickMeta.DONE -> {
            title = "接下来，做哪件？"
            val ld = data.lastDone
            if (ld != null) {
                if (ld.none) sub = "还没到一分钟，没记上。"
                else { sub = doneLine(ld.tier); showLast = true }
            }
        }
        else -> {
            title = "接下来，做哪件？"
            showLast = data.lastDone != null && !data.lastDone!!.none
        }
    }
    val lastText = data.lastDone?.let { ld ->
        val cn = catalog.byKey(ld.tier)?.cn ?: "自定义"
        "上一件 · $cn ${ld.sub.orEmpty()} ${ld.min}′ ${signed(ld.score)}"
    } ?: ""

    // W10 选中反馈：点中哪张，其余票根变暗让位；短暂停留后进入今日页（或自定义面板）
    var pickedKey by remember { mutableStateOf<String?>(null) }
    // W14 悬停焦点：指针停在哪张，哪张被托起，其余票根轻轻退开让位
    var hoverKey by remember { mutableStateOf<String?>(null) }
    // 点「自定义」会停在 PICK 上弹面板：面板一开就把选中态收回去，关掉面板后票板恢复原样
    LaunchedEffect(vm.overlay) { if (vm.overlay != null) pickedKey = null }

    ScreenRoot(night = true) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val dims = pickDims(maxHeight)
            Column(Modifier.fillMaxSize().padding(bottom = 12.dp)) {
                if (isOnb) TopBar(steps = 3, night = true)
                else TopBar(note = "${weekdayCn(dayKey)} · 今天 ${signed(net)}", night = true)

                Spacer(Modifier.weight(1f))

                PickHero(f, dims, title, sub, showLast, lastText)

                // rate board：7 个内置分类 + 「自定义」一级入口
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(dims.gap)) {
                    for ((i, t) in RATE_ORDER.withIndex()) {
                        val cat = catalog.byKey(t.key) ?: t.toCategory()
                        val st = BUILTIN_STYLES[i]
                        SlipRow(
                            cat = cat, style = st, dims = dims,
                            picked = pickedKey == cat.key,
                            dimmed = pickedKey != null && pickedKey != cat.key,
                            receded = pickedKey == null && hoverKey != null && hoverKey != cat.key,
                            onHoverChange = { on -> hoverKey = if (on) cat.key else if (hoverKey == cat.key) null else hoverKey },
                            onPickStart = { if (pickedKey == null) { pickedKey = cat.key; true } else false },
                        ) { bounds -> vm.startCategory(cat, bounds) }
                    }
                    SlipRow(
                        cat = Category("__custom__", "自定义", 0.0, "＋", 0xFFC9A55C, "", "", "custom", false),
                        style = CUSTOM_STYLE, dims = dims,
                        picked = pickedKey == "__custom__",
                        dimmed = pickedKey != null && pickedKey != "__custom__",
                        receded = pickedKey == null && hoverKey != null && hoverKey != "__custom__",
                        onHoverChange = { on -> hoverKey = if (on) "__custom__" else if (hoverKey == "__custom__") null else hoverKey },
                        onPickStart = { if (pickedKey == null) { pickedKey = "__custom__"; true } else false },
                        customEntry = true,
                        stubOverride = "＋",
                        subtitleOverride = if (customs.isEmpty()) "写一个自己的分类" else customs.joinToString(" · ") { it.cn },
                    ) { _ -> vm.openCustom() }
                }

                Spacer(Modifier.weight(1f))

                // ask-foot
                Row(
                    // W-07: 底部链接行 min 44dp，避免 48dp 触控外扩被屏幕底边截掉
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(start = 14.dp, end = 14.dp, top = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Txt("拿不准？", f.sans400, 9.5.sp, Color(0xFFD5CCB7), Modifier.dottedUnderline(Color(0xFF8E846F)).tap { vm.openGuide() }, letterSpacing = 0.5.sp, lineHeight = 13.sp)
                    if (!isOnb && data.entries.isNotEmpty()) {
                        Txt(" · ", f.sans400, 9.sp, Color(0xFF6F6551))
                        Txt("先看看账", f.sans400, 9.5.sp, Color(0xFFD5CCB7), Modifier.dottedUnderline(Color(0xFF8E846F)).tap { vm.closePickToToday() }, letterSpacing = 0.5.sp, lineHeight = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PickHero(f: AppFonts, dims: PickDims, title: String, sub: String, showLast: Boolean, lastText: String) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(dims.heroH)) {
        // sparkles
        SparkIcon(Color(0xFFF6F0DE).copy(alpha = 0.7f), 12.dp, Modifier.align(Alignment.TopStart).offset(x = dims.bubbleW + 26.dp, y = 4.dp).rotate(12f))
        SparkIcon(Color(0xFFC9A55C).copy(alpha = 0.8f), 8.dp, Modifier.align(Alignment.BottomStart).offset(x = 8.dp, y = (-4).dp).rotate(-8f))

        // mascot
        Image(
            painterResource(Res.drawable.piao_ask), null,
            Modifier.align(Alignment.BottomEnd).offset(x = 40.dp, y = 4.dp).width(dims.imageW),
            contentScale = ContentScale.Fit,
        )

        // bubble
        val bubbleShape = RoundedCornerShape(topStart = 20.dp, topEnd = 24.dp, bottomEnd = 22.dp, bottomStart = 18.dp)
        Column(Modifier.align(Alignment.TopStart).padding(start = 4.dp, top = dims.bubbleTop).width(dims.bubbleW)) {
            Box(
                Modifier.rotate(-1.4f)
                    .hardShadow(Color(0xFFC9A55C).copy(alpha = 0.86f), bubbleShape, 4.dp, 5.dp)
                    .clip(bubbleShape)
                    .background(C.paper)
                    .border(1.5.dp, C.ink, bubbleShape)
                    .padding(start = dims.bubblePadH, end = dims.bubblePadH, top = dims.bubblePadV, bottom = dims.bubblePadV),
            ) {
                Column {
                    Txt(title, f.serif900, dims.heroTitleSp.sp, C.ink, lineHeight = (dims.heroTitleSp * 1.22f).sp, letterSpacing = 0.2.sp)
                    if (sub.isNotEmpty()) {
                        Txt(sub, f.sans400, dims.heroSubSp.sp, Color(0xFF5F5745), Modifier.padding(top = if (showLast) 4.dp else 6.dp), lineHeight = (dims.heroSubSp * 1.6f).sp)
                    }
                    if (showLast) {
                        Row(
                            Modifier.padding(top = 7.dp).rotate(-0.8f)
                                .hardShadow(Color(0x38000000), RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp), 2.dp, 2.dp)
                                .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                                .background(C.paper2)
                                .border(1.dp, C.ink, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                                .padding(start = 11.dp, end = 9.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.width(4.dp).height(14.dp).background(C.redDeep))
                            Spacer(Modifier.width(6.dp))
                            Txt(lastText, f.mono400, 8.5.sp, C.ink, lineHeight = 12.sp, maxLines = 1)
                        }
                    }
                }
            }
            // tail：紧跟气泡底部，高度随气泡自适应
            Box(
                Modifier.padding(start = dims.bubbleW - 58.dp).size(14.dp).offset(y = (-7).dp).rotate(45f)
                    .background(C.paper)
                    .drawBehind {
                        drawLine(C.ink, Offset(size.width, 0f), Offset(size.width, size.height), 1.5.dp.toPx())
                        drawLine(C.ink, Offset(0f, size.height), Offset(size.width, size.height), 1.5.dp.toPx())
                    },
            )
        }
        // bubble tape
        Tape(width = 46.dp, height = 13.dp, modifier = Modifier.align(Alignment.TopStart).offset(x = 26.dp, y = dims.bubbleTop - 8.dp), rotation = -3.5f, alpha = 0.84f)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SlipRow(
    cat: Category,
    style: SlipStyle,
    dims: PickDims,
    picked: Boolean,
    dimmed: Boolean,
    receded: Boolean = false,
    onHoverChange: (Boolean) -> Unit = {},
    onPickStart: () -> Boolean,
    customEntry: Boolean = false,
    stubOverride: String? = null,
    subtitleOverride: String? = null,
    onClick: (Rect) -> Unit,
) {
    val f = LocalFonts.current
    val life = cat.key == "life"
    val color = Color(cat.color)
    val cut = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    // W14：选票交互重做（Apple 流体界面 / visionOS 焦点感）：
    // - 悬停（桌面指针）：立刻托起 8dp、放大 3.6%、回正、随指针做 ±4° 的 3D 微倾，投影拉远加深，
    //   指针位置泛出大范围暖光 + 纸边亮起一圈描边，图标转 10° 放大 16%。
    // - 按下：快速缩 7.5% 下沉；松手 snappy 弹起。
    // - 选中：弹起 1.06 + 闪白 + 高光带扫过，其余票变暗退开；短暂停留后把票根矩形交给 App，
    //   由 App 播「唰全屏成幕布 → 幕布上提露出今日页」的整屏过渡。
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val hovered by src.collectIsHoveredAsState()
    var cursor by remember { mutableStateOf(Offset.Unspecified) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    var sizePx by remember { mutableStateOf(Size.Zero) }
    val interactive = !picked && !dimmed
    val hoverOn = hovered && interactive
    val hover = springAsState(if (hoverOn) 1f else 0f, if (hoverOn) Motion.SlipHover else Motion.SlipHoverOut, "slip-hover")
    val press = springAsState(if (pressed && interactive) 1f else 0f, if (pressed && interactive) Motion.PressDown else Motion.PressUp, "slip-press")
    val sel = springAsState(if (picked) 1f else 0f, Motion.Pop, "slip-sel")
    val dim = springAsState(if (dimmed) 1f else 0f, Motion.Select, "slip-dim")
    val rec = springAsState(if (receded) 1f else 0f, Motion.HoverOut, "slip-recede")
    LaunchedEffect(hoverOn) { onHoverChange(hoverOn) }
    val flash = remember { Animatable(0f) }
    val glint = remember { Animatable(0f) }
    LaunchedEffect(picked) {
        if (picked) {
            flash.snapTo(0f)
            flash.animateTo(1f, tween(90, easing = FastOutSlowInEasing))
            flash.animateTo(0f, tween(420, easing = FastOutSlowInEasing))
            glint.snapTo(0f)
            glint.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
        } else {
            flash.snapTo(0f)
            glint.snapTo(0f)
        }
    }
    Box(Modifier.fillMaxWidth().height(dims.slipH).padding(start = style.indent, end = style.trim)) {
        Row(
            Modifier.fillMaxSize().zIndex(if (hoverOn) 2f else 0f)
                .onGloballyPositioned { c ->
                    bounds = c.boundsInRoot()
                    sizePx = Size(c.size.width.toFloat(), c.size.height.toFloat())
                }
                .graphicsLayer {
                    val h = hover.value
                    val p = press.value
                    val sv = sel.value
                    val dv = dim.value
                    val rv = rec.value
                    // 悬停完全回正，并随指针做一点 3D 微倾（visionOS 纸上悬浮感）
                    rotationZ = style.rot * (1f - 1f * h - 1.25f * sv)
                    val nx = if (cursor.isSpecified && sizePx.width > 1f) cursor.x / sizePx.width - 0.5f else 0f
                    val ny = if (cursor.isSpecified && sizePx.height > 1f) cursor.y / sizePx.height - 0.5f else 0f
                    cameraDistance = 24f * density
                    rotationY = nx * 11f * h * (if (interactive) 1f else 0f)
                    rotationX = -ny * 8f * h * (if (interactive) 1f else 0f)
                    val scale = (1f + 0.042f * h - 0.075f * p + 0.06f * sv) * (1f - 0.02f * dv) * (1f - 0.018f * rv)
                    scaleX = scale
                    scaleY = scale
                    translationY = (-10.dp * h + 2.dp * p - 6.dp * sv).toPx()
                    translationX = (4.dp * h + 4.dp * sv - 1.dp * p - 2.dp * rv).toPx()
                    alpha = (1f - 0.74f * dv) * (1f - 0.30f * rv)
                }
                .then(
                    if (!life) Modifier.liftShadow(
                        color = Color(0x80000000),
                        shape = cut,
                        dx = { 2f + 3.2f * hover.value + 2.6f * sel.value - 0.8f * press.value },
                        dy = { 2.5f + 8.0f * hover.value + 3.8f * sel.value - 1.2f * press.value },
                        halo = { maxOf(hover.value * 1.35f, sel.value * 1.15f) },
                    ) else Modifier,
                )
                .clip(cut)
                .background(
                    when {
                        customEntry -> C.paper2
                        life -> Color(0x0EF6F0DE)
                        else -> C.paper
                    },
                )
                .then(
                    when {
                        customEntry -> Modifier.dashedBorder(Color(0xFFC9A55C), 1.4.dp, cut, floatArrayOf(6f, 4f))
                        life -> Modifier.border(1.3.dp, Color(0x52F6F0DE), cut)
                        else -> Modifier
                    },
                )
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent()
                            when (e.type) {
                                PointerEventType.Enter, PointerEventType.Move -> {
                                    val pos = e.changes.firstOrNull()?.position
                                    if (pos != null) cursor = pos
                                }
                                PointerEventType.Exit -> cursor = Offset.Unspecified
                                else -> {}
                            }
                        }
                    }
                }
                .hoverable(src)
                .clickable(interactionSource = src, indication = null) {
                    // W11：onPickStart 同步守卫（pickedKey == null 时置位并返回 true），同一帧连点两次只触发一次
                    if (!picked && !dimmed && onPickStart()) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        scope.launch {
                            awaitFrames(Motion.PICK_HOLD_MS.toLong())
                            onClick(bounds)
                        }
                    }
                }
                .pointerHoverIcon(PointerIcon.Hand)
                .drawWithContent {
                    drawContent()
                    val h = hover.value.coerceIn(0f, 1.2f)
                    val c = cursor
                    // 指针位置的暖色高光：大范围、明显但克制，像光落在纸上
                    if (h > 0.002f && c.isSpecified) {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFFFF8E4).copy(alpha = 0.60f * h),
                                    Color(0xFFFFF3D4).copy(alpha = 0.22f * h),
                                    Color.Transparent,
                                ),
                                center = c,
                                radius = size.width * 1.05f,
                            ),
                        )
                        // 顶部一条很淡的受光边
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFFFFF8E4).copy(alpha = 0.22f * h), Color.Transparent),
                                startY = 0f, endY = size.height * 0.45f,
                            ),
                        )
                    }
                    // 悬停时纸边亮起一圈暖白细线
                    if (h > 0.01f) {
                        val path = cut.outlinePath(size, layoutDirection)
                        drawPath(path, Color(0xFFFFF6DC).copy(alpha = 0.78f * h.coerceAtMost(1f)), style = Stroke(2.0.dp.toPx()))
                    }
                    // 选中：暖白闪（90ms 冲到峰值、420ms 平滑淡出）
                    val fl = flash.value.coerceIn(0f, 1f)
                    if (fl > 0.001f) drawRect(Color(0xFFFFF7DF).copy(alpha = 0.42f * fl))
                    // 选中：560ms 高光带从左扫到右
                    val gv = glint.value
                    if (picked && gv > 0.001f && gv < 0.999f) {
                        val cx = (-0.35f + 1.70f * gv) * size.width
                        val half = size.width * 0.18f
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(Color.Transparent, Color(0xFFFFF9E8).copy(alpha = 0.44f), Color.Transparent),
                                start = Offset(cx - half, 0f),
                                end = Offset(cx + half, size.height * 0.30f),
                            ),
                        )
                    }
                },
        ) {
            // stub
            val stubBg = when {
                customEntry -> Color(0xFF3A3226)
                life -> Color(0x29F6F0DE)
                else -> color
            }
            Box(
                Modifier.width(58.dp).fillMaxHeight().background(stubBg),
                contentAlignment = Alignment.Center,
            ) {
                Txt(
                    stubOverride ?: cat.rateLabel, f.mono800, if (customEntry) 19.sp else 15.sp,
                    if (life || customEntry) Color(0xFFF1E9D6) else C.paper2,
                    Modifier.rotate(-4f), letterSpacing = (-0.5).sp, lineHeight = 17.sp, maxLines = 1,
                )
            }
            // main
            Column(
                Modifier.weight(1f).fillMaxHeight().padding(start = 12.dp, end = 4.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                val nameColor = when {
                    customEntry -> C.ink
                    life -> Color(0xFFEDE5D1)
                    else -> C.ink
                }
                Txt(
                    cat.cn, f.serif900, dims.nameSp.sp, nameColor,
                    lineHeight = (dims.nameSp * 1.05f).sp, letterSpacing = 1.5.sp, maxLines = 1,
                )
                Txt(
                    subtitleOverride ?: cat.eg, f.sans400, dims.egSp.sp,
                    when {
                        customEntry -> Color(0xFF7C715B)
                        life -> Color(0xFFA69D87)
                        else -> Color(0xFF5F5745)
                    },
                    Modifier.padding(top = 2.dp), lineHeight = (dims.egSp * 1.44f).sp, maxLines = 1, letterSpacing = 0.1.sp,
                    overflow = TextOverflow.Ellipsis, // W-06: 360dp+1.3× 字号下副标题一行放不下时用省略号收尾，不再硬裁掉半个字
                )
            }
            // icon
            Box(Modifier.width(54.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                val iconCol = when {
                    customEntry -> Color(0xFFC9A55C)
                    life -> Color(0xFFC6BBA4)
                    else -> color
                }
                Box(
                    Modifier.size(32.dp).graphicsLayer {
                        // W14：悬停时图标转 10°、放大 16%，选中再轻微回弹，像被指针碰了一下
                        rotationZ = -8f - 12f * hover.value + 4f * sel.value
                        val s = 1f + 0.18f * hover.value + 0.08f * sel.value
                        scaleX = s
                        scaleY = s
                    }.dashedBorder(
                            iconCol.copy(alpha = if (life) 0.4f else 0.55f),
                            1.2.dp, CircleShape, floatArrayOf(3f, 3f),
                        ),
                )
                TierIcon(cat.icon, iconCol, 20.dp)
            }
        }
        // punch holes
        if (!life && !customEntry) {
            Box(Modifier.offset(x = 53.dp, y = (-5).dp).size(10.dp).clip(CircleShape).background(C.night))
            Box(Modifier.align(Alignment.BottomStart).offset(x = 53.dp, y = 5.dp).size(10.dp).clip(CircleShape).background(C.night))
        }
    }
}