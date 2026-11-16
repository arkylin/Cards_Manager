package com.cardsmanager.app.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.cardsmanager.app.model.ImageSlot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class ImageStore(
    private val paths: StoragePaths,
    private val resolver: ContentResolver
) {
    suspend fun import(uri: Uri, cardId: String, slot: ImageSlot): String? =
        withContext(Dispatchers.IO) {
            paths.ensureDirectories()
            val temp = File(paths.importsDir, "import-${System.nanoTime()}.jpg")
            try {
                val copied = resolver.openInputStream(uri)?.use { input ->
                    temp.outputStream().use { output -> input.copyTo(output) }
                    true
                } ?: false
                if (!copied) return@withContext null
                normalize(temp, cardId, slot)
            } catch (_: Throwable) {
                null
            } finally {
                temp.delete()
            }
        }

    suspend fun import(file: File, cardId: String, slot: ImageSlot): String? =
        withContext(Dispatchers.IO) {
            paths.ensureDirectories()
            try {
                normalize(file, cardId, slot)
            } catch (_: Throwable) {
                null
            }
        }

    private fun normalize(source: File, cardId: String, slot: ImageSlot): String? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val options = BitmapFactory.Options().apply {
            inSampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight, MAX_EDGE)
        }
        val decoded = BitmapFactory.decodeFile(source.absolutePath, options) ?: return null
        val rotated = applyExifRotation(source, decoded)
        val scaled = scaleToMaxEdge(rotated, MAX_EDGE)
        if (scaled !== rotated && !rotated.isRecycled) rotated.recycle()

        val filename = "$cardId-${slot.name.lowercase()}-${System.currentTimeMillis()}.jpg"
        val temp = File(paths.imagesDir, "$filename.tmp")
        val target = File(paths.imagesDir, filename)
        var success = false
        try {
            FileOutputStream(temp).use { out ->
                success = scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                out.flush()
                out.fd.sync()
            }
        } catch (_: Throwable) {
            success = false
        } finally {
            scaled.recycle()
        }
        if (!success) {
            temp.delete()
            return null
        }
        if (target.exists()) target.delete()
        return if (temp.renameTo(target)) filename else {
            temp.delete()
            null
        }
    }

    private fun applyExifRotation(file: File, bitmap: Bitmap): Bitmap {
        val degrees = try {
            when (
                ExifInterface(file.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            ) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } catch (_: Throwable) {
            0f
        }
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap && !bitmap.isRecycled) bitmap.recycle()
        return rotated
    }

    private fun scaleToMaxEdge(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / longest
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun calculateSampleSize(width: Int, height: Int, maxEdge: Int): Int {
        var sample = 1
        while (maxOf(width / sample, height / sample) > maxEdge) {
            sample *= 2
        }
        return sample
    }

    fun load(file: File?, maxEdge: Int): Bitmap? {
        if (file == null || !file.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val options = BitmapFactory.Options().apply {
                inSampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight, maxEdge)
            }
            BitmapFactory.decodeFile(file.absolutePath, options)
        } catch (_: Throwable) {
            null
        }
    }

    fun delete(name: String?) {
        if (name.isNullOrBlank()) return
        paths.imageFile(name).delete()
    }

    companion object {
        private const val MAX_EDGE = 2048
        private const val JPEG_QUALITY = 88
    }
}
