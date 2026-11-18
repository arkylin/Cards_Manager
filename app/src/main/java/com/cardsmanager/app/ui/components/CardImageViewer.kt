package com.cardsmanager.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.runtime.remember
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
    var showOriginal by remember(side) { mutableStateOf(false) }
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(side, showOriginal) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = nextScale
                            if (nextScale <= 1.001f) {
                                offset = Offset.Zero
                            } else {
                                val maxX = (nextScale - 1f) * viewWidth / 2f
                                val maxY = (nextScale - 1f) * viewHeight / 2f
                                offset = Offset(
                                    (offset.x + pan.x).coerceIn(-maxX, maxX),
                                    (offset.y + pan.y).coerceIn(-maxY, maxY)
                                )
                            }
                        }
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
                        text = "$sideLabel · $versionLabel",
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 12.sp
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

            Text(
                text = "双指缩放 · 拖动查看",
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 18.dp)
            )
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
