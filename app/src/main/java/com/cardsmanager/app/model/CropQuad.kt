package com.cardsmanager.app.model

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * A point in normalized source-image space, where (0, 0) is the top-left of the
 * upright (EXIF-applied) image and (1, 1) is the bottom-right.
 */
data class CropPoint(val x: Float, val y: Float) {
    val isFinite: Boolean get() = x.isFinite() && y.isFinite()
}

/**
 * Four crop corners in display order: top-left, top-right, bottom-right, bottom-left.
 *
 * Coordinates describe the full, uncropped source image. Rendering applies a
 * perspective transform on demand; the stored image is never destructively cut.
 */
data class CropQuad(
    val topLeft: CropPoint,
    val topRight: CropPoint,
    val bottomRight: CropPoint,
    val bottomLeft: CropPoint
) {
    val points: List<CropPoint> get() = listOf(topLeft, topRight, bottomRight, bottomLeft)

    fun toFloatArray(): FloatArray = floatArrayOf(
        topLeft.x, topLeft.y,
        topRight.x, topRight.y,
        bottomRight.x, bottomRight.y,
        bottomLeft.x, bottomLeft.y
    )

    /**
     * Valid means: finite, inside the image, convex, consistently wound, above
     * the minimum area, and with non-degenerate edges.
     */
    fun isValid(): Boolean {
        val pts = points
        if (pts.any { !it.isFinite || it.x !in 0f..1f || it.y !in 0f..1f }) return false
        if (abs(signedArea()) < MIN_AREA) return false

        var winding = 0f
        for (index in pts.indices) {
            val first = pts[index]
            val second = pts[(index + 1) % 4]
            val third = pts[(index + 2) % 4]
            if (hypot(second.x - first.x, second.y - first.y) < MIN_EDGE) return false
            val cross = (second.x - first.x) * (third.y - second.y) -
                (second.y - first.y) * (third.x - second.x)
            if (abs(cross) < MIN_CROSS) return false
            if (winding == 0f) {
                winding = cross
            } else if ((winding > 0f) != (cross > 0f)) {
                return false
            }
        }
        return true
    }

    fun signedArea(): Float {
        val pts = points
        var area = 0f
        for (index in pts.indices) {
            val current = pts[index]
            val next = pts[(index + 1) % 4]
            area += current.x * next.y - next.x * current.y
        }
        return area / 2f
    }

    fun withPoint(index: Int, point: CropPoint): CropQuad? {
        if (index !in 0..3) return null
        val next = points.toMutableList().also { it[index] = point }
        return CropQuad(next[0], next[1], next[2], next[3]).takeIf { it.isValid() }
    }

    companion object {
        const val MIN_AREA = 0.01f
        private const val MIN_EDGE = 0.01f
        private const val MIN_CROSS = 1e-5f

        val FULL = CropQuad(
            topLeft = CropPoint(0f, 0f),
            topRight = CropPoint(1f, 0f),
            bottomRight = CropPoint(1f, 1f),
            bottomLeft = CropPoint(0f, 1f)
        )

        fun fromArray(values: FloatArray): CropQuad? {
            if (values.size != 8 || values.any { !it.isFinite() }) return null
            return CropQuad(
                topLeft = CropPoint(values[0], values[1]),
                topRight = CropPoint(values[2], values[3]),
                bottomRight = CropPoint(values[4], values[5]),
                bottomLeft = CropPoint(values[6], values[7])
            ).takeIf { it.isValid() }
        }

        /**
         * Sorts four arbitrary points into TL/TR/BR/BL order and returns null if
         * the result is not a usable quad. This is the single ordering rule used
         * by the detector and the manual editor.
         */
        fun orderedFrom(points: List<CropPoint>): CropQuad? {
            if (points.size != 4) return null
            if (points.any { !it.isFinite || it.x !in 0f..1f || it.y !in 0f..1f }) return null
            val centerX = points.sumOf { it.x.toDouble() }.toFloat() / 4f
            val centerY = points.sumOf { it.y.toDouble() }.toFloat() / 4f
            val sorted = points.sortedBy {
                atan2((it.y - centerY).toDouble(), (it.x - centerX).toDouble())
            }
            val start = sorted.indices.minBy { sorted[it].x + sorted[it].y }
            val ordered = List(4) { sorted[(start + it) % 4] }
            return CropQuad(ordered[0], ordered[1], ordered[2], ordered[3])
                .takeIf { it.isValid() }
        }
    }
}
