package com.cardsmanager.app.scan

import android.graphics.Bitmap
import androidx.camera.core.ImageProxy
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object GrayImages {

    fun fromBitmap(bitmap: Bitmap, maxEdge: Int = 640): GrayImage {
        val limit = maxEdge.coerceAtLeast(1)
        val scale = minOf(1f, limit.toFloat() / max(bitmap.width, bitmap.height))
        val width = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val height = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val scaled = if (width == bitmap.width && height == bitmap.height) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, width, height, true)
        }
        val pixels = ByteArray(width * height)
        val row = IntArray(width)
        for (y in 0 until height) {
            scaled.getPixels(row, 0, width, 0, y, width, 1)
            for (x in 0 until width) {
                val color = row[x]
                val red = (color shr 16) and 0xFF
                val green = (color shr 8) and 0xFF
                val blue = color and 0xFF
                pixels[y * width + x] = ((red * 77 + green * 150 + blue * 29) shr 8).toByte()
            }
        }
        if (scaled !== bitmap) scaled.recycle()
        return GrayImage(width, height, pixels)
    }

    /**
     * Samples the Y plane of [image] at every `step`-th pixel, reading only the sampled
     * positions straight from the plane buffer (no full-frame copy) and rotating the result
     * upright. Only the destination buffer and small per-row index buffers are allocated.
     */
    fun fromYPlane(image: ImageProxy, maxEdge: Int = 480): GrayImage {
        val plane = image.planes[0]
        val buffer = plane.buffer.duplicate().also { it.rewind() }
        val sourceWidth = image.width
        val sourceHeight = image.height
        val limit = maxEdge.coerceAtLeast(1)
        val step = max(1, (max(sourceWidth, sourceHeight) + limit - 1) / limit)
        val sampledWidth = (sourceWidth + step - 1) / step
        val sampledHeight = (sourceHeight + step - 1) / step
        val rotation = image.imageInfo.rotationDegrees
        val quarterTurn = rotation == 90 || rotation == 270
        val width = if (quarterTurn) sampledHeight else sampledWidth
        val height = if (quarterTurn) sampledWidth else sampledHeight
        val pixels = ByteArray(width * height)
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        // Byte offsets of the sampled columns inside one row, computed once per frame.
        val columnOffsets = IntArray(sampledWidth) { x ->
            (x * step).coerceAtMost(sourceWidth - 1) * pixelStride
        }
        // Heap-backed planes (tests, some devices) can be read through the backing array;
        // direct buffers fall back to absolute get() calls, which still avoids the copy.
        val backing = if (buffer.hasArray()) buffer.array() else null
        val backingOffset = if (backing != null) buffer.arrayOffset() else 0
        val rowValues = IntArray(sampledWidth)
        for (y in 0 until sampledHeight) {
            val sourceY = (y * step).coerceAtMost(sourceHeight - 1)
            val rowOffset = sourceY * rowStride
            if (backing != null) {
                val base = backingOffset + rowOffset
                for (x in 0 until sampledWidth) {
                    rowValues[x] = backing[base + columnOffsets[x]].toInt() and 0xFF
                }
            } else {
                for (x in 0 until sampledWidth) {
                    rowValues[x] = buffer.get(rowOffset + columnOffsets[x]).toInt() and 0xFF
                }
            }
            for (x in 0 until sampledWidth) {
                val uprightX: Int
                val uprightY: Int
                when (rotation) {
                    90 -> {
                        uprightX = sampledHeight - 1 - y
                        uprightY = x
                    }

                    180 -> {
                        uprightX = sampledWidth - 1 - x
                        uprightY = sampledHeight - 1 - y
                    }

                    270 -> {
                        uprightX = y
                        uprightY = sampledWidth - 1 - x
                    }

                    else -> {
                        uprightX = x
                        uprightY = y
                    }
                }
                pixels[uprightY * width + uprightX] = rowValues[x].toByte()
            }
        }
        return GrayImage(width, height, pixels)
    }

    /**
     * 色度图：|U-128| + |V-128| 翻倍后截断到 255。
     *
     * 纯亮度的边缘检测在「白卡放在米色台面」「深色卡放在深色桌面」这类低对比场景下
     * 几乎拿不到轮廓——两张图亮度只差几个灰阶，但饱和度/色调差得明显。这一路只在
     * 亮度检测信心不足时才跑，用同一套 Otsu + 区域生长的检测器，换一张图看边界。
     */
    fun chromaPlane(image: ImageProxy, maxEdge: Int = 480): GrayImage? {
        if (image.planes.size < 3) return null
        val sourceWidth = image.width
        val sourceHeight = image.height
        val limit = maxEdge.coerceAtLeast(1)
        val step = max(1, (max(sourceWidth, sourceHeight) + limit - 1) / limit)
        val sampledWidth = (sourceWidth + step - 1) / step
        val sampledHeight = (sourceHeight + step - 1) / step
        val rotation = image.imageInfo.rotationDegrees
        val quarterTurn = rotation == 90 || rotation == 270
        val width = if (quarterTurn) sampledHeight else sampledWidth
        val height = if (quarterTurn) sampledWidth else sampledHeight
        val pixels = ByteArray(width * height)

        val uPlane = image.planes[1]
        val vPlane = image.planes[2]
        val uBuffer = uPlane.buffer.duplicate().also { it.rewind() }
        val vBuffer = vPlane.buffer.duplicate().also { it.rewind() }
        if (uBuffer.remaining() <= 0 || vBuffer.remaining() <= 0) return null
        val uRowStride = uPlane.rowStride
        val vRowStride = vPlane.rowStride
        val uPixelStride = uPlane.pixelStride.coerceAtLeast(1)
        val vPixelStride = vPlane.pixelStride.coerceAtLeast(1)
        // U/V 在水平与垂直方向都是 2:1 下采样
        val chromaWidth = (sourceWidth + 1) / 2
        val chromaHeight = (sourceHeight + 1) / 2
        val rowValues = IntArray(sampledWidth)
        for (y in 0 until sampledHeight) {
            val sourceY = (y * step).coerceAtMost(sourceHeight - 1)
            val chromaY = (sourceY / 2).coerceAtMost(chromaHeight - 1)
            val uRow = chromaY * uRowStride
            val vRow = chromaY * vRowStride
            for (x in 0 until sampledWidth) {
                val sourceX = (x * step).coerceAtMost(sourceWidth - 1)
                val chromaX = (sourceX / 2).coerceAtMost(chromaWidth - 1)
                val uIndex = uRow + chromaX * uPixelStride
                val vIndex = vRow + chromaX * vPixelStride
                val u = if (uIndex < uBuffer.limit()) uBuffer.get(uIndex).toInt() and 0xFF else 128
                val v = if (vIndex < vBuffer.limit()) vBuffer.get(vIndex).toInt() and 0xFF else 128
                rowValues[x] = chromaFromUv(u, v)
            }
            for (x in 0 until sampledWidth) {
                val uprightX: Int
                val uprightY: Int
                when (rotation) {
                    90 -> {
                        uprightX = sampledHeight - 1 - y
                        uprightY = x
                    }

                    180 -> {
                        uprightX = sampledWidth - 1 - x
                        uprightY = sampledHeight - 1 - y
                    }

                    270 -> {
                        uprightX = y
                        uprightY = sampledWidth - 1 - x
                    }

                    else -> {
                        uprightX = x
                        uprightY = y
                    }
                }
                pixels[uprightY * width + uprightX] = rowValues[x].toByte()
            }
        }
        return GrayImage(width, height, pixels)
    }

    /**
     * 位图版的色度图：用饱和度代理 max(R,G,B) - min(R,G,B)。
     * 裁切页的「自动」识别走这条路，和白平衡无关，只比较颜色浓淡。
     */
    fun chromaFromBitmap(bitmap: Bitmap, maxEdge: Int = 640): GrayImage {
        val limit = maxEdge.coerceAtLeast(1)
        val scale = min(1f, limit.toFloat() / max(bitmap.width, bitmap.height))
        val width = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val height = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val scaled = if (width == bitmap.width && height == bitmap.height) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, width, height, true)
        }
        val pixels = ByteArray(width * height)
        val row = IntArray(width)
        for (y in 0 until height) {
            scaled.getPixels(row, 0, width, 0, y, width, 1)
            for (x in 0 until width) {
                pixels[y * width + x] = chromaFromArgb(row[x]).toByte()
            }
        }
        if (scaled !== bitmap) scaled.recycle()
        return GrayImage(width, height, pixels)
    }

    /** YUV 的 U/V 到色度灰阶：离中性灰（128,128）越远越亮。 */
    internal fun chromaFromUv(u: Int, v: Int): Int =
        ((abs(u - 128) + abs(v - 128)) * 2).coerceAtMost(255)

    /** ARGB 到色度灰阶：饱和度代理 max(R,G,B) - min(R,G,B)，翻倍后截断到 255。 */
    internal fun chromaFromArgb(color: Int): Int {
        val red = (color shr 16) and 0xFF
        val green = (color shr 8) and 0xFF
        val blue = color and 0xFF
        val high = max(red, max(green, blue))
        val low = min(red, min(green, blue))
        return ((high - low) * 2).coerceAtMost(255)
    }
}
