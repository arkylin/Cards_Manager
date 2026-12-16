package com.cardsmanager.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ZoomIn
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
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
import com.cardsmanager.app.settings.CardBackDisplay
import com.cardsmanager.app.ui.theme.CardPalette
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.palette
import com.cardsmanager.app.ui.theme.rememberReduceMotion
import com.cardsmanager.app.ui.util.CardBackFace
import com.cardsmanager.app.ui.util.CardBarcodeFormat
import com.cardsmanager.app.ui.util.resolveBarcodeFormat
import com.cardsmanager.app.ui.util.resolveCardBackFace
import com.cardsmanager.app.ui.util.rememberCardBarcode
import com.cardsmanager.app.ui.util.rememberCardImage
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WalletCardFace(
    card: CardRecord,
    imageFile: (String?) -> File?,
    expanded: Boolean,
    onFlip: () -> Unit,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    cardHeight: Dp = WalletDimens.cardHeight,
    /** 已展开的卡片再次轻点时进编辑（true）还是看大图（false），由设置决定。 */
    expandedOpensEditor: Boolean = false,
    showPhoto: Boolean = true,
    /** 翻到背面显示条码、背面照片，还是按类别自动。 */
    backDisplay: CardBackDisplay = CardBackDisplay.AUTO,
    /** 被长按拿起、正在拖动排序：加一层抬升阴影，看起来离开了卡堆。 */
    lifted: Boolean = false,
    dragHandle: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val reduceMotion = rememberReduceMotion()
    val pressed by interaction.collectIsPressedAsState()
    val viewerHost = LocalCardViewerHost.current
    var back by remember(card.id) { mutableStateOf(false) }
    var backSign by remember(card.id) { mutableFloatStateOf(1f) }
    var dragging by remember(card.id) { mutableStateOf(false) }
    val hasMedia = card.frontImage != null || card.backImage != null
    val scope = rememberCoroutineScope()
    val flipAngle = remember(card.id) { Animatable(0f) }
    val velocityTracker = remember(card.id) { VelocityTracker() }
    val angle = flipAngle.value
    LaunchedEffect(expanded) {
        if (!expanded) {
            back = false
            backSign = 1f
            dragging = false
            flipAngle.snapTo(0f)
        }
    }
    val pressedScale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 720f),
        label = "wallet-card-press"
    )
    // 拿起/放下的抬升量：阴影随它一次性涨起来再落回去，手感比瞬间切换干净
    val hold by animateFloatAsState(
        targetValue = if (lifted) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 620f),
        label = "wallet-card-hold"
    )
    val normalizedAngle = ((angle % 360f) + 360f) % 360f
    val backVisible = expanded && (
        if (reduceMotion) back else normalizedAngle in 90f..270f
        )
    // 0 = 正对镜头，1 = 完全侧立；光影、抬升、缩放都跟着它走
    // 大图交给根布局上的预览宿主：Dialog 的窗口会被系统栏内缩，黑底铺不满状态栏
    fun showFullPhoto() {
        viewerHost?.show(
            CardViewerTarget(
                title = card.name,
                frontFile = imageFile(card.frontImage),
                frontCrop = card.frontCrop,
                backFile = imageFile(card.backImage),
                backCrop = card.backCrop,
                initialSide = if (backVisible) ImageSlot.BACK else ImageSlot.FRONT
            )
        )
    }
    // 0 = 正对镜头，1 = 完全侧立；光影、抬升、缩放都跟着它走
    val lateral = abs(sin(angle * (PI.toFloat() / 180f))).coerceIn(0f, 1f)
    val lift = lateral * lateral
    // 拖动期间不再叠加按压回缩，避免翻转时卡片一直"缩着"
    val pressScale = if (dragging || reduceMotion) 1f else pressedScale
    val cardShape = RoundedCornerShape(WalletDimens.cardRadius)
    val palette = card.theme.palette()

    // 外层盒子只负责尺寸与手势，不参与 3D 变换。手势若挂在旋转层里，卡片转到接近侧立时
    // 命中区会被压成一条线，手指滑出就丢事件，翻转会卡在半路。
    Box(
        modifier = modifier
            .fillMaxWidth()
            .requiredHeight(cardHeight)
            .pointerInput(card.id, expanded, back, backSign, reduceMotion) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        total = 0f
                        dragging = expanded
                        velocityTracker.resetTracking()
                        if (expanded) scope.launch { flipAngle.stop() }
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        total += amount
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        if (expanded && !reduceMotion) {
                            val width = size.width.toFloat().coerceAtLeast(1f)
                            val base = if (back) backSign * 180f else 0f
                            // 手指滑过 0.6 个卡宽走完 180°，比 1:1 更跟手
                            val target = (base + (total / width) * 300f)
                                .coerceIn(-360f, 360f)
                            scope.launch { flipAngle.snapTo(target) }
                        }
                    },
                    onDragEnd = {
                        dragging = false
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val threshold = width * 0.28f
                        val velocity = velocityTracker.calculateVelocity().x
                        val wasBack = back
                        var target = if (wasBack) backSign * 180f else 0f
                        var flipped = false
                        if (!expanded) {
                            if (abs(total) >= threshold) onSelect()
                        } else {
                            val base = if (wasBack) backSign * 180f else 0f
                            val farEnough = abs(total) >= threshold
                            // 轻扫也算：位移不必过关，但速度要够，且方向和位移一致
                            val flicked = abs(total) >= width * 0.08f &&
                                abs(velocity) >= 900f * density &&
                                velocity * total > 0f
                            if (farEnough || flicked) {
                                val driver = if (farEnough) total else velocity
                                target = base + (if (driver < 0f) -180f else 180f)
                                flipped = true
                                back = !wasBack
                                backSign = if (back) (if (target < 0f) -1f else 1f) else 1f
                                onFlip()
                            } else {
                                target = base
                            }
                        }
                        total = 0f
                        if (!expanded || reduceMotion) {
                            scope.launch { flipAngle.snapTo(if (back) target else 0f) }
                        } else {
                            // 只把朝着落点的速度带进吸附，反向甩动不该拖着动画走
                            val toward =
                                if ((target - flipAngle.value) * velocity >= 0f) velocity else 0f
                            scope.launch {
                                flipAngle.animateTo(
                                    targetValue = target,
                                    animationSpec = if (flipped) {
                                        spring(
                                            dampingRatio = 0.90f,
                                            stiffness = 500f,
                                            visibilityThreshold = 0.35f
                                        )
                                    } else {
                                        spring(dampingRatio = 1.0f, stiffness = 600f)
                                    },
                                    initialVelocity = (toward * 300f / width).coerceIn(-720f, 720f)
                                )
                                if (!back) flipAngle.snapTo(0f)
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
                                    animationSpec = spring(dampingRatio = 1.0f, stiffness = 600f)
                                )
                            }
                        }
                    }
                )
            }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = when {
                    !expanded -> "展开这张卡片"
                    expandedOpensEditor || !hasMedia -> "编辑卡片"
                    else -> "查看大图"
                },
                onClick = {
                    // 轻点先展开；已经展开时按设置进编辑或看大图。
                    // 收起靠轻点下一张卡（底部把手）或点别的卡，这样「再点一下」不会只是缩回去
                    when {
                        !expanded -> onSelect()
                        expandedOpensEditor || !hasMedia -> onEdit()
                        else -> showFullPhoto()
                    }
                }
            )
            // 堆叠时任何一张卡都能长按：拖动是排序，按住不动松手是操作菜单
            .then(dragHandle)
            .testTag("wallet_card_${card.id}")
            .semantics(mergeDescendants = true) {
                contentDescription = when {
                    !expanded -> "卡片 ${card.name}，轻点展开，长按拖动排序或打开操作菜单"
                    else -> {
                        val action = if (expandedOpensEditor || !hasMedia) "编辑" else "查看大图"
                        "卡片 ${card.name}，左右滑动切换正反面，轻点$action，长按拖动排序或打开操作菜单"
                    }
                }
                stateDescription = if (backVisible) "背面" else "正面"
            }
    ) {
        // 阴影层：不参与旋转，只按整卡轮廓投影。侧立时卡片本体变窄，阴影若保持全宽
        // 会剩下一大片矩形；所以让它随侧立程度淡出并向下偏移，像卡片立起来投在地上。
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    shape = cardShape
                    clip = false
                    val shadowAlpha = (1f - 0.88f * lift).coerceIn(0f, 1f)
                    alpha = if (shadowAlpha < 0.02f) 0f else shadowAlpha
                    translationY = 3.dp.toPx() * lift + 10.dp.toPx() * hold
                    // 拿起时投影拉大、往下偏，卡片与卡堆之间出现一道阴影缝
                    shadowElevation = (2.dp + 9.dp * lift + 22.dp * hold).toPx()
                }
        )
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationY = if (!expanded || reduceMotion) {
                        0f
                    } else if (backVisible) {
                        normalizedAngle - 180f
                    } else if (normalizedAngle > 270f) {
                        normalizedAngle - 360f
                    } else {
                        normalizedAngle
                    }
                    // cameraDistance 取卡宽的 1.25 倍：近边被放大、远边被压缩，翻转中段
                    // 上下边缘呈斜线。这是真机实测值——模拟器不走 3D 透视，测不出这个效果。
                    cameraDistance = if (size.width > 64) size.width * 1.25f else 1250f
                    // 侧立时整卡抬起 4dp 并微微放大，像被手指拿起来，而不是纸片变窄
                    translationY = -4.dp.toPx() * lift
                    scaleX = pressScale * (1f + 0.012f * lift)
                    scaleY = scaleX
                    transformOrigin = TransformOrigin.Center
                    shape = cardShape
                    clip = true
                }
                .drawWithContent {
                    drawContent()
                    if (lift > 0.002f) {
                        // 受光：整体随侧立压暗，上限 14%
                        drawRect(Color.Black.copy(alpha = 0.14f * lift))
                        // 远端再压一层，近亮远暗，立体感更接近实体卡
                        val farSide = if (normalizedAngle in 0f..180f) 1f else -1f
                        drawRect(
                            brush = Brush.horizontalGradient(
                                if (farSide > 0f) {
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.10f * lift))
                                } else {
                                    listOf(Color.Black.copy(alpha = 0.10f * lift), Color.Transparent)
                                }
                            )
                        )
                    }
                }
                .background(Brush.linearGradient(palette.gradient))
                .border(
                    width = WalletDimens.hairline,
                    color = palette.border,
                    shape = cardShape
                )
        ) {
            Box(Modifier.fillMaxSize()) {
                if (backVisible) {
                    when (resolveCardBackFace(card, backDisplay)) {
                        CardBackFace.BACK_IMAGE -> CardBackImage(card, imageFile)
                        CardBackFace.BARCODE -> CardBarcodeBack(card, imageFile)
                    }
                } else {
                    CardFront(card, imageFile, showPhoto)
                }
            }
            // 照片卡没有文字层：名称和「类别 / 发卡行」都做成白底小圆标压在卡面上，
            // 和名称同一种样式，一眼能看出是哪张卡、哪家发的、信用卡还是储蓄卡
            val photoFace = card.frontImage != null && showPhoto
            if (photoFace) {
                val chips = card.faceChips()
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        // 右侧留出放大镜与铅笔两个按钮的宽度，标题不会被按钮压住
                        .padding(start = 12.dp, top = 10.dp, end = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val title = card.name
                    if (title.isNotBlank()) {
                        Text(
                            text = title,
                            color = Color.Black,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.90f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (chips.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            chips.forEach { chip -> FaceChip(chip) }
                        }
                    }
                }
            }
            // 右上角两个按钮：放大镜看完整照片，铅笔进编辑。
            // 长按不再打开大图，留给拖动排序。
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasMedia) {
                    CardCornerButton(
                        icon = Icons.Rounded.ZoomIn,
                        label = "查看完整照片",
                        testTag = "card_view_image",
                        palette = palette,
                        onClick = { showFullPhoto() }
                    )
                }
                CardCornerButton(
                    icon = Icons.Rounded.Edit,
                    label = "编辑卡片",
                    testTag = "card_edit",
                    palette = palette,
                    onClick = onEdit
                )
            }
        }
    }
}

@Composable
private fun CardFront(
    card: CardRecord,
    imageFile: (String?) -> File?,
    showPhoto: Boolean
) {
    val palette = card.theme.palette()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // 照片按卡片实际宽度解码：切片只露一条，但横向仍要满宽才清晰，
        // 按 1600 超采样会让每张卡多占几 MB 内存
        val decodeEdge = with(LocalDensity.current) { maxWidth.toPx() }
            .toInt().coerceIn(480, 1600)
        CardBackground(card, imageFile, showPhoto, maxEdge = decodeEdge)
        // 选「只显示配色」时照片卡也必须走文字层，否则只剩一块没有名称和卡号的渐变
        if (card.frontImage == null || !showPhoto) {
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
                    .padding(start = 20.dp, top = 12.dp, end = 104.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = card.name,
                    color = palette.onCard,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                // 类别、借贷属性与发卡行并排成小圆标：配色模式下名称是文字，
                // 这三个标跟着名称走，和照片卡上的白底小圆标读法一致
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    card.faceChips().forEach { chip ->
                        Text(
                            text = chip,
                            color = palette.onCardSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .widthIn(max = 132.dp)
                                .background(palette.badgeFill, CircleShape)
                                .border(WalletDimens.hairline, palette.border, CircleShape)
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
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
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.linearGradient(backGradient))) {
        // 与正面一致：按卡片实际显示宽度解码，不固定 1600 超采样
        val decodeEdge = with(LocalDensity.current) { maxWidth.toPx() }
            .toInt().coerceIn(480, 1600)
        val image = rememberCardImage(imageFile(card.backImage), decodeEdge, card.backCrop)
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

/**
 * 卡面上跟名称并排的小圆标内容：先类别（支付卡显示信用卡/储蓄卡），再发卡行/发行方。
 * 两项都没有时返回空列表，卡面不会多出一排空标。
 */
private fun CardRecord.faceChips(): List<String> = buildList {
    add(category.label)
    issuer?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
}

/** 卡面上的一枚小圆标：白底、圆角，压在照片上仍然读得清。 */
@Composable
private fun FaceChip(text: String) {
    Text(
        text = text,
        color = Color.Black.copy(alpha = 0.80f),
        style = MaterialTheme.typography.labelSmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .widthIn(max = 132.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.82f))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    )
}

/** 卡面右上角的圆形小按钮：48dp 触控区套 36dp 圆底，放大镜和铅笔共用同一套视觉。 */
@Composable
private fun CardCornerButton(
    icon: ImageVector,
    label: String,
    testTag: String,
    palette: CardPalette,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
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
                imageVector = icon,
                contentDescription = null,
                tint = palette.onCard,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
