package com.cardsmanager.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cardsmanager.app.model.CropQuad
import com.cardsmanager.app.model.ImageSlot
import com.cardsmanager.app.ui.util.rememberCardImage
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun CardImageViewer(
    title: String,
    frontFile: File?,
    frontCrop: CropQuad?,
    backFile: File?,
    backCrop: CropQuad?,
    initialSide: ImageSlot = ImageSlot.FRONT,
    onDismiss: () -> Unit
) {
    val startSide = when {
        initialSide == ImageSlot.BACK && backFile != null -> ImageSlot.BACK
        frontFile != null -> ImageSlot.FRONT
        backFile != null -> ImageSlot.BACK
        else -> ImageSlot.FRONT
    }
    var side by remember(startSide) { mutableStateOf(startSide) }
    var showOriginal by remember(startSide) { mutableStateOf(false) }
    val file = if (side == ImageSlot.FRONT) frontFile else backFile
    val crop = if (side == ImageSlot.FRONT) frontCrop else backCrop
    val hasCrop = crop != null
    val canSwitchSide = frontFile != null && backFile != null
    val sideLabel = if (side == ImageSlot.FRONT) "正面" else "背面"
    val versionLabel = when {
        showOriginal -> "原图"
        hasCrop -> "裁切后"
        else -> "照片"
    }
    val image = rememberCardImage(
        file,
        maxEdge = 2048,
        crop = if (showOriginal) null else crop
    )
    var scale by remember(side, showOriginal) { mutableFloatStateOf(1f) }
    var offset by remember(side, showOriginal) { mutableStateOf(Offset.Zero) }
    val gestureScope = rememberCoroutineScope()
    // 左右滑动翻面用的旋转角：0 正对镜头，±90 侧立（看不见）
    val flipAngle = remember { Animatable(0f) }
    // 换面的瞬间新一面还在解码，翻到一半会闪进度圈，等它就位再转回正面
    var imageReady by remember { mutableStateOf(false) }
    LaunchedEffect(image) { imageReady = image != null }
    // 翻面动画放在组合作用域里跑：手势所在的 awaitEachGesture 是受限挂起作用域，
    // 里面不能直接调 withTimeoutOrNull / snapshotFlow
    var flipRequest by remember { mutableStateOf(0) }
    var flipSign by remember { mutableStateOf(1f) }
    var flipping by remember { mutableStateOf(false) }
    LaunchedEffect(flipRequest) {
        if (flipRequest == 0) return@LaunchedEffect
        flipping = true
        flipAngle.animateTo(flipSign * 90f, tween(140))
        imageReady = false
        side = if (side == ImageSlot.FRONT) ImageSlot.BACK else ImageSlot.FRONT
        flipAngle.snapTo(-flipSign * 90f)
        // 新一面还在解码时先停在侧立，免得转到一半闪进度圈，最多等 500ms
        withTimeoutOrNull(500) { snapshotFlow { imageReady }.first { it } }
        flipAngle.animateTo(0f, tween(170))
        flipping = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("card_viewer")
        ) {
            val viewWidth = constraints.maxWidth.toFloat()
            val viewHeight = constraints.maxHeight.toFloat()
            // 手势层不参与 3D 旋转：翻到侧立时命中区会被压成一条线，手势挂在旋转层里会丢事件
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(side, showOriginal) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            val slop = viewConfiguration.touchSlop
                            var pinch = false
                            var flipDrag = false
                            var totalX = 0f
                            do {
                                val event = awaitPointerEvent()
                                if (event.changes.count { it.pressed } >= 2) pinch = true
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (pinch) {
                                    // 双指优先：缩放加平移，此时不参与翻面
                                    event.changes.forEach { if (!it.isConsumed) it.consume() }
                                    val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
                                    scale = nextScale
                                    if (nextScale <= 1.001f) {
                                        offset = Offset.Zero
                                    } else {
                                        val maxX = (nextScale - 1f) * viewWidth / 2f
                                        val maxY = (nextScale - 1f) * viewHeight / 2f
                                        offset = Offset(
                                            (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                            (offset.y + panChange.y).coerceIn(-maxY, maxY)
                                        )
                                    }
                                } else if (scale > 1.001f) {
                                    // 放大后单指是拖动图片，不翻面
                                    event.changes.forEach { if (!it.isConsumed) it.consume() }
                                    val maxX = (scale - 1f) * viewWidth / 2f
                                    val maxY = (scale - 1f) * viewHeight / 2f
                                    offset = Offset(
                                        (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                        (offset.y + panChange.y).coerceIn(-maxY, maxY)
                                    )
                                } else {
                                    totalX += panChange.x
                                    if (!flipDrag && canSwitchSide && abs(totalX) > slop) {
                                        flipDrag = true
                                    }
                                    if (flipDrag && !flipping) {
                                        event.changes.forEach { if (!it.isConsumed) it.consume() }
                                        val width = size.width.toFloat().coerceAtLeast(1f)
                                        // 滑过约 0.4 个屏宽就转满 90°，再多也停在侧立位置
                                        val target = (totalX / width * 220f).coerceIn(-90f, 90f)
                                        gestureScope.launch { flipAngle.snapTo(target) }
                                    }
                                }
                            } while (event.changes.any { it.pressed })

                            if (flipDrag && !flipping) {
                                val width = size.width.toFloat().coerceAtLeast(1f)
                                if (abs(totalX) >= width * 0.16f) {
                                    // 0 → ±90 把当前这面转没，换面后从另半边 90 转回正对，
                                    // 全程只露正面，镜像背图不会出现
                                    flipSign = if (totalX < 0f) -1f else 1f
                                    flipRequest += 1
                                } else {
                                    gestureScope.launch { flipAngle.animateTo(0f, tween(150)) }
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationY = flipAngle.value
                            // 比默认 8dp 稍远一点，翻面时边缘的透视变形不会太夸张
                            cameraDistance = 16f * density
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (image != null) {
                        Image(
                            bitmap = image,
                            contentDescription = "$sideLabel$versionLabel",
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offset.x
                                    translationY = offset.y
                                }
                                .testTag("card_viewer_image"),
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.High
                        )
                    } else {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.58f))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "关闭大图",
                            onClick = onDismiss
                        )
                        .testTag("card_viewer_close")
                        .semantics { contentDescription = "关闭大图" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        // 翻面的手势提示放这里：这个 Dialog 不跟系统栏内缩，
                        // 贴底的一行会被窗口多出来的底部区域挤到屏幕外
                        text = if (canSwitchSide) {
                            "$sideLabel · $versionLabel · 左右滑动翻面"
                        } else {
                            "$sideLabel · $versionLabel"
                        },
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (canSwitchSide) {
                    ViewerToggle(
                        text = "正面",
                        selected = side == ImageSlot.FRONT,
                        testTag = "card_viewer_front",
                        onClick = { side = ImageSlot.FRONT }
                    )
                    Spacer(Modifier.width(4.dp))
                    ViewerToggle(
                        text = "背面",
                        selected = side == ImageSlot.BACK,
                        testTag = "card_viewer_back",
                        onClick = { side = ImageSlot.BACK }
                    )
                    Spacer(Modifier.width(4.dp))
                }
                if (hasCrop) {
                    ViewerToggle(
                        text = "裁切后",
                        selected = !showOriginal,
                        testTag = "card_viewer_cropped",
                        onClick = { showOriginal = false }
                    )
                    Spacer(Modifier.width(4.dp))
                    ViewerToggle(
                        text = "原图",
                        selected = showOriginal,
                        testTag = "card_viewer_original",
                        onClick = { showOriginal = true }
                    )
                }
            }

        }
    }
}

@Composable
private fun ViewerToggle(
    text: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(36.dp)
            .testTag(testTag)
            .background(
                if (selected) Color.White.copy(alpha = 0.18f) else Color.Transparent,
                RoundedCornerShape(10.dp)
            )
            .border(
                width = 1.dp,
                color = if (selected) Color.White.copy(alpha = 0.24f) else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(role = Role.Button, onClickLabel = text, onClick = onClick)
            .padding(horizontal = 10.dp)
            .semantics { contentDescription = text },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.55f),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
