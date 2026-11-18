package com.cardsmanager.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.cardsmanager.app.ui.theme.LocalWalletColors

@Composable
fun ScrollEdgeScrim(modifier: Modifier = Modifier) {
    val colors = LocalWalletColors.current
    Box(
        modifier
            .fillMaxWidth()
            .height(104.dp)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to colors.background.copy(alpha = 0.98f),
                        0.55f to colors.background.copy(alpha = 0.88f),
                        1f to Color.Transparent
                    )
                )
            )
    )
}
