package com.shizhang.ledger.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser

data class SvgShape(
    val d: String,
    val stroke: Color? = null,
    val strokeWidth: Float = 0f,
    val fill: Color? = null,
    val alpha: Float = 1f,
    val dash: FloatArray? = null,
)

/** 静态 SVG 插画（path 按 viewBox 缩放）。 */
@Composable
fun SvgArt(viewW: Float, viewH: Float, shapes: List<SvgShape>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val sx = size.width / viewW
        val sy = size.height / viewH
        scale(sx, sy, Offset.Zero) {
            for (s in shapes) drawSvgShape(s)
        }
    }
}

fun DrawScope.drawSvgShape(s: SvgShape, alphaMul: Float = 1f) {
    val p: Path = PathParser().parsePathString(s.d).toPath()
    val a = s.alpha * alphaMul
    if (s.fill != null) {
        drawPath(p, s.fill.copy(alpha = s.fill.alpha * a))
    }
    if (s.stroke != null && s.strokeWidth > 0f) {
        val eff = if (s.dash != null) {
            androidx.compose.ui.graphics.PathEffect.dashPathEffect(s.dash, 0f)
        } else null
        drawPath(
            p, s.stroke.copy(alpha = s.stroke.alpha * a),
            style = Stroke(s.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = eff),
        )
    }
}

/** 开场二的小天平 + 睡眠页的夜空 —— 直接复用原型 SVG 数据。 */
object Illustrations {
    val miniScale: List<SvgShape> = listOf(
        SvgShape("M34 36H78", stroke = Color(0xFF1B1712), strokeWidth = 1.2f, alpha = .35f),
        SvgShape("M56 35V9", stroke = Color(0xFF1B1712), strokeWidth = 1.8f),
        SvgShape("M16 9.5C36 7.4 76 7.4 96 9.5", stroke = Color(0xFF1B1712), strokeWidth = 2f),
        SvgShape("M53.2 9.8a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0z", fill = Color(0xFF1B1712)),
        SvgShape("M49 35.5L56 31l7 4.5z", fill = Color(0xFF1B1712)),
        SvgShape("M16 9.5L6 25M16 9.5l10 15.5", stroke = Color(0xFF1B1712), strokeWidth = .8f, alpha = .5f),
        SvgShape("M4.5 25h23", stroke = Color(0xFF1B1712), strokeWidth = 1.4f),
        SvgShape("M5 25c1.5 5.6 5.5 8.2 11 8.2s9.5-2.6 11-8.2", fill = Color(0xFFC5402C), stroke = Color(0xFF1B1712), strokeWidth = 1.1f),
        SvgShape("M96 9.5L86 25m10-15.5 10 15.5", stroke = Color(0xFF1B1712), strokeWidth = .8f, alpha = .5f),
        SvgShape("M84.5 25h23", stroke = Color(0xFF1B1712), strokeWidth = 1.4f),
        SvgShape("M85 25c1.5 5.6 5.5 8.2 11 8.2s9.5-2.6 11-8.2", fill = Color(0xFF1E6B4E), stroke = Color(0xFF1B1712), strokeWidth = 1.1f),
    )
}