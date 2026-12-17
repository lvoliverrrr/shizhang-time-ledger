package com.shizhang.ledger.ui.overlays

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shizhang.ledger.domain.CUSTOM_COLORS
import com.shizhang.ledger.domain.Category
import com.shizhang.ledger.domain.RATE_ORDER
import com.shizhang.ledger.domain.rateLabelOf
import com.shizhang.ledger.domain.ratePerHourText
import com.shizhang.ledger.domain.scoreOf
import com.shizhang.ledger.domain.signed
import com.shizhang.ledger.domain.toCategory
import com.shizhang.ledger.ui.AppViewModel
import com.shizhang.ledger.ui.OverlayState
import com.shizhang.ledger.ui.components.Txt
import com.shizhang.ledger.ui.components.dottedUnderline
import com.shizhang.ledger.ui.components.hardShadow
import com.shizhang.ledger.ui.components.tap
import com.shizhang.ledger.ui.components.topDashed
import com.shizhang.ledger.ui.theme.C
import com.shizhang.ledger.ui.theme.LocalFonts
import com.shizhang.ledger.ui.theme.LocalMotionEnabled
import com.shizhang.ledger.ui.theme.Motion
import com.shizhang.ledger.ui.theme.SpringDriver
import com.shizhang.ledger.ui.theme.rememberSpring
import com.shizhang.ledger.ui.theme.springAsState

/** W13：面板「在场度」0→1（入场）与 1→0（退场）由 OverlayHost 统一驱动，Mask 只读它；无 provider 时（ProSheet）Mask 自己驱动入场。 */
private val LocalOverlayPresence = compositionLocalOf<SpringDriver?> { null }

@Composable
fun OverlayHost(vm: AppViewModel) {
    val motion = LocalMotionEnabled.current
    val live = vm.overlay
    var held by remember { mutableStateOf<OverlayState?>(live) }
    val presence = rememberSpring(if (!motion && live != null) 1f else 0f)
    LaunchedEffect(live, motion) {
        if (live != null) {
            held = live
            // 入场从 0 弹簧到 1；若上一次面板还在退场途中被新面板接替，则带着当前速度反向回 1
            if (motion) presence.animateTo(1f, Motion.Sheet) else presence.snapTo(1f)
        } else if (held != null) {
            // 退场：面板整块不透明地下滑出屏幕，遮罩同一条弹簧淡掉；结束后才从组合里移除
            if (motion) presence.animateTo(0f, Motion.SheetOut) else presence.snapTo(0f)
            held = null
        }
    }
    val shown = live ?: held
    if (shown != null) {
        CompositionLocalProvider(LocalOverlayPresence provides presence) {
            when (shown) {
                OverlayState.Guide -> GuideOverlay(vm)
                OverlayState.Custom -> CustomOverlay(vm)
                is OverlayState.Backfill -> BackfillOverlay(vm, shown)
                is OverlayState.Edit -> EditOverlay(vm, shown)
            }
        }
    }
}

@Composable
private fun Mask(center: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val motion = LocalMotionEnabled.current
    val shared = LocalOverlayPresence.current
    // W13（Apple sheet 口径）：遮罩随在场度淡入；底部 sheet 整块不透明地从屏幕底部 spring(duration 0.44, bounce 0.08) 滑入，
    // 居中卡片从 0.90 放大并上浮 14dp 淡入；退场由 OverlayHost 用 duration 0.34 不回弹的弹簧整块滑下。
    // 不再给底部面板做整层 alpha 淡入淡出，避免滑到一半时半透明叠影。
    val scrim = remember { Animatable(if (motion) 0f else 1f) }
    val ownPanel = rememberSpring(if (motion) 0f else 1f)
    if (shared == null) {
        LaunchedEffect(Unit) {
            if (motion) {
                scrim.animateTo(1f, Motion.ScrimIn)
                ownPanel.animateTo(1f, if (center) Motion.Card else Motion.Sheet)
            }
        }
    }
    val base = Color(0x8017140F)
    // W13：底部面板支持按住顶部把手向下拖拽关闭（Apple sheet 的直接操作 + 速度投射）：
    // 拖到 24% 高度或松手速度 > 900px/s 就放走，否则用 sheet 弹簧弹回；向上拖有 0.22× 橡皮筋阻尼。
    var panelH by remember { mutableFloatStateOf(0f) }
    var dragPx by remember { mutableFloatStateOf(0f) }
    val dragAnim = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Box(
        Modifier.fillMaxSize().drawBehind {
            val p = shared?.value ?: scrim.value
            val dr = dragPx
            val shrink = if (panelH > 0f) (dr / panelH).coerceIn(0f, 0.65f) else 0f
            drawRect(base.copy(alpha = (base.alpha * (p * (1f - shrink)).coerceIn(0f, 1f))))
        }.tap(onClick = onClick).pointerInput(center) {
            // 拖拽手势挂在最外层（面板的祖先）上：这样面板自身可点区域不会挡住手势；
            // 局部坐标即全屏坐标（390×844），面板位置由 panelH 与在场度推算。
            if (center) return@pointerInput
            awaitPointerEventScope {
                while (true) {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (panelH <= 0f) continue
                    val pNow = shared?.value ?: ownPanel.value
                    val top = size.height - panelH + (1f - pNow) * panelH
                    val zone = 40.dp.toPx() // 顶部把手/留白区，不抢下面标题按钮与列表的滚动
                    if (down.position.y < top - 2f || down.position.y > top + zone) continue
                    val id = down.id
                    var lastY = down.position.y
                    var total = 0f
                    val vt = VelocityTracker()
                    vt.addPosition(down.uptimeMillis, down.position)
                    var released = false
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = e.changes.firstOrNull { it.id == id } ?: break
                        if (!ch.pressed) {
                            val vy = vt.calculateVelocity().y
                            val dismiss = total > panelH * 0.24f || (vy > 900f && total > 24.dp.toPx())
                            if (dismiss) {
                                // 叠加上层退场弹簧：从松手位置继续滑出屏幕
                                onClick()
                            } else {
                                scope.launch {
                                    dragAnim.snapTo(dragPx)
                                    dragAnim.animateTo(0f, Motion.Sheet) { dragPx = value }
                                }
                            }
                            released = true
                            break
                        }
                        val dy = ch.position.y - lastY
                        lastY = ch.position.y
                        vt.addPosition(ch.uptimeMillis, ch.position)
                        total += dy
                        // 向下跟手；向上橡皮筋 0.22×
                        val applied = if (total > 0f) total else total * 0.22f
                        dragPx = applied
                        ch.consume()
                    }
                    if (released) {
                        // 等本次手势全部抬起，再等待下一次按下，避免把同一手势当成两次
                        while (true) {
                            val e = awaitPointerEvent(PointerEventPass.Initial)
                            if (e.changes.none { it.pressed }) break
                        }
                    }
                }
            }
        },
        contentAlignment = if (center) Alignment.Center else Alignment.BottomCenter,
    ) {
        Box(
            Modifier.onSizeChanged { panelH = it.height.toFloat() }.graphicsLayer {
                val p = shared?.value ?: ownPanel.value
                if (center) {
                    val s = 0.90f + 0.10f * p
                    scaleX = s
                    scaleY = s
                    translationY = (1f - p) * 14.dp.toPx()
                    alpha = p.coerceIn(0f, 1f)
                } else {
                    translationY = (1f - p) * size.height + dragPx
                    alpha = 1f
                }
            },
        ) {
            content()
        }
    }
}

@Composable
private fun GuideOverlay(vm: AppViewModel) {
    val f = LocalFonts.current
    val shape = RoundedCornerShape(topStart = 5.dp, topEnd = 16.dp, bottomEnd = 14.dp, bottomStart = 6.dp)
    Mask(center = true, onClick = { vm.closeOverlay() }) {
        Column(
            Modifier.padding(horizontal = 20.dp).fillMaxWidth().rotate(-0.7f)
                .hardShadow(Color(0x61000000), shape, 6.dp, 8.dp)
                .clip(shape).background(C.paper2).border(1.5.dp, C.ink, shape)
                .tap { }
                .padding(start = 17.dp, end = 17.dp, top = 17.dp, bottom = 15.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Txt("拿不准，问三句。", f.serif900, 25.sp, C.ink, letterSpacing = 0.5.sp, lineHeight = 28.75.sp)
                Txt("收起", f.mono400, 9.sp, C.muted, Modifier.dottedUnderline(Color(0xFF9E927C)).tap { vm.closeOverlay() }, lineHeight = 12.6.sp)
            }
            Column(Modifier.fillMaxWidth().padding(top = 11.dp).topDashed(C.line)) {
                GuideRow("01", "只是在过日子？", buildAnnotatedString {
                    append("吃饭、睡觉、通勤、家务 → 生活 ")
                    withStyle(SpanStyle(fontFamily = f.mono800, fontWeight = FontWeight.ExtraBold)) { append("0") }
                    append("\n陪家人朋友、约饭、照护 → 关系 ")
                    withStyle(SpanStyle(fontFamily = f.mono800, fontWeight = FontWeight.ExtraBold)) { append("0") }
                })
                GuideRow("02", "做完什么都没留下？", buildAnnotatedString {
                    append("3A、追剧、刷手机、瞎逛 → 消遣 ")
                    withStyle(SpanStyle(fontFamily = f.mono800, fontWeight = FontWeight.ExtraBold)) { append("−1") }
                })
                GuideRow("03", "留下了东西，再问一句。", buildAnnotatedString {
                    append("图当下开心 → 兴趣 ")
                    withStyle(SpanStyle(fontFamily = f.mono800, fontWeight = FontWeight.ExtraBold)) { append("−0.5") }
                    append("\n别人或规则要的 → 正事 ")
                    withStyle(SpanStyle(fontFamily = f.mono800, fontWeight = FontWeight.ExtraBold)) { append("+1") }
                    append("\n自己以后用得上 → 成长 ")
                    withStyle(SpanStyle(fontFamily = f.mono800, fontWeight = FontWeight.ExtraBold)) { append("+0.5") }
                    append("\n对身体精力好的 → 健康 ")
                    withStyle(SpanStyle(fontFamily = f.mono800, fontWeight = FontWeight.ExtraBold)) { append("+0.5") }
                }, last = true)
            }
            Txt("拿不准，按低一档记；选错，账里能改。", f.sans400, 9.5.sp, C.muted, Modifier.padding(top = 9.dp), lineHeight = 14.25.sp)
            Box(
                Modifier.padding(top = 11.dp).fillMaxWidth().height(44.dp)
                    .clip(RoundedCornerShape(2.dp)).background(C.ink)
                    .drawBehind { drawRect(Color(0xFF3A3226), Offset(0f, size.height - 4.dp.toPx()), Size(size.width, 4.dp.toPx())) }
                    .tap(pressScale = 1.2f) { vm.closeOverlay() },
                contentAlignment = Alignment.Center,
            ) {
                Txt("知道了", f.serif900, 15.sp, C.paper, letterSpacing = 2.sp, lineHeight = 18.sp)
            }
        }
    }
}

@Composable
private fun GuideRow(no: String, question: String, body: AnnotatedString, last: Boolean = false) {
    val f = LocalFonts.current
    Row(
        Modifier.fillMaxWidth().padding(top = 9.dp, bottom = 8.dp)
            .then(
                if (!last) Modifier.drawBehind {
                    drawLine(
                        Color(0x2B1B1712), Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f),
                    )
                } else Modifier,
            ),
    ) {
        Box(Modifier.width(24.dp)) {
            Txt(no, f.mono800, 10.sp, C.redDeep, Modifier.padding(top = 2.dp), lineHeight = 13.sp)
        }
        Column(Modifier.weight(1f)) {
            Txt(question, f.serif900, 15.sp, C.ink, letterSpacing = 0.3.sp, lineHeight = 19.5.sp)
            Text(
                body, Modifier.padding(top = 2.dp),
                style = TextStyle(fontFamily = f.sans400, fontSize = 10.sp, lineHeight = 15.5.sp, color = Color(0xFF5F5745)),
            )
        }
    }
}

@Composable
private fun SheetCard(onClickOutside: () -> Unit, content: @Composable () -> Unit) {
    Mask(center = false, onClick = onClickOutside) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)).background(C.paper2)
                .tap { }
                .padding(start = 18.dp, end = 18.dp, top = 15.dp, bottom = 18.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).width(34.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x2E1B1718)))
            content()
        }
    }
}

/** 补一笔/改一笔的档位列表：7 个内置 + 全部自定义；超出 6 行可滚动（390×720 也不溢出）。 */
@Composable
private fun TierSheetRows(vm: AppViewModel, currentKey: String, onPick: (Category) -> Unit) {
    val rows = vm.catalog.all
    Column(
        Modifier.fillMaxWidth().padding(top = 11.dp).topDashed(C.line)
            .heightIn(max = 264.dp).verticalScroll(rememberScrollState()),
    ) {
        for (t in rows) {
            TierSheetRow(t, on = t.key == currentKey, onPick = { onPick(t) })
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TierSheetRow(
    t: Category,
    on: Boolean,
    onPick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    val f = LocalFonts.current
    val color = Color(t.color)
    val haptic = LocalHapticFeedback.current
    // W13：选中/悬停/按压三条弹簧各司其职，但都只用 graphicsLayer/draw 读取。
    // 悬停（桌面指针）：整行轻托 0.6%、右移 1.5dp、底色淡入、左侧色条长出；选中：1.4% + 2dp + 圆点弹入。
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val pressed by src.collectIsPressedAsState()
    val hl = springAsState(if (on) 1f else 0f, Motion.Select, "tier-row-hl")
    val hover = springAsState(if (hovered) 1f else 0f, if (hovered) Motion.HoverIn else Motion.HoverOut, "tier-row-hover")
    val press = springAsState(if (pressed) 1f else 0f, if (pressed) Motion.PressDown else Motion.PressUp, "tier-row-press")
    Row(
        Modifier.fillMaxWidth().height(44.dp) // W-07: 原 40dp 不足 44dp 触控区
            .graphicsLayer {
                val h = hl.value
                val hv = hover.value
                val p = press.value
                val s = (1f + 0.014f * h + 0.006f * hv) * (1f - 0.024f * p)
                scaleX = s
                scaleY = s
                translationX = (2.dp * h + 1.5.dp * hv).toPx()
            }
            .drawBehind {
                val h = hl.value
                val hv = hover.value
                if (hv > 0.001f) drawRect(Color(0x0C1B1712).copy(alpha = 0.047f * hv), Offset(0f, 0f), size)
                if (h > 0.001f) drawRect(Color(0x0E1B1712).copy(alpha = 0.06f * h), Offset(0f, 0f), size)
                val bar = (h + 0.38f * hv * (1f - h)).coerceIn(0f, 1f)
                if (bar > 0.001f) {
                    drawRect(color.copy(alpha = bar), Offset(0f, 0f), Size(3.dp.toPx(), size.height))
                }
                drawLine(Color(0x1F1B1712), Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx())
            }
            .hoverable(src)
            .clickable(interactionSource = src, indication = null) {
                if (!on) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onPick()
            }
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // W-05: 34dp 固定宽在字体缩放 1.3× 时会把 "+0.5" 折成两行；改为最小 34dp、可随字号变宽且不折行
        Txt(t.rateLabel, f.mono800, 11.5.sp, color, Modifier.widthIn(min = 34.dp).wrapContentWidth(Alignment.End), align = TextAlign.End, letterSpacing = (-0.2).sp, maxLines = 1)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(6.dp).clip(RoundedCornerShape(1.dp)).background(color))
        Spacer(Modifier.width(8.dp))
        Txt(t.cn, f.serif900, 15.5.sp, C.ink, letterSpacing = 1.sp, lineHeight = 18.sp, maxLines = 1)
        Spacer(Modifier.width(8.dp))
        Txt(t.eg, f.sans400, 8.5.sp, C.muted, Modifier.weight(1f).padding(start = 2.dp), lineHeight = 12.sp, maxLines = 1)
        if (trailing != null) {
            Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) { trailing() }
        } else {
            Txt(
                "●", f.mono400, 8.sp, C.ink,
                Modifier.width(12.dp).graphicsLayer {
                    val h = hl.value
                    alpha = h.coerceIn(0f, 1f)
                    val s = 0.5f + 0.5f * h
                    scaleX = s
                    scaleY = s
                },
                align = TextAlign.Center,
            )
        }
    }
}

/** W13：数值变化时连续地「冲高—回弹」——先以 smooth 短弹簧冲到 1.10×，再以 bounce 0.28 的弹簧落回 1（不是 snap 瞬跳）。 */
@Composable
private fun ValuePulse(value: Any, content: @Composable () -> Unit) {
    val motion = LocalMotionEnabled.current
    val pulse = rememberSpring(0f)
    var last by remember { mutableStateOf(value) }
    LaunchedEffect(value) {
        if (motion && value != last) {
            pulse.animateTo(1f, Motion.ValueIn)
            pulse.animateTo(0f, Motion.ValueOut)
        } else if (!motion) {
            pulse.snapTo(0f)
        }
        last = value
    }
    Box(Modifier.graphicsLayer {
        val s = 1f + 0.11f * pulse.value
        scaleX = s
        scaleY = s
    }) { content() }
}

@Composable
private fun BackfillOverlay(vm: AppViewModel, o: OverlayState.Backfill) {
    val f = LocalFonts.current
    val cat = vm.catalog.byKey(o.catKey) ?: vm.catalog.byKey("main")!!
    val sc = scoreOf(o.minutes, cat.rate)
    SheetCard({ vm.closeOverlay() }) {
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(top = 9.dp)) {
                Txt("补一笔", f.serif900, 26.sp, C.ink, letterSpacing = 1.sp, lineHeight = 30.sp)
                Txt("忘了记的，现在补上。", f.sans400, 10.sp, C.muted, Modifier.padding(top = 5.dp), letterSpacing = 0.2.sp, lineHeight = 15.sp)
            }
            Box(Modifier.align(Alignment.TopEnd).size(44.dp).semantics { contentDescription = "关闭" }.tap { vm.closeOverlay() }, contentAlignment = Alignment.Center) {
                Txt("×", f.sans400, 20.sp, C.muted, lineHeight = 22.sp)
            }
        }
        TierSheetRows(vm, o.catKey) { vm.backfillSelectCat(it) }
        Column(Modifier.fillMaxWidth().padding(top = 11.dp).topDashed(C.line).padding(top = 9.dp)) {
            Txt("多久", f.sans700, 9.sp, C.muted, letterSpacing = 1.6.sp, lineHeight = 12.6.sp)
            Row(Modifier.fillMaxWidth().padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.Bottom) {
                    ValuePulse(o.minutes) {
                        Txt("${o.minutes}", f.mono800, 38.sp, C.ink, letterSpacing = (-2).sp, lineHeight = 38.sp)
                    }
                    Spacer(Modifier.width(5.dp))
                    Txt("分钟", f.sans400, 10.sp, C.muted, Modifier.padding(bottom = 2.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    MinBtn("−") { vm.backfillStep(-15) }
                    MinBtn("＋") { vm.backfillStep(15) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (v in listOf(15, 30, 45, 60, 90, 120)) {
                    val on = v == o.minutes
                    // W11：预设切换时底色/描边/字色 140ms 渐变，不再硬切
                    val bg by animateColorAsState(if (on) C.ink else Color.Transparent, tween(140, easing = FastOutSlowInEasing), label = "preset-bg")
                    val bd by animateColorAsState(if (on) C.ink else C.line, tween(140), label = "preset-bd")
                    val fg by animateColorAsState(if (on) C.paper else Color(0xFF5F5745), tween(140), label = "preset-fg")
                    Box(
                        Modifier.weight(1f).height(27.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(bg)
                            .border(1.dp, bd, RoundedCornerShape(2.dp))
                            .tap(pressScale = 1.2f) { vm.backfillPreset(v) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Txt("$v′", if (on) f.mono600 else f.mono400, 9.sp, fg)
                    }
                }
            }
        }
        Row(
            Modifier.padding(top = 13.dp).fillMaxWidth().height(50.dp)
                .clip(RoundedCornerShape(2.dp)).background(C.ink)
                .drawBehind { drawRect(Color(0xFF3A3226), Offset(0f, size.height - 4.dp.toPx()), Size(size.width, 4.dp.toPx())) }
                .tap(pressScale = 1.2f) { vm.backfillSave() }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Txt("记上这笔", f.serif900, 16.sp, C.paper, letterSpacing = 1.5.sp, lineHeight = 19.sp)
            Txt("${signed(sc)} 分", f.mono600, 12.sp, C.paper.copy(alpha = 0.9f), letterSpacing = 0.2.sp)
        }
    }
}

@Composable
private fun MinBtn(label: String, onClick: () -> Unit) {
    val f = LocalFonts.current
    // W-07: 可见圆圈仍是 32dp，外扩到 44dp 的透明触控区；W13：指针悬停放大 10% 并有按压回弹
    Box(Modifier.size(44.dp).tap(pressScale = 1.6f, hoverGain = 0.10f, onClick = onClick), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(32.dp).clip(CircleShape).border(1.5.dp, C.ink, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Txt(label, f.mono800, 15.sp, C.ink, lineHeight = 15.sp)
        }
    }
}

@Composable
private fun EditOverlay(vm: AppViewModel, o: OverlayState.Edit) {
    val f = LocalFonts.current
    val entry = vm.data.entries.firstOrNull { it.id == o.entryId }
    if (entry == null) { vm.closeOverlay(); return }
    val cat = vm.catalog.byKey(o.catKey) ?: vm.catalog.byKey("main")!!
    val sc = scoreOf(entry.minutes, cat.rate)
    SheetCard({ vm.closeOverlay() }) {
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(top = 9.dp)) {
                Txt("改这一笔", f.serif900, 26.sp, C.ink, letterSpacing = 1.sp, lineHeight = 30.sp)
                Txt("${cat.cn} · ${cat.defaultSub} · ${entry.minutes}′", f.sans400, 10.sp, C.muted, Modifier.padding(top = 5.dp), lineHeight = 15.sp)
            }
            Box(Modifier.align(Alignment.TopEnd).size(44.dp).semantics { contentDescription = "关闭" }.tap { vm.closeOverlay() }, contentAlignment = Alignment.Center) {
                Txt("×", f.sans400, 20.sp, C.muted, lineHeight = 22.sp)
            }
        }
        TierSheetRows(vm, o.catKey) { vm.editSelectCat(it) }
        Row(Modifier.padding(top = 13.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Txt(
                "删掉这笔", f.sans400, 10.5.sp, C.redDeep,
                Modifier.dottedUnderline(C.redDeep).tap { vm.editDelete() }.padding(horizontal = 3.dp, vertical = 8.dp),
                letterSpacing = 0.4.sp, lineHeight = 13.65.sp,
            )
            Row(
                Modifier.weight(1f).height(50.dp)
                    .clip(RoundedCornerShape(2.dp)).background(C.ink)
                    .drawBehind { drawRect(Color(0xFF3A3226), Offset(0f, size.height - 4.dp.toPx()), Size(size.width, 4.dp.toPx())) }
                    .tap(pressScale = 1.2f) { vm.editOk() }
                    .padding(horizontal = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Txt("好了", f.serif900, 16.sp, C.paper, letterSpacing = 1.5.sp, lineHeight = 19.sp)
                Txt("${signed(sc)} 分", f.mono600, 12.sp, C.paper)
            }
        }
    }
}

// ---------- W10：自定义（一级入口：列表 / 新建 / 内置权重） ----------
// W11：三页共用一张 SheetCard（同一层遮罩），页间只做轻微横向淡入淡出 + 高度顺滑变化

@Composable
private fun CustomOverlay(vm: AppViewModel) {
    val mode = vm.customMode // 0 列表 / 1 新建 / 2 内置权重
    var name by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf(0.5) }
    var color by remember { mutableStateOf(CUSTOM_COLORS[1]) }
    var error by remember { mutableStateOf<String?>(null) }
    val motion = LocalMotionEnabled.current
    val onSubmit: () -> Unit = {
        if (vm.addCustomAndStart(name, rate, color)) error = null else error = "先给它起个名字（1–4 个字）"
    }
    SheetCard({ vm.closeOverlay() }) {
        if (!motion) {
            // SheetCard 的 Column 直接铺开三页内容（不加额外容器，保持 W10 布局逐像素一致）
            CustomModeBody(
                mode, vm, name, { name = it.take(4); error = null }, rate, { rate = it }, color, { color = it }, error, onSubmit,
            )
        } else {
            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    // W13：整页横推改 Apple 弹簧（duration 0.40 / bounce 0.04）；两页同规格首尾相接、高度弹簧过渡
                    val dir = if (targetState > initialState) 1 else -1
                    ContentTransform(
                        targetContentEnter = slideInHorizontally(Motion.PageSlide) { it * dir },
                        initialContentExit = slideOutHorizontally(Motion.PageSlide) { -it * dir },
                        sizeTransform = SizeTransform(clip = false) { _, _ -> Motion.PageSize },
                    )
                },
                label = "custom-mode",
            ) { m ->
                // AnimatedContent 自身是叠放容器，三页多子项必须包一层 Column 才会纵向排版
                Column(Modifier.fillMaxWidth()) {
                    CustomModeBody(
                        m, vm, name, { name = it.take(4); error = null }, rate, { rate = it }, color, { color = it }, error, onSubmit,
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomModeBody(
    mode: Int,
    vm: AppViewModel,
    name: String,
    onName: (String) -> Unit,
    rate: Double,
    onRate: (Double) -> Unit,
    color: Long,
    onColor: (Long) -> Unit,
    error: String?,
    onSubmit: () -> Unit,
) {
    when (mode) {
        0 -> CustomListBody(vm, onCreate = { vm.gotoCustomMode(1) }, onWeights = { vm.gotoCustomMode(2) })
        1 -> CustomCreateBody(
            vm, name, onName, rate, onRate, color, onColor, error,
            onBack = { vm.gotoCustomMode(0) },
            onSubmit = onSubmit,
        )
        else -> WeightBody(vm, onBack = { vm.gotoCustomMode(0) })
    }
}

@Composable
private fun SheetHeader(title: String, sub: String, action: String, onAction: () -> Unit) {
    val f = LocalFonts.current
    Row(Modifier.fillMaxWidth().padding(top = 9.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Txt(title, f.serif900, 25.sp, C.ink, letterSpacing = 1.sp, lineHeight = 29.sp)
            if (sub.isNotEmpty()) Txt(sub, f.sans400, 10.sp, C.muted, Modifier.padding(top = 5.dp), lineHeight = 15.sp)
        }
        Txt(
            action, f.sans500, 10.sp, C.ink,
            Modifier.padding(start = 10.dp, top = 6.dp, bottom = 10.dp).dottedUnderline(C.ink).tap(pressScale = 1.2f, onClick = onAction),
            lineHeight = 14.sp,
        )
    }
}

@Composable
private fun CustomListBody(vm: AppViewModel, onCreate: () -> Unit, onWeights: () -> Unit) {
    val f = LocalFonts.current
    val customs = vm.catalog.custom
    var manage by remember { mutableStateOf(false) }
    SheetHeader(
        "自定义", "写一个自己的分类，权重也由你定。", if (customs.isEmpty()) "关闭" else if (manage) "完成" else "管理",
    ) {
        if (customs.isEmpty()) vm.closeOverlay() else manage = !manage
    }
    if (customs.isEmpty()) {
        Txt(
            "还没有自定义分类。\n点下面新建一个（名字 + 权重 + 颜色），它会成为 PICK 票板上的「自定义」一级分类，之后随时能按它开始计时。",
            f.sans400, 10.5.sp, Color(0xFF5F5745), Modifier.padding(top = 14.dp), lineHeight = 17.sp,
        )
    } else {
        Column(
            Modifier.fillMaxWidth().padding(top = 11.dp).topDashed(C.line)
                .heightIn(max = 264.dp).verticalScroll(rememberScrollState()),
        ) {
            for (c in customs) {
                TierSheetRow(
                    c, on = false,
                    onPick = { if (!manage) vm.startCategory(c) },
                    trailing = {
                        if (manage) {
                            Txt(
                                "删", f.sans700, 11.sp, C.redDeep,
                                Modifier.dottedUnderline(C.redDeep).tap(pressScale = 1.2f) { vm.deleteCustomCategory(c.key) }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                lineHeight = 14.sp,
                            )
                        } else null
                    },
                )
            }
        }
        Txt(
            if (manage) "点「删」移除分类；历史账目和小票不受影响。" else "点一行，按它开始计时。",
            f.sans400, 9.sp, C.muted, Modifier.padding(top = 4.dp), lineHeight = 13.sp,
        )
    }
    Row(
        Modifier.padding(top = 12.dp).fillMaxWidth().height(50.dp)
            .clip(RoundedCornerShape(2.dp)).background(C.ink)
            .drawBehind { drawRect(Color(0xFF3A3226), Offset(0f, size.height - 4.dp.toPx()), Size(size.width, 4.dp.toPx())) }
            .tap(pressScale = 1.2f) { onCreate() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Txt("＋ 新建自定义分类", f.serif900, 15.sp, C.paper, letterSpacing = 1.5.sp, lineHeight = 18.sp)
    }
    Txt(
        "调整 7 个内置分类的权重 ›", f.sans400, 9.5.sp, C.muted,
        Modifier.fillMaxWidth().padding(top = 10.dp).dottedUnderline(Color(0xFF9E927C)).tap(pressScale = 1.2f) { onWeights() },
        lineHeight = 13.sp,
        align = TextAlign.Center,
    )
}

@Composable
private fun FieldLabel(text: String) {
    val f = LocalFonts.current
    Txt(text, f.sans700, 9.sp, C.muted, Modifier.padding(top = 12.dp, bottom = 4.dp), letterSpacing = 1.6.sp, lineHeight = 12.6.sp)
}

@Composable
private fun CustomCreateBody(
    vm: AppViewModel,
    name: String,
    onName: (String) -> Unit,
    rate: Double,
    onRate: (Double) -> Unit,
    color: Long,
    onColor: (Long) -> Unit,
    error: String?,
    onBack: () -> Unit,
    onSubmit: () -> Unit,
) {
    val f = LocalFonts.current
    SheetHeader("新建自定义", "它会成为票板最下面「自定义」里的一项。", "返回", onBack)
    FieldLabel("名字 · 最多 4 个字")
    Box(
        Modifier.fillMaxWidth().height(44.dp)
            .clip(RoundedCornerShape(3.dp)).background(C.paper).border(1.2.dp, C.ink, RoundedCornerShape(3.dp))
            .padding(horizontal = 11.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = name,
            onValueChange = { onName(it) },
            singleLine = true,
            cursorBrush = SolidColor(C.ink),
            textStyle = TextStyle(fontFamily = f.serif900, fontSize = 17.sp, color = C.ink, letterSpacing = 1.sp),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                if (name.isEmpty()) Txt("如：副业", f.sans400, 12.sp, Color(0xFF9E927C))
                inner()
            },
        )
    }
    FieldLabel("权重 · 每分钟得分（−2 … +2，步进 0.25）")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        MinBtn("−") { onRate((rate - 0.25).coerceIn(-2.0, 2.0)) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            // W11：数值变化时轻弹一下（约 4%），手指落在 ± 上就有回应
            ValuePulse(rate) {
                Txt(rateLabelOf(rate), f.mono800, 30.sp, if (rate > 0) C.green else if (rate < 0) C.redDeep else C.ink, lineHeight = 32.sp)
            }
            Txt(ratePerHourText(rate), f.mono400, 9.sp, C.muted, Modifier.padding(top = 2.dp), lineHeight = 12.sp)
        }
        MinBtn("＋") { onRate((rate + 0.25).coerceIn(-2.0, 2.0)) }
    }
    FieldLabel("颜色")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        for (c in CUSTOM_COLORS) {
            val sel = c == color
            // W13：选色像 iOS 颜色样本——悬停放大 12%、按下缩 8%，选中圈/色点共用一条 bounce 0.18 的弹簧
            val src = remember { MutableInteractionSource() }
            val hovered by src.collectIsHoveredAsState()
            val pressed by src.collectIsPressedAsState()
            val ring = springAsState(if (sel) 1f else 0f, Motion.Select, "swatch-ring")
            val hover = springAsState(if (hovered) 1f else 0f, if (hovered) Motion.HoverIn else Motion.HoverOut, "swatch-hover")
            val press = springAsState(if (pressed) 1f else 0f, if (pressed) Motion.PressDown else Motion.PressUp, "swatch-press")
            Box(
                Modifier.size(40.dp)
                    .hoverable(src)
                    .clickable(interactionSource = src, indication = null) { onColor(c) }
                    .pointerHoverIcon(PointerIcon.Hand)
                    .graphicsLayer {
                        val s = (1f + 0.12f * hover.value) * (1f - 0.08f * press.value)
                        scaleX = s
                        scaleY = s
                    },
                contentAlignment = Alignment.Center,
            ) {
                // 悬停光圈：淡淡一圈，提示「可以点」
                Box(
                    Modifier.size(34.dp).graphicsLayer {
                        val hv = hover.value
                        val r = ring.value.coerceIn(0f, 1f)
                        alpha = 0.34f * hv * (1f - r)
                        val s = 0.90f + 0.10f * hv
                        scaleX = s
                        scaleY = s
                    }.clip(CircleShape).border(1.dp, C.ink, CircleShape),
                )
                // 选中圈：0.6→1 弹出（只读 graphicsLayer，不重组）
                Box(
                    Modifier.size(38.dp).graphicsLayer {
                        val r = ring.value
                        alpha = r.coerceIn(0f, 1f)
                        val s = 0.6f + 0.4f * r
                        scaleX = s
                        scaleY = s
                    }.clip(CircleShape).border(2.dp, C.ink, CircleShape),
                )
                // 色点：选中鼓起 15%，悬停鼓起 6%
                Box(
                    Modifier.size(24.dp).graphicsLayer {
                        val r = ring.value
                        val s = 1f + 0.15f * r + 0.06f * hover.value
                        scaleX = s
                        scaleY = s
                    }.clip(CircleShape).background(Color(c)),
                )
            }
        }
    }
    if (error != null) {
        Txt(error, f.sans400, 10.sp, C.redDeep, Modifier.padding(top = 8.dp), lineHeight = 14.sp)
    }
    Row(Modifier.padding(top = 14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Txt(
            "取消", f.sans500, 11.sp, C.muted,
            Modifier.dottedUnderline(Color(0xFF9E927C)).tap(pressScale = 1.2f) { onBack() }.padding(horizontal = 4.dp, vertical = 10.dp),
        )
        Row(
            Modifier.weight(1f).height(50.dp)
                .clip(RoundedCornerShape(2.dp)).background(C.ink)
                .drawBehind { drawRect(Color(0xFF3A3226), Offset(0f, size.height - 4.dp.toPx()), Size(size.width, 4.dp.toPx())) }
                .tap(pressScale = 1.2f) { onSubmit() }
                .padding(horizontal = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Txt("开始记", f.serif900, 16.sp, C.paper, letterSpacing = 1.5.sp, lineHeight = 19.sp)
            Txt("${rateLabelOf(rate)} 分 / 分", f.mono600, 11.sp, C.paper.copy(alpha = 0.9f))
        }
    }
}

@Composable
private fun WeightBtn(label: String, onClick: () -> Unit) {
    val f = LocalFonts.current
    Box(Modifier.size(44.dp).tap(pressScale = 1.5f, hoverGain = 0.11f, onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.size(30.dp).clip(CircleShape).border(1.3.dp, C.ink, CircleShape), contentAlignment = Alignment.Center) {
            Txt(label, f.mono800, 13.sp, C.ink, lineHeight = 13.sp)
        }
    }
}

@Composable
private fun WeightBody(vm: AppViewModel, onBack: () -> Unit) {
    val f = LocalFonts.current
    SheetHeader("内置权重", "权重 = 每分钟得分，−2 … +2 步进 0.25。改完立即生效，历史账按当时得分不变。", "返回", onBack)
    Column(Modifier.fillMaxWidth().padding(top = 9.dp).topDashed(C.line).heightIn(max = 396.dp).verticalScroll(rememberScrollState())) {
        for (t in RATE_ORDER) {
            val cat = vm.catalog.byKey(t.key) ?: t.toCategory()
            Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(RoundedCornerShape(1.dp)).background(Color(cat.color)))
                Spacer(Modifier.width(7.dp))
                Txt(cat.cn, f.serif900, 15.5.sp, C.ink, letterSpacing = 1.sp, lineHeight = 18.sp)
                Spacer(Modifier.width(8.dp))
                Txt(cat.eg, f.sans400, 8.2.sp, C.muted, Modifier.weight(1f), lineHeight = 11.sp, maxLines = 1)
                // W11：改哪一档，哪一档的权重数字轻弹一下
                ValuePulse(cat.rate) {
                    Txt(cat.rateLabel, f.mono800, 11.5.sp, Color(cat.color), Modifier.widthIn(min = 36.dp).wrapContentWidth(Alignment.End), align = TextAlign.End, maxLines = 1)
                }
                Spacer(Modifier.width(2.dp))
                WeightBtn("−") { vm.setWeight(t.key, cat.rate - 0.25) }
                WeightBtn("＋") { vm.setWeight(t.key, cat.rate + 0.25) }
            }
        }
    }
    Box(
        Modifier.padding(top = 10.dp).fillMaxWidth().height(50.dp)
            .clip(RoundedCornerShape(2.dp)).background(C.ink)
            .drawBehind { drawRect(Color(0xFF3A3226), Offset(0f, size.height - 4.dp.toPx()), Size(size.width, 4.dp.toPx())) }
            .tap(pressScale = 1.2f) { vm.closeOverlay() },
        contentAlignment = Alignment.Center,
    ) {
        Txt("好了", f.serif900, 16.sp, C.paper, letterSpacing = 2.sp, lineHeight = 19.sp)
    }
}

/** 时账 Pro：一次买断（直发/桌面用离线许可码；应用商店渠道可在此接入 Billing）。 */
@Composable
fun ProSheet(vm: AppViewModel) {
    val f = LocalFonts.current
    var code by remember { mutableStateOf("") }
    Mask(center = false, onClick = { vm.closePro() }) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)).background(C.paper2)
                .tap { }.padding(start = 18.dp, end = 18.dp, top = 15.dp, bottom = 22.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).width(34.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x2E1B1718)))
            Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Txt("时账 Pro", f.serif900, 24.sp, C.ink, letterSpacing = 1.sp, lineHeight = 28.sp)
                Txt("关闭", f.mono400, 9.sp, C.muted, Modifier.dottedUnderline(Color(0xFF9E927C)).tap { vm.closePro() })
            }
            Txt(
                "核心记账、计时、小票、月账本永久免费。\nPro 是一次买断的支持：小票高清导出、月票长图导出。",
                f.sans400, 11.sp, Color(0xFF4C4638), Modifier.padding(top = 8.dp), lineHeight = 18.sp,
            )
            if (!vm.integrityOk) {
                Txt(
                    "安装包完整性校验未通过：Pro 激活与导出增强已暂停，核心记账、计时、小票、月账本不受影响。",
                    f.sans400, 10.sp, C.redDeep, Modifier.padding(top = 10.dp), lineHeight = 15.sp,
                )
            }
            if (vm.isPro) {
                Txt("已激活 · 时账 Pro", f.mono600, 11.sp, C.green, Modifier.padding(top = 12.dp))
            } else {
                Txt("许可码", f.sans700, 9.sp, C.muted, Modifier.padding(top = 14.dp), letterSpacing = 1.6.sp)
                Box(
                    Modifier.padding(top = 5.dp).fillMaxWidth().height(44.dp)
                        .clip(RoundedCornerShape(3.dp)).background(C.paper).border(1.2.dp, C.ink, RoundedCornerShape(3.dp))
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BasicTextField(
                        value = code,
                        onValueChange = { code = it.trim() },
                        singleLine = true,
                        cursorBrush = SolidColor(C.ink),
                        textStyle = TextStyle(fontFamily = f.mono400, fontSize = 10.sp, color = C.ink),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            if (code.isEmpty()) Txt("粘贴购买后收到的许可码 SZ1-…", f.mono400, 10.sp, Color(0xFF9E927C))
                            inner()
                        },
                    )
                }
                vm.licenseMsg?.let { msg ->
                    Txt(msg, f.sans400, 10.sp, if (msg.startsWith("已")) C.green else C.redDeep, Modifier.padding(top = 6.dp))
                }
                Row(Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(2.dp)).background(C.ink).tap(pressScale = 1.2f) { vm.activateLicense(code) },
                        contentAlignment = Alignment.Center,
                    ) { Txt("激活", f.serif900, 15.sp, C.paper, letterSpacing = 2.sp) }
                    Box(
                        Modifier.height(46.dp).clip(RoundedCornerShape(2.dp)).border(1.2.dp, C.ink, RoundedCornerShape(2.dp)).tap(pressScale = 1.2f) { vm.restorePro() }.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) { Txt("恢复购买", f.sans500, 11.sp, C.ink) }
                }
            }
            Txt("直发/桌面渠道：购买后收到许可码，离线即可激活；应用商店渠道的订阅/买断由商店结算。", f.sans400, 9.sp, C.muted, Modifier.padding(top = 10.dp), lineHeight = 14.sp)
        }
    }
}