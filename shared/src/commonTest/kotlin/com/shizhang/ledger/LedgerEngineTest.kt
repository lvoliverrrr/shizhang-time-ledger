package com.shizhang.ledger

import com.shizhang.ledger.data.AppData
import com.shizhang.ledger.data.LastDone
import com.shizhang.ledger.data.RunningState
import com.shizhang.ledger.domain.LedgerEngine
import com.shizhang.ledger.domain.Tier
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val TZ = TimeZone.of("Asia/Shanghai")
private const val MIN = 60_000L

private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int): Long =
    LocalDateTime(y, mo, d, h, mi, 0).toInstant(TZ).toEpochMilliseconds()

private fun base(day: String = "2026-12-16"): AppData = AppData(
    onboardingDone = true, bedMinutes = 30, activeDayKey = day,
)

class LedgerEngineTest {

    @Test fun startTierRequiresActiveDay() {
        val d = AppData(onboardingDone = true)
        assertFailsWith<IllegalStateException> { LedgerEngine.startTier(d, Tier.MAIN, 1000) }
    }

    @Test fun startTierCreatesRunningWithDefaultSub() {
        val d = LedgerEngine.startTier(base(), Tier.INVEST, 5_000)
        val r = assertNotNull(d.running)
        assertEquals("invest", r.tier)
        assertEquals("学技能", r.sub)
        assertEquals(5_000, r.startMs)
        assertEquals("2026-12-16", r.dayKey)
    }

    @Test fun settleRunningOneMinuteCreatesEntry() {
        val d = LedgerEngine.settleRunningAt(LedgerEngine.startTier(base(), Tier.MAIN, 0), 60_000)
        assertNull(d.running)
        assertEquals(1, d.entries.size)
        val e = d.entries.first()
        assertEquals(1, e.minutes)
        assertEquals(1, e.score)
        assertEquals("上课", e.sub)
        assertEquals(1L, e.id)
        assertEquals(2L, d.nextEntryId)
        assertEquals(LastDone(false, "main", "上课", 1, 1), d.lastDone)
    }

    @Test fun settleRunningUnderOneMinuteCreatesNothing() {
        val d = LedgerEngine.settleRunningAt(LedgerEngine.startTier(base(), Tier.FUN, 0), 59_999)
        assertNull(d.running)
        assertTrue(d.entries.isEmpty())
        assertEquals(LastDone(none = true), d.lastDone)
    }

    @Test fun settleRunningFunThirtyMinutes() {
        val d = LedgerEngine.settleRunningAt(LedgerEngine.startTier(base(), Tier.FUN, 0), 30 * MIN + 59_000)
        assertEquals(-30, d.entries.single().score)
        assertEquals(30, d.entries.single().minutes)
    }

    @Test fun settleRunningWithoutRunningIsNoop() {
        val d = base()
        assertEquals(d, LedgerEngine.settleRunningAt(d, 10_000))
    }

    @Test fun endOneEqualsSettle() {
        val d0 = LedgerEngine.startTier(base(), Tier.CREATE, 0)
        val d = LedgerEngine.endOne(d0, 31 * MIN)
        assertEquals(-15, d.entries.single().score) // 31 * -0.5 = -15.5 → -15
    }

    @Test fun backfillAppendsEntry() {
        val d = LedgerEngine.backfill(base(), Tier.INVEST, 45, 9_000)
        assertEquals(1, d.entries.size)
        assertEquals(45, d.entries.single().minutes)
        assertEquals(23, d.entries.single().score) // 22.5 → 23
        assertEquals("学技能", d.entries.single().sub)
    }

    @Test fun backfillClampsLow() {
        val d = LedgerEngine.backfill(base(), Tier.MAIN, 5, 9_000)
        assertEquals(15, d.entries.single().minutes)
    }

    @Test fun backfillClampsHigh() {
        val d = LedgerEngine.backfill(base(), Tier.MAIN, 9999, 9_000)
        assertEquals(600, d.entries.single().minutes)
    }

    @Test fun backfillLifeScoresZero() {
        val d = LedgerEngine.backfill(base(), Tier.LIFE, 120, 9_000)
        assertEquals(0, d.entries.single().score)
    }

    @Test fun editTierChangesTierSubAndScoreKeepsMinutes() {
        val d0 = LedgerEngine.backfill(base(), Tier.MAIN, 40, 0)
        val d = LedgerEngine.editTier(d0, 1, Tier.FUN)
        val e = d.entries.single()
        assertEquals("fun", e.tier)
        assertEquals("3A", e.sub)
        assertEquals(40, e.minutes)
        assertEquals(-40, e.score)
    }

    @Test fun editTierUnknownIdIsNoop() {
        val d0 = LedgerEngine.backfill(base(), Tier.MAIN, 40, 0)
        val d = LedgerEngine.editTier(d0, 99, Tier.FUN)
        assertEquals(d0, d)
    }

    @Test fun deleteEntryRemovesIt() {
        val d0 = LedgerEngine.backfill(LedgerEngine.backfill(base(), Tier.MAIN, 30, 0), Tier.FUN, 30, 0)
        val d = LedgerEngine.deleteEntry(d0, 1)
        assertEquals(listOf(2L), d.entries.map { it.id })
    }

    @Test fun triggerReceiptAutoUsesBedTimeAndSettlesRunning() {
        val d0 = LedgerEngine.startTier(base(), Tier.MAIN, at(2026, 12, 16, 22, 0))
        val now = at(2026, 12, 17, 0, 30)
        val (d, key) = LedgerEngine.triggerReceipt(d0, now, TZ, auto = true)
        assertEquals("2026-12-16", key)
        assertNull(d.running)
        assertTrue(d.entries.isEmpty())
        val s = assertNotNull(d.summaries[key])
        assertEquals(150, s.net) // 22:00 → 00:30 = 150 分钟
        assertEquals("00:30", s.settledAtHM)
        assertTrue(s.auto)
        assertEquals(key, d.lastClosedDayKey)
        assertNull(d.pendingReceiptDayKey)
        assertEquals(150, d.history[key])
    }

    @Test fun triggerReceiptManualUsesNowHM() {
        val now = at(2026, 12, 16, 22, 47)
        val d0 = LedgerEngine.backfill(base(), Tier.MAIN, 60, 0)
        val (d, key) = LedgerEngine.triggerReceipt(d0, now, TZ, auto = false)
        val s = assertNotNull(d.summaries[key])
        assertEquals("22:47", s.settledAtHM)
        assertFalse(s.auto)
        assertEquals(60, s.net)
    }

    @Test fun triggerReceiptClearsTodayState() {
        val d0 = LedgerEngine.backfill(LedgerEngine.startTier(base(), Tier.FUN, 0), Tier.MAIN, 60, 0)
            .copy(lastDone = LastDone(false, "main", "上课", 60, 60))
        val (d, _) = LedgerEngine.triggerReceipt(d0, 10 * MIN, TZ, auto = true)
        assertTrue(d.entries.isEmpty())
        assertNull(d.running)
        assertNull(d.lastDone)
        assertEquals("2026-12-16", d.lastClosedDayKey)
    }

    @Test fun rolloverSameDayDoesNothing() {
        val d = base()
        val (d2, roll) = LedgerEngine.rolloverIfNeeded(d, at(2026, 12, 16, 23, 0), TZ)
        assertEquals(d, d2)
        assertNull(roll.closedDayKey)
    }

    @Test fun rolloverWithDataClosesDay() {
        val d0 = LedgerEngine.backfill(base(), Tier.MAIN, 90, 0)
        val (d, roll) = LedgerEngine.rolloverIfNeeded(d0, at(2026, 12, 17, 8, 0), TZ)
        assertEquals("2026-12-16", roll.closedDayKey)
        assertEquals("2026-12-17", d.activeDayKey)
        assertEquals(90, d.history["2026-12-16"])
        assertEquals("2026-12-16", d.pendingReceiptDayKey)
        assertTrue(d.entries.isEmpty())
        val s = assertNotNull(d.summaries["2026-12-16"])
        assertEquals("00:30", s.settledAtHM)
        assertEquals(at(2026, 12, 17, 0, 30), s.settledAtMs)
    }

    @Test fun rolloverSettlesRunningAtBoundaryDiscardingExcess() {
        val start = at(2026, 12, 16, 23, 30)
        val d0 = LedgerEngine.startTier(base(), Tier.MAIN, start)
        val (d, _) = LedgerEngine.rolloverIfNeeded(d0, at(2026, 12, 17, 9, 0), TZ)
        val s = assertNotNull(d.summaries["2026-12-16"])
        assertEquals(60, s.net) // 23:30 → 00:30，只算 60 分钟
        assertEquals(at(2026, 12, 17, 0, 30), s.settledAtMs)
    }

    @Test fun rolloverWithoutDataOnlyAdvancesDate() {
        val (d, roll) = LedgerEngine.rolloverIfNeeded(base(), at(2026, 12, 17, 8, 0), TZ)
        assertNull(roll.closedDayKey)
        assertEquals("2026-12-17", d.activeDayKey)
        assertTrue(d.summaries.isEmpty())
        assertNull(d.pendingReceiptDayKey)
    }

    @Test fun rolloverSkipsMultipleEmptyDays() {
        val d0 = LedgerEngine.backfill(base(), Tier.MAIN, 30, 0)
        val (d, roll) = LedgerEngine.rolloverIfNeeded(d0, at(2026, 12, 20, 12, 0), TZ)
        assertEquals("2026-12-16", roll.closedDayKey)
        assertEquals("2026-12-20", d.activeDayKey)
        assertEquals(setOf("2026-12-16"), d.summaries.keys)
    }

    @Test fun rolloverOnlyLastDayChargedForLongGap() {
        // 旧活跃日有数据，中间两天无数据 → 只封旧活跃日
        val d0 = LedgerEngine.backfill(base(), Tier.FUN, 20, 0)
        val (d, roll) = LedgerEngine.rolloverIfNeeded(d0, at(2026, 12, 19, 8, 0), TZ)
        assertEquals("2026-12-16", roll.closedDayKey)
        assertEquals("2026-12-19", d.activeDayKey)
        assertEquals(1, d.summaries.size)
    }

    @Test fun rolloverUnderOneMinuteRunningCountsAsNoData() {
        val d0 = LedgerEngine.startTier(base(), Tier.MAIN, at(2026, 12, 17, 0, 30) - 30_000)
        val (d, roll) = LedgerEngine.rolloverIfNeeded(d0, at(2026, 12, 17, 8, 0), TZ)
        assertNull(roll.closedDayKey)
        assertNull(d.pendingReceiptDayKey)
        assertTrue(d.summaries.isEmpty())
    }

    @Test fun rolloverInitializesEmptyActiveDay() {
        val d = AppData(onboardingDone = true, bedMinutes = 30)
        val (d2, roll) = LedgerEngine.rolloverIfNeeded(d, at(2026, 12, 17, 0, 10), TZ)
        assertNull(roll.closedDayKey)
        assertEquals("2026-12-16", d2.activeDayKey)
    }

    @Test fun againNewDaySameLogicalDayAdvancesToNextDay() {
        val d = base().copy(pendingReceiptDayKey = "2026-12-15", lastClosedDayKey = "2026-12-15")
        val d2 = LedgerEngine.againNewDay(d, "2026-12-15", at(2026, 12, 16, 0, 10), TZ)
        assertEquals("2026-12-16", d2.activeDayKey)
        assertNull(d2.pendingReceiptDayKey)
    }

    @Test fun againNewDayLaterLogicalDayUsesCurrent() {
        val d = base().copy(pendingReceiptDayKey = "2026-12-15")
        val d2 = LedgerEngine.againNewDay(d, "2026-12-15", at(2026, 12, 18, 10, 0), TZ)
        assertEquals("2026-12-18", d2.activeDayKey)
    }

    @Test fun againNewDayClearsEntriesAndRunning() {
        val d = base().copy(entries = LedgerEngine.backfill(base(), Tier.MAIN, 10, 0).entries)
        val d2 = LedgerEngine.againNewDay(d, "2026-12-16", at(2026, 12, 16, 22, 0), TZ)
        assertTrue(d2.entries.isEmpty())
        assertNull(d2.running)
        assertNull(d2.lastDone)
    }

    @Test fun setBedMinutesWrapsAroundDay() {
        assertEquals(0, LedgerEngine.setBedMinutes(base(), 1440).bedMinutes)
        assertEquals(1425, LedgerEngine.setBedMinutes(base(), -15).bedMinutes)
        assertEquals(45, LedgerEngine.setBedMinutes(base(), 45).bedMinutes)
    }

    @Test fun completeOnboardingSetsFlagsAndActiveDay() {
        val d = LedgerEngine.completeOnboarding(AppData(), 30, false, at(2026, 12, 17, 0, 10), TZ)
        assertTrue(d.onboardingDone)
        assertEquals(30, d.bedMinutes)
        assertFalse(d.manualMode)
        assertEquals("2026-12-16", d.activeDayKey)
    }

    @Test fun completeOnboardingManualModeUsesCalendarDay() {
        val d = LedgerEngine.completeOnboarding(AppData(), 30, true, at(2026, 12, 17, 0, 10), TZ)
        assertEquals("2026-12-17", d.activeDayKey)
        assertTrue(d.manualMode)
    }

    @Test fun clearPendingReceiptWorks() {
        val d = base().copy(pendingReceiptDayKey = "2026-12-15")
        assertNull(LedgerEngine.clearPendingReceipt(d).pendingReceiptDayKey)
    }

    @Test fun ensureActiveDayFillsOnlyWhenEmpty() {
        val d = AppData(onboardingDone = true, bedMinutes = 30)
        val filled = LedgerEngine.ensureActiveDay(d, at(2026, 12, 17, 0, 10), TZ)
        assertEquals("2026-12-16", filled.activeDayKey)
        val kept = LedgerEngine.ensureActiveDay(base("2026-12-01"), at(2026, 12, 17, 0, 10), TZ)
        assertEquals("2026-12-01", kept.activeDayKey)
    }

    @Test fun runningStateIsSerializableRoundTrip() {
        val r = RunningState("fun", "3A", 123L, "2026-12-16")
        val d = base().copy(running = r)
        val text = com.shizhang.ledger.data.DataCodec.encode(d)
        val back = com.shizhang.ledger.data.DataCodec.decode(text)
        assertEquals(d, back)
    }
}