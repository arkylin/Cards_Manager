package com.cardsmanager.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.model.ImageSlot
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.WalletMotion
import com.cardsmanager.app.ui.theme.palette
import com.cardsmanager.app.ui.theme.rememberReduceMotion
import com.cardsmanager.app.ui.util.CardBarcodeFormat
import com.cardsmanager.app.ui.util.barcodeFormatFor
import com.cardsmanager.app.ui.util.rememberCardBarcode
import com.cardsmanager.app.ui.util.rememberCardImage
import java.io.File
import kotlin.math.abs

@Composable
fun WalletCardFace(
    card: CardRecord,
    imageFile: (String?) -> File?,
    flipped: Boolean,
    expanded: Boolean,
    onFlip: () -> Unit,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    cardHeight: Dp = WalletDimens.cardHeight,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val reduceMotion = rememberReduceMotion()
    val pressed by interaction.collectIsPressedAsState()
    var showViewer by remember(card.id) { mutableStateOf(false) }
    var viewerSide by remember(card.id) { mutableStateOf(ImageSlot.FRONT) }
    val hasMedia = card.frontImage != null || card.backImage != null
    val angle by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 190f),
        label = "wallet-card-flip"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 720f),
        label = "wallet-card-press"
    )
    val backVisible = if (reduceMotion) flipped else angle >= 90f
    val shape = RoundedCornerShape(WalletDimens.cardRadius)
    val palette = card.theme.palette()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(cardHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = WalletDimens.controlElevation,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.26f)
            )
            .clip(shape)
            .background(Brush.linearGradient(palette.gradient))
            .border(
                width = WalletDimens.hairline,
                color = palette.border,
                shape = shape
            )
            .pointerInput(card.id, expanded) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        total += amount
                    },
                    onDragEnd = {
                        if (abs(total) >= 64.dp.toPx()) {
                            if (!expanded) onSelect() else onFlip()
                        }
                        total = 0f
                    },
                    onDragCancel = { total = 0f }
                )
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = when {
                    !expanded -> "展开卡片"
                    hasMedia -> "查看大图"
                    else -> "卡片"
                },
                onClick = {
                    if (!expanded) {
                        onSelect()
                    } else if (hasMedia) {
                        viewerSide = if (backVisible) ImageSlot.BACK else ImageSlot.FRONT
                        showViewer = true
                    }
                }
            )
            .testTag("wallet_card_${card.id}")
            .semantics(mergeDescendants = true) {
                contentDescription = "卡片 ${card.name}，左右滑动切换正反面，轻点查看大图"
                stateDescription = if (backVisible) "背面" else "正面"
            }
    ) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                rotationY = if (reduceMotion) 0f else if (backVisible) angle - 180f else angle
                cameraDistance = 14 * density
            }
        ) {
            if (backVisible) CardBarcodeBack(card, imageFile) else CardFront(card, imageFile)
        }
        if (!backVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
                    .size(48.dp)
                    .testTag("card_edit")
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "编辑卡片",
                        onClick = onEdit
                    )
                    .semantics { contentDescription = "编辑卡片" },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(36.dp)
                        .background(
                            if (palette.isLight) {
                                Color.White.copy(alpha = 0.84f)
                            } else {
                                Color.Black.copy(alpha = 0.46f)
                            },
                            CircleShape
                        )
                        .border(WalletDimens.hairline, palette.border, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = palette.onCard,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        if (showViewer) {
            CardImageViewer(
                title = card.name,
                frontFile = imageFile(card.frontImage),
                frontCrop = card.frontCrop,
                backFile = imageFile(card.backImage),
                backCrop = card.backCrop,
                initialSide = viewerSide,
                onDismiss = { showViewer = false }
            )
        }
    }
}

@Composable
private fun CardFront(card: CardRecord, imageFile: (String?) -> File?) {
    val palette = card.theme.palette()
    Box(Modifier.fillMaxSize()) {
        CardBackground(card, imageFile)
        if (card.frontImage == null) {
            Icon(
                imageVector = card.category.icon,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 4.dp)
                    .size(112.dp),
                tint = palette.onCard.copy(alpha = 0.075f)
            )
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 20.dp, top = 12.dp, end = 76.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = card.name,
                    color = palette.onCard,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = card.category.label,
                    color = palette.onCardSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .background(palette.badgeFill, CircleShape)
                        .border(WalletDimens.hairline, palette.border, CircleShape)
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 20.dp, end = 78.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                card.maskedNumber?.let { number ->
                    Text(
                        text = number,
                        color = palette.onCard,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge.copy(
                            letterSpacing = 1.4.sp,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
                card.validUntil?.takeIf { it.isNotBlank() }?.let { validUntil ->
                    Text(
                        text = "有效期 $validUntil",
                        color = palette.onCardSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (card.maskedNumber == null && card.validUntil.isNullOrBlank()) {
                    Text(
                        text = "左右滑动切换正反面",
                        color = palette.onCardSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            Text(
                text = "左右滑动切换 · 轻点查看大图",
                color = palette.onCard,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = 12.dp)
                    .background(
                        if (palette.isLight) {
                            Color.White.copy(alpha = 0.82f)
                        } else {
                            Color.Black.copy(alpha = 0.46f)
                        },
                        CircleShape
                    )
                    .border(WalletDimens.hairline, palette.border, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
private fun CardBackImage(card: CardRecord, imageFile: (String?) -> File?) {
    val palette = card.theme.palette()
    val image = rememberCardImage(imageFile(card.backImage), 1600, card.backCrop)
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(palette.gradient))) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = "卡片背面照片",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.High
            )
        } else {
            Text(
                text = "背面图片不可用",
                color = palette.onCardSecondary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        Text(
            text = "左右滑动返回正面",
            color = palette.onCard,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = 12.dp)
                .background(
                    if (palette.isLight) {
                        Color.White.copy(alpha = 0.82f)
                    } else {
                        Color.Black.copy(alpha = 0.46f)
                    },
                    CircleShape
                )
                .border(WalletDimens.hairline, palette.border, CircleShape)
                .padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun CardBarcodeBack(card: CardRecord, imageFile: (String?) -> File?) {
    if (card.cardNumber.isNullOrBlank() && card.backImage != null) {
        CardBackImage(card, imageFile)
        return
    }
    val palette = card.theme.palette()
    val format = barcodeFormatFor(card.category)
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(palette.gradient))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        val density = LocalDensity.current
        val qrSize = (maxHeight - 70.dp).coerceIn(92.dp, 142.dp)
        val barcodeWidth = when (format) {
            CardBarcodeFormat.CODE_128 -> maxWidth
            CardBarcodeFormat.QR_CODE -> qrSize
        }
        val barcodeHeight = when (format) {
            CardBarcodeFormat.CODE_128 -> 88.dp
            CardBarcodeFormat.QR_CODE -> qrSize
        }
        val barcode = rememberCardBarcode(
            card.cardNumber,
            format,
            with(density) { barcodeWidth.roundToPx() },
            with(density) { barcodeHeight.roundToPx() }
        )
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("卡片条码", color = palette.onCard, style = MaterialTheme.typography.labelMedium)
                Text(card.category.label, color = palette.onCardSecondary, style = MaterialTheme.typography.labelSmall)
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(barcodeHeight)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .padding(8.dp)
                    .testTag("card_barcode"),
                contentAlignment = Alignment.Center
            ) {
                if (barcode != null) {
                    Image(
                        bitmap = barcode,
                        contentDescription = "卡片条码",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.None
                    )
                } else {
                    Text(
                        if (card.cardNumber.isNullOrBlank()) "暂无卡号，无法生成条码" else "条码生成失败",
                        Modifier.padding(horizontal = 16.dp),
                        color = Color.Black,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    card.cardNumber?.takeIf { it.isNotBlank() } ?: "无卡号",
                    color = palette.onCard,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.size(12.dp))
                Text("左右滑动返回正面", color = palette.onCardSecondary, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
