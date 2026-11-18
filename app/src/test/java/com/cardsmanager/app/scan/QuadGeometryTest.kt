package com.cardsmanager.app.scan

import com.cardsmanager.app.model.CropPoint
import com.cardsmanager.app.model.CropQuad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class QuadGeometryTest {

    @Test
    fun fillCenterLetterboxesWideImage() {
        val mapping = QuadGeometry.fillCenter(400, 300, 100f, 100f)

        assertEquals(1f / 3f, mapping.scale, 0.0001f)
        assertEquals(-16.6667f, mapping.offsetX, 0.001f)
        assertEquals(0f, mapping.offsetY, 0.001f)
    }

    @Test
    fun centerMapsToCenterAndBack() {
        val mapping = QuadGeometry.fillCenter(400, 300, 100f, 100f)

        val view = mapping.imageToView(CropPoint(0.5f, 0.5f))
        assertEquals(50f, view.x, 0.001f)
        assertEquals(50f, view.y, 0.001f)

        val image = mapping.viewToImage(view)
        assertEquals(0.5f, image.x, 0.0001f)
        assertEquals(0.5f, image.y, 0.0001f)
    }

    @Test
    fun fromPixelsOrdersCorners() {
        val quad = QuadGeometry.fromPixels(
            floatArrayOf(
                180f, 80f,
                20f, 20f,
                20f, 80f,
                180f, 20f
            ),
            width = 200,
            height = 100
        )

        assertNotNull(quad)
        assertEquals(0.1f, quad!!.topLeft.x, 0.0001f)
        assertEquals(0.2f, quad.topLeft.y, 0.0001f)
        assertEquals(0.9f, quad.topRight.x, 0.0001f)
        assertEquals(0.8f, quad.bottomRight.y, 0.0001f)
        assertEquals(0.1f, quad.bottomLeft.x, 0.0001f)
    }

    @Test
    fun mapToViewMapsTheWholeQuad() {
        val mapping = QuadGeometry.fillCenter(400, 300, 100f, 100f)
        val mapped = QuadGeometry.mapToView(CropQuad.FULL, mapping)

        assertEquals(-16.6667f, mapped.topLeft.x, 0.001f)
        assertEquals(0f, mapped.topLeft.y, 0.001f)
        assertEquals(116.6667f, mapped.bottomRight.x, 0.001f)
        assertEquals(100f, mapped.bottomRight.y, 0.001f)
    }

    @Test
    fun moveCornerClampsCoordinatesAndRejectsBowTie() {
        val clamped = QuadGeometry.moveCorner(CropQuad.FULL, 0, -0.4f, 0.3f)

        assertNotNull(clamped)
        assertEquals(0f, clamped!!.topLeft.x, 0.0001f)
        assertEquals(0.3f, clamped.topLeft.y, 0.0001f)

        assertNull(QuadGeometry.moveCorner(CropQuad.FULL, 1, 0.05f, 0.95f))
    }

    @Test
    fun invalidSizesReturnIdentityMapping() {
        val mapping = QuadGeometry.fillCenter(0, 300, 100f, 100f)

        assertEquals(1f, mapping.scale, 0.0001f)
        assertEquals(0f, mapping.offsetX, 0.0001f)
        assertEquals(0f, mapping.offsetY, 0.0001f)
    }
}
