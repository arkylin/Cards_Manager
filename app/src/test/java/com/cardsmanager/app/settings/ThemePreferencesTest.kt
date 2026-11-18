package com.cardsmanager.app.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemePreferencesTest {
    @Test
    fun storedStylesDecodeLegacyAndCurrentNames() {
        val cases = listOf(
            "GLASS" to ThemeStyle.CLASSIC,
            "CLASSIC" to ThemeStyle.CLASSIC,
            "MINIMAL" to ThemeStyle.MINIMAL,
            "WARM" to ThemeStyle.WARM,
            null to ThemeStyle.CLASSIC,
            "unknown" to ThemeStyle.CLASSIC
        )

        cases.forEach { (stored, expected) ->
            assertEquals("Stored style: $stored", expected, ThemeStyle.fromName(stored))
        }
    }

    @Test
    fun classicWritesTheLegacyStorageName() {
        assertEquals("GLASS", ThemeStyle.CLASSIC.storageName)
    }
}
