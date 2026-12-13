package com.cardsmanager.app.ui.otp

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/**
 * 验证码页面共用的时钟。
 *
 * 验证码按 30 秒（或自定义周期）滚动，倒计时环需要比秒更细的刷新才能平滑，
 * 所以按固定间隔读取系统时间，而不是等到整秒。
 */
@Composable
internal fun rememberOtpClock(intervalMillis: Long = 250L): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(intervalMillis) {
        while (true) {
            now = System.currentTimeMillis()
            delay(intervalMillis)
        }
    }
    return now
}
