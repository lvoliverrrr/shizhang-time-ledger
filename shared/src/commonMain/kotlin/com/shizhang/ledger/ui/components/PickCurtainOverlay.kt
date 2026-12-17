package com.shizhang.ledger.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shizhang.ledger.ui.PickCurtain
import com.shizhang.ledger.ui.theme.C
import com.shizhang.ledger.ui.theme.LocalFonts
import kotlin.math.max

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
private fun smooth(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/**
 * W14：点中票根后的整屏「幕布」过渡。
 * 阶段一（cover 0→1）：票根矩形在屏幕上「唰」地扩成整屏，纸色化成分类型色，巨幅汇率/分类名从纸面里显出来。
 * 阶段二（reveal 0→1）：整片彩色幕布带着视差上提退场，露出下方已经就位的今日页（今日页 0.955→1 轻微放大）。
 * cover/reveal 都通过 lambda 在绘制/图层阶段读取，逐帧只重绘不重组。
 */
@Composable
fun PickCurtainOverlay(
    curtain: PickCurtain,
    cover: () -> Float,
    reveal: () -> Float,
    contentOrigin: Offset,
    modifier: Modifier = Modifier,
) {
    val f = LocalFonts.current
    val baseColor = Color(curtain.color)
    val cream = Color(0xFFFBF3DE)

    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                val c = cover().coerceIn(0f, 1f)
                // 前 10% 淡入，避免从有字票根切到纯色票面时跳一下
                alpha = (c / 0.10f).coerceIn(0f, 1f)
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            },
    ) {
        // 整片幕布（背景 + 内容）一起上提退场
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val rv = reveal().coerceIn(0f, 1f)
                    translationY = -size.height * 1.06f * rv
                    val s = 1f - 0.045f * rv
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                }
                .drawBehind {
                    val c = cover().coerceIn(0f, 1f)
                    val start = if (curtain.w > 1f && curtain.h > 1f) {
                        Rect(
                            curtain.x - contentOrigin.x,
                            curtain.y - contentOrigin.y,
                            curtain.x - contentOrigin.x + curtain.w,
                            curtain.y - contentOrigin.y + curtain.h,
                        )
                    } else {
                        // 回退：从屏幕中部一条票根大小长出来
                        Rect(
                            size.width * 0.06f, size.height * 0.43f,
                            size.width * 0.94f, size.height * 0.52f,
                        )
                    }
                    val e = smooth(c)
                    val rect = Rect(
                        lerp(start.left, 0f, e),
                        lerp(start.top, 0f, e),
                        lerp(start.right, size.width, e),
                        lerp(start.bottom, size.height, e),
                    )
                    val radius = lerp(9.dp.toPx(), 0f, e)
                    val path = Path().apply {
                        addRoundRect(RoundRect(rect, CornerRadius(radius, radius)))
                    }
                    // 投影：票根越小投影越明显；铺满后归零
                    val shadow = (1f - e)
                    if (shadow > 0.01f) {
                        val off = 6.dp.toPx() * shadow
                        translate(0f, off) {
                            for (i in 1..4) {
                                drawPath(
                                    path,
                                    Color.Black.copy(alpha = 0.045f * shadow),
                                    style = Stroke(i * 2.2f.dp.toPx()),
                                )
                            }
                        }
                    }
                    // 纸色 → 分类色（前 10% 先保持纸色，随后柔和染上分类色）
                    val colorT = smooth(((c - 0.02f) / 0.30f).coerceIn(0f, 1f))
                    val fill = lerpColor(C.paper, baseColor, colorT)
                    val top = lerpColor(fill, Color.White, 0.10f)
                    val bottom = lerpColor(fill, Color.Black, 0.16f)
                    clipPath(path) {
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(top, fill, bottom),
                                start = Offset(0f, rect.top),
                                end = Offset(rect.right * 0.35f, rect.bottom),
                            ),
                            topLeft = Offset(rect.left, rect.top),
                            size = Size(rect.width, rect.height),
                        )
                        // 纸面点阵
                        val step = 13.dp.toPx()
                        val dot = Color(0xFFFFF8E6).copy(alpha = 0.075f * colorT)
                        val dots = Path()
                        var y = rect.top + step / 2f
                        while (y < rect.bottom) {
                            var x = rect.left + step / 2f
                            while (x < rect.right) {
                                dots.addOval(Rect(Offset(x, y), 0.85.dp.toPx()))
                                x += step
                            }
                            y += step
                        }
                        if (colorT > 0.01f) drawPath(dots, dot)
                        // 一道斜向高光随扩张扫过
                        val sheenX = (-0.35f + 1.55f * e) * size.width
                        val band = size.width * 0.22f
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xFFFFF7E2).copy(alpha = 0.20f * (1f - 0.55f * e)),
                                    Color.Transparent,
                                ),
                                start = Offset(sheenX - band, rect.top),
                                end = Offset(sheenX + band, rect.bottom),
                            ),
                            topLeft = Offset(rect.left, rect.top),
                            size = Size(rect.width, rect.height),
                        )
                        // 右上角暖光
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFFFEBC0).copy(alpha = 0.26f * colorT), Color.Transparent),
                                center = Offset(rect.right * 0.86f, rect.top + rect.height * 0.12f),
                                radius = max(rect.width, rect.height) * 0.65f,
                            ),
                            radius = max(rect.width, rect.height) * 0.65f,
                            center = Offset(rect.right * 0.86f, rect.top + rect.height * 0.12f),
                        )
                    }
                    // 边缘受光线
                    if (colorT > 0.02f) {
                        drawPath(path, cream.copy(alpha = 0.20f * colorT), style = Stroke(1.2.dp.toPx()))
                    }
                }
                .drawWithContent {
                    // 巨幅内容始终按整屏排版，由当前票据矩形裁切出来 → 扩张时像「纸面里翻出大字」
                    val c = cover().coerceIn(0f, 1f)
                    val start = if (curtain.w > 1f && curtain.h > 1f) {
                        Rect(
                            curtain.x - contentOrigin.x,
                            curtain.y - contentOrigin.y,
                            curtain.x - contentOrigin.x + curtain.w,
                            curtain.y - contentOrigin.y + curtain.h,
                        )
                    } else {
                        Rect(
                            size.width * 0.06f, size.height * 0.43f,
                            size.width * 0.94f, size.height * 0.52f,
                        )
                    }
                    val e = smooth(c)
                    val rect = Rect(
                        lerp(start.left, 0f, e), lerp(start.top, 0f, e),
                        lerp(start.right, size.width, e), lerp(start.bottom, size.height, e),
                    )
                    val radius = lerp(9.dp.toPx(), 0f, e)
                    val path = Path().apply {
                        addRoundRect(RoundRect(rect, CornerRadius(radius, radius)))
                    }
                    clipPath(path) { this@drawWithContent.drawContent() }
                },
            contentAlignment = Alignment.Center,
        ) {
            // 顶部小品牌行
            Column(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 44.dp)
                    .graphicsLayer {
                        val c = cover().coerceIn(0f, 1f)
                        alpha = smooth(((c - 0.52f) / 0.34f).coerceIn(0f, 1f))
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Txt("时账", f.serif900, 14.sp, cream.copy(alpha = 0.86f), letterSpacing = 5.sp, lineHeight = 16.sp)
                Spacer(Modifier.height(3.dp))
                Txt("TIME LEDGER", f.mono600, 8.5.sp, cream.copy(alpha = 0.56f), letterSpacing = 3.5.sp, lineHeight = 11.sp)
            }

            // 中央巨幅内容
            Column(
                Modifier.graphicsLayer {
                    val c = cover().coerceIn(0f, 1f)
                    val grow = smooth(((c - 0.42f) / 0.48f).coerceIn(0f, 1f))
                    alpha = grow
                    val s = 0.86f + 0.14f * grow
                    scaleX = s
                    scaleY = s
                    // 随着幕布上提，文字比幕布慢一点，形成视差
                    translationY = (-16.dp * (1f - grow)).toPx() + 26.dp.toPx() * reveal().coerceIn(0f, 1f)
                },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Txt(
                    curtain.rateLabel, f.mono800, 96.sp, cream,
                    letterSpacing = (-3).sp, lineHeight = 102.sp, maxLines = 1,
                )
                Spacer(Modifier.height(4.dp))
                Txt(
                    curtain.name, f.serif900, 62.sp, cream,
                    letterSpacing = 10.sp, lineHeight = 68.sp, maxLines = 1,
                )
                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier.size(width = 46.dp, height = 1.dp)
                        .graphicsLayer { alpha = 0.55f },
                ) {
                    Box(Modifier.fillMaxSize().drawBehind { drawRect(cream.copy(alpha = 0.7f)) })
                }
                Spacer(Modifier.height(16.dp))
                if (curtain.subtitle.isNotBlank()) {
                    Txt(
                        "默认 · ${curtain.subtitle}", f.mono600, 13.sp, cream.copy(alpha = 0.84f),
                        letterSpacing = 2.sp, lineHeight = 18.sp, maxLines = 1,
                    )
                    Spacer(Modifier.height(26.dp))
                }
                // 印章
                Box(
                    Modifier.size(58.dp).rotate(-7f)
                        .graphicsLayer { alpha = 0.9f }
                        .drawBehind {
                            drawCircle(cream.copy(alpha = 0.85f), style = Stroke(1.6.dp.toPx()))
                            drawCircle(cream.copy(alpha = 0.35f), radius = size.minDimension * 0.42f, style = Stroke(0.9.dp.toPx()))
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Txt("時", f.serif900, 27.sp, cream, lineHeight = 30.sp)
                }
                Spacer(Modifier.height(24.dp))
                Txt(
                    "开始计时", f.sans500, 11.sp, cream.copy(alpha = 0.78f),
                    letterSpacing = 4.sp, lineHeight = 14.sp,
                )
            }

            // 底部提示
            Txt(
                "点一下，我就开始记", f.sans400, 9.5.sp, cream.copy(alpha = 0.55f),
                Modifier.align(Alignment.BottomCenter).padding(bottom = 44.dp),
                letterSpacing = 1.5.sp, lineHeight = 13.sp,
            )
        }
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color = Color(
    red = lerp(a.red, b.red, t),
    green = lerp(a.green, b.green, t),
    blue = lerp(a.blue, b.blue, t),
    alpha = lerp(a.alpha, b.alpha, t),
)