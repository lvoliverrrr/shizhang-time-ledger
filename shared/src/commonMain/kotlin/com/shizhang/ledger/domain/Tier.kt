package com.shizhang.ledger.domain

import com.shizhang.ledger.data.CustomCategory
import kotlin.math.abs

/**
 * W10 七分类（原五档汇率扩容）。
 * 命名口径：2 字、事务性、中性，褒贬交给权重；第一个例项即默认计时名。
 * 顺序：正事 / 成长 / 健康 / 生活 / 关系 / 兴趣 / 消遣（票根板顺序）。
 * 旧 key（main/invest/life/create/fun）保持不变，历史账目无需迁移。
 */
enum class Tier(
    val key: String,
    val cn: String,
    val rate: Double,
    val rateLabel: String,
    val color: Long,
    val defaultSub: String,
    val eg: String,
    val icon: String,
) {
    MAIN("main", "正事", 1.0, "+1", 0xFF1E6B4E, "上课", "上课 · 上班 · 作业 · 实习 · 开会", "main"),
    INVEST("invest", "成长", 0.5, "+0.5", 0xFF2D58AE, "学技能", "学技能 · 读书 · 复习 · 练习", "invest"),
    HEALTH("health", "健康", 0.5, "+0.5", 0xFF2A7F7A, "健身", "健身 · 跑步 · 散步 · 冥想 · 早睡", "health"),
    LIFE("life", "生活", 0.0, "0", 0xFF8E8573, "睡觉", "睡觉 · 吃饭 · 洗漱 · 通勤 · 家务", "life"),
    RELATION("relation", "关系", 0.0, "0", 0xFF7B4E86, "家人", "家人 · 朋友 · 约会 · 约饭 · 照护", "relation"),
    CREATE("create", "兴趣", -0.5, "−0.5", 0xFFC68018, "做小游戏", "写小说 · 做游戏 · 剪片 · 画画 · 乐器", "create"),
    FUN("fun", "消遣", -1.0, "−1", 0xFFC5402C, "3A", "3A · 刷手机 · 追剧 · 短视频 · 瞎逛", "fun");

    companion object {
        fun of(key: String?): Tier? = entries.firstOrNull { it.key == key }
        fun name(key: String?): String = of(key)?.cn ?: key.orEmpty()
    }
}

/** 票根板顺序。 */
val RATE_ORDER: List<Tier> = listOf(
    Tier.MAIN, Tier.INVEST, Tier.HEALTH, Tier.LIFE, Tier.RELATION, Tier.CREATE, Tier.FUN,
)

val INCOME_TIERS: List<Tier> = listOf(Tier.MAIN, Tier.INVEST, Tier.HEALTH)
val EXPENSE_TIERS: List<Tier> = listOf(Tier.CREATE, Tier.FUN)
val NEUTRAL_TIERS: List<Tier> = listOf(Tier.LIFE, Tier.RELATION)

/** 自定义分类可选的 8 个低饱和票根色。 */
val CUSTOM_COLORS: List<Long> = listOf(
    0xFF1E6B4E, 0xFF2D58AE, 0xFF2A7F7A, 0xFF7B4E86,
    0xFFC68018, 0xFFC5402C, 0xFF8E8573, 0xFF6B4F3A,
)

/** 权重（每分钟得分）文本：+1 / +0.5 / 0 / −0.25 / −2。 */
fun rateLabelOf(rate: Double): String {
    val cents = jsRound(rate * 100)
    if (cents == 0) return "0"
    val a = abs(cents)
    val whole = a / 100
    val frac = a % 100
    val num = when {
        frac == 0 -> "$whole"
        frac % 10 == 0 -> "$whole.${frac / 10}"
        else -> "$whole.${pad2(frac)}"
    }
    return if (cents < 0) "−$num" else "+$num"
}

/** 运行期统一分类视图：7 个内置 + 用户自定义，内置权重可被覆盖。 */
data class Category(
    val key: String,
    val cn: String,
    val rate: Double,
    val rateLabel: String,
    val color: Long,
    val defaultSub: String,
    val eg: String,
    val icon: String,
    val builtin: Boolean,
) {
    /** 是否为「消遣」档（唯一显示「还能玩到 HH:MM」的负分档）。 */
    val isFun: Boolean get() = key == "fun"
}

fun Tier.toCategory(override: Double? = null): Category {
    val r = (override ?: rate).let { (kotlin.math.round(it * 4.0) / 4.0) }
    return Category(key, cn, r, rateLabelOf(r), color, defaultSub, eg, icon, true)
}

fun CustomCategory.toCategory(): Category {
    val r = (kotlin.math.round(rate * 4.0) / 4.0)
    return Category(
        key = key, cn = name, rate = r, rateLabel = rateLabelOf(r), color = color,
        defaultSub = defaultSub.ifBlank { name }, eg = "自定义分类", icon = icon.ifBlank { "custom" }, builtin = false,
    )
}

/** 分类目录：内置 7 个（套用权重覆盖）+ 自定义列表。 */
class Catalog(
    customs: List<CustomCategory> = emptyList(),
    overrides: Map<String, Double> = emptyMap(),
) {
    val builtin: List<Category> = RATE_ORDER.map { it.toCategory(overrides[it.key]) }
    val custom: List<Category> = customs.sortedBy { it.createdAt }.map { it.toCategory() }
    val all: List<Category> = builtin + custom
    private val byKeyMap: Map<String, Category> = all.associateBy { it.key }

    fun byKey(key: String?): Category? = if (key == null) null else byKeyMap[key]
    fun rateOf(key: String?): Double = byKey(key)?.rate ?: 0.0
    fun name(key: String?): String = byKey(key)?.cn ?: (key ?: "")

    companion object {
        val NONE: Catalog = Catalog()
    }
}

/** 把 (名称, 分钟) 转成每小时文本，例如 +30 / 时。 */
fun ratePerHourText(rate: Double): String = when {
    rate > 0 -> "+${jsRound(rate * 60)} 分 / 时"
    rate < 0 -> "−${jsRound(abs(rate) * 60)} 分 / 时"
    else -> "0 分 / 时"
}