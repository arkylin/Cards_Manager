package com.cardsmanager.app.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class CardSliceHeightTest {

    @Test
    fun missingOrUnknownValueFallsBackToFullCard() {
        // 没存过（老用户升级）或值不认识时按整卡显示，卡片保持完整
        assertEquals(CardSliceHeight.FULL, CardSliceHeight.fromDp(null))
        assertEquals(CardSliceHeight.FULL, CardSliceHeight.fromDp(-1))
        assertEquals(CardSliceHeight.FULL, CardSliceHeight.fromDp(95))
    }

    @Test
    fun storedDpValuesRoundTrip() {
        CardSliceHeight.entries.forEach { height ->
            assertEquals(height, CardSliceHeight.fromDp(height.value))
        }
    }

    @Test
    fun offeredHeightsIncludeFullAndTheThreeSlices() {
        assertEquals(listOf(0, 120, 100, 80), CardSliceHeight.entries.map { it.value })
        assertEquals("整卡", CardSliceHeight.FULL.label)
        assertEquals("100dp", CardSliceHeight.STANDARD.label)
    }
}
