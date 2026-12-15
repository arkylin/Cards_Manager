package com.cardsmanager.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletDimens

/**
 * 顶部遮罩：盖住状态栏和工具栏两段，滚动内容从它下面穿过去。
 *
 * 高度必须是「状态栏内边距 + 工具栏」，并且从屏幕最顶端开始铺——之前只铺了工具栏那段，
 * 状态栏那一条是透明的，页面一滚就能看见卡片内容从状态栏底下划过去。
 */
@Composable
fun ScrollEdgeScrim(modifier: Modifier = Modifier) {
    val colors = LocalWalletColors.current
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.background)
    ) {
        Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
        Spacer(Modifier.height(WalletDimens.toolbarHeight))
    }
}
