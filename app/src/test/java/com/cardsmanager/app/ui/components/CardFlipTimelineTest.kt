package com.cardsmanager.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class CardFlipTimelineTest {

    @Test
    fun fullFlipHasAStallBeforeSideOn() {
        val keys = flipTimeline(0f, 180f)

        assertEquals(0f, keys.first().angle, 0.001f)
        assertEquals(180f, keys.last().angle, 0.001f)
        assertEquals(4, keys.size)

        // 中间两个关键帧角度相同 = 那一段时间角度不变，就是「被捏住」的停顿
        assertEquals(keys[1].angle, keys[2].angle, 0.001f)
        assertEquals(PAUSE_MS.toFloat(), (keys[2].timeMs - keys[1].timeMs).toFloat(), 0.5f)

        // 停顿位置在侧立之前一点点，卡片此时还留一条可见的薄边
        assertTrue("hold angle=${keys[1].angle}", keys[1].angle < 90f && keys[1].angle > 80f)

        // 比上一版的 340ms 慢
        assertTrue("total=${keys.last().timeMs}", keys.last().timeMs >= 600)
    }

    @Test
    fun flippingBackAlsoStalls() {
        val keys = flipTimeline(180f, 0f)

        assertEquals(180f, keys.first().angle, 0.001f)
        assertEquals(0f, keys.last().angle, 0.001f)
        assertEquals(keys[1].angle, keys[2].angle, 0.001f)
        // 往回翻时停顿点落在 90° 之后一点点
        assertTrue("hold angle=${keys[1].angle}", keys[1].angle > 90f && keys[1].angle < 100f)
    }

    @Test
    fun releaseWithoutCrossingTheEdgeHasNoStall() {
        // 拖到 40° 松手退回正面：没越过侧立，不该再插一段停顿
        val keys = flipTimeline(40f, 0f)

        assertEquals(2, keys.size)
        assertEquals(40f, keys.first().angle, 0.001f)
        assertEquals(0f, keys.last().angle, 0.001f)
    }

    @Test
    fun releasePastTheEdgeCompletesWithoutAnotherStall() {
        // 手指已经拖过侧立、卡片正面朝外了：松手只需把剩下这点转完，
        // 再插一段停顿反而会像卡了一下
        val keys = flipTimeline(120f, 180f)

        assertEquals(2, keys.size)
        assertEquals(120f, keys.first().angle, 0.001f)
        assertEquals(180f, keys.last().angle, 0.001f)
    }

    @Test
    fun timeIsMonotonicAndStartsAtZero() {
        listOf(
            flipTimeline(0f, 180f),
            flipTimeline(180f, 0f),
            flipTimeline(0f, 90f),
            flipTimeline(30f, 150f)
        ).forEach { keys ->
            assertEquals(0, keys.first().timeMs)
            keys.zipWithNext().forEach { (a, b) ->
                assertTrue("time must not go backwards: ${a.timeMs} -> ${b.timeMs}", b.timeMs >= a.timeMs)
            }
        }
    }

    @Test
    fun anglesStayWithinRange() {
        listOf(
            flipTimeline(0f, 180f),
            flipTimeline(180f, 0f),
            flipTimeline(-50f, 400f),
            flipTimeline(90f, 90f)
        ).forEach { keys ->
            keys.forEach { key ->
                assertTrue("angle ${key.angle}", key.angle in 0f..180f)
            }
        }
    }

    @Test
    fun partialFlipScalesDurationDown() {
        val half = flipTimeline(0f, 90f)
        val full = flipTimeline(0f, 180f)

        assertTrue(
            "half=${half.last().timeMs} full=${full.last().timeMs}",
            half.last().timeMs < full.last().timeMs
        )
        assertTrue(abs(half.last().timeMs - FULL_FLIP_MS / 2) < 120)
    }
}
