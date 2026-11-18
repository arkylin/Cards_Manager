package com.cardsmanager.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
            WalletIconButton(
                icon = Icons.Rounded.ArrowBackIosNew,
                contentDescription = backContentDescription,
                onClick = onBack,
                modifier = Modifier.align(Alignment.CenterStart)
            )
        }
        AnimatedVisibility(
            visible = !title.isNullOrBlank(),
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(120)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Text(
                text = title.orEmpty(),
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleMedium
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
    GlassSurface(
        modifier = modifier
            .heightIn(min = WalletDimens.touchTarget)
            .height(44.dp)
            .alpha(if (enabled) 1f else 0.48f),
        shape = WalletShapes.circle,
        fill = when {
            !enabled -> colors.glassFillStrong
            prominent -> colors.accentButton.copy(alpha = 0.90f)
            else -> colors.glassFillStrong
        },
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 17.dp),
        interactive = true,
        interactionSource = source,
        onClick = onClick,
        onClickLabel = text,
        enabled = enabled,
        elevation = 6.dp,
        gloss = 0.45f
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
