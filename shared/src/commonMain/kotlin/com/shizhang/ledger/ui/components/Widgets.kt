package com.shizhang.ledger.ui.components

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shizhang.ledger.domain.StampClass
import com.shizhang.ledger.domain.StampInfo
import com.shizhang.ledger.ui.theme.C
import com.shizhang.ledger.ui.theme.LocalFonts
import com.shizhang.ledger.ui.theme.Motion
import com.shizhang.ledger.ui.theme.springAsState

@Composable
fun Txt(
    text: String,
    font: FontFamily,
    size: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    lineHeight: TextUnit = TextUnit.Unspecified,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    weight: FontWeight? = null,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    Text(
        text = text,
        modifier = modifier,
        maxLines = maxLines,
        textAlign = align,
        overflow = overflow,
        style = TextStyle(
            color = color,
            fontSize = size,
            fontFamily = font,
            fontWeight = weight,
            lineHeight = lineHeight,
            letterSpacing = letterSpacing,
        ),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.tap(pressScale: Float = 0f, hoverGain: Float = Float.NaN, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val hovered by src.collectIsHoveredAsState()
    // W13：按压 = Apple smooth 短弹簧（按下不回弹、松手 snappy 轻回弹）；指针悬停 = 轻托起（缩放 + 上浮）。
    val press = springAsState(if (pressed) 1f else 0f, if (pressed) Motion.PressDown else Motion.PressUp, "tap-press")
    val hover = springAsState(if (hovered) 1f else 0f, if (hovered) Motion.HoverIn else Motion.HoverOut, "tap-hover")
    // 悬停放大：按元件体量分档（文字链接只微微放大，圆形小按钮明显一点）
    val hg = if (!hoverGain.isNaN()) hoverGain else when {
        pressScale <= 0f -> 0.012f
        pressScale < 1.4f -> 0.026f
        pressScale < 2.0f -> 0.045f
        else -> 0.060f
    }
    val liftDp = when {
        pressScale <= 0f -> 0f
        pressScale < 1.4f -> 2.2f
        pressScale < 2.0f -> 1.8f
        else -> 1.2f
    }
    return hoverable(src)
        .clickable(interactionSource = src, indication = null, onClick = onClick)
        .pointerHoverIcon(PointerIcon.Hand)
        .graphicsLayer {
            val p = press.value
            val h = hover.value
            val s = (1f - 0.036f * pressScale * p) * (1f + hg * h)
            scaleX = s
            scaleY = s
            if (liftDp > 0f || pressScale > 0f) {
                translationY = (-liftDp * h + 0.7f * p * minOf(pressScale, 1.6f)).dp.toPx()
            }
        }
}

/** 纸张底：--paper + 6px 点阵。 */
fun Modifier.paperBg(): Modifier = background(C.paper).dotGrid(Color(0x081B1712), 6.dp, 0.6.dp)

/** 夜纸底：#17140F + 5px 点阵。 */
fun Modifier.nightBg(): Modifier = background(C.night).dotGrid(Color(0x0AFFFFFF), 5.dp, 0.6.dp)

@Composable
fun ScreenRoot(night: Boolean = false, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().then(if (night) Modifier.nightBg() else Modifier.paperBg()),
    ) { content() }
}

@Composable
fun Seal(size: Dp = 24.dp, night: Boolean = false) {
    val f = LocalFonts.current
    val bg = if (night) Color(0xFFF8F2E2) else C.ink
    val fg = if (night) C.ink else C.paper
    Box(
        Modifier.size(size).clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp)).background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Txt("時", f.serif900, (size.value * 0.58f).sp, fg, lineHeight = (size.value * 0.62f).sp)
    }
}

@Composable
fun BrandRow(night: Boolean = false) {
    val f = LocalFonts.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Seal(24.dp, night)
        Spacer(Modifier.width(7.dp))
        Txt("时账", f.serif900, 15.sp, if (night) Color(0xFFF8F2E2) else C.ink, letterSpacing = 3.sp, lineHeight = 15.sp)
    }
}

@Composable
fun TopBar(steps: Int? = null, note: String? = null, night: Boolean = false) {
    val f = LocalFonts.current
    Row(
        Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 20.dp).height(26.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        BrandRow(night)
        if (steps != null) {
            Steps(steps, if (night) Color(0xFFA79D85) else C.muted)
        } else if (note != null) {
            Txt(note, f.mono400, 9.sp, Color(0xFFA79D85), letterSpacing = 0.4.sp, lineHeight = 12.sp)
        }
    }
}

@Composable
fun Steps(steps: Int, color: Color = C.muted) {
    val f = LocalFonts.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (i in 1..3) {
            val on = steps >= i
            Box(
                Modifier.size(6.dp)
                    .clip(CircleShape)
                    .then(if (on) Modifier.background(color) else Modifier.border(1.dp, color.copy(alpha = 0.5f), CircleShape)),
            )
            Spacer(Modifier.width(5.dp))
        }
        Spacer(Modifier.width(4.dp))
        Txt("$steps / 3", f.mono400, 9.sp, color, letterSpacing = 0.6.sp, lineHeight = 9.sp)
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val f = LocalFonts.current
    val shape = CutCornerShape(topEnd = 13.dp, bottomStart = 13.dp)
    Row(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .graphicsLayer { rotationZ = -0.45f }
            .hardShadow(Color(0xFF3A3226), shape, 0.dp, 3.dp)
            .clip(shape)
            .background(C.ink)
            .tap(pressScale = 1.2f, onClick = onClick)
            .padding(start = 22.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(text, f.sans700, 15.sp, C.paper, letterSpacing = 1.5.sp, modifier = Modifier.weight(1f))
        Box(
            Modifier.size(31.dp).dashedBorder(C.paper.copy(alpha = 0.55f), 1.5.dp, CircleShape, floatArrayOf(4f, 4f)),
            contentAlignment = Alignment.Center,
        ) {
            Txt("→", f.sans500, 14.sp, C.paper.copy(alpha = 0.92f))
        }
    }
}

/** 双线小印章（时账印章/状态章/月结章）。 */
@Composable
fun StampLabel(text: String, cls: StampClass, modifier: Modifier = Modifier, rotation: Float = -5f) {
    val f = LocalFonts.current
    val color = when (cls) {
        StampClass.UP -> C.green
        StampClass.NEUTRAL -> C.ink
        StampClass.NEG -> C.redDeep
    }
    Box(modifier.rotate(rotation)) {
        Box(
            Modifier.doubleStampBorder(color, 2.5.dp, 1.dp, 1.2.dp)
                .padding(start = 6.dp, end = 6.dp, top = 3.dp, bottom = 2.dp),
        ) {
            Txt(text, f.sans900, 10.5.sp, color, letterSpacing = 2.sp, lineHeight = 14.sp)
        }
    }
}

@Composable
fun StampLabelByInfo(info: StampInfo, modifier: Modifier = Modifier, rotation: Float = -5f) {
    StampLabel(info.title, info.cls, modifier, rotation)
}

/** 斜纹胶带。 */
@Composable
fun Tape(width: Dp = 70.dp, height: Dp = 21.dp, modifier: Modifier = Modifier, rotation: Float = 1.5f, alpha: Float = 0.8f) {
    Box(
        modifier
            .width(width).height(height)
            .rotate(rotation)
            .drawBehind {
                drawRect(Color(0xFFC9A55C).copy(alpha = alpha))
                val step = 6.dp.toPx()
                var x = 0f
                while (x < size.width) {
                    drawRect(Color.White.copy(alpha = 0.2f), topLeft = androidx.compose.ui.geometry.Offset(x, 0f), size = androidx.compose.ui.geometry.Size(2.dp.toPx(), size.height))
                    x += step
                }
            },
    )
}

/** 底部点线下划线（文字链接）。 */
fun Modifier.dottedUnderline(color: Color = Color(0xFF9E927C)): Modifier = drawBehind {
    val y = size.height - 1.5f
    drawLine(
        color, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), 1.2f,
        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(1f, 3f), 0f),
    )
}

/** 顶部虚线分割（border-top: 1px dashed）。 */
fun Modifier.topDashed(color: Color, thickness: Dp = 1.dp): Modifier = drawBehind {
    drawLine(
        color, androidx.compose.ui.geometry.Offset(0f, 0.5f), androidx.compose.ui.geometry.Offset(size.width, 0.5f), thickness.toPx(),
        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f),
    )
}

/** 底部虚线分割。 */
fun Modifier.bottomDashed(color: Color, thickness: Dp = 1.dp): Modifier = drawBehind {
    val y = size.height - thickness.toPx() / 2f
    drawLine(
        color, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), thickness.toPx(),
        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f),
    )
}

/** 底部实线分割。 */
fun Modifier.bottomLine(color: Color, thickness: Dp = 1.dp): Modifier = drawBehind {
    val y = size.height - thickness.toPx() / 2f
    drawLine(color, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), thickness.toPx())
}

@Composable
fun LinkText(text: String, onClick: () -> Unit, color: Color = C.muted, size: TextUnit = 10.sp, font: FontFamily = LocalFonts.current.sans400, modifier: Modifier = Modifier) {
    Txt(
        text, font, size, color,
        modifier = modifier.dottedUnderline(color.copy(alpha = 0.9f)).tap(onClick = onClick),
        lineHeight = size * 1.4f,
    )
}