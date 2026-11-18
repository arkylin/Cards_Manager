package com.cardsmanager.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.WalletShapes

@Composable
fun WalletToolbar(
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    title: String? = null,
    backContentDescription: String = "返回",
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    actionEnabled: Boolean = true,
    actionProminent: Boolean = true,
    actionTestTag: String? = null
) {
    val colors = LocalWalletColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(WalletDimens.toolbarHeight)
    ) {
        if (onBack != null) {
            val source = remember { MutableInteractionSource() }
            val focused by source.collectIsFocusedAsState()
            val pressed by source.collectIsPressedAsState()
            Box(
                Modifier.align(Alignment.CenterStart)
                    .size(WalletDimens.touchTarget)
                    .background(if (focused || pressed) colors.accentSoft else Color.Transparent, WalletShapes.circle)
                    .clickable(
                        interactionSource = source,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = backContentDescription,
                        onClick = onBack
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.ArrowBackIosNew, backContentDescription,
                    tint = colors.accent, modifier = Modifier.size(WalletDimens.iconSize))
            }
        }
        AnimatedVisibility(
            visible = !title.isNullOrBlank(),
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(120)),
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 80.dp)
        ) {
            Text(
                text = title.orEmpty(),
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (actionText != null && onAction != null) {
            ToolbarTextAction(
                text = actionText,
                onClick = onAction,
                enabled = actionEnabled,
                prominent = actionProminent,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .then(if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier)
            )
        }
    }
}

@Composable
fun ToolbarTextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    prominent: Boolean = true
) {
    val colors = LocalWalletColors.current
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val pressed by source.collectIsPressedAsState()
    if (!prominent) {
        Box(
            modifier.heightIn(min = WalletDimens.touchTarget)
                .background(if (focused || pressed) colors.accentSoft else Color.Transparent, WalletShapes.field)
                .clickable(interactionSource = source, indication = null, enabled = enabled,
                    role = Role.Button, onClickLabel = text, onClick = onClick)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(text, color = if (enabled) colors.accent else colors.textTertiary,
                style = MaterialTheme.typography.labelLarge)
        }
        return
    }
    GlassSurface(
        modifier = modifier
            .heightIn(min = WalletDimens.touchTarget)
            .height(48.dp),
        shape = WalletShapes.field,
        fill = if (enabled) colors.accentButton else colors.surfacePressed,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 17.dp),
        interactive = true,
        interactionSource = source,
        onClick = onClick,
        onClickLabel = text,
        enabled = enabled,
        elevation = 0.dp
    ) {
        Box(Modifier.heightIn(min = 44.dp), contentAlignment = Alignment.Center) {
            Text(
                text = text,
                color = if (!enabled) colors.textTertiary else if (prominent) colors.onAccent else colors.textPrimary,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
fun WalletToolbarRow(
    modifier: Modifier = Modifier,
    leading: @Composable () -> Unit = {},
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(WalletDimens.toolbarHeight)
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        trailing()
    }
}
