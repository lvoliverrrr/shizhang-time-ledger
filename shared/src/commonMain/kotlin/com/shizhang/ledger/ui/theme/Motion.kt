package com.shizhang.ledger.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI

/**
 * W13 动效口径：按 Apple 的「流体界面 + 弹簧」方法重写。
 *
 * 依据（详见 docs/动效调研_Apple_流体界面.md）：
 * - WWDC23《Animate with springs》：弹簧只由 duration（感知时长，秒）与 bounce（0…1）定义，换算
 *   mass = 1，stiffness = (2π / duration)²，damping = 1 − 4π·bounce / duration（bounce ≥ 0）。
 *   Compose 的 SpringSpec(dampingRatio, stiffness) 正好对应 dampingRatio = 1 − bounce。
 * - 默认用 bounce = 0 的「smooth」弹簧；只有带手势动量的反馈（松手、选中弹起、数字脉冲）才给一点
 *   bounce（0.15–0.28，Apple 建议不要超过 0.4）。
 * - 弹簧从当前值、当前速度出发，打断/反向时不重置速度（SpringDriver 显式把上一帧速度传给
 *   Animatable.animateTo 的 initialVelocity）。
 * - 位移、缩放、旋转、阴影共用同一条进度驱动（而不是几个不同参数的动画各跑各的），整体才「齐」。
 */
object Motion {
    /**
     * Apple 的 spring(duration, bounce) → Compose SpringSpec。
     * duration 是感知时长（秒），越小越干脆；bounce 是 0…1 的弹跳比例。
     */
    fun <T> apple(duration: Float, bounce: Float = 0f): SpringSpec<T> {
        val k = (2f * PI.toFloat() / duration).let { it * it }
        return spring(dampingRatio = (1f - bounce).coerceIn(0.05f, 1f), stiffness = k)
    }

    // ---------- 交互弹簧（全部来自 Apple 的 duration / bounce 口径） ----------
    /** 按下：短而干净，不回弹（相当于 Apple interactiveSpring / smooth 短时长）。 */
    val PressDown: SpringSpec<Float> = apple(duration = 0.16f, bounce = 0f)
    /** 松手：snappy，bounce 0.18（Apple .snappy 基础 bounce 是 0.15）。 */
    val PressUp: SpringSpec<Float> = apple(duration = 0.30f, bounce = 0.18f)
    /** 悬停进入：快而稳，指针一扫到就立刻跟手（W14 压到 0.16s，不能「没反应」）。 */
    val HoverIn: SpringSpec<Float> = apple(duration = 0.16f, bounce = 0.10f)
    /** 悬停离开：smooth 回落，不抢戏。 */
    val HoverOut: SpringSpec<Float> = apple(duration = 0.26f, bounce = 0f)
    /** 票根悬停：行程更大（上浮 8dp + 3.6% 放大 + 3D 微倾），bounce 0.12 给一点「被托起来」的弹性。 */
    val SlipHover: SpringSpec<Float> = apple(duration = 0.34f, bounce = 0.12f)
    val SlipHoverOut: SpringSpec<Float> = apple(duration = 0.40f, bounce = 0f)
    /** 选中/高亮：小 bounce 0.18，收得干净。 */
    val Select: SpringSpec<Float> = apple(duration = 0.38f, bounce = 0.18f)
    /** 选票弹起：bounce 0.24，一次明显但克制的过冲。 */
    val Pop: SpringSpec<Float> = apple(duration = 0.44f, bounce = 0.24f)
    /** W14：选票「唰」成整屏幕布；干脆利落，只有一点点过冲。 */
    val CurtainCover: SpringSpec<Float> = apple(duration = 0.36f, bounce = 0.05f)
    /** W14：幕布上提/退场，露出今日页；比覆盖稍慢，形成层次。 */
    val CurtainReveal: SpringSpec<Float> = apple(duration = 0.46f, bounce = 0.08f)
    /** 底部面板上滑：Apple 抽屉口径 duration 0.4 / bounce 0.2 的克制版。 */
    val Sheet: SpringSpec<Float> = apple(duration = 0.44f, bounce = 0.08f)
    /** 面板下滑退场：比入场更快、不回弹，像 iOS sheet 被放走。 */
    val SheetOut: SpringSpec<Float> = apple(duration = 0.34f, bounce = 0f)
    /** 居中卡片淡入放大：轻微弹入。 */
    val Card: SpringSpec<Float> = apple(duration = 0.38f, bounce = 0.14f)
    /** 打开面板时底层页面缩小（iOS sheet stacking）。 */
    val SheetDepth: SpringSpec<Float> = apple(duration = 0.46f, bounce = 0.04f)
    /** 小位移/高度变化。 */
    val Soft: SpringSpec<Float> = apple(duration = 0.40f, bounce = 0f)
    /** 屏间导航：整页推入，bounce 很小的平滑落定。 */
    val Nav: SpringSpec<Float> = apple(duration = 0.42f, bounce = 0.05f)
    val NavSlide: SpringSpec<IntOffset> = apple(duration = 0.42f, bounce = 0.05f)
    /** 自定义三页的整页横推与高度变化。 */
    val PageSlide: SpringSpec<IntOffset> = apple(duration = 0.40f, bounce = 0.04f)
    val PageSize: SpringSpec<IntSize> = apple(duration = 0.44f, bounce = 0f)
    /** 数值脉冲：先快冲到峰值，再带一点回弹落回。 */
    val ValueIn: SpringSpec<Float> = apple(duration = 0.16f, bounce = 0f)
    val ValueOut: SpringSpec<Float> = apple(duration = 0.42f, bounce = 0.28f)
    /** Toast：短距离上滑。 */
    val ToastIn: SpringSpec<Float> = apple(duration = 0.38f, bounce = 0.12f)
    val ToastOut: SpringSpec<Float> = apple(duration = 0.28f, bounce = 0f)
    val ToastInSlide: SpringSpec<IntOffset> = apple(duration = 0.38f, bounce = 0.12f)
    val ToastOutSlide: SpringSpec<IntOffset> = apple(duration = 0.28f, bounce = 0f)

    /** 保留旧名：普通按压默认走按下弹簧。 */
    val Press: SpringSpec<Float> = PressDown

    // ---------- 时间常量（只用于透明度淡入淡出与输入屏蔽，不用于位移） ----------
    const val QUICK_MS = 90
    const val FAST_MS = 150
    const val MED_MS = 190
    /** 屏间导航过渡的输入屏蔽窗口（弹簧大致落定所需）。 */
    const val SCREEN_MS = 420
    /** PICK 选票：松手后让弹起/闪白先亮一下，随即「唰」成全屏幕布（W14）。 */
    const val PICK_HOLD_MS = 120
    /** 面板关闭淡出的时长。 */
    const val SHEET_OUT_MS = 180

    val ScrimIn: TweenSpec<Float> = tween(240, easing = FastOutSlowInEasing)
    val FadeIn: TweenSpec<Float> = tween(FAST_MS, easing = FastOutSlowInEasing)
    val FadeInMed: TweenSpec<Float> = tween(MED_MS, easing = FastOutSlowInEasing)
    val FadeOut: TweenSpec<Float> = tween(FAST_MS, easing = LinearOutSlowInEasing)
    val FadeOutFast: TweenSpec<Float> = tween(120, easing = FastOutLinearInEasing)
    val ScreenDim: TweenSpec<Float> = tween(260, easing = LinearOutSlowInEasing)
    val ScreenOutSlide: TweenSpec<IntOffset> = tween(300, easing = FastOutSlowInEasing)
    /** 旧字段保留给向后兼容的调用方。 */
    val Screen: TweenSpec<Float> = tween(SCREEN_MS, easing = FastOutSlowInEasing)
    val Quick: TweenSpec<Float> = tween(QUICK_MS, easing = FastOutSlowInEasing)
    const val SLIDE_IN_MS = 200
    const val SLIDE_OUT_MS = 130
}

/**
 * 可打断的弹簧驱动：目标改变时带着上一帧速度继续走（Apple「velocity preservation」）。
 * 只在 graphicsLayer / draw 阶段读取 value，不触发内容重组。
 */
class SpringDriver internal constructor(initial: Float) {
    private val anim = Animatable(initial)
    private var velocity = 0f

    val value: Float get() = anim.value

    suspend fun animateTo(target: Float, spec: FiniteAnimationSpec<Float>) {
        val startVelocity = velocity
        anim.animateTo(target, spec, initialVelocity = startVelocity) {
            this@SpringDriver.velocity = this.velocity
        }
    }

    suspend fun snapTo(target: Float) {
        anim.snapTo(target)
        velocity = 0f
    }
}

@Composable
fun rememberSpring(initial: Float): SpringDriver = remember { SpringDriver(initial) }

/**
 * 声明式弹簧：初始即目标值（静帧/首帧不播入场），目标变化时从当前值与速度连续过渡。
 * 进入/退出可以用不同规格（例如按下去不回弹、松手带一点弹）。
 */
@Composable
fun springAsState(target: Float, spec: SpringSpec<Float>, label: String = ""): SpringDriver {
    val drv = remember(label) { SpringDriver(target) }
    LaunchedEffect(target, spec) {
        drv.animateTo(target, spec)
    }
    return drv
}

/** 截图/离屏渲染时置为 false：关闭入场动效，保证静帧直接落在终态。 */
val LocalMotionEnabled = compositionLocalOf { true }

/**
 * 以「帧时间」计时的停留：直接跟 Compose 的帧时钟走，而不是墙钟 delay。
 * 真机上与 delay 等价；离屏 60fps 逐帧渲染时也严格对应 240ms 的动画时间，不会被渲染耗时压缩。
 */
suspend fun awaitFrames(ms: Long) {
    val startNanos = withFrameNanos { it }
    var now = startNanos
    while (now - startNanos < ms * 1_000_000L) {
        now = withFrameNanos { it }
    }
}