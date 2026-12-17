package com.shizhang.ledger.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shizhang.ledger.data.Entry
import com.shizhang.ledger.domain.Category
import com.shizhang.ledger.domain.dateFullLine
import com.shizhang.ledger.domain.dateNoLine
import com.shizhang.ledger.domain.hmFromMin
import com.shizhang.ledger.domain.nextInfo
import com.shizhang.ledger.domain.playLine
import com.shizhang.ledger.domain.rateHour
import com.shizhang.ledger.domain.runHint
import com.shizhang.ledger.domain.runningMinutes
import com.shizhang.ledger.domain.runningScore
import com.shizhang.ledger.domain.secToClock
import com.shizhang.ledger.domain.signed
import com.shizhang.ledger.domain.stampInfo
import com.shizhang.ledger.generated.resources.Res
import com.shizhang.ledger.generated.resources.piao_ask
import com.shizhang.ledger.ui.AppViewModel
import com.shizhang.ledger.ui.components.BrandRow
import com.shizhang.ledger.ui.components.ScreenRoot
import com.shizhang.ledger.ui.components.StampLabelByInfo
import com.shizhang.ledger.ui.components.SvgPath
import com.shizhang.ledger.ui.components.TierIcon
import com.shizhang.ledger.ui.components.Txt
import com.shizhang.ledger.ui.components.bottomLine
import com.shizhang.ledger.ui.components.doubleStampBorder
import com.shizhang.ledger.ui.components.dottedUnderline
import com.shizhang.ledger.ui.components.hardShadow
import com.shizhang.ledger.ui.components.tap
import com.shizhang.ledger.ui.components.topDashed
import com.shizhang.ledger.ui.theme.C
import com.shizhang.ledger.ui.theme.LocalFonts
import org.jetbrains.compose.resources.painterResource

@Composable
fun TodayScreen(vm: AppViewModel) {
    val f = LocalFonts.current
    val data = vm.data
    // W15：整页只读分钟级时钟；秒级 nowMs 只在 RunClock 小 Composable 里读，避免整页每秒重组。
    val minuteMs = vm.minuteMs
    val net = vm.netAt(minuteMs)
    val dayKey = vm.activeDayKey
    val running = data.running
    val st = stampInfo(net)

    ScreenRoot {
        Column(Modifier.fillMaxSize()) {
            // top
            Row(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 20.dp).height(26.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BrandRow()
                // cut button (moon/pencil + label)
                val label = if (data.manualMode) "打票" else hmFromMin(data.bedMinutes)
                Row(
                    Modifier.clip(RoundedCornerShape(20.dp)).border(1.dp, C.line, RoundedCornerShape(20.dp))
                        .semantics { contentDescription = if (data.manualMode) "手动打票" else "睡点 ${hmFromMin(data.bedMinutes)}，点按手动打票" }
                        .tap { vm.manualClose() }.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TierIcon(if (data.manualMode) "pencil" else "moon", Color(0xFF4A4334), 12.dp)
                    Spacer(Modifier.width(5.dp))
                    Txt(label, f.mono600, 9.5.sp, Color(0xFF4A4334), lineHeight = 9.5.sp)
                }
            }
            // date row
            Row(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Txt("${dateFullLine(dayKey)} · ${dateNoLine(dayKey)}", f.mono400, 8.5.sp, C.muted, letterSpacing = 0.4.sp, lineHeight = 12.sp)
                Txt("本月 →", f.mono400, 8.5.sp, C.ink2, Modifier.dottedUnderline(Color(0xFFB5A88F)).tap { vm.openMonth() }, letterSpacing = 0.4.sp, lineHeight = 11.sp)
            }
            // net block
            Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Txt("今日净收益", f.sans500, 10.sp, C.muted, letterSpacing = 1.6.sp, lineHeight = 14.sp)
                    StampLabelByInfo(st)
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Txt(signed(net), f.mono800, 76.sp, if (net < 0) C.redDeep else C.ink, letterSpacing = (-4.5).sp, lineHeight = 76.sp)
                    Spacer(Modifier.width(5.dp))
                    Txt("分", f.sans500, 12.5.sp, C.muted, Modifier.padding(bottom = 8.dp))
                }
                SvgPath(
                    "M2 4.4C22 1.2 42 6.4 64 3.4S102 1.2 126 4.4", 128f, 7f,
                    Modifier.padding(top = 0.dp).width(128.dp).height(7.dp),
                    color = C.ochre.copy(alpha = 0.7f), stroke = 1.8f,
                )
                // play line
                val pl = playLine(net)
                val bigStyle = SpanStyle(fontFamily = f.mono800, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = if (pl.red) C.redDeep else C.ink)
                val playStr = buildAnnotatedString {
                    append(pl.before)
                    withStyle(bigStyle) { append(pl.big) }
                    append(pl.mid)
                    if (pl.big2 != null) withStyle(bigStyle) { append(pl.big2) }
                    append(pl.after)
                }
                Text(
                    playStr, Modifier.padding(top = 4.dp),
                    style = TextStyle(fontFamily = f.sans400, fontSize = 11.5.sp, lineHeight = 18.4.sp, color = C.ink2),
                )
                // next line
                val ni = nextInfo(net)
                Row(Modifier.padding(top = 6.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Txt(ni.text, f.sans400, 9.5.sp, C.muted, lineHeight = 13.3.sp)
                    if (net >= 0) {
                        Spacer(Modifier.width(10.dp))
                        Canvas(Modifier.weight(1f).height(5.dp)) {
                            val dash = 3.dp.toPx()
                            val gap = 3.dp.toPx()
                            var x = 0f
                            while (x < size.width) {
                                drawRect(Color(0xFFD8CBB3), Offset(x, 0f), Size(minOf(dash, size.width - x), size.height))
                                x += dash + gap
                            }
                            drawRect(C.ink, Offset(0f, 0f), Size(size.width * ni.pct / 100f, size.height))
                        }
                    }
                }
            }
            // perf
            Box(
                Modifier.padding(start = 22.dp, end = 22.dp, top = 13.dp, bottom = 11.dp).fillMaxWidth().height(1.5.dp)
                    .drawBehind {
                        drawLine(
                            Color(0x521B1712), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f),
                        )
                    },
            )
            // center card
            if (running != null) {
                RunCard(vm, running.tier, running.sub, running.startMs, net, minuteMs)
            } else {
                IdleCard(vm)
            }
            // ledger
            Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 11.dp).weight(1f)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Txt("今天的账", f.sans400, 10.sp, C.muted, letterSpacing = 1.2.sp, lineHeight = 14.sp)
                        Spacer(Modifier.width(4.dp))
                        val cnt = data.entries.size + (if (running != null) 1 else 0)
                        Txt("$cnt 笔", f.mono400, 8.5.sp, Color(0xFF9A8E77), lineHeight = 11.sp)
                    }
                    Txt("＋ 补一笔", f.sans400, 9.5.sp, Color(0xFF5F5745), Modifier.dottedUnderline(Color(0xFF9E927C)).tap { vm.openBackfill() }, letterSpacing = 0.4.sp, lineHeight = 13.sp)
                }
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                    if (running != null) {
                        val rt = vm.catalog.byKey(running.tier)
                        val lm = runningMinutes(running.startMs, minuteMs)
                        val ls = runningScore(running.tier, lm, vm.catalog)
                        LiveRow(rt?.cn ?: "自定义", running.sub, lm, ls)
                    }
                    val list = data.entries.reversed()
                    for (e in list) {
                        EntryRow(e, vm.catalog.byKey(e.tier)) { vm.openEdit(e.id) }
                    }
                }
            }
            // footer
            Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp).padding(bottom = 18.dp)) {
                if (running != null) DoneButton("做完了", "下一件 →", alt = false) { vm.endOne() }
                else DoneButton("选一件", "开始 →", alt = true) { vm.openPick() }
            }
        }
    }
}

@Composable
private fun RunCard(vm: AppViewModel, tierKey: String, sub: String, startMs: Long, net: Int, minuteMs: Long) {
    val f = LocalFonts.current
    val tier = vm.catalog.byKey(tierKey)
    val color = tier?.let { Color(it.color) } ?: C.redDeep
    val shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp)
    Box(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().rotate(-0.7f)
            .hardShadow(Color(0x241B1712), shape, 3.dp, 3.5.dp)
            .clip(shape).background(C.paper2)
            .drawBehind { drawRect(color, Offset(0f, 0f), Size(8.dp.toPx(), size.height)) },
    ) {
        Column(Modifier.padding(start = 20.dp, end = 15.dp, top = 11.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(color))
                Spacer(Modifier.width(6.dp))
                Txt("${tier?.cn ?: "自定义"} · $sub", f.sans700, 12.sp, C.ink, letterSpacing = 0.4.sp, lineHeight = 15.6.sp, modifier = Modifier.weight(1f), maxLines = 1)
                Txt(rateHour(tier?.rate ?: 0.0), f.mono600, 10.sp, color)
            }
            RunClock(vm, startMs)
            Txt(runHint(tierKey, net, vm.minutesOfDayAt(minuteMs), vm.catalog), f.sans400, 10.sp, Color(0xFF6F6551), lineHeight = 14.5.sp)
        }
        Box(
            Modifier.align(Alignment.BottomEnd).padding(end = 11.dp, bottom = 10.dp).rotate(-6f)
                .background(C.paper2.copy(alpha = 0.65f))
                .doubleStampBorder(color, 1.5.dp, 1.dp, 0.8.dp)
                .padding(horizontal = 4.dp, vertical = 2.dp),
        ) {
            Txt("计时中", f.sans900, 8.sp, color.copy(alpha = 0.86f), letterSpacing = 1.6.sp, lineHeight = 10.sp)
        }
    }
}

/** W15：秒表读秒每 1Hz 只重组这一小块文本；不再带着 RunCard / TODAY 整页一起重组。 */
@Composable
private fun RunClock(vm: AppViewModel, startMs: Long) {
    val f = LocalFonts.current
    val sec = ((vm.nowMs - startMs) / 1000L).coerceAtLeast(0L)
    Txt(secToClock(sec), f.mono800, 46.sp, C.ink, Modifier.padding(top = 1.dp, bottom = 2.dp), letterSpacing = (-1.5).sp, lineHeight = 53.sp)
}

@Composable
private fun IdleCard(vm: AppViewModel) {
    val f = LocalFonts.current
    val shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp)
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 2.dp).fillMaxWidth().rotate(-0.6f)
            .hardShadow(Color(0x211B1712), shape, 2.5.dp, 3.dp)
            .clip(shape).background(C.paper2)
            .padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(Res.drawable.piao_ask), null, Modifier.width(78.dp).rotate(3f), contentScale = ContentScale.Fit)
        Spacer(Modifier.width(12.dp))
        Column {
            Txt("票仔在等你", f.serif900, 18.sp, C.ink, lineHeight = 23.4.sp)
            Txt("接下来做什么？选一件就开始。", f.sans400, 11.sp, C.muted, Modifier.padding(top = 3.dp), lineHeight = 16.5.sp)
        }
    }
}

@Composable
private fun LiveRow(name: String, sub: String, min: Int, score: Int) {
    val f = LocalFonts.current
    Row(
        Modifier.fillMaxWidth().bottomLine(Color(0x1C1B1712)).padding(vertical = 6.5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(C.red))
        Spacer(Modifier.width(8.dp))
        Txt("$name · $sub", f.sans500, 11.5.sp, Color(0xFF2C281F), Modifier.weight(1f), maxLines = 1)
        Txt("${min}′", f.mono400, 10.sp, Color(0xFF5F5745), Modifier.width(36.dp), align = androidx.compose.ui.text.style.TextAlign.End)
        Txt(signed(score), f.mono600, 10.5.sp, scoreColor(score), Modifier.width(42.dp), align = androidx.compose.ui.text.style.TextAlign.End)
    }
}

private fun scoreColor(score: Int): Color = when {
    score > 0 -> C.green
    score < 0 -> C.redDeep
    else -> C.muted
}

@Composable
private fun EntryRow(e: Entry, tier: Category?, onClick: () -> Unit) {
    val f = LocalFonts.current
    Row(
        // W-07: 行高 ≥44dp 触控区（原 vertical 6.5dp → 29dp 行高，不达标）
        Modifier.fillMaxWidth().bottomLine(Color(0x1C1B1712)).tap(pressScale = 0.8f, onClick = onClick).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(RoundedCornerShape(1.dp)).background(tier?.let { Color(it.color) } ?: C.line))
        Spacer(Modifier.width(8.dp))
        Txt(
            "${tier?.cn ?: "自定义"} · ${e.sub}", f.sans500, 11.5.sp, Color(0xFF2C281F),
            Modifier.weight(1f), maxLines = 1,
        )
        Txt("${e.minutes}′", f.mono400, 10.sp, Color(0xFF5F5745), Modifier.width(36.dp), align = androidx.compose.ui.text.style.TextAlign.End)
        Txt(signed(e.score), f.mono600, 10.5.sp, scoreColor(e.score), Modifier.width(42.dp), align = androidx.compose.ui.text.style.TextAlign.End)
        Spacer(Modifier.width(8.dp))
        TierIcon("pencil", Color(0xFFA99C83), 11.dp)
    }
}

@Composable
private fun DoneButton(left: String, right: String, alt: Boolean, onClick: () -> Unit) {
    val f = LocalFonts.current
    val shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp)
    Row(
        Modifier.fillMaxWidth().height(58.dp).rotate(-0.45f)
            .hardShadow(if (alt) Color(0x661B1712) else Color(0xFF3A3226), shape, 0.dp, 3.dp)
            .clip(shape)
            .background(if (alt) Color.Transparent else C.ink)
            .then(if (alt) Modifier.border(1.5.dp, C.ink, shape) else Modifier)
            .tap(pressScale = 1.3f, onClick = onClick).padding(start = 21.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(left, f.serif900, 19.sp, if (alt) C.ink else C.paper, letterSpacing = 2.sp, lineHeight = 22.8.sp, modifier = Modifier.weight(1f))
        Box(
            Modifier.width(1.dp).height(30.dp).drawBehind {
                drawLine(
                    if (alt) Color(0x471B1712) else Color(0x6BFAF5E6), Offset(0.5f, 0f), Offset(0.5f, size.height), 1f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f),
                )
            },
        )
        Txt(right, f.sans400, 10.sp, if (alt) C.ink else C.paper, Modifier.padding(start = 14.dp), letterSpacing = 1.sp, lineHeight = 12.sp)
    }
}