package com.cardsmanager.app.ui.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * 触感反馈。系统的 performHapticFeedback 走的是通用震动通道，X 轴线性马达上只得到
 * 一圈糊的抖动；这里直接用 Vibrator 的预置基元（EFFECT_TICK / EFFECT_CLICK），
 * 线性马达才会打出短促干脆的“咔哒”。系统设置里关掉触感时这些调用也会静默失败。
 */
object WalletHaptics {

    private fun vibrator(context: Context): Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()?.takeIf { it.hasVibrator() }

    private fun play(context: Context, effect: Int, fallbackMs: Long, fallbackAmplitude: Int) {
        val vibrator = vibrator(context) ?: return
        val vibration = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                VibrationEffect.createPredefined(effect)
            } else {
                VibrationEffect.createOneShot(fallbackMs, fallbackAmplitude)
            }
        }.getOrNull() ?: return
        runCatching { vibrator.vibrate(vibration) }
    }

    /** 长按拿起卡片：一下实的“拿起来”。 */
    fun pickUp(context: Context) = play(context, VibrationEffect.EFFECT_CLICK, 24L, 170)

    /** 拖过一张卡的分界：极短的一下，像滚轮过齿。 */
    fun tick(context: Context) = play(context, VibrationEffect.EFFECT_TICK, 8L, 120)

    /** 松手落位。 */
    fun drop(context: Context) = play(context, VibrationEffect.EFFECT_CLICK, 14L, 150)
}
