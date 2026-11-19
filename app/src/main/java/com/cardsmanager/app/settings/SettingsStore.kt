package com.cardsmanager.app.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class ThemeStyle {
    CLASSIC, MINIMAL, WARM;

    internal val storageName: String
        get() = if (this == CLASSIC) "GLASS" else name

    companion object {
        fun fromName(value: String?): ThemeStyle = when (value) {
            "GLASS", "CLASSIC" -> CLASSIC
            else -> entries.firstOrNull { it.name == value } ?: CLASSIC
        }
    }
}

enum class LockTimeout(val seconds: Int, val label: String) {
    IMMEDIATE(0, "立即"),
    THIRTY_SECONDS(30, "30 秒"),
    ONE_MINUTE(60, "1 分钟")
}

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var themeMode by mutableStateOf(
        ThemeMode.entries.firstOrNull { it.name == prefs.getString(KEY_THEME_MODE, null) }
            ?: ThemeMode.LIGHT
    )
        private set

    var themeStyle by mutableStateOf(
        ThemeStyle.fromName(prefs.getString(KEY_THEME_STYLE, null))
    )
        private set

    var stackCards by mutableStateOf(prefs.getBoolean(KEY_STACK_CARDS, true))
        private set

    var lockTimeout by mutableStateOf(
        LockTimeout.entries.firstOrNull { it.seconds == prefs.getInt(KEY_LOCK_TIMEOUT, -1) }
            ?: LockTimeout.THIRTY_SECONDS
    )
        private set

    fun updateThemeMode(mode: ThemeMode) {
        themeMode = mode
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun updateThemeStyle(style: ThemeStyle) {
        themeStyle = style
        prefs.edit().putString(KEY_THEME_STYLE, style.storageName).apply()
    }

    fun updateStackCards(enabled: Boolean) {
        stackCards = enabled
        prefs.edit().putBoolean(KEY_STACK_CARDS, enabled).apply()
    }

    fun updateLockTimeout(timeout: LockTimeout) {
        lockTimeout = timeout
        prefs.edit().putInt(KEY_LOCK_TIMEOUT, timeout.seconds).apply()
    }

    companion object {
        private const val PREFS = "wallet_settings"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_THEME_STYLE = "theme_style"
        private const val KEY_STACK_CARDS = "stack_cards"
        private const val KEY_LOCK_TIMEOUT = "lock_timeout_seconds"
    }
}
