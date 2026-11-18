package com.cardsmanager.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.cardsmanager.app.ui.theme.LocalWalletColors

@Composable
fun WalletBackdrop(
    modifier: Modifier = Modifier,
    backdropActive: Boolean = true,
    overlay: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier.fillMaxSize().background(LocalWalletColors.current.background)) {
        content()
        overlay?.invoke(this)
    }
}
