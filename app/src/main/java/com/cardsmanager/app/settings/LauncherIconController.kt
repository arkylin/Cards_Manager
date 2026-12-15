package com.cardsmanager.app.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import com.cardsmanager.app.R

enum class LauncherIcon(val alias: String, val enabledByDefault: Boolean) {
    CLASSIC("ClassicLauncher", true),
    MINIMAL("MinimalLauncher", false),
    WARM("WarmLauncher", false),
    OCEAN("OceanLauncher", false),
    FOREST("ForestLauncher", false),
    SAKURA("SakuraLauncher", false);

    companion object {
        fun fromStored(value: String?): LauncherIcon =
            entries.firstOrNull { it.name == value } ?: CLASSIC
    }
}

/** 图标前景，闪屏、锁定页等应用内位置都用同一份资源。 */
@get:DrawableRes
val LauncherIcon.foregroundRes: Int
    get() = when (this) {
        LauncherIcon.CLASSIC -> R.drawable.ic_launcher_classic_foreground
        LauncherIcon.MINIMAL -> R.drawable.ic_launcher_minimal_foreground
        LauncherIcon.WARM -> R.drawable.ic_launcher_warm_foreground
        LauncherIcon.OCEAN -> R.drawable.ic_launcher_ocean_foreground
        LauncherIcon.FOREST -> R.drawable.ic_launcher_forest_foreground
        LauncherIcon.SAKURA -> R.drawable.ic_launcher_sakura_foreground
    }

/** 前景画在哪个底色上：极简是深底，其余是浅底。 */
@get:ColorRes
val LauncherIcon.markBackgroundRes: Int
    get() = when (this) {
        LauncherIcon.MINIMAL -> R.color.launcher_background_minimal
        LauncherIcon.OCEAN -> R.color.launcher_background_ocean
        LauncherIcon.FOREST -> R.color.launcher_background_forest
        LauncherIcon.SAKURA -> R.color.launcher_background_sakura
        else -> R.color.launcher_background
    }

/** 系统指纹弹窗里显示的方形 logo：底色 + 前景，和桌面图标同款。 */
@get:DrawableRes
val LauncherIcon.logoRes: Int
    get() = when (this) {
        LauncherIcon.CLASSIC -> R.drawable.ic_logo_classic
        LauncherIcon.MINIMAL -> R.drawable.ic_logo_minimal
        LauncherIcon.WARM -> R.drawable.ic_logo_warm
        LauncherIcon.OCEAN -> R.drawable.ic_logo_ocean
        LauncherIcon.FOREST -> R.drawable.ic_logo_forest
        LauncherIcon.SAKURA -> R.drawable.ic_logo_sakura
    }

/** 风格与图标一一对应，换风格就是换图标。 */
fun ThemeStyle.toLauncherIcon(): LauncherIcon = when (this) {
    ThemeStyle.CLASSIC -> LauncherIcon.CLASSIC
    ThemeStyle.MINIMAL -> LauncherIcon.MINIMAL
    ThemeStyle.WARM -> LauncherIcon.WARM
    ThemeStyle.OCEAN -> LauncherIcon.OCEAN
    ThemeStyle.FOREST -> LauncherIcon.FOREST
    ThemeStyle.SAKURA -> LauncherIcon.SAKURA
}

internal data class AliasSwitch(
    val alias: String,
    val enabled: Boolean,
    /** manifest 里声明的默认状态，组件没被显式改过时以它为准 */
    val enabledByDefault: Boolean
)

internal fun launcherSwitchPlan(desired: LauncherIcon): List<AliasSwitch> =
    listOf(AliasSwitch(desired.alias, true, desired.enabledByDefault)) +
        LauncherIcon.entries
            .filter { it != desired }
            .map { AliasSwitch(it.alias, false, it.enabledByDefault) }

object LauncherIconController {
    private const val PREFS = "wallet_launcher"
    private const val KEY_ICON = "launcher_icon"

    @Volatile
    private var pending: LauncherIcon? = null

    fun stored(context: Context): LauncherIcon =
        LauncherIcon.fromStored(prefs(context).getString(KEY_ICON, null))

    fun apply(context: Context, icon: LauncherIcon): Boolean {
        val committed = prefs(context).edit().putString(KEY_ICON, icon.name).commit()
        if (committed) pending = icon
        return committed
    }

    fun flushPending(context: Context): Boolean {
        val desired = pending ?: stored(context)
        if (isSettled(context, desired)) {
            pending = null
            return true
        }
        val switched = switchComponents(context, launcherSwitchPlan(desired))
        if (switched) pending = null
        return switched
    }

    private fun isSettled(context: Context, desired: LauncherIcon): Boolean {
        val packageManager = context.packageManager
        return launcherSwitchPlan(desired).all { entry ->
            val current =
                packageManager.getComponentEnabledSetting(component(context, entry.alias))
            // 从没切换过时组件处于 DEFAULT，此时状态完全由 manifest 决定；
            // 若把它当作“未满足”就会每次退出应用都重写一遍组件状态
            val effective = if (current == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT) {
                entry.enabledByDefault
            } else {
                current == enabledState(entry.enabled)
            }
            effective == entry.enabled
        }
    }

    private fun switchComponents(context: Context, plan: List<AliasSwitch>): Boolean = try {
        val packageManager = context.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.setComponentEnabledSettings(
                plan.map { entry ->
                    PackageManager.ComponentEnabledSetting(
                        component(context, entry.alias),
                        enabledState(entry.enabled),
                        PackageManager.DONT_KILL_APP
                    )
                }
            )
        } else {
            plan.forEach { entry ->
                packageManager.setComponentEnabledSetting(
                    component(context, entry.alias),
                    enabledState(entry.enabled),
                    PackageManager.DONT_KILL_APP
                )
            }
        }
        true
    } catch (_: Throwable) {
        false
    }

    private fun enabledState(enabled: Boolean): Int =
        if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        else PackageManager.COMPONENT_ENABLED_STATE_DISABLED

    private fun component(context: Context, alias: String): ComponentName =
        ComponentName(context.packageName, "${context.packageName}.$alias")

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
