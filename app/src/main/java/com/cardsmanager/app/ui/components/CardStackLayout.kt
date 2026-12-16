package com.cardsmanager.app.ui.components

/**
 * 卡堆的排布计算。
 *
 * 抽成纯函数有两个原因：一是 Column 的实际排布和让位位移必须用同一套规则，写两遍迟早对不上；
 * 二是「整卡 / 80 / 100 / 120dp」这几种堆叠长度能用单测直接验，不必靠截图。
 */
data class StackMetrics(
    /** 整张卡在列里占的高度。 */
    val cardHeightPx: Float,
    /** 未展开的卡露出的高度（= 堆叠长度，整卡模式下等于 cardHeightPx）。 */
    val peekPx: Float,
    /** 折叠卡在列里占的高度 = 露出高度 + 被下一张压住的部分。 */
    val collapsedPx: Float,
    /** 相邻两张卡之间的间距：堆叠时是负的（负间距 = 层叠）。 */
    val spacingPx: Float,
    /** 展开的卡与其后一张之间额外留出的空隙。 */
    val gapPx: Float
)

/**
 * 哪张卡占「整卡高度」：
 * - 平铺模式每张都完整；
 * - 堆叠长度选了「整卡」时每张都完整；
 * - 展开的那张、以及堆叠的最后一张（下面没有卡压着）也完整。
 */
fun isFullHeightItem(
    index: Int,
    id: String,
    lastIndex: Int,
    selectedId: String?,
    stacked: Boolean,
    fullSlices: Boolean
): Boolean = !stacked || fullSlices || id == selectedId || index >= lastIndex

/**
 * 按给定顺序算出每张卡在列里的 top，用来做拖动让位位移。
 * 规则必须和 Column 完全一致，否则让位会整体偏移。
 */
fun stackTops(
    order: List<String>,
    selectedId: String?,
    stacked: Boolean,
    fullSlices: Boolean,
    metrics: StackMetrics
): Map<String, Float> {
    val tops = HashMap<String, Float>(order.size)
    var y = 0f
    order.forEachIndexed { index, id ->
        val full = isFullHeightItem(index, id, order.lastIndex, selectedId, stacked, fullSlices)
        tops[id] = y
        y += (if (full) metrics.cardHeightPx else metrics.collapsedPx) + metrics.spacingPx
        if (stacked && id == selectedId && index < order.lastIndex) y += metrics.gapPx
    }
    return tops
}

/**
 * 算落位中心时用「看得见那段」的高度：切片只露一截时按露出高度算，
 * 别拿被裁掉的高度去算中心，否则悬停判定会整体偏下。
 */
fun visibleCenter(bounds: Pair<Float, Float>, peekPx: Float, full: Boolean): Float =
    bounds.first + (if (full) bounds.second else minOf(bounds.second, peekPx)) / 2f
