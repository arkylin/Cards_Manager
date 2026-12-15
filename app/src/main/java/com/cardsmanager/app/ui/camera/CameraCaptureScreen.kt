package com.cardsmanager.app.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cardsmanager.app.model.CropPoint
import com.cardsmanager.app.model.CropQuad
import com.cardsmanager.app.scan.CardQuadDetector
import com.cardsmanager.app.scan.GrayImages
import com.cardsmanager.app.scan.QuadGeometry
import com.cardsmanager.app.ui.theme.ForceLightSystemBarIcons
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.min

private val CameraBackground = Color(0xFF0B0B0F)
private val CameraAccent = Color(0xFF7B6CFF)
private val CameraScrim = Color(0xB8000000)

private const val ANALYSIS_INTERVAL_MS = 160L
private const val ANALYSIS_MAX_EDGE = 360

// 框线：亮度过关的门槛、触发色度图补检的信心阈值、连续失配多少次才清除
private const val LIVE_QUAD_MIN_CONFIDENCE = 0.50f
private const val CHROMA_RETRY_CONFIDENCE = 0.74f
private const val QUAD_MISS_LIMIT = 3

// 平滑系数与抖动阈值：位移小于阈值就不更新，省掉亚像素级别的来回抖
private const val QUAD_SMOOTH_ALPHA = 0.45f
private const val QUAD_JITTER = 0.002f

/** 把新四角往旧四角方向插值，整体位移小于抖动阈值时保持旧框不动。 */
private fun smoothQuad(previous: CropQuad?, next: CropQuad): CropQuad {
    if (previous == null) return next
    val pairs = listOf(
        previous.topLeft to next.topLeft,
        previous.topRight to next.topRight,
        previous.bottomRight to next.bottomRight,
        previous.bottomLeft to next.bottomLeft
    )
    var moved = 0f
    val blended = pairs.map { (old, target) ->
        val x = old.x + (target.x - old.x) * QUAD_SMOOTH_ALPHA
        val y = old.y + (target.y - old.y) * QUAD_SMOOTH_ALPHA
        moved = maxOf(moved, abs(x - old.x), abs(y - old.y))
        CropPoint(x, y)
    }
    if (moved < QUAD_JITTER) return previous
    return CropQuad(blended[0], blended[1], blended[2], blended[3])
}

private data class CameraError(
    val title: String,
    val message: String,
    val report: String
) {
    companion object {
        val Permission = CameraError(
            title = "无法访问相机",
            message = "未授予相机权限，请在系统设置中开启后重试",
            report = "未获得相机权限，请重试"
        )

        val Startup = CameraError(
            title = "相机启动失败",
            message = "无法访问相机，请稍后重试",
            report = "相机启动失败，请重试"
        )

        val Capture = CameraError(
            title = "无法访问相机",
            message = "未完成拍摄，请重试",
            report = "拍摄失败，请重试"
        )
    }
}

private class CameraSession {
    val alive = AtomicBoolean(true)
    var imageCapture: ImageCapture? = null
}

@Composable
fun CameraCaptureScreen(
    onCaptured: (File, CropQuad?) -> Unit,
    onCancel: () -> Unit,
    onError: (String) -> Unit
) {
    var reviewFile by remember { mutableStateOf<File?>(null) }
    val pending = reviewFile
    if (pending != null) {
        CropReviewScreen(
            file = pending,
            initialQuad = null,
            onCancel = {
                pending.delete()
                reviewFile = null
                onCancel()
            },
            onRetake = {
                pending.delete()
                reviewFile = null
            },
            onConfirm = { quad -> onCaptured(pending, quad) }
        )
        return
    }
    CameraContent(
        onCapturedFile = { file -> reviewFile = file },
        onCancel = onCancel,
        onError = onError
    )
}

@Composable
private fun CameraContent(
    onCapturedFile: (File) -> Unit,
    onCancel: () -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val session = remember { CameraSession() }

    var attempt by remember { mutableIntStateOf(0) }
    var flashOn by remember { mutableStateOf(false) }
    var capturing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<CameraError?>(null) }
    var liveQuad by remember { mutableStateOf<CropQuad?>(null) }
    var frameWidth by remember { mutableIntStateOf(0) }
    var frameHeight by remember { mutableIntStateOf(0) }

    LaunchedEffect(error) {
        error?.let { onError(it.report) }
    }

    DisposableEffect(Unit) {
        onDispose {
            session.alive.set(false)
            analysisExecutor.shutdown()
        }
    }

    DisposableEffect(lifecycleOwner, attempt) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            error = CameraError.Permission
            onDispose { }
        } else {
            var disposed = false
            var provider: ProcessCameraProvider? = null
            var analysis: ImageAnalysis? = null
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                if (disposed) return@addListener
                val cameraProvider = try {
                    future.get()
                } catch (_: Exception) {
                    error = CameraError.Startup
                    return@addListener
                }

                val preview = Preview.Builder().build()
                preview.setSurfaceProvider(previewView.surfaceProvider)
                val imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setFlashMode(
                        if (flashOn) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                    )
                    .build()
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                previewView.display?.let { display ->
                    preview.targetRotation = display.rotation
                    imageCapture.targetRotation = display.rotation
                    imageAnalysis.targetRotation = display.rotation
                }

                var lastAnalysisAt = 0L
                // 检测结果逐帧会抖，框线跟着一起抖；做一次低通：命中就往新位置靠，
                // 失配要攒够几次才清除，避免边缘一角短暂丢失时框线闪没
                var smoothedQuad: CropQuad? = null
                var quadMisses = 0
                imageAnalysis.setAnalyzer(analysisExecutor) { proxy ->
                    try {
                        if (session.alive.get()) {
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastAnalysisAt >= ANALYSIS_INTERVAL_MS) {
                                lastAnalysisAt = now
                                val gray = GrayImages.fromYPlane(proxy, ANALYSIS_MAX_EDGE)
                                var detected = CardQuadDetector.detect(gray)
                                // 亮度图分不出边界时（白卡放浅色台面、深卡放深色桌面）
                                // 再用色度图检一遍，取信心更高的那个
                                if ((detected?.confidence ?: 0f) < CHROMA_RETRY_CONFIDENCE) {
                                    val chroma = GrayImages.chromaPlane(proxy, ANALYSIS_MAX_EDGE)
                                    if (chroma != null) {
                                        val alt = CardQuadDetector.detect(chroma)
                                        if ((alt?.confidence ?: 0f) > (detected?.confidence ?: 0f)) {
                                            detected = alt
                                        }
                                    }
                                }
                                val found = detected
                                    ?.takeIf { it.confidence >= LIVE_QUAD_MIN_CONFIDENCE }
                                    ?.quad
                                    ?.takeIf { abs(it.signedArea()) in 0.06f..0.80f }
                                if (found == null) {
                                    quadMisses++
                                    if (quadMisses >= QUAD_MISS_LIMIT) smoothedQuad = null
                                } else {
                                    quadMisses = 0
                                    smoothedQuad = smoothQuad(smoothedQuad, found)
                                }
                                val nextQuad = smoothedQuad
                                mainExecutor.execute {
                                    if (session.alive.get()) {
                                        liveQuad = nextQuad
                                        frameWidth = gray.width
                                        frameHeight = gray.height
                                    }
                                }
                            }
                        }
                    } catch (_: Throwable) {
                        // A dropped frame is retried by the next one.
                    } finally {
                        proxy.close()
                    }
                }

                try {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageCapture,
                        imageAnalysis
                    )
                    provider = cameraProvider
                    analysis = imageAnalysis
                    session.imageCapture = imageCapture
                    error = null
                } catch (_: Exception) {
                    session.imageCapture = null
                    error = CameraError.Startup
                }
            }, mainExecutor)

            onDispose {
                disposed = true
                session.imageCapture = null
                analysis?.clearAnalyzer()
                provider?.unbindAll()
            }
        }
    }

    fun takePhoto() {
        if (capturing) return
        val imageCapture = session.imageCapture ?: return
        capturing = true
        val file = File(context.cacheDir, "capture-${System.currentTimeMillis()}.jpg")
        val options = ImageCapture.OutputFileOptions.Builder(file).build()
        try {
            imageCapture.takePicture(
                options,
                mainExecutor,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(
                        outputFileResults: ImageCapture.OutputFileResults
                    ) {
                        if (session.alive.get()) {
                            onCapturedFile(file)
                        } else {
                            file.delete()
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        file.delete()
                        if (!session.alive.get()) return
                        capturing = false
                        error = CameraError.Capture
                    }
                }
            )
        } catch (_: Exception) {
            file.delete()
            capturing = false
            error = CameraError.Capture
        }
    }

    // 深色全屏页：预览铺到状态栏底下，系统栏图标切成浅色，状态栏才算真正沉浸
    ForceLightSystemBarIcons()
    BoxWithConstraints(Modifier.fillMaxSize().background(CameraBackground)) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

        val currentError = error
        if (currentError == null) {
            val widthPx = constraints.maxWidth.toFloat()
            val heightPx = constraints.maxHeight.toFloat()
            ScanOverlay(
                quad = liveQuad,
                frameWidth = frameWidth,
                frameHeight = frameHeight,
                viewWidth = widthPx,
                viewHeight = heightPx
            )
            CameraTopBar(
                flashOn = flashOn,
                onClose = onCancel,
                onToggleFlash = {
                    val next = !flashOn
                    flashOn = next
                    session.imageCapture?.flashMode =
                        if (next) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                },
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding()
            )
            CameraShutterBar(
                capturing = capturing,
                onCapture = ::takePhoto,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
            )
        } else {
            CameraErrorState(
                error = currentError,
                onRetry = {
                    capturing = false
                    liveQuad = null
                    attempt += 1
                },
                onClose = onCancel
            )
        }
    }
}

@Composable
private fun ScanOverlay(
    quad: CropQuad?,
    frameWidth: Int,
    frameHeight: Int,
    viewWidth: Float,
    viewHeight: Float
) {
    Canvas(Modifier.fillMaxSize()) {
        if (quad != null && frameWidth > 0 && frameHeight > 0) {
            val mapping = QuadGeometry.fillCenter(frameWidth, frameHeight, viewWidth, viewHeight)
            val mapped = QuadGeometry.mapToView(quad, mapping)
            val points = mapped.points
            val fullyVisible = points.all {
                it.x in 2f..(viewWidth - 2f) && it.y in 2f..(viewHeight - 2f)
            }
            if (!fullyVisible) {
                drawGuide(viewWidth, viewHeight)
                return@Canvas
            }
            val outer = Path().apply {
                addRect(Rect(0f, 0f, viewWidth, viewHeight))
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
            drawPath(outside, Color.Black.copy(alpha = 0.34f))
            drawPath(inner, CameraAccent, style = Stroke(width = 2.5.dp.toPx()))
            points.forEach { point ->
                drawCircle(Color.White, radius = 4.dp.toPx(), center = Offset(point.x, point.y))
                drawCircle(
                    CameraAccent,
                    radius = 4.dp.toPx(),
                    center = Offset(point.x, point.y),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        } else {
            drawGuide(viewWidth, viewHeight)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGuide(
    viewWidth: Float,
    viewHeight: Float
) {
    val guideWidth = min(viewWidth * 0.86f, viewHeight * 0.60f)
    val guideHeight = guideWidth / 1.586f
    val left = (viewWidth - guideWidth) / 2f
    val top = (viewHeight - guideHeight) / 2f
    val corner = 22.dp.toPx()
    val stroke = 2.5.dp.toPx()
    val color = Color.White.copy(alpha = 0.85f)
    val path = Path().apply {
        moveTo(left, top + corner)
        lineTo(left, top)
        lineTo(left + corner, top)
        moveTo(left + guideWidth - corner, top)
        lineTo(left + guideWidth, top)
        lineTo(left + guideWidth, top + corner)
        moveTo(left + guideWidth, top + guideHeight - corner)
        lineTo(left + guideWidth, top + guideHeight)
        lineTo(left + guideWidth - corner, top + guideHeight)
        moveTo(left + corner, top + guideHeight)
        lineTo(left, top + guideHeight)
        lineTo(left, top + guideHeight - corner)
    }
    drawPath(path, color, style = Stroke(width = stroke))
}

@Composable
private fun CameraTopBar(
    flashOn: Boolean,
    onClose: () -> Unit,
    onToggleFlash: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(CameraScrim, Color.Transparent)))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CameraIconButton(
            icon = Icons.Rounded.Close,
            contentDescription = "关闭相机",
            onClick = onClose,
            testTag = "camera_close"
        )
        CameraIconButton(
            icon = if (flashOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
            contentDescription = "闪光灯",
            onClick = onToggleFlash,
            testTag = "camera_flash"
        )
    }
}

@Composable
private fun CameraIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        Modifier
            .size(48.dp)
            .testTag(testTag)
            .clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick)
            .semantics {
                this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(Color.Black.copy(alpha = 0.38f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
        }
    }
}

@Composable
private fun CameraShutterBar(
    capturing: Boolean,
    onCapture: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(CameraScrim.copy(alpha = 0.35f), CameraScrim)
                )
            )
            .padding(top = 26.dp, bottom = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "将卡片放入取景框，轻点快门",
            color = Color.White.copy(alpha = 0.86f),
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .size(78.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.20f))
                .clickable(
                    enabled = !capturing,
                    role = Role.Button,
                    onClickLabel = "拍照",
                    onClick = onCapture
                )
                .semantics { contentDescription = "拍照" }
                .testTag("camera_shutter"),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(64.dp).background(Color.White, CircleShape))
            if (capturing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(56.dp),
                    color = CameraBackground,
                    strokeWidth = 3.dp
                )
            }
        }
    }
}

@Composable
private fun CameraErrorState(
    error: CameraError,
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CameraBackground)
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(64.dp).background(Color.White.copy(alpha = 0.10f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideocamOff,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = error.title,
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = error.message,
                color = Color.White.copy(alpha = 0.66f),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            Box(
                Modifier
                    .height(50.dp)
                    .testTag("camera_retry")
                    .background(CameraAccent, RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button, onClickLabel = "重试", onClick = onRetry)
                    .padding(horizontal = 28.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("重试", color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .height(48.dp)
                    .clickable(role = Role.Button, onClickLabel = "关闭相机", onClick = onClose)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "关闭",
                    color = Color.White.copy(alpha = 0.76f),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
