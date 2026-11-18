package com.cardsmanager.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletDimens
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
    elevation: Dp = 2.dp,
    gloss: Float = 1f,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalWalletColors.current
    val reduceMotion = rememberReduceMotion()
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressedState by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val pressed = interactive && pressedState && enabled
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 720f),
        label = "surface-press-scale"
    )
    val baseFill = (fill ?: if (pressed) colors.surfacePressed else colors.surface)
        .compositeOver(colors.surface)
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
            .then(clickModifier)
            .shadow(
                elevation = if (pressed) 0.dp else elevation.coerceIn(0.dp, WalletDimens.controlElevation),
                shape = shape,
                clip = false,
                ambientColor = colors.controlShadow,
                spotColor = colors.controlShadow
            )
            .clip(shape)
            .background(baseFill)
            .border(
                width = if (focused) 2.dp else WalletDimens.hairline,
                color = if (focused) colors.accent else if (fill == null) colors.divider else Color.Transparent,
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
    Box(modifier.clip(shape).background(colors.surface)) {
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
            elevation = WalletDimens.controlElevation,
            fill = when {
                !enabled -> colors.surfacePressed
                prominent -> colors.accentButton
                else -> colors.surface
            }
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (!enabled) colors.textTertiary else tint ?: if (prominent) colors.onAccent else colors.textPrimary,
                    modifier = Modifier.size(WalletDimens.iconSize)
                )
            }
        }
    }
}
