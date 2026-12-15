package com.cardsmanager.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.gestures.detectTapGestures
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.WalletShapes
import com.cardsmanager.app.ui.theme.WalletSpacing

/**
 * 长按卡片但没拖动时弹出的操作菜单：移到垃圾桶（可恢复）或直接删除（连照片一起删）。
 */
@Composable
fun CardActionSheet(
    card: CardRecord,
    onTrash: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalWalletColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(colors.scrim)
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(onDismiss) { detectTapGestures { onDismiss() } }
            )
            GlassSurface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(WalletSpacing.xl)
                    .widthIn(max = WalletDimens.dialogMaxWidth)
                    .fillMaxWidth()
                    .testTag("card_action_sheet"),
                shape = WalletShapes.dialog,
                fill = colors.surface,
                elevation = WalletDimens.controlElevation
            ) {
                Column(Modifier.fillMaxWidth().padding(vertical = WalletSpacing.sm)) {
                    Column(
                        Modifier.padding(horizontal = WalletSpacing.xl, vertical = WalletSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(WalletSpacing.xxs)
                    ) {
                        Text(
                            text = card.name.ifBlank { "这张卡" },
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "要拿这张卡怎么办？",
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    ActionRow(
                        icon = Icons.Rounded.DeleteOutline,
                        title = "移到垃圾桶",
                        subtitle = "从卡包移出，之后还能恢复",
                        testTag = "card_action_trash",
                        onClick = onTrash
                    )
                    ActionRow(
                        icon = Icons.Rounded.DeleteForever,
                        title = "删除卡片",
                        subtitle = "连卡面照片一起删掉，不能恢复",
                        testTag = "card_action_delete",
                        destructive = true,
                        onClick = onDelete
                    )
                    Spacer(Modifier.height(WalletSpacing.xs))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = WalletSpacing.lg)
                            .height(WalletDimens.touchTarget)
                            .testTag("card_action_cancel")
                            .clickable(role = Role.Button, onClickLabel = "取消", onClick = onDismiss)
                            .semantics { contentDescription = "取消" },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "取消",
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
    destructive: Boolean = false
) {
    val colors = LocalWalletColors.current
    val tint = if (destructive) colors.danger else colors.accent
    Row(
        Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(role = Role.Button, onClickLabel = title, onClick = onClick)
            .padding(horizontal = WalletSpacing.xl, vertical = WalletSpacing.sm)
            .semantics { contentDescription = title },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WalletSpacing.md)
    ) {
        Box(
            Modifier
                .size(WalletSpacing.xxl)
                .background(
                    if (destructive) colors.dangerSoft else colors.accentSoft,
                    WalletShapes.small
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(WalletDimens.iconSize))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = if (destructive) colors.danger else colors.textPrimary, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}
