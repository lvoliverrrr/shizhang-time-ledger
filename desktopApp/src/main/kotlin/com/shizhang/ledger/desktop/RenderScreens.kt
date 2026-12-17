package com.shizhang.ledger.desktop

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import com.shizhang.ledger.data.AppData
import com.shizhang.ledger.data.CustomCategory
import com.shizhang.ledger.data.DaySummary
import com.shizhang.ledger.data.Entry
import com.shizhang.ledger.data.LastDone
import com.shizhang.ledger.data.LedgerRepo
import com.shizhang.ledger.data.ReceiptRow
import com.shizhang.ledger.data.RunningState
import com.shizhang.ledger.data.StorageFile
import com.shizhang.ledger.domain.Tier
import com.shizhang.ledger.ui.App
import com.shizhang.ledger.ui.AppViewModel
import com.shizhang.ledger.ui.OverlayState
import com.shizhang.ledger.ui.PickMeta
import com.shizhang.ledger.ui.Screen
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.math.roundToInt

/**
 * 离屏渲染真实共享 UI（App + AppViewModel + fixtures）到 PNG。
 * 用途：桌面端验收截图、商店物料来源、回归对比。
 * 用法：gradle :desktopApp:renderScreens -PoutDir=... -Pscale=2
 */

private class MemStorage : StorageFile {
    private var text: String? = null
    override fun readText(): String? = text
    override fun writeText(text: String) { this.text = text }
}

private class FakeHost : com.shizhang.ledger.ui.HostBridge {
    override val isDesktop: Boolean = true
    override fun requestNotificationPermission() {}
    override fun rescheduleAlarm(data: AppData) {}
    override fun cancelAlarm() {}
    override suspend fun savePng(bytes: ByteArray, fileName: String): String = "小票已存到 图片/时账"
    override fun notifyReceipt(summary: DaySummary) {}
}

private val TZ = TimeZone.of("Asia/Shanghai")
private const val DAY = "2026-12-16"
private const val BED = 30

private fun ms(date: String, hm: String): Long {
    val d = date.split("-").map { it.toInt() }
    val t = hm.split(":").map { it.toInt() }
    return LocalDateTime(d[0], d[1], d[2], t[0], t[1], 0).toInstant(TZ).toEpochMilliseconds()
}

private val NOW = ms(DAY, "22:47")

private fun entry(id: Long, tier: Tier, sub: String, minutes: Int, start: String, date: String = DAY): Entry {
    val s = ms(date, start)
    val e = s + minutes * 60_000L
    return Entry(
        id = id, dayKey = date, tier = tier.key, sub = sub, minutes = minutes,
        score = com.shizhang.ledger.domain.scoreOf(minutes, tier),
        startedAt = s, endedAt = e, createdAt = e,
    )
}

private val TODAY_ENTRIES = listOf(
    entry(1, Tier.MAIN, "上课", 90, "08:10"),
    entry(2, Tier.INVEST, "复习", 60, "10:00"),
    entry(3, Tier.FUN, "3A", 40, "13:20"),
    entry(4, Tier.LIFE, "什么都不做", 20, "15:00"),
    entry(5, Tier.CREATE, "做小游戏", 30, "16:10"),
)

private val HISTORY: Map<String, Int> = mapOf(
    "2026-12-01" to 120, "2026-12-02" to 80, "2026-12-03" to -20, "2026-12-04" to 60,
    "2026-12-05" to 200, "2026-12-06" to 0, "2026-12-07" to 140, "2026-12-08" to 95,
    "2026-12-09" to -70, "2026-12-10" to 40, "2026-12-11" to 180, "2026-12-12" to 65,
    "2026-12-13" to -15, "2026-12-14" to 110, "2026-12-15" to 85,
)

private val SUMMARY_15 = DaySummary(
    dayKey = "2026-12-15", yearMonth = "2026-12", net = 85, count = 4, auto = true,
    settledAtHM = "00:30", settledAtMs = ms("2026-12-16", "00:30"),
    income = listOf(ReceiptRow("main", 2, 120, 120)),
    expense = listOf(ReceiptRow("fun", 1, 35, -35)),
    life = ReceiptRow("life", 1, 15, 0),
    funMin = 35,
)

private fun fixture(
    onboardingDone: Boolean = true,
    entries: List<Entry> = TODAY_ENTRIES,
    running: RunningState? = null,
    lastDone: LastDone? = LastDone(none = false, tier = "fun", sub = "3A", min = 40, score = -40),
    withHistory: Boolean = true,
): AppData = AppData(
    onboardingDone = onboardingDone,
    bedMinutes = BED,
    activeDayKey = if (onboardingDone) DAY else "",
    entries = entries,
    running = running,
    lastDone = lastDone,
    history = if (withHistory) HISTORY else emptyMap(),
    summaries = if (withHistory) mapOf("2026-12-15" to SUMMARY_15) else emptyMap(),
    nextEntryId = 6,
)

private var outDir: File = File("screenshots/desktop")
private var scale: Float = 2f

private fun shot(
    name: String,
    data: AppData,
    nowMs: Long = NOW,
    heightDp: Int = 844,
    widthDp: Int = 390,
    setup: (AppViewModel) -> Unit = {},
) {
    val vm = AppViewModel(
        repo = LedgerRepo(MemStorage()),
        host = FakeHost(),
        tz = { TZ },
        clock = { nowMs },
        monetization = false,
        forcedData = data,
    )
    // W11：静帧渲染关闭入场动效，保证截图落在终态
    vm.debugInstant()
    setup(vm)
    val w = (widthDp * scale).roundToInt()
    val h = (heightDp * scale).roundToInt()
    val scene = ImageComposeScene(width = w, height = h, density = Density(scale)) { App(vm) }
    try {
        scene.render(0L)
        // 第二轮：让 LaunchedEffect 的首次组合完成
        val img = scene.render(16_000_000L)
        val data2 = img.encodeToData(EncodedImageFormat.PNG) ?: error("encode failed: $name")
        File(outDir, "$name.png").writeBytes(data2.bytes)
        println("rendered $name -> ${w}x$h")
    } finally {
        scene.close()
    }
}

fun main(args: Array<String>) {
    outDir = File(args.getOrElse(0) { "screenshots/desktop" })
    scale = args.getOrElse(1) { "2" }.toFloat()
    outDir.mkdirs()
    if (args.getOrElse(2) { "screens" } == "window") {
        windowShots()
        return
    }
    if (args.getOrElse(2) { "screens" } == "probe") {
        probeShots()
        return
    }
    if (args.getOrElse(2) { "screens" } == "motion") {
        motionShots()
        return
    }
    if (args.getOrElse(2) { "screens" } == "film") {
        filmShots()
        return
    }

    // W5: 首次启动默认睡点 30（00:30），与 AppData 默认值/设计稿 01_onb1 对齐（原写 0 → 渲染成 00:00）
    val off = AppData(onboardingDone = false, bedMinutes = 30)

    shot("01_onb1", off)
    shot("02_onb2", off) { it.debugPresent(Screen.ONB2) }

    val first = fixture(entries = emptyList(), running = null, lastDone = null, withHistory = false)
    shot("03_pick_first", first) { it.debugPresent(Screen.PICK, PickMeta.FIRST) }

    shot("04_pick_idle", fixture()) { it.debugPresent(Screen.PICK, PickMeta.IDLE) }
    shot("05_pick_again", fixture()) { it.debugPresent(Screen.PICK, PickMeta.AGAIN) }

    val running = RunningState(tier = "fun", sub = "3A", startMs = NOW - 12 * 60_000L, dayKey = DAY)
    shot("06_today_running", fixture(running = running))
    shot("07_today_ended", fixture(running = null))

    val closed = fixture().copy(lastClosedDayKey = "2026-12-15")
    shot("08_receipt", closed) { it.debugPresent(Screen.RECEIPT, receiptDayKey = "2026-12-15") }
    shot("09_sleep", closed) { it.debugPresent(Screen.SLEEP, receiptDayKey = "2026-12-15") }
    shot("10_month", fixture(running = running)) { it.debugPresent(Screen.MONTH) }
    shot("11_month_egg", fixture(running = running)) { it.debugPresent(Screen.MONTH_EGG) }

    shot("12_guide", fixture()) { it.debugPresent(Screen.PICK, PickMeta.IDLE, overlay = OverlayState.Guide) }
    shot("13_backfill", fixture()) { it.debugPresent(Screen.TODAY, overlay = OverlayState.Backfill("main", 30)) }
    shot("14_edit", fixture()) { it.debugPresent(Screen.TODAY, overlay = OverlayState.Edit(3, "fun")) }
    shot("15_pro", fixture()) { it.openPro() }

    // 深色晚安页单独一张（原样已含 09_sleep）
    println("done: ${outDir.absolutePath}")
}

/** W10 验证用：7+1 票板在 720 / 640 高与 360 宽度、以及自定义面板三种状态。 */
private fun probeShots() {
    val custom = listOf(
        CustomCategory("c1", "副业", 0.75, 0xFF2D58AE, defaultSub = "副业", createdAt = 1),
        CustomCategory("c2", "练琴", -0.25, 0xFF7B4E86, defaultSub = "练琴", createdAt = 2),
    )
    val withCustom = fixture().copy(customCategories = custom, nextCustomId = 3)
    shot("p1_pick_720", fixture(), heightDp = 720) { it.debugPresent(Screen.PICK, PickMeta.IDLE) }
    shot("p2_pick_640", fixture(), heightDp = 640) { it.debugPresent(Screen.PICK, PickMeta.IDLE) }
    shot("p3_pick_360x640", fixture(), heightDp = 640, widthDp = 360) { it.debugPresent(Screen.PICK, PickMeta.IDLE) }
    shot("p4_pick_with_custom", withCustom) { it.debugPresent(Screen.PICK, PickMeta.IDLE) }
    shot("p5_custom_empty", fixture()) { it.debugPresent(Screen.PICK, PickMeta.IDLE, overlay = OverlayState.Custom) }
    shot("p6_custom_create", fixture()) { it.debugPresent(Screen.PICK, PickMeta.IDLE, overlay = OverlayState.Custom); it.gotoCustomMode(1) }
    shot("p7_custom_list", withCustom) { it.debugPresent(Screen.PICK, PickMeta.IDLE, overlay = OverlayState.Custom) }
    shot("p8_weights", fixture()) { it.debugPresent(Screen.PICK, PickMeta.IDLE, overlay = OverlayState.Custom); it.gotoCustomMode(2) }
    // 自定义分类的今日账：entry 用手工 score（25 分钟 × 0.75 → 19）
    val customEntry = Entry(1, DAY, "c1", "副业", 25, 19, NOW - 25 * 60_000L, NOW, NOW)
    shot("p9_today_custom", withCustom.copy(entries = listOf(customEntry), nextEntryId = 2))
    val closedCustom = withCustom.copy(
        lastClosedDayKey = "2026-12-15",
        summaries = mapOf("2026-12-15" to DaySummary(
            dayKey = "2026-12-15", yearMonth = "2026-12", net = 19, count = 1, auto = true,
            settledAtHM = "00:30", settledAtMs = ms("2026-12-16", "00:30"),
            income = listOf(ReceiptRow("c1", 1, 25, 19, "副业", 0xFF2D58AE)), funMin = 0,
        )),
    )
    shot("p10_receipt_custom", closedCustom) { it.debugPresent(Screen.RECEIPT, receiptDayKey = "2026-12-15") }
}
/** W11 验证用：关掉静帧模式，按 60fps 虚拟时间轴推进，抓取面板入场/退场/屏间过渡/三页切换的中间帧与落稳帧。 */
private fun motionShots() {
    val vm = AppViewModel(
        repo = LedgerRepo(MemStorage()),
        host = FakeHost(),
        tz = { TZ },
        clock = { NOW },
        monetization = false,
        forcedData = fixture(),
    )
    vm.debugPresent(Screen.PICK, PickMeta.IDLE)
    vm.debugAnimate()
    val scene = ImageComposeScene(width = 390, height = 844, density = Density(1f)) { App(vm) }
    // 时间点全部对齐 16ms 帧网格
    val captures = mapOf(
        16L to "m0_pick_idle",
        224L to "m1_open_016ms",
        256L to "m2_open_048ms",
        304L to "m3_open_096ms",
        368L to "m4_open_160ms",
        528L to "m5_open_320ms",
        912L to "m6_open_settled",
        1024L to "m7_close_016ms",
        1072L to "m8_close_064ms",
        1120L to "m9_close_112ms",
        1200L to "m10_close_done",
        1328L to "m11_backfill_016ms",
        1360L to "m12_backfill_048ms",
        1408L to "m13_backfill_096ms",
        1472L to "m14_backfill_160ms",
        1712L to "m15_backfill_400ms",
        2208L to "m16_backfill_settled",
        2320L to "m17_custom_016ms",
        2368L to "m18_custom_064ms",
        2512L to "m19_custom_208ms",
        2912L to "m20_custom_settled",
        3024L to "m21_mode_016ms",
        3056L to "m22_mode_048ms",
        3104L to "m23_mode_096ms",
        3168L to "m24_mode_160ms",
        3504L to "m25_mode_settled",
        3616L to "m26_weights_016ms",
        3664L to "m27_weights_064ms",
        3904L to "m28_weights_settled",
    )
    try {
        var t = 0L
        while (t <= 4000L) {
            when (t) {
                208L -> vm.openCustom()
                1008L -> vm.closeOverlay()
                1312L -> { vm.debugPresent(Screen.TODAY, overlay = OverlayState.Backfill("main", 30)); vm.debugAnimate() }
                2304L -> { vm.debugPresent(Screen.PICK, PickMeta.IDLE, overlay = OverlayState.Custom); vm.debugAnimate() }
                3008L -> vm.gotoCustomMode(1)
                3600L -> vm.gotoCustomMode(2)
            }
            // ImageComposeScene 不会替外部状态写自动广播 apply 通知，这里手动补一帧
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            val img = scene.render(t * 1_000_000L)
            captures[t]?.let { name ->
                val png = img.encodeToData(EncodedImageFormat.PNG) ?: error("encode failed: $name")
                File(outDir, "$name.png").writeBytes(png.bytes)
                println("motion frame $name @ ${t}ms")
            }
            t += 16L
        }
    } finally {
        scene.close()
    }
}

/** W12 演示片：按 60fps 连续输出真实 Compose 帧（JPEG 序列），再用 ffmpeg 编码成 MP4。 */
/** W13 演示片：按 60fps 连续输出真实 Compose 帧（JPEG 序列），向场景注入真实鼠标悬停/按下/抬起；
 *  同时写出每段的光标轨迹 JSON，供后期在视频里叠一枚演示光标（Compose 离屏帧本身不含系统指针）。 */
private class FilmCursor(val events: MutableMap<Int, (ImageComposeScene) -> Unit>) {
    private val track = sortedMapOf<Int, Pair<Float, Float>>()
    private var entered = false

    private fun timeMs(f: Int) = f * 1000L / 60L

    private fun ensureMove(s: ImageComposeScene, x: Float, y: Float, f: Int) {
        if (!entered) {
            entered = true
            s.sendPointerEvent(PointerEventType.Enter, Offset(x, y), timeMillis = timeMs(f), type = PointerType.Mouse)
        }
        s.sendPointerEvent(PointerEventType.Move, Offset(x, y), timeMillis = timeMs(f), type = PointerType.Mouse)
        track[f] = x to y
    }

    fun place(x: Float, y: Float, f: Int) {
        events[f] = { s -> ensureMove(s, x, y, f) }
    }

    fun glide(f0: Int, f1: Int, x0: Float, y0: Float, x1: Float, y1: Float) {
        for (f in f0..f1) {
            val u = (f - f0).toFloat() / (f1 - f0).coerceAtLeast(1)
            val e = u * u * (3f - 2f * u)
            val x = x0 + (x1 - x0) * e
            val y = y0 + (y1 - y0) * e
            place(x, y, f)
        }
    }

    fun press(x: Float, y: Float, f: Int) {
        events[f] = { s ->
            ensureMove(s, x, y, f)
            s.sendPointerEvent(
                PointerEventType.Press, Offset(x, y), timeMillis = timeMs(f), type = PointerType.Mouse,
                buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary,
            )
        }
    }

    fun release(x: Float, y: Float, f: Int) {
        events[f] = { s ->
            s.sendPointerEvent(
                PointerEventType.Release, Offset(x, y), timeMillis = timeMs(f), type = PointerType.Mouse,
                buttons = PointerButtons(), button = PointerButton.Primary,
            )
            track[f] = x to y
        }
    }

    /** 按住拖动：f0 按下，f0+1..f1 带着主键持续 Move，f1+2 松开。 */
    fun drag(f0: Int, f1: Int, x: Float, y0: Float, y1: Float) {
        press(x, y0, f0)
        for (f in (f0 + 1)..f1) {
            val u = (f - f0).toFloat() / (f1 - f0).coerceAtLeast(1)
            val y = y0 + (y1 - y0) * u
            events[f] = { s ->
                s.sendPointerEvent(
                    PointerEventType.Move, Offset(x, y), timeMillis = timeMs(f), type = PointerType.Mouse,
                    buttons = PointerButtons(isPrimaryPressed = true),
                )
                track[f] = x to y
            }
        }
        release(x, y1, f1 + 2)
    }

    fun save(prefix: String) {
        val sb = StringBuilder("""{"w":390,"h":844,"track":[""")
        var first = true
        for ((f, p) in track) {
            if (!first) sb.append(',')
            first = false
            sb.append("[${f},${p.first},${p.second}]")
        }
        sb.append("]}")
        File(outDir, "cursor_$prefix.json").writeText(sb.toString())
    }
}

private fun filmShots() {
    outDir.mkdirs()
    // 390×844 下 PICK 票板 8 行票心：TopBar 46 + spacer 42 + hero 200 + 行高 52 + gap 6
    val pickRowY = { i: Int -> 314f + 58f * i }

    fun newVm(data: AppData): AppViewModel = AppViewModel(
        repo = LedgerRepo(MemStorage()),
        host = FakeHost(),
        tz = { TZ },
        clock = { NOW },
        monetization = false,
        forcedData = data,
    )

    fun clip(prefix: String, vm: AppViewModel, totalFrames: Int, cursor: FilmCursor) {
        val scene = ImageComposeScene(width = 390, height = 844, density = Density(1f)) { App(vm) }
        try {
            for (i in 0 until totalFrames) {
                cursor.events[i]?.invoke(scene)
                // ImageComposeScene 不会替外部状态写自动广播 apply 通知，这里手动补一帧
                androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
                val img = scene.render(i * 1_000_000_000L / 60L)
                val jpg = img.encodeToData(EncodedImageFormat.JPEG, 92) ?: error("encode failed: $prefix $i")
                File(outDir, "${prefix}_${i.toString().padStart(4, '0')}.jpg").writeBytes(jpg.bytes)
            }
            cursor.save(prefix)
            println("film clip $prefix: $totalFrames frames")
        } finally {
            scene.close()
        }
    }

    val f = { ms: Int -> ms * 60 / 1000 }

    // 片段 1（5.0s）：PICK 指针悬停「成长」→ 滑到「健康」→ 回到「成长」→ 鼠标按下/松开选票
    // 展示 W14：悬停托起 10dp/4.2% + 3D 微倾 + 指针暖光 + 图标轻转 + 其余票退开；按下缩 7.5%；
    // 松手弹起/闪白/高光带，120ms 后票根矩形「唰」成整屏分类色幕布（巨幅汇率/分类名从纸面里显出）→
    // 幕布带视差上提退场，露出今日页（0.982→1 轻微迎上）。
    run {
        val vm = newVm(fixture())
        vm.debugPresent(Screen.PICK, PickMeta.IDLE)
        vm.debugAnimate()
        val c = FilmCursor(mutableMapOf())
        val gy = pickRowY(1)
        val hy = pickRowY(2)
        c.place(20f, 200f, 0)
        c.glide(4, 34, 20f, 200f, 160f, gy)
        c.glide(70, 96, 160f, gy, 150f, hy)
        c.glide(124, 150, 150f, hy, 170f, gy)
        c.press(170f, gy, 166)
        c.release(170f, gy, 174)
        clip("v1_pick", vm, 300, c)
    }

    // 片段 2（8.0s）：指针悬停「自定义」并点开 → 面板从屏幕底部弹簧滑入、PICK 票板缩成背后圆角卡片 →
    // 三页弹簧横推 → 悬停/点击 ＋（0.5→0.75→1.0，数值连续冲高回落）→ 悬停/点击第 6 个色点（选中圈弹出）→
    // 权重页悬停/点击第一行 ＋（+1→+1.25）→ 关闭（面板下滑淡出、底页弹回）。
    run {
        val vm = newVm(fixture())
        vm.debugPresent(Screen.PICK, PickMeta.IDLE)
        vm.debugAnimate()
        val c = FilmCursor(mutableMapOf())
        val cy = pickRowY(7)
        c.place(30f, 800f, 0)
        c.glide(4, 26, 30f, 800f, 180f, cy)
        c.press(180f, cy, 46)
        c.release(180f, cy, 54)
        c.glide(112, 138, 180f, cy, 350f, 665f)
        c.press(350f, 665f, 154)
        c.release(350f, 665f, 162)
        c.glide(196, 220, 350f, 665f, 216f, 741f)
        c.press(216f, 741f, 232)
        c.release(216f, 741f, 240)
        c.glide(268, 292, 216f, 741f, 350f, 665f)
        c.press(350f, 665f, 300)
        c.release(350f, 665f, 308)
        c.glide(384, 406, 350f, 665f, 336f, 455f)
        c.press(336f, 455f, 420)
        c.release(336f, 455f, 428)
        c.events[112] = { vm.gotoCustomMode(1) }
        c.events[330] = { vm.gotoCustomMode(0) }
        c.events[372] = { vm.gotoCustomMode(2) }
        c.events[448] = { vm.closeOverlay() }
        clip("v2_sheet", vm, 480, c)
    }

    // 片段 3（5.3s）：TODAY 打开「补一笔」→ 底页缩成卡片、面板整块不透明弹簧上滑 → 指针悬停「成长」行（底色淡入/色条长出/右移）→
    // 移到 ＋ 悬停并点击两次（30→45→60，数值连续冲高回落）→ 90′ 预设（60→90）→ × 关闭（面板整块滑下、底页弹回）。
    run {
        val vm = newVm(fixture())
        vm.debugPresent(Screen.TODAY)
        vm.debugAnimate()
        val c = FilmCursor(mutableMapOf())
        c.place(30f, 420f, 0)
        c.events[12] = { vm.openBackfill() }
        c.glide(18, 36, 30f, 420f, 150f, 428f)
        c.glide(58, 72, 150f, 428f, 350f, 707f)
        c.press(350f, 707f, 84)
        c.release(350f, 707f, 92)
        c.press(350f, 707f, 132)
        c.release(350f, 707f, 140)
        c.glide(164, 190, 350f, 707f, 291f, 757f)
        c.press(291f, 757f, 198)
        c.release(291f, 757f, 206)
        c.glide(232, 256, 291f, 757f, 350f, 325f)
        c.press(350f, 325f, 262)
        c.release(350f, 325f, 270)
        clip("v3_backfill", vm, 320, c)
    }

    // 片段 4（2.5s）：直接拖拽关闭——TODAY 打开「补一笔」→ 指针移到顶部把手 → 按住向下拖 174px（底页随手退暗）→
    // 松手后由退场弹簧接着滑出屏幕、TODAY 卡片弹回。展示 Apple 式的直接操作与惯性放行。
    run {
        val vm = newVm(fixture())
        vm.debugPresent(Screen.TODAY)
        vm.debugAnimate()
        val c = FilmCursor(mutableMapOf())
        c.place(30f, 420f, 0)
        c.events[6] = { vm.openBackfill() }
        c.glide(24, 40, 30f, 420f, 195f, 296f)
        c.drag(44, 78, 195f, 296f, 470f)
        clip("v4_dismiss", vm, 156, c)
    }
    println("film done")
}

/** 1280×720 桌面窗口图：真实 App(vm)（desktop=true → #15120E 深底 + 390dp 内容列居中）离屏渲染。 */
private fun shotWindow(name: String, data: AppData, nowMs: Long = NOW, setup: (AppViewModel) -> Unit = {}) {
    val vm = AppViewModel(
        repo = LedgerRepo(MemStorage()),
        host = FakeHost(),
        tz = { TZ },
        clock = { nowMs },
        monetization = false,
        forcedData = data,
    )
    vm.debugInstant()
    setup(vm)
    val w = 1280
    val h = 720
    val scene = ImageComposeScene(width = w, height = h, density = Density(1f)) { App(vm) }
    try {
        scene.render(0L)
        val img = scene.render(16_000_000L)
        val png = img.encodeToData(EncodedImageFormat.PNG) ?: error("encode failed: $name")
        File(outDir, "$name.png").writeBytes(png.bytes)
        println("rendered window $name -> ${w}x${h}")
    } finally {
        scene.close()
    }
}

private fun windowShots() {
    // W5: 首次启动默认睡点 30（00:30），与 AppData 默认值/设计稿 01_onb1 对齐（原写 0 → 渲染成 00:00）
    val off = AppData(onboardingDone = false, bedMinutes = 30)
    val first = fixture(entries = emptyList(), running = null, lastDone = null, withHistory = false)
    shotWindow("01_onb1", off)
    shotWindow("02_pick_first", first) { it.debugPresent(Screen.PICK, PickMeta.FIRST) }
    val running = RunningState(tier = "fun", sub = "3A", startMs = NOW - 12 * 60_000L, dayKey = DAY)
    shotWindow("03_today_running", fixture(running = running))
    shotWindow("04_today_ended", fixture(running = null))
    val closed = fixture().copy(lastClosedDayKey = "2026-12-15")
    shotWindow("05_receipt", closed) { it.debugPresent(Screen.RECEIPT, receiptDayKey = "2026-12-15") }
    shotWindow("06_month", fixture(running = running)) { it.debugPresent(Screen.MONTH) }
    shotWindow("07_backfill", fixture()) { it.debugPresent(Screen.TODAY, overlay = OverlayState.Backfill("main", 30)) }
    shotWindow("08_guide", fixture()) { it.debugPresent(Screen.PICK, PickMeta.IDLE, overlay = OverlayState.Guide) }
}
