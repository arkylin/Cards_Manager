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

    @Test
    fun manifestDefaultsMatchTheAliasDeclarations() {
        // 只有经典 alias 在 manifest 里默认启用，其余全部默认关闭
        assertTrue(LauncherIcon.CLASSIC.enabledByDefault)
        LauncherIcon.entries.filter { it != LauncherIcon.CLASSIC }.forEach { icon ->
            assertFalse("${icon.name} 不应默认启用", icon.enabledByDefault)
        }
    }

    @Test
    fun everyStyleMapsToItsOwnIcon() {
        // 风格与图标一一对应，六套风格不能有两条落到同一个图标上
        val icons = ThemeStyle.entries.map { it.toLauncherIcon() }
        assertEquals(ThemeStyle.entries.size, icons.toSet().size)
        ThemeStyle.entries.forEach { style ->
            assertEquals(style.name, style.toLauncherIcon().name)
        }
    }

    @Test
    fun sixStylesAreOffered() {
        assertEquals(6, ThemeStyle.entries.size)
        assertEquals(
            listOf("经典", "极简", "暖调", "海盐", "森野", "樱粉"),
            ThemeStyle.entries.map { it.label }
        )
    }

    @Test
    fun planCarriesManifestDefaultsSoDefaultStateCanBeTrusted() {
        LauncherIcon.entries.forEach { desired ->
            val plan = launcherSwitchPlan(desired)
            plan.forEach { entry ->
                val icon = LauncherIcon.entries.first { it.alias == entry.alias }
                assertEquals(icon.enabledByDefault, entry.enabledByDefault)
            }
        }
    }
}
