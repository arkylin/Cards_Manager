package com.cardsmanager.app.scan

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import com.cardsmanager.app.model.CropQuad
import kotlin.math.hypot
import kotlin.math.roundToInt

object PerspectiveCropper {

    fun crop(source: Bitmap, quad: CropQuad, maxEdge: Int): Bitmap? {
        if (!quad.isValid()) return null
        val width = source.width.toFloat()
        val height = source.height.toFloat()
        val sourcePoints = floatArrayOf(
            quad.topLeft.x * width, quad.topLeft.y * height,
            quad.topRight.x * width, quad.topRight.y * height,
            quad.bottomRight.x * width, quad.bottomRight.y * height,
            quad.bottomLeft.x * width, quad.bottomLeft.y * height
        )
        val topEdge = hypot(
            sourcePoints[2] - sourcePoints[0],
            sourcePoints[3] - sourcePoints[1]
        )
        val bottomEdge = hypot(
            sourcePoints[4] - sourcePoints[6],
            sourcePoints[5] - sourcePoints[7]
        )
        val leftEdge = hypot(
            sourcePoints[6] - sourcePoints[0],
            sourcePoints[7] - sourcePoints[1]
        )
        val rightEdge = hypot(
            sourcePoints[4] - sourcePoints[2],
            sourcePoints[5] - sourcePoints[3]
        )
        var outWidth = ((topEdge + bottomEdge) / 2f).roundToInt()
        var outHeight = ((leftEdge + rightEdge) / 2f).roundToInt()
        if (outWidth < 1 || outHeight < 1) return null

        val limit = maxEdge.coerceAtLeast(1)
        val longest = maxOf(outWidth, outHeight)
        if (longest > limit) {
            val ratio = limit.toFloat() / longest
            outWidth = (outWidth * ratio).roundToInt().coerceAtLeast(1)
            outHeight = (outHeight * ratio).roundToInt().coerceAtLeast(1)
        }

        val targetPoints = floatArrayOf(
            0f, 0f,
            outWidth.toFloat(), 0f,
            outWidth.toFloat(), outHeight.toFloat(),
            0f, outHeight.toFloat()
        )
        val matrix = Matrix()
        if (!matrix.setPolyToPoly(sourcePoints, 0, targetPoints, 0, 4)) return null
        return try {
            val output = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
            val paint = Paint().apply {
                isFilterBitmap = true
                isAntiAlias = true
            }
            Canvas(output).drawBitmap(source, matrix, paint)
            output
        } catch (_: Throwable) {
            null
        }
    }
}
