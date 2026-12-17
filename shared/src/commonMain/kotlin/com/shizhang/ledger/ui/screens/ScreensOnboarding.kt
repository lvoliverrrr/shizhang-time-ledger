package com.shizhang.ledger.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shizhang.ledger.domain.hmFromMin
import com.shizhang.ledger.generated.resources.Res
import com.shizhang.ledger.generated.resources.piao_sleep
import com.shizhang.ledger.generated.resources.piao_stamp
import com.shizhang.ledger.ui.AppViewModel
import com.shizhang.ledger.ui.components.BrandRow
import com.shizhang.ledger.ui.components.DialClock
import com.shizhang.ledger.ui.components.Illustrations
import com.shizhang.ledger.ui.components.PrimaryButton
import com.shizhang.ledger.ui.components.ScreenRoot
import com.shizhang.ledger.ui.components.SparkIcon
import com.shizhang.ledger.ui.components.SvgArt
import com.shizhang.ledger.ui.components.SvgPath
import com.shizhang.ledger.ui.components.Tape
import com.shizhang.ledger.ui.components.TopBar
import com.shizhang.ledger.ui.components.Txt
import com.shizhang.ledger.ui.components.bottomDashed
import com.shizhang.ledger.ui.components.bottomLine
import com.shizhang.ledger.ui.components.dottedUnderline
import com.shizhang.ledger.ui.components.hardShadow
import com.shizhang.ledger.ui.components.tap
import com.shizhang.ledger.ui.components.topDashed
import com.shizhang.ledger.ui.theme.C
import com.shizhang.ledger.ui.theme.LocalFonts
import org.jetbrains.compose.resources.painterResource

private val PRESETS = listOf(23 * 60 + 30, 30, 90, 150) // 23:30 00:30 01:30 02:30

@Composable
fun Dial(manual: Boolean, bedMinutes: Int) {
    if (manual) {
        Box(
            Modifier.size(136.dp)
                .border(1.5.dp, Color(0xFF9B907A), RoundedCornerShape(topStartPercent = 47, topEndPercent = 53, bottomEndPercent = 50, bottomStartPercent = 50))
                .background(Color(0x8CFFFBF1)),
            contentAlignment = Alignment.Center,
        ) {
            Txt("随你", LocalFonts.current.serif900, 24.sp, Color(0xFF8F846E), letterSpacing = 4.sp, modifier = Modifier.padding(start = 4.dp))
        }
        return
    }
    Box(Modifier.size(136.dp)) {
        DialClock(bedMinutes, Modifier.fillMaxSize())
        Tape(width = 36.dp, height = 12.dp, modifier = Modifier.align(Alignment.TopCenter).offset(y = (-8).dp), rotation = -5f, alpha = 0.8f)
    }
}

@Composable
private fun AdjButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    val f = LocalFonts.current
    Box(
        Modifier.height(30.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.28f }
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 14.dp, bottomEnd = 15.dp, bottomStart = 14.dp))
            .border(1.5.dp, C.ink, RoundedCornerShape(topStart = 16.dp, topEnd = 14.dp, bottomEnd = 15.dp, bottomStart = 14.dp))
            .then(if (enabled) Modifier.tap(pressScale = 1.3f, onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp), // W-06: 原 12dp 在 360dp + 字号 1.3× 时“＋ 15 分”会被挤到折行并裁掉“分”
        contentAlignment = Alignment.Center,
    ) {
        Txt(text, f.mono600, 10.sp, C.ink, maxLines = 1)
    }
}

@Composable
fun Onb1Screen(vm: AppViewModel) {
    val f = LocalFonts.current
    val manual = vm.data.manualMode
    val bed = vm.data.bedMinutes
    ScreenRoot {
        Column(Modifier.fillMaxSize()) {
            TopBar(steps = 1)
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                // hero1
                Box(Modifier.fillMaxWidth().height(186.dp)) {
                    Txt(
                        "z z", f.serif600, 12.sp, Color(0xFFA0947B),
                        Modifier.align(Alignment.TopEnd).padding(end = 147.dp).rotate(-14f),
                        letterSpacing = 2.sp, lineHeight = 12.sp,
                    )
                    Column(Modifier.fillMaxWidth()) {
                        Txt("你一般\n几点睡？", f.serif900, 47.sp, C.ink, lineHeight = 53.1.sp, letterSpacing = (-1).sp)
                        Spacer(Modifier.height(12.dp))
                        Txt(
                            if (manual) "睡前按一下，我再打票。" else "到点，我把今天打成一张票。",
                            f.sans400, 12.sp, Color(0xFF6F6551), lineHeight = 19.2.sp, letterSpacing = 0.2.sp,
                        )
                    }
                    SvgPath(
                        "M2 6.4C24 1.8 44 8.6 66 5.2S104 2 128 6", 130f, 10f,
                        Modifier.align(Alignment.TopStart).offset(y = 106.dp).padding(start = 1.dp).width(130.dp).height(10.dp).rotate(-1f),
                        color = C.red.copy(alpha = 0.82f), stroke = 2f,
                    )
                    Image(
                        painterResource(Res.drawable.piao_sleep), null,
                        Modifier.align(Alignment.TopEnd).offset(x = 14.dp, y = (-22).dp).width(190.dp).rotate(4f),
                        contentScale = ContentScale.Fit,
                    )
                }
                // dial row
                Row(Modifier.padding(top = 8.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(136.dp)) { Dial(manual, bed) }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        if (manual) {
                            Txt("随你", f.serif900, 42.sp, Color(0xFF6F6551), letterSpacing = 5.sp, lineHeight = 50.sp, modifier = Modifier.padding(start = 2.dp))
                        } else {
                            Box(Modifier.rotate(-0.8f).bottomDashed(Color(0xFFB9AC93), 1.5.dp)) {
                                Txt(hmFromMin(bed), f.mono800, 57.sp, C.ink, letterSpacing = (-3.5).sp, lineHeight = 62.sp, modifier = Modifier.padding(bottom = 5.dp))
                            }
                        }
                        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AdjButton("− 15 分", enabled = !manual) { vm.onbBedMinus() }
                            AdjButton("＋ 15 分", enabled = !manual) { vm.onbBedPlus() }
                        }
                    }
                }
                // presets
                val presetShape = RoundedCornerShape(2.dp)
                Row(
                    Modifier.padding(top = 19.dp, start = 2.dp, end = 2.dp).fillMaxWidth()
                        .rotate(-0.9f)
                        .hardShadow(Color(0x1F1B1712), presetShape, 3.dp, 3.dp)
                        .clip(presetShape).background(C.paper2)
                        .border(1.2.dp, C.ink, presetShape)
                        .padding(horizontal = 5.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PRESETS.forEachIndexed { i, m ->
                        val on = !manual && m == ((bed % 1440) + 1440) % 1440
                        Box(
                            Modifier.weight(1f).height(34.dp)
                                .then(
                                    if (on) Modifier.rotate(-2f).graphicsLayer { scaleX = 0.96f; scaleY = 0.96f; alpha = 1f }
                                        .clip(RoundedCornerShape(2.dp)).background(C.ink)
                                    else Modifier,
                                )
                                .then(if (!manual) Modifier.tap { vm.onbBedSet(m) } else Modifier.graphicsLayer { alpha = if (manual) 0.3f else 1f }),
                            contentAlignment = Alignment.Center,
                        ) {
                            Txt(
                                hmFromMin(m), if (on) f.mono600 else f.mono400, 10.5.sp,
                                if (on) C.paper else Color(0xFF5F5745),
                            )
                            if (i < PRESETS.size - 1 && !on) {
                                Canvas(Modifier.align(Alignment.CenterEnd).width(1.dp).height(34.dp)) {
                                    drawLine(
                                        Color(0x3D1B1712), Offset(0.5f, 0f), Offset(0.5f, size.height), 1f,
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f),
                                    )
                                }
                            }
                        }
                    }
                }
                // quiet link
                Box(Modifier.fillMaxWidth().padding(top = 14.dp), contentAlignment = Alignment.Center) {
                    Txt(
                        if (manual) "还是定个固定时间" else "我睡得不太固定",
                        f.sans400, 10.sp, C.muted,
                        Modifier.rotate(-0.5f).dottedUnderline(Color(0xFF8F846E)).tap { vm.onbToggleManual() },
                        letterSpacing = 0.4.sp, lineHeight = 14.sp,
                    )
                }
                if (manual) {
                    Txt(
                        "今天几点收，你说了算。", f.sans400, 10.sp, C.muted,
                        Modifier.padding(top = 11.dp).fillMaxWidth(), align = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
            Box(Modifier.padding(horizontal = 20.dp).padding(bottom = 22.dp)) {
                PrimaryButton("下一步") { vm.onb1Next() }
            }
        }
    }
}

@Composable
fun Onb2Screen(vm: AppViewModel) {
    val f = LocalFonts.current
    ScreenRoot {
        Column(Modifier.fillMaxSize()) {
            TopBar(steps = 2)
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth()) {
                        Txt("一天，\n一张票。", f.serif900, 47.sp, C.ink, lineHeight = 53.1.sp, letterSpacing = (-1).sp)
                        Spacer(Modifier.height(12.dp))
                        Txt("睡前盖个章，今天就算数。", f.sans400, 12.sp, Color(0xFF6F6551), lineHeight = 19.2.sp)
                    }
                    SvgPath(
                        "M2 6C22 2 38 8.4 58 5.2S94 2.2 116 5.8", 118f, 10f,
                        Modifier.offset(y = 104.dp).padding(start = 1.dp).width(118.dp).height(10.dp).rotate(-1f),
                        color = C.ochre.copy(alpha = 0.82f), stroke = 2f,
                    )
                }
                // ticket-stage
                Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(346.dp)) {
                    // back paper
                    Box(
                        Modifier.align(Alignment.TopStart).offset(x = 52.dp, y = 26.dp).width(232.dp).height(262.dp)
                            .rotate(4f).clip(RoundedCornerShape(2.dp)).background(Color(0xFFEDE2CC))
                            .border(1.dp, Color(0x381B1712), RoundedCornerShape(2.dp)),
                    )
                    // mini ticket
                    val ticketShape = RoundedCornerShape(2.dp)
                    Column(
                        Modifier.align(Alignment.TopStart).offset(x = 38.dp, y = 24.dp).width(232.dp)
                            .rotate(-2.8f)
                            .hardShadow(Color(0x211B1712), ticketShape, 6.dp, 7.dp)
                            .clip(ticketShape).background(C.paper2)
                            .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 14.dp),
                    ) {
                        Txt("时账", f.serif900, 20.sp, C.ink, modifier = Modifier.fillMaxWidth().padding(start = 6.dp), align = androidx.compose.ui.text.style.TextAlign.Center, letterSpacing = 6.sp, lineHeight = 24.sp)
                        Txt("12.16 · NO.350", f.mono400, 8.5.sp, C.muted, modifier = Modifier.fillMaxWidth().padding(top = 4.dp), align = androidx.compose.ui.text.style.TextAlign.Center, letterSpacing = 0.8.sp, lineHeight = 12.sp)
                        Box(Modifier.fillMaxWidth().padding(top = 11.dp, bottom = 8.dp).topDashed(Color(0xFF9B917C)))
                        MiniRow("上课", "60′", "+60", C.green)
                        MiniRow("3A", "60′", "−60", C.redDeep)
                        Box(Modifier.fillMaxWidth().padding(top = 11.dp, bottom = 4.dp).topDashed(Color(0xFF9B917C)))
                        Row(Modifier.padding(top = 7.dp), verticalAlignment = Alignment.Bottom) {
                            Txt("今天", f.sans400, 9.sp, C.muted, letterSpacing = 1.4.sp, modifier = Modifier.padding(bottom = 3.dp))
                            Spacer(Modifier.width(5.dp))
                            Txt("0", f.mono800, 34.sp, C.ink, letterSpacing = (-1.5).sp, lineHeight = 34.sp)
                            Spacer(Modifier.width(5.dp))
                            Txt("分", f.sans400, 9.sp, C.muted, modifier = Modifier.padding(bottom = 3.dp))
                        }
                        SvgArt(112f, 40f, Illustrations.miniScale, Modifier.padding(top = 4.dp).width(104.dp).height(38.dp))
                        Box(Modifier.fillMaxWidth().height(8.dp))
                    }
                    // stamp on ticket
                    Box(
                        Modifier.align(Alignment.TopStart).offset(x = 168.dp, y = 218.dp).rotate(-7f)
                            .background(Color(0xD1FFFBF1))
                            .border(2.5.dp, C.green, RoundedCornerShape(3.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                    ) {
                        Txt("收支平衡", f.sans900, 10.sp, C.green, letterSpacing = 2.sp, lineHeight = 12.sp)
                    }
                    Tape(width = 70.dp, height = 21.dp, modifier = Modifier.align(Alignment.TopStart).offset(x = 38.dp + 81.dp, y = 12.dp), rotation = 1.5f, alpha = 0.8f)
                    Image(
                        painterResource(Res.drawable.piao_stamp), null,
                        Modifier.align(Alignment.BottomEnd).offset(x = 12.dp, y = 14.dp).width(190.dp).rotate(-3.5f),
                        contentScale = ContentScale.Fit,
                    )
                    SparkIcon(C.red.copy(alpha = 0.8f), 32.dp, Modifier.align(Alignment.BottomStart).offset(x = 16.dp, y = (-38).dp).rotate(-12f))
                }
            }
            Box(Modifier.padding(horizontal = 20.dp).padding(bottom = 22.dp)) {
                PrimaryButton("下一步") { vm.onb2Next() }
            }
        }
    }
}

@Composable
private fun MiniRow(name: String, min: String, score: String, scoreColor: Color) {
    val f = LocalFonts.current
    Row(Modifier.fillMaxWidth().padding(vertical = 0.dp), verticalAlignment = Alignment.Bottom) {
        Txt(name, f.mono400, 10.5.sp, Color(0xFF2C281F), lineHeight = 20.sp)
        Box(Modifier.weight(1f).padding(horizontal = 6.dp).padding(bottom = 5.dp).height(1.dp).topDashed(Color(0xFFA79C86)))
        Txt(min, f.mono400, 10.5.sp, Color(0xFF2C281F), lineHeight = 20.sp)
        Spacer(Modifier.width(6.dp))
        Txt(score, f.mono800, 10.5.sp, scoreColor, lineHeight = 20.sp)
    }
}