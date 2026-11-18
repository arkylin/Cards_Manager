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
)

val LocalWalletColors = staticCompositionLocalOf { darkWalletColors(ThemeStyle.GLASS) }

fun walletColors(dark: Boolean, style: ThemeStyle): WalletColors =
    if (dark) darkWalletColors(style) else lightWalletColors(style)

fun darkWalletColors(style: ThemeStyle): WalletColors {
    val base = WalletColors(
        dark = true,
        background = Color(0xFF08090B),
        backgroundRaised = Color(0xFF0F1114),
        surface = Color(0xFF141619),
        surfaceHigh = Color(0xFF1B1E22),
        surfacePressed = Color(0xFF22262B),
        fieldFill = Color(0xFF1A1C20),
        divider = Color(0x14FFFFFF),
        textPrimary = Color(0xFFF6F5F1),
        textSecondary = Color(0xFFAFB2B7),
        textTertiary = Color(0xFF858A90),
        accent = Color(0xFF9AA0FF),
        onAccent = Color(0xFF11121A),
        accentButton = Color(0xFF7D84FF),
        accentSoft = Color(0x269AA0FF),
        danger = Color(0xFFFF7179),
        dangerSoft = Color(0x24FF7179),
        success = Color(0xFF5BD38A),
        successSoft = Color(0x225BD38A),
        warning = Color(0xFFFFC25C),
        scrim = Color(0xB8000000),
        glassFill = Color(0x12FFFFFF),
        glassFillStrong = Color(0x1CFFFFFF),
        glassBorder = Color(0x36FFFFFF),
        glassSheen = Color(0x2EFFFFFF),
        glassShade = Color(0x33000000),
        glassRefractionA = Color(0xFF9AA3B0),
        glassRefractionB = Color(0xFF6D8790),
        glassShadow = Color(0x73000000),
        ambientA = Color(0x181A2B5A),
        ambientB = Color(0x0C0F3F42)
    )
    return when (style) {
        ThemeStyle.GLASS -> base
        ThemeStyle.MINIMAL -> base.copy(
            background = Color(0xFF090A0A),
            backgroundRaised = Color(0xFF101111),
            surface = Color(0xFF151616),
            surfaceHigh = Color(0xFF1C1D1D),
            surfacePressed = Color(0xFF242525),
            fieldFill = Color(0xFF1A1B1B),
            accent = Color(0xFFF0F0EA),
            onAccent = Color(0xFF0C0D0D),
            accentButton = Color(0xFFE8E8E1),
            accentSoft = Color(0x24F0F0EA),
            glassFill = Color(0x10FFFFFF),
            glassFillStrong = Color(0x1AFFFFFF),
            glassBorder = Color(0x30FFFFFF),
            glassRefractionA = Color(0x17FFFFFF),
            glassRefractionB = Color(0x0CFFFFFF),
            ambientA = Color(0x0C191A1A),
            ambientB = Color(0x061D1C1A)
        )
        ThemeStyle.WARM -> base.copy(
            background = Color(0xFF0C0A08),
            backgroundRaised = Color(0xFF13100D),
            surface = Color(0xFF18140F),
            surfaceHigh = Color(0xFF211B15),
            surfacePressed = Color(0xFF29221A),
            fieldFill = Color(0xFF1F1913),
            textPrimary = Color(0xFFF8F1E8),
            textSecondary = Color(0xFFC3B5A3),
            textTertiary = Color(0xFF938474),
            divider = Color(0x1AFFF1DD),
            accent = Color(0xFFF2B579),
            onAccent = Color(0xFF231508),
            accentButton = Color(0xFFD99352),
            accentSoft = Color(0x2AF2B579),
            danger = Color(0xFFFF7A73),
            dangerSoft = Color(0x24FF7A73),
            glassBorder = Color(0x38FFE0BD),
            glassSheen = Color(0x2CFFEEDB),
            glassRefractionA = Color(0x2ED99A59),
            glassRefractionB = Color(0x16B8D5C2),
            ambientA = Color(0x1C4A2A12),
            ambientB = Color(0x0B2A3B31)
        )
    }
}

fun lightWalletColors(style: ThemeStyle): WalletColors {
    val base = WalletColors(
        dark = false,
        background = Color(0xFFF4F3EF),
        backgroundRaised = Color(0xFFFBFAF7),
        surface = Color(0xFFFEFDFB),
        surfaceHigh = Color(0xFFFFFFFF),
        surfacePressed = Color(0xFFEAE9E4),
        fieldFill = Color(0xFFECEBE6),
        divider = Color(0x14171813),
        textPrimary = Color(0xFF151714),
        textSecondary = Color(0xFF5F625C),
        textTertiary = Color(0xFF6B6E67),
        accent = Color(0xFF535FDE),
        onAccent = Color.White,
        accentButton = Color(0xFF4651CC),
        accentSoft = Color(0x1F535FDE),
        danger = Color(0xFFC72E3B),
        dangerSoft = Color(0x17C72E3B),
        success = Color(0xFF2E7D4F),
        successSoft = Color(0x172E7D4F),
        warning = Color(0xFF9A5B00),
        scrim = Color(0x59000000),
        glassFill = Color(0x70FFFFFF),
        glassFillStrong = Color(0xAAFFFFFF),
        glassBorder = Color(0xD9FFFFFF),
        glassSheen = Color(0xB8FFFFFF),
        glassShade = Color(0x16000000),
        glassRefractionA = Color(0xFF5D6C78),
        glassRefractionB = Color(0xFF5B7A72),
        glassShadow = Color(0x26000000),
        ambientA = Color(0x0D2C54A6),
        ambientB = Color(0x082F7E74)
    )
    return when (style) {
        ThemeStyle.GLASS -> base
        ThemeStyle.MINIMAL -> base.copy(
            background = Color(0xFFF3F3F0),
            backgroundRaised = Color(0xFFFAFAF7),
            surface = Color(0xFFFDFDFA),
            surfaceHigh = Color(0xFFFFFFFF),
            surfacePressed = Color(0xFFE8E8E3),
            fieldFill = Color(0xFFEBEBE6),
            accent = Color(0xFF252723),
            onAccent = Color.White,
            accentButton = Color(0xFF1B1D1A),
            accentSoft = Color(0x1F252723),
            glassFill = Color(0x76FFFFFF),
            glassFillStrong = Color(0xB3FFFFFF),
            glassBorder = Color(0xE6FFFFFF),
            glassRefractionA = Color(0x0F252723),
            glassRefractionB = Color(0x07FFFFFF),
            ambientA = Color(0x0A1A1C1B),
            ambientB = Color(0x051B1A16)
        )
        ThemeStyle.WARM -> base.copy(
            background = Color(0xFFF6F1E9),
            backgroundRaised = Color(0xFFFCF8F1),
            surface = Color(0xFFFFFCF7),
            surfaceHigh = Color(0xFFFFFEFB),
            surfacePressed = Color(0xFFEDE5D9),
            fieldFill = Color(0xFFEDE5D9),
            divider = Color(0x1A241505),
            textPrimary = Color(0xFF21170D),
            textSecondary = Color(0xFF695B4D),
            textTertiary = Color(0xFF75685B),
            accent = Color(0xFF985019),
            onAccent = Color.White,
            accentButton = Color(0xFF874512),
            accentSoft = Color(0x1F985019),
            danger = Color(0xFFB52D2A),
            dangerSoft = Color(0x17B52D2A),
            glassFill = Color(0x76FFF9F0),
            glassFillStrong = Color(0xB3FFFDF8),
            glassBorder = Color(0xE6FFFDF8),
            glassSheen = Color(0xC4FFFFFF),
            glassRefractionA = Color(0x14985019),
            glassRefractionB = Color(0x0AB79058),
            ambientA = Color(0x0FC18A4B),
            ambientB = Color(0x085C7A6D)
        )
    }
}
