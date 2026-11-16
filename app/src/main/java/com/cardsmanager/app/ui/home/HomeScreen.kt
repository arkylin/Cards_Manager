package com.cardsmanager.app.ui.home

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.model.CardTheme
import com.cardsmanager.app.ui.components.PrimaryActionButton
import com.cardsmanager.app.ui.components.StackedCardList
import com.cardsmanager.app.ui.theme.WalletAccent
import com.cardsmanager.app.ui.theme.WalletBackground
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.WalletSurfaceHigh
import com.cardsmanager.app.ui.theme.WalletTextPrimary
import com.cardsmanager.app.ui.theme.WalletTextSecondary
import com.cardsmanager.app.ui.theme.palette
import java.io.File

@Composable
fun HomeScreen(
    cards: List<CardRecord>,
    imageFile: (String?) -> File?,
    loading: Boolean,
    onAdd: () -> Unit,
    onCardClick: (CardRecord) -> Unit
) {
    Column(Modifier.fillMaxSize().background(WalletBackground)) {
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
                    color = WalletTextPrimary,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "共 ${cards.size} 张卡片",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WalletTextSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            IconButton(
                onClick = onAdd,
                modifier = Modifier.size(WalletDimens.touchTarget)
                    .background(WalletSurfaceHigh, CircleShape)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "添加卡片", tint = WalletTextPrimary)
            }
        }
        when {
            loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = WalletAccent)
            }
            cards.isEmpty() -> EmptyWallet(onAdd, Modifier.fillMaxWidth().weight(1f))
            else -> StackedCardList(
                cards = cards,
                imageFile = imageFile,
                onCardClick = onCardClick,
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
        }
    }
}

@Composable
private fun EmptyWallet(onAdd: () -> Unit, modifier: Modifier = Modifier) {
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
                color = WalletTextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "拍照或从相册添加你的第一张卡",
                style = MaterialTheme.typography.bodyMedium,
                color = WalletTextSecondary,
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
                color = WalletTextSecondary,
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
