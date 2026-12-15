package com.cardsmanager.app.ui.camera

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cardsmanager.app.model.CropPoint
import com.cardsmanager.app.model.CropQuad
import com.cardsmanager.app.scan.CardQuadDetector
import com.cardsmanager.app.scan.GrayImages
import com.cardsmanager.app.ui.theme.ForceLightSystemBarIcons
import com.cardsmanager.app.ui.util.decodeCardBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val CropAccent = Color(0xFF7B6CFF)
private val CropBackground = Color(0xFF0B0B0F)
private val CropBar = Color(0xCC15151B)

// 亮度检测低于这个信心就再跑一遍色度检测（卡片与背景颜色相近时亮度图几乎没有边界）
private const val CHROMA_RETRY_CONFIDENCE = 0.74f

@Composable
fun CropReviewScreen(
    file: File,
    initialQuad: CropQuad? = null,
    onCancel: () -> Unit,
    onConfirm: (CropQuad) -> Unit,
    onRetake: (() -> Unit)? = null
) {
    var bitmap by remember(file) { mutableStateOf<Bitmap?>(null) }
    var quad by remember(file) { mutableStateOf(initialQuad) }
    var detecting by remember(file) {
        mutableStateOf(initialQuad == null || !initialQuad.isValid())
    }
    var status by remember(file) { mutableStateOf<String?>(null) }
    var detectRequest by remember(file) {
        mutableIntStateOf(if (initialQuad == null || !initialQuad.isValid()) 1 else 0)
    }
    var zoom by remember(file) { mutableFloatStateOf(1f) }
    var pan by remember(file) { mutableStateOf(Offset.Zero) }
    var activeHandle by remember(file) { mutableStateOf<Int?>(null) }
    val zoomState = rememberUpdatedState(zoom)
    val panState = rememberUpdatedState(pan)

    LaunchedEffect(file) {
        val loaded = withContext(Dispatchers.IO) {
            decodeCardBitmap(file, 2400)
        }
        if (loaded == null) {
            status = "无法读取图片"
            detecting = false
            return@LaunchedEffect
        }
        bitmap = loaded
        if (initialQuad != null && initialQuad.isValid()) {
            quad = initialQuad
            detecting = false
            status = "双指缩放 · 拖动四角微调裁切范围"
        }
    }

    LaunchedEffect(bitmap, detectRequest) {
        if (detectRequest <= 0) return@LaunchedEffect
        val source = bitmap ?: return@LaunchedEffect
        detecting = true
        status = null
        val detected = withContext(Dispatchers.Default) {
            val byLuma = CardQuadDetector.detect(GrayImages.fromBitmap(source, 640))
            // 卡片和背景亮度接近时亮度图抓不到边，再用色度图检一次，取信心高的
            if ((byLuma?.confidence ?: 0f) >= CHROMA_RETRY_CONFIDENCE) {
                byLuma
            } else {
                val byChroma = CardQuadDetector.detect(GrayImages.chromaFromBitmap(source, 640))
                if ((byChroma?.confidence ?: 0f) > (byLuma?.confidence ?: 0f)) byChroma else byLuma
            }
        }
        quad = detected?.quad ?: guideQuad()
        status = if (detected != null) {
            "已识别卡片边缘，双指缩放并拖动四角微调"
        } else {
            "未识别到卡片边缘，双指缩放后手动拖动四角"
        }
        detecting = false
        detectRequest = 0
    }

    val current = bitmap
    DisposableEffect(current) {
        onDispose {
            if (current != null && !current.isRecycled) current.recycle()
        }
    }

    // 深色全屏页：底色铺到状态栏底下，图标翻成浅色
    ForceLightSystemBarIcons()
    Box(
        Modifier
            .fillMaxSize()
            .background(CropBackground)
            .testTag("crop_review")
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 68.dp, bottom = 104.dp)
                .padding(horizontal = 12.dp)
                .clipToBounds()
        ) {
            if (current == null) {
                CircularProgressIndicator(
                    Modifier.align(Alignment.Center),
                    color = Color.White,
                    strokeWidth = 2.dp
                )
            } else {
                val containerWidth = constraints.maxWidth.toFloat()
                val containerHeight = constraints.maxHeight.toFloat()
                val scale = min(
                    containerWidth / current.width.toFloat(),
                    containerHeight / current.height.toFloat()
                )
                val displayWidth = current.width * scale
                val displayHeight = current.height * scale
                val left = (containerWidth - displayWidth) / 2f
                val top = (containerHeight - displayHeight) / 2f
                val imageQuad = quad
                val cropTransform = CropViewTransform(
                    zoom = zoom,
                    pan = pan,
                    containerWidth = containerWidth,
                    containerHeight = containerHeight
                )

                Image(
                    bitmap = current.asImageBitmap(),
                    contentDescription = "待裁切的卡片原图",
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(
                            displayWidth,
                            displayHeight,
                            containerWidth,
                            containerHeight
                        ) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val event = awaitPointerEvent()
                                    if (event.changes.count { it.pressed } >= 2) {
                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        if (zoomChange != 1f || panChange != Offset.Zero) {
                                            val currentZoom = zoomState.value
                                            val currentPan = panState.value
                                            val nextZoom = (currentZoom * zoomChange)
                                                .coerceIn(1f, 6f)
                                            val maxX = max(
                                                0f,
                                                (displayWidth * nextZoom - containerWidth) / 2f
                                            )
                                            val maxY = max(
                                                0f,
                                                (displayHeight * nextZoom - containerHeight) / 2f
                                            )
                                            val nextPan = Offset(
                                                (currentPan.x + panChange.x)
                                                    .coerceIn(-maxX, maxX),
                                                (currentPan.y + panChange.y)
                                                    .coerceIn(-maxY, maxY)
                                            )
                                            zoom = nextZoom
                                            pan = nextPan
                                            event.changes.forEach {
                                                if (it.pressed) it.consume()
                                            }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        }
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = pan.x
                            translationY = pan.y
                        },
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.High
                )

                if (imageQuad != null) {
                    CropOverlay(
                        quad = imageQuad,
                        left = left,
                        top = top,
                        displayWidth = displayWidth,
                        displayHeight = displayHeight,
                        transform = cropTransform
                    )
                    imageQuad.points.forEachIndexed { index, point ->
                        val viewPoint = cropTransform.toView(
                            left + point.x * displayWidth,
                            top + point.y * displayHeight
                        )
                        CropHandle(
                            index = index,
                            x = viewPoint.x,
                            y = viewPoint.y,
                            displayWidth = displayWidth * zoom,
                            displayHeight = displayHeight * zoom,
                            quad = imageQuad,
                            onQuadChange = { quad = it },
                            onActiveChange = { changed, active ->
                                activeHandle = if (active) changed else null
                            }
                        )
                    }

                    // 拖动角点时在右上角给出实时放大预览，手指不必挡住正在对齐的位置
                    val handleIndex = activeHandle
                    if (handleIndex != null) {
                        val point = imageQuad.points[handleIndex]
                        CropLoupe(
                            image = current.asImageBitmap(),
                            centerX = point.x * current.width,
                            centerY = point.y * current.height,
                            visibleScale = scale * zoom,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 8.dp, end = 8.dp)
                                .testTag("crop_loupe")
                        )
                    }
                } else if (detecting) {
                    CircularProgressIndicator(
                        Modifier.align(Alignment.Center),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(68.dp)
                .background(CropBar)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundIcon(
                icon = Icons.Rounded.Close,
                contentDescription = "取消裁切",
                testTag = "crop_cancel",
                onClick = onCancel
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "调整卡片边框",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.weight(1f))
            if (zoom > 1f) {
                Text(
                    "复位",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .testTag("crop_reset_zoom")
                        .clickable {
                            zoom = 1f
                            pan = Offset.Zero
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                )
            }
            Text(
                if (detecting) "识别中…" else "自动",
                color = CropAccent,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .testTag("crop_auto")
                    .clickable(enabled = current != null && !detecting) {
                        detectRequest++
                    }
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            )
        }

        if (status != null) {
            Text(
                text = status.orEmpty(),
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 76.dp, start = 24.dp, end = 24.dp)
            )
        }

        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .background(CropBar)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onRetake != null) {
                BottomAction(
                    text = "重拍",
                    testTag = "crop_retake",
                    onClick = onRetake
                )
            }
            Spacer(Modifier.weight(1f))
            BottomAction(
                text = "完成",
                testTag = "crop_confirm",
                prominent = true,
                enabled = quad != null && !detecting,
                onClick = { quad?.let(onConfirm) }
            )
        }
    }

}

private data class CropViewTransform(
    val zoom: Float,
    val pan: Offset,
    val containerWidth: Float,
    val containerHeight: Float
) {
    fun toView(x: Float, y: Float): Offset {
        val centerX = containerWidth / 2f
        val centerY = containerHeight / 2f
        return Offset(
            centerX + (x - centerX) * zoom + pan.x,
            centerY + (y - centerY) * zoom + pan.y
        )
    }
}

@Composable
private fun CropOverlay(
    quad: CropQuad,
    left: Float,
    top: Float,
    displayWidth: Float,
    displayHeight: Float,
    transform: CropViewTransform
) {
    val points = quad.points.map {
        transform.toView(
            left + it.x * displayWidth,
            top + it.y * displayHeight
        )
    }
    Canvas(Modifier.fillMaxSize()) {
        val outer = Path().apply {
            addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
        }
        val inner = Path().apply {
            moveTo(points[0].x, points[0].y)
            lineTo(points[1].x, points[1].y)
            lineTo(points[2].x, points[2].y)
            lineTo(points[3].x, points[3].y)
            close()
        }
        val outside = Path()
        outside.op(outer, inner, PathOperation.Difference)
        drawPath(outside, Color.Black.copy(alpha = 0.55f))
        drawPath(inner, CropAccent, style = Stroke(width = 2.dp.toPx()))
        drawLine(
            color = Color.White.copy(alpha = 0.18f),
            start = points[0],
            end = points[2],
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = Color.White.copy(alpha = 0.18f),
            start = points[1],
            end = points[3],
            strokeWidth = 1.dp.toPx()
        )
    }
}

@Composable
private fun CropHandle(
    index: Int,
    x: Float,
    y: Float,
    displayWidth: Float,
    displayHeight: Float,
    quad: CropQuad?,
    onQuadChange: (CropQuad) -> Unit,
    onActiveChange: (Int, Boolean) -> Unit = { _, _ -> }
) {
    val density = LocalDensity.current
    val touchSize = 48.dp
    val touchPx = with(density) { touchSize.toPx() }
    val currentQuad = rememberUpdatedState(quad)
    val activeCallback = rememberUpdatedState(onActiveChange)
    val currentIndex = rememberUpdatedState(index)
    Box(
        modifier = Modifier
            .size(touchSize)
            .offset {
                IntOffset(
                    (x - touchPx / 2f).roundToInt(),
                    (y - touchPx / 2f).roundToInt()
                )
            }
            .testTag("crop_handle_$index")
            .semantics {
                contentDescription = when (index) {
                    0 -> "左上角"
                    1 -> "右上角"
                    2 -> "右下角"
                    else -> "左下角"
                }
                role = Role.Button
            }
            .pointerInput(index, displayWidth, displayHeight) {
                detectDragGestures(
                    onDragStart = { activeCallback.value(currentIndex.value, true) },
                    onDragEnd = { activeCallback.value(currentIndex.value, false) },
                    onDragCancel = { activeCallback.value(currentIndex.value, false) }
                ) { change, dragAmount ->
                    change.consume()
                    val source = currentQuad.value ?: return@detectDragGestures
                    val points = source.points
                    val point = points[index]
                    val moved = source.withPoint(
                        index,
                        CropPoint(
                            (point.x + dragAmount.x / displayWidth).coerceIn(0f, 1f),
                            (point.y + dragAmount.y / displayHeight).coerceIn(0f, 1f)
                        )
                    )
                    if (moved != null) onQuadChange(moved)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(22.dp)
                .background(Color.White, CircleShape)
                .border(3.dp, CropAccent, CircleShape)
        )
    }
}

/**
 * 拖动四角时右上角显示的放大镜：以当前角点为中心放大显示原图，
 * 叠十字准星，方便对准卡片真正的边角。
 */
@Composable
private fun CropLoupe(
    image: androidx.compose.ui.graphics.ImageBitmap,
    centerX: Float,
    centerY: Float,
    visibleScale: Float,
    modifier: Modifier = Modifier
) {
    val diameter = 104.dp
    Canvas(
        modifier
            .size(diameter)
            .clip(CircleShape)
            .background(Color.Black)
            .border(2.dp, CropAccent, CircleShape)
    ) {
        val sourceSpan = (size.width / (visibleScale * LOUPE_MAGNIFICATION))
            .coerceIn(20f, 420f)
        val sourceSize = sourceSpan.roundToInt().coerceAtLeast(4)
        val sourceX = (centerX - sourceSpan / 2f).roundToInt()
            .coerceIn(0, (image.width - sourceSize).coerceAtLeast(0))
        val sourceY = (centerY - sourceSpan / 2f).roundToInt()
            .coerceIn(0, (image.height - sourceSize).coerceAtLeast(0))
        val safeSize = sourceSize.coerceAtMost(image.width).coerceAtMost(image.height)
        if (safeSize > 0) {
            drawImage(
                image = image,
                srcOffset = IntOffset(sourceX, sourceY),
                srcSize = IntSize(
                    safeSize.coerceAtMost(image.width - sourceX),
                    safeSize.coerceAtMost(image.height - sourceY)
                ),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                filterQuality = FilterQuality.High
            )
        }
        val center = Offset(size.width / 2f, size.height / 2f)
        // 十字线贯穿整块放大镜：对齐卡片边角时能顺着线看出两侧是否压线，
        // 只有中心一小段准星时看不出角点到底落在哪条边上
        drawLine(
            color = Color.Black.copy(alpha = 0.42f),
            start = Offset(0f, center.y),
            end = Offset(size.width, center.y),
            strokeWidth = 3.dp.toPx()
        )
        drawLine(
            color = Color.Black.copy(alpha = 0.42f),
            start = Offset(center.x, 0f),
            end = Offset(center.x, size.height),
            strokeWidth = 3.dp.toPx()
        )
        drawLine(
            color = Color.White.copy(alpha = 0.92f),
            start = Offset(0f, center.y),
            end = Offset(size.width, center.y),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = Color.White.copy(alpha = 0.92f),
            start = Offset(center.x, 0f),
            end = Offset(center.x, size.height),
            strokeWidth = 1.dp.toPx()
        )
        drawCircle(CropAccent, radius = 2.5.dp.toPx(), center = center)
    }
}

private const val LOUPE_MAGNIFICATION = 3f

@Composable
private fun RoundIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(48.dp)
            .testTag(testTag)
            .clickable(
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun BottomAction(
    text: String,
    testTag: String,
    onClick: () -> Unit,
    prominent: Boolean = false,
    enabled: Boolean = true
) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
            .background(
                if (prominent) {
                    if (enabled) CropAccent else Color.White.copy(alpha = 0.16f)
                } else {
                    Color.White.copy(alpha = 0.12f)
                },
                RoundedCornerShape(14.dp)
            )
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = text, onClick = onClick)
            .padding(horizontal = 20.dp)
            .semantics { contentDescription = text },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) Color.White else Color.White.copy(alpha = 0.45f),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun guideQuad(): CropQuad = CropQuad(
    topLeft = CropPoint(0.08f, 0.10f),
    topRight = CropPoint(0.92f, 0.10f),
    bottomRight = CropPoint(0.92f, 0.90f),
    bottomLeft = CropPoint(0.08f, 0.90f)
)
