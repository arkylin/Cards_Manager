package com.cardsmanager.app.model

import java.text.Collator
import java.util.Locale

/**
 * 卡片显示顺序：先按手动排序值升序，值相同时按名称拼音，最后用 id 兜底保证稳定。
 * Collator 不是线程安全的，所以每次构造一个比较器。
 */
object CardOrdering {
    fun comparator(): Comparator<CardRecord> {
        val collator = Collator.getInstance(Locale.CHINA)
        return Comparator { left, right ->
            val byOrder = left.sortOrder.compareTo(right.sortOrder)
            if (byOrder != 0) return@Comparator byOrder
            val byName = collator.compare(left.name, right.name)
            if (byName != 0) return@Comparator byName
            left.id.compareTo(right.id)
        }
    }

    fun sorted(cards: List<CardRecord>): List<CardRecord> = cards.sortedWith(comparator())

    /** 拖拽排序后按新顺序重新编号，让写回的顺序就是用户看到的顺序。 */
    fun renumber(cards: List<CardRecord>): List<CardRecord> =
        cards.mapIndexed { index, card ->
            if (card.sortOrder == index) card else card.copy(sortOrder = index)
        }
}

