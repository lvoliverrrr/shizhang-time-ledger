package com.shizhang.ledger

import com.shizhang.ledger.data.AppData
import com.shizhang.ledger.data.DaySummary
import com.shizhang.ledger.data.Entry
import com.shizhang.ledger.data.LedgerRepo
import com.shizhang.ledger.data.StorageFile
import com.shizhang.ledger.data.DataCodec
import com.shizhang.ledger.data.EntitlementVault
import com.shizhang.ledger.data.MemoryEntitlementVault
import com.shizhang.ledger.domain.CellType
import com.shizhang.ledger.domain.LICENSE_PUBLIC_KEY_B64
import com.shizhang.ledger.domain.TEST_PUBLIC_KEY_B64
import com.shizhang.ledger.domain.TEST_VECTOR_VALID
import com.shizhang.ledger.domain.Tier
import com.shizhang.ledger.ui.AppViewModel
import com.shizhang.ledger.ui.HostBridge
import com.shizhang.ledger.ui.MSG_INTEGRITY_BLOCK
import com.shizhang.ledger.ui.MSG_INTEGRITY_TOAST
import com.shizhang.ledger.ui.OverlayState
import com.shizhang.ledger.ui.PickMeta
import com.shizhang.ledger.ui.Screen
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val TZ = TimeZone.of("Asia/Shanghai")

private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int): Long =
    LocalDateTime(y, mo, d, h, mi, 0).toInstant(TZ).toEpochMilliseconds()

private const val MIN = 60_000L

private class MemFile(var text: String? = null) : StorageFile {
    var writes = 0
    override fun readText(): String? = text
    override fun writeText(text: String) { this.text = text; writes++ }
}

private class ThrowingFile : StorageFile {
    override fun readText(): String? = throw RuntimeException("disk")
    override fun writeText(text: String) = throw RuntimeException("disk full")
}

private class TestHost : HostBridge {
    override val isDesktop: Boolean = true
    var permissionAsked = 0
    var lastAlarm: AppData? = null
    var alarmCancelled = 0
    val notified = ArrayList<DaySummary>()
    val savedFiles = ArrayList<String>()
    override fun requestNotificationPermission() { permissionAsked++ }
    override fun rescheduleAlarm(data: AppData) { lastAlarm = data }
    override fun cancelAlarm() { alarmCancelled++ }
    override suspend fun savePng(bytes: ByteArray, fileName: String): String {
        savedFiles.add(fileName)
        return "小票已存到 图片/时账"
    }
    override fun notifyReceipt(summary: DaySummary) { notified.add(summary) }
    /** 默认 true（等同桌面端/正常签名）；置 false 模拟二次打包签名不匹配。 */
    var signatureValid = true
    override fun isAppSignatureValid(): Boolean = signatureValid
}

/** load/save 都抛异常的 vault：模拟 Keystore 不可用 / 密钥失效。 */
private class BrokenVault : EntitlementVault {
    var saveAttempts = 0
    override fun load(): String? = throw RuntimeException("vault load unavailable")
    override fun save(token: String?) { saveAttempts++; throw RuntimeException("vault save unavailable") }
}

private class Fixture {
    var now = at(2026, 12, 16, 22, 0)
    val file = MemFile()
    val host = TestHost()
    val repo = LedgerRepo(file)

    fun vm(
        initial: AppData? = null,
        licenseKey: String = TEST_PUBLIC_KEY_B64,
        vault: EntitlementVault? = null,
        host: TestHost = this.host,
    ): AppViewModel {
        if (initial != null) repo.save(initial)
        return AppViewModel(repo, host, tz = { TZ }, clock = { now }, forcedData = null, licenseKey = licenseKey, vault = vault)
    }

    companion object {
        fun onboarded(): AppData = AppData(onboardingDone = true, bedMinutes = 30, activeDayKey = "2026-12-16")
    }
}

private fun sampleEntry(id: Long, tier: String, minutes: Int, score: Int) =
    Entry(id, "2026-12-16", tier, "sub", minutes, score, 1, 2, 3)

class PersistenceTest {

    @Test fun codecRoundTripFullState() {
        val d = AppData(
            version = 1, onboardingDone = true, bedMinutes = 45, manualMode = true,
            activeDayKey = "2026-12-16",
            entries = listOf(sampleEntry(1, "main", 30, 30)),
            running = com.shizhang.ledger.data.RunningState("fun", "3A", 111L, "2026-12-16"),
            lastDone = com.shizhang.ledger.data.LastDone(false, "main", "上课", 30, 30),
            history = mapOf("2026-12-15" to 85),
            summaries = mapOf(
                "2026-12-15" to DaySummary(
                    "2026-12-15", "2026-12", 85, 4, true, "00:30", 999L,
                    income = listOf(com.shizhang.ledger.data.ReceiptRow("main", 2, 120, 120)),
                    expense = listOf(com.shizhang.ledger.data.ReceiptRow("fun", 1, 35, -35)),
                    life = com.shizhang.ledger.data.ReceiptRow("life", 1, 15, 0), funMin = 35,
                ),
            ),
            lastClosedDayKey = "2026-12-15",
            pendingReceiptDayKey = "2026-12-15",
            entitlement = "SZ1-abc.def",
            nextEntryId = 9,
        )
        assertEquals(d, DataCodec.decode(DataCodec.encode(d)))
    }

    @Test fun decodeNullAndBlankAreNull() {
        assertNull(DataCodec.decode(null))
        assertNull(DataCodec.decode(""))
        assertNull(DataCodec.decode("   "))
    }

    @Test fun decodeGarbageIsNull() {
        assertNull(DataCodec.decode("{not json"))
        assertNull(DataCodec.decode("[]"))
    }

    @Test fun decodeIgnoresUnknownKeysAndFillsDefaults() {
        val d = DataCodec.decode("""{"version":1,"futureField":"x","onboardingDone":true}""")
        assertNotNull(d)
        assertTrue(d.onboardingDone)
        assertEquals(30, d.bedMinutes)
        assertTrue(d.entries.isEmpty())
    }

    @Test fun encodeContainsAllKeys() {
        val text = DataCodec.encode(AppData())
        assertTrue(text.contains("\"onboardingDone\":false"))
        assertTrue(text.contains("\"bedMinutes\":30"))
        assertTrue(text.contains("\"activeDayKey\":\"\""))
    }

    @Test fun repoLoadsDefaultsWhenStorageEmpty() {
        val d = LedgerRepo(MemFile()).load()
        assertEquals(AppData(), d)
    }

    @Test fun repoSaveThenLoad() {
        val f = MemFile()
        val repo = LedgerRepo(f)
        val d = AppData(onboardingDone = true, bedMinutes = 90, activeDayKey = "2026-12-16")
        repo.save(d)
        assertEquals(1, f.writes)
        assertEquals(d, repo.load())
    }

    @Test fun repoSurvivesThrowingStorage() {
        val repo = LedgerRepo(ThrowingFile())
        assertEquals(AppData(), repo.load())
        repo.save(AppData(onboardingDone = true)) // must not throw
    }

    @Test fun repoSurvivesCorruptedStorage() {
        assertEquals(AppData(), LedgerRepo(MemFile("{corrupt")).load())
    }
}

class ViewModelTest {

    @Test fun freshBootStartsOnOnboarding() {
        val f = Fixture()
        val vm = f.vm()
        assertEquals(Screen.ONB1, vm.screen)
        assertFalse(vm.data.onboardingDone)
        assertEquals(0, f.host.permissionAsked)
    }

    @Test fun onb1NextGoesOnb2() {
        val vm = Fixture().vm()
        vm.onb1Next()
        assertEquals(Screen.ONB2, vm.screen)
    }

    @Test fun onbBedAdjustWraps() {
        val f = Fixture()
        f.repo.save(AppData(bedMinutes = 0))
        val vm = f.vm()
        vm.onbBedMinus()
        assertEquals(1425, vm.data.bedMinutes)
        vm.onbBedPlus()
        assertEquals(0, vm.data.bedMinutes)
    }

    @Test fun onbBedSetAndManualTogglePersist() {
        val f = Fixture()
        f.repo.save(AppData(bedMinutes = 0))
        val vm = f.vm()
        vm.onbBedSet(75)
        vm.onbToggleManual()
        assertEquals(75, vm.data.bedMinutes)
        assertTrue(vm.data.manualMode)
        val persisted = DataCodec.decode(f.file.text)
        assertEquals(75, persisted?.bedMinutes)
        assertTrue(persisted?.manualMode == true)
    }

    @Test fun completingOnboardingEntersPickFirstAndAsksPermission() {
        val f = Fixture()
        val vm = f.vm(AppData(bedMinutes = 30))
        vm.onb1Next()
        vm.onb2Next()
        assertTrue(vm.data.onboardingDone)
        assertEquals(Screen.PICK, vm.screen)
        assertEquals(PickMeta.FIRST, vm.pickMeta)
        assertEquals(1, f.host.permissionAsked)
        assertEquals("2026-12-16", vm.data.activeDayKey)
        assertTrue(vm.isPro == false)
    }

    @Test fun startTierMovesToTodayWithRunning() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        vm.startTier(Tier.INVEST)
        assertEquals(Screen.TODAY, vm.screen)
        assertEquals(PickMeta.IDLE, vm.pickMeta)
        val r = assertNotNull(vm.data.running)
        assertEquals("invest", r.tier)
        assertEquals("学技能", r.sub)
        assertNotNull(f.host.lastAlarm)
        assertTrue(f.file.text!!.contains("\"running\""))
    }

    @Test fun endOneAfterTwoMinutesCreatesEntryAndReturnsPickDone() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        vm.startTier(Tier.MAIN)
        f.now += 2 * MIN
        vm.onTick()
        assertEquals(2, vm.liveMinutes())
        assertEquals(2, vm.currentNet())
        vm.endOne()
        assertEquals(Screen.PICK, vm.screen)
        assertEquals(PickMeta.DONE, vm.pickMeta)
        assertNull(vm.data.running)
        assertEquals(2, vm.data.entries.single().minutes)
        assertEquals(2, vm.data.entries.single().score)
        assertEquals(false, vm.data.lastDone?.none)
    }

    @Test fun endOneUnderOneMinuteMarksNone() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        vm.startTier(Tier.FUN)
        f.now += 30_000
        vm.endOne()
        assertTrue(vm.data.entries.isEmpty())
        assertEquals(true, vm.data.lastDone?.none)
        assertEquals(Screen.PICK, vm.screen)
        assertEquals(PickMeta.DONE, vm.pickMeta)
    }

    @Test fun manualCloseTriggersReceiptWithToast() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        vm.startTier(Tier.MAIN)
        f.now += 45 * MIN
        vm.onTick()
        vm.manualClose()
        assertEquals(Screen.RECEIPT, vm.screen)
        assertEquals("2026-12-16", vm.receiptDayKey)
        val s = assertNotNull(vm.summaryFor("2026-12-16"))
        assertEquals(45, s.net)
        assertEquals("22:45", s.settledAtHM)
        assertTrue(vm.toast!!.contains("手动打票"))
        assertTrue(vm.data.entries.isEmpty())
    }

    @Test fun sleepAndMonthNavigation() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        vm.goSleep()
        assertEquals(Screen.SLEEP, vm.screen)
        vm.openMonth()
        assertEquals(Screen.MONTH, vm.screen)
        vm.openEgg()
        assertEquals(Screen.MONTH_EGG, vm.screen)
        vm.closeEgg()
        assertEquals(Screen.MONTH, vm.screen)
        vm.closeMonth()
        assertEquals(Screen.SLEEP, vm.screen)
        vm.openMonth()
        vm.goSleep()
        assertEquals(Screen.SLEEP, vm.screen)
    }

    @Test fun monthOpenedFromTodayReturnsToToday() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        assertEquals(Screen.TODAY, vm.screen)
        vm.openMonth()
        assertEquals(Screen.MONTH, vm.screen)
        vm.closeMonth()
        assertEquals(Screen.TODAY, vm.screen)
        vm.goSleep()
        vm.openMonth()
        vm.closeMonth()
        assertEquals(Screen.SLEEP, vm.screen)
    }

    @Test fun reopenReceiptShowsLastClosedDay() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded().copy(lastClosedDayKey = "2026-12-15"))
        vm.goSleep()
        vm.reopenReceipt()
        assertEquals(Screen.RECEIPT, vm.screen)
        assertEquals("2026-12-15", vm.receiptDayKey)
    }

    @Test fun againStartsNewDayPickAgain() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        vm.startTier(Tier.MAIN)
        f.now += 30 * MIN
        vm.manualClose()
        assertEquals("2026-12-16", vm.receiptDayKey)
        vm.again()
        assertEquals(Screen.PICK, vm.screen)
        assertEquals(PickMeta.AGAIN, vm.pickMeta)
        assertEquals("2026-12-17", vm.data.activeDayKey)
        assertNull(vm.receiptDayKey)
        assertEquals(30, vm.data.history["2026-12-16"])
    }

    @Test fun openPickMetaDependsOnLastDone() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        vm.openPick()
        assertEquals(PickMeta.FIRST, vm.pickMeta)
        vm.closePickToToday()
        assertEquals(Screen.TODAY, vm.screen)
        vm.debugSetData(vm.data.copy(lastDone = com.shizhang.ledger.data.LastDone(false, "main", "上课", 20, 20)))
        vm.openPick()
        assertEquals(PickMeta.IDLE, vm.pickMeta)
    }

    @Test fun guideOverlayOpenAndClose() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        vm.openPick()
        vm.openGuide()
        assertTrue(vm.overlay is OverlayState.Guide)
        vm.closeOverlay()
        assertNull(vm.overlay)
    }

    @Test fun backfillDefaultsAndSave() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded().copy(lastDone = com.shizhang.ledger.data.LastDone(false, "invest", "学技能", 20, 10)))
        vm.openBackfill()
        val o = vm.overlay as OverlayState.Backfill
        assertEquals("invest", o.catKey)
        assertEquals(30, o.minutes)
        vm.backfillSelectTier(Tier.CREATE)
        vm.backfillStep(15)
        assertEquals(45, (vm.overlay as OverlayState.Backfill).minutes)
        vm.backfillPreset(45)
        vm.backfillSave()
        assertNull(vm.overlay)
        val e = vm.data.entries.single()
        assertEquals("create", e.tier)
        assertEquals(45, e.minutes)
        assertEquals(-22, e.score) // 45 * -0.5 = -22.5 → floor(-22.0) = -22
    }

    @Test fun backfillStepClampsRange() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        vm.openBackfill()
        vm.backfillStep(-15)
        assertEquals(15, (vm.overlay as OverlayState.Backfill).minutes)
        repeat(60) { vm.backfillStep(15) }
        assertEquals(600, (vm.overlay as OverlayState.Backfill).minutes)
    }

    @Test fun editOverlayChangesTier() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded().copy(entries = listOf(sampleEntry(1, "main", 40, 40)), nextEntryId = 2))
        vm.openEdit(1)
        val o = vm.overlay as OverlayState.Edit
        assertEquals("main", o.catKey)
        vm.editSelectTier(Tier.FUN)
        vm.editOk()
        assertEquals(-40, vm.data.entries.single().score)
        assertEquals("fun", vm.data.entries.single().tier)
        assertNull(vm.overlay)
    }

    @Test fun editOverlayDeleteRemovesEntry() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded().copy(entries = listOf(sampleEntry(1, "main", 40, 40)), nextEntryId = 2))
        vm.openEdit(1)
        vm.editDelete()
        assertTrue(vm.data.entries.isEmpty())
        assertNull(vm.overlay)
    }

    @Test fun openEditIgnoresUnknownEntry() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        vm.openEdit(42)
        assertNull(vm.overlay)
    }

    @Test fun proSheetAndLicenseActivationFlow() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        vm.openPro()
        assertTrue(vm.proSheetOpen)
        vm.activateLicense("garbage")
        assertFalse(vm.isPro)
        assertTrue(vm.licenseMsg!!.contains("无效"))
        vm.activateLicense(TEST_VECTOR_VALID)
        assertTrue(vm.isPro)
        assertEquals("已激活 · 时账 Pro", vm.licenseMsg)
        assertEquals(TEST_VECTOR_VALID, vm.data.entitlement)
        vm.closePro()
        assertFalse(vm.proSheetOpen)
    }

    @Test fun restoreProFindsSavedEntitlement() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded().copy(entitlement = TEST_VECTOR_VALID))
        vm.restorePro()
        assertEquals("已恢复 · 时账 Pro", vm.licenseMsg)
        val vm2 = f.vm(Fixture.onboarded())
        vm2.restorePro()
        assertEquals("没有找到有效的许可记录。", vm2.licenseMsg)
    }

    @Test fun productionKeyRejectsTestLicenseInVm() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded(), licenseKey = LICENSE_PUBLIC_KEY_B64)
        vm.activateLicense(TEST_VECTOR_VALID)
        assertFalse(vm.isPro)
    }

    @Test fun bootShowsPendingReceipt() {
        val f = Fixture()
        val d = Fixture.onboarded().copy(
            activeDayKey = "2026-12-17",
            pendingReceiptDayKey = "2026-12-16",
            lastClosedDayKey = "2026-12-16",
            summaries = mapOf("2026-12-16" to DaySummary("2026-12-16", "2026-12", 30, 1, true, "00:30", 0)),
            history = mapOf("2026-12-16" to 30),
        )
        val vm = f.vm(d)
        assertEquals(Screen.RECEIPT, vm.screen)
        assertEquals("2026-12-16", vm.receiptDayKey)
    }

    @Test fun goingToSleepFromPendingReceiptClearsItSoRestartLandsOnToday() {
        // 到点（闹钟/前台跨日）结算留下的 pendingReceipt：看过小票点「去睡了」后应清掉，
        // 否则同一天冷启动会再次被拉回小票页（手动打票路径 triggerReceipt 本来就置 null）。
        val f = Fixture()
        val d = Fixture.onboarded().copy(
            activeDayKey = "2026-12-17",
            pendingReceiptDayKey = "2026-12-16",
            lastClosedDayKey = "2026-12-16",
            summaries = mapOf("2026-12-16" to DaySummary("2026-12-16", "2026-12", 30, 1, true, "00:30", 0)),
            history = mapOf("2026-12-16" to 30),
        )
        val vm = f.vm(d)
        assertEquals(Screen.RECEIPT, vm.screen)
        vm.goSleep()
        assertEquals(Screen.SLEEP, vm.screen)
        assertNull(vm.data.pendingReceiptDayKey)

        val vm1 = f.vm() // 从落盘状态重启：新的一天（12-17）还没记录 → 今日页，而不是又弹旧小票
        assertEquals(Screen.TODAY, vm1.screen)
        assertEquals("2026-12-17", vm1.activeDayKey)
        // 「再看一遍」仍可回看刚打的那张小票
        vm1.reopenReceipt()
        assertEquals(Screen.RECEIPT, vm1.screen)
        assertEquals("2026-12-16", vm1.receiptDayKey)
    }

    @Test fun bootShowsSleepWhenTodayAlreadyClosedByManualReceipt() {
        // 手动打票后同一天重开：应回晚安页（今天已打票），而不是显示 0 分的今日空账。
        val f = Fixture()
        val vm0 = f.vm(Fixture.onboarded())
        vm0.startTier(Tier.MAIN)
        f.now += 45 * MIN
        vm0.onTick()
        vm0.manualClose()
        assertEquals(Screen.RECEIPT, vm0.screen)

        val vm1 = f.vm() // 从落盘状态重启
        assertEquals(Screen.SLEEP, vm1.screen)
        assertEquals(45, vm1.monthStats().total)
        assertEquals(45, vm1.data.history["2026-12-16"])
        assertEquals(45, vm1.summaryFor("2026-12-16")?.net)
        // 晚安页「再看一遍」→ 小票仍在；「再玩会儿」→ 次日
        vm1.reopenReceipt()
        assertEquals(Screen.RECEIPT, vm1.screen)
        assertEquals("2026-12-16", vm1.receiptDayKey)
    }

    @Test fun bootStaysTodayWhenTodayNotClosed() {
        val f = Fixture()
        val vm0 = f.vm(Fixture.onboarded().copy(entries = listOf(sampleEntry(1, "main", 20, 20)), nextEntryId = 2))
        vm0.onTick()
        val vm1 = f.vm()
        assertEquals(Screen.TODAY, vm1.screen)
        assertEquals(20, vm1.monthStats().total)
        // 昨天封过票（history 有昨天、summaries 有昨天）不影响今天首屏
        val vm2 = f.vm(
            Fixture.onboarded().copy(
                history = mapOf("2026-12-15" to 80),
                summaries = mapOf("2026-12-15" to DaySummary("2026-12-15", "2026-12", 80, 2, true, "00:30", 0)),
            ),
        )
        assertEquals(Screen.TODAY, vm2.screen)
    }

    @Test fun tickCrossDayWithDataShowsReceiptAndNotifies() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded().copy(entries = listOf(sampleEntry(1, "main", 30, 30)), nextEntryId = 2))
        f.now = at(2026, 12, 17, 8, 0)
        vm.onTick()
        assertEquals(Screen.RECEIPT, vm.screen)
        assertEquals("2026-12-16", vm.receiptDayKey)
        assertEquals(30, vm.data.history["2026-12-16"])
        assertEquals("2026-12-17", vm.data.activeDayKey)
        assertEquals(1, f.host.notified.size)
        assertEquals(30, f.host.notified.single().net)
        assertEquals("00:30", f.host.notified.single().settledAtHM)
    }

    @Test fun tickCrossDayWithoutDataJustAdvances() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        f.now = at(2026, 12, 17, 8, 0)
        vm.onTick()
        assertEquals(Screen.TODAY, vm.screen)
        assertEquals("2026-12-17", vm.data.activeDayKey)
        assertTrue(vm.data.summaries.isEmpty())
        assertTrue(f.host.notified.isEmpty())
    }

    @Test fun tickSameDayIsNoop() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        f.now += 5 * MIN
        vm.onTick()
        assertEquals("2026-12-16", vm.data.activeDayKey)
        assertEquals(Screen.TODAY, vm.screen)
    }

    @Test fun tickDuringOnboardingDoesNotRollover() {
        val f = Fixture()
        val vm = f.vm(AppData())
        f.now = at(2026, 12, 18, 8, 0)
        vm.onTick()
        assertEquals("", vm.data.activeDayKey)
        assertEquals(Screen.ONB1, vm.screen)
    }

    @Test fun liveRunningValuesUpdateWithClock() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        vm.startTier(Tier.FUN)
        assertEquals(0, vm.liveMinutes())
        assertEquals(0, vm.currentNet())
        f.now += 12 * MIN
        vm.onTick()
        assertEquals(12, vm.liveMinutes())
        assertEquals(-12, vm.liveScore())
        assertEquals(-12, vm.currentNet())
    }

    @Test fun currentNetIncludesSettledEntriesAndRunning() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded().copy(entries = listOf(sampleEntry(1, "main", 60, 60)), nextEntryId = 2))
        assertEquals(60, vm.currentNet())
        vm.startTier(Tier.FUN)
        f.now += 10 * MIN
        vm.onTick()
        assertEquals(50, vm.currentNet())
    }

    @Test fun monthStatsTodayFollowsActiveDayKey() {
        val f = Fixture()
        val vm = f.vm(
            Fixture.onboarded().copy(
                history = mapOf("2026-12-01" to 100, "2026-11-30" to 500),
            ),
        )
        val md = vm.monthStats()
        assertEquals(2026, md.year)
        assertEquals(12, md.month)
        assertEquals(16, md.todayDay)
        assertEquals(100, md.total)
        assertEquals(2, md.count)
    }

    @Test fun monthStatsTodayUsesHistoryNetAfterManualClose() {
        // W-01 回归：手动打票后 entries 清空、净额进 history；月账本的「今天」不能掉回 0。
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        vm.startTier(Tier.MAIN)
        f.now += 45 * MIN
        vm.onTick()
        assertEquals(45, vm.monthStats().total)
        vm.manualClose()
        assertEquals(0, vm.currentNet())
        val md = vm.monthStats()
        assertEquals(45, md.total)
        assertEquals(1, md.count)
        val todayCell = md.cells.first { it.day == 16 }
        assertEquals(CellType.TODAY, todayCell.type)
        assertEquals(45, todayCell.value)
        assertEquals(45, md.best)
        assertEquals(16, md.bestDay)
    }

    @Test fun monthStatsTodayStillLiveBeforeCloseAndAfterAgain() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        vm.startTier(Tier.MAIN)
        f.now += 20 * MIN
        vm.onTick()
        vm.endOne()
        vm.startTier(Tier.FUN)
        f.now += 15 * MIN
        vm.onTick()
        // 未打票：今天 = 账 + 正在跑的一段（20 − 15 = 5）
        assertEquals(5, vm.monthStats().total)
        vm.manualClose()
        // 打票后：今天 = history 里封存的 5
        assertEquals(5, vm.monthStats().total)
        vm.again()
        // 再玩会儿 → 进入 12-17：今天(17) 0 分，16 号那笔仍计入本月
        val md = vm.monthStats()
        assertEquals(17, md.todayDay)
        assertEquals(5, md.total)
        assertEquals(2, md.count)
        assertEquals(CellType.RECORDED, md.cells.first { it.day == 16 }.type)
        assertEquals(5, md.cells.first { it.day == 16 }.value)
        assertEquals(CellType.TODAY, md.cells.first { it.day == 17 }.type)
    }

    @Test fun savePngDelegatesToHost() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        kotlinx.coroutines.runBlocking {
            val msg = vm.savePng(byteArrayOf(1, 2, 3), "时账_20261216_225000.png")
            assertEquals("小票已存到 图片/时账", msg)
        }
        assertEquals(listOf("时账_20261216_225000.png"), f.host.savedFiles)
    }

    @Test fun eggExportRequestIncrements() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        vm.requestEggExport()
        vm.requestEggExport()
        assertEquals(2, vm.eggExportRequested)
    }

    @Test fun shakeFortuneCyclesThroughSix() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        vm.shakeFortune()
        assertEquals(1, vm.fortuneIdx)
        repeat(5) { vm.shakeFortune() }
        assertEquals(0, vm.fortuneIdx)
    }

    @Test fun handleBackConsumesOverlaysAndNavigates() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded().copy(lastDone = com.shizhang.ledger.data.LastDone(false, "main", "上课", 20, 20)))
        assertFalse(vm.handleBack()) // TODAY → 退出
        vm.openPro()
        assertTrue(vm.handleBack())
        assertFalse(vm.proSheetOpen)
        vm.openMonth()
        assertTrue(vm.handleBack())
        assertEquals(Screen.TODAY, vm.screen)
        vm.openMonth()
        vm.openEgg()
        assertTrue(vm.handleBack())
        assertEquals(Screen.MONTH, vm.screen)
        vm.closeMonth()
        vm.openPick()
        assertTrue(vm.handleBack())
        assertEquals(Screen.TODAY, vm.screen)
        vm.onb1Next()
        assertTrue(vm.handleBack())
        assertEquals(Screen.ONB1, vm.screen)
    }

    @Test fun onForegroundShowsPendingReceiptWhileOnToday() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded())
        vm.debugSetData(vm.data.copy(pendingReceiptDayKey = "2026-12-15", summaries = mapOf("2026-12-15" to DaySummary("2026-12-15", "2026-12", 10, 1, true, "00:30", 0))))
        vm.onForeground()
        assertEquals(Screen.RECEIPT, vm.screen)
        assertEquals("2026-12-15", vm.receiptDayKey)
    }

    @Test fun statsSummaryReportsCurrentState() {
        val f = Fixture()
        val vm = f.vm(Fixture.onboarded().copy(entries = listOf(sampleEntry(1, "main", 60, 60)), nextEntryId = 2))
        assertEquals(Triple(60, 1, 0), vm.statsSummary())
        vm.startTier(Tier.FUN)
        assertEquals(Triple(60, 1, 1), vm.statsSummary())
    }
}

/** W4 加固：entitlement 加密缓存（vault）与安装包签名自校验降级。 */
class HardeningVmTest {

    @Test fun hostSignatureCheckDefaultsToTrue() {
        assertTrue(Fixture().host.isAppSignatureValid())
    }

    @Test fun activationStoresTokenOnlyInVaultNotInStateFile() {
        val f = Fixture()
        val vault = MemoryEntitlementVault()
        val vm = f.vm(Fixture.onboarded(), vault = vault)
        vm.openPro()
        vm.activateLicense(TEST_VECTOR_VALID)
        assertTrue(vm.isPro)
        assertEquals(TEST_VECTOR_VALID, vault.token)
        assertNull(vm.data.entitlement)
        val saved = f.file.text ?: ""
        assertFalse(saved.contains("SZ1-"))
        assertFalse(saved.contains(TEST_VECTOR_VALID))
        assertEquals(1, vault.saves)
    }

    @Test fun vaultTokenIsReloadedAndReverifiedOnNextLaunch() {
        val f = Fixture()
        val vault = MemoryEntitlementVault()
        val vm1 = f.vm(Fixture.onboarded(), vault = vault)
        vm1.activateLicense(TEST_VECTOR_VALID)
        val vm2 = f.vm(null, vault = vault)
        assertTrue(vm2.isPro)
        assertEquals(TEST_VECTOR_VALID, vm2.entitlementToken)
        // 篡改 vault 里的 token（去掉签名最后一截）→ 下次启动必须验签失败
        vault.token = TEST_VECTOR_VALID.dropLast(4) + "AAAA"
        val vm3 = f.vm(null, vault = vault)
        assertFalse(vm3.isPro)
        vm3.restorePro()
        assertEquals("没有找到有效的许可记录。", vm3.licenseMsg)
    }

    @Test fun legacyPlaintextEntitlementIsMigratedIntoVaultAndScrubbed() {
        val f = Fixture()
        f.repo.save(Fixture.onboarded().copy(entitlement = TEST_VECTOR_VALID))
        assertTrue(f.file.text!!.contains("SZ1-"))
        val vault = MemoryEntitlementVault()
        val vm = f.vm(null, vault = vault)
        assertTrue(vm.isPro)
        assertEquals(TEST_VECTOR_VALID, vault.token)
        assertNull(vm.data.entitlement)
        assertFalse(f.file.text!!.contains("SZ1-"))
        // 再次启动直接读 vault，不重复迁移
        val vm2 = f.vm(null, vault = vault)
        assertTrue(vm2.isPro)
        assertEquals(1, vault.saves)
    }

    @Test fun legacyPlaintextStillWorksInSessionWhenVaultCannotSave() {
        val f = Fixture()
        f.repo.save(Fixture.onboarded().copy(entitlement = TEST_VECTOR_VALID))
        val vault = BrokenVault()
        val vm = f.vm(null, vault = vault)
        assertTrue(vm.isPro)              // 本次会话仍有效
        assertNull(vm.data.entitlement)   // 明文已从 state 抹掉
        assertTrue(vault.saveAttempts >= 1)
        val vm2 = f.vm(null, vault = vault) // 下次启动：vault 读不出、state 也没有 → 未激活
        assertFalse(vm2.isPro)
    }

    @Test fun brokenVaultDoesNotCrashAndSessionActivationStillWorks() {
        val f = Fixture()
        val vault = BrokenVault()
        val vm = f.vm(Fixture.onboarded(), vault = vault)
        assertFalse(vm.isPro)
        vm.activateLicense(TEST_VECTOR_VALID)
        assertEquals("已激活 · 时账 Pro", vm.licenseMsg)
        assertTrue(vm.isPro)              // 内存 token 有效
        assertNull(vm.data.entitlement)   // 不落明文
        assertTrue(vault.saveAttempts >= 1)
    }

    @Test fun restoreProReloadsFromVaultEachTime() {
        val f = Fixture()
        val vault = MemoryEntitlementVault()
        val vm = f.vm(Fixture.onboarded(), vault = vault)
        vm.restorePro()
        assertEquals("没有找到有效的许可记录。", vm.licenseMsg)
        assertFalse(vm.isPro)
        vault.token = TEST_VECTOR_VALID
        vm.restorePro()
        assertEquals("已恢复 · 时账 Pro", vm.licenseMsg)
        assertTrue(vm.isPro)
        vault.token = "SZ1-garbage.x"
        vm.restorePro()
        assertEquals("没有找到有效的许可记录。", vm.licenseMsg)
        assertFalse(vm.isPro)
        // 清除 vault
        vault.save(null)
        assertNull(vault.load())
    }

    @Test fun integrityFailureDisablesProButKeepsCoreFlowAndData() {
        val f = Fixture()
        f.host.signatureValid = false
        val vault = MemoryEntitlementVault()
        val vm = f.vm(
            Fixture.onboarded().copy(entries = listOf(sampleEntry(1, "main", 40, 40)), nextEntryId = 2),
            vault = vault,
        )
        assertFalse(vm.integrityOk)
        assertEquals(MSG_INTEGRITY_TOAST, vm.toast)
        assertEquals(1, vm.data.entries.size) // 不删数据
        vm.activateLicense(TEST_VECTOR_VALID)
        assertFalse(vm.isPro)
        assertEquals(MSG_INTEGRITY_BLOCK, vm.licenseMsg)
        assertNull(vault.token)               // 降级时不写 vault
        assertEquals(0, vault.saves)
        vm.restorePro()
        assertEquals(MSG_INTEGRITY_BLOCK, vm.licenseMsg)
        assertFalse(vm.isPro)
        // 核心流程照常：开始计时 / 结束 / 补一笔
        vm.startTier(Tier.INVEST)
        assertEquals(Screen.TODAY, vm.screen)
        assertNotNull(vm.data.running)
        vm.endOne()
        assertEquals(Screen.PICK, vm.screen)
        vm.closePickToToday()
        vm.openBackfill()
        assertNotNull(vm.overlay)
        vm.backfillSave()
        assertEquals(2, vm.data.entries.size)
    }

    @Test fun integrityFailureWithValidVaultTokenStillNotPro() {
        val f = Fixture()
        f.host.signatureValid = false
        val vault = MemoryEntitlementVault(TEST_VECTOR_VALID)
        val vm = f.vm(Fixture.onboarded(), vault = vault)
        assertFalse(vm.isPro)
        assertEquals(TEST_VECTOR_VALID, vm.entitlementToken) // token 读得到但放行被把住
        assertEquals(MSG_INTEGRITY_TOAST, vm.toast)
    }

    @Test fun signatureRestoredReEnablesProOnNextLaunch() {
        val f = Fixture()
        val vault = MemoryEntitlementVault(TEST_VECTOR_VALID)
        f.host.signatureValid = false
        val vmBad = f.vm(Fixture.onboarded(), vault = vault)
        assertFalse(vmBad.isPro)
        f.host.signatureValid = true
        val vmOk = f.vm(null, vault = vault)
        assertTrue(vmOk.integrityOk)
        assertTrue(vmOk.isPro)
        assertNull(vmOk.toast)
    }
}