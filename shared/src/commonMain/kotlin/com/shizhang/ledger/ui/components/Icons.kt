package com.shizhang.ledger.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object IconPaths {
    const val MAIN_1 = "M6 21V4"
    const val MAIN_2 = "M6 5c3-1.6 5.3 1.3 8.2.1 1.5-.6 2.7-.8 3.8-.6v8.2c-3 1.6-5.5-1.2-8.3-.1-1.5.6-2.7 1-3.7.8"
    const val INVEST_1 = "M12 21v-8"
    const val INVEST_2 = "M12 13c0-3.5-2.4-5.5-6-5.5 0 3.4 2.2 5.5 6 5.5z"
    const val INVEST_3 = "M12 11c0-2.8 2-4.6 5.2-4.6 0 2.8-1.9 4.6-5.2 4.6z"
    const val CREATE_1 = "M4 20l.8-4.2L16.4 4.2l3.4 3.4L8.2 19.2 4 20z"
    const val CREATE_2 = "M14.4 6.2l3.4 3.4"
    const val CREATE_3 = "M4.8 15.8l3.4 3.4"
    const val FUN_CROSS = "M8 10.4v4M6 12.4h4"
    const val LIFE = "M19.4 14.8A8.2 8.2 0 0 1 9.2 4.6 7.8 7.8 0 1 0 19.4 14.8z"
    const val HEALTH = "M12 20.4s-7.1-4.4-7.1-9.8a4 4 0 0 1 7.1-2.4 4 4 0 0 1 7.1 2.4c0 5.4-7.1 9.8-7.1 9.8z"
    const val REL_A = "M9 11.3a2.7 2.7 0 1 0 0-5.4 2.7 2.7 0 0 0 0 5.4z"
    const val REL_B = "M3.6 19.4c0-3.1 2.4-5.2 5.4-5.2s5.4 2.1 5.4 5.2"
    const val REL_C = "M15.8 11.1a2.3 2.3 0 1 0 0-4.6 2.3 2.3 0 0 0 0 4.6z"
    const val REL_D = "M15.6 14.4c2.8.2 4.8 2.1 4.8 5"
    const val CUSTOM_1 = "M12 5v14"
    const val CUSTOM_2 = "M5 12h14"
    const val MOON = "M18.4 14.2A7.2 7.2 0 0 1 10 5.8 6.8 6.8 0 1 0 18.4 14.2z"
    const val PENCIL_1 = "M4.5 19.5l.7-3.4L16 5.3l2.8 2.8L8 18.8l-3.5.7z"
    const val PENCIL_2 = "M14.4 6.9l2.8 2.8"
    const val SPARK = "M12 1.5c.6 6.4 3.5 9.4 10.5 10.5-7 1.1-9.9 4.1-10.5 10.5C11.4 16.1 8.5 13.1 1.5 12 8.5 10.9 11.4 7.9 12 1.5z"
}

private fun path(d: String) = PathParser().parsePathString(d).toPath()

fun DrawScope.drawSvgStroke(d: String, color: Color, scaleF: Float, stroke: Float = 1.7f) {
    drawPath(
        path(d), color,
        style = Stroke(width = stroke * scaleF, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

fun DrawScope.drawTierIcon(kind: String, color: Color, boxSize: Float) {
    val s = boxSize / 24f
    scale(s, s, Offset.Zero) {
        when (kind) {
            "main" -> {
                drawSvgStroke(IconPaths.MAIN_1, color, 1f)
                drawSvgStroke(IconPaths.MAIN_2, color, 1f)
            }
            "invest" -> {
                drawSvgStroke(IconPaths.INVEST_1, color, 1f)
                drawSvgStroke(IconPaths.INVEST_2, color, 1f)
                drawSvgStroke(IconPaths.INVEST_3, color, 1f)
            }
            "create" -> {
                drawSvgStroke(IconPaths.CREATE_1, color, 1f)
                drawSvgStroke(IconPaths.CREATE_2, color, 1f)
                drawSvgStroke(IconPaths.CREATE_3, color, 1f)
            }
            "fun" -> {
                drawRoundRect(
                    color,
                    topLeft = Offset(2.8f, 7.6f),
                    size = Size(18.4f, 9.6f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.8f, 4.8f),
                    style = Stroke(width = 1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawSvgStroke(IconPaths.FUN_CROSS, color, 1f)
                drawCircle(color, 0.8f, Offset(15.4f, 11.4f))
                drawCircle(color, 0.8f, Offset(17.5f, 13.4f))
            }
            "life" -> drawSvgStroke(IconPaths.LIFE, color, 1f)
            "health" -> drawSvgStroke(IconPaths.HEALTH, color, 1f)
            "relation" -> {
                drawSvgStroke(IconPaths.REL_A, color, 1f)
                drawSvgStroke(IconPaths.REL_B, color, 1f)
                drawSvgStroke(IconPaths.REL_C, color, 1f)
                drawSvgStroke(IconPaths.REL_D, color, 1f)
            }
            "custom" -> {
                drawRoundRect(
                    color,
                    topLeft = Offset(4f, 4f),
                    size = Size(16f, 16f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.2f, 4.2f),
                    style = Stroke(width = 1.6f),
                )
                drawSvgStroke(IconPaths.CUSTOM_1, color, 1f, 1.5f)
                drawSvgStroke(IconPaths.CUSTOM_2, color, 1f, 1.5f)
            }
            "moon" -> drawSvgStroke(IconPaths.MOON, color, 1f)
            "pencil" -> {
                drawSvgStroke(IconPaths.PENCIL_1, color, 1f)
                drawSvgStroke(IconPaths.PENCIL_2, color, 1f)
            }
            "spark" -> drawPath(path(IconPaths.SPARK), color)
        }
    }
}

@Composable
fun TierIcon(kind: String, color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        drawTierIcon(kind, color, this.size.minDimension)
    }
}

@Composable
fun SparkIcon(color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        drawTierIcon("spark", color, this.size.minDimension)
    }
}