package com.cardsmanager.app.model

/**
 * 回收站筛选：卡包里显示未移入垃圾桶的卡，设置页的回收站显示移入的那批。
 * 抽成纯函数，CardStore 直接调，单测不用起 Android 环境。
 */
object CardTrash {
    /** 卡包首页要显示的卡片，保持原有顺序。 */
    fun active(cards: List<CardRecord>): List<CardRecord> =
        cards.filter { it.trashedAt == null }

    /** 回收站里的卡片，最近移入的排在前面。 */
    fun trashed(cards: List<CardRecord>): List<CardRecord> =
        cards.filter { it.trashedAt != null }
            .sortedByDescending { it.trashedAt ?: 0L }
}
