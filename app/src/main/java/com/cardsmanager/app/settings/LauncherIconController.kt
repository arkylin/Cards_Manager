package com.cardsmanager.app.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

enum class LauncherIcon(val alias: String) {
    CLASSIC("ClassicLauncher"),
    MINIMAL("MinimalLauncher"),
    WARM("WarmLauncher");

    companion object {
        fun fromStored(value: String?): LauncherIcon =
            entries.firstOrNull { it.name == value } ?: CLASSIC
    }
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
