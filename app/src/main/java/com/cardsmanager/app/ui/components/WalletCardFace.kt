package com.cardsmanager.app.ui.components

import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.requiredHeight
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.cardsmanager.app.ui.theme.palette
import com.cardsmanager.app.ui.theme.rememberReduceMotion
import com.cardsmanager.app.ui.util.CardBarcodeFormat
import com.cardsmanager.app.ui.util.resolveBarcodeFormat
import com.cardsmanager.app.ui.util.rememberCardBarcode
import com.cardsmanager.app.ui.util.rememberCardImage
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.launch

@Composable
fun WalletCardFace(
    card: CardRecord,
    imageFile: (String?) -> File?,
    expanded: Boolean,
    onFlip: () -> Unit,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    cardHeight: Dp = WalletDimens.cardHeight,
    stackLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val reduceMotion = rememberReduceMotion()
    val pressed by interaction.collectIsPressedAsState()
    var showViewer by remember(card.id) { mutableStateOf(false) }
    var viewerSide by remember(card.id) { mutableStateOf(ImageSlot.FRONT) }
    var dragging by remember(card.id) { mutableStateOf(false) }
    var back by remember(card.id) { mutableStateOf(false) }
    var backSign by remember(card.id) { mutableFloatStateOf(1f) }
    val hasMedia = card.frontImage != null || card.backImage != null
    val scope = rememberCoroutineScope()
    val flipAngle = remember(card.id) { Animatable(0f) }
    val angle = flipAngle.value
    LaunchedEffect(expanded) {
        if (!expanded) {
            back = false
            backSign = 1f
            flipAngle.snapTo(0f)
        }
    }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 720f),
        label = "wallet-card-press"
    )
    val normalizedAngle = ((angle % 360f) + 360f) % 360f
    val backVisible = expanded && (
        if (reduceMotion) back else normalizedAngle in 90f..270f
        )
    val shape = RoundedCornerShape(WalletDimens.cardRadius)
    val palette = card.theme.palette()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .requiredHeight(cardHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationY = if (!expanded || reduceMotion) {
                    0f
                } else if (backVisible) {
                    normalizedAngle - 180f
                } else if (normalizedAngle > 270f) {
                    normalizedAngle - 360f
                } else {
                    normalizedAngle
                }
                cameraDistance = 14 * density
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
            .pointerInput(card.id, expanded, back, backSign, reduceMotion) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        total = 0f
                        if (expanded) {
                            dragging = true
                            scope.launch { flipAngle.stop() }
                        }
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        total += amount
                        if (expanded && !reduceMotion) {
                            val width = size.width.toFloat().coerceAtLeast(1f)
                            val base = if (back) backSign * 180f else 0f
                            val target = (base + (total / width) * 180f)
                                .coerceIn(-540f, 540f)
                            scope.launch { flipAngle.snapTo(target) }
                        }
                    },
                    onDragEnd = {
                        dragging = false
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val threshold = width * 0.18f
                        var target = 0f
                        var targetBack = false
                        if (!expanded) {
                            if (abs(total) >= threshold) onSelect()
                        } else {
                            val base = if (back) backSign * 180f else 0f
                            if (abs(total) >= threshold) {
                                val direction = if (total < 0f) -1f else 1f
                                target = base + direction * 180f
                                targetBack = !back
                                backSign = if (targetBack) {
                                    if (target < 0f) -1f else 1f
                                } else {
                                    1f
                                }
                                back = targetBack
                                onFlip()
                            } else {
                                target = base
                                targetBack = back
                            }
                        }
                        total = 0f
                        if (!expanded || reduceMotion) {
                            scope.launch {
                                flipAngle.snapTo(if (targetBack) target else 0f)
                            }
                        } else {
                            scope.launch {
                                flipAngle.animateTo(
                                    targetValue = target,
                                    animationSpec = spring(
                                        dampingRatio = 0.86f,
                                        stiffness = 360f
                                    )
                                )
                                if (!targetBack) flipAngle.snapTo(0f)
                            }
                        }
                    },
                    onDragCancel = {
                        dragging = false
                        total = 0f
                        val target = if (expanded && back) backSign * 180f else 0f
                        if (reduceMotion || !expanded) {
                            scope.launch { flipAngle.snapTo(target) }
                        } else {
                            scope.launch {
                                flipAngle.animateTo(
                                    targetValue = target,
                                    animationSpec = spring(
                                        dampingRatio = 0.86f,
                                        stiffness = 360f
                                    )
                                )
                            }
                        }
                    }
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
        Box(Modifier.fillMaxSize()) {
            if (backVisible) {
                CardBarcodeBack(card, imageFile)
            } else {
                CardFront(card, imageFile)
            }
        }
        if (stackLabel != null) {
            Text(
                text = stackLabel.ifBlank { "未命名卡片" },
                color = Color.Black,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp, top = 10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.90f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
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
            }
        }
    }
}

@Composable
private fun CardBackImage(card: CardRecord, imageFile: (String?) -> File?) {
    val palette = card.theme.palette()
    val backGradient = if (palette.isLight) {
        listOf(Color(0xFF45464E), Color(0xFF202127))
    } else {
        palette.gradient
    }
    val backOnSecondary = if (palette.isLight) {
        Color.White.copy(alpha = 0.68f)
    } else {
        palette.onCardSecondary
    }
    val image = rememberCardImage(imageFile(card.backImage), 1600, card.backCrop)
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(backGradient))) {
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
                color = backOnSecondary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

@Composable
private fun CardBarcodeBack(card: CardRecord, imageFile: (String?) -> File?) {
    if (card.cardNumber.isNullOrBlank() && card.backImage != null) {
        CardBackImage(card, imageFile)
        return
    }
    val palette = card.theme.palette()
    val backGradient = if (palette.isLight) {
        listOf(Color(0xFF45464E), Color(0xFF202127))
    } else {
        palette.gradient
    }
    val backOnCard = if (palette.isLight) Color.White else palette.onCard
    val backOnSecondary = if (palette.isLight) {
        Color.White.copy(alpha = 0.68f)
    } else {
        palette.onCardSecondary
    }
    val format = resolveBarcodeFormat(card.category, card.barcodeFormat)
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(backGradient))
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
                Text("卡片条码", color = backOnCard, style = MaterialTheme.typography.labelMedium)
                Text(card.category.label, color = backOnSecondary, style = MaterialTheme.typography.labelSmall)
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
                    color = backOnCard,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.size(12.dp))
            }
        }
    }
}
