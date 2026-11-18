package com.cardsmanager.app.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherIconControllerTest {

    @Test
    fun storedValueFallsBackToClassicWhenMissingOrUnknown() {
        assertEquals(LauncherIcon.CLASSIC, LauncherIcon.fromStored(null))
        assertEquals(LauncherIcon.CLASSIC, LauncherIcon.fromStored(""))
        assertEquals(LauncherIcon.CLASSIC, LauncherIcon.fromStored("GLASS"))
        assertEquals(LauncherIcon.WARM, LauncherIcon.fromStored("WARM"))
    }

    @Test
    fun planEnablesExactlyOneAliasAndItIsTheDesiredOne() {
        LauncherIcon.entries.forEach { desired ->
            val plan = launcherSwitchPlan(desired)
            assertEquals(LauncherIcon.entries.size, plan.size)
            assertEquals(1, plan.count { it.enabled })
            assertEquals(desired.alias, plan.first { it.enabled }.alias)
        }
    }

    @Test
    fun planEnablesTheTargetBeforeDisablingTheOthers() {
        LauncherIcon.entries.forEach { desired ->
            val plan = launcherSwitchPlan(desired)
            assertTrue(plan.first().enabled)
            assertEquals(desired.alias, plan.first().alias)
            assertFalse(plan.drop(1).any { it.enabled })
            assertEquals(LauncherIcon.entries.size - 1, plan.drop(1).size)
        }
    }

    @Test
    fun everyVariantMapsToADistinctAlias() {
        val aliases = LauncherIcon.entries.map { it.alias }
        assertEquals(aliases.size, aliases.toSet().size)
    }
}
