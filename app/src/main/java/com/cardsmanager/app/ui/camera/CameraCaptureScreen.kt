package com.cardsmanager.app.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cardsmanager.app.ui.components.GlassSurface
import com.cardsmanager.app.ui.theme.WalletBackground
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.WalletGlassFillStrong
import com.cardsmanager.app.ui.theme.WalletScrim
import com.cardsmanager.app.ui.theme.WalletTextPrimary
import com.cardsmanager.app.ui.theme.WalletTextSecondary
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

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

/** Holds the live camera handles so callbacks can tell whether the screen is still alive. */
private class CameraSession {
    val alive = AtomicBoolean(true)
    var imageCapture: ImageCapture? = null
}

@Composable
fun CameraCaptureScreen(
    onCaptured: (File) -> Unit,
    onCancel: () -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }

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

    LaunchedEffect(error) {
        error?.let { onError(it.report) }
    }

    DisposableEffect(Unit) {
        onDispose { session.alive.set(false) }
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
            var boundProvider: ProcessCameraProvider? = null

            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                if (disposed) return@addListener
                val provider = try {
                    future.get()
                } catch (e: Exception) {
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

                previewView.display?.let { display ->
                    preview.targetRotation = display.rotation
                    imageCapture.targetRotation = display.rotation
                }

                try {
                    provider.unbindAll()
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageCapture
                    )
                    boundProvider = provider
                    session.imageCapture = imageCapture
                    error = null
                } catch (e: Exception) {
                    session.imageCapture = null
                    error = CameraError.Startup
                }
            }, mainExecutor)

            onDispose {
                disposed = true
                session.imageCapture = null
                boundProvider?.unbindAll()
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
                            onCaptured(file)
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
        } catch (e: Exception) {
            file.delete()
            capturing = false
            error = CameraError.Capture
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WalletBackground)
    ) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

        val currentError = error
        if (currentError == null) {
            CameraTopBar(
                flashOn = flashOn,
                onClose = onCancel,
                onToggleFlash = {
                    val next = !flashOn
                    flashOn = next
                    session.imageCapture?.flashMode =
                        if (next) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                },
                modifier = Modifier.align(Alignment.TopCenter)
            )
            CameraShutterBar(
                capturing = capturing,
                onCapture = ::takePhoto,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        } else {
            CameraErrorState(
                error = currentError,
                onRetry = {
                    capturing = false
                    attempt += 1
                },
                onClose = onCancel
            )
        }
    }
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
            .background(Brush.verticalGradient(listOf(WalletScrim, Color.Transparent)))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CameraCircleButton(
            icon = Icons.Rounded.Close,
            contentDescription = "关闭相机",
            tag = "camera_close",
            onClick = onClose
        )
        CameraCircleButton(
            icon = if (flashOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
            contentDescription = "闪光灯",
            tag = "camera_flash",
            onClick = onToggleFlash
        )
    }
}

@Composable
private fun CameraCircleButton(
    icon: ImageVector,
    contentDescription: String,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(WalletDimens.touchTarget)
            .clip(CircleShape)
            .clickable(onClickLabel = contentDescription, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(Modifier.size(40.dp), shape = CircleShape, fill = WalletGlassFillStrong) {
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = WalletTextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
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
                    listOf(WalletScrim.copy(alpha = 0.6f), WalletScrim)
                )
            )
            .padding(top = 28.dp, bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "将卡片放入取景框",
            color = WalletTextPrimary,
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(enabled = !capturing, onClickLabel = "拍照", onClick = onCapture)
                .semantics { contentDescription = "拍照" }
                .testTag("camera_shutter"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(CircleShape)
                    .background(WalletBackground)
            )
            if (capturing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(56.dp),
                    color = Color.White,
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
            .background(WalletBackground)
            .padding(horizontal = WalletDimens.screenPadding),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(Modifier.fillMaxWidth(), contentPadding = PaddingValues(24.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideocamOff,
                    contentDescription = null,
                    tint = WalletTextSecondary,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    text = error.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = WalletTextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = error.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = WalletTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(28.dp))
                GlassSurface(Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(WalletDimens.controlRadius), fill = WalletGlassFillStrong) {
                    Button(
                        onClick = onRetry,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("camera_retry"),
                        shape = RoundedCornerShape(WalletDimens.controlRadius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = WalletTextPrimary
                        )
                    ) {
                        Text(text = "重试", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(Modifier.height(12.dp))
                GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(WalletDimens.controlRadius)) {
                    OutlinedButton(
                        onClick = onClose,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(WalletDimens.controlRadius),
                        border = null,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = WalletTextPrimary)
                    ) {
                        Text(text = "关闭", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
