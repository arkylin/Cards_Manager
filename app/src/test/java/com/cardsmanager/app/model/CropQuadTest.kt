package com.cardsmanager.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CropQuadTest {

    @Test
    fun fullQuadIsValid() {
        assertTrue(CropQuad.FULL.isValid())
        assertEquals(1f, CropQuad.FULL.signedArea(), 0.0001f)
    }

    @Test
    fun bowTieIsRejected() {
        val quad = CropQuad(
            topLeft = CropPoint(0.1f, 0.1f),
            topRight = CropPoint(0.9f, 0.9f),
            bottomRight = CropPoint(0.9f, 0.1f),
            bottomLeft = CropPoint(0.1f, 0.9f)
        )
        assertTrue(!quad.isValid())
    }

    @Test
    fun outOfBoundsAndNonFiniteAreRejected() {
        val outside = CropQuad(
            topLeft = CropPoint(-0.1f, 0f),
            topRight = CropPoint(1f, 0f),
            bottomRight = CropPoint(1f, 1f),
            bottomLeft = CropPoint(0f, 1f)
        )
        assertTrue(!outside.isValid())

        assertNull(CropQuad.fromArray(FloatArray(8) { Float.NaN }))
        assertNull(CropQuad.fromArray(FloatArray(7)))
    }

    @Test
    fun orderedFromSortsShuffledCorners() {
        val ordered = CropQuad.orderedFrom(
            listOf(
                CropPoint(0.9f, 0.8f),
                CropPoint(0.1f, 0.2f),
                CropPoint(0.1f, 0.8f),
                CropPoint(0.9f, 0.2f)
            )
        )
        assertNotNull(ordered)
        assertEquals(0.1f, ordered!!.topLeft.x, 0.0001f)
        assertEquals(0.2f, ordered.topLeft.y, 0.0001f)
        assertEquals(0.9f, ordered.topRight.x, 0.0001f)
        assertEquals(0.9f, ordered.bottomRight.x, 0.0001f)
        assertEquals(0.8f, ordered.bottomLeft.y, 0.0001f)
    }

    @Test
    fun fromArrayRoundTrips() {
        val source = CropQuad(
            topLeft = CropPoint(0.12f, 0.18f),
            topRight = CropPoint(0.88f, 0.22f),
            bottomRight = CropPoint(0.84f, 0.82f),
            bottomLeft = CropPoint(0.16f, 0.78f)
        )
        val restored = CropQuad.fromArray(source.toFloatArray())
        assertEquals(source, restored)
    }

    @Test
    fun withPointRejectsSelfIntersection() {
        val next = CropQuad.FULL.withPoint(1, CropPoint(0.05f, 0.95f))
        assertNull(next)
    }
}
