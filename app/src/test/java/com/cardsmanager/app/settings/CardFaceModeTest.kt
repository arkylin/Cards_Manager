package com.cardsmanager.app.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class CardFaceModeTest {

    @Test
    fun missingValueFallsBackToPhoto() {
        assertEquals(CardFaceMode.PHOTO, CardFaceMode.fromName(null))
        assertEquals(CardFaceMode.PHOTO, CardFaceMode.fromName(""))
        assertEquals(CardFaceMode.PHOTO, CardFaceMode.fromName("nonsense"))
    }

    @Test
    fun storedNamesRoundTrip() {
        CardFaceMode.entries.forEach { mode ->
            assertEquals(mode, CardFaceMode.fromName(mode.name))
        }
    }
}
