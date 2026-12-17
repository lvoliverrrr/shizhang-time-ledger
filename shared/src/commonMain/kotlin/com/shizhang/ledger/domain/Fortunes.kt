package com.shizhang.ledger.domain

data class Fortune(val yi: String, val ji: String)

val FORTUNES: List<Fortune> = listOf(
    Fortune("把最难的先做掉", "睡前再来一把"),
    Fortune("出门晒十分钟太阳", "在桌前刷半天手机"),
    Fortune("给明天留一件小事", "把日程排得满满当当"),
    Fortune("早一点关灯", "拿熬夜当赚到"),
    Fortune("约朋友吃顿饭", "一个人硬扛"),
    Fortune("把旧账翻篇", "为昨天补太多分"),
)

fun fortuneAt(idx: Int): Fortune = FORTUNES[((idx % FORTUNES.size) + FORTUNES.size) % FORTUNES.size]

fun fortuneNo(idx: Int): String = pad2(((idx % FORTUNES.size) + FORTUNES.size) % FORTUNES.size + 1)