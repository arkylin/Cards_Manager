package com.cardsmanager.app.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cardsmanager.app.update.UpdateSource

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class ThemeStyle(val label: String) {
    CLASSIC("经典"),
    MINIMAL("极简"),
    WARM("暖调"),
    OCEAN("海盐"),
    FOREST("森野"),
    SAKURA("樱粉");

    internal val storageName: String
        get() = if (this == CLASSIC) "GLASS" else name

    companion object {
        fun fromName(value: String?): ThemeStyle = when (value) {
            "GLASS", "CLASSIC" -> CLASSIC
            else -> entries.firstOrNull { it.name == value } ?: CLASSIC
        }
    }
}

/** 首页卡片正面显示什么：照片，还是仅主题配色。 */
enum class CardFaceMode {
    PHOTO, COLOR;

    companion object {
        fun fromName(value: String?): CardFaceMode =
            entries.firstOrNull { it.name == value } ?: PHOTO
    }
}

/**
 * 翻到卡片背面时显示什么。
 * 自动：票务类给条码（默认二维码），其余类别有背面照片就给背面照片。
 */
enum class CardBackDisplay(val label: String) {
    AUTO("自动"),
    BARCODE("条码"),
    BACK_IMAGE("背面");

    companion object {
        fun fromName(value: String?): CardBackDisplay =
            entries.firstOrNull { it.name == value } ?: AUTO
    }
}

/** 已展开的卡片再次被轻点时做什么：看大图还是进编辑。 */
enum class ExpandedTapAction(val label: String) {
    VIEW_PHOTO("看大图"),
    EDIT("编辑卡片");

    companion object {
        fun fromName(value: String?): ExpandedTapAction =
            entries.firstOrNull { it.name == value } ?: VIEW_PHOTO
    }
}

/**
 * 堆叠长度：卡片堆叠时每张卡露出的高度。
 * 「整卡」= 每张都完整显示（只叠 16dp 边），其余三个值把卡堆压短。
 */
enum class CardSliceHeight(val value: Int) {
    FULL(0),
    ROOMY(120),
    STANDARD(100),
    COMPACT(80);

    val label: String get() = if (value == 0) "整卡" else "${value}dp"

    companion object {
        fun fromDp(value: Int?): CardSliceHeight =
            entries.firstOrNull { it.value == value } ?: FULL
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

    var cardFaceMode by mutableStateOf(
        CardFaceMode.fromName(prefs.getString(KEY_CARD_FACE_MODE, null))
    )
        private set

    var cardBackDisplay by mutableStateOf(
        CardBackDisplay.fromName(prefs.getString(KEY_CARD_BACK_DISPLAY, null))
    )
        private set

    var cardSliceHeight by mutableStateOf(
        CardSliceHeight.fromDp(prefs.getInt(KEY_CARD_SLICE_HEIGHT, -1))
    )
        private set

    var expandedTapAction by mutableStateOf(
        ExpandedTapAction.fromName(prefs.getString(KEY_EXPANDED_TAP_ACTION, null))
    )
        private set


    var lockTimeout by mutableStateOf(
        LockTimeout.entries.firstOrNull { it.seconds == prefs.getInt(KEY_LOCK_TIMEOUT, -1) }
            ?: LockTimeout.THIRTY_SECONDS
    )
        private set

    var updateSource by mutableStateOf(
        UpdateSource.fromName(prefs.getString(KEY_UPDATE_SOURCE, null))
    )
        private set

    var customUpdateUrl by mutableStateOf(prefs.getString(KEY_CUSTOM_UPDATE_URL, "").orEmpty())
        private set

    var autoCheckUpdate by mutableStateOf(prefs.getBoolean(KEY_AUTO_CHECK_UPDATE, true))
        private set

    var lastUpdateCheckAt by mutableStateOf(prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L))
        private set

    /** 用户选择「忽略此版本」后不再提示同一个版本。 */
    var skippedUpdateVersion by mutableStateOf(prefs.getInt(KEY_SKIPPED_UPDATE_VERSION, 0))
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

    fun updateCardFaceMode(mode: CardFaceMode) {
        cardFaceMode = mode
        prefs.edit().putString(KEY_CARD_FACE_MODE, mode.name).apply()
    }

    fun updateCardBackDisplay(display: CardBackDisplay) {
        cardBackDisplay = display
        prefs.edit().putString(KEY_CARD_BACK_DISPLAY, display.name).apply()
    }

    fun updateCardSliceHeight(height: CardSliceHeight) {
        cardSliceHeight = height
        prefs.edit().putInt(KEY_CARD_SLICE_HEIGHT, height.value).apply()
    }

    fun updateExpandedTapAction(action: ExpandedTapAction) {
        expandedTapAction = action
        prefs.edit().putString(KEY_EXPANDED_TAP_ACTION, action.name).apply()
    }

    fun updateLockTimeout(timeout: LockTimeout) {
        lockTimeout = timeout
        prefs.edit().putInt(KEY_LOCK_TIMEOUT, timeout.seconds).apply()
    }

    fun updateUpdateSource(source: UpdateSource) {
        updateSource = source
        prefs.edit().putString(KEY_UPDATE_SOURCE, source.name).apply()
    }

    fun updateCustomUpdateUrl(url: String) {
        customUpdateUrl = url
        prefs.edit().putString(KEY_CUSTOM_UPDATE_URL, url).apply()
    }

    fun updateAutoCheckUpdate(enabled: Boolean) {
        autoCheckUpdate = enabled
        prefs.edit().putBoolean(KEY_AUTO_CHECK_UPDATE, enabled).apply()
    }

    fun markUpdateChecked(at: Long = System.currentTimeMillis()) {
        lastUpdateCheckAt = at
        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, at).apply()
    }

    fun skipUpdateVersion(versionCode: Int) {
        skippedUpdateVersion = versionCode
        prefs.edit().putInt(KEY_SKIPPED_UPDATE_VERSION, versionCode).apply()
    }

    fun clearSkippedUpdate() {
        skippedUpdateVersion = 0
        prefs.edit().remove(KEY_SKIPPED_UPDATE_VERSION).apply()
    }

    companion object {
        private const val PREFS = "wallet_settings"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_THEME_STYLE = "theme_style"
        private const val KEY_STACK_CARDS = "stack_cards"
        private const val KEY_CARD_FACE_MODE = "card_face_mode"
        private const val KEY_CARD_BACK_DISPLAY = "card_back_display"
        private const val KEY_CARD_SLICE_HEIGHT = "card_slice_height"
        private const val KEY_EXPANDED_TAP_ACTION = "expanded_tap_action"
        private const val KEY_LOCK_TIMEOUT = "lock_timeout_seconds"
        private const val KEY_UPDATE_SOURCE = "update_source"
        private const val KEY_CUSTOM_UPDATE_URL = "custom_update_url"
        private const val KEY_AUTO_CHECK_UPDATE = "auto_check_update"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check_at"
        private const val KEY_SKIPPED_UPDATE_VERSION = "skipped_update_version"
    }
}
