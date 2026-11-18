package com.cardsmanager.app.ui.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.cardsmanager.app.ui.components.AccordionCardPack
import com.cardsmanager.app.ui.components.PrimaryActionButton
import com.cardsmanager.app.ui.components.WalletBackdrop
import com.cardsmanager.app.ui.components.WalletDialog
import com.cardsmanager.app.ui.components.WalletIconButton
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletSpacing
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
    val context = LocalContext.current
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteConfirmed by rememberSaveable(pendingDeleteId) { mutableStateOf(false) }
    val pendingDelete = cards.firstOrNull { it.id == pendingDeleteId }
    val homeScrollState = rememberScrollState()

    WalletBackdrop(
        backdropActive = !homeScrollState.isScrollInProgress,
        overlay = {
            Row(
                Modifier.align(Alignment.TopEnd)
                    .padding(end = WalletSpacing.lg, top = WalletSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(WalletSpacing.xs)
            ) {
                WalletIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "设置",
                    onClick = onSettings
                )
                WalletIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "添加卡片",
                    onClick = onAdd,
                    enabled = !loading,
                    modifier = Modifier.testTag("home_add")
                )
            }
        }
    ) {
        Column(Modifier.fillMaxSize()) {
            HomeHeader(
                cardCount = cards.size
            )
            when {
                loading -> LoadingWallet(Modifier.fillMaxWidth().weight(1f))
                cards.isEmpty() -> EmptyWallet(
                    onAdd = onAdd,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    scrollState = homeScrollState
                )
                else -> Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(homeScrollState)
                        .padding(horizontal = WalletSpacing.lg)
                        .padding(bottom = WalletSpacing.xl)
                ) {
                    AccordionCardPack(
                        cards = cards,
                        imageFile = imageFile,
                        expandedCardId = expandedCardId,
                        onExpandedChange = onExpandedChange,
                        onEdit = onEdit,
                        onDelete = { pendingDeleteId = it.id; deleteConfirmed = false },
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

    }

    if (pendingDelete != null) {
        WalletDialog(
            title = "删除这张卡片？",
            message = "删除后将同时移除本机保存的卡面照片，且无法恢复。",
            confirmText = "删除",
            onConfirm = {
                if (!deleteConfirmed) {
                    deleteConfirmed = true
                    pendingDeleteId = null
                    onDelete(pendingDelete)
                }
            },
            onDismiss = { pendingDeleteId = null },
            destructive = true,
            confirmEnabled = !deleteConfirmed
        )
    }
}

@Composable
private fun HomeHeader(
    cardCount: Int
) {
    val colors = LocalWalletColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = WalletSpacing.lg)
            .padding(top = WalletSpacing.lg, bottom = WalletSpacing.md)
    ) {
        Text(
            text = "卡包",
            style = MaterialTheme.typography.displayLarge,
            color = colors.textPrimary,
            modifier = Modifier.padding(end = WalletDimens.touchTarget * 2 + WalletSpacing.xs)
                .semantics { heading() }
        )
        Spacer(Modifier.height(WalletSpacing.xs))
        Text(
            text = "共 $cardCount 张卡片 · 本地加密",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
    }
}

@Composable
private fun LoadingWallet(modifier: Modifier = Modifier) {
    val colors = LocalWalletColors.current
    Column(
        modifier = modifier.padding(bottom = 88.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                modifier = Modifier.fillMaxSize(),
                color = colors.accent,
                strokeWidth = 2.dp
            )
        }
        Spacer(Modifier.height(WalletSpacing.md))
        Text("正在读取本地卡包…", color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun EmptyWallet(
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState()
) {
    val colors = LocalWalletColors.current
    BoxWithConstraints(modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .heightIn(min = maxHeight)
                .padding(horizontal = WalletSpacing.xl)
                .padding(vertical = WalletSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            EmptyWalletIllustration()
            Spacer(Modifier.height(WalletSpacing.xl))
            Text(
                text = "还没有卡片",
                style = MaterialTheme.typography.headlineLarge,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(WalletSpacing.xs))
            Text(
                text = "拍照或从相册添加你的第一张卡片",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(WalletSpacing.lg))
            PrimaryActionButton(
                text = "添加第一张卡片",
                onClick = onAdd,
                modifier = Modifier.testTag("home_add_first")
            )
            Spacer(Modifier.height(WalletSpacing.md))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "无需账号 · 无网络权限",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textTertiary
                )
            }
        }
    }
}

@Composable
private fun EmptyWalletIllustration() {
    val colors = LocalWalletColors.current
    val palette = CardTheme.PORCELAIN.palette()
    Canvas(Modifier.size(width = 244.dp, height = 176.dp)) {
        val cardSize = Size(size.width * 0.78f, size.height * 0.67f)
        val radius = CornerRadius(20.dp.toPx())
        val cards = listOf(
            Triple(
                Offset(size.width * 0.11f, size.height * 0.06f),
                -8f,
                listOf(colors.surfaceHigh, colors.surface)
            ),
            Triple(
                Offset(size.width * 0.14f, size.height * 0.12f),
                -2f,
                listOf(colors.accentSoft, colors.surfaceHigh)
            ),
            Triple(
                Offset(size.width * 0.18f, size.height * 0.18f),
                3f,
                palette.gradient
            )
        )
        cards.forEach { (origin, rotation, gradientColors) ->
            val pivot = origin + Offset(cardSize.width / 2f, cardSize.height / 2f)
            withTransform({ rotate(rotation, pivot) }) {
                drawRoundRect(
                    color = colors.controlShadow,
                    topLeft = origin + Offset(0f, 6.dp.toPx()),
                    size = cardSize,
                    cornerRadius = radius
                )
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = gradientColors,
                        start = origin,
                        end = origin + Offset(cardSize.width, cardSize.height)
                    ),
                    topLeft = origin,
                    size = cardSize,
                    cornerRadius = radius
                )
                drawRoundRect(
                    color = colors.divider,
                    topLeft = origin,
                    size = cardSize,
                    cornerRadius = radius,
                    style = Stroke(1.dp.toPx())
                )
            }
        }
        val frontOrigin = cards.last().first + Offset(22.dp.toPx(), 20.dp.toPx())
        drawCircle(
            color = palette.avatarFill,
            radius = 24.dp.toPx(),
            center = frontOrigin + Offset(cardSize.width - 35.dp.toPx(), 34.dp.toPx())
        )
        drawRoundRect(
            color = palette.onCardSecondary,
            topLeft = frontOrigin,
            size = Size(cardSize.width * 0.34f, 5.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx())
        )
        drawRoundRect(
            color = palette.onCardSecondary.copy(alpha = 0.4f),
            topLeft = frontOrigin + Offset(0f, cardSize.height - 28.dp.toPx()),
            size = Size(cardSize.width * 0.48f, 4.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx())
        )
    }
}
