package com.cardsmanager.app.ui.components

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalGraphicsContext
import com.cardsmanager.app.ui.theme.LocalWalletColors

@Immutable
data class LiquidGlassBackdrop(
    val layer: GraphicsLayer,
    val originInWindow: Offset
)

val LocalLiquidGlassBackdrop = staticCompositionLocalOf<LiquidGlassBackdrop?> { null }

@Composable
fun WalletBackdrop(
    modifier: Modifier = Modifier,
    backdropActive: Boolean = true,
    overlay: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    if (overlay == null) {
        Box(modifier.fillMaxSize().background(LocalWalletColors.current.background)) {
            AmbientCanvas()
            content()
        }
        return
    }

    val graphicsContext = LocalGraphicsContext.current
    val backdropLayer = remember(graphicsContext) { graphicsContext.createGraphicsLayer() }
    val blurredLayer = remember(graphicsContext) { graphicsContext.createGraphicsLayer() }
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val blurEffect = remember(canBlur) {
        if (canBlur) BlurEffect(18f, 18f, TileMode.Clamp) else null
    }
    var originInWindow by remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(graphicsContext, backdropLayer, blurredLayer) {
        onDispose {
            graphicsContext.releaseGraphicsLayer(backdropLayer)
            graphicsContext.releaseGraphicsLayer(blurredLayer)
        }
    }
    SideEffect {
        if (canBlur) blurredLayer.renderEffect = blurEffect
    }

    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                originInWindow = coordinates.positionInWindow()
            }
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (backdropActive) {
                        backdropLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        if (canBlur) {
                            blurredLayer.record {
                                drawLayer(backdropLayer)
                            }
                        }
                        drawLayer(backdropLayer)
                    } else {
                        this@drawWithContent.drawContent()
                    }
                }
        ) {
            CompositionLocalProvider(LocalLiquidGlassBackdrop provides null) {
                Box(Modifier.fillMaxSize().background(LocalWalletColors.current.background)) {
                    AmbientCanvas()
                    content()
                }
            }
        }
        CompositionLocalProvider(
            LocalLiquidGlassBackdrop provides if (backdropActive) {
                LiquidGlassBackdrop(
                    layer = if (canBlur) blurredLayer else backdropLayer,
                    originInWindow = originInWindow
                )
            } else {
                null
            }
        ) {
            overlay()
        }
    }
}

@Composable
private fun AmbientCanvas() {
    val colors = LocalWalletColors.current
    Canvas(Modifier.fillMaxSize()) {
        val firstCenter = Offset(size.width * 0.12f, size.height * 0.08f)
        val secondCenter = Offset(size.width * 0.92f, size.height * 0.72f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.ambientA, Color.Transparent),
                center = firstCenter,
                radius = size.maxDimension * 0.72f
            ),
            radius = size.maxDimension * 0.72f,
            center = firstCenter
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.ambientB, Color.Transparent),
                center = secondCenter,
                radius = size.maxDimension * 0.62f
            ),
            radius = size.maxDimension * 0.62f,
            center = secondCenter
        )
    }
}
