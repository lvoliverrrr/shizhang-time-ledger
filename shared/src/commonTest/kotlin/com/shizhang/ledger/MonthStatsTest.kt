package com.shizhang.ledger

import com.shizhang.ledger.domain.CellType
import com.shizhang.ledger.domain.MonthStats
import com.shizhang.ledger.domain.chartPoints
import com.shizhang.ledger.domain.computeMonthStats
import com.shizhang.ledger.domain.dayKeyOf
import com.shizhang.ledger.domain.eggHero
import com.shizhang.ledger.domain.monthNameCn
import com.shizhang.ledger.domain.monthVerdict
import com.shizhang.ledger.domain.monthWord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun history(vararg pairs: Pair<Int, Int>): Map<String, Int> =
    pairs.associate { (d, v) -> dayKeyOf(2026, 12, d) to v }

class MonthStatsTest {

    @Test fun december2026StartsWithOneGhostCell() {
        // 2026-12-01 是周二 → 周一开头时前面 1 个 ghost
        val md = computeMonthStats(2026, 12, 16, history(1 to 10), 0)
        assertEquals(CellType.GHOST, md.cells.first().type)
        assertEquals(CellType.RECORDED, md.cells[1].type)
        assertEquals(1, md.cells[1].day)
    }

    @Test fun daysInMonthHandlesLeapYear() {
        assertEquals(31, computeMonthStats(2026, 12, 1, emptyMap(), 0).daysInMonth)
        assertEquals(28, computeMonthStats(2026, 2, 1, emptyMap(), 0).daysInMonth)
        assertEquals(29, computeMonthStats(2028, 2, 1, emptyMap(), 0).daysInMonth)
    }

    @Test fun futureCellsAfterToday() {
        val md = computeMonthStats(2026, 12, 16, history(1 to 10), 0)
        val d17 = md.cells.first { it.day == 17 && it.type != CellType.GHOST }
        assertEquals(CellType.FUTURE, d17.type)
        assertEquals(CellType.FUTURE, md.cells.last { it.day == 31 }.type)
    }

    @Test fun blankDaysBeforeTodayWithoutHistory() {
        val md = computeMonthStats(2026, 12, 16, history(1 to 10, 5 to 30), 0)
        val d2 = md.cells.first { it.day == 2 && it.type != CellType.GHOST }
        assertEquals(CellType.BLANK, d2.type)
        // 16 天里已记 2 天（1、5）+ 今天 → 空白 13 天
        assertEquals(13, md.blanks)
    }

    @Test fun recordedCellsCarryValues() {
        val md = computeMonthStats(2026, 12, 16, history(1 to 10, 3 to -20), 0)
        assertEquals(10, md.cells.first { it.day == 1 }.value)
        assertEquals(-20, md.cells.first { it.day == 3 }.value)
    }

    @Test fun todayCellAlwaysPresentEvenWithZero() {
        val md = computeMonthStats(2026, 12, 16, emptyMap(), 0)
        val today = md.cells.first { it.type == CellType.TODAY }
        assertEquals(16, today.day)
        assertEquals(0, today.value)
    }

    @Test fun todayValueIsCurrentNet() {
        val md = computeMonthStats(2026, 12, 16, emptyMap(), 53)
        assertEquals(53, md.cells.first { it.type == CellType.TODAY }.value)
        assertEquals(53, md.total)
    }

    @Test fun totalAndCountIncludeToday() {
        val md = computeMonthStats(2026, 12, 16, history(1 to 120, 2 to -20, 3 to 0), 50)
        assertEquals(150, md.total)
        assertEquals(4, md.count)
    }

    @Test fun bestAndWorstWithDays() {
        val md = computeMonthStats(2026, 12, 16, history(1 to 120, 2 to -70, 3 to 40), 50)
        assertEquals(120, md.best)
        assertEquals(1, md.bestDay)
        assertEquals(-70, md.worst)
        assertEquals(2, md.worstDay)
    }

    @Test fun bestWorstIncludeToday() {
        val md = computeMonthStats(2026, 12, 16, history(1 to 10), 200)
        assertEquals(200, md.best)
        assertEquals(16, md.bestDay)
        assertEquals(10, md.worst)
        assertEquals(1, md.worstDay)
    }

    @Test fun posNegZeroDayCounts() {
        val md = computeMonthStats(2026, 12, 16, history(1 to 120, 2 to -20, 3 to 0, 4 to 5, 5 to -1), 0)
        assertEquals(2, md.posDays)
        assertEquals(2, md.negDays)
        assertEquals(2, md.zeroDays)
    }

    @Test fun emptyHistoryMinimumVerdictInputs() {
        val md = computeMonthStats(2026, 12, 16, emptyMap(), 0)
        assertEquals(1, md.count) // 今天仍在账
        assertEquals(15, md.blanks)
    }

    @Test fun verdictEmptyMonth() {
        val md = computeMonthStats(2026, 12, 16, emptyMap(), 0).copy(count = 0, blanks = 30, zeroDays = 0)
        val v = monthVerdict(md)
        assertEquals("空白掌柜", v.title)
        assertEquals("一张白纸，也是开始。", v.closing)
        assertEquals("30 天留白。", v.tally)
    }

    @Test fun verdictTimeTycoon() {
        val md = computeMonthStats(2026, 12, 16, history(1 to 700, 2 to 100), 50)
        val v = monthVerdict(md)
        assertEquals("时间掌柜", v.title)
        assertEquals("这个月，时间站在你这边。", v.closing)
        assertEquals("3 次赚，13 天留白。", v.tally)
    }

    @Test fun verdictStableEarner() {
        val md = computeMonthStats(2026, 12, 16, history(1 to 200, 2 to 100), 0)
        assertEquals("稳中带赚", monthVerdict(md).title)
    }

    @Test fun verdictSmallSurplus() {
        val md = computeMonthStats(2026, 12, 16, history(1 to 100), 20)
        val v = monthVerdict(md)
        assertEquals("小有结余", v.title)
        assertEquals("2 次赚，14 天留白。", v.tally)
    }

    @Test fun verdictEarnAndSpend() {
        // posDays 2 > negDays 1，但 total < 0
        val md = computeMonthStats(2026, 12, 16, history(1 to 10, 2 to 10, 3 to -500), 0)
        val v = monthVerdict(md)
        assertEquals("会赚也敢花", v.title)
        assertEquals("次数赢了，总额还欠着——下月收着点。", v.closing)
        assertEquals("2 次赚，1 次欠，1 次打平，12 天留白。", v.tally)
    }

    @Test fun verdictBalanced() {
        val md = computeMonthStats(2026, 12, 16, history(1 to 10, 2 to -10), 0)
        val v = monthVerdict(md)
        assertEquals("平账先生", v.title)
        assertEquals("不偏不倚，日子过得挺匀。", v.closing)
    }

    @Test fun verdictFightNextMonth() {
        val md = computeMonthStats(2026, 12, 16, history(1 to 10, 2 to -50, 3 to -40), 0)
        val v = monthVerdict(md)
        assertEquals("下月再战", v.title)
        assertEquals("欠的次数多了点，好在都记下来了。", v.closing)
        assertEquals("1 次赚，2 次欠，1 次打平，12 天留白。", v.tally)
    }

    @Test fun monthWordBranches() {
        assertEquals("这个月，\n净赚 +1123 分钟。" to "折合 18 小时 43 分。", monthWord(1123))
        assertEquals("这个月，\n欠下 90 分钟。" to "下个月慢慢还，不急。", monthWord(-90))
        assertEquals("这个月，\n刚好打平。" to "没赚也没欠，下个月从第一件开始。", monthWord(0))
        assertEquals("这个月，\n净赚 +60 分钟。" to "折合 1 小时 0 分。", monthWord(60))
    }

    @Test fun eggHeroBranches() {
        val pos = eggHero(1123)
        assertEquals("本月净赚 ", pos.before)
        assertEquals("+1123", pos.number)
        assertTrue(pos.after1.startsWith(" 分，"))
        assertFalse(pos.negative)
        val neg = eggHero(-90)
        assertEquals("本月欠下 ", neg.before)
        assertEquals("−90", neg.number)
        assertTrue(neg.negative)
        val zero = eggHero(0)
        assertEquals("0", zero.number)
        assertTrue(zero.after1.contains("不赚也不欠"))
    }

    @Test fun chartPointsSkipBlanksAndGhosts() {
        val md = computeMonthStats(2026, 12, 16, history(1 to 120, 3 to -20), 50)
        val pts = chartPoints(md)
        assertEquals(listOf(1, 3, 16), pts.map { it.day })
        assertEquals(listOf(120, -20, 50), pts.map { it.value })
        assertEquals(listOf(false, false, true), pts.map { it.today })
    }

    @Test fun chartPointsEmptyWhenNoRecordsBeforeToday() {
        val md = computeMonthStats(2026, 12, 16, emptyMap(), 0)
        assertEquals(listOf(16), chartPoints(md).map { it.day })
    }

    @Test fun monthNameCnAllTwelve() {
        assertEquals("一月", monthNameCn(1))
        assertEquals("十二月", monthNameCn(12))
        assertEquals("八月", monthNameCn(8))
    }

    @Test fun bestNullWhenNoRecordedAndTodayMissing() {
        val md = computeMonthStats(2026, 12, 16, emptyMap(), 0)
        // 今天总在账，所以最佳是 0 分（今天）
        assertEquals(0, md.best)
        assertEquals(16, md.bestDay)
        val synthetic = MonthStats(
            year = 2026, month = 12, todayDay = 16, daysInMonth = 31, cells = emptyList(),
            total = 0, count = 0, blanks = 0, best = null, worst = null, bestDay = null, worstDay = null,
            posDays = 0, negDays = 0, zeroDays = 0,
        )
        assertNull(synthetic.best)
    }
}