package com.shizhang.ledger

import com.shizhang.ledger.domain.boundaryMsFor
import com.shizhang.ledger.domain.dateFullLine
import com.shizhang.ledger.domain.dateNoLine
import com.shizhang.ledger.domain.dateOfDayKey
import com.shizhang.ledger.domain.dayKeyOfDate
import com.shizhang.ledger.domain.hmOf
import com.shizhang.ledger.domain.logicalDayKey
import com.shizhang.ledger.domain.minutesOfDay
import com.shizhang.ledger.domain.nextBedTriggerMs
import com.shizhang.ledger.domain.nextDayKey
import com.shizhang.ledger.domain.weekdayCn
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals

private val TZ = TimeZone.of("Asia/Shanghai")

private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int, tz: TimeZone = TZ): Long =
    LocalDateTime(y, mo, d, h, mi, 0).toInstant(tz).toEpochMilliseconds()

class DayRolloverTest {

    @Test fun beforeBedBelongsToPreviousDay() {
        // 睡点 00:30，12-17 00:10 仍属于 12-16 的逻辑日
        assertEquals("2026-12-16", logicalDayKey(at(2026, 12, 17, 0, 10), TZ, 30, false))
    }

    @Test fun oneMinuteBeforeBedIsPreviousDay() {
        assertEquals("2026-12-16", logicalDayKey(at(2026, 12, 17, 0, 29), TZ, 30, false))
    }

    @Test fun exactlyAtBedBelongsToNewDay() {
        assertEquals("2026-12-17", logicalDayKey(at(2026, 12, 17, 0, 30), TZ, 30, false))
    }

    @Test fun lateEveningBelongsToToday() {
        assertEquals("2026-12-16", logicalDayKey(at(2026, 12, 16, 23, 59), TZ, 30, false))
    }

    @Test fun manualModeUsesCalendarDay() {
        assertEquals("2026-12-17", logicalDayKey(at(2026, 12, 17, 0, 10), TZ, 30, true))
    }

    @Test fun bedZeroMeansCalendarDay() {
        assertEquals("2026-12-17", logicalDayKey(at(2026, 12, 17, 0, 0), TZ, 0, false))
    }

    @Test fun bedNearMidnightWraps() {
        // 睡点 23:00 (1380)：22:59 属于前一天
        assertEquals("2026-12-15", logicalDayKey(at(2026, 12, 16, 22, 59), TZ, 1380, false))
        assertEquals("2026-12-16", logicalDayKey(at(2026, 12, 16, 23, 0), TZ, 1380, false))
    }

    @Test fun logicalDayAcrossMonthBoundary() {
        // 1 月 1 日 00:10，睡点 00:30 → 仍是 12 月 31 日
        assertEquals("2026-12-31", logicalDayKey(at(2027, 1, 1, 0, 10), TZ, 30, false))
    }

    @Test fun logicalDayAcrossLeapDay() {
        assertEquals("2028-02-29", logicalDayKey(at(2028, 3, 1, 0, 10), TZ, 30, false))
        assertEquals("2028-03-01", logicalDayKey(at(2028, 3, 1, 0, 40), TZ, 30, false))
    }

    @Test fun boundaryFixedBedIsNextDayBed() {
        assertEquals(at(2026, 12, 17, 0, 30), boundaryMsFor("2026-12-16", TZ, 30, false))
        assertEquals(at(2026, 12, 17, 23, 0), boundaryMsFor("2026-12-16", TZ, 1380, false))
    }

    @Test fun boundaryManualIsNextMidnight() {
        assertEquals(at(2026, 12, 17, 0, 0), boundaryMsFor("2026-12-16", TZ, 30, true))
    }

    @Test fun boundaryAcrossYearEnd() {
        assertEquals(at(2027, 1, 1, 0, 30), boundaryMsFor("2026-12-31", TZ, 30, false))
    }

    @Test fun nextBedTriggerBeforeBedIsToday() {
        assertEquals(at(2026, 12, 17, 0, 30), nextBedTriggerMs(at(2026, 12, 16, 22, 47), TZ, 30))
    }

    @Test fun nextBedTriggerAtBedIsTomorrow() {
        assertEquals(at(2026, 12, 18, 0, 30), nextBedTriggerMs(at(2026, 12, 17, 0, 30), TZ, 30))
    }

    @Test fun nextBedTriggerEarlyMorningAfterBed() {
        // 00:10 已过今天的 00:30？没有——00:10 < 00:30，所以是今天 00:30
        assertEquals(at(2026, 12, 17, 0, 30), nextBedTriggerMs(at(2026, 12, 17, 0, 10), TZ, 30))
        // 00:40 已过 → 明天 00:30
        assertEquals(at(2026, 12, 18, 0, 30), nextBedTriggerMs(at(2026, 12, 17, 0, 40), TZ, 30))
    }

    @Test fun nextBedTriggerAcrossMonthEnd() {
        assertEquals(at(2027, 1, 1, 0, 30), nextBedTriggerMs(at(2026, 12, 31, 23, 50), TZ, 30))
    }

    @Test fun hmOfAndMinutesOfDay() {
        val t = at(2026, 12, 16, 8, 5)
        assertEquals("08:05", hmOf(t, TZ))
        assertEquals(8 * 60 + 5, minutesOfDay(t, TZ))
    }

    @Test fun weekdayCnForKnownDates() {
        assertEquals("周三", weekdayCn("2026-12-16"))
        assertEquals("周一", weekdayCn("2026-12-14"))
        assertEquals("周日", weekdayCn("2026-12-20"))
    }

    @Test fun dateFullLineFormat() {
        assertEquals("2026.12.16 · 周三", dateFullLine("2026-12-16"))
    }

    @Test fun dateNoLineIsDayOfYear() {
        assertEquals("NO.350", dateNoLine("2026-12-16"))
        assertEquals("NO.001", dateNoLine("2026-01-01"))
        assertEquals("NO.366", dateNoLine("2028-12-31"))
    }

    @Test fun nextDayKeyHandlesMonthYearLeap() {
        assertEquals("2026-12-17", nextDayKey("2026-12-16"))
        assertEquals("2026-12-01", nextDayKey("2026-11-30"))
        assertEquals("2027-01-01", nextDayKey("2026-12-31"))
        assertEquals("2028-02-29", nextDayKey("2028-02-28"))
        assertEquals("2028-03-01", nextDayKey("2028-02-29"))
    }

    @Test fun dayKeyOfDatePads() {
        assertEquals("2026-01-05", dayKeyOfDate(dateOfDayKey("2026-01-05")))
        assertEquals("0001-01-01", dayKeyOfDate(dateOfDayKey("0001-01-01")))
    }
}