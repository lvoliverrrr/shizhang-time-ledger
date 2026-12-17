package com.shizhang.ledger.desktop

import com.shizhang.ledger.data.LedgerRepo
import com.shizhang.ledger.ui.AppViewModel
import java.io.File

/**
 * DesktopEntitlementVault / 桌面 entitlement 全链路诊断探针（不参与 UI）：
 * `.\gradlew.bat :desktopApp:vaultProbe`                         → DPAPI（或退路信封）加解密往返
 * `.\gradlew.bat :desktopApp:vaultProbe -PprobeLicense=<许可码>` → 追加 AppViewModel 全链路：
 *   旧版明文 state.entitlement → 迁入 DPAPI vault 并抹掉明文 → 再次启动仍 Pro → 篡改 vault → 非 Pro。
 */
fun main(args: Array<String>) {
    val dir = File(System.getProperty("java.io.tmpdir"), "shizhang_vault_probe")
    dir.deleteRecursively()
    val vault = DesktopEntitlementVault(dir)
    val token = "SZ1-PROBE-ROUNDTRIP-0123456789"
    vault.save(token)
    val file = File(dir, "entitlement.vault")
    val prefix = file.readText(Charsets.UTF_8).substringBefore(':')
    val back = vault.load()
    val plaintextInFile = file.readText(Charsets.UTF_8).contains("SZ1-")
    vault.save(null)
    val cleared = !file.exists()
    println("vaultProbe: os=${System.getProperty("os.name")} prefix=$prefix roundtrip=${back == token} plaintextInFile=$plaintextInFile cleared=$cleared")
    dir.deleteRecursively()
    if (back != token || plaintextInFile || !cleared) error("vault roundtrip probe failed")

    val lic = args.firstOrNull().orEmpty().trim()
    if (lic.isEmpty()) return

    // 模拟旧版数据：state.json 里明文带 entitlement
    val dir2 = File(System.getProperty("java.io.tmpdir"), "shizhang_vm_probe")
    dir2.deleteRecursively()
    dir2.mkdirs()
    val stateFile = File(dir2, "shizhang_state.json")
    stateFile.writeText(
        """{"version":1,"onboardingDone":true,"bedMinutes":30,"manualMode":false,"activeDayKey":"2026-12-17","entries":[],"running":null,"lastDone":null,"history":{},"summaries":{},"lastClosedDayKey":null,"pendingReceiptDayKey":null,"entitlement":"$lic","nextEntryId":1}""",
        Charsets.UTF_8,
    )
    val host = DesktopHost()
    fun launch() = AppViewModel(LedgerRepo(DesktopStorageFile(dir2)), host, vault = DesktopEntitlementVault(dir2))

    val vm1 = launch()
    val vaultFile = File(dir2, "entitlement.vault")
    val s1 = stateFile.readText(Charsets.UTF_8)
    println("vmProbe: launch1 isPro=${vm1.isPro} stateHasPlaintext=${s1.contains("SZ1-")} vaultPrefix=${vaultFile.takeIf { it.isFile }?.readText()?.substringBefore(':')} vaultFile=${vaultFile.isFile}")
    if (!vm1.isPro || s1.contains("SZ1-") || !vaultFile.isFile) error("migration probe failed")

    val vm2 = launch()
    println("vmProbe: launch2 (from vault) isPro=${vm2.isPro}")
    if (!vm2.isPro) error("vault reload probe failed")

    vaultFile.writeText("AAAA", Charsets.UTF_8)
    val vm3 = launch()
    println("vmProbe: tampered vault isPro=${vm3.isPro}")
    if (vm3.isPro) error("tampered vault probe failed")

    dir2.deleteRecursively()
    println("vmProbe: OK")
}