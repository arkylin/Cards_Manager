package com.cardsmanager.app.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.ui.components.GroupedSurface
import com.cardsmanager.app.ui.components.ListDivider
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletSpacing
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.rememberReduceMotion

@Composable
fun ExpandedCardPanel(
    card: CardRecord,
    onBarcode: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalWalletColors.current
    val info = listOf(
        "类别" to card.category.label,
        "卡号" to card.cardNumber,
        "持有人" to card.holder,
        "有效期" to card.validUntil,
        "备注" to card.notes
    ).mapNotNull { (label, value) ->
        value?.takeIf { it.isNotBlank() }?.let { label to it }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(WalletSpacing.sm)
    ) {
        GroupedSurface(Modifier.fillMaxWidth().height(WalletDimens.actionBarHeight)) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val showBackImage = card.cardNumber.isNullOrBlank() && card.backImage != null
                val actions = listOf(
                    ActionSpec(
                        if (showBackImage) "背面" else "条码",
                        Icons.Rounded.QrCode,
                        "action_barcode",
                        onBarcode
                    ),
                    ActionSpec("复制", Icons.Rounded.ContentCopy, "action_copy", onCopy),
                    ActionSpec("编辑", Icons.Rounded.Edit, "action_edit", onEdit),
                    ActionSpec("删除", Icons.Rounded.Delete, "action_delete", onDelete, destructive = true)
                )
                actions.forEach { spec ->
                    ActionButton(
                        spec = spec,
                        enabled = if (spec.testTag == "action_copy" && card.cardNumber.isNullOrBlank()) false else true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        GroupedSurface(Modifier.fillMaxWidth()) {
            SelectionContainer {
                Column(Modifier.fillMaxWidth()) {
                    if (info.isEmpty()) {
                        Text(
                            "暂无更多信息",
                            Modifier.padding(WalletSpacing.md),
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        info.forEachIndexed { index, (label, value) ->
                            if (index > 0) ListDivider(startPadding = 16)
                            if (label == "备注") {
                                Column(
                                    Modifier.padding(WalletSpacing.md),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(label, color = colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                                    Text(value, color = colors.textPrimary, style = MaterialTheme.typography.bodyLarge)
                                }
                            } else {
                                Row(
                                    Modifier.fillMaxWidth().padding(WalletSpacing.md),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        label,
                                        Modifier.width(56.dp),
                                        color = colors.textSecondary,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        value,
                                        Modifier.weight(1f),
                                        color = colors.textPrimary,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class ActionSpec(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val testTag: String,
    val onClick: () -> Unit,
    val destructive: Boolean = false
)

@Composable
private fun ActionButton(
    spec: ActionSpec,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalWalletColors.current
    val reduceMotion = rememberReduceMotion()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduceMotion) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 700f),
        label = "card-action-scale"
    )
    val tint = when {
        spec.destructive -> colors.danger
        !enabled -> colors.textTertiary
        else -> colors.accent
    }
    Column(
        modifier = modifier
             .height(56.dp)
            .background(if (focused || pressed) colors.accentSoft else Color.Transparent)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClickLabel = spec.label,
                onClick = spec.onClick
            )
            .semantics {
                role = Role.Button
            }
            .testTag(spec.testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        Icon(spec.icon, contentDescription = null, Modifier.size(20.dp), tint = tint)
        Text(spec.label, color = tint, style = MaterialTheme.typography.labelSmall)
    }
}
