package com.cardsmanager.app.ui.otp

import android.Manifest
import android.content.pm.PackageManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cardsmanager.app.scan.GrayImages
import com.cardsmanager.app.scan.QrTextDecoder
import com.cardsmanager.app.ui.theme.ForceLightSystemBarIcons
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private val ScanBackground = Color(0xFF0B0B0F)
private val ScanAccent = Color(0xFF7B6CFF)

private const val ANALYSIS_MAX_EDGE = 720

/**
 * 扫描 2FA 二维码。识别成功后立即停止分析并回传原始文本，
 * 由调用方决定是单条 otpauth 链接还是 Google 身份验证器的迁移包。
 */
@Composable
fun OtpScanScreen(
    onScanned: (String) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val handled = remember { AtomicBoolean(false) }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    var attempt by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { analysisExecutor.shutdown() }
    }

    DisposableEffect(lifecycleOwner, attempt) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            error = "未授予相机权限，请在系统设置中开启后重试"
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
                    error = "相机启动失败，请稍后重试"
                    return@addListener
                }
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                previewView.display?.let { display ->
                    preview.targetRotation = display.rotation
                    imageAnalysis.targetRotation = display.rotation
                }
                imageAnalysis.setAnalyzer(analysisExecutor) { proxy ->
                    try {
                        if (!handled.get()) {
                            val text = QrTextDecoder.decode(
                                GrayImages.fromYPlane(proxy, ANALYSIS_MAX_EDGE)
                            )
                            if (text != null && handled.compareAndSet(false, true)) {
                                mainExecutor.execute { onScanned(text) }
                            }
                        }
                    } catch (_: Throwable) {
                        // 丢一帧没关系，下一帧继续尝试。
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
                        imageAnalysis
                    )
                    provider = cameraProvider
                    analysis = imageAnalysis
                    error = null
                } catch (_: Exception) {
                    error = "相机启动失败，请稍后重试"
                }
            }, mainExecutor)

            onDispose {
                disposed = true
                analysis?.clearAnalyzer()
                provider?.unbindAll()
            }
        }
    }

    ForceLightSystemBarIcons()
    BoxWithConstraints(Modifier.fillMaxSize().background(ScanBackground)) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

        if (error == null) {
            val frameSize = minOf(maxWidth * 0.72f, maxHeight * 0.42f)
            Canvas(Modifier.fillMaxSize()) {
                val side = frameSize.toPx()
                val left = (size.width - side) / 2f
                val top = (size.height - side) / 2f
                val outer = Path().apply { addRect(Rect(0f, 0f, size.width, size.height)) }
                val inner = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = left,
                            top = top,
                            right = left + side,
                            bottom = top + side,
                            cornerRadius = CornerRadius(20.dp.toPx())
                        )
                    )
                }
                val outside = Path().apply { op(outer, inner, PathOperation.Difference) }
                drawPath(outside, Color.Black.copy(alpha = 0.45f))
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.9f),
                    topLeft = Offset(left, top),
                    size = Size(side, side),
                    cornerRadius = CornerRadius(20.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        Box(
            Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 12.dp, end = 12.dp)
                .size(48.dp)
                .background(Color.Black.copy(alpha = 0.4f), CircleShape)
                .clickable(
                    role = Role.Button,
                    onClickLabel = "关闭扫描",
                    onClick = onCancel
                )
                .semantics { contentDescription = "关闭扫描" }
                .testTag("otp_scan_close"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 48.dp, start = 32.dp, end = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (error == null) {
                Icon(
                    imageVector = Icons.Rounded.QrCodeScanner,
                    contentDescription = null,
                    tint = ScanAccent,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = "将 2FA 二维码放入框内",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "支持 otpauth 链接与 Google 身份验证器迁移包",
                    color = Color.White.copy(alpha = 0.65f),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            } else {
                Text(
                    text = error.orEmpty(),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "重试",
                    color = ScanAccent,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "重试",
                            onClick = {
                                error = null
                                attempt += 1
                            }
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}
