package com.cardsmanager.app.ui.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.model.CardTheme
import com.cardsmanager.app.ui.components.PrimaryActionButton
import com.cardsmanager.app.ui.components.AccordionCardPack
import com.cardsmanager.app.ui.components.GlassSurface
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.palette
import java.io.File

@Composable
fun HomeScreen(
    cards: List<CardRecord>,
    imageFile: (String?) -> File?,
    loading: Boolean,
    expandedCardId: String?,
    onExpandedChange: (String?) -> Unit,
    onAdd: () -> Unit,
    onSettings: () -> Unit,
    onEdit: (CardRecord) -> Unit,
    onDelete: (CardRecord) -> Unit
) {
    val colors = LocalWalletColors.current
    val context = LocalContext.current
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteConfirmed by rememberSaveable(pendingDeleteId) { mutableStateOf(false) }
    val pendingDelete = cards.firstOrNull { it.id == pendingDeleteId }
    Column(Modifier.fillMaxSize().background(colors.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(
                horizontal = WalletDimens.screenPadding,
                vertical = WalletDimens.sectionSpacing
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(WalletDimens.itemSpacing)
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "卡包",
                    style = MaterialTheme.typography.displayLarge,
                    color = colors.textPrimary,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "共 ${cards.size} 张卡片",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            Box(Modifier.size(WalletDimens.touchTarget), contentAlignment = Alignment.Center) {
                GlassSurface(Modifier.size(40.dp), shape = CircleShape) {}
                IconButton(onClick = onSettings, modifier = Modifier.size(WalletDimens.touchTarget)) {
                    Icon(Icons.Rounded.Settings, contentDescription = "设置", tint = colors.textPrimary)
                }
            }
            Box(Modifier.size(WalletDimens.touchTarget), contentAlignment = Alignment.Center) {
                GlassSurface(Modifier.size(40.dp), shape = CircleShape) {}
                IconButton(onClick = onAdd, modifier = Modifier.size(WalletDimens.touchTarget).testTag("home_add")) {
                    Icon(Icons.Rounded.Add, contentDescription = "添加卡片", tint = colors.textPrimary)
                }
            }
        }
        when {
            loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accent)
            }
            cards.isEmpty() -> EmptyWallet(onAdd, Modifier.fillMaxWidth().weight(1f))
            else -> Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = WalletDimens.screenPadding).padding(bottom = WalletDimens.sectionSpacing)) {
                AccordionCardPack(
                    cards = cards, imageFile = imageFile, expandedCardId = expandedCardId,
                    onExpandedChange = onExpandedChange, onEdit = onEdit,
                    onDelete = { pendingDeleteId = it.id },
                    onCopy = { card ->
                        val number = card.cardNumber?.takeIf { it.isNotBlank() }
                        if (number == null) {
                            Toast.makeText(context, "没有可复制的卡号", Toast.LENGTH_SHORT).show()
                        } else {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("卡号", number))
                            Toast.makeText(context, "卡号已复制", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }
    }
    if (pendingDelete != null) AlertDialog(
        onDismissRequest = { pendingDeleteId = null }, containerColor = colors.surface,
        titleContentColor = colors.textPrimary, textContentColor = colors.textSecondary,
        title = { Text("删除这张卡片？", style = MaterialTheme.typography.titleLarge) },
        text = { Text("删除后将同时移除本机保存的卡面照片，且无法恢复。", style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!deleteConfirmed) {
                        deleteConfirmed = true
                        pendingDeleteId = null
                        onDelete(pendingDelete)
                    }
                },
                modifier = Modifier.testTag("delete_confirm"), enabled = !deleteConfirmed,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.danger)
            ) { Text("删除") }
        },
        dismissButton = { TextButton(onClick = { pendingDeleteId = null }) { Text("取消") } }
    )
}

@Composable
private fun EmptyWallet(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalWalletColors.current
    BoxWithConstraints(modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = WalletDimens.screenPadding, vertical = WalletDimens.sectionSpacing),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            EmptyWalletIllustration()
            Spacer(Modifier.height(WalletDimens.sectionSpacing))
            Text(
                text = "还没有卡片",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "拍照或从相册添加你的第一张卡",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = WalletDimens.itemSpacing)
            )
            PrimaryActionButton(
                text = "添加第一张卡片",
                onClick = onAdd,
                modifier = Modifier.fillMaxWidth().padding(top = WalletDimens.sectionSpacing)
            )
            Text(
                text = "卡券、门票与会员卡都能收纳于此",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = WalletDimens.emptyStateSpacing)
            )
        }
    }
}

@Composable
private fun EmptyWalletIllustration() {
    val palettes = listOf(CardTheme.OCEAN, CardTheme.VIOLET, CardTheme.MIDNIGHT).map { it.palette() }
    Canvas(Modifier.size(width = 260.dp, height = 190.dp)) {
        val cardSize = Size(size.width * 0.80f, size.height * 0.68f)
        val corner = CornerRadius(WalletDimens.cardRadius.toPx())
        palettes.forEachIndexed { index, palette ->
            val origin = Offset(size.width * 0.10f, size.height * (0.08f + index * 0.08f))
            withTransform({ rotate((index - 1) * 8f, origin + Offset(cardSize.width / 2, cardSize.height / 2)) }) {
                drawRoundRect(
                    brush = Brush.linearGradient(palette.gradient, origin, origin + Offset(cardSize.width, cardSize.height)),
                    topLeft = origin,
                    size = cardSize,
                    cornerRadius = corner
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.10f),
                    topLeft = origin,
                    size = cardSize,
                    cornerRadius = corner,
                    style = Stroke(1.dp.toPx())
                )
                if (index == palettes.lastIndex) {
                    drawCircle(
                        color = palette.glow,
                        radius = 18.dp.toPx(),
                        center = origin + Offset(cardSize.width - 32.dp.toPx(), 32.dp.toPx())
                    )
                    drawRoundRect(
                        color = palette.onCard.copy(alpha = 0.35f),
                        topLeft = origin + Offset(20.dp.toPx(), 24.dp.toPx()),
                        size = Size(cardSize.width * 0.30f, 6.dp.toPx()),
                        cornerRadius = CornerRadius(3.dp.toPx())
                    )
                    drawRoundRect(
                        color = palette.onCard.copy(alpha = 0.15f),
                        topLeft = origin + Offset(20.dp.toPx(), cardSize.height - 28.dp.toPx()),
                        size = Size(cardSize.width * 0.46f, 5.dp.toPx()),
                        cornerRadius = CornerRadius(3.dp.toPx())
                    )
                }
            }
        }
    }
}
