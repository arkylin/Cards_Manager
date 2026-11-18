package com.cardsmanager.app.ui.theme

import androidx.compose.ui.graphics.Color

// Legacy constants are kept for camera chrome and the Android window theme.
val WalletBackground = Color.Black
val WalletSurface = Color(0xFF1C1C1E)
val WalletSurfaceHigh = Color(0xFF2C2C2E)
val WalletDivider = Color(0xFF545458).copy(alpha = 0.65f)
val WalletTextPrimary = Color(0xFFEBEBF5)
val WalletTextSecondary = WalletTextPrimary.copy(alpha = 0.60f)
val WalletTextTertiary = WalletTextPrimary.copy(alpha = 0.50f)
val WalletAccent = Color(0xFF0A84FF)
val WalletAccentButton = WalletAccent
val WalletDanger = Color(0xFFFF453A)
val WalletSuccess = Color(0xFF34C759)
val WalletScrim = Color(0xB8000000)

val WalletGlassFill = WalletSurface
val WalletGlassFillStrong = WalletSurfaceHigh
val WalletGlassBorder = WalletDivider
val WalletGlassSheen = Color.Transparent
val WalletGlassShade = Color.Transparent
