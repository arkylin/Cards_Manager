package com.cardsmanager.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardStackLayoutTest {

    private val cardHeight = 1000f
    private val overlap = 40f

    private fun metrics(fullSlices: Boolean): StackMetrics {
        val peek = if (fullSlices) cardHeight else 300f
        return StackMetrics(
            cardHeightPx = cardHeight,
            peekPx = peek,
            collapsedPx = peek + overlap,
            spacingPx = -overlap,
            gapPx = overlap * 2
        )
    }

    @Test
    fun fullCardModeStacksEveryCardAtFullHeight() {
        val tops = stackTops(
            order = listOf("a", "b", "c"),
            selectedId = null,
            stacked = true,
            fullSlices = true,
            metrics = metrics(fullSlices = true)
        )

        // 整卡：每张只被下一张压住 overlap 那一小条
        assertEquals(0f, tops["a"]!!, 0.01f)
        assertEquals(960f, tops["b"]!!, 0.01f)
        assertEquals(1920f, tops["c"]!!, 0.01f)
    }

    @Test
    fun sliceHeightCompressesTheCardsBehindTheLastOne() {
        val tops = stackTops(
            order = listOf("a", "b", "c"),
            selectedId = null,
            stacked = true,
            fullSlices = false,
            metrics = metrics(fullSlices = false)
        )

        // 100dp 切片：前两张在列里只占 340（露出 300 + 被压 40），再扣掉 40 的负间距
        assertEquals(0f, tops["a"]!!, 0.01f)
        assertEquals(300f, tops["b"]!!, 0.01f)
        // c 是最后一张，整卡 1000 高
        assertEquals(600f, tops["c"]!!, 0.01f)
    }

    @Test
    fun stackedTopsSitAbovePavedTops() {
        val stacked = stackTops(listOf("a", "b", "c"), null, true, false, metrics(false))
        val paved = stackTops(listOf("a", "b", "c"), null, false, false, metrics(false))

        // 平铺时每张都完整、间距为正，所以每张都比堆叠时靠下
        assertTrue(paved["b"]!! > stacked["b"]!!)
        assertTrue(paved["c"]!! > stacked["c"]!!)
    }

    @Test
    fun selectedCardIsAlwaysFullHeightAndGetsExtraGap() {
        val tops = stackTops(
            order = listOf("a", "b", "c"),
            selectedId = "b",
            stacked = true,
            fullSlices = false,
            metrics = metrics(fullSlices = false)
        )

        // a 折叠 340；b 展开 1000，扣掉 40 负间距后再多留一个 gap（80）
        assertEquals(0f, tops["a"]!!, 0.01f)
        assertEquals(300f, tops["b"]!!, 0.01f)
        assertEquals(300f + 1000f - 40f + 80f, tops["c"]!!, 0.01f)
    }

    @Test
    fun lastCardIsFullEvenInSliceMode() {
        val tops = stackTops("abcd".map { it.toString() }, null, true, false, metrics(false))

        // 最后一张下面没有卡压着，必须整张显示：与上一张的间距 = 340 - 40 负间距
        val gapToLast = tops["d"]!! - tops["c"]!!
        assertEquals(300f, gapToLast, 0.01f)
        assertTrue(isFullHeightItem(3, "d", 3, null, true, false))
    }

    @Test
    fun visibleCenterUsesOnlyThePeekHeightForSlices() {
        val bounds = 500f to 1000f

        // 折叠切片只露 300：中心是 500 + 150
        assertEquals(650f, visibleCenter(bounds, 300f, full = false), 0.01f)
        // 整卡：中心是 500 + 500
        assertEquals(1000f, visibleCenter(bounds, 300f, full = true), 0.01f)
    }

    @Test
    fun everyFullHeightRuleHoldsForEachMode() {
        val modes = listOf(true to false, true to true, false to false, false to true)
        modes.forEach { (stacked, fullSlices) ->
            val tops = stackTops(
                order = listOf("a", "b"),
                selectedId = null,
                stacked = stacked,
                fullSlices = fullSlices,
                metrics = metrics(fullSlices)
            )
            // 单张或两张的卡堆里，第二张永远是最后一张，必须整高
            assertTrue(tops["b"]!! >= if (stacked && !fullSlices) 300f else 960f)
        }
    }
}
