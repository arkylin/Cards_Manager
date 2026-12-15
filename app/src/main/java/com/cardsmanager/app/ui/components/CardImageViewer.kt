package com.cardsmanager.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.cardsmanager.app.model.CropQuad
import com.cardsmanager.app.model.ImageSlot
import com.cardsmanager.app.ui.theme.ForceLightSystemBarIcons
import com.cardsmanager.app.ui.util.rememberCardImage
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.launch

@Composable
fun CardImageViewer(
    title: String,
    frontFile: File?,
    frontCrop: CropQuad?,
    backFile: File?,
    backCrop: CropQuad?,
    initialSide: ImageSlot = ImageSlot.FRONT,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val startSide = when {
        initialSide == ImageSlot.BACK && backFile != null -> ImageSlot.BACK
        frontFile != null -> ImageSlot.FRONT
        backFile != null -> ImageSlot.BACK
        else -> ImageSlot.FRONT
    }
    var showOriginal by remember(startSide) { mutableStateOf(false) }
    // 两面都提前解码（参数固定，翻面时不会重新解码）：转起来那一刻新图已经就位，
    // 不会在侧立位置停下来等。两张 2048 的图常驻约 20-30MB，换一次连贯的翻转。
    val frontSideImage = rememberCardImage(
        frontFile,
        maxEdge = 2048,
        crop = if (showOriginal) null else frontCrop
    )
    val backSideImage = rememberCardImage(
        backFile,
        maxEdge = 2048,
        crop = if (showOriginal) null else backCrop
    )
    val gestureScope = rememberCoroutineScope()
    // 0 正对正面、180 正对背面：翻面就是一次连续的 0↔180 旋转，越过 90°（侧立看不见）
    // 的瞬间换图，背面自身再转 180° 抵消镜像，所以中途不停顿也不会看到反着的图
    val flipAngle = remember { Animatable(if (startSide == ImageSlot.BACK) 180f else 0f) }
    // 只在越过侧立时重组一次：角度本身在 graphicsLayer 里读，逐帧重组整个预览太浪费
    val backVisible by remember { derivedStateOf { flipAngle.value > 90f } }
    val image = if (backVisible) backSideImage else frontSideImage
    val crop = if (backVisible) backCrop else frontCrop
    val hasCrop = crop != null
    val canSwitchSide = frontFile != null && backFile != null
    val sideLabel = if (backVisible) "背面" else "正面"
    val versionLabel = when {
        showOriginal -> "原图"
        hasCrop -> "裁切后"
        else -> "照片"
    }
    var scale by remember(backVisible, showOriginal) { mutableFloatStateOf(1f) }
    var offset by remember(backVisible, showOriginal) { mutableStateOf(Offset.Zero) }
    // 翻面分两段：先加速转到侧立、在侧立停一瞬（像被手指捏住），再翻过去。
    // 时间轴写成纯函数放在 CardFlipTimeline.kt，单测直接验「侧立处确实有停顿」。
    fun flipTo(target: Float) {
        val clamped = target.coerceIn(0f, 180f)
        val keys = flipTimeline(flipAngle.value, clamped)
        gestureScope.launch {
            flipAngle.animateTo(
                targetValue = clamped,
                animationSpec = keyframes {
                    durationMillis = keys.last().timeMs
                    keys.forEach { key -> key.angle at key.timeMs }
                }
            )
        }
    }

    // 不用 Dialog：它的窗口会被系统栏内缩，状态栏那一条只会露出被压暗的下层页面。
    // 直接叠在根布局最上层，和 Activity 共用同一份 edge-to-edge。
    ForceLightSystemBarIcons()
    BackHandler(onBack = onDismiss)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            // 盖住下层页面的触摸：子节点（关闭按钮、翻面手势）先处理，剩下的这里吞掉，
            // 否则点空白会穿到底部 tab 栏
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { if (!it.isConsumed) it.consume() }
                    }
                }
            }
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .testTag("card_viewer")
        ) {
            val viewWidth = constraints.maxWidth.toFloat()
            val viewHeight = constraints.maxHeight.toFloat()
            // 手势层不参与 3D 旋转：翻到侧立时命中区会被压成一条线，手势挂在旋转层里会丢事件
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(showOriginal, canSwitchSide) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            val slop = viewConfiguration.touchSlop
                            val dragWidth = size.width.toFloat().coerceAtLeast(1f)
                            val baseAngle = flipAngle.value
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
                                        gestureScope.launch { flipAngle.snapTo(baseAngle) }
                                    }
                                    if (flipDrag) {
                                        event.changes.forEach { if (!it.isConsumed) it.consume() }
                                        // 手指往左滑，背面转过来：滑过 0.6 个屏宽走完 180°，
                                        // 卡片真的跟着手指转，转到一半就能看到背图
                                        val next = (baseAngle - totalX / dragWidth * 300f)
                                            .coerceIn(0f, 180f)
                                        gestureScope.launch { flipAngle.snapTo(next) }
                                    }
                                }
                            } while (event.changes.any { it.pressed })

                            // 松手时：转过侧立、或者干脆划出一段距离（随手快划），都翻过去；
                            // 只轻轻蹭一下才退回原面。拖到一半松手也符合直觉，不会"甩一下原地不动"
                            if (flipDrag) {
                                val committed = flipAngle.value >= 90f ||
                                    abs(totalX) >= dragWidth * 0.14f
                                flipTo(
                                    if (committed) {
                                        if (baseAngle < 90f) 180f else 0f
                                    } else {
                                        baseAngle
                                    }
                                )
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
                            // 视距拉远（默认 8dp）：透视更平，翻面时边缘不再被明显拉伸
                            cameraDistance = 40f * density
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
                                    // 越过侧立后是背面反着朝外，自身再转 180° 才不是镜像
                                    rotationY = if (backVisible) 180f else 0f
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
                        // 翻面的手势提示放在副标题里：底部会被系统导航栏/手势条压住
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
                        selected = !backVisible,
                        testTag = "card_viewer_front",
                        onClick = { flipTo(0f) }
                    )
                    Spacer(Modifier.width(4.dp))
                    ViewerToggle(
                        text = "背面",
                        selected = backVisible,
                        testTag = "card_viewer_back",
                        onClick = { flipTo(180f) }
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
