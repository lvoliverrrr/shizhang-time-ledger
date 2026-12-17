package com.shizhang.ledger

import com.shizhang.ledger.data.AppData
import com.shizhang.ledger.data.CustomCategory
import com.shizhang.ledger.data.DataCodec
import com.shizhang.ledger.data.DaySummary
import com.shizhang.ledger.data.Entry
import com.shizhang.ledger.data.LedgerRepo
import com.shizhang.ledger.data.ReceiptRow
import com.shizhang.ledger.data.RunningState
import com.shizhang.ledger.data.StorageFile
import com.shizhang.ledger.domain.CUSTOM_COLORS
import com.shizhang.ledger.domain.Catalog
import com.shizhang.ledger.domain.LedgerEngine
import com.shizhang.ledger.domain.RATE_ORDER
import com.shizhang.ledger.domain.TEST_PUBLIC_KEY_B64
import com.shizhang.ledger.domain.Tier
import com.shizhang.ledger.domain.buildReceiptRows
import com.shizhang.ledger.domain.buildSummary
import com.shizhang.ledger.domain.doneLine
import com.shizhang.ledger.domain.rateLabelOf
import com.shizhang.ledger.domain.ratePerHourText
import com.shizhang.ledger.domain.runHint
import com.shizhang.ledger.domain.scaleSides
import com.shizhang.ledger.domain.scoreOf
import com.shizhang.ledger.domain.tierTotals
import com.shizhang.ledger.ui.AppViewModel
import com.shizhang.ledger.ui.HostBridge
import com.shizhang.ledger.ui.OverlayState
import com.shizhang.ledger.ui.PickMeta
import com.shizhang.ledger.ui.Screen
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val W10_TZ = TimeZone.of("Asia/Shanghai")
private const val W10_MIN = 60_000L

private fun w10Now(y: Int = 2026, mo: Int = 12, d: Int = 16, h: Int = 22, mi: Int = 0): Long =
    LocalDateTime(y, mo, d, h, mi, 0).toInstant(W10_TZ).toEpochMilliseconds()

private fun w10Entry(id: Long, tier: String, sub: String, minutes: Int, score: Int) =
    Entry(id, "2026-12-16", tier, sub, minutes, score, 1, 2, 3)

private fun w10Custom(key: String, name: String, rate: Double, color: Long = CUSTOM_COLORS[1], at: Long = 1) =
    CustomCategory(key, name, rate, color, defaultSub = name, createdAt = at)

private fun w10Data(vararg customs: CustomCategory, overrides: Map<String, Double> = emptyMap()): AppData =
    AppData(
        onboardingDone = true, bedMinutes = 30, activeDayKey = "2026-12-16",
        customCategories = customs.toList(), weightOverrides = overrides,
        nextCustomId = customs.size + 1,
    )

class W10CategoryModelTest {

    @Test fun sevenBuiltinOrderNamesAndKeys() {
        assertEquals(
            listOf("正事", "成长", "健康", "生活", "关系", "兴趣", "消遣"),
            RATE_ORDER.map { it.cn },
        )
        // 旧 key 不变，历史账目无需迁移
        assertEquals(listOf("main", "invest", "health", "life", "relation", "create", "fun"), RATE_ORDER.map { it.key })
        assertEquals(listOf(1.0, 0.5, 0.5, 0.0, 0.0, -0.5, -1.0), RATE_ORDER.map { it.rate })
        assertEquals("健康", Tier.name("health"))
        assertEquals("关系", Tier.name("relation"))
        assertEquals("健身", Tier.HEALTH.defaultSub)
        assertEquals("家人", Tier.RELATION.defaultSub)
        assertEquals("health", Tier.HEALTH.icon)
        assertEquals("relation", Tier.RELATION.icon)
        assertEquals(8, CUSTOM_COLORS.size)
    }

    @Test fun rateLabelsAndPerHourText() {
        assertEquals("+1", rateLabelOf(1.0))
        assertEquals("+0.5", rateLabelOf(0.5))
        assertEquals("0", rateLabelOf(0.0))
        assertEquals("−0.5", rateLabelOf(-0.5))
        assertEquals("−1", rateLabelOf(-1.0))
        assertEquals("−0.25", rateLabelOf(-0.25))
        assertEquals("+0.75", rateLabelOf(0.75))
        assertEquals("+2", rateLabelOf(2.0))
        assertEquals("−2", rateLabelOf(-2.0))
        assertEquals("+45 分 / 时", ratePerHourText(0.75))
        assertEquals("−15 分 / 时", ratePerHourText(-0.25))
        assertEquals("0 分 / 时", ratePerHourText(0.0))
        assertEquals("+30 分 / 时", ratePerHourText(0.5))
    }

    @Test fun catalogAppliesOverridesAndSortsCustomByCreatedAt() {
        val cat = Catalog(
            customs = listOf(
                w10Custom("c2", "练琴", -0.25, CUSTOM_COLORS[3], at = 20),
                w10Custom("c1", "副业", 0.75, CUSTOM_COLORS[1], at = 10),
            ),
            overrides = mapOf("main" to 0.75, "health" to 0.0, "invest" to 0.6),
        )
        assertEquals(7, cat.builtin.size)
        assertEquals(9, cat.all.size)
        assertEquals(listOf("c1", "c2"), cat.custom.map { it.key })
        assertEquals(0.75, cat.byKey("main")!!.rate)
        assertEquals("+0.75", cat.byKey("main")!!.rateLabel)
        assertEquals("健康", cat.byKey("health")!!.cn)
        assertEquals("0", cat.byKey("health")!!.rateLabel)
        assertEquals(0.5, cat.byKey("invest")!!.rate) // 0.6 吸到 0.25 步进
        assertEquals("副业", cat.name("c1"))
        assertEquals(0.75, cat.rateOf("c1"))
        assertEquals(0.0, cat.rateOf("nope"))
        assertEquals("nope", cat.name("nope"))
        assertNull(cat.byKey(null))
        val c1 = cat.byKey("c1")!!
        assertFalse(c1.builtin)
        assertEquals("副业", c1.defaultSub)
        assertEquals("自定义分类", c1.eg)
        assertEquals("+0.75", c1.rateLabel)
        assertEquals("生活", Catalog.NONE.name("life"))
        assertTrue(Catalog.NONE.custom.isEmpty())
    }

    @Test fun scoreWithRateUsesHalfUpRounding() {
        assertEquals(19, scoreOf(25, 0.75)) // 18.75 -> 19
        assertEquals(23, scoreOf(45, 0.5)) // 22.5 -> 23
        assertEquals(0, scoreOf(15, 0.0))
        assertEquals(-7, scoreOf(15, -0.5)) // -7.5 -> floor(-7.0) = -7
    }

    @Test fun addCustomCategoryTrimsLimitsAndSnapsRate() {
        val d0 = AppData(onboardingDone = true, activeDayKey = "2026-12-16")
        val r1 = LedgerEngine.addCustomCategory(d0, "  副业增收计划  ", 0.6, CUSTOM_COLORS[1], 111L)
        assertNotNull(r1)
        val (d1, c1) = r1
        assertEquals("c1", c1.key)
        assertEquals("副业增收", c1.name)
        assertEquals(0.5, c1.rate)
        assertEquals(CUSTOM_COLORS[1], c1.color)
        assertEquals("custom", c1.icon)
        assertEquals("副业增收", c1.defaultSub)
        assertEquals(111L, c1.createdAt)
        assertEquals(2, d1.nextCustomId)

        val r2 = LedgerEngine.addCustomCategory(d1, "练琴", 9.0, CUSTOM_COLORS[3], 222L)!!
        assertEquals("c2", r2.second.key)
        assertEquals(2.0, r2.second.rate)
        assertEquals(3, r2.first.nextCustomId)

        val r3 = LedgerEngine.addCustomCategory(r2.first, "翻译", -9.0, CUSTOM_COLORS[2], 333L)!!
        assertEquals(-2.0, r3.second.rate)

        assertNull(LedgerEngine.addCustomCategory(r3.first, "  ", 0.5, CUSTOM_COLORS[0], 444L))
        assertEquals(4, r3.first.nextCustomId)
        assertEquals(3, r3.first.customCategories.size)
    }

    @Test fun startAndSettleCustomCategoryUsesSnapshotRate() {
        val c1 = w10Custom("c1", "副业", 0.75)
        val d = w10Data(c1)
        val cat = Catalog(d.customCategories).byKey("c1")!!
        val t0 = w10Now(h = 22, mi = 0)
        val started = LedgerEngine.startCategory(d, cat, t0)
        assertEquals("c1", started.running!!.tier)
        assertEquals("副业", started.running!!.sub)
        assertEquals(0.75, started.running!!.rate)

        val settled = LedgerEngine.settleRunningAt(started, t0 + 25 * W10_MIN)
        assertNull(settled.running)
        val e = settled.entries.single()
        assertEquals("c1", e.tier)
        assertEquals("副业", e.sub)
        assertEquals(25, e.minutes)
        assertEquals(19, e.score)
        assertEquals(19, settled.lastDone!!.score)
        assertEquals("c1", settled.lastDone!!.tier)

        // 不足 1 分钟不入账
        val short = LedgerEngine.settleRunningAt(started, t0 + 30_000L)
        assertTrue(short.entries.isEmpty())
        assertTrue(short.lastDone!!.none)

        // 事后改权重只影响以后的记账，历史条目按快照落账的 19 分不变
        val later = Catalog(d.customCategories.map { it.copy(rate = -1.0) })
        assertEquals(-25, scoreOf(e.minutes, later.rateOf("c1")))
        assertEquals(19, settled.entries.single().score)
    }

    @Test fun settleLegacyRunningWithoutRateFallsBackToBuiltinTier() {
        val d = AppData(
            onboardingDone = true, activeDayKey = "2026-12-16",
            running = RunningState("health", "健身", 1_000L, "2026-12-16"),
        )
        val out = LedgerEngine.settleRunningAt(d, 1_000L + 20 * W10_MIN)
        assertEquals(10, out.entries.single().score) // 20 × 0.5
        assertEquals("health", out.entries.single().tier)

        val unknown = d.copy(running = RunningState("c9", "旧自定义", 1_000L, "2026-12-16"))
        val out2 = LedgerEngine.settleRunningAt(unknown, 1_000L + 20 * W10_MIN)
        assertNull(out2.running)
        assertTrue(out2.entries.isEmpty())
    }

    @Test fun weightOverrideAddsClampsAndRemovesAtDefault() {
        val d0 = AppData(onboardingDone = true, activeDayKey = "2026-12-16")
        val d1 = LedgerEngine.setWeightOverride(d0, Tier.MAIN, 0.75)
        assertEquals(mapOf("main" to 0.75), d1.weightOverrides)
        val cat1 = Catalog(d1.customCategories, d1.weightOverrides)
        assertEquals(0.75, cat1.rateOf("main"))
        val d2 = LedgerEngine.backfillCategory(d1, cat1.byKey("main")!!, 30, 5_000L)
        assertEquals(23, d2.entries.single().score) // 22.5 -> 23

        val clamped = LedgerEngine.setWeightOverride(d0, Tier.FUN, 99.0)
        assertEquals(2.0, clamped.weightOverrides["fun"])
        val stepped = LedgerEngine.setWeightOverride(d0, Tier.RELATION, 0.6)
        assertEquals(0.5, stepped.weightOverrides["relation"])
        val back = LedgerEngine.setWeightOverride(d1, Tier.MAIN, 1.0)
        assertTrue(back.weightOverrides.isEmpty())
        val zero = LedgerEngine.setWeightOverride(d0, Tier.HEALTH, -7.0)
        assertEquals(-2.0, zero.weightOverrides["health"])
    }

    @Test fun deleteCustomKeepsHistoricalEntriesAndCatalogFallsBack() {
        val c1 = w10Custom("c1", "副业", 0.75)
        val d = w10Data(c1).copy(entries = listOf(w10Entry(1, "c1", "副业", 25, 19), w10Entry(2, "life", "睡觉", 10, 0)))
        val d2 = LedgerEngine.deleteCustomCategory(d, "c1")
        assertTrue(d2.customCategories.isEmpty())
        assertEquals(2, d2.entries.size)
        assertNull(Catalog(d2.customCategories, d2.weightOverrides).byKey("c1"))
        val rows = buildReceiptRows(d2.entries, Catalog(d2.customCategories))
        val row = rows.income.single()
        assertEquals("c1", row.tier)
        assertEquals("自定义", row.cn)
        assertEquals(0xFF8E8573L, row.color)
        assertEquals(19, row.score)
    }

    @Test fun buildReceiptRowsHonoursCustomWeightsAndNeutralRows() {
        val c1 = w10Custom("c1", "副业", 0.75, CUSTOM_COLORS[1])
        val c2 = w10Custom("c2", "练琴", -0.5, CUSTOM_COLORS[3], at = 2)
        val c3 = w10Custom("c3", "发呆", 0.0, CUSTOM_COLORS[6], at = 3)
        val cat = Catalog(listOf(c1, c2, c3), overrides = mapOf("invest" to 0.0))
        val entries = listOf(
            w10Entry(1, "c1", "副业", 25, 19),
            w10Entry(2, "c2", "练琴", 20, -10),
            w10Entry(3, "c3", "发呆", 12, 0),
            w10Entry(4, "life", "睡觉", 30, 0),
            w10Entry(5, "relation", "家人", 15, 0),
            w10Entry(6, "invest", "学技能", 20, 10), // 权重被覆盖为 0：旧条目仍按所在行归入中性栏
            w10Entry(7, "health", "健身", 30, 15),
            w10Entry(8, "main", "上班", 20, 20),
        )
        val rows = buildReceiptRows(entries, cat)
        assertEquals(listOf("main", "health", "c1"), rows.income.map { it.tier })
        assertEquals(listOf("c2"), rows.expense.map { it.tier })
        assertEquals(listOf("invest", "life", "relation", "c3"), rows.neutral.map { it.tier })
        val c1Row = rows.income.first { it.tier == "c1" }
        assertEquals("副业", c1Row.cn)
        assertEquals(CUSTOM_COLORS[1], c1Row.color)
        assertEquals(25, c1Row.min)
        assertEquals(19, c1Row.score)
        val c2Row = rows.expense.single()
        assertEquals("练琴", c2Row.cn)
        assertEquals(-10, c2Row.score)

        val summary = buildSummary(entries, "2026-12-16", auto = false, settledAtHM = "22:00", settledAtMs = 9L, catalog = cat)
        assertEquals(4, summary.neutral.size)
        assertEquals("invest", summary.life!!.tier)
        assertEquals(54, summary.net)
        assertEquals(0, summary.funMin)
        val (inc, exp) = scaleSides(summary)
        assertEquals(20 + 15 + 19, inc)
        assertEquals(10, exp)
        // 按原始得分符号直接汇总：被覆盖为 0 的 invest 旧条目 +10 仍算正（与按当前权重分栏的 summary 口径不同）
        val (inc2, exp2) = scaleSides(entries)
        assertEquals(64, inc2)
        assertEquals(10, exp2)
    }

    @Test fun tierTotalsPreloadsCatalogAndKeepsUnknownKeys() {
        val cat = Catalog(listOf(w10Custom("c1", "副业", 0.5)), overrides = emptyMap())
        val totals = tierTotals(
            listOf(w10Entry(1, "c1", "副业", 10, 5), w10Entry(2, "gone", "旧", 8, 0)),
            cat,
        )
        assertEquals(9, totals.size) // 7 内置 + c1 + gone
        assertEquals(5, totals["c1"]!!.score)
        assertEquals(1, totals["gone"]!!.count)
        assertEquals(0, totals["main"]!!.min)
    }

    @Test fun runHintWithCatalogCoversCustomAndZeroRates() {
        val cat = Catalog(
            listOf(
                w10Custom("c1", "副业", 0.75),
                w10Custom("c2", "练琴", -0.5, at = 2),
            ),
        )
        assertEquals("每小时 +45 分", runHint("c1", 0, 600, cat))
        assertEquals("每小时 +30 分", runHint("health", 0, 600, cat))
        assertEquals("不记分，慢慢来", runHint("relation", -99, 600, cat))
        assertEquals("还能做 120 分钟", runHint("c2", 60, 600, cat))
        assertEquals("还能玩到 11:00", runHint("fun", 60, 600, cat))
        assertEquals("已透支 30 分 · 回正需 30 分钟正事", runHint("fun", -30, 600, cat))
        assertEquals("再继续就透支了", runHint("fun", 0, 600, cat))
        assertEquals("", runHint("nope", 10, 600, cat))
    }

    @Test fun doneLinesForNewTiersAndUnknown() {
        assertEquals("身体记住了。接下来呢？", doneLine("health"))
        assertEquals("见过面了。接下来呢？", doneLine("relation"))
        assertEquals("记下了。接下来呢？", doneLine("c1"))
        assertEquals("记下了。接下来呢？", doneLine(null))
        assertEquals("又攒了一点。接下来呢？", doneLine("invest"))
        assertEquals("做出来了。下一件？", doneLine("create"))
    }

    @Test fun codecRoundTripsCustomDataAndDefaultsForOldPayload() {
        val d = w10Data(
            w10Custom("c1", "副业", 0.75, CUSTOM_COLORS[1], at = 5),
            overrides = mapOf("main" to 0.75),
        ).copy(
            running = RunningState("c1", "副业", 10L, "2026-12-16", 0.75),
            summaries = mapOf(
                "2026-12-15" to DaySummary(
                    dayKey = "2026-12-15", yearMonth = "2026-12", net = 19, count = 2, auto = true,
                    settledAtHM = "00:30", settledAtMs = 9L,
                    income = listOf(ReceiptRow("c1", 1, 25, 19, "副业", CUSTOM_COLORS[1])),
                    neutral = listOf(ReceiptRow("relation", 1, 10, 0, "关系", 0xFF7B4E86)),
                ),
            ),
        )
        assertEquals(d, DataCodec.decode(DataCodec.encode(d)))

        val old = DataCodec.decode(
            """{"version":1,"onboardingDone":true,"activeDayKey":"2026-12-16","running":{"tier":"main","sub":"上课","startMs":1,"dayKey":"2026-12-16"},"summaries":{"2026-12-15":{"dayKey":"2026-12-15","yearMonth":"2026-12","net":10,"count":1,"auto":true,"settledAtHM":"00:30","settledAtMs":9,"income":[{"tier":"main","count":1,"min":10,"score":10}]}}}""",
        )
        assertNotNull(old)
        assertTrue(old.customCategories.isEmpty())
        assertTrue(old.weightOverrides.isEmpty())
        assertEquals(1, old.nextCustomId)
        assertNull(old.running!!.rate)
        val s = old.summaries.getValue("2026-12-15")
        assertTrue(s.neutral.isEmpty())
        assertEquals("", s.income.single().cn)
        assertEquals(0L, s.income.single().color)
    }
}

private class W10File(var text: String? = null) : StorageFile {
    override fun readText(): String? = text
    override fun writeText(text: String) { this.text = text }
}

private class W10Host : HostBridge {
    override val isDesktop: Boolean = true
    override fun requestNotificationPermission() {}
    override fun rescheduleAlarm(data: AppData) {}
    override fun cancelAlarm() {}
    override suspend fun savePng(bytes: ByteArray, fileName: String): String = ""
    override fun notifyReceipt(summary: DaySummary) {}
    override fun isAppSignatureValid(): Boolean = true
}

class W10ViewModelTest {

    private fun newVm(file: W10File = W10File(), now: () -> Long = { w10Now() }): AppViewModel {
        val repo = LedgerRepo(file)
        // 首次打开才写入初始存档；reload 场景复用同一份已落盘数据
        if (file.text == null) {
            repo.save(AppData(onboardingDone = true, bedMinutes = 30, activeDayKey = "2026-12-16"))
        }
        return AppViewModel(repo, W10Host(), tz = { W10_TZ }, clock = now, forcedData = null, licenseKey = TEST_PUBLIC_KEY_B64, vault = null)
    }

    @Test fun openCustomOnlyFromPickAndResetsMode() {
        val vm = newVm()
        assertEquals(Screen.TODAY, vm.screen)
        vm.openCustom()
        assertNull(vm.overlay)
        vm.openPick()
        assertEquals(Screen.PICK, vm.screen)
        vm.gotoCustomMode(2)
        vm.openCustom()
        assertIs<OverlayState.Custom>(vm.overlay)
        assertEquals(0, vm.customMode)
        vm.gotoCustomMode(99)
        assertEquals(2, vm.customMode)
        vm.gotoCustomMode(-3)
        assertEquals(0, vm.customMode)
        vm.closeOverlay()
        assertNull(vm.overlay)
    }

    @Test fun addCustomAndStartBeginsTimingWithCustomCategory() {
        var now = w10Now()
        val vm = newVm(now = { now })
        vm.openPick()
        val ok = vm.addCustomAndStart("  副业  ", 0.6, CUSTOM_COLORS[1])
        assertTrue(ok)
        assertEquals(Screen.TODAY, vm.screen)
        assertNull(vm.overlay)
        val c = vm.data.customCategories.single()
        assertEquals("c1", c.key)
        assertEquals("副业", c.name)
        assertEquals(0.5, c.rate)
        val r = vm.data.running!!
        assertEquals("c1", r.tier)
        assertEquals("副业", r.sub)
        assertEquals(0.5, r.rate)
        assertEquals(2, vm.data.nextCustomId)
        assertEquals("副业", vm.catalog.name("c1"))

        // 10 分钟后结束：+5
        now += 10 * W10_MIN
        vm.onTick()
        vm.endOne()
        assertEquals(Screen.PICK, vm.screen)
        assertEquals(PickMeta.DONE, vm.pickMeta)
        assertFalse(vm.data.lastDone!!.none)
        assertEquals("副业", vm.data.lastDone!!.sub)
        assertEquals("c1", vm.data.lastDone!!.tier)
        assertEquals(5, vm.data.lastDone!!.score)
        assertEquals(5, vm.data.entries.single().score)
    }

    @Test fun addCustomBlankRejectedAndStaysOnPick() {
        val vm = newVm()
        vm.openPick()
        assertFalse(vm.addCustomAndStart("   ", 0.5, CUSTOM_COLORS[0]))
        assertTrue(vm.data.customCategories.isEmpty())
        assertNull(vm.data.running)
        assertEquals(Screen.PICK, vm.screen)
        assertFalse(vm.addCustomCategory("", 0.5, CUSTOM_COLORS[0]))
        assertEquals(1, vm.data.nextCustomId)
    }

    @Test fun setWeightUpdatesBuiltinOverrideAndCustomRate() {
        val vm = newVm()
        vm.setWeight("main", 0.75)
        assertEquals(mapOf("main" to 0.75), vm.data.weightOverrides)
        assertEquals(0.75, vm.catalog.rateOf("main"))
        vm.setWeight("main", 1.0)
        assertTrue(vm.data.weightOverrides.isEmpty())
        assertEquals(1.0, vm.catalog.rateOf("main"))

        assertTrue(vm.addCustomCategory("副业", 0.5, CUSTOM_COLORS[1]))
        vm.setWeight("c1", -0.25)
        assertEquals(-0.25, vm.data.customCategories.single().rate)
        assertEquals(-0.25, vm.catalog.rateOf("c1"))
        vm.setWeight("c1", 9.0)
        assertEquals(2.0, vm.catalog.rateOf("c1"))
        vm.setWeight("c1", 0.12)
        assertEquals(0.0, vm.catalog.rateOf("c1"))
        vm.setWeight("nope", 1.0)
        assertEquals(1, vm.data.customCategories.size)
    }

    @Test fun backfillAndEditWithCustomCategoryThroughOverlays() {
        val vm = newVm()
        assertTrue(vm.addCustomCategory("副业", 0.5, CUSTOM_COLORS[1]))
        vm.openBackfill()
        assertIs<OverlayState.Backfill>(vm.overlay)
        assertEquals("main", (vm.overlay as OverlayState.Backfill).catKey)
        vm.backfillSelectCat(vm.catalog.byKey("c1")!!)
        assertEquals("c1", (vm.overlay as OverlayState.Backfill).catKey)
        vm.backfillStep(15)
        vm.backfillPreset(45)
        vm.backfillSave()
        assertNull(vm.overlay)
        val e = vm.data.entries.single()
        assertEquals("c1", e.tier)
        assertEquals("副业", e.sub)
        assertEquals(45, e.minutes)
        assertEquals(23, e.score) // 45 × 0.5 = 22.5 -> 23

        vm.openEdit(e.id)
        val ed = vm.overlay
        assertIs<OverlayState.Edit>(ed)
        assertEquals("c1", ed.catKey)
        vm.editSelectTier(Tier.MAIN)
        assertEquals("main", (vm.overlay as OverlayState.Edit).catKey)
        vm.editOk()
        assertNull(vm.overlay)
        val edited = vm.data.entries.single()
        assertEquals("main", edited.tier)
        assertEquals("上课", edited.sub)
        assertEquals(45, edited.score)
    }

    @Test fun editDeletedCustomClosesSafelyAndDeleteKeepsEntries() {
        val vm = newVm()
        assertTrue(vm.addCustomCategory("副业", 0.5, CUSTOM_COLORS[1]))
        vm.openBackfill()
        vm.backfillSelectCat(vm.catalog.byKey("c1")!!)
        vm.backfillPreset(30)
        vm.backfillSave()
        val id = vm.data.entries.single().id

        vm.openEdit(id)
        vm.deleteCustomCategory("c1")
        assertTrue(vm.data.customCategories.isEmpty())
        assertEquals(1, vm.data.entries.size)
        assertNull(vm.catalog.byKey("c1"))
        vm.editOk() // 分类已不存在：浮层直接关掉，不写坏账目
        assertNull(vm.overlay)
        assertEquals("c1", vm.data.entries.single().tier)
    }

    @Test fun lastDoneCustomPrefillsBackfillAndOverridesSurviveOnReload() {
        val file = W10File()
        var now = w10Now()
        val vm = newVm(file, now = { now })
        vm.setWeight("main", 0.75)
        vm.openPick()
        assertTrue(vm.addCustomAndStart("副业", 0.75, CUSTOM_COLORS[1]))
        now += 20 * W10_MIN
        vm.endOne()
        assertEquals(15, vm.data.lastDone!!.score)
        assertEquals("c1", vm.data.lastDone!!.tier)
        vm.openPick()
        vm.closePickToToday()
        vm.openBackfill()
        assertEquals("c1", (vm.overlay as OverlayState.Backfill).catKey)

        // 重新冷启动：自定义分类 + 权重覆盖都从存档恢复
        val vm2 = newVm(file)
        assertEquals("副业", vm2.data.customCategories.single().name)
        assertEquals(0.75, vm2.data.weightOverrides["main"])
        assertEquals(2, vm2.data.nextCustomId)
        assertEquals(0.75, vm2.catalog.rateOf("main"))
        assertEquals("副业", vm2.catalog.name("c1"))
        assertEquals(listOf("正事", "成长", "健康", "生活", "关系", "兴趣", "消遣", "副业"), vm2.catalog.all.map { it.cn })
    }

    @Test fun startCategoryUsesOverrideWeightWhenTiming() {
        val vm = newVm()
        vm.setWeight("main", 0.75)
        vm.openPick()
        val main = vm.catalog.byKey("main")!!
        assertEquals(0.75, main.rate)
        vm.startCategory(main)
        assertEquals(0.75, vm.data.running!!.rate)
    }
}