package com.cardsmanager.app.scan

import com.cardsmanager.app.model.CropPoint
import com.cardsmanager.app.model.CropQuad
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class CardQuadDetectorTest {

    @Test
    fun axisAlignedCardIsDetected() {
        val width = 480
        val height = 640
        val scene = Scene(width, height)
        scene.background(45, 9)
        val expected = listOf(
            CropPoint(0.2f, 0.25f),
            CropPoint(0.8f, 0.25f),
            CropPoint(0.8f, 0.75f),
            CropPoint(0.2f, 0.75f)
        )
        scene.card(expected, 225, 5)

        val result = CardQuadDetector.detect(scene.image())

        assertNotNull(result)
        assertTrue(result!!.confidence > 0.5f)
        assertCorners(expected, result.quad, 0.04f, width, height)
    }

    @Test
    fun rotatedCardIsDetected() {
        val width = 480
        val height = 640
        val scene = Scene(width, height)
        scene.background(38, 8)
        val centerX = width * 0.5f
        val centerY = height * 0.5f
        val halfWidth = width * 0.33f
        val halfHeight = height * 0.21f
        val radians = Math.toRadians(25.0)
        val cosine = cos(radians).toFloat()
        val sine = sin(radians).toFloat()
        fun rotate(x: Float, y: Float): CropPoint {
            val dx = x - centerX
            val dy = y - centerY
            return CropPoint(
                (centerX + dx * cosine - dy * sine) / width,
                (centerY + dx * sine + dy * cosine) / height
            )
        }
        val expected = listOf(
            rotate(centerX - halfWidth, centerY - halfHeight),
            rotate(centerX + halfWidth, centerY - halfHeight),
            rotate(centerX + halfWidth, centerY + halfHeight),
            rotate(centerX - halfWidth, centerY + halfHeight)
        )
        scene.card(expected, 228, 4)

        val result = CardQuadDetector.detect(scene.image())

        assertNotNull(result)
        assertCorners(expected, result!!.quad, 0.06f, width, height)
    }

    @Test
    fun perspectiveCardIsDetected() {
        val width = 480
        val height = 640
        val scene = Scene(width, height)
        scene.background(50, 10)
        val expected = listOf(
            CropPoint(0.26f, 0.22f),
            CropPoint(0.74f, 0.30f),
            CropPoint(0.82f, 0.76f),
            CropPoint(0.20f, 0.70f)
        )
        scene.card(expected, 222, 6)

        val result = CardQuadDetector.detect(scene.image())

        assertNotNull(result)
        assertCorners(expected, result!!.quad, 0.08f, width, height)
    }

    @Test
    fun lowContrastCardOnLightDeskIsDetected() {
        val width = 480
        val height = 640
        val scene = Scene(width, height)
        // 白卡放在浅色桌面上：对比度只有 30 左右，之前单靠 otsu 会整块糊在一起
        scene.background(196, 6)
        val expected = listOf(
            CropPoint(0.16f, 0.28f),
            CropPoint(0.84f, 0.24f),
            CropPoint(0.86f, 0.72f),
            CropPoint(0.14f, 0.76f)
        )
        scene.card(expected, 228, 4)

        val result = CardQuadDetector.detect(scene.image())

        assertNotNull(result)
        assertCorners(expected, result!!.quad, 0.05f, width, height)
    }

    @Test
    fun stronglySkewedCardIsDetected() {
        val width = 480
        val height = 640
        val scene = Scene(width, height)
        scene.background(40, 8)
        // 手机俯拍常出现的强透视：上窄下宽，四条边斜率都不一样
        val expected = listOf(
            CropPoint(0.30f, 0.14f),
            CropPoint(0.70f, 0.20f),
            CropPoint(0.90f, 0.86f),
            CropPoint(0.10f, 0.78f)
        )
        scene.card(expected, 226, 5)

        val result = CardQuadDetector.detect(scene.image())

        assertNotNull(result)
        assertCorners(expected, result!!.quad, 0.06f, width, height)
    }

    @Test
    fun blankGradientIsRejected() {
        val width = 480
        val height = 640
        val scene = Scene(width, height)
        scene.horizontalGradient(15, 235, 4)

        assertNull(CardQuadDetector.detect(scene.image()))
    }

    @Test
    fun textStripesWithoutCardBoundaryAreRejected() {
        val width = 480
        val height = 640
        val scene = Scene(width, height)
        scene.background(240, 3)
        for (row in 0 until 8) {
            for (column in 0 until 4) {
                val left = 0.08f + column * 0.22f + (row % 2) * 0.03f
                val top = 0.12f + row * 0.09f
                scene.rectangle(left, top, left + 0.16f, top + 0.022f, 40, 3)
            }
        }

        assertNull(CardQuadDetector.detect(scene.image()))
    }

    @Test
    fun fullFrameAndTinyCardsAreRejected() {
        val width = 320
        val height = 320
        val full = Scene(width, height)
        full.background(250, 0)
        assertNull(CardQuadDetector.detect(full.image()))

        val tiny = Scene(width, height)
        tiny.background(35, 4)
        tiny.rectangle(0.4f, 0.4f, 0.6f, 0.6f, 230, 3)
        assertNull(CardQuadDetector.detect(tiny.image()))
    }

    @Test
    fun malformedInputIsRejected() {
        assertNull(CardQuadDetector.detect(GrayImage(0, 0, ByteArray(0))))
        assertNull(CardQuadDetector.detect(GrayImage(64, 64, ByteArray(10))))
    }

    /**
     * 卡片与背景亮度几乎一样（这里只差 3 个灰阶）：亮度图里分不出边界，
     * 检测器必须如实报「没找到」，交给色度图那一路兜底，而不是硬塞一个歪框。
     */
    @Test
    fun equalLumaCardIsNotDetectedFromLuma() {
        val width = 480
        val height = 640
        val scene = Scene(width, height)
        scene.background(200, 1)
        val expected = listOf(
            CropPoint(0.2f, 0.25f),
            CropPoint(0.8f, 0.25f),
            CropPoint(0.8f, 0.75f),
            CropPoint(0.2f, 0.75f)
        )
        scene.card(expected, 203, 1)

        val result = CardQuadDetector.detect(scene.image())

        assertTrue(result == null || result.confidence < 0.5f)
    }

    /** 同一形状换成色度图（背景 0、卡片 255）就必须能认出来。 */
    @Test
    fun chromaSceneIsDetected() {
        val width = 480
        val height = 640
        val scene = Scene(width, height)
        scene.background(6, 4)
        val expected = listOf(
            CropPoint(0.22f, 0.26f),
            CropPoint(0.78f, 0.26f),
            CropPoint(0.78f, 0.74f),
            CropPoint(0.22f, 0.74f)
        )
        scene.card(expected, 250, 4)

        val result = CardQuadDetector.detect(scene.image())

        assertNotNull(result)
        assertTrue(result!!.confidence > 0.5f)
        assertCorners(expected, result.quad, 0.04f, width, height)
    }

    private fun assertCorners(
        expected: List<CropPoint>,
        actual: CropQuad,
        toleranceFraction: Float,
        width: Int,
        height: Int
    ) {
        val diagonal = hypot(width.toFloat(), height.toFloat())
        val tolerance = toleranceFraction * diagonal
        expected.zip(actual.points).forEachIndexed { index, (wanted, found) ->
            val distance = hypot(
                (wanted.x - found.x) * width,
                (wanted.y - found.y) * height
            )
            assertTrue(
                "corner $index expected $wanted found $found distance $distance tolerance $tolerance",
                distance <= tolerance
            )
        }
    }

    private class Scene(val width: Int, val height: Int) {
        private val pixels = ByteArray(width * height)
        private val random = Random(20261118)

        fun background(value: Int, noise: Int) {
            for (index in pixels.indices) {
                pixels[index] = noisy(value, noise)
            }
        }

        fun horizontalGradient(start: Int, end: Int, noise: Int) {
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val value = start + (end - start) * x / (width - 1)
                    pixels[y * width + x] = noisy(value, noise)
                }
            }
        }

        fun rectangle(
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            value: Int,
            noise: Int
        ) {
            val leftPx = (left * width).toInt().coerceIn(0, width - 1)
            val rightPx = (right * width).toInt().coerceIn(0, width - 1)
            val topPx = (top * height).toInt().coerceIn(0, height - 1)
            val bottomPx = (bottom * height).toInt().coerceIn(0, height - 1)
            for (y in topPx..bottomPx) {
                for (x in leftPx..rightPx) {
                    pixels[y * width + x] = noisy(value, noise)
                }
            }
        }

        fun card(corners: List<CropPoint>, value: Int, noise: Int) {
            val points = corners.map { it.x * width to it.y * height }
            for (y in 0 until height) {
                for (x in 0 until width) {
                    if (inside(points, x + 0.5f, y + 0.5f)) {
                        pixels[y * width + x] = noisy(value, noise)
                    }
                }
            }
        }

        fun image(): GrayImage = GrayImage(width, height, pixels.copyOf())

        private fun noisy(value: Int, noise: Int): Byte {
            if (noise <= 0) return value.coerceIn(0, 255).toByte()
            return (value + random.nextInt(noise * 2 + 1) - noise)
                .coerceIn(0, 255)
                .toByte()
        }

        private fun inside(
            corners: List<Pair<Float, Float>>,
            x: Float,
            y: Float
        ): Boolean {
            var winding = 0f
            for (index in corners.indices) {
                val first = corners[index]
                val second = corners[(index + 1) % corners.size]
                val cross = (second.first - first.first) * (y - first.second) -
                    (second.second - first.second) * (x - first.first)
                if (cross == 0f) continue
                if (winding == 0f) {
                    winding = cross
                } else if ((winding > 0f) != (cross > 0f)) {
                    return false
                }
            }
            return winding != 0f
        }
    }
}
