package com.cardsmanager.app.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GrayImagesTest {

    @Test
    fun neutralUvHasNoChroma() {
        assertEquals(0, GrayImages.chromaFromUv(128, 128))
    }

    @Test
    fun saturatedUvClampsAtMax() {
        // (0,0) 与 (255,255) 都是离中性灰 128 最远的极端色
        assertEquals(255, GrayImages.chromaFromUv(0, 0))
        assertEquals(254, GrayImages.chromaFromUv(255, 128))
        assertEquals(208, GrayImages.chromaFromUv(160, 200))
    }

    @Test
    fun grayArgbHasNoChroma() {
        assertEquals(0, GrayImages.chromaFromArgb(0xFFC8C8C8.toInt()))
        assertEquals(0, GrayImages.chromaFromArgb(0xFF000000.toInt()))
    }

    @Test
    fun saturatedArgbClampsAtMax() {
        // 255-124 = 131，翻倍后截断到 255
        assertEquals(255, GrayImages.chromaFromArgb(0xFFFFB67C.toInt()))
        // CC-BB-AA: max-min = 204-170 = 34，翻倍 68
        assertEquals(68, GrayImages.chromaFromArgb(0xFFCCBBAA.toInt()))
    }

    /**
     * 亮度几乎相同、色度差距巨大的那一对颜色：这正是「卡片与背景颜色相近」的场景。
     * 亮度差只有几个灰阶，远低于检测器 10 的门槛；色度差却接近满量程。
     */
    @Test
    fun similarLumaPairDiffersInChroma() {
        val background = 0xFFC8C8C8.toInt()
        val card = 0xFFFFB67C.toInt()

        val lumaBackground = luma(background)
        val lumaCard = luma(card)
        assertTrue("亮度差应该很小：$lumaBackground vs $lumaCard", abs(lumaBackground - lumaCard) <= 5)

        val chromaGap = abs(
            GrayImages.chromaFromArgb(background) - GrayImages.chromaFromArgb(card)
        )
        assertTrue("色度差应该很大：$chromaGap", chromaGap >= 200)
    }

    private fun luma(color: Int): Int {
        val red = (color shr 16) and 0xFF
        val green = (color shr 8) and 0xFF
        val blue = color and 0xFF
        return (red * 77 + green * 150 + blue * 29) shr 8
    }
}
