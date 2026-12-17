package com.shizhang.ledger.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale

/** 睡点表盘（140 单位 viewBox 等比缩放到组件尺寸）。 */
@Composable
fun DialClock(bedMinutes: Int, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.width / 140f
        scale(s, s, Offset.Zero) {
            val c = Offset(70f, 70f)
            drawCircle(Color(0xFFFFFBF1), 63f, c)
            drawCircle(Color(0xFF1B1712), 63f, c, style = Stroke(2f))
            drawCircle(Color(0xFF1B1712).copy(alpha = 0.22f), 56f, c, style = Stroke(0.8f))
            for (i in 0 until 12) {
                val major = i % 3 == 0
                rotate(i * 30f, c) {
                    drawLine(
                        Color(0xFF1B1712).copy(alpha = if (major) 0.9f else 0.45f),
                        Offset(70f, if (major) 11f else 13f),
                        Offset(70f, if (major) 19f else 17f),
                        if (major) 2f else 1.1f, cap = StrokeCap.Round,
                    )
                }
            }
            val total = ((bedMinutes % 1440) + 1440) % 1440
            val hh = total / 60
            val mm = total % 60
            val dh = ((hh % 12) + mm / 60f) * 30f
            val dm = mm * 6f
            rotate(dh, c) { drawLine(Color(0xFF1B1712), Offset(70f, 70f), Offset(70f, 43f), 4.2f, cap = StrokeCap.Round) }
            rotate(dm, c) { drawLine(Color(0xFFD94934), Offset(70f, 77f), Offset(70f, 25f), 2.2f, cap = StrokeCap.Round) }
            drawCircle(Color(0xFF1B1712), 4.2f, c)
            drawCircle(Color(0xFFFFFBF1), 1.4f, c)
        }
    }
}