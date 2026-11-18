package com.cardsmanager.app.ui.util

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.cardsmanager.app.data.StoragePaths
import com.cardsmanager.app.data.UprightImageDecoder
import com.cardsmanager.app.model.CropQuad
import com.cardsmanager.app.scan.PerspectiveCropper
import com.cardsmanager.app.security.WalletSecurity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

fun decodeCardBitmap(
    path: String,
    maxEdge: Int = 1080,
    crop: CropQuad? = null
): Bitmap? = decodeCardBitmap(File(path), maxEdge, crop)

fun decodeCardBitmap(
    file: File?,
    maxEdge: Int = 1080,
    crop: CropQuad? = null
): Bitmap? {
    if (file == null || !file.exists()) return null
    val bytes = try {
        if (file.name.endsWith(StoragePaths.ENCRYPTED_SUFFIX)) {
            WalletSecurity.crypto?.decryptFile(file)
        } else {
            file.readBytes()
        }
    } catch (_: Throwable) {
        null
    } ?: return null

    val upright = UprightImageDecoder.decode(bytes, maxEdge) ?: return null
    if (crop == null) return upright

    val cropped = PerspectiveCropper.crop(upright, crop, maxEdge) ?: return upright
    if (cropped !== upright && !upright.isRecycled) upright.recycle()
    return cropped
}

@Composable
fun rememberCardImage(
    file: File?,
    maxEdge: Int = 1080,
    crop: CropQuad? = null
): ImageBitmap? {
    val path = file?.absolutePath
    var image by remember(path, maxEdge, crop) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path, maxEdge, crop) {
        val bitmap = withContext(Dispatchers.IO) {
            decodeCardBitmap(file, maxEdge, crop)?.asImageBitmap()
        }
        image = bitmap
    }
    return image
}
