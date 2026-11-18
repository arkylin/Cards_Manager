package com.cardsmanager.app.scan

import com.cardsmanager.app.model.CropPoint
import com.cardsmanager.app.model.CropQuad
import kotlin.math.max

object QuadGeometry {

    data class ViewMapping(
        val scale: Float,
        val offsetX: Float,
        val offsetY: Float,
        val imageWidth: Int,
        val imageHeight: Int
    ) {
        fun imageToView(point: CropPoint): CropPoint = CropPoint(
            point.x * imageWidth * scale + offsetX,
            point.y * imageHeight * scale + offsetY
        )

        fun viewToImage(point: CropPoint): CropPoint {
            val width = imageWidth * scale
            val height = imageHeight * scale
            return if (width == 0f || height == 0f) {
                CropPoint(0f, 0f)
            } else {
                CropPoint((point.x - offsetX) / width, (point.y - offsetY) / height)
            }
        }
    }

    fun fillCenter(
        imageWidth: Int,
        imageHeight: Int,
        viewWidth: Float,
        viewHeight: Float
    ): ViewMapping {
        if (imageWidth <= 0 || imageHeight <= 0 || viewWidth <= 0f || viewHeight <= 0f) {
            return ViewMapping(
                scale = 1f,
                offsetX = 0f,
                offsetY = 0f,
                imageWidth = imageWidth.coerceAtLeast(1),
                imageHeight = imageHeight.coerceAtLeast(1)
            )
        }
        val scale = max(viewWidth / imageWidth, viewHeight / imageHeight)
        return ViewMapping(
            scale = scale,
            offsetX = (viewWidth - imageWidth * scale) / 2f,
            offsetY = (viewHeight - imageHeight * scale) / 2f,
            imageWidth = imageWidth,
            imageHeight = imageHeight
        )
    }

    fun mapToView(quad: CropQuad, mapping: ViewMapping): CropQuad = CropQuad(
        topLeft = mapping.imageToView(quad.topLeft),
        topRight = mapping.imageToView(quad.topRight),
        bottomRight = mapping.imageToView(quad.bottomRight),
        bottomLeft = mapping.imageToView(quad.bottomLeft)
    )

    fun toPixels(quad: CropQuad, width: Int, height: Int): FloatArray = floatArrayOf(
        quad.topLeft.x * width, quad.topLeft.y * height,
        quad.topRight.x * width, quad.topRight.y * height,
        quad.bottomRight.x * width, quad.bottomRight.y * height,
        quad.bottomLeft.x * width, quad.bottomLeft.y * height
    )

    fun fromPixels(points: FloatArray, width: Int, height: Int): CropQuad? {
        if (width <= 0 || height <= 0 || points.size != 8) return null
        if (points.any { !it.isFinite() }) return null
        return CropQuad.orderedFrom(
            listOf(
                CropPoint(points[0] / width, points[1] / height),
                CropPoint(points[2] / width, points[3] / height),
                CropPoint(points[4] / width, points[5] / height),
                CropPoint(points[6] / width, points[7] / height)
            )
        )
    }

    fun moveCorner(quad: CropQuad, index: Int, x: Float, y: Float): CropQuad? =
        quad.withPoint(
            index,
            CropPoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
        )
}
