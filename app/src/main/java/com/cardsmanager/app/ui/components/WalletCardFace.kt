package com.cardsmanager.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.palette
import com.cardsmanager.app.ui.util.CardBarcodeFormat
import com.cardsmanager.app.ui.util.barcodeFormatFor
import com.cardsmanager.app.ui.util.rememberCardBarcode
import java.io.File

@Composable
fun WalletCardFace(
    card: CardRecord,
    imageFile: (String?) -> File?,
    flipped: Boolean,
    onFlip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val angle by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = tween(420), label = "wallet-card-flip"
    )
    val backVisible = angle >= 90f
    val shape = RoundedCornerShape(WalletDimens.cardRadius)
    Box(
        modifier.fillMaxWidth().height(WalletDimens.cardHeight)
            .graphicsLayer { rotationY = angle; cameraDistance = 12 * density }
            .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
            .clickable(role = Role.Button, onClickLabel = "翻转卡片", onClick = onFlip)
            .testTag("wallet_card_${card.id}")
            .semantics(mergeDescendants = true) {
                contentDescription = "卡片 ${card.name}，轻点翻面"
                stateDescription = if (backVisible) "背面" else "正面"
            }
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer { rotationY = if (backVisible) 180f else 0f }) {
            if (backVisible) CardBarcodeBack(card) else CardFront(card, imageFile)
        }
    }
}

@Composable
private fun CardFront(card: CardRecord, imageFile: (String?) -> File?) {
    val palette = card.theme.palette()
    Box(Modifier.fillMaxSize()) {
        CardBackground(card, imageFile)
        Icon(
            card.category.icon, null,
            Modifier.align(Alignment.BottomEnd).padding(WalletDimens.itemSpacing).size(120.dp),
            tint = palette.onCard.copy(alpha = 0.10f)
        )
        Column(
            Modifier.align(Alignment.TopStart).padding(start = 20.dp, top = 12.dp, end = 80.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(card.name, color = palette.onCard, style = MaterialTheme.typography.titleLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(card.category.label, color = palette.onCard, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.background(Color.White.copy(alpha = 0.12f), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 2.dp))
        }
        GlassSurface(
            Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 16.dp).size(44.dp),
            shape = CircleShape
        ) { CardThumbnail(card) }
        Column(
            Modifier.align(Alignment.BottomStart).padding(WalletDimens.screenPadding).padding(end = 64.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            card.maskedNumber?.let {
                Text(it, color = palette.onCard, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.5.sp))
            }
            card.validUntil?.takeIf { it.isNotBlank() }?.let {
                Text("有效期 $it", color = palette.onCardSecondary,
                    style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun CardBarcodeBack(card: CardRecord) {
    val palette = card.theme.palette()
    val format = barcodeFormatFor(card.category)
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Brush.linearGradient(palette.gradient)).padding(12.dp)
    ) {
        val density = LocalDensity.current
        val barcodeWidth = when (format) {
            CardBarcodeFormat.CODE_128 -> maxWidth - 32.dp
            CardBarcodeFormat.QR_CODE -> 144.dp
        }
        val barcodeHeight = when (format) {
            CardBarcodeFormat.CODE_128 -> 88.dp
            CardBarcodeFormat.QR_CODE -> 144.dp
        }
        val barcode = rememberCardBarcode(card.cardNumber, format,
            with(density) { barcodeWidth.roundToPx() }, with(density) { barcodeHeight.roundToPx() })
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("条码", color = palette.onCard, style = MaterialTheme.typography.labelMedium)
                Text(card.category.label, color = palette.onCard, style = MaterialTheme.typography.labelMedium)
            }
            Box(
                Modifier.fillMaxWidth().height(barcodeHeight)
                    .clip(RoundedCornerShape(16.dp)).background(Color.White).testTag("card_barcode"),
                contentAlignment = Alignment.Center
            ) {
                if (barcode != null) {
                    Image(barcode, "卡片条码", Modifier.size(barcodeWidth, barcodeHeight),
                        contentScale = ContentScale.Fit, filterQuality = FilterQuality.None)
                } else {
                    Text(if (card.cardNumber.isNullOrBlank()) "暂无卡号，无法生成条码" else "条码生成失败",
                        Modifier.padding(horizontal = 16.dp), color = Color.Black,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                card.cardNumber?.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = palette.onCard, style = MaterialTheme.typography.labelMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f))
                } ?: Spacer(Modifier.weight(1f))
                Text("轻点返回卡面", color = palette.onCardSecondary,
                    style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
