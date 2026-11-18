package com.cardsmanager.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.WalletMotion
import com.cardsmanager.app.ui.theme.WalletShapes
import com.cardsmanager.app.ui.theme.rememberReduceMotion

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = WalletShapes.glass,
    fill: Color? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    interactive: Boolean = false,
    interactionSource: MutableInteractionSource? = null,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    enabled: Boolean = true,
    elevation: Dp = 8.dp,
    gloss: Float = 1f,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalWalletColors.current
    val backdrop = LocalLiquidGlassBackdrop.current
    val reduceMotion = rememberReduceMotion()
    var positionInWindow by remember { androidx.compose.runtime.mutableStateOf(Offset.Zero) }
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressedState = source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val pressed = interactive && pressedState.value && enabled
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) WalletMotion.PressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 720f),
        label = "glass-press-scale"
    )
    val shifted by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = WalletMotion.springy(),
        label = "glass-light-shift"
    )
    val shadowElevation by animateDpAsState(
        targetValue = if (pressed) (elevation * 0.45f).coerceAtLeast(1.dp) else elevation,
        animationSpec = WalletMotion.springy(),
        label = "glass-shadow"
    )
    val baseFill = fill ?: if (interactive) colors.glassFillStrong else colors.glassFill
    val glossStrength = gloss.coerceIn(0f, 1f)
    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = source,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClickLabel = onClickLabel,
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onGloballyPositioned { coordinates ->
                positionInWindow = coordinates.positionInWindow()
            }
            .then(clickModifier)
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                clip = false,
                ambientColor = colors.glassShadow,
                spotColor = colors.glassShadow
            )
            .clip(shape)
            .drawBehind {
                if (backdrop != null) {
                    val sample = backdrop
                    val offset = positionInWindow - sample.originInWindow
                    withTransform({
                        translate(-offset.x, -offset.y)
                    }) {
                        drawLayer(sample.layer)
                    }
                }
                drawRect(baseFill)
                val shift = size.width * 0.045f * shifted
                val sheen = Brush.radialGradient(
                    colors = listOf(
                        colors.glassSheen.copy(alpha = (if (colors.dark) 0.18f else 0.52f) * glossStrength),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.20f + shift, size.height * 0.02f),
                    radius = size.maxDimension * 0.86f
                )
                val refraction = Brush.radialGradient(
                    colors = listOf(
                        colors.glassRefractionB.copy(alpha = (if (colors.dark) 0.12f else 0.07f) * glossStrength),
                        colors.glassRefractionA.copy(alpha = (if (colors.dark) 0.09f else 0.06f) * glossStrength),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.88f - shift, size.height * 0.92f),
                    radius = size.maxDimension * 0.78f
                )
                val shade = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to Color.Transparent,
                        0.58f to Color.Transparent,
                        1f to colors.glassShade
                    )
                )
                val specular = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (if (colors.dark) 0.11f else 0.18f) * glossStrength),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.16f + shift, -size.height * 0.06f),
                    radius = size.width * 0.62f
                )
                drawRect(sheen)
                drawRect(refraction)
                drawRect(shade)
                drawOval(
                    brush = specular,
                    topLeft = Offset(-size.width * 0.08f + shift, -size.height * 0.34f),
                    size = Size(size.width * 0.78f, size.height * 0.82f)
                )
            }
            .border(
                width = if (focused) 2.dp else 1.dp,
                brush = if (focused) {
                    Brush.linearGradient(listOf(colors.accent, colors.accent))
                } else {
                    Brush.linearGradient(
                        colors = listOf(
                            colors.glassBorder,
                            colors.glassBorder.copy(alpha = 0.32f),
                            colors.glassRefractionA.copy(alpha = if (colors.dark) 0.14f else 0.08f)
                        )
                    )
                },
                shape = shape
            )
    ) {
        Box(
            modifier = Modifier.padding(contentPadding),
            propagateMinConstraints = true,
            content = content
        )
    }
}

@Composable
fun GroupedSurface(
    modifier: Modifier = Modifier,
    shape: Shape = WalletShapes.group,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalWalletColors.current
    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.divider, shape)
    ) {
        Box(
            modifier = Modifier.padding(contentPadding),
            propagateMinConstraints = true,
            content = content
        )
    }
}

@Composable
fun WalletIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color? = null,
    prominent: Boolean = false,
    interactionSource: MutableInteractionSource? = null
) {
    val colors = LocalWalletColors.current
    val source = interactionSource ?: remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(WalletDimens.touchTarget)
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            )
            .semantics {
                this.contentDescription = contentDescription
                role = Role.Button
            },
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(
            modifier = Modifier.size(WalletDimens.iconButtonSize),
            shape = WalletShapes.circle,
            interactive = true,
            interactionSource = source,
            enabled = enabled,
            elevation = 6.dp,
            fill = if (prominent) colors.accentButton.copy(alpha = 0.92f) else null
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint ?: if (prominent) colors.onAccent else colors.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
