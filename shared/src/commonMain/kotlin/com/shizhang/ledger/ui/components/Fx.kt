package com.shizhang.ledger.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal fun Shape.outlinePath(size: Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection): Path {
    val outline = createOutline(size, layoutDirection, DummyDensity)
    val p = Path()
    when (outline) {
        is Outline.Generic -> p.addPath(outline.path)
        is Outline.Rounded -> p.addRoundRect(outline.roundRect)
        is Outline.Rectangle -> p.addRect(outline.rect)
    }
    return p
}

@Suppress("DEPRECATION")
internal object DummyDensity : androidx.compose.ui.unit.Density {
    override val density: Float = 1f
    override val fontScale: Float = 1f
}

/** 纸张点阵底纹（CSS radial-gradient dot grid 的等价实现，单次 Path 绘制）。W15：按尺寸缓存 Path，不再每次重绘重建。 */
fun Modifier.dotGrid(color: Color, spacing: Dp, radius: Dp): Modifier = drawWithCache {
    val step = spacing.toPx()
    val r = radius.toPx()
    val path = Path()
    var y = step / 2f
    while (y < size.height) {
        var x = step / 2f
        while (x < size.width) {
            path.addOval(androidx.compose.ui.geometry.Rect(Offset(x, y), r))
            x += step
        }
        y += step
    }
    onDrawBehind { drawPath(path, color) }
}

/** 实心硬投影（CSS drop-shadow(0 3px 0 color)），按 shape 轮廓偏移绘制。W15：轮廓 Path 按尺寸缓存。 */
fun Modifier.hardShadow(color: Color, shape: Shape, dx: Dp = 0.dp, dy: Dp = 3.dp): Modifier = drawWithCache {
    val p = shape.outlinePath(size, layoutDirection)
    onDrawBehind {
        translate(dx.toPx(), dy.toPx()) {
            drawPath(p, color)
        }
    }
}

/**
 * W13：可随动效变化的纸片投影——硬偏移 + 柔和外晕（halo）。
 * 三个参数都在 draw 阶段读取，传入驱动值只会触发重绘、不重组；悬停/选中时投影变深变远，像纸片被托起。
 * W15：轮廓 Path 在 drawWithCache 中按尺寸/形状缓存，悬停每帧动画只重读位移/外晕并复用 Path。
 */
fun Modifier.liftShadow(
    color: Color,
    shape: Shape,
    dx: () -> Float,
    dy: () -> Float,
    halo: () -> Float = { 0f },
): Modifier = drawWithCache {
    val p = shape.outlinePath(size, layoutDirection)
    onDrawBehind {
        val x = dx().dp.toPx()
        val y = dy().dp.toPx()
        val h = halo().coerceIn(0f, 1.3f)
        if (h > 0.01f) {
            val ink = Color(0xFF000000)
            // 4 圈由窄到宽的低透明度描边叠出柔和外晕
            for (i in 1..4) {
                val w = i * 1.6.dp.toPx() * h
                translate(x * 0.45f, y * 0.8f) {
                    drawPath(p, ink.copy(alpha = 0.032f * h), style = Stroke(w))
                }
            }
        }
        translate(x, y) {
            drawPath(p, color)
        }
    }
}

/** 虚线/点线边框。 */
fun Modifier.dashedBorder(
    color: Color,
    width: Dp,
    shape: Shape,
    dash: FloatArray = floatArrayOf(4f, 4f),
    cap: StrokeCap = StrokeCap.Butt,
): Modifier = drawBehind {
    val p = shape.outlinePath(size, layoutDirection)
    val d = density
    drawPath(
        p, color,
        style = Stroke(
            width = width.toPx(), cap = cap,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash[0] * d, dash[1] * d), 0f),
        ),
    )
}

/** 虚线水平线。 */
fun DrawScope.dashedHLine(
    color: Color, y: Float, startX: Float, endX: Float, strokeWidth: Float,
    dashOn: Float, dashOff: Float,
) {
    drawLine(
        color, Offset(startX, y), Offset(endX, y), strokeWidth,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashOn, dashOff), 0f),
    )
}

/** 点线水平线（dotted leader / rule）。 */
fun DrawScope.dottedHLine(
    color: Color, y: Float, startX: Float, endX: Float, strokeWidth: Float,
    dot: Float = 1f, gap: Float = 2.5f,
) {
    drawLine(
        color, Offset(startX, y), Offset(endX, y), strokeWidth,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dot, gap), 0f),
    )
}

/** 双线印章边框：外粗内细。 */
fun Modifier.doubleStampBorder(color: Color, outer: Dp = 2.5.dp, inner: Dp = 1.dp, gap: Dp = 1.2.dp): Modifier = drawBehind {
    val o = outer.toPx()
    val g = gap.toPx()
    val i = inner.toPx()
    val w = o + g + i
    drawRect(color, Offset(o / 2f, o / 2f), Size(size.width - o, size.height - o), style = Stroke(o))
    drawRect(
        color, Offset(w / 2f, w / 2f), Size(size.width - w, size.height - w),
        style = Stroke(i),
    )
}

/** 手绘划线（SVG path 按 viewBox 缩放绘制）。 */
@Composable
fun SvgPath(
    pathData: String,
    viewW: Float,
    viewH: Float,
    modifier: Modifier = Modifier,
    color: Color = Color.Black,
    stroke: Float = 2f,
    fill: Boolean = false,
    cap: StrokeCap = StrokeCap.Round,
) {
    // W15：同一个 pathData 只在首次组合时解析一次，避免每次绘制都重建 PathParser/Path。
    val p = remember(pathData) { PathParser().parsePathString(pathData).toPath() }
    Canvas(modifier) {
        val sx = size.width / viewW
        val sy = size.height / viewH
        scale(sx, sy, Offset.Zero) {
            if (fill) drawPath(p, color)
            else drawPath(p, color, style = Stroke(stroke, cap = cap, join = StrokeJoin.Round))
        }
    }
}