package com.cardsmanager.app.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class ExpandedTapActionTest {

    @Test
    fun missingOrUnknownValueFallsBackToViewingThePhoto() {
        assertEquals(ExpandedTapAction.VIEW_PHOTO, ExpandedTapAction.fromName(null))
        assertEquals(ExpandedTapAction.VIEW_PHOTO, ExpandedTapAction.fromName(""))
        assertEquals(ExpandedTapAction.VIEW_PHOTO, ExpandedTapAction.fromName("nope"))
    }

    @Test
    fun storedNamesRoundTrip() {
        ExpandedTapAction.entries.forEach { action ->
            assertEquals(action, ExpandedTapAction.fromName(action.name))
        }
    }

    @Test
    fun labelsAreReadable() {
        assertEquals(listOf("看大图", "编辑卡片"), ExpandedTapAction.entries.map { it.label })
    }
}
