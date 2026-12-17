package com.shizhang.ledger.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shizhang.ledger.data.DaySummary
import com.shizhang.ledger.data.ReceiptRow
import com.shizhang.ledger.domain.Tier
import com.shizhang.ledger.domain.dateFullLine
import com.shizhang.ledger.domain.dateNoLine
import com.shizhang.ledger.domain.INCOME_TIERS
import com.shizhang.ledger.domain.EXPENSE_TIERS
import com.shizhang.ledger.domain.judgeText
import com.shizhang.ledger.domain.receiptBudget
import com.shizhang.ledger.domain.signed
import com.shizhang.ledger.domain.stampInfo
import com.shizhang.ledger.generated.resources.Res
import com.shizhang.ledger.generated.resources.piao_sleep
import com.shizhang.ledger.ui.AppViewModel
import com.shizhang.ledger.ui.components.BrandRow
import com.shizhang.ledger.ui.components.ScreenRoot
import com.shizhang.ledger.ui.components.StampLabelByInfo
import com.shizhang.ledger.ui.components.Txt
import com.shizhang.ledger.ui.components.dottedUnderline
import com.shizhang.ledger.ui.components.hardShadow
import com.shizhang.ledger.ui.components.tap
import com.shizhang.ledger.ui.theme.C
import com.shizhang.ledger.ui.theme.LocalFonts
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import org.jetbrains.compose.resources.painterResource

/** 上下撕口（半圆齿孔）。 */
fun Modifier.scallopEdges(color: Color, radius: androidx.compose.ui.unit.Dp = 4.dp, step: androidx.compose.ui.unit.Dp = 10.dp): Modifier = drawWithContent {
    drawContent()
    val r = radius.toPx()
    val st = step.toPx()
    var x = st / 2f
    while (x < size.width) {
        drawCircle(color, r, Offset(x, 0f))
        drawCircle(color, r, Offset(x, size.height))
        x += st
    }
}

@Composable
fun ReceiptScreen(
    vm: AppViewModel,
    summary: DaySummary,
    captureModifier: Modifier = Modifier,
    onSave: () -> Unit,
) {
    val f = LocalFonts.current
    val dayKey = summary.dayKey
    val net = summary.net
    val st = stampInfo(net)
    val rb = receiptBudget(net)
    val funMin = summary.funMin

    ScreenRoot(night = true) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(bottom = 16.dp)) {
                // top
                Row(
                    Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BrandRow(night = true)
                    Txt(
                        "保存" + (if (summary.auto) "" else " · ${summary.settledAtHM}"),
                        f.sans400, 9.5.sp, Color(0xFFD5CCB7),
                        Modifier.dottedUnderline(Color(0xFF9E9683)).tap { onSave() },
                        letterSpacing = 0.6.sp, lineHeight = 13.sp,
                    )
                }
                // paper
                Box(
                    Modifier.padding(horizontal = 18.dp).fillMaxWidth().weight(1f)
                        .then(captureModifier)
                        .clip(RoundedCornerShape(2.dp))
                        .background(C.paper2)
                        .scallopEdges(C.night),
                ) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 17.dp, end = 17.dp, top = 14.dp, bottom = 8.dp)) {
                        // head
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(18.dp).clip(RoundedCornerShape(1.dp)).background(C.ink), contentAlignment = Alignment.Center) {
                                    Txt("時", f.serif900, 11.sp, C.paper2, lineHeight = 12.sp)
                                }
                                Spacer(Modifier.width(6.dp))
                                Txt("时账", f.serif900, 16.sp, C.ink, letterSpacing = 4.sp, lineHeight = 18.sp, modifier = Modifier.padding(start = 4.dp))
                            }
                            Txt(
                                "${dateFullLine(dayKey).replace(" · ", " ")} · ${dateNoLine(dayKey)}",
                                f.mono400, 8.5.sp, C.muted, Modifier.padding(top = 4.dp), letterSpacing = 0.5.sp, lineHeight = 12.sp,
                            )
                        }
                        RSep()
                        // income
                        RcSec("收入")
                        if (summary.income.isEmpty()) RcEmpty()
                        for (row in summary.income) RcRow(row)
                        RcSec("支出")
                        if (summary.expense.isEmpty()) RcEmpty()
                        for (row in summary.expense) RcRow(row)
                        val neutrals = summary.neutral.ifEmpty { listOfNotNull(summary.life) }
                        if (neutrals.isNotEmpty()) {
                            RcSec(if (neutrals.all { it.tier == "life" }) "生活 · 0 分" else "不计分 · 0 分")
                            for (row in neutrals) RcRow(row)
                        }
                        RSep()
                        // hero
                        Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 3.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                            Column {
                                Txt("今日净收益", f.sans400, 9.sp, C.muted, letterSpacing = 1.2.sp, lineHeight = 12.6.sp)
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Txt(signed(net), f.mono800, 46.sp, if (net >= 0) C.green else C.redDeep, letterSpacing = (-2).sp, lineHeight = 46.sp)
                                    Txt("分", f.sans500, 9.5.sp, Color(0xFF5F5745), Modifier.padding(start = 3.dp, bottom = 4.dp))
                                }
                            }
                            StampLabelByInfo(st, rotation = -6f)
                        }
                        // balance scale
                        val incBlocks = summary.income.mapNotNull { row -> receiptRowColor(row)?.let { it to row.score } }
                        val expBlocks = summary.expense.mapNotNull { row -> receiptRowColor(row)?.let { it to (-row.score) } }
                        val inc = summary.income.sumOf { it.score }
                        val exp = -summary.expense.sumOf { it.score }
                        BalanceScale(inc, exp, incBlocks, expBlocks, net, Modifier.padding(top = 4.dp, bottom = 2.dp))
                        RSep()
                        // budget
                        RcBudget(rb, net, funMin, summary.count)
                        // rate line
                        Txt("1 正事 = 2 成长 = 2 健康 = 2 兴趣 = 1 消遣 · 生活 · 关系 0", f.mono400, 7.5.sp, Color(0xFF8A806C), Modifier.padding(top = 4.dp), lineHeight = 11.6.sp)
                        // barcode
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.Bottom) {
                            BarcodeStrip(Modifier.width(152.dp).height(24.dp))
                            Spacer(Modifier.width(10.dp))
                            Txt("${dateNoLine(dayKey)} · 时账", f.mono400, 7.sp, Color(0xFF5F5745), letterSpacing = 1.sp, lineHeight = 10.sp, modifier = Modifier.padding(bottom = 1.dp))
                        }
                        // foot
                        Box(Modifier.fillMaxWidth().padding(top = 7.dp)) {
                            Txt("· 明天见 ·", f.mono400, 8.sp, Color(0xFFA39A86), Modifier.fillMaxWidth(), align = TextAlign.Center, letterSpacing = 2.2.sp, lineHeight = 11.sp)
                        }
                    }
                }
                // actions
                Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 10.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    // 去睡了
                    val sShape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp)
                    Box(
                        Modifier.weight(1.3f).height(48.dp).rotate(-0.55f)
                            .clip(sShape).background(C.paper)
                            .drawBehind {
                                drawRect(Color(0xFFBDB39C), Offset(0f, size.height - 4.dp.toPx()), Size(size.width, 4.dp.toPx()))
                            }
                            .tap { vm.goSleep() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Txt("去睡了", f.serif900, 15.sp, C.ink, letterSpacing = 2.sp, lineHeight = 18.sp)
                    }
                    // 再玩会儿
                    val aShape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp)
                    Box(
                        Modifier.weight(1f).height(48.dp).rotate(0.45f)
                            .clip(aShape).border(1.3.dp, Color(0x85F8F2E2), aShape)
                            .tap { vm.again() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Txt("再玩会儿", f.sans700, 12.5.sp, Color(0xFFF8F2E2), letterSpacing = 1.2.sp, lineHeight = 15.sp)
                    }
                }
            }
            // mascot
            Image(
                painterResource(Res.drawable.piao_sleep), null,
                Modifier.align(Alignment.TopEnd).padding(top = 36.dp, end = 10.dp).width(112.dp).rotate(8f),
                contentScale = ContentScale.Fit,
            )
        }
    }
}

@Composable
private fun RSep() {
    Box(
        Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 5.dp).height(1.dp).drawBehind {
            drawLine(
                Color(0xFF8E8773), Offset(0f, 0.5f), Offset(size.width, 0.5f), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f),
            )
        },
    )
}

@Composable
private fun RcSec(text: String) {
    val f = LocalFonts.current
    Txt(text, f.sans900, 8.5.sp, C.muted, Modifier.padding(top = 3.dp, bottom = 1.dp), letterSpacing = 2.sp, lineHeight = 12.75.sp)
}

@Composable
private fun RcEmpty() {
    val f = LocalFonts.current
    Txt("今天这一栏空着", f.mono400, 9.sp, Color(0xFF9B9480), lineHeight = 16.2.sp)
}

private fun receiptRowColor(row: ReceiptRow): Color? = when {
    row.color != 0L -> Color(row.color)
    else -> Tier.of(row.tier)?.let { Color(it.color) }
}

private fun receiptRowName(row: ReceiptRow): String = when {
    row.cn.isNotEmpty() -> row.cn
    else -> Tier.of(row.tier)?.cn ?: "自定义"
}

@Composable
private fun RcRow(row: ReceiptRow) {
    val f = LocalFonts.current
    val color = receiptRowColor(row) ?: C.line
    Row(Modifier.fillMaxWidth().padding(vertical = 0.dp), verticalAlignment = Alignment.Bottom) {
        Box(Modifier.padding(bottom = 5.dp).size(5.dp).clip(RoundedCornerShape(1.dp)).background(color))
        Spacer(Modifier.width(5.dp))
        Txt("${receiptRowName(row)} · ${row.count} 笔", f.mono400, 10.5.sp, Color(0xFF2C281F), lineHeight = 18.06.sp, maxLines = 1)
        Box(
            Modifier.weight(1f).padding(horizontal = 6.dp).padding(bottom = 7.dp).height(1.dp).drawBehind {
                drawLine(
                    Color(0xFF9B9480), Offset(0f, 0.5f), Offset(size.width, 0.5f), 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.dp.toPx(), 2.5.dp.toPx()), 0f),
                )
            },
        )
        Txt("${row.min}′", f.mono400, 9.5.sp, Color(0xFF2C281F), Modifier.width(42.dp), align = TextAlign.End, lineHeight = 18.sp)
        Txt(
            signed(row.score), f.mono800, 10.5.sp,
            when {
                row.score > 0 -> C.green
                row.score < 0 -> C.redDeep
                else -> C.muted
            },
            Modifier.width(38.dp), align = TextAlign.End, lineHeight = 18.sp,
        )
    }
}

@Composable
private fun RcBudget(rb: com.shizhang.ledger.domain.ReceiptBudget, net: Int, funMin: Int, count: Int) {
    val f = LocalFonts.current
    Txt("还能玩", f.sans900, 8.5.sp, C.muted, letterSpacing = 1.6.sp, lineHeight = 12.sp)
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 2.dp)) {
        Txt("${rb.big}", f.mono800, 27.sp, C.ink, letterSpacing = (-1).sp, lineHeight = 29.7.sp)
        Spacer(Modifier.width(4.dp))
        Txt(rb.unit, f.sans400, 10.sp, Color(0xFF5F5745), Modifier.padding(bottom = 4.dp))
    }
    Txt(rb.sub, f.sans400, 9.5.sp, Color(0xFF5F5745), Modifier.padding(top = 1.dp), lineHeight = 14.25.sp)
    if (rb.next.isNotEmpty()) {
        Txt(rb.next, f.sans400, 9.sp, C.muted, Modifier.padding(top = 3.dp), lineHeight = 13.sp)
    }
    // judge
    Row(
        Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 4.dp)
            .drawBehind {
                val dash = floatArrayOf(4.dp.toPx(), 4.dp.toPx())
                drawLine(Color(0xFFB5AB95), Offset(0f, 0.5f), Offset(size.width, 0.5f), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(dash, 0f))
                drawLine(Color(0xFFB5AB95), Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(dash, 0f))
            }
            .padding(top = 7.dp, bottom = 7.dp),
    ) {
        Box(
            Modifier.padding(start = 1.dp, top = 2.dp).size(11.dp).rotate(-6f).border(1.dp, C.redDeep, RoundedCornerShape(1.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Txt("批", f.serif600, 7.sp, C.redDeep, lineHeight = 7.sp)
        }
        Spacer(Modifier.width(5.dp))
        Txt(judgeText(net, funMin, count > 0), f.sans400, 10.sp, Color(0xFF2C281F), Modifier.weight(1f), lineHeight = 16.5.sp)
    }
    // IOU
    if (net < 0) {
        val x = -net
        val cut = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp)
        Column(
            Modifier.padding(top = 0.dp, bottom = 4.dp).padding(horizontal = 2.dp).fillMaxWidth().rotate(-0.8f)
                .clip(cut).background(Color(0x0DC5402C))
                .drawBehind {
                    val p = Path().apply {
                        addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, CornerRadius(0f)))
                    }
                    drawRect(C.redDeep, Offset(0f, 0f), size, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f)))
                }
                .padding(start = 10.dp, end = 10.dp, top = 7.dp, bottom = 6.dp),
        ) {
            Txt("时间欠条", f.mono800, 7.5.sp, C.redDeep, letterSpacing = 1.2.sp, lineHeight = 10.5.sp)
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 2.dp)) {
                Txt("今欠明天 ", f.serif900, 14.sp, C.ink, lineHeight = 18.2.sp)
                Txt("$x", f.mono800, 17.sp, C.redDeep, lineHeight = 20.sp)
                Txt(" 分钟。", f.serif900, 14.sp, C.ink, lineHeight = 18.2.sp)
            }
            Txt("正事 $x 分钟，或成长 ${x * 2} 分钟。无利息。", f.mono400, 8.sp, Color(0xFF5F5745), lineHeight = 12.sp)
        }
    }
}

@Composable
private fun BarcodeStrip(modifier: Modifier) {
    Canvas(modifier) {
        val unit = 1.dp.toPx()
        val period = 12.5f * unit
        var x = 0f
        val col = Color(0xFF2C281F)
        while (x < size.width) {
            drawRect(col, Offset(x, 0f), Size(1.5f * unit, size.height))
            drawRect(col, Offset(x + 4f * unit, 0f), Size(1.5f * unit, size.height))
            drawRect(col, Offset(x + 8f * unit, 0f), Size(3f * unit, size.height))
            x += period
        }
    }
}

/** 收支天平（完全按原型 scaleSvg 几何绘制）。 */
@Composable
private fun BalanceScale(
    inc: Int,
    exp: Int,
    incBlocks: List<Pair<Color, Int>>,
    expBlocks: List<Pair<Color, Int>>,
    net: Int,
    modifier: Modifier = Modifier,
) {
    val f = LocalFonts.current
    BoxWithConstraints(modifier.fillMaxWidth().height(114.dp)) {
        val W = 306f
        val H = 116f
        val wDp = maxWidth.value
        val hDp = 114f
        val s = min(wDp / W, hDp / H)
        val ox = (wDp - W * s) / 2f
        val oy = (hDp - H * s) / 2f

        val cx = 153f
        val py = 33f
        val half = 102f
        val str = 24f
        val theta = (net / 9f).coerceIn(-8.5f, 8.5f)
        val rad = theta * PI.toFloat() / 180f
        val c = cos(rad)
        val sn = sin(rad)
        val lx = cx - half * c
        val ly = py - half * sn
        val rx = cx + half * c
        val ry = py + half * sn
        val ldy = ly + str
        val rdy = ry + str
        val maxSide = max(max(inc, exp), 1)

        Canvas(Modifier.fillMaxSize()) {
            val k = s * density
            fun X(u: Float) = ox * density + u * k
            fun Y(v: Float) = oy * density + v * k
            fun px(v: Float) = v * k

            fun pan(x0: Float, dy: Float, sideInc: Boolean, blocks: List<Pair<Color, Int>>, amt: Int) {
                val rimL = x0 - 25f
                val rimR = x0 + 25f
                val ink = Color(0xFF1B1712)
                drawLine(ink.copy(alpha = 0.5f), Offset(X(x0), Y(dy - str)), Offset(X(rimL), Y(dy)), px(0.8f), cap = StrokeCap.Round)
                drawLine(ink.copy(alpha = 0.5f), Offset(X(x0), Y(dy - str)), Offset(X(rimR), Y(dy)), px(0.8f), cap = StrokeCap.Round)
                val dish = Path().apply {
                    moveTo(X(rimL), Y(dy))
                    quadraticTo(X(x0), Y(dy + 16f), X(rimR), Y(dy))
                    close()
                }
                drawPath(dish, Color(0xFFFFFBF1))
                drawPath(dish, ink, style = Stroke(px(1.4f), join = StrokeJoin.Round))
                // paper blocks
                val active = blocks.filter { it.second > 0 }
                val n = active.size
                val totalW = n * 20f + (n - 1).coerceAtLeast(0) * 2f
                val startX = x0 - totalW / 2f
                active.forEachIndexed { i, (col, mag) ->
                    val h = max(4f, mag / maxSide * 20f)
                    val bx = startX + i * 22f
                    val top = dy - h - 0.6f
                    drawRoundRect(
                        col, Offset(X(bx), Y(top)), Size(px(20f), px(h)), CornerRadius(px(1.2f), px(1.2f)),
                    )
                    drawRoundRect(
                        Color(0x661B1712), Offset(X(bx), Y(top)), Size(px(20f), px(h)), CornerRadius(px(1.2f), px(1.2f)),
                        style = Stroke(px(0.6f)),
                    )
                }
                val rim = Path().apply {
                    moveTo(X(rimL), Y(dy))
                    quadraticTo(X(x0), Y(dy + 1.4f), X(rimR), Y(dy))
                }
                drawPath(rim, ink, style = Stroke(px(1.5f), cap = StrokeCap.Round))
            }
            pan(lx, ldy, false, expBlocks, exp)
            pan(rx, rdy, true, incBlocks, inc)

            // stem
            val stem = Path().apply {
                moveTo(X(153f), Y(37f))
                cubicTo(X(151.8f), Y(55f), X(154.2f), Y(75f), X(153f), Y(94f))
            }
            drawPath(stem, Color(0xFF1B1712), style = Stroke(px(1.8f), cap = StrokeCap.Round))
            // base
            val base = Path().apply {
                moveTo(X(135f), Y(94f))
                cubicTo(X(144f), Y(96f), X(162f), Y(96f), X(171f), Y(94f))
                lineTo(X(179f), Y(101f))
                cubicTo(X(165f), Y(104f), X(141f), Y(104f), X(127f), Y(101f))
                close()
            }
            drawPath(base, Color(0xFFE7DDC7))
            drawPath(base, Color(0xFF1B1712), style = Stroke(px(1.3f), join = StrokeJoin.Round))
            // beam
            drawLine(Color(0xFF1B1712), Offset(X(lx), Y(ly)), Offset(X(rx), Y(ry)), px(2.4f), cap = StrokeCap.Round)
            drawCircle(Color(0xFF1B1712), px(2.4f), Offset(X(lx), Y(ly)))
            drawCircle(Color(0xFF1B1712), px(2.4f), Offset(X(rx), Y(ry)))
            drawCircle(Color(0xFF1B1712), px(4.6f), Offset(X(153f), Y(33f)))
            drawCircle(Color(0xFFC9A55C), px(1.5f), Offset(X(153f), Y(33f)))
        }

        // pan labels
        @Composable
        fun PanLabel(cxDp: Float, baselineDp: Float, label: String, amt: Int, positive: Boolean) {
            val shown = if (amt == 0) "0" else if (positive) "+$amt" else "−$amt"
            val col = if (amt == 0) C.muted else if (positive) C.green else C.redDeep
            val text = buildAnnotatedString {
                withStyle(SpanStyle(color = C.muted, fontSize = 10.sp, fontFamily = f.mono600)) { append("$label ") }
                withStyle(SpanStyle(color = col, fontSize = 10.sp, fontFamily = f.mono800)) { append(shown) }
            }
            Text(
                text,
                modifier = Modifier.offset(x = (cxDp - 40f).dp, y = (baselineDp - 10f).dp).width(80.dp),
                textAlign = TextAlign.Center,
                style = TextStyle(lineHeight = 12.sp),
            )
        }
        PanLabel(
            cxDp = ox + lx * s, baselineDp = oy + (ldy + 31f) * s,
            label = "支出", amt = exp, positive = false,
        )
        PanLabel(
            cxDp = ox + rx * s, baselineDp = oy + (rdy + 31f) * s,
            label = "收入", amt = inc, positive = true,
        )
    }
}