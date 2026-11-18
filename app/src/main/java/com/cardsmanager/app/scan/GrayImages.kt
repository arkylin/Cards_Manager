package com.cardsmanager.app.scan

import android.graphics.Bitmap
import androidx.camera.core.ImageProxy
import kotlin.math.max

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

    fun fromYPlane(image: ImageProxy, maxEdge: Int = 480): GrayImage {
        val plane = image.planes[0]
        val buffer = plane.buffer.duplicate().also { it.rewind() }
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        val sourceWidth = image.width
        val sourceHeight = image.height
        val step = max(1, (max(sourceWidth, sourceHeight) + maxEdge - 1) / maxEdge)
        val sampledWidth = (sourceWidth + step - 1) / step
        val sampledHeight = (sourceHeight + step - 1) / step
        val rotation = image.imageInfo.rotationDegrees
        val quarterTurn = rotation == 90 || rotation == 270
        val width = if (quarterTurn) sampledHeight else sampledWidth
        val height = if (quarterTurn) sampledWidth else sampledHeight
        val pixels = ByteArray(width * height)
        for (y in 0 until sampledHeight) {
            val sourceY = (y * step).coerceAtMost(sourceHeight - 1)
            val rowOffset = sourceY * plane.rowStride
            for (x in 0 until sampledWidth) {
                val sourceX = (x * step).coerceAtMost(sourceWidth - 1)
                val value = bytes[rowOffset + sourceX * plane.pixelStride].toInt() and 0xFF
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
                pixels[uprightY * width + uprightX] = value.toByte()
            }
        }
        return GrayImage(width, height, pixels)
    }
}
