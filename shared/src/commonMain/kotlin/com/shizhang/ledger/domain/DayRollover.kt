package com.shizhang.ledger.domain

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

fun dateOfDayKey(dayKey: String): LocalDate = LocalDate.parse(dayKey)

fun dayKeyOfDate(d: LocalDate): String = "${d.year.toString().padStart(4, '0')}-${pad2(d.monthNumber)}-${pad2(d.dayOfMonth)}"

/**
 * 逻辑日：
 * - 固定睡点模式：当地时间 < bedMinutes 时属于昨天，否则属于今天；
 * - 手动模式：本地日历日。
 */
fun logicalDayKey(nowMs: Long, tz: TimeZone, bedMinutes: Int, manualMode: Boolean): String {
    val ldt = Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(tz)
    val minutesOfDay = ldt.hour * 60 + ldt.minute
    val date = if (!manualMode && minutesOfDay < bedMinutes) ldt.date.minus(1, DateTimeUnit.DAY) else ldt.date
    return dayKeyOfDate(date)
}

/** 某逻辑日结束的边界时刻：固定睡点=次日 bedMinutes；手动模式=次日 00:00。 */
fun boundaryMsFor(dayKey: String, tz: TimeZone, bedMinutes: Int, manualMode: Boolean): Long {
    val next = dateOfDayKey(dayKey).plus(1, DateTimeUnit.DAY)
    val minuteOfDay = if (manualMode) 0 else ((bedMinutes % 1440) + 1440) % 1440
    val ldt = LocalDateTime(next.year, next.monthNumber, next.dayOfMonth, minuteOfDay / 60, minuteOfDay % 60)
    return ldt.toInstant(tz).toEpochMilliseconds()
}

fun hmOf(nowMs: Long, tz: TimeZone): String {
    val ldt = Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(tz)
    return pad2(ldt.hour) + ":" + pad2(ldt.minute)
}

fun weekdayCn(dayKey: String): String {
    val iso = dateOfDayKey(dayKey).dayOfWeek.isoDayNumber
    return listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")[iso - 1]
}

fun minutesOfDay(nowMs: Long, tz: TimeZone): Int {
    val ldt = Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(tz)
    return ldt.hour * 60 + ldt.minute
}

fun dateFullLine(dayKey: String): String {
    val d = dateOfDayKey(dayKey)
    return "${d.year}.${pad2(d.monthNumber)}.${pad2(d.dayOfMonth)} · ${weekdayCn(dayKey)}"
}

fun dateNoLine(dayKey: String): String {
    val d = dateOfDayKey(dayKey)
    return "NO." + pad3(d.dayOfYear)
}

fun nextDayKey(dayKey: String): String = dayKeyOfDate(dateOfDayKey(dayKey).plus(1, DateTimeUnit.DAY))

/** 下一个睡点触发时刻（严格大于 nowMs）。 */
fun nextBedTriggerMs(nowMs: Long, tz: TimeZone, bedMinutes: Int): Long {
    val ldt = Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(tz)
    val bed = ((bedMinutes % 1440) + 1440) % 1440
    var candidate = LocalDateTime(ldt.date.year, ldt.date.monthNumber, ldt.date.dayOfMonth, bed / 60, bed % 60)
        .toInstant(tz).toEpochMilliseconds()
    if (candidate <= nowMs) {
        val next = ldt.date.plus(1, DateTimeUnit.DAY)
        candidate = LocalDateTime(next.year, next.monthNumber, next.dayOfMonth, bed / 60, bed % 60)
            .toInstant(tz).toEpochMilliseconds()
    }
    return candidate
}