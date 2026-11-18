package com.cardsmanager.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.cardsmanager.app.settings.ThemeStyle

@Immutable
data class WalletColors(
    val dark: Boolean,
    val background: Color,
    val backgroundRaised: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfacePressed: Color,
    val fieldFill: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val onAccent: Color,
    val accentButton: Color,
    val accentSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val scrim: Color,
    val glassFill: Color,
    val glassFillStrong: Color,
    val glassBorder: Color,
    val glassSheen: Color,
    val glassShade: Color,
    val glassRefractionA: Color,
    val glassRefractionB: Color,
    val glassShadow: Color,
    val ambientA: Color,
    val ambientB: Color
) {
    val segmentedTrack: Color get() = if (dark) surfaceHigh else Color(0xFFE9E9EB)
    val switchTrack: Color get() = Color(0xFF34C759)
    val controlShadow: Color get() = Color.Black.copy(alpha = if (dark) 0.24f else 0.12f)
}

val LocalWalletColors = staticCompositionLocalOf { lightWalletColors(ThemeStyle.CLASSIC) }

fun walletColors(dark: Boolean, style: ThemeStyle): WalletColors =
    if (dark) darkWalletColors(style) else lightWalletColors(style)

fun darkWalletColors(style: ThemeStyle): WalletColors {
    val accent = when (style) {
        ThemeStyle.CLASSIC -> Color(0xFF0A84FF)
        ThemeStyle.MINIMAL -> Color(0xFFEBEBF5)
        ThemeStyle.WARM -> Color(0xFFFFB340)
    }
    return WalletColors(
        dark = true,
        background = Color.Black,
        backgroundRaised = Color(0xFF1C1C1E),
        surface = Color(0xFF1C1C1E),
        surfaceHigh = Color(0xFF2C2C2E),
        surfacePressed = Color(0xFF3A3A3C),
        fieldFill = Color(0xFF2C2C2E),
        divider = Color(0xFF545458).copy(alpha = 0.65f),
        textPrimary = Color(0xFFEBEBF5),
        textSecondary = Color(0xFFEBEBF5).copy(alpha = 0.60f),
        textTertiary = Color(0xFFEBEBF5).copy(alpha = 0.50f),
        accent = accent,
        onAccent = if (style == ThemeStyle.CLASSIC) Color.White else Color.Black,
        accentButton = accent,
        accentSoft = accent.copy(alpha = 0.16f),
        danger = Color(0xFFFF453A),
        dangerSoft = Color(0xFFFF453A).copy(alpha = 0.12f),
        success = Color(0xFF34C759),
        successSoft = Color(0xFF34C759).copy(alpha = 0.12f),
        warning = Color(0xFFFF9F0A),
        scrim = Color.Black.copy(alpha = 0.60f),
        glassFill = Color(0xFF1C1C1E),
        glassFillStrong = Color(0xFF2C2C2E),
        glassBorder = Color(0xFF545458).copy(alpha = 0.65f),
        glassSheen = Color.Transparent,
        glassShade = Color.Transparent,
        glassRefractionA = Color.Transparent,
        glassRefractionB = Color.Transparent,
        glassShadow = Color.Black.copy(alpha = 0.24f),
        ambientA = Color.Transparent,
        ambientB = Color.Transparent
    )
}

fun lightWalletColors(style: ThemeStyle): WalletColors {
    val accent = when (style) {
        ThemeStyle.CLASSIC -> Color(0xFF5B4BE4)
        ThemeStyle.MINIMAL -> Color(0xFF1C1C1E)
        ThemeStyle.WARM -> Color(0xFFA65E00)
    }
    return WalletColors(
        dark = false,
        background = Color(0xFFF2F2F7),
        backgroundRaised = Color.White,
        surface = Color.White,
        surfaceHigh = Color.White,
        surfacePressed = Color(0xFFD1D1D6),
        fieldFill = Color(0xFFF2F2F7),
        divider = Color(0xFF3C3C43).copy(alpha = 0.29f),
        textPrimary = Color.Black,
        textSecondary = Color(0xFF3C3C43).copy(alpha = 0.60f),
        textTertiary = Color(0xFF3C3C43).copy(alpha = 0.60f),
        accent = accent,
        onAccent = Color.White,
        accentButton = accent,
        accentSoft = accent.copy(alpha = 0.12f),
        danger = Color(0xFFFF3B30),
        dangerSoft = Color(0xFFFF3B30).copy(alpha = 0.10f),
        success = Color(0xFF34C759),
        successSoft = Color(0xFF34C759).copy(alpha = 0.10f),
        warning = Color(0xFFFF9500),
        scrim = Color.Black.copy(alpha = 0.40f),
        glassFill = Color.White,
        glassFillStrong = Color.White,
        glassBorder = Color(0xFF3C3C43).copy(alpha = 0.29f),
        glassSheen = Color.Transparent,
        glassShade = Color.Transparent,
        glassRefractionA = Color.Transparent,
        glassRefractionB = Color.Transparent,
        glassShadow = Color.Black.copy(alpha = 0.12f),
        ambientA = Color.Transparent,
        ambientB = Color.Transparent
    )
}
