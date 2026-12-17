package com.shizhang.ledger

import com.shizhang.ledger.data.AppData
import com.shizhang.ledger.data.LedgerRepo
import com.shizhang.ledger.data.StorageFile
import com.shizhang.ledger.domain.TEST_PUBLIC_KEY_B64
import com.shizhang.ledger.ui.AppViewModel
import com.shizhang.ledger.ui.HostBridge
import com.shizhang.ledger.ui.OverlayState
import com.shizhang.ledger.ui.PickMeta
import com.shizhang.ledger.ui.Screen
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

private class W11Mem : StorageFile {
    override fun readText(): String? = null
    override fun writeText(text: String) {}
}

private class W11Host : HostBridge {
    override val isDesktop: Boolean = false
    override fun requestNotificationPermission() {}
    override fun rescheduleAlarm(data: AppData) {}
    override fun cancelAlarm() {}
    override suspend fun savePng(bytes: ByteArray, fileName: String): String = fileName
    override fun notifyReceipt(summary: com.shizhang.ledger.data.DaySummary) {}
}

/** W11：离屏静帧模式开关（debugInstant / debugPresent），以及它不影响真实状态机。 */
class W11MotionTest {

    @Test fun instantRenderDefaultsOffAndDebugHelpersTurnItOn() {
        val repo = LedgerRepo(W11Mem())
        val vm = AppViewModel(
            repo, W11Host(), tz = { TimeZone.of("Asia/Shanghai") }, clock = { 1_000_000L },
            monetization = false, forcedData = AppData(onboardingDone = true, bedMinutes = 30, activeDayKey = "2026-12-16"),
            licenseKey = TEST_PUBLIC_KEY_B64,
        )
        assertFalse(vm.instantRender)
        vm.debugInstant()
        assertTrue(vm.instantRender)

        val vm2 = AppViewModel(
            repo, W11Host(), tz = { TimeZone.of("Asia/Shanghai") }, clock = { 1_000_000L },
            monetization = false, forcedData = AppData(onboardingDone = true, bedMinutes = 30, activeDayKey = "2026-12-16"),
            licenseKey = TEST_PUBLIC_KEY_B64,
        )
        vm2.debugPresent(Screen.PICK, PickMeta.IDLE, overlay = OverlayState.Guide)
        assertTrue(vm2.instantRender)
        assertEquals(Screen.PICK, vm2.screen)
        assertEquals(PickMeta.IDLE, vm2.pickMeta)
        assertIs<OverlayState.Guide>(vm2.overlay)
        // 静帧模式只影响动画，不改变数据与状态机
        vm2.closeOverlay()
        assertEquals(null, vm2.overlay)
    }
}