package com.cardsmanager.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val WalletColorScheme = darkColorScheme(
    primary = WalletAccent,
    onPrimary = Color.White,
    background = WalletBackground,
    onBackground = WalletTextPrimary,
    surface = WalletSurface,
    onSurface = WalletTextPrimary,
    surfaceVariant = WalletSurfaceHigh,
    onSurfaceVariant = WalletTextSecondary,
    error = WalletDanger,
    onError = Color.White,
    outline = WalletDivider,
    outlineVariant = WalletDivider
)

@Composable
fun CardsManagerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WalletColorScheme,
        typography = WalletTypography,
        content = content
    )
}
