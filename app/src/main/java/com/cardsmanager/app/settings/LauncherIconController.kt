package com.cardsmanager.app.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import com.cardsmanager.app.R

enum class LauncherIcon(val alias: String) {
    CLASSIC("ClassicLauncher"),
    MINIMAL("MinimalLauncher"),
    WARM("WarmLauncher");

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
    }

/** 前景画在哪个底色上：极简是深底，其余两套是浅底。 */
@get:ColorRes
val LauncherIcon.markBackgroundRes: Int
    get() = when (this) {
        LauncherIcon.MINIMAL -> R.color.launcher_background_minimal
        else -> R.color.launcher_background
    }

/** 风格与图标一一对应，换风格就是换图标。 */
fun ThemeStyle.toLauncherIcon(): LauncherIcon = when (this) {
    ThemeStyle.CLASSIC -> LauncherIcon.CLASSIC
    ThemeStyle.MINIMAL -> LauncherIcon.MINIMAL
    ThemeStyle.WARM -> LauncherIcon.WARM
}

internal data class AliasSwitch(val alias: String, val enabled: Boolean)

internal fun launcherSwitchPlan(desired: LauncherIcon): List<AliasSwitch> =
    listOf(AliasSwitch(desired.alias, true)) +
        LauncherIcon.entries
            .filter { it != desired }
            .map { AliasSwitch(it.alias, false) }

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

    fun defer(context: Context, icon: LauncherIcon): Boolean = apply(context, icon)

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

    fun reconcile(context: Context, desired: LauncherIcon): Boolean {
        if (stored(context) != desired) {
            prefs(context).edit().putString(KEY_ICON, desired.name).commit()
        }
        return isSettled(context, desired) ||
            switchComponents(context, launcherSwitchPlan(desired))
    }

    private fun isSettled(context: Context, desired: LauncherIcon): Boolean {
        val packageManager = context.packageManager
        return launcherSwitchPlan(desired).all { entry ->
            packageManager.getComponentEnabledSetting(component(context, entry.alias)) ==
                enabledState(entry.enabled)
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
