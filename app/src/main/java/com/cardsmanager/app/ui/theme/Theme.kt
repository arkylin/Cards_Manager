package com.cardsmanager.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.cardsmanager.app.settings.ThemeMode
import com.cardsmanager.app.settings.ThemeStyle

@Composable
fun CardsManagerTheme(
    mode: ThemeMode = ThemeMode.LIGHT,
    style: ThemeStyle = ThemeStyle.CLASSIC,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = walletColors(dark, style)
    val scheme = if (dark) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            primaryContainer = colors.accentSoft,
            onPrimaryContainer = colors.textPrimary,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceHigh,
            onSurfaceVariant = colors.textSecondary,
            surfaceContainer = colors.surface,
            surfaceContainerHigh = colors.surfaceHigh,
            surfaceContainerHighest = colors.surfacePressed,
            error = colors.danger,
            onError = if (colors.dark) Color(0xFF2B0709) else Color.White,
            outline = colors.textTertiary,
            outlineVariant = colors.divider,
            secondaryContainer = colors.accentSoft,
            onSecondaryContainer = colors.textPrimary
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            primaryContainer = colors.accentSoft,
            onPrimaryContainer = colors.textPrimary,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceHigh,
            onSurfaceVariant = colors.textSecondary,
            surfaceContainer = colors.surface,
            surfaceContainerHigh = colors.surfaceHigh,
            surfaceContainerHighest = colors.surfacePressed,
            error = colors.danger,
            onError = Color.White,
            outline = colors.textTertiary,
            outlineVariant = colors.divider,
            secondaryContainer = colors.accentSoft,
            onSecondaryContainer = colors.textPrimary
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity() ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(activity.window, view)
            controller.apply {
                isAppearanceLightStatusBars = !dark
            }
            WindowCompat.setDecorFitsSystemWindows(activity.window, false)
            applySystemBarColors(activity, controller, dark)
        }
    }

    CompositionLocalProvider(LocalWalletColors provides colors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = WalletTypography,
            shapes = Shapes(
                extraSmall = WalletShapes.small,
                small = WalletShapes.field,
                medium = WalletShapes.group,
                large = WalletShapes.dialog,
                extraLarge = WalletShapes.card
            ),
            content = content
        )
    }
}

/**
 * 相机、裁切、扫码这类深色全屏页：系统栏区域铺的是深色，图标必须翻成浅色，
 * 否则浅色图标压在浅色底/深色图标压在黑底上都看不清。离开时恢复主题设定。
 */
@Composable
fun ForceLightSystemBarIcons() {
    val view = LocalView.current
    val dark = LocalWalletColors.current.dark
    if (view.isInEditMode) return
    DisposableEffect(view) {
        val activity = view.context.findActivity()
        val controller = activity?.let { WindowCompat.getInsetsController(it.window, view) }
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            controller?.isAppearanceLightStatusBars = !dark
            controller?.isAppearanceLightNavigationBars = !dark
        }
    }
}

@Suppress("DEPRECATION")
private fun applySystemBarColors(
    activity: Activity,
    controller: androidx.core.view.WindowInsetsControllerCompat,
    dark: Boolean
) {
    activity.window.statusBarColor = android.graphics.Color.TRANSPARENT
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        activity.window.navigationBarColor = android.graphics.Color.TRANSPARENT
        controller.isAppearanceLightNavigationBars = !dark
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            activity.window.isNavigationBarContrastEnforced = false
        }
    } else {
        // API 26 cannot render dark navigation icons, so keep a dark bar for contrast.
        activity.window.navigationBarColor = android.graphics.Color.BLACK
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
