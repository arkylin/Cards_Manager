package com.cardsmanager.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.cardsmanager.app.settings.ThemeStyle

@Immutable
data class WalletColors(
    val dark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val onAccent: Color,
    val accentButton: Color,
    val danger: Color,
    val success: Color,
    val scrim: Color,
    val glassFill: Color,
    val glassFillStrong: Color,
    val glassBorder: Color,
    val glassSheen: Color,
    val glassShade: Color
)

val LocalWalletColors = staticCompositionLocalOf { darkWalletColors(ThemeStyle.GLASS) }

fun walletColors(dark: Boolean, style: ThemeStyle): WalletColors =
    if (dark) darkWalletColors(style) else lightWalletColors(style)

fun darkWalletColors(style: ThemeStyle): WalletColors {
    val base = WalletColors(
        dark = true,
        background = Color(0xFF000000),
        surface = Color(0xFF101014),
        surfaceHigh = Color(0xFF1B1B21),
        divider = Color(0xFF2B2B33),
        textPrimary = Color(0xFFF7F7FA),
        textSecondary = Color(0xFFA3A3AE),
        textTertiary = Color(0xFF6E6E79),
        accent = Color(0xFF8B6CFF),
        onAccent = Color.White,
        accentButton = Color(0xFF6A4BE0),
        danger = Color(0xFFFF453A),
        success = Color(0xFF30D158),
        scrim = Color(0xCC000000),
        glassFill = Color(0x12FFFFFF),
        glassFillStrong = Color(0x1FFFFFFF),
        glassBorder = Color(0x33FFFFFF),
        glassSheen = Color(0x24FFFFFF),
        glassShade = Color(0x1A000000)
    )
    return when (style) {
        ThemeStyle.GLASS -> base
        ThemeStyle.MINIMAL -> base.copy(
            accent = Color(0xFFF7F7FA),
            onAccent = Color(0xFF050506),
            accentButton = Color(0xFFF7F7FA),
            glassFill = Color(0x0CFFFFFF),
            glassBorder = Color(0x24FFFFFF),
            glassSheen = Color(0x1AFFFFFF)
        )
        ThemeStyle.WARM -> base.copy(
            background = Color(0xFF0C0905),
            surface = Color(0xFF171008),
            textPrimary = Color(0xFFFBF3E8),
            textSecondary = Color(0xFFC4B29E),
            accent = Color(0xFFF0A04B),
            onAccent = Color(0xFF241505),
            accentButton = Color(0xFF9A5A12),
            glassFill = Color(0x14FFF1DD),
            glassBorder = Color(0x38FFD9B0),
            glassSheen = Color(0x24FFCE9A)
        )
    }
}

fun lightWalletColors(style: ThemeStyle): WalletColors {
    val base = WalletColors(
        dark = false,
        background = Color(0xFFF2F2F7),
        surface = Color(0xFFFFFFFF),
        surfaceHigh = Color(0xFFFFFFFF),
        divider = Color(0xFFD1D1D6),
        textPrimary = Color(0xFF1C1C1E),
        textSecondary = Color(0xFF6C6C70),
        textTertiary = Color(0xFF9A9AA0),
        accent = Color(0xFF6A4BE0),
        onAccent = Color.White,
        accentButton = Color(0xFF5B3FD1),
        danger = Color(0xFFD70015),
        success = Color(0xFF248A3D),
        scrim = Color(0x33000000),
        glassFill = Color(0x0A000000),
        glassFillStrong = Color(0x14000000),
        glassBorder = Color(0x1F000000),
        glassSheen = Color(0x33FFFFFF),
        glassShade = Color(0x0D000000)
    )
    return when (style) {
        ThemeStyle.GLASS -> base
        ThemeStyle.MINIMAL -> base.copy(
            accent = Color(0xFF1C1C1E),
            onAccent = Color.White,
            accentButton = Color(0xFF1C1C1E),
            glassFill = Color(0x08000000),
            glassBorder = Color(0x18000000),
            glassSheen = Color(0x26FFFFFF)
        )
        ThemeStyle.WARM -> base.copy(
            background = Color(0xFFFFF8F0),
            surface = Color(0xFFFFFDF9),
            textPrimary = Color(0xFF241505),
            textSecondary = Color(0xFF7A6553),
            divider = Color(0xFFE6D7C6),
            accent = Color(0xFFB36A1F),
            onAccent = Color.White,
            accentButton = Color(0xFF9A5A12),
            glassFill = Color(0x0F8A5A1E),
            glassBorder = Color(0x248A5A1E),
            glassSheen = Color(0x40FFFFFF)
        )
    }
}
