package com.cardsmanager.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletDimens

@Composable
fun ScrollEdgeScrim(modifier: Modifier = Modifier) {
    val colors = LocalWalletColors.current
    Box(
        modifier
            .fillMaxWidth()
            .height(WalletDimens.toolbarHeight)
            .background(colors.background)
    )
}
