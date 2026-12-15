package com.cardsmanager.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.WalletShapes
import com.cardsmanager.app.ui.theme.WalletSpacing

/**
 * 回收站：列出移入垃圾桶的卡片，可以恢复回卡包，也可以彻底删除（连照片一起）。
 */
@Composable
fun TrashDialog(
    cards: List<CardRecord>,
    onRestore: (CardRecord) -> Unit,
    onPurge: (CardRecord) -> Unit,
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
                    .testTag("trash_dialog"),
                shape = WalletShapes.dialog,
                fill = colors.surface,
                elevation = WalletDimens.controlElevation
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(
                            start = WalletSpacing.xl,
                            end = WalletSpacing.xl,
                            top = WalletSpacing.xl,
                            bottom = WalletSpacing.md
                        ),
                        verticalArrangement = Arrangement.spacedBy(WalletSpacing.xxs)
                    ) {
                        Text(
                            "回收站",
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            if (cards.isEmpty()) {
                                "垃圾桶是空的。长按首页卡片可以移到这里。"
                            } else {
                                "移入垃圾桶的卡片会保留卡面照片；彻底删除后无法恢复。"
                            },
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        cards.forEach { card ->
                            TrashRow(
                                card = card,
                                onRestore = { onRestore(card) },
                                onPurge = { onPurge(card) }
                            )
                        }
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(WalletSpacing.lg)
                            .testTag("trash_close")
                            .clickable(role = Role.Button, onClickLabel = "关闭", onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "关闭",
                            color = colors.accent,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrashRow(
    card: CardRecord,
    onRestore: () -> Unit,
    onPurge: () -> Unit
) {
    val colors = LocalWalletColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = WalletSpacing.xl, vertical = WalletSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(WalletSpacing.xs)
    ) {
        Text(
            card.name.ifBlank { "未命名卡片" },
            color = colors.textPrimary,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            listOfNotNull(card.category.label, card.issuer?.takeIf { it.isNotBlank() })
                .joinToString(" · "),
            color = colors.textSecondary,
            style = MaterialTheme.typography.bodySmall
        )
        Row(horizontalArrangement = Arrangement.spacedBy(WalletSpacing.lg)) {
            TextAction(
                text = "恢复",
                color = colors.accent,
                testTag = "trash_restore_${card.id}",
                onClick = onRestore
            )
            TextAction(
                text = "彻底删除",
                color = colors.danger,
                testTag = "trash_purge_${card.id}",
                onClick = onPurge
            )
        }
    }
}

@Composable
private fun TextAction(
    text: String,
    color: androidx.compose.ui.graphics.Color,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .testTag(testTag)
            .clickable(role = Role.Button, onClickLabel = text, onClick = onClick)
            .padding(vertical = WalletSpacing.xxs),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = color, style = MaterialTheme.typography.labelLarge)
    }
}
