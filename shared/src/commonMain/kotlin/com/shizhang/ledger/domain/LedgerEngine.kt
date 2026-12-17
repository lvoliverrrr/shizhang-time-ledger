package com.shizhang.ledger.domain

import com.shizhang.ledger.data.AppData
import com.shizhang.ledger.data.CustomCategory
import com.shizhang.ledger.data.Entry
import com.shizhang.ledger.data.LastDone
import com.shizhang.ledger.data.RunningState
import kotlinx.datetime.TimeZone
import kotlin.math.round

data class Rollover(val closedDayKey: String?)

/** 纯函数状态迁移：所有账目/封账/日切规则都在这里，Android 与桌面共用。 */
object LedgerEngine {

    fun ensureActiveDay(d: AppData, nowMs: Long, tz: TimeZone): AppData =
        if (d.activeDayKey.isNotEmpty()) d
        else d.copy(activeDayKey = logicalDayKey(nowMs, tz, d.bedMinutes, d.manualMode))

    /** W10：按分类目录项开始计时（内置/自定义/权重覆盖统一走这里）；rate 快照进 RunningState。 */
    fun startCategory(d: AppData, cat: Category, nowMs: Long): AppData {
        val dayKey = d.activeDayKey.ifEmpty { throw IllegalStateException("activeDayKey not initialized") }
        return d.copy(
            running = RunningState(tier = cat.key, sub = cat.defaultSub, startMs = nowMs, dayKey = dayKey, rate = cat.rate),
        )
    }

    fun startTier(d: AppData, tier: Tier, nowMs: Long): AppData = startCategory(d, tier.toCategory(), nowMs)

    /** 以 endMs 结算 running；不足 1 分钟不入账（lastDone.none=true）。 */
    fun settleRunningAt(d: AppData, endMs: Long): AppData {
        val r = d.running ?: return d
        // 旧数据没有 rate：回退内置档位；未知 key 放弃结算（与原行为一致）
        val rate = r.rate ?: Tier.of(r.tier)?.rate ?: return d.copy(running = null)
        val minutes = (((endMs - r.startMs) / 1000) / 60).toInt().coerceAtLeast(0)
        return if (minutes >= 1) {
            val sc = scoreOf(minutes, rate)
            val e = Entry(
                id = d.nextEntryId,
                dayKey = r.dayKey,
                tier = r.tier,
                sub = r.sub,
                minutes = minutes,
                score = sc,
                startedAt = r.startMs,
                endedAt = endMs,
                createdAt = endMs,
            )
            d.copy(
                entries = d.entries + e,
                running = null,
                lastDone = LastDone(none = false, tier = r.tier, sub = r.sub, min = minutes, score = sc),
                nextEntryId = d.nextEntryId + 1,
            )
        } else {
            d.copy(running = null, lastDone = LastDone(none = true))
        }
    }

    fun endOne(d: AppData, nowMs: Long): AppData = settleRunningAt(d, nowMs)

    fun backfillCategory(d: AppData, cat: Category, minutes: Int, nowMs: Long): AppData {
        val m = minutes.coerceIn(15, 600)
        val sc = scoreOf(m, cat.rate)
        val dayKey = d.activeDayKey
        val e = Entry(
            id = d.nextEntryId, dayKey = dayKey, tier = cat.key, sub = cat.defaultSub,
            minutes = m, score = sc, startedAt = nowMs, endedAt = nowMs, createdAt = nowMs,
        )
        return d.copy(entries = d.entries + e, nextEntryId = d.nextEntryId + 1)
    }

    fun backfill(d: AppData, tier: Tier, minutes: Int, nowMs: Long): AppData =
        backfillCategory(d, tier.toCategory(), minutes, nowMs)

    fun editCategory(d: AppData, id: Long, cat: Category): AppData = d.copy(
        entries = d.entries.map { e ->
            if (e.id != id) e
            else e.copy(tier = cat.key, sub = cat.defaultSub, score = scoreOf(e.minutes, cat.rate))
        },
    )

    fun editTier(d: AppData, id: Long, tier: Tier): AppData = editCategory(d, id, tier.toCategory())

    fun deleteEntry(d: AppData, id: Long): AppData = d.copy(entries = d.entries.filterNot { it.id == id })

    /** 新增自定义分类：名称去空白后截 4 字；权重夹在 -2.0..+2.0 并吸到 0.25 步进。失败返回 null。 */
    fun addCustomCategory(
        d: AppData,
        name: String,
        rate: Double,
        color: Long,
        nowMs: Long = 0L,
    ): Pair<AppData, CustomCategory>? {
        val n = name.trim().take(4)
        if (n.isEmpty()) return null
        val r = (round(rate.coerceIn(-2.0, 2.0) * 4.0) / 4.0)
        val c = CustomCategory(
            key = "c${d.nextCustomId}",
            name = n,
            rate = r,
            color = color,
            icon = "custom",
            defaultSub = n,
            createdAt = nowMs,
        )
        return d.copy(customCategories = d.customCategories + c, nextCustomId = d.nextCustomId + 1) to c
    }

    fun deleteCustomCategory(d: AppData, key: String): AppData =
        d.copy(customCategories = d.customCategories.filterNot { it.key == key })

    /** 内置分类权重覆盖（0.25 步进，夹在 -2..+2）；传回默认值则移除覆盖。 */
    fun setWeightOverride(d: AppData, tier: Tier, rate: Double): AppData {
        val r = round(rate.coerceIn(-2.0, 2.0) * 4.0) / 4.0
        val next = if (r == tier.rate) d.weightOverrides - tier.key else d.weightOverrides + (tier.key to r)
        return d.copy(weightOverrides = next)
    }

    /**
     * 结算当天并生成小票快照。
     * @param auto true = 到点/跨日自动打票（settledAt 记睡点），false = 手动打票（settledAt 记当前时间）。
     * @return 新数据 + 被封账（小票对应）的 dayKey
     */
    fun triggerReceipt(
        d: AppData,
        nowMs: Long,
        tz: TimeZone,
        auto: Boolean,
        catalog: Catalog = Catalog.NONE,
    ): Pair<AppData, String> {
        val d2 = settleRunningAt(d, nowMs)
        val dayKey = d2.activeDayKey
        val settledHM = if (auto && !d2.manualMode) hmFromMin(d2.bedMinutes) else hmOf(nowMs, tz)
        val summary = buildSummary(d2.entries, dayKey, auto, settledHM, nowMs, catalog)
        val d3 = d2.copy(
            entries = emptyList(),
            running = null,
            lastDone = null,
            history = d2.history + (dayKey to summary.net),
            summaries = d2.summaries + (dayKey to summary),
            lastClosedDayKey = dayKey,
            pendingReceiptDayKey = null,
        )
        return d3 to dayKey
    }

    /**
     * 回前台 / 闹钟 / 操作前的跨日结算。
     * 有数据：封账、写摘要、标记 pendingReceipt；无数据：只推进日期，不造假小票。
     */
    fun rolloverIfNeeded(
        d: AppData,
        nowMs: Long,
        tz: TimeZone,
        catalog: Catalog = Catalog.NONE,
    ): Pair<AppData, Rollover> {
        if (d.activeDayKey.isEmpty()) {
            return d.copy(activeDayKey = logicalDayKey(nowMs, tz, d.bedMinutes, d.manualMode)) to Rollover(null)
        }
        val cur = logicalDayKey(nowMs, tz, d.bedMinutes, d.manualMode)
        if (cur <= d.activeDayKey) return d to Rollover(null)

        val boundary = minOf(boundaryMsFor(d.activeDayKey, tz, d.bedMinutes, d.manualMode), nowMs)
        val d2 = settleRunningAt(d, boundary)
        val hadData = d2.entries.isNotEmpty()
        return if (hadData) {
            val oldKey = d.activeDayKey
            val settledHM = if (d.manualMode) hmOf(boundary, tz) else hmFromMin(d.bedMinutes)
            val summary = buildSummary(d2.entries, oldKey, auto = true, settledAtHM = settledHM, settledAtMs = boundary, catalog = catalog)
            val d3 = d2.copy(
                activeDayKey = cur,
                entries = emptyList(),
                running = null,
                lastDone = null,
                history = d2.history + (oldKey to summary.net),
                summaries = d2.summaries + (oldKey to summary),
                lastClosedDayKey = oldKey,
                pendingReceiptDayKey = oldKey,
            )
            d3 to Rollover(oldKey)
        } else {
            d2.copy(
                activeDayKey = cur,
                entries = emptyList(),
                running = null,
                lastDone = null,
            ) to Rollover(null)
        }
    }

    /** 小票页点「再玩会儿」：开始新一天（若仍在同一逻辑日，则推进到次日）。 */
    fun againNewDay(d: AppData, closedDayKey: String, nowMs: Long, tz: TimeZone): AppData {
        val cur = logicalDayKey(nowMs, tz, d.bedMinutes, d.manualMode)
        val target = if (cur > closedDayKey) cur else nextDayKey(closedDayKey)
        return d.copy(
            activeDayKey = target,
            entries = emptyList(),
            running = null,
            lastDone = null,
            pendingReceiptDayKey = null,
        )
    }

    fun setBedMinutes(d: AppData, minutes: Int): AppData = d.copy(bedMinutes = ((minutes % 1440) + 1440) % 1440)

    fun setManualMode(d: AppData, manual: Boolean): AppData = d.copy(manualMode = manual)

    fun completeOnboarding(d: AppData, bedMinutes: Int, manual: Boolean, nowMs: Long, tz: TimeZone): AppData {
        val bed = ((bedMinutes % 1440) + 1440) % 1440
        return d.copy(
            onboardingDone = true,
            bedMinutes = bed,
            manualMode = manual,
            activeDayKey = logicalDayKey(nowMs, tz, bed, manual),
        )
    }

    fun clearPendingReceipt(d: AppData): AppData = d.copy(pendingReceiptDayKey = null)
}