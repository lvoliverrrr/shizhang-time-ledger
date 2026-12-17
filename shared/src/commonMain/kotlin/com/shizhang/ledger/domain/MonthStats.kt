package com.shizhang.ledger.domain

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus

enum class CellType { GHOST, FUTURE, BLANK, RECORDED, TODAY }

data class CalCell(val type: CellType, val day: Int = 0, val value: Int = 0)

data class MonthStats(
    val year: Int,
    val month: Int,
    val todayDay: Int,
    val daysInMonth: Int,
    val cells: List<CalCell>,
    val total: Int,
    val count: Int,
    val blanks: Int,
    val best: Int?,
    val worst: Int?,
    val bestDay: Int?,
    val worstDay: Int?,
    val posDays: Int,
    val negDays: Int,
    val zeroDays: Int,
)

private val MONTH_CN = listOf("一", "二", "三", "四", "五", "六", "七", "八", "九", "十", "十一", "十二")

fun monthNameCn(month: Int): String = MONTH_CN[(month - 1).coerceIn(0, 11)] + "月"

fun dayKeyOf(year: Int, month: Int, day: Int): String = "${year.toString().padStart(4, '0')}-${pad2(month)}-${pad2(day)}"

fun computeMonthStats(
    year: Int,
    month: Int,
    todayDay: Int,
    history: Map<String, Int>,
    todayNet: Int,
): MonthStats {
    val first = LocalDate(year, month, 1)
    val daysInMonth = first.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY).dayOfMonth
    val firstOffset = first.dayOfWeek.isoDayNumber - 1 // 周一开头
    val cells = ArrayList<CalCell>(42)
    var total = 0
    var count = 0
    var blanks = 0
    var best: Int? = null
    var worst: Int? = null
    var bestDay: Int? = null
    var worstDay: Int? = null
    var posDays = 0
    var negDays = 0
    var zeroDays = 0

    fun tally(v: Int, day: Int) {
        total += v
        count += 1
        if (v > 0) posDays += 1 else if (v < 0) negDays += 1 else zeroDays += 1
        if (best == null || v > best!!) { best = v; bestDay = day }
        if (worst == null || v < worst!!) { worst = v; worstDay = day }
    }

    repeat(firstOffset) { cells.add(CalCell(CellType.GHOST)) }
    for (day in 1..daysInMonth) {
        when {
            day == todayDay -> {
                cells.add(CalCell(CellType.TODAY, day, todayNet))
                tally(todayNet, day)
            }
            day < todayDay -> {
                val key = dayKeyOf(year, month, day)
                if (history.containsKey(key)) {
                    val hv = history[key] ?: 0
                    cells.add(CalCell(CellType.RECORDED, day, hv))
                    tally(hv, day)
                } else {
                    cells.add(CalCell(CellType.BLANK, day))
                    blanks += 1
                }
            }
            else -> cells.add(CalCell(CellType.FUTURE, day))
        }
    }
    return MonthStats(
        year = year, month = month, todayDay = todayDay, daysInMonth = daysInMonth,
        cells = cells, total = total, count = count, blanks = blanks,
        best = best, worst = worst, bestDay = bestDay, worstDay = worstDay,
        posDays = posDays, negDays = negDays, zeroDays = zeroDays,
    )
}

data class MonthVerdict(val title: String, val tally: String, val closing: String)

fun monthVerdict(md: MonthStats): MonthVerdict {
    val bits = ArrayList<String>()
    if (md.posDays > 0) bits.add("${md.posDays} 次赚")
    if (md.negDays > 0) bits.add("${md.negDays} 次欠")
    if (md.zeroDays > 0) bits.add("${md.zeroDays} 次打平")
    if (md.blanks > 0) bits.add("${md.blanks} 天留白")
    val tally = if (bits.isNotEmpty()) bits.joinToString("，") + "。" else "这个月还没有入账。"
    val title: String
    val closing: String
    when {
        md.count == 0 -> { title = "空白掌柜"; closing = "一张白纸，也是开始。" }
        md.posDays > md.negDays && md.total >= 0 -> {
            title = when {
                md.total >= 600 -> "时间掌柜"
                md.total >= 180 -> "稳中带赚"
                else -> "小有结余"
            }
            closing = "这个月，时间站在你这边。"
        }
        md.posDays > md.negDays && md.total < 0 -> { title = "会赚也敢花"; closing = "次数赢了，总额还欠着——下月收着点。" }
        md.posDays == md.negDays -> { title = "平账先生"; closing = "不偏不倚，日子过得挺匀。" }
        else -> { title = "下月再战"; closing = "欠的次数多了点，好在都记下来了。" }
    }
    return MonthVerdict(title, tally, closing)
}

/** 月账本文案：主句与副句。 */
fun monthWord(total: Int): Pair<String, String> {
    val absT = kotlin.math.abs(total)
    val hrs = absT / 60
    val mins = absT % 60
    return when {
        total > 0 -> "这个月，\n净赚 +$absT 分钟。" to "折合 $hrs 小时 $mins 分。"
        total < 0 -> "这个月，\n欠下 $absT 分钟。" to "下个月慢慢还，不急。"
        else -> "这个月，\n刚好打平。" to "没赚也没欠，下个月从第一件开始。"
    }
}

/** 月票主文案拆段（供富文本样式）。 */
data class EggHero(val before: String, val number: String, val after1: String, val after2: String, val negative: Boolean)

fun eggHero(total: Int): EggHero {
    val absT = kotlin.math.abs(total)
    val hrs = absT / 60
    val mins = absT % 60
    return when {
        total > 0 -> EggHero("本月净赚 ", "+$absT", " 分，\n折合 $hrs 小时 $mins 分。", "", false)
        total < 0 -> EggHero("本月欠下 ", "−$absT", " 分，\n折合 $hrs 小时 $mins 分。", "", true)
        else -> EggHero("本月打平，", "0", " 分，\n不赚也不欠。", "", false)
    }
}

/** 月票折线数据点（有记录的日子 which consecutive days are connected）。 */
data class ChartPoint(val day: Int, val value: Int, val today: Boolean)

fun chartPoints(md: MonthStats): List<ChartPoint> = md.cells
    .filter { it.type == CellType.RECORDED || it.type == CellType.TODAY }
    .map { ChartPoint(it.day, it.value, it.type == CellType.TODAY) }