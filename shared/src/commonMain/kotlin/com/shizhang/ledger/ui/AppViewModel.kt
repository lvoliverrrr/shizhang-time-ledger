package com.shizhang.ledger.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import com.shizhang.ledger.data.AppData
import com.shizhang.ledger.data.DaySummary
import com.shizhang.ledger.data.EntitlementVault
import com.shizhang.ledger.data.LedgerRepo
import com.shizhang.ledger.domain.Catalog
import com.shizhang.ledger.domain.Category
import com.shizhang.ledger.domain.FORTUNES
import com.shizhang.ledger.domain.LedgerEngine
import com.shizhang.ledger.domain.Tier
import com.shizhang.ledger.domain.toCategory
import com.shizhang.ledger.domain.License
import com.shizhang.ledger.domain.MonthStats
import com.shizhang.ledger.domain.computeMonthStats
import com.shizhang.ledger.domain.dateOfDayKey
import com.shizhang.ledger.domain.entriesScore
import com.shizhang.ledger.domain.logicalDayKey
import com.shizhang.ledger.domain.netNow
import com.shizhang.ledger.domain.nowMillis
import com.shizhang.ledger.domain.runningMinutes
import com.shizhang.ledger.domain.runningScore
import kotlinx.datetime.TimeZone

enum class Screen { ONB1, ONB2, PICK, TODAY, RECEIPT, SLEEP, MONTH, MONTH_EGG }

enum class PickMeta { FIRST, DONE, AGAIN, IDLE }

sealed class OverlayState {
    data object Guide : OverlayState()
    data object Custom : OverlayState()
    data class Backfill(val catKey: String, val minutes: Int) : OverlayState()
    data class Edit(val entryId: Long, val catKey: String) : OverlayState()
}

/** 平台桥：通知权限、闹钟、存图、系统通知、安装包签名自校验。 */
interface HostBridge {
    val isDesktop: Boolean
    fun requestNotificationPermission()
    fun rescheduleAlarm(data: AppData)
    fun cancelAlarm()
    suspend fun savePng(bytes: ByteArray, fileName: String): String
    fun notifyReceipt(summary: DaySummary)

    /**
     * 安装包签名证书自校验（Android release 比对内置 SHA-256；debug 与桌面端返回 true）。
     * 不通过时只降级 Pro / 导出增强，不闪退、不删除数据。
     */
    fun isAppSignatureValid(): Boolean = true
}

/** 安装包自校验失败时的非阻断提示文案。 */
const val MSG_INTEGRITY_TOAST = "安装包校验未通过，Pro 功能已暂停"
const val MSG_INTEGRITY_BLOCK = "安装包校验未通过，Pro 激活与恢复已停用。"

class AppViewModel(
    private val repo: LedgerRepo,
    private val host: HostBridge,
    private val tz: () -> TimeZone = { TimeZone.currentSystemDefault() },
    private val clock: () -> Long = { nowMillis() },
    val monetization: Boolean = true,
    forcedData: AppData? = null,
    private val licenseKey: String = com.shizhang.ledger.domain.LICENSE_PUBLIC_KEY_B64,
    private val vault: EntitlementVault? = null,
) {
    var data by mutableStateOf(forcedData ?: repo.load())
        private set
    /** W15：分类目录缓存，只在 data 变化时重建，避免每次读取都重新分配/排序/建 Map。 */
    private var catalogCache: Catalog = Catalog(data.customCategories, data.weightOverrides)
    /** 安装包签名自校验结果；false 时仅降级 Pro / 导出增强，核心记账不受影响。 */
    var integrityOk by mutableStateOf(true)
        private set
    /** 当前许可码 token（明文，来自加密 vault 或旧版 state.entitlement）；每次 isPro 都重新 ECDSA 验签。 */
    var entitlementToken by mutableStateOf<String?>(null)
        private set
    var screen by mutableStateOf(Screen.ONB1)
        private set
    var pickMeta by mutableStateOf(PickMeta.FIRST)
        private set
    var overlay by mutableStateOf<OverlayState?>(null)
        private set
    var monthFrom by mutableStateOf(Screen.TODAY)
        private set
    var fortuneIdx by mutableStateOf(0)
        private set
    var fortuneFlip by mutableIntStateOf(0)
        private set
    var receiptDayKey by mutableStateOf<String?>(null)
        private set
    var toast by mutableStateOf<String?>(null)
        private set
    var nowMs by mutableStateOf(clock())
        private set
    /**
     * W15：分钟级 UI 时钟。只在跨分钟（或计时满整分钟）时更新，
     * 供净收益/流水行等读取，避免秒级 nowMs 更新把整张 TODAY 页拖着重组。
     */
    var minuteMs by mutableLongStateOf(nowMs)
        private set
    /** W15：前后台门控。Android onResume/onPause 切换；桌面端默认一直活跃。 */
    var appActive by mutableStateOf(true)
        private set
    var proSheetOpen by mutableStateOf(false)
        private set
    var licenseMsg by mutableStateOf<String?>(null)
        private set
    var eggExportRequested by mutableIntStateOf(0)
        private set
    /** W11：截图/离屏渲染模式。为 true 时关闭入场动效，让静帧直接落在终态。 */
    var instantRender by mutableStateOf(false)
        private set
    /** W14：选票点击后的「唰全屏 → 幕布上提」过渡数据；界面播完后调用 consumePickCurtain() 清掉。 */
    var pickCurtain by mutableStateOf<PickCurtain?>(null)
        private set

    /** W10：当前分类目录（7 内置 + 自定义，叠加权重覆盖）。W15 起走缓存。 */
    val catalog: Catalog
        get() = catalogCache

    private val persist: Boolean = forcedData == null

    init {
        val sigOk = try { host.isAppSignatureValid() } catch (t: Throwable) { true }
        integrityOk = sigOk
        initEntitlement()
        boot()
        if (!sigOk) toast = MSG_INTEGRITY_TOAST
    }

    /** 取回许可 token：优先加密 vault；旧版 state.entitlement 明文在首次读到时就地迁入 vault 并抹掉明文字段。 */
    private fun initEntitlement() {
        val v = vault
        if (v == null) {
            entitlementToken = data.entitlement
            return
        }
        val fromVault = try { v.load() } catch (t: Throwable) { null }
        if (fromVault != null) {
            entitlementToken = fromVault
        } else {
            val legacy = data.entitlement
            if (!legacy.isNullOrBlank()) {
                entitlementToken = legacy
                try { v.save(legacy) } catch (t: Throwable) {}
            }
        }
        if (data.entitlement != null) {
            val cleaned = data.copy(entitlement = null)
            updateData(cleaned)
            if (persist) repo.save(cleaned)
        }
    }

    val isPro: Boolean
        get() = integrityOk && License.verify(entitlementToken, licenseKey) != null

    val desktop: Boolean
        get() = host.isDesktop

    suspend fun savePng(bytes: ByteArray, fileName: String): String = host.savePng(bytes, fileName)

    fun nowMinutesOfDay(): Int = com.shizhang.ledger.domain.minutesOfDay(nowMs, tz())
    /** W15：用分钟级时钟算当前分钟数，供计时卡提示读取（不会因秒数变化重组）。 */
    fun minutesOfDayAt(now: Long): Int = com.shizhang.ledger.domain.minutesOfDay(now, tz())

    // ---------- 派生 ----------
    val activeDayKey: String
        get() = data.activeDayKey.ifEmpty { logicalDayKey(nowMs, tz(), data.bedMinutes, data.manualMode) }

    /** W15：按传入时间点算净收益；UI 传 minuteMs，旧调用方仍走 currentNet()。 */
    fun netAt(now: Long): Int = netNow(data.entries, data.running?.tier, data.running?.startMs, now, catalog)
    fun currentNet(): Int = netAt(nowMs)
    /** W15：TODAY 页用，只读 minuteMs，按分钟更新。 */
    fun uiNet(): Int = netAt(minuteMs)

    fun liveMinutes(): Int = data.running?.let { runningMinutes(it.startMs, nowMs) } ?: 0

    fun liveScore(): Int = data.running?.let { runningScore(it.tier, liveMinutes(), catalog) } ?: 0

    fun summaryFor(dayKey: String?): DaySummary? = dayKey?.let { data.summaries[it] }

    fun monthStats(): MonthStats {
        val d = dateOfDayKey(activeDayKey)
        // 今天已打票（手动/到点/跨日）时 entries 已清空、净额落到 history；以 history 为准，避免月账本把今天算成 0。
        val todayNet = data.history[activeDayKey] ?: currentNet()
        return computeMonthStats(
            year = d.year, month = d.monthNumber, todayDay = d.dayOfMonth,
            history = data.history, todayNet = todayNet,
        )
    }

    // ---------- 内部 ----------
    private fun updateData(d: AppData) {
        catalogCache = Catalog(d.customCategories, d.weightOverrides)
        data = d
    }
    private fun syncClock(now: Long) {
        nowMs = now
        minuteMs = now
    }
    private fun applyData(d: AppData) {
        updateData(d)
        if (persist) repo.save(d)
        host.rescheduleAlarm(d)
    }

    private fun boot() {
        val now = clock()
        syncClock(now)
        var d = data
        if (!d.onboardingDone) {
            if (d.activeDayKey.isNotEmpty()) {
                d = d.copy(activeDayKey = "")
                applyData(d)
            }
            screen = Screen.ONB1
            return
        }
        if (d.activeDayKey.isEmpty()) d = LedgerEngine.ensureActiveDay(d, now, tz())
        val (d2, roll) = LedgerEngine.rolloverIfNeeded(d, now, tz(), catalog)
        d = d2
        applyData(d)
        if (roll.closedDayKey != null || d.pendingReceiptDayKey != null) {
            receiptDayKey = d.pendingReceiptDayKey ?: roll.closedDayKey
            screen = Screen.RECEIPT
        } else if (d.summaries.containsKey(activeDayKey)) {
            // 今天已经打过票（手动打票后同一天/同一逻辑日重开）：直接回晚安页，
            // 不把今日页显示成 0 分空账（今天的净额已在 history/summaries 里）。
            screen = Screen.SLEEP
        } else {
            screen = Screen.TODAY
        }
    }

    /** 刷新计时并执行跨日结算（测试/兼容入口；UI 由 App 按 1Hz 计时中 / 1min 空闲调度）。 */
    fun onTick() {
        val now = clock()
        val runStart = data.running?.startMs
        val minuteChanged = now / 60_000L != minuteMs / 60_000L ||
            (runStart != null && runningMinutes(runStart, now) != runningMinutes(runStart, minuteMs))
        nowMs = now
        if (minuteChanged) minuteMs = now
        if (!data.onboardingDone || !persist) return
        // 回前台时偶发时间倒退（改系统时间）不处理；仅 cur > active 才跨日
        val cur = logicalDayKey(now, tz(), data.bedMinutes, data.manualMode)
        if (cur > data.activeDayKey) {
            val (d2, roll) = LedgerEngine.rolloverIfNeeded(data, now, tz(), catalog)
            if (roll.closedDayKey != null) {
                applyData(d2)
                minuteMs = now
                overlay = null
                receiptDayKey = roll.closedDayKey
                if (screen != Screen.RECEIPT) screen = Screen.RECEIPT
                data.summaries[roll.closedDayKey]?.let { host.notifyReceipt(it) }
            } else if (d2 != data) {
                applyData(d2)
                minuteMs = now
                if (screen == Screen.TODAY || screen == Screen.PICK) screen = Screen.TODAY
            }
        }
    }

    /** W15：前后台门控；false 时 App 的 ticker 完全停摆（息屏/后台零唤醒）。 */
    fun setActive(active: Boolean) {
        if (appActive != active) appActive = active
    }

    /** 回前台/恢复时调用（Android onResume、桌面窗口重新聚焦）。 */
    fun onForeground() {
        if (!data.onboardingDone) return
        onTick()
        if (screen == Screen.TODAY && data.pendingReceiptDayKey != null) {
            receiptDayKey = data.pendingReceiptDayKey
            screen = Screen.RECEIPT
        }
    }

    fun showToast(msg: String) {
        toast = msg
    }

    fun dismissToast() {
        toast = null
    }

    // ---------- 开场 ----------
    fun onbBedMinus() = applyData(LedgerEngine.setBedMinutes(data, data.bedMinutes - 15))
    fun onbBedPlus() = applyData(LedgerEngine.setBedMinutes(data, data.bedMinutes + 15))
    fun onbBedSet(min: Int) = applyData(LedgerEngine.setBedMinutes(data, min))
    fun onbToggleManual() = applyData(LedgerEngine.setManualMode(data, !data.manualMode))

    fun onb1Next() {
        screen = Screen.ONB2
    }

    fun onb2Next() {
        val d = LedgerEngine.completeOnboarding(data, data.bedMinutes, data.manualMode, clock(), tz())
        applyData(d)
        host.requestNotificationPermission()
        screen = Screen.PICK
        pickMeta = PickMeta.FIRST
    }

    // ---------- 选档 ----------
    /** W14：bounds 为被点票根在窗口根坐标系中的矩形；界面用它把票根「唰」成整屏幕布。 */
    fun startCategory(cat: Category, bounds: Rect? = null) {
        if (!data.onboardingDone) return
        val now = clock()
        syncClock(now)
        applyData(LedgerEngine.startCategory(data, cat, now))
        pickCurtain = PickCurtain(
            color = cat.color,
            name = cat.cn,
            english = cat.eg,
            rateLabel = cat.rateLabel,
            subtitle = cat.defaultSub,
            x = bounds?.left ?: 0f,
            y = bounds?.top ?: 0f,
            w = bounds?.width ?: 0f,
            h = bounds?.height ?: 0f,
        )
        screen = Screen.TODAY
        pickMeta = PickMeta.IDLE
        overlay = null
    }

    fun startTier(tier: Tier) {
        startCategory(catalog.byKey(tier.key) ?: tier.toCategory())
    }

    /** 幕布过渡播完，清掉一次性数据。 */
    fun consumePickCurtain() {
        pickCurtain = null
    }

    fun endOne() {
        val now = clock()
        syncClock(now)
        applyData(LedgerEngine.endOne(data, now))
        screen = Screen.PICK
        pickMeta = PickMeta.DONE
        overlay = null
    }

    fun openPick() {
        pickMeta = if (data.lastDone != null && !data.lastDone!!.none) PickMeta.IDLE else PickMeta.FIRST
        screen = Screen.PICK
    }

    fun closePickToToday() {
        screen = Screen.TODAY
        pickMeta = PickMeta.IDLE
    }

    // ---------- 打票 / 晚安 ----------
    fun manualClose() {
        if (screen != Screen.TODAY) return
        val now = clock()
        syncClock(now)
        overlay = null
        val (d, dayKey) = LedgerEngine.triggerReceipt(data, now, tz(), auto = false, catalog = catalog)
        applyData(d)
        receiptDayKey = dayKey
        screen = Screen.RECEIPT
        showToast("手动打票：当前这一段已经结清")
    }

    fun goSleep() {
        overlay = null
        // 小票看过了（从「去睡了」离开）：清掉待看标记，免得下次冷启动又被拉回小票页。
        if (data.pendingReceiptDayKey != null) applyData(LedgerEngine.clearPendingReceipt(data))
        screen = Screen.SLEEP
    }

    fun reopenReceipt() {
        val key = data.lastClosedDayKey ?: return
        receiptDayKey = key
        screen = Screen.RECEIPT
    }

    fun again() {
        val closed = receiptDayKey ?: data.lastClosedDayKey ?: return
        val now = clock()
        syncClock(now)
        applyData(LedgerEngine.againNewDay(data, closed, now, tz()))
        receiptDayKey = null
        overlay = null
        screen = Screen.PICK
        pickMeta = PickMeta.AGAIN
    }

    // ---------- 月账本 / 月票 ----------
    fun openMonth() {
        if (screen == Screen.TODAY || screen == Screen.SLEEP) {
            monthFrom = screen
            screen = Screen.MONTH
            overlay = null
        }
    }

    fun closeMonth() {
        if (screen == Screen.MONTH) screen = monthFrom
    }

    fun openEgg() {
        if (screen == Screen.MONTH) {
            screen = Screen.MONTH_EGG
            fortuneIdx = 0
        }
    }

    fun closeEgg() {
        if (screen == Screen.MONTH_EGG) screen = Screen.MONTH
    }

    fun shakeFortune() {
        fortuneIdx = (fortuneIdx + 1) % FORTUNES.size
        fortuneFlip += 1
    }

    fun requestEggExport() {
        eggExportRequested += 1
    }

    // ---------- 浮层 ----------
    fun openGuide() {
        if (screen == Screen.PICK) overlay = OverlayState.Guide
    }

    fun openBackfill() {
        if (screen == Screen.TODAY) {
            val ld = data.lastDone
            val key = if (ld != null && !ld.none && catalog.byKey(ld.tier) != null) ld.tier!! else Tier.MAIN.key
            overlay = OverlayState.Backfill(key, 30)
        }
    }

    fun openEdit(entryId: Long) {
        if (screen != Screen.TODAY) return
        val e = data.entries.firstOrNull { it.id == entryId } ?: return
        overlay = OverlayState.Edit(entryId, e.tier)
    }

    /** 自定义面板当前页：0 列表 / 1 新建 / 2 内置权重（提为状态方便测试与截图）。 */
    var customMode by mutableStateOf(0)
        private set

    /** W10：PICK 的「自定义」一级入口。 */
    fun openCustom() {
        if (screen == Screen.PICK) { customMode = 0; overlay = OverlayState.Custom }
    }

    fun gotoCustomMode(mode: Int) {
        customMode = mode.coerceIn(0, 2)
    }

    /** 新建自定义分类并立刻开始计时；名称空白返回 false。 */
    fun addCustomAndStart(name: String, rate: Double, color: Long): Boolean {
        if (!data.onboardingDone) return false
        val now = clock()
        val (d, c) = LedgerEngine.addCustomCategory(data, name, rate, color, now) ?: return false
        applyData(d)
        startCategory(c.toCategory())
        return true
    }

    fun addCustomCategory(name: String, rate: Double, color: Long): Boolean {
        val now = clock()
        val (d, _) = LedgerEngine.addCustomCategory(data, name, rate, color, now) ?: return false
        applyData(d)
        return true
    }

    fun deleteCustomCategory(key: String) {
        applyData(LedgerEngine.deleteCustomCategory(data, key))
    }

    /** 权重可自定义：内置档写入 weightOverrides；自定义分类直接改 rate。 */
    fun setWeight(key: String, rate: Double) {
        val d = data
        if (Tier.of(key) != null) {
            applyData(LedgerEngine.setWeightOverride(d, Tier.of(key)!!, rate))
        } else {
            val r = (kotlin.math.round(rate.coerceIn(-2.0, 2.0) * 4.0) / 4.0)
            applyData(d.copy(customCategories = d.customCategories.map { if (it.key == key) it.copy(rate = r) else it }))
        }
    }

    fun closeOverlay() {
        overlay = null
    }

    fun backfillSelectTier(t: Tier) = backfillSelectCatKey(t.key)

    fun backfillSelectCat(cat: Category) = backfillSelectCatKey(cat.key)

    private fun backfillSelectCatKey(key: String) {
        val o = overlay as? OverlayState.Backfill ?: return
        overlay = o.copy(catKey = key)
    }

    fun backfillStep(delta: Int) {
        val o = overlay as? OverlayState.Backfill ?: return
        overlay = o.copy(minutes = (o.minutes + delta).coerceIn(15, 600))
    }

    fun backfillPreset(min: Int) {
        val o = overlay as? OverlayState.Backfill ?: return
        overlay = o.copy(minutes = min.coerceIn(15, 600))
    }

    fun backfillSave() {
        val o = overlay as? OverlayState.Backfill ?: return
        val cat = catalog.byKey(o.catKey) ?: run { overlay = null; return }
        applyData(LedgerEngine.backfillCategory(data, cat, o.minutes, clock()))
        overlay = null
    }

    fun editSelectTier(t: Tier) = editSelectCatKey(t.key)

    fun editSelectCat(cat: Category) = editSelectCatKey(cat.key)

    private fun editSelectCatKey(key: String) {
        val o = overlay as? OverlayState.Edit ?: return
        overlay = o.copy(catKey = key)
    }

    fun editOk() {
        val o = overlay as? OverlayState.Edit ?: return
        val cat = catalog.byKey(o.catKey) ?: run { overlay = null; return }
        applyData(LedgerEngine.editCategory(data, o.entryId, cat))
        overlay = null
    }

    fun editDelete() {
        val o = overlay as? OverlayState.Edit ?: return
        applyData(LedgerEngine.deleteEntry(data, o.entryId))
        overlay = null
    }

    // ---------- Pro ----------
    fun openPro() {
        proSheetOpen = true
        licenseMsg = null
    }

    fun closePro() {
        proSheetOpen = false
    }

    fun activateLicense(code: String) {
        if (!integrityOk) {
            licenseMsg = MSG_INTEGRITY_BLOCK
            return
        }
        val p = License.verify(code, licenseKey)
        if (p != null) {
            val t = code.trim()
            entitlementToken = t
            if (vault != null) {
                try { vault.save(t) } catch (e: Throwable) {}
                applyData(data.copy(entitlement = null))
            } else {
                applyData(data.copy(entitlement = t))
            }
            licenseMsg = "已激活 · 时账 Pro"
        } else {
            licenseMsg = "许可码无效，请检查是否复制完整。"
        }
    }

    fun restorePro() {
        if (!integrityOk) {
            licenseMsg = MSG_INTEGRITY_BLOCK
            return
        }
        val v = vault
        val t = if (v != null) {
            val loaded = try { v.load() } catch (e: Throwable) { null }
            entitlementToken = loaded
            loaded
        } else data.entitlement
        licenseMsg = if (License.verify(t, licenseKey) != null) "已恢复 · 时账 Pro" else "没有找到有效的许可记录。"
    }

    /** 仅用于截图/预览：直接设置界面状态。 */
    /** W11：离屏渲染专用，标记当前 ViewModel 处于静帧模式（不播入场动效）。 */
    fun debugInstant() {
        instantRender = true
    }

    /** W11：验证动效时用，关闭静帧模式走真实入场动画。 */
    fun debugAnimate() {
        instantRender = false
    }

    fun debugPresent(
        screen: Screen,
        pickMeta: PickMeta = this.pickMeta,
        overlay: OverlayState? = null,
        receiptDayKey: String? = this.receiptDayKey,
        fortuneIdx: Int = 0,
    ) {
        this.instantRender = true
        this.screen = screen
        this.pickMeta = pickMeta
        this.overlay = overlay
        this.receiptDayKey = receiptDayKey
        this.fortuneIdx = fortuneIdx
    }

    fun debugSetData(d: AppData) {
        updateData(d)
        syncClock(clock())
    }

    /** Android 返回键：true = 已消费（不退出 App）。 */
    fun handleBack(): Boolean {
        if (overlay != null) { overlay = null; return true }
        if (proSheetOpen) { proSheetOpen = false; return true }
        when (screen) {
            Screen.ONB2 -> { screen = Screen.ONB1; return true }
            Screen.PICK -> {
                if (data.onboardingDone && pickMeta != PickMeta.FIRST) { closePickToToday(); return true }
                return false
            }
            Screen.RECEIPT, Screen.SLEEP -> return false
            Screen.MONTH -> { closeMonth(); return true }
            Screen.MONTH_EGG -> { closeEgg(); return true }
            else -> return false
        }
    }

    fun statsSummary(): Triple<Int, Int, Int> {
        val d = data
        return Triple(entriesScore(d.entries), d.entries.size, if (d.running != null) 1 else 0)
    }
}