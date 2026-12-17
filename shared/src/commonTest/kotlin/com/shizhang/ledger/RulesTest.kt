package com.shizhang.ledger

import com.shizhang.ledger.data.DaySummary
import com.shizhang.ledger.data.Entry
import com.shizhang.ledger.data.ReceiptRow
import com.shizhang.ledger.domain.PlayLine
import com.shizhang.ledger.domain.StampClass
import com.shizhang.ledger.domain.Tier
import com.shizhang.ledger.domain.buildReceiptRows
import com.shizhang.ledger.domain.buildSummary
import com.shizhang.ledger.domain.doneLine
import com.shizhang.ledger.domain.entriesScore
import com.shizhang.ledger.domain.hmFromMin
import com.shizhang.ledger.domain.judgeText
import com.shizhang.ledger.domain.jsRound
import com.shizhang.ledger.domain.netNow
import com.shizhang.ledger.domain.nextInfo
import com.shizhang.ledger.domain.pad2
import com.shizhang.ledger.domain.pad3
import com.shizhang.ledger.domain.playLine
import com.shizhang.ledger.domain.rateHour
import com.shizhang.ledger.domain.receiptBudget
import com.shizhang.ledger.domain.runHint
import com.shizhang.ledger.domain.runningMinutes
import com.shizhang.ledger.domain.runningScore
import com.shizhang.ledger.domain.scaleSides
import com.shizhang.ledger.domain.scoreOf
import com.shizhang.ledger.domain.secToClock
import com.shizhang.ledger.domain.signed
import com.shizhang.ledger.domain.stampInfo
import com.shizhang.ledger.domain.tierTotals
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private fun e(id: Long, tier: Tier, minutes: Int, score: Int = scoreOf(minutes, tier)) =
    Entry(id, "2026-12-16", tier.key, tier.defaultSub, minutes, score, 0, 0, 0)

class RulesTest {

    @Test fun scoreMainWholeMinutes() = assertEquals(90, scoreOf(90, Tier.MAIN))

    @Test fun scoreInvestHalfRoundsUp() = assertEquals(8, scoreOf(15, Tier.INVEST)) // 7.5 → 8

    @Test fun scoreInvestFiveMinutes() = assertEquals(3, scoreOf(5, Tier.INVEST)) // 2.5 → 3

    @Test fun scoreCreateNegativeHalfRoundsTowardPositiveInf() = assertEquals(-7, scoreOf(15, Tier.CREATE)) // -7.5 → -7

    @Test fun scoreFunOneMinute() = assertEquals(-1, scoreOf(1, Tier.FUN))

    @Test fun scoreLifeAlwaysZero() {
        assertEquals(0, scoreOf(1, Tier.LIFE))
        assertEquals(0, scoreOf(600, Tier.LIFE))
    }

    @Test fun scoreZeroMinutesIsZero() = assertEquals(0, scoreOf(0, Tier.MAIN))

    @Test fun jsRoundMatchesJsMathRound() {
        assertEquals(0, jsRound(0.4))
        assertEquals(1, jsRound(0.5))
        assertEquals(0, jsRound(0.4999))
        assertEquals(1, jsRound(0.5001))
        assertEquals(0, jsRound(-0.5)) // -0.5 → floor(0.0) = 0
        assertEquals(-1, jsRound(-1.5))
    }

    @Test fun signedFormatsPositiveZeroNegative() {
        assertEquals("+5", signed(5))
        assertEquals("0", signed(0))
        assertEquals("−5", signed(-5))
        assertEquals("−1", signed(-1))
    }

    @Test fun pad2AndPad3() {
        assertEquals("00", pad2(0))
        assertEquals("07", pad2(7))
        assertEquals("12", pad2(12))
        assertEquals("000", pad3(0))
        assertEquals("005", pad3(5))
        assertEquals("042", pad3(42))
        assertEquals("350", pad3(350))
    }

    @Test fun hmFromMinWrapsAndPads() {
        assertEquals("00:00", hmFromMin(0))
        assertEquals("00:05", hmFromMin(5))
        assertEquals("01:30", hmFromMin(90))
        assertEquals("00:00", hmFromMin(1440))
        assertEquals("01:30", hmFromMin(1530))
        assertEquals("23:45", hmFromMin(-15))
    }

    @Test fun secToClockFormatsAndClampsNegative() {
        assertEquals("00:00:00", secToClock(-5))
        assertEquals("00:00:59", secToClock(59))
        assertEquals("01:01:01", secToClock(3661))
        assertEquals("10:00:00", secToClock(36000))
    }

    @Test fun runningMinutesUnderOneMinuteIsZero() {
        assertEquals(0, runningMinutes(1000, 1000 + 59_999))
        assertEquals(1, runningMinutes(1000, 1000 + 60_000))
        assertEquals(1, runningMinutes(1000, 1000 + 119_999))
        assertEquals(2, runningMinutes(1000, 1000 + 120_000))
    }

    @Test fun runningMinutesNegativeElapsedIsZero() = assertEquals(0, runningMinutes(10_000, 5_000))

    @Test fun runningScoreUnknownTierIsZero() = assertEquals(0, runningScore(null, 30))

    @Test fun netNowAddsLiveRunningScore() {
        val entries = listOf(e(1, Tier.MAIN, 60), e(2, Tier.FUN, 20))
        // 60 - 20 = 40, 正在娱乐 10 分钟 → -10
        assertEquals(30, netNow(entries, "fun", 0, 10 * 60_000L))
    }

    @Test fun netNowWithoutRunningIgnoresStart() {
        val entries = listOf(e(1, Tier.INVEST, 30))
        assertEquals(15, netNow(entries, null, null, 999_999))
    }

    @Test fun stampInfoBoundaries() {
        assertEquals("时间富翁", stampInfo(180).title)
        assertEquals(StampClass.UP, stampInfo(180).cls)
        assertEquals("今日盈余", stampInfo(179).title)
        assertEquals("今日盈余", stampInfo(60).title)
        assertEquals("收支平衡", stampInfo(59).title)
        assertEquals(StampClass.NEUTRAL, stampInfo(59).cls)
        assertEquals("收支平衡", stampInfo(-59).title)
        assertEquals("今日赤字", stampInfo(-60).title)
        assertEquals(StampClass.NEG, stampInfo(-60).cls)
        assertEquals("今日赤字", stampInfo(-179).title)
        assertEquals("时间负翁", stampInfo(-180).title)
        assertEquals(StampClass.NEG, stampInfo(-180).cls)
    }

    @Test fun tierTotalsAggregatesPerTier() {
        val t = tierTotals(listOf(e(1, Tier.MAIN, 30), e(2, Tier.MAIN, 45), e(3, Tier.FUN, 20)))
        assertEquals(75, t["main"]!!.min)
        assertEquals(75, t["main"]!!.score)
        assertEquals(2, t["main"]!!.count)
        assertEquals(-20, t["fun"]!!.score)
        assertEquals(0, t["invest"]!!.count)
        assertEquals(0, t["life"]!!.min)
    }

    @Test fun rateHourLabels() {
        assertEquals("+60 / 时", rateHour(1.0))
        assertEquals("+30 / 时", rateHour(0.5))
        assertEquals("0 分", rateHour(0.0))
        assertEquals("−30 / 时", rateHour(-0.5))
        assertEquals("−60 / 时", rateHour(-1.0))
    }

    @Test fun runHintLife() = assertEquals("不记分，慢慢来", runHint("life", 50, 600))

    @Test fun runHintPositiveRate() {
        assertEquals("每小时 +60 分", runHint("main", 50, 600))
        assertEquals("每小时 +30 分", runHint("invest", 50, 600))
    }

    @Test fun runHintFunPositiveNetShowsClock() {
        // net=30, fun rate -1 → 还能玩 30 分钟；22:47 + 30 → 23:17
        assertEquals("还能玩到 23:17", runHint("fun", 30, 22 * 60 + 47))
        // 跨午夜：23:50 + 30 → 00:20
        assertEquals("还能玩到 00:20", runHint("fun", 30, 23 * 60 + 50))
    }

    @Test fun runHintCreatePositiveNetShowsMinutes() {
        // net=30, create rate -0.5 → floor(30/0.5)=60
        assertEquals("还能做 60 分钟", runHint("create", 30, 600))
    }

    @Test fun runHintZeroNetWarns() {
        assertEquals("再继续就透支了", runHint("fun", 0, 600))
        assertEquals("再继续就透支了", runHint("create", 0, 600))
    }

    @Test fun runHintNegativeNet() = assertEquals("已透支 12 分 · 回正需 12 分钟正事", runHint("fun", -12, 600))

    @Test fun nextInfoNegative() {
        val n = nextInfo(-30)
        assertEquals("回正：30 分钟正事，或 60 分钟成长", n.text)
        assertEquals(0f, n.pct)
        assertTrue(n.negative)
    }

    @Test fun nextInfoPositive() {
        val n = nextInfo(65)
        assertEquals("再赚 55 分，解锁 2 小时 3A", n.text)
        assertEquals(65f / 120f * 100f, n.pct)
        assertFalse(n.negative)
    }

    @Test fun nextInfoAtExactHourTarget() {
        val n = nextInfo(120)
        assertEquals("再赚 60 分，解锁 3 小时 3A", n.text)
        assertEquals(120f / 180f * 100f, n.pct)
    }

    @Test fun playLinePositive() {
        assertEquals(PlayLine("还能玩 ", "65", " 分钟 3A，或 ", "130", " 分钟兴趣", false), playLine(65))
    }

    @Test fun playLineNegative() {
        assertEquals(PlayLine("还能玩 ", "0", " 分钟 · 已透支 ", "12", " 分", true), playLine(-12))
    }

    @Test fun doneLineAllTiers() {
        assertEquals("玩就玩了。接下来呢？", doneLine("fun"))
        assertEquals("收好了。下一件？", doneLine("main"))
        assertEquals("又攒了一点。接下来呢？", doneLine("invest"))
        assertEquals("身体记住了。接下来呢？", doneLine("health"))
        assertEquals("见过面了。接下来呢？", doneLine("relation"))
        assertEquals("做出来了。下一件？", doneLine("create"))
        assertEquals("歇够了？接下来做什么？", doneLine("life"))
        assertEquals("记下了。接下来呢？", doneLine("c9"))
    }

    @Test fun receiptBudgetPositive() {
        val b = receiptBudget(85)
        assertEquals(85, b.big)
        assertEquals("分钟 3A", b.unit)
        assertEquals("或 170 分钟兴趣", b.sub)
        assertEquals("再赚 35 分，解锁 2 小时 3A", b.next)
    }

    @Test fun receiptBudgetZero() {
        val b = receiptBudget(0)
        assertEquals(0, b.big)
        assertEquals("分钟 3A", b.unit)
        assertEquals("先赚一点，再开玩", b.sub)
        assertEquals("再赚 60 分，解锁 1 小时 3A", b.next)
    }

    @Test fun receiptBudgetNegative() {
        val b = receiptBudget(-40)
        assertEquals(0, b.big)
        assertEquals("分钟", b.unit)
        assertEquals("已透支 40 分", b.sub)
        assertEquals("", b.next)
    }

    @Test fun judgeTextAllBranches() {
        assertEquals("今天透支 40 分。欠条已开，明天先还。", judgeText(-40, 10, true))
        assertEquals("今天什么都没记。票是空的，也算一种诚实。", judgeText(0, 0, false))
        assertEquals("收支平衡，没赚也没欠。明天从第一件开始。", judgeText(0, 30, true))
        assertEquals("今天小赚 25 分，刚好够玩 25 分钟 3A。", judgeText(25, 0, true))
        assertEquals("今天净赚 80 分，几乎没怎么玩。记得花点。", judgeText(80, 0, true))
        assertEquals(
            "今天净赚 80 分。玩了 30 分钟，也挣回了 80 分钟——玩得踏实，是种本事。",
            judgeText(80, 30, true),
        )
    }

    @Test fun buildReceiptRowsFiltersEmptyAndKeepsLife() {
        val rows = listOf(e(1, Tier.MAIN, 60), e(2, Tier.INVEST, 30), e(3, Tier.FUN, 20), e(4, Tier.LIFE, 15))
        val r = buildReceiptRows(rows)
        assertEquals(listOf("main", "invest"), r.income.map { it.tier })
        assertEquals(listOf(60, 30), r.income.map { it.min })
        assertEquals(listOf("fun"), r.expense.map { it.tier })
        assertEquals(1, r.neutral.size)
        assertEquals("life", r.neutral.single().tier)
        assertEquals(15, r.neutral.single().min)
        assertEquals(0, r.neutral.single().score)
        assertEquals("生活", r.neutral.single().cn)
    }

    @Test fun buildReceiptRowsAllEmpty() {
        val r = buildReceiptRows(emptyList())
        assertTrue(r.income.isEmpty())
        assertTrue(r.expense.isEmpty())
        assertTrue(r.neutral.isEmpty())
    }

    @Test fun scaleSidesFromEntries() {
        val (inc, exp) = scaleSides(listOf(e(1, Tier.MAIN, 60), e(2, Tier.INVEST, 40), e(3, Tier.CREATE, 30), e(4, Tier.FUN, 20)))
        assertEquals(80, inc) // 60 + 20
        assertEquals(35, exp) // 15 + 20
    }

    @Test fun scaleSidesFromSummary() {
        val s = DaySummary(
            dayKey = "2026-12-15", yearMonth = "2026-12", net = 85, count = 4, auto = true,
            settledAtHM = "00:30", settledAtMs = 0,
            income = listOf(ReceiptRow("main", 2, 120, 120)),
            expense = listOf(ReceiptRow("fun", 1, 35, -35)),
            life = ReceiptRow("life", 1, 15, 0), funMin = 35,
        )
        val (inc, exp) = scaleSides(s)
        assertEquals(120, inc)
        assertEquals(35, exp)
    }

    @Test fun entriesScoreSums() = assertEquals(65, entriesScore(listOf(e(1, Tier.MAIN, 90), e(2, Tier.INVEST, 60), e(3, Tier.FUN, 40), e(4, Tier.LIFE, 20), e(5, Tier.CREATE, 30))))

    @Test fun buildSummaryTotals() {
        val rows = listOf(e(1, Tier.MAIN, 90), e(2, Tier.FUN, 40))
        val s = buildSummary(rows, "2026-12-16", auto = true, settledAtHM = "00:30", settledAtMs = 1000)
        assertEquals(50, s.net)
        assertEquals(2, s.count)
        assertEquals("2026-12", s.yearMonth)
        assertEquals(40, s.funMin)
        assertTrue(s.auto)
        assertEquals(90, s.income.first().score)
        assertEquals(-40, s.expense.first().score)
    }
}