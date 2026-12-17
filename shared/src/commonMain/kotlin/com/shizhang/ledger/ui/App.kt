package com.shizhang.ledger.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shizhang.ledger.domain.encodePngBytes
import com.shizhang.ledger.domain.pad2
import com.shizhang.ledger.domain.upscaleImage
import com.shizhang.ledger.ui.components.PickCurtainOverlay
import com.shizhang.ledger.ui.components.Txt
import com.shizhang.ledger.ui.overlays.OverlayHost
import com.shizhang.ledger.ui.overlays.ProSheet
import com.shizhang.ledger.ui.screens.EggScreen
import com.shizhang.ledger.ui.screens.MonthScreen
import com.shizhang.ledger.ui.screens.Onb1Screen
import com.shizhang.ledger.ui.screens.Onb2Screen
import com.shizhang.ledger.ui.screens.PickScreen
import com.shizhang.ledger.ui.screens.ReceiptScreen
import com.shizhang.ledger.ui.screens.SleepScreen
import com.shizhang.ledger.ui.screens.TodayScreen
import com.shizhang.ledger.ui.theme.C
import com.shizhang.ledger.ui.theme.LocalFonts
import com.shizhang.ledger.ui.theme.LocalMotionEnabled
import com.shizhang.ledger.ui.theme.Motion
import com.shizhang.ledger.ui.theme.awaitFrames
import com.shizhang.ledger.ui.theme.rememberAppFonts
import com.shizhang.ledger.ui.theme.rememberSpring
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun App(vm: AppViewModel) {
    val fonts = rememberAppFonts()
    // W11：截图/离屏渲染走静帧模式（无入场动效），真实使用走完整动效
    CompositionLocalProvider(LocalFonts provides fonts, LocalMotionEnabled provides !vm.instantRender) {
        Box(
            Modifier.fillMaxSize().background(if (vm.desktop) Color(0xFF15120E) else C.paper),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.then(
                    if (vm.desktop) Modifier.width(390.dp).fillMaxHeight()
                    else Modifier.fillMaxSize().safeDrawingPadding().imePadding()
                ),
            ) {
                AppContent(vm)
            }
        }
    }
}

@Composable
private fun AppContent(vm: AppViewModel) {
    // W15：计时/跨日 ticker。前后台门控（appActive=false 时完全停摆，息屏/后台零唤醒）；
    // 计时中按整秒 1Hz 唤醒，空闲时按整分钟 1/min 唤醒；时间始终由「开始时刻」推算，不累加。
    val appActive = vm.appActive
    val running = vm.data.running != null
    LaunchedEffect(appActive, running) {
        if (!appActive) return@LaunchedEffect
        while (true) {
            vm.onTick()
            val now = vm.nowMs
            val delayMs = if (running) {
                1_000L - (now % 1_000L)
            } else {
                60_000L - (now % 60_000L)
            }
            delay(delayMs.coerceAtLeast(16L))
        }
    }
    LaunchedEffect(vm.toast) {
        if (vm.toast != null) {
            delay(2400)
            vm.dismissToast()
        }
    }
    val motion = LocalMotionEnabled.current
    // W13：屏间过渡为 iOS 导航式横推；过渡期屏蔽点按防「连点两屏」。
    // W14：PICK→TODAY 单独走「票根唰成整屏 → 幕布上提露出今日页」导演，普通屏幕用 uiScreen 与 vm.screen 同步。
    var screenAnim by remember { mutableStateOf(false) }
    var lastVmScreen by remember { mutableStateOf(vm.screen) }
    LaunchedEffect(vm.screen) {
        if (lastVmScreen != vm.screen) {
            lastVmScreen = vm.screen
            val viaCurtain = motion && vm.screen == Screen.TODAY && vm.pickCurtain != null
            if (motion && !viaCurtain) {
                screenAnim = true
                awaitFrames(Motion.SCREEN_MS.toLong())
                screenAnim = false
            }
        }
    }
    var uiScreen by remember { mutableStateOf(vm.screen) }
    var curtain by remember { mutableStateOf<PickCurtain?>(null) }
    var curtainSkipNav by remember { mutableStateOf(false) }
    var contentOrigin by remember { mutableStateOf(Offset.Zero) }
    val curtainCover = remember { Animatable(0f) }
    val curtainReveal = remember { Animatable(0f) }

    // 普通屏幕同步：幕布路径由下面的导演接管，这里不抢
    LaunchedEffect(vm.screen) {
        val s = vm.screen
        if (s != uiScreen) {
            val curtainPath = motion && s == Screen.TODAY && uiScreen == Screen.PICK && vm.pickCurtain != null
            if (!curtainPath) {
                uiScreen = s
                if (vm.pickCurtain != null) vm.consumePickCurtain()
            }
        }
    }

    // W14 幕布导演：cover 把票根扩成整屏 → 在幕布盖满时切到 TODAY → reveal 上提幕布露出今日页。
    LaunchedEffect(vm.pickCurtain, motion) {
        val c = vm.pickCurtain ?: return@LaunchedEffect
        if (!motion) {
            uiScreen = vm.screen
            vm.consumePickCurtain()
            return@LaunchedEffect
        }
        curtain = c
        curtainCover.snapTo(0f)
        curtainReveal.snapTo(0f)
        curtainCover.animateTo(1f, Motion.CurtainCover)
        if (vm.screen == Screen.TODAY) {
            curtainSkipNav = true
            uiScreen = Screen.TODAY
            withFrameNanos { }
            curtainReveal.animateTo(1f, Motion.CurtainReveal)
            curtainSkipNav = false
        }
        curtain = null
        vm.consumePickCurtain()
    }

    // W13：任何面板打开时，底层页面像 iOS sheet 一样缩成一张圆角卡片（0.94 倍、圆角 18dp），露出深色底
    val sheetOpen = vm.overlay != null || vm.proSheetOpen
    val depth = rememberSpring(if (!motion && sheetOpen) 1f else 0f)
    LaunchedEffect(sheetOpen, motion) {
        if (motion) depth.animateTo(if (sheetOpen) 1f else 0f, Motion.SheetDepth)
        else depth.snapTo(if (sheetOpen) 1f else 0f)
    }
    Box(
        Modifier.fillMaxSize().background(Color(0xFF15120E))
            .onGloballyPositioned { contentOrigin = it.positionInRoot() },
    ) {
        // 屏幕层（会被面板压成背后卡片；幕布上提时今日页 0.955→1 轻微放大迎上来）
        val revealingToday = curtain != null && uiScreen == Screen.TODAY
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val d = depth.value
                val rv = if (revealingToday) curtainReveal.value.coerceIn(0f, 1.15f) else 0f
                val s = (1f - 0.06f * d) * (0.982f + 0.018f * rv)
                scaleX = s
                scaleY = s
                translationY = 3.dp.toPx() * d
                if (d > 0.002f) {
                    shape = RoundedCornerShape((18f * d).dp)
                    clip = true
                } else {
                    clip = false
                }
            },
        ) {
            if (motion) {
                AnimatedContent(
                    targetState = uiScreen,
                    transitionSpec = {
                        if (curtainSkipNav && initialState == Screen.PICK && targetState == Screen.TODAY) {
                            ContentTransform(EnterTransition.None, ExitTransition.None)
                        } else {
                            val forward = targetState.ordinal >= initialState.ordinal
                            val dir = if (forward) 1 else -1
                            // 前进：新屏从右整页滑入，旧屏向左退 1/3 并压暗到 72%；返回反向。全程不透明、无叠影。
                            ContentTransform(
                                targetContentEnter = slideInHorizontally(Motion.NavSlide) { dir * it },
                                initialContentExit = slideOutHorizontally(Motion.NavSlide) { -dir * (it / 3) } +
                                    fadeOut(Motion.ScreenDim, targetAlpha = 0.72f),
                            )
                        }
                    },
                    contentKey = { it },
                    label = "screen",
                ) { s -> ScreenBody(vm, s) }
            } else {
                ScreenBody(vm, uiScreen)
            }
        }
        if (screenAnim) {
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent().changes.forEach { it.consume() }
                        }
                    }
                },
            )
        }
        // W14：整屏幕布（盖满 → 上提），自带点击屏蔽
        curtain?.let { cc ->
            PickCurtainOverlay(
                curtain = cc,
                cover = { curtainCover.value },
                reveal = { curtainReveal.value },
                contentOrigin = contentOrigin,
            )
        }
        OverlayHost(vm)
        // Pro 面板退场：整层下滑淡出（进场由 Mask 自己上滑）
        AnimatedContent(
            targetState = vm.proSheetOpen,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                if (!motion) ContentTransform(EnterTransition.None, ExitTransition.None)
                else EnterTransition.None togetherWith fadeOut(Motion.FadeOut)
            },
            label = "pro-sheet",
        ) { open -> if (open) ProSheet(vm) }
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 92.dp)) {
            if (motion) {
                AnimatedContent(
                    targetState = vm.toast,
                    transitionSpec = {
                        ContentTransform(
                            targetContentEnter = slideInVertically(Motion.ToastInSlide) { it / 2 } + fadeIn(Motion.FadeIn),
                            initialContentExit = slideOutVertically(Motion.ToastOutSlide) { it / 2 } + fadeOut(Motion.FadeOutFast),
                            sizeTransform = SizeTransform(clip = false) { _, _ -> snap() },
                        )
                    },
                    label = "toast",
                ) { msg -> ToastBody(msg) }
            } else {
                ToastBody(vm.toast)
            }
        }
    }
}

@Composable
private fun ScreenBody(vm: AppViewModel, s: Screen) {
    when (s) {
        Screen.ONB1 -> Onb1Screen(vm)
        Screen.ONB2 -> Onb2Screen(vm)
        Screen.PICK -> PickScreen(vm)
        Screen.TODAY -> TodayScreen(vm)
        Screen.RECEIPT -> ReceiptHost(vm)
        Screen.SLEEP -> SleepScreen(vm)
        Screen.MONTH -> MonthScreen(vm)
        Screen.MONTH_EGG -> EggHost(vm)
    }
}

@Composable
private fun ToastBody(msg: String?) {
    if (msg == null) return
    Box(
        Modifier.background(Color(0xFF1B1712), RoundedCornerShape(2.dp)).padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Txt(msg, LocalFonts.current.sans400, 10.sp, C.paper, lineHeight = 14.sp, maxLines = 2)
    }
}

@Composable
private fun ReceiptHost(vm: AppViewModel) {
    val summary = vm.summaryFor(vm.receiptDayKey ?: vm.data.lastClosedDayKey)
    if (summary == null) {
        LaunchedEffect(Unit) { vm.goSleep() }
        return
    }
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    ReceiptScreen(
        vm, summary,
        captureModifier = Modifier.captureLayer(layer),
        onSave = {
            scope.launch {
                try {
                    val bmp = layer.toImageBitmap()
                    val out = if (vm.isPro) upscaleImage(bmp, 2) else bmp
                    val bytes = encodePngBytes(out)
                    val name = "时账_${summary.dayKey.replace("-", "")}_${summary.settledAtHM.replace(":", "")}.png"
                    vm.showToast(vm.savePng(bytes, name))
                } catch (t: Throwable) {
                    vm.showToast("保存失败，请重试")
                }
            }
        },
    )
}

@Composable
private fun EggHost(vm: AppViewModel) {
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val md = vm.monthStats()
    EggScreen(
        vm,
        captureModifier = Modifier.captureLayer(layer),
        onExportLong = {
            scope.launch {
                try {
                    val bmp = layer.toImageBitmap()
                    val bytes = encodePngBytes(bmp)
                    val name = "时账月票_${md.year}${pad2(md.month)}.png"
                    vm.showToast(vm.savePng(bytes, name))
                } catch (t: Throwable) {
                    vm.showToast("保存失败，请重试")
                }
            }
        },
    )
}
/** 把内容录进 GraphicsLayer（用于把真实 Compose 渲染截成位图导出）。 */
private fun Modifier.captureLayer(layer: GraphicsLayer): Modifier = this.drawWithContent {
    layer.record { this@drawWithContent.drawContent() }
    drawLayer(layer)
}
