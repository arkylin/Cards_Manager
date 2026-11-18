package com.cardsmanager.app.ui.theme

import android.provider.Settings
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

object WalletMotion {
    const val PressedScale = 0.965f
    const val Quick = 110
    const val Standard = 240
    const val Emphasized = 320

    val easeOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val easeInOut = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

    fun <T> springy(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.84f,
        stiffness = 420f
    )

    fun <T> gentleSpring(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.88f,
        stiffness = 280f
    )

    fun <T> quickFade(): FiniteAnimationSpec<T> = tween(Quick, easing = easeOut)
    fun <T> standardFade(): FiniteAnimationSpec<T> = tween(Standard, easing = easeOut)
}

@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    fun readScale(): Float =
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    val scale = remember(context) { mutableFloatStateOf(readScale()) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                scale.floatValue = readScale()
            }
        }
        context.contentResolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer
        )
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    return scale.floatValue == 0f
}
