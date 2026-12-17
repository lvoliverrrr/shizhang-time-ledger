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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shizhang.ledger.data.DaySummary
import com.shizhang.ledger.domain.CellType
import com.shizhang.ledger.domain.MonthStats
import com.shizhang.ledger.domain.chartPoints
import com.shizhang.ledger.domain.eggHero
import com.shizhang.ledger.domain.fortuneAt
import com.shizhang.ledger.domain.fortuneNo
import com.shizhang.ledger.domain.monthNameCn
import com.shizhang.ledger.domain.monthVerdict
import com.shizhang.ledger.domain.pad2
import com.shizhang.ledger.domain.signed
import com.shizhang.ledger.domain.stampInfo
import com.shizhang.ledger.generated.resources.Res
import com.shizhang.ledger.generated.resources.piao_sleep
import com.shizhang.ledger.generated.resources.piao_stamp
import com.shizhang.ledger.ui.AppViewModel
import com.shizhang.ledger.ui.components.BrandRow
import com.shizhang.ledger.ui.components.ScreenRoot
import com.shizhang.ledger.ui.components.StampLabelByInfo
import com.shizhang.ledger.ui.components.Txt
import com.shizhang.ledger.ui.components.dottedUnderline
import com.shizhang.ledger.ui.components.hardShadow
import com.shizhang.ledger.ui.components.tap
import com.shizhang.ledger.ui.components.topDashed
import com.shizhang.ledger.ui.theme.C
import com.shizhang.ledger.ui.theme.LocalFonts
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import org.jetbrains.compose.resources.painterResource

// ============================== 晚安 ==============================

@Composable
fun SleepScreen(vm: AppViewModel) {
    val f = LocalFonts.current
    val summary: DaySummary? = vm.summaryFor(vm.receiptDayKey ?: vm.data.lastClosedDayKey)
    val net = summary?.net ?: 0
    val count = summary?.count ?: 0

    ScreenRoot(night = true) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // figure
            Box(Modifier.width(264.dp).height(246.dp), contentAlignment = Alignment.Center) {
                SleepSky(Modifier.size(264.dp))
                Image(
                    painterResource(Res.drawable.piao_sleep), null,
                    Modifier.width(196.dp).rotate(-2f), contentScale = ContentScale.Fit,
                )
                Txt(
                    "z z", f.serif600, 16.sp, Color(0xFFD8B56A).copy(alpha = 0.85f),
                    Modifier.align(Alignment.TopEnd).padding(top = 26.dp, end = 8.dp).rotate(10f),
                    letterSpacing = 3.sp, lineHeight = 16.sp,
                ).also { }
            }
            // title
            Row(verticalAlignment = Alignment.Bottom) {
                Txt("晚安。", f.serif900, 70.sp, Color(0xFFF8F2E2), Modifier.padding(start = 5.dp), letterSpacing = 5.sp, lineHeight = 73.5.sp)
                Box(Modifier.padding(bottom = 16.dp).rotate(6f)) {
                    Box(Modifier.border(2.dp, C.red, RoundedCornerShape(2.dp)).padding(horizontal = 4.dp, vertical = 3.dp)) {
                        Txt("今日已打票", f.sans900, 8.5.sp, C.red.copy(alpha = 0.9f), letterSpacing = 1.4.sp, lineHeight = 10.sp)
                    }
                }
            }
            Txt("小票打好了，明天见。", f.sans400, 12.sp, Color(0xFFB8AF9A), Modifier.padding(top = 8.dp), letterSpacing = 0.4.sp, lineHeight = 20.4.sp)
            // mini
            val mini = buildAnnotatedString {
                append("今天 ")
                withStyle(SpanStyle(fontFamily = f.mono800, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF8F2E2))) { append(signed(net)) }
                append(" 分 · 记了 ")
                withStyle(SpanStyle(fontFamily = f.mono800, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF8F2E2))) { append("$count") }
                append(" 笔")
            }
            Box(
                Modifier.padding(top = 22.dp)
                    .drawBehind {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f)
                        val col = Color(0x47F8F2E2)
                        drawLine(col, Offset(0f, 0.5f), Offset(size.width, 0.5f), 1.dp.toPx(), pathEffect = dash)
                        drawLine(col, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx(), pathEffect = dash)
                    }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
            ) {
                Text(mini, style = TextStyle(fontFamily = f.mono400, fontSize = 10.sp, lineHeight = 17.sp, color = Color(0xFFCFC6B2)))
            }
            Txt(
                "翻翻本月账本 →", f.sans400, 10.sp, Color(0xFFCFC6B2),
                Modifier.padding(top = 15.dp).dottedUnderline(Color(0xFFA79D85)).tap { vm.openMonth() },
                letterSpacing = 0.5.sp, lineHeight = 14.sp,
            )
            Txt(
                "再看一遍", f.mono400, 9.sp, Color(0xFF8F8671),
                Modifier.padding(top = 26.dp).dottedUnderline(Color(0xFF7C715B)).tap { vm.reopenReceipt() },
                lineHeight = 12.6.sp,
            )
        }
    }
}

@Composable
private fun SleepSky(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.width / 264f
        scale(s, s, Offset.Zero) {
            // 月牙：金色圆被夜纸色圆切出
            drawCircle(Color(0xFFC9A55C).copy(alpha = 0.44f), 86f, Offset(140f, 136f))
            drawCircle(C.night, 80f, Offset(178f, 106f))
            drawCircle(Color(0xFFF6F0DE).copy(alpha = 0.55f), 2f, Offset(58f, 66f))
            drawCircle(Color(0xFFF6F0DE).copy(alpha = 0.45f), 1.6f, Offset(204f, 192f))
            drawCircle(Color(0xFFC9A55C).copy(alpha = 0.7f), 1.4f, Offset(228f, 54f))
            drawStar(48f, 170f, 6.2f, Color(0xFFF6F0DE).copy(alpha = 0.5f))
            drawStar(218f, 88f, 4.5f, Color(0xFFC9A55C).copy(alpha = 0.7f))
            drawStar(94f, 40f, 3.8f, Color(0xFFF6F0DE).copy(alpha = 0.45f))
            val path = Path().apply {
                moveTo(44f, 118f)
                cubicTo(69f, 103f, 86f, 110f, 99f, 124f)
            }
            drawPath(
                path, Color(0xFFF6F0DE).copy(alpha = 0.26f),
                style = Stroke(1.1f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.5f, 6f), 0f)),
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStar(cx: Float, cy: Float, r: Float, color: Color) {
    // 四角星：M(cx,cy-r) l(r*.36,r*.64) l(r*.64,-r*.36) ...
    val p = Path().apply {
        moveTo(cx, cy - r)
        lineTo(cx + r * 0.36f, cy - r * 0.36f)
        lineTo(cx + r, cy)
        lineTo(cx + r * 0.36f, cy + r * 0.36f)
        lineTo(cx, cy + r)
        lineTo(cx - r * 0.36f, cy + r * 0.36f)
        lineTo(cx - r, cy)
        lineTo(cx - r * 0.36f, cy - r * 0.36f)
        close()
    }
    drawPath(p, color)
}

// ============================== 本月账本 ==============================

private val CELL_ROTS = floatArrayOf(-0.5f, 0.35f, -0.3f, 0.5f, -0.4f, 0.3f, 0.15f)

@Composable
fun MonthScreen(vm: AppViewModel) {
    val f = LocalFonts.current
    val md = vm.monthStats()
    val stInfo = stampInfo(md.total)
    val mnCn = monthNameCn(md.month)
    val verdict = monthVerdict(md)

    ScreenRoot {
        Column(Modifier.fillMaxSize().padding(bottom = 14.dp)) {
            // top
            Row(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 20.dp).height(26.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BrandRow()
                Txt("← 回到今天", f.sans400, 9.5.sp, Color(0xFF5F5745), Modifier.dottedUnderline(Color(0xFF9E927C)).tap { vm.closeMonth() }, letterSpacing = 0.4.sp, lineHeight = 13.sp)
            }
            // head
            Row(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column {
                    Txt(mnCn, f.serif900, 43.sp, C.ink, letterSpacing = (-0.5).sp, lineHeight = 45.15.sp)
                    Txt("${md.year} · 已记 ${md.count} 天", f.mono400, 8.5.sp, C.muted, Modifier.padding(top = 5.dp), letterSpacing = 0.4.sp, lineHeight = 12.75.sp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Txt("本月净收益", f.sans500, 9.sp, C.muted, letterSpacing = 1.6.sp, lineHeight = 12.6.sp)
                    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 2.dp)) {
                        Txt(signed(md.total), f.mono800, 43.sp, if (md.total < 0) C.redDeep else C.ink, letterSpacing = (-2.2).sp, lineHeight = 43.sp)
                        Txt("分", f.sans400, 10.5.sp, C.muted, Modifier.padding(start = 4.dp, bottom = 4.dp))
                    }
                }
            }
            // stamp button → egg
            Box(Modifier.padding(start = 22.dp, top = 5.dp)) {
                StampLabelByInfo(stInfo, rotation = -3f, modifier = Modifier.semantics { contentDescription = "翻开月票彩蛋" }.tap { vm.openEgg() })
            }
            // calendar
            Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (w in listOf("一", "二", "三", "四", "五", "六", "日")) {
                        Txt(w, f.mono400, 7.5.sp, Color(0xFF9A8E77), Modifier.weight(1f), align = TextAlign.Center, letterSpacing = 0.4.sp, lineHeight = 10.5.sp)
                    }
                }
                Spacer(Modifier.height(4.dp))
                // grid rows
                val cells = md.cells
                val rows = (cells.size + 6) / 7
                for (r in 0 until rows) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (c in 0 until 7) {
                            val idx = r * 7 + c
                            Box(Modifier.weight(1f)) {
                                if (idx < cells.size) {
                                    val cell = cells[idx]
                                    CalCellView(cell, CELL_ROTS[idx % 7])
                                }
                            }
                        }
                    }
                }
            }
            // word
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 9.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                val absT = abs(md.total)
                val hrs = absT / 60
                val mins = absT % 60
                val word = buildAnnotatedString {
                    when {
                        md.total > 0 -> {
                            append("这个月，\n净赚 ")
                            withStyle(SpanStyle(fontFamily = f.mono800, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, letterSpacing = (-1.2).sp)) { append("+$absT") }
                            append(" 分钟。")
                        }
                        md.total < 0 -> {
                            append("这个月，\n欠下 ")
                            withStyle(SpanStyle(fontFamily = f.mono800, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, letterSpacing = (-1.2).sp, color = C.redDeep)) { append("$absT") }
                            append(" 分钟。")
                        }
                        else -> append("这个月，\n刚好打平。")
                    }
                }
                Text(word, style = TextStyle(fontFamily = f.serif900, fontWeight = FontWeight.Black, fontSize = 21.sp, lineHeight = 29.82.sp, letterSpacing = 0.3.sp, color = C.ink))
                Txt(
                    when {
                        md.total > 0 -> "折合 $hrs 小时 $mins 分。"
                        md.total < 0 -> "下个月慢慢还，不急。"
                        else -> "没赚也没欠，下个月从第一件开始。"
                    },
                    f.sans400, 10.sp, C.muted, Modifier.padding(top = 4.dp), letterSpacing = 0.2.sp, lineHeight = 15.sp,
                )
            }
            // foot
            Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp)) {
                Box(Modifier.fillMaxWidth().topDashed(Color(0x471B1712)))
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    val footStr: @Composable (String, String, Color) -> Unit = { k, v, vc ->
                        Row {
                            Txt(k + " ", f.mono400, 8.5.sp, C.muted, lineHeight = 12.75.sp)
                            Txt(v, f.mono800, 8.5.sp, vc, lineHeight = 12.75.sp)
                        }
                    }
                    footStr("已记", "${md.count} 天", C.ink)
                    footStr("最好", md.best?.let { signed(it) } ?: "—", if (md.best != null && md.best!! > 0) C.green else C.ink)
                    footStr("最差", md.worst?.let { signed(it) } ?: "—", if (md.worst != null && md.worst!! < 0) C.redDeep else C.ink)
                }
            }
            Txt(
                if (md.blanks > 0) "空着的 ${md.blanks} 天不扣分，也没关系。" else "这个月一天没落下，也不必天天如此。",
                f.sans400, 9.5.sp, C.muted, Modifier.padding(start = 22.dp, end = 22.dp, top = 6.dp), lineHeight = 14.7.sp,
            )
            if (vm.monetization) {
                // §6.6 唯一允许的 UI 增量：月账本底部注释下方一行弱化文字链 → ProSheet。
                Txt(
                    "时账 Pro · 支持这张纸",
                    f.sans400, 10.sp, Color(0xFF8F8671),
                    Modifier.padding(start = 22.dp, end = 22.dp, top = 8.dp)
                        .dottedUnderline(Color(0xFFC3B79E)).tap { vm.openPro() },
                    letterSpacing = 0.4.sp, lineHeight = 14.sp,
                )
            }
        }
    }
}

@Composable
private fun CalCellView(cell: com.shizhang.ledger.domain.CalCell, rot: Float) {
    val f = LocalFonts.current
    val shape = RoundedCornerShape(topStart = 2.dp, topEnd = 6.dp, bottomEnd = 5.dp, bottomStart = 3.dp)
    Box(Modifier.fillMaxWidth().height(63.dp)) {
        when (cell.type) {
            CellType.GHOST -> {}
            CellType.FUTURE -> {
                Box(
                    Modifier.fillMaxSize().border(1.2.dp, Color(0x331B1712), shape).background(Color(0x61FFFBF1), shape),
                ) {
                    Txt("${cell.day}", f.mono400, 7.sp, Color(0xFFB9AD96), Modifier.padding(start = 5.dp, top = 4.dp), lineHeight = 7.sp)
                }
            }
            CellType.BLANK -> {
                Box(Modifier.fillMaxSize().border(1.2.dp, Color(0xFFB7AB94), shape), contentAlignment = Alignment.Center) {
                    Txt("${cell.day}", f.mono400, 7.sp, Color(0xFF9A8E77), Modifier.align(Alignment.TopStart).padding(start = 5.dp, top = 4.dp), lineHeight = 7.sp)
                    Txt("空", f.serif600, 9.5.sp, Color(0xFFB0A48D), Modifier.padding(top = 4.dp), letterSpacing = 1.sp, lineHeight = 9.5.sp)
                }
            }
            CellType.RECORDED, CellType.TODAY -> {
                val today = cell.type == CellType.TODAY
                val accent = when {
                    cell.value > 0 -> C.green
                    cell.value < 0 -> C.redDeep
                    else -> C.muted
                }
                Box(
                    Modifier.fillMaxSize()
                        .graphicsRotate(rot)
                        .then(
                            if (today) Modifier.hardShadow(C.gold.copy(alpha = 0.85f), shape, 3.dp, 4.dp)
                            else Modifier.hardShadow(Color(0x1F1B1712), shape, 1.5.dp, 2.dp),
                        )
                        .clip(shape)
                        .background(if (today) C.paper else C.paper2)
                        .drawBehind {
                            drawRect(accent, Offset(0f, 0f), Size(4.dp.toPx(), size.height))
                            drawRect(Color(0xB81B1712), Offset(0f, 0f), size, style = Stroke(1.2.dp.toPx()))
                        }
                        .then(if (today) Modifier.border(1.5.dp, C.ink, shape) else Modifier),
                ) {
                    Txt(pad2(cell.day), f.mono400, 7.sp, C.muted, Modifier.align(Alignment.TopStart).padding(start = 7.dp, top = 4.dp), lineHeight = 7.sp)
                    if (today) {
                        Txt("今", f.serif900, 7.5.sp, C.redDeep, Modifier.align(Alignment.TopEnd).padding(end = 4.dp, top = 3.dp), lineHeight = 8.sp)
                    }
                    Txt(
                        signed(cell.value), f.mono800, 11.5.sp, accent,
                        Modifier.align(Alignment.Center).padding(top = 3.dp, start = 3.dp),
                        letterSpacing = (-0.45).sp, lineHeight = 11.5.sp, maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun Modifier.graphicsRotate(deg: Float): Modifier = this.then(Modifier.rotate(deg))

// ============================== 月票彩蛋 ==============================

@Composable
fun EggScreen(vm: AppViewModel, captureModifier: Modifier = Modifier, onExportLong: () -> Unit = {}) {
    val f = LocalFonts.current
    val md = vm.monthStats()
    val vd = monthVerdict(md)
    val mnCn = monthNameCn(md.month)
    val absT = abs(md.total)
    val hrs = absT / 60
    val mins = absT % 60
    val fIdx = ((vm.fortuneIdx % 6) + 6) % 6
    val fortune = fortuneAt(fIdx)
    val bestTxt = md.best?.let { signed(it) } ?: "—"
    val worstTxt = md.worst?.let { signed(it) } ?: "—"

    ScreenRoot(night = true) {
        Column(Modifier.fillMaxSize().padding(bottom = 16.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 18.dp).padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrandRow(night = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (vm.isPro) {
                        Txt("存长图", f.sans400, 9.5.sp, Color(0xFFD5CCB7), Modifier.dottedUnderline(Color(0xFF9E9683)).tap { onExportLong() }, letterSpacing = 0.6.sp, lineHeight = 13.sp)
                        Spacer(Modifier.width(12.dp))
                    }
                    Txt("收好", f.sans400, 9.5.sp, Color(0xFFD5CCB7), Modifier.dottedUnderline(Color(0xFF9E9683)).tap { vm.closeEgg() }, letterSpacing = 0.6.sp, lineHeight = 13.sp)
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 10.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.fillMaxWidth().then(captureModifier)
                        .clip(RoundedCornerShape(2.dp)).background(C.paper2)
                        .scallopEdges(C.night),
                ) {
                    Column(Modifier.fillMaxWidth().padding(start = 17.dp, end = 17.dp, top = 13.dp, bottom = 8.dp)) {
                        // head
                        Column(Modifier.padding(end = 86.dp)) {
                            Txt("月末彩蛋 · 月票", f.mono800, 7.5.sp, C.redDeep, letterSpacing = 1.4.sp, lineHeight = 10.5.sp)
                            Txt("${mnCn}的月票", f.serif900, 24.sp, C.ink, Modifier.padding(top = 2.dp), letterSpacing = 1.sp, lineHeight = 27.6.sp)
                            Txt(
                                "${md.year}.${pad2(md.month)}.01 — ${pad2(md.month)}.${pad2(md.todayDay)} · 前 ${md.todayDay} 天",
                                f.mono400, 8.sp, C.muted, Modifier.padding(top = 3.dp), letterSpacing = 0.4.sp, lineHeight = 11.2.sp,
                            )
                        }
                        Box(Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 6.dp).height(1.dp).topDashed(Color(0xFF9B917C)))
                        // hero
                        Txt("截至今天 · 本月净收益", f.sans700, 8.5.sp, C.muted, letterSpacing = 1.5.sp, lineHeight = 11.9.sp)
                        val hero = buildAnnotatedString {
                            when {
                                md.total > 0 -> {
                                    append("本月净赚 ")
                                    withStyle(SpanStyle(fontFamily = f.mono800, fontWeight = FontWeight.ExtraBold, fontSize = 25.sp, letterSpacing = (-1.2).sp, color = C.green)) { append("+$absT") }
                                    append(" 分，\n折合 $hrs 小时 $mins 分。")
                                }
                                md.total < 0 -> {
                                    append("本月欠下 ")
                                    withStyle(SpanStyle(fontFamily = f.mono800, fontWeight = FontWeight.ExtraBold, fontSize = 25.sp, letterSpacing = (-1.2).sp, color = C.redDeep)) { append("−$absT") }
                                    append(" 分，\n折合 $hrs 小时 $mins 分。")
                                }
                                else -> {
                                    append("本月打平，")
                                    withStyle(SpanStyle(fontFamily = f.mono800, fontWeight = FontWeight.ExtraBold, fontSize = 25.sp, letterSpacing = (-1.2).sp, color = C.green)) { append("0") }
                                    append(" 分，\n不赚也不欠。")
                                }
                            }
                        }
                        Text(hero, Modifier.padding(top = 2.dp), style = TextStyle(fontFamily = f.serif900, fontWeight = FontWeight.Black, fontSize = 20.sp, lineHeight = 28.sp, letterSpacing = 0.2.sp, color = C.ink))
                        // chart
                        EggChart(md, Modifier.padding(top = 7.dp))
                        val midDay = max(1, kotlin.math.round((1 + md.todayDay) / 2.0).toInt())
                        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 4.dp, top = 1.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            for (t in listOf("${pad2(md.month)}.01", "${pad2(md.month)}.${pad2(midDay)}", "${pad2(md.month)}.${pad2(md.todayDay)}")) {
                                Txt(t, f.mono400, 7.5.sp, C.muted, letterSpacing = 0.3.sp, lineHeight = 10.5.sp)
                            }
                        }
                        // stats
                        Column(Modifier.padding(top = 5.dp)) {
                            EgRow("在账", "${md.count} 天 · 留白 ${md.blanks} 天", f)
                            EgRowAnnotated("赚 / 欠 / 平", buildAnnotatedString {
                                withStyle(SpanStyle(color = C.green)) { append("${md.posDays}") }
                                append(" · ")
                                withStyle(SpanStyle(color = C.redDeep)) { append("${md.negDays}") }
                                append(" · ${md.zeroDays} 天")
                            }, f)
                            EgRowAnnotated("最阔的一天", if (md.best == null) AnnotatedString("—") else buildAnnotatedString {
                                append("${pad2(md.month)}.${pad2(md.bestDay ?: 0)} · ")
                                withStyle(SpanStyle(color = C.green)) { append(signed(md.best ?: 0)) }
                            }, f)
                            EgRowAnnotated("最疼的一天", if (md.worst == null) AnnotatedString("—") else buildAnnotatedString {
                                append("${pad2(md.month)}.${pad2(md.worstDay ?: 0)} · ")
                                withStyle(SpanStyle(color = C.redDeep)) { append(signed(md.worst ?: 0)) }
                            }, f)
                        }
                        // verdict
                        Row(
                            Modifier.padding(top = 7.dp).fillMaxWidth()
                                .drawBehind { drawRect(C.ink, Offset(0f, 0f), Size(2.5.dp.toPx(), size.height)) }
                                .background(Color(0xFFF4EFDF))
                                .padding(start = 11.dp, end = 9.dp, top = 7.dp, bottom = 6.dp),
                        ) {
                            Box(Modifier.padding(top = 1.dp).rotate(-5f).border(2.dp, C.redDeep, RoundedCornerShape(2.dp)).padding(horizontal = 5.dp, vertical = 3.dp)) {
                                Txt("月结", f.serif900, 10.sp, C.redDeep, letterSpacing = 1.5.sp, lineHeight = 11.sp)
                            }
                            Spacer(Modifier.width(9.dp))
                            Column(Modifier.weight(1f)) {
                                Txt("本月判词 · ${vd.title}", f.serif900, 14.5.sp, C.ink, letterSpacing = 0.4.sp, lineHeight = 19.6.sp)
                                Txt(vd.tally + vd.closing, f.sans400, 9.5.sp, Color(0xFF4C4638), Modifier.padding(top = 2.dp), lineHeight = 14.7.sp)
                            }
                        }
                        // fortune
                        Column(Modifier.fillMaxWidth().padding(top = 11.dp).topDashed(Color(0xFFB5AB95)).padding(top = 7.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Txt("月签 · 第 ${fortuneNo(fIdx)} 签", f.mono800, 7.5.sp, C.muted, letterSpacing = 1.3.sp, lineHeight = 10.5.sp)
                                Txt("再摇一签", f.sans400, 9.sp, C.redDeep, Modifier.dottedUnderline(C.redDeep).tap { vm.shakeFortune() }, letterSpacing = 0.4.sp, lineHeight = 12.sp)
                            }
                            val slipShape = RoundedCornerShape(topStart = 2.dp, topEnd = 7.dp, bottomEnd = 6.dp, bottomStart = 3.dp)
                            Column(
                                Modifier.padding(top = 5.dp).fillMaxWidth().rotate(-0.7f)
                                    .hardShadow(Color(0x1A1B1718), slipShape, 2.dp, 2.dp)
                                    .clip(slipShape).background(C.paper)
                                    .border(1.dp, Color(0x8C1B1712), slipShape)
                                    .padding(start = 11.dp, end = 11.dp, top = 7.dp, bottom = 6.dp),
                            ) {
                                FortuneLine("宜", fortune.yi, C.redDeep, f)
                                FortuneLine("忌", fortune.ji, C.muted, f)
                            }
                        }
                        Txt("· 月票 · 月末彩蛋 ·", f.mono400, 7.5.sp, Color(0xFFA39A86), Modifier.fillMaxWidth().padding(top = 8.dp), align = TextAlign.Center, letterSpacing = 2.2.sp, lineHeight = 10.5.sp)
                    }
                }
                Image(
                    painterResource(Res.drawable.piao_stamp), null,
                    Modifier.align(Alignment.TopEnd).padding(top = 0.dp, end = 2.dp).width(78.dp).rotate(6f),
                    contentScale = ContentScale.Fit,
                )
            }
        }
    }
}

@Composable
private fun FortuneLine(label: String, text: String, labelColor: Color, f: com.shizhang.ledger.ui.theme.AppFonts) {
    Row(Modifier.padding(vertical = 0.dp)) {
        Box(Modifier.padding(top = 4.dp).width(17.dp)) {
            Txt(label, f.mono800, 8.5.sp, labelColor, letterSpacing = 1.sp, lineHeight = 12.sp)
        }
        Txt(text, f.serif900, 15.sp, C.ink, letterSpacing = 0.4.sp, lineHeight = 23.25.sp)
    }
}

@Composable
private fun EgRow(k: String, v: String, f: com.shizhang.ledger.ui.theme.AppFonts) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Txt(k, f.sans400, 9.5.sp, Color(0xFF5F5745), letterSpacing = 0.3.sp, lineHeight = 18.5.sp)
        Box(
            Modifier.weight(1f).padding(horizontal = 6.dp).padding(bottom = 7.dp).height(1.dp).drawBehind {
                drawLine(
                    Color(0xFF9B9480), Offset(0f, 0.5f), Offset(size.width, 0.5f), 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.dp.toPx(), 2.5.dp.toPx()), 0f),
                )
            },
        )
        Txt(v, f.mono800, 10.sp, Color(0xFF2C281F), lineHeight = 18.5.sp)
    }
}

@Composable
private fun EgRowAnnotated(k: String, v: androidx.compose.ui.text.AnnotatedString, f: com.shizhang.ledger.ui.theme.AppFonts) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Txt(k, f.sans400, 9.5.sp, Color(0xFF5F5745), letterSpacing = 0.3.sp, lineHeight = 18.5.sp)
        Box(
            Modifier.weight(1f).padding(horizontal = 6.dp).padding(bottom = 7.dp).height(1.dp).drawBehind {
                drawLine(
                    Color(0xFF9B9480), Offset(0f, 0.5f), Offset(size.width, 0.5f), 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.dp.toPx(), 2.5.dp.toPx()), 0f),
                )
            },
        )
        Text(v, style = TextStyle(fontFamily = f.mono800, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp, lineHeight = 18.5.sp, color = Color(0xFF2C281F)))
    }
}

@Composable
private fun EggChart(md: MonthStats, modifier: Modifier = Modifier) {
    val f = LocalFonts.current
    val pts = chartPoints(md)
    BoxWithConstraints(modifier.fillMaxWidth().height(178.dp)) {
        val W = 306f
        val H = 178f
        val wDp = maxWidth.value
        val hDp = 178f
        val s = min(wDp / W, hDp / H)
        val ox = (wDp - W * s) / 2f
        val oy = (hDp - H * s) / 2f
        val left = 24f
        val right = 10f
        val top = 24f
        val bottom = 154f
        val mid = (top + bottom) / 2f
        val half = (bottom - top) / 2f - 2f
        var maxAbs = 0
        pts.forEach { if (abs(it.value) > maxAbs) maxAbs = abs(it.value) }
        if (maxAbs < 1) maxAbs = 1
        val xMax = max(md.todayDay, 2)
        fun xOf(day: Int) = left + (day - 1).toFloat() / (xMax - 1) * (W - left - right)
        fun yOf(v: Int) = mid - v.toFloat() / maxAbs * half

        Canvas(Modifier.fillMaxSize()) {
            val k = s * density
            fun X(u: Float) = ox * density + u * k
            fun Y(v: Float) = oy * density + v * k
            // 0 line
            drawLine(
                Color(0xFFB5AB95), Offset(X(left), Y(mid)), Offset(X(W - right), Y(mid)), k,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * k, 4f * k), 0f),
            )
            // segments
            val segs = ArrayList<MutableList<com.shizhang.ledger.domain.ChartPoint>>()
            var cur = ArrayList<com.shizhang.ledger.domain.ChartPoint>()
            for (p in pts) {
                if (cur.isNotEmpty() && p.day != cur.last().day + 1) { segs.add(cur); cur = ArrayList() }
                cur.add(p)
            }
            if (cur.isNotEmpty()) segs.add(cur)
            for (seg in segs) {
                if (seg.size > 1) {
                    val path = Path()
                    seg.forEachIndexed { i, p ->
                        if (i == 0) path.moveTo(X(xOf(p.day)), Y(yOf(p.value))) else path.lineTo(X(xOf(p.day)), Y(yOf(p.value)))
                    }
                    drawPath(path, Color(0xFF1B1712), style = Stroke(2.1f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                for (p in seg) {
                    val col = when {
                        p.value > 0 -> C.green
                        p.value < 0 -> C.redDeep
                        else -> C.muted
                    }
                    val cx = X(xOf(p.day))
                    val cy = Y(yOf(p.value))
                    if (p.today) {
                        drawCircle(C.gold, 5f * k, Offset(cx, cy), style = Stroke(1.6f * k))
                        drawCircle(col, 3f * k, Offset(cx, cy))
                        drawCircle(C.paper2, 3f * k, Offset(cx, cy), style = Stroke(1f * k))
                    } else {
                        drawCircle(col, 2.4f * k, Offset(cx, cy))
                        drawCircle(C.paper2, 2.4f * k, Offset(cx, cy), style = Stroke(0.8f * k))
                    }
                }
            }
        }

        @Composable
        fun Annotate(day: Int, value: Int, color: Color, up: Boolean) {
            val dxu = xOf(day)
            val dyu = yOf(value)
            val ty = if (up) max(11f, dyu - 8f) else min(H - 4f, dyu + 13f)
            val anchor = if (dxu > W - 42) TextAlign.End else if (dxu < 42) TextAlign.Start else TextAlign.Center
            val bx = when (anchor) {
                TextAlign.End -> ox + dxu * s - 60f
                TextAlign.Start -> ox + dxu * s
                else -> ox + dxu * s - 30f
            }
            Txt(signed(value), f.mono800, 8.sp, color, Modifier.offsetPxDp(bx, oy + ty * s - 8f).width(60.dp), align = anchor, lineHeight = 8.sp)
        }
        if (md.best != null && md.bestDay != null) Annotate(md.bestDay!!, md.best!!, C.green, true)
        if (md.worst != null && md.worstDay != null && md.worstDay != md.bestDay) Annotate(md.worstDay!!, md.worst!!, C.redDeep, false)
        // y-axis "0"
        Txt(
            "0", f.mono400, 7.5.sp, Color(0xFF9A8E77),
            Modifier.offsetPxDp(ox + (left - 6f) * s - 22f, oy + (mid - 5f) * s).width(16.dp),
            align = TextAlign.End, lineHeight = 9.sp,
        )
    }
}

private fun Modifier.offsetPxDp(x: Float, y: Float): Modifier =
    this.then(Modifier.offset(x = x.dp, y = y.dp))