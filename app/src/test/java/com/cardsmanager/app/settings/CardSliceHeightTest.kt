package com.cardsmanager.app.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class CardSliceHeightTest {

    @Test
    fun missingOrUnknownValueFallsBackToStandard() {
        assertEquals(CardSliceHeight.STANDARD, CardSliceHeight.fromDp(null))
        assertEquals(CardSliceHeight.STANDARD, CardSliceHeight.fromDp(-1))
        assertEquals(CardSliceHeight.STANDARD, CardSliceHeight.fromDp(95))
    }

    @Test
    fun storedDpValuesRoundTrip() {
        CardSliceHeight.entries.forEach { height ->
            assertEquals(height, CardSliceHeight.fromDp(height.value))
        }
    }

    @Test
    fun offeredHeightsMatchSettings() {
        assertEquals(listOf(80, 100, 120), CardSliceHeight.entries.map { it.value })
    }
}
