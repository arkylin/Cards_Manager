package com.cardsmanager.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.cardsmanager.app.settings.LauncherIconController
import com.cardsmanager.app.settings.SettingsStore
import com.cardsmanager.app.settings.ThemeMode
import com.cardsmanager.app.ui.App
import com.cardsmanager.app.ui.components.AppMark
import com.cardsmanager.app.ui.theme.walletColors
import kotlinx.coroutines.delay

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val coldStart = savedInstanceState == null
        setContent {
            var cover by remember { mutableStateOf(coldStart) }
            LaunchedEffect(Unit) {
                if (coldStart) {
                    delay(280)
                    cover = false
                }
            }
            val coverAlpha by animateFloatAsState(
                targetValue = if (cover) 1f else 0f,
                animationSpec = tween(200),
                label = "splash-cover"
            )
            Box(Modifier.fillMaxSize()) {
                App()
                // 系统闪屏只剩底色，图标由这里按当前风格画，换图标后不会再闪旧图标
                if (cover || coverAlpha > 0.01f) {
                    SplashCover(Modifier.alpha(coverAlpha))
                }
            }
        }
    }
}

@Composable
private fun SplashCover(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val icon = remember { LauncherIconController.stored(context) }
    val settings = remember(context) { SettingsStore(context) }
    // 底色跟明暗模式走，不能跟图标走：深色模式下用浅底图标色会先闪一屏白
    val dark = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val background = walletColors(dark, settings.themeStyle).background
    Box(
        modifier = modifier.fillMaxSize().background(background),
        contentAlignment = Alignment.Center
    ) {
        AppMark(icon = icon, size = 132.dp, withBackground = false)
    }
}
