package com.shizhang.ledger.data

import kotlinx.serialization.Serializable

/** 用户自定义分类（一级名 + 自定义权重）。key 形如 c1、c2，不复用内置 key。 */
@Serializable
data class CustomCategory(
    val key: String,
    val name: String,
    /** 每分钟得分，范围 -2.0..+2.0，步进 0.25。 */
    val rate: Double,
    val color: Long,
    val icon: String = "custom",
    val defaultSub: String = "",
    val createdAt: Long = 0,
)

@Serializable
data class Entry(
    val id: Long,
    val dayKey: String,
    val tier: String,
    val sub: String,
    val minutes: Int,
    val score: Int,
    val startedAt: Long,
    val endedAt: Long,
    val createdAt: Long,
)

@Serializable
data class LastDone(
    val none: Boolean = true,
    val tier: String? = null,
    val sub: String? = null,
    val min: Int = 0,
    val score: Int = 0,
)

@Serializable
data class RunningState(
    val tier: String,
    val sub: String,
    val startMs: Long,
    val dayKey: String,
    /** W10：开计时时快照的每分钟得分（自定义分类/权重覆盖用）；旧数据为 null 时回退内置 Tier。 */
    val rate: Double? = null,
)

@Serializable
data class ReceiptRow(
    val tier: String,
    val count: Int,
    val min: Int,
    val score: Int,
    /** W10：行内自带展示名与颜色，自定义分类被删除后历史小票仍能显示；旧摘要缺省为空，回退 Tier。 */
    val cn: String = "",
    val color: Long = 0L,
)

/** 一天的结算快照：既用于小票，也用于月账本与晚安页。 */
@Serializable
data class DaySummary(
    val dayKey: String,
    val yearMonth: String,
    val net: Int,
    val count: Int,
    val auto: Boolean,
    val settledAtHM: String,
    val settledAtMs: Long,
    val income: List<ReceiptRow> = emptyList(),
    val expense: List<ReceiptRow> = emptyList(),
    val life: ReceiptRow? = null,
    val funMin: Int = 0,
    /** W10：0 分档（生活 / 关系 / 自建 0 权重）逐行保留；旧摘要无此字段时用 life 兜底。 */
    val neutral: List<ReceiptRow> = emptyList(),
)

@Serializable
data class AppData(
    val version: Int = 1,
    val onboardingDone: Boolean = false,
    val bedMinutes: Int = 30,
    val manualMode: Boolean = false,
    /** 当前逻辑日 key（yyyy-MM-dd）；空串表示尚未初始化。 */
    val activeDayKey: String = "",
    val entries: List<Entry> = emptyList(),
    val running: RunningState? = null,
    val lastDone: LastDone? = null,
    /** 已封账日的净分（dayKey -> net）。 */
    val history: Map<String, Int> = emptyMap(),
    /** 已封账日的完整快照。 */
    val summaries: Map<String, DaySummary> = emptyMap(),
    val lastClosedDayKey: String? = null,
    /** 跨日/闹钟结算后待用户查看的小票。 */
    val pendingReceiptDayKey: String? = null,
    /** 桌面/直发渠道的离线许可码（ECDSA P-256 签名 token）。 */
    val entitlement: String? = null,
    val nextEntryId: Long = 1,
    /** W10：自定义分类（「自定义」一级入口下用户自己扩展）。 */
    val customCategories: List<CustomCategory> = emptyList(),
    /** W10：内置分类的权重覆盖（key -> 每分钟得分），空 = 用默认。 */
    val weightOverrides: Map<String, Double> = emptyMap(),
    val nextCustomId: Int = 1,
)