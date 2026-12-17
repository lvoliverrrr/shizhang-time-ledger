package com.shizhang.ledger.domain

import com.shizhang.ledger.data.DaySummary
import com.shizhang.ledger.data.Entry
import com.shizhang.ledger.data.ReceiptRow
import kotlin.math.abs
import kotlin.math.floor

/** 与 JS Math.round 一致：半整数向 +∞ 取整。 */
fun jsRound(x: Double): Int = floor(x + 0.5).toInt()

fun scoreOf(minutes: Int, tier: Tier): Int = jsRound(minutes * tier.rate)

/** 按每分钟得分（权重）算分：自定义分类与权重覆盖走这里。 */
fun scoreOf(minutes: Int, rate: Double): Int = jsRound(minutes * rate)

/** 正数带 +，负数用全角减号 −，零显示 0。 */
fun signed(n: Int): String = if (n > 0) "+$n" else if (n < 0) "−${abs(n)}" else "0"

fun pad2(n: Int): String = if (n < 10) "0$n" else "$n"

fun pad3(n: Int): String = when {
    n < 10 -> "00$n"
    n < 100 -> "0$n"
    else -> "$n"
}

fun hmFromMin(m: Int): String {
    val t = ((m % 1440) + 1440) % 1440
    return pad2(t / 60) + ":" + pad2(t % 60)
}

fun secToClock(s: Long): String {
    val v = if (s < 0) 0 else s
    val h = v / 3600
    val m = (v % 3600) / 60
    val sec = v % 60
    return pad2(h.toInt()) + ":" + pad2(m.toInt()) + ":" + pad2(sec.toInt())
}

fun entriesScore(entries: List<Entry>): Int = entries.sumOf { it.score }

fun runningMinutes(startMs: Long, nowMs: Long): Int {
    val sec = (nowMs - startMs) / 1000
    return if (sec < 60) 0 else (sec / 60).toInt()
}

/** 计时中的实时得分：按 catalog 里的权重算（含自定义分类与权重覆盖）。 */
fun runningScore(tier: String?, minutes: Int, catalog: Catalog = Catalog.NONE): Int {
    val rate = catalog.rateOf(tier)
    return scoreOf(minutes, rate)
}

fun netNow(
    entries: List<Entry>,
    runningTier: String?,
    runningStartMs: Long?,
    nowMs: Long,
    catalog: Catalog = Catalog.NONE,
): Int {
    val live = if (runningTier != null && runningStartMs != null) {
        runningScore(runningTier, runningMinutes(runningStartMs, nowMs), catalog)
    } else 0
    return entriesScore(entries) + live
}

enum class StampClass { UP, NEUTRAL, NEG }

data class StampInfo(val title: String, val cls: StampClass)

fun stampInfo(net: Int): StampInfo = when {
    net >= 180 -> StampInfo("时间富翁", StampClass.UP)
    net >= 60 -> StampInfo("今日盈余", StampClass.UP)
    net > -60 -> StampInfo("收支平衡", StampClass.NEUTRAL)
    net > -180 -> StampInfo("今日赤字", StampClass.NEG)
    else -> StampInfo("时间负翁", StampClass.NEG)
}

data class TierTotal(var min: Int = 0, var score: Int = 0, var count: Int = 0)

/** 按分类 key 汇总；已知分类按目录顺序预置 0，未知 key（已删除的自定义分类）也保留在结果里。 */
fun tierTotals(entries: List<Entry>, catalog: Catalog = Catalog.NONE): Map<String, TierTotal> {
    val m = LinkedHashMap<String, TierTotal>()
    for (c in catalog.all) m[c.key] = TierTotal()
    for (e in entries) {
        val t = m.getOrPut(e.tier) { TierTotal() }
        t.min += e.minutes
        t.score += e.score
        t.count += 1
    }
    return m
}

fun rateHour(rate: Double): String = when {
    rate > 0 -> "+${jsRound(rate * 60)} / 时"
    rate < 0 -> "−${jsRound(kotlin.math.abs(rate) * 60)} / 时"
    else -> "0 分"
}

/** 计时中票底提示。nowMinutesOfDay 用于消遣档的「还能玩到 HH:MM」。 */
fun runHint(
    tierKey: String,
    net: Int,
    nowMinutesOfDay: Int,
    catalog: Catalog = Catalog.NONE,
): String {
    val cat = catalog.byKey(tierKey) ?: return ""
    val rate = cat.rate
    return when {
        rate == 0.0 -> "不记分，慢慢来"
        rate > 0 -> "每小时 +${jsRound(rate * 60)} 分"
        net > 0 -> {
            val mins = floor(net / abs(rate)).toInt()
            if (cat.isFun) "还能玩到 ${hmFromMin(nowMinutesOfDay + mins)}" else "还能做 $mins 分钟"
        }
        net == 0 -> "再继续就透支了"
        else -> "已透支 ${-net} 分 · 回正需 ${-net} 分钟正事"
    }
}

data class NextInfo(val text: String, val pct: Float, val negative: Boolean)

fun nextInfo(net: Int): NextInfo {
    if (net < 0) {
        val x = -net
        return NextInfo("回正：$x 分钟正事，或 ${x * 2} 分钟成长", 0f, true)
    }
    val next = (net / 60 + 1) * 60
    val pct = (net.toFloat() / next * 100f).coerceIn(0f, 100f)
    return NextInfo("再赚 ${next - net} 分，解锁 ${next / 60} 小时 3A", pct, false)
}

/** "还能玩 …" 这一行拆成纯文本（带高亮数字的部分由 UI 拼）。 */
data class PlayLine(val before: String, val big: String, val mid: String, val big2: String?, val after: String, val red: Boolean)

fun playLine(net: Int): PlayLine = if (net < 0) {
    PlayLine("还能玩 ", "0", " 分钟 · 已透支 ", "${-net}", " 分", true)
} else {
    PlayLine("还能玩 ", "$net", " 分钟 3A，或 ", "${net * 2}", " 分钟兴趣", false)
}

fun doneLine(tierKey: String?): String = when (tierKey) {
    "fun" -> "玩就玩了。接下来呢？"
    "main" -> "收好了。下一件？"
    "invest" -> "又攒了一点。接下来呢？"
    "health" -> "身体记住了。接下来呢？"
    "relation" -> "见过面了。接下来呢？"
    "create" -> "做出来了。下一件？"
    "life" -> "歇够了？接下来做什么？"
    else -> "记下了。接下来呢？"
}

data class ReceiptBudget(val big: Int, val unit: String, val sub: String, val next: String)

fun receiptBudget(net: Int): ReceiptBudget = when {
    net > 0 -> {
        val next = (net / 60 + 1) * 60
        ReceiptBudget(net, "分钟 3A", "或 ${net * 2} 分钟兴趣", "再赚 ${next - net} 分，解锁 ${next / 60} 小时 3A")
    }
    net == 0 -> ReceiptBudget(0, "分钟 3A", "先赚一点，再开玩", "再赚 60 分，解锁 1 小时 3A")
    else -> ReceiptBudget(0, "分钟", "已透支 ${-net} 分", "")
}

fun judgeText(net: Int, funMin: Int, hasEntries: Boolean): String = when {
    net < 0 -> "今天透支 ${-net} 分。欠条已开，明天先还。"
    net == 0 && !hasEntries -> "今天什么都没记。票是空的，也算一种诚实。"
    net == 0 -> "收支平衡，没赚也没欠。明天从第一件开始。"
    net < 60 -> "今天小赚 $net 分，刚好够玩 $net 分钟 3A。"
    funMin == 0 -> "今天净赚 $net 分，几乎没怎么玩。记得花点。"
    else -> "今天净赚 $net 分。玩了 $funMin 分钟，也挣回了 $net 分钟——玩得踏实，是种本事。"
}

/** 小票三栏：收入（正权重）/ 支出（负权重）/ 不计分（0 权重）。 */
data class ReceiptRows(
    val income: List<ReceiptRow>,
    val expense: List<ReceiptRow>,
    val neutral: List<ReceiptRow>,
)

/** 把 entries 按权重正负/零汇总成小票行；行内写入展示名与颜色，自定义分类也能上小票。 */
fun buildReceiptRows(entries: List<Entry>, catalog: Catalog = Catalog.NONE): ReceiptRows {
    val tot = tierTotals(entries, catalog)
    val rows = ArrayList<ReceiptRow>()
    val known = HashSet<String>()
    for (c in catalog.all) {
        known.add(c.key)
        val o = tot[c.key] ?: continue
        if (o.min > 0) rows.add(ReceiptRow(c.key, o.count, o.min, o.score, c.cn, c.color))
    }
    // 已删除的自定义分类等未知 key：按历史得分正负归栏，名称兜底为「自定义」
    for ((k, o) in tot) {
        if (k in known || o.min <= 0) continue
        val t = Tier.of(k)
        rows.add(ReceiptRow(k, o.count, o.min, o.score, t?.cn ?: "自定义", t?.color ?: 0xFF8E8573))
    }
    val income = ArrayList<ReceiptRow>()
    val expense = ArrayList<ReceiptRow>()
    val neutral = ArrayList<ReceiptRow>()
    for (r in rows) {
        val cat = catalog.byKey(r.tier)
        when {
            cat != null && cat.rate > 0 -> income.add(r)
            cat != null && cat.rate < 0 -> expense.add(r)
            cat != null -> neutral.add(r)
            r.score > 0 -> income.add(r)
            r.score < 0 -> expense.add(r)
            else -> neutral.add(r)
        }
    }
    return ReceiptRows(income, expense, neutral)
}

fun buildSummary(
    entries: List<Entry>,
    dayKey: String,
    auto: Boolean,
    settledAtHM: String,
    settledAtMs: Long,
    catalog: Catalog = Catalog.NONE,
): DaySummary {
    val rows = buildReceiptRows(entries, catalog)
    val net = entriesScore(entries)
    return DaySummary(
        dayKey = dayKey,
        yearMonth = dayKey.take(7),
        net = net,
        count = entries.size,
        auto = auto,
        settledAtHM = settledAtHM,
        settledAtMs = settledAtMs,
        income = rows.income,
        expense = rows.expense,
        life = rows.neutral.firstOrNull(),
        funMin = tierTotals(entries, catalog)[Tier.FUN.key]?.min ?: 0,
        neutral = rows.neutral,
    )
}

/** 余额天平左右两边的合计：收入=正分之和，支出=负分绝对值之和（自定义分类按实际得分自然归边）。 */
fun scaleSides(summary: DaySummary): Pair<Int, Int> {
    val inc = summary.income.sumOf { it.score }
    val exp = -(summary.expense.sumOf { it.score })
    return inc to exp
}

fun scaleSides(entries: List<Entry>): Pair<Int, Int> {
    var inc = 0
    var exp = 0
    for (e in entries) {
        if (e.score > 0) inc += e.score else if (e.score < 0) exp += -e.score
    }
    return inc to exp
}