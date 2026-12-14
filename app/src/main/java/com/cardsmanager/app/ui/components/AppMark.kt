package com.cardsmanager.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cardsmanager.app.settings.LauncherIcon
import com.cardsmanager.app.settings.foregroundRes
import com.cardsmanager.app.settings.markBackgroundRes

/**
 * 应用图标：直接画当前风格的前景资源，换风格后锁定页、闪屏不再残留旧图标。
 */
@Composable
fun AppMark(
    icon: LauncherIcon,
    size: Dp = 72.dp,
    modifier: Modifier = Modifier,
    withBackground: Boolean = true
) {
    Box(
        modifier = modifier
            .size(size)
            .then(
                if (withBackground) {
                    Modifier
                        .clip(RoundedCornerShape(size * 0.26f))
                        .background(colorResource(icon.markBackgroundRes))
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(icon.foregroundRes),
            contentDescription = null,
            modifier = Modifier.fillMaxSize()
        )
    }
}
