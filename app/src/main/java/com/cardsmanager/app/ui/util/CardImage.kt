package com.cardsmanager.app.ui.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.cardsmanager.app.data.StoragePaths
import com.cardsmanager.app.security.WalletSecurity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

fun decodeCardBitmap(path: String, maxEdge: Int = 1080): Bitmap? =
    decodeCardBitmap(File(path), maxEdge)

fun decodeCardBitmap(file: File?, maxEdge: Int = 1080): Bitmap? {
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
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > maxEdge) {
            sample *= 2
        }
        BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
    } catch (_: Throwable) {
        null
    }
}

@Composable
fun rememberCardImage(file: File?, maxEdge: Int = 1080): ImageBitmap? {
    val path = file?.absolutePath
    var image by remember(path, maxEdge) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path, maxEdge) {
        val bitmap = withContext(Dispatchers.IO) {
            decodeCardBitmap(file, maxEdge)?.asImageBitmap()
        }
        image = bitmap
    }
    return image
}
