package com.cardsmanager.app.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.cardsmanager.app.model.ImageSlot
import com.cardsmanager.app.security.CryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class ImageStore(
    private val paths: StoragePaths,
    private val resolver: ContentResolver,
    private val crypto: CryptoManager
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

    /**
     * Stores a camera capture verbatim (no crop, no re-encode) as the card's
     * full-resolution original. Captures above [MAX_ORIGINAL_BYTES] are rejected
     * instead of being silently shrunk to fit the backup size guard.
     */
    suspend fun importCapturedOriginal(file: File, cardId: String, slot: ImageSlot): String? =
        withContext(Dispatchers.IO) {
            paths.ensureDirectories()
            try {
                preserveOriginal(file, cardId, slot)
            } catch (_: Throwable) {
                null
            }
        }

    private fun preserveOriginal(source: File, cardId: String, slot: ImageSlot): String? {
        if (!source.isFile) return null
        val bytes = source.readBytes()
        if (bytes.isEmpty() || bytes.size > MAX_ORIGINAL_BYTES) return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val filename = "$cardId-${slot.name.lowercase()}-${System.currentTimeMillis()}.jpg"
        val encrypted = crypto.encrypt(bytes) ?: return null
        return if (writeAtomically(paths.imageFile(filename), encrypted)) filename else null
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
        val plain = ByteArrayOutputStream()
        val compressed = try {
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, plain)
        } finally {
            scaled.recycle()
        }
        if (!compressed) return null
        val encrypted = crypto.encrypt(plain.toByteArray()) ?: return null
        return if (writeAtomically(paths.imageFile(filename), encrypted)) filename else null
    }

    private fun writeAtomically(target: File, bytes: ByteArray): Boolean {
        val temp = File(target.parentFile, target.name + ".tmp")
        return try {
            FileOutputStream(temp).use { out ->
                out.write(bytes)
                out.flush()
                out.fd.sync()
            }
            try {
                Files.move(
                    temp.toPath(),
                    target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING
                )
            } catch (_: Throwable) {
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            true
        } catch (_: Throwable) {
            temp.delete()
            false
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
        val bytes = decryptBytes(file) ?: return null
        return UprightImageDecoder.decode(bytes, maxEdge)
    }

    private fun decryptBytes(file: File): ByteArray? = try {
        if (file.name.endsWith(StoragePaths.ENCRYPTED_SUFFIX)) {
            crypto.decryptFile(file)
        } else {
            file.readBytes()
        }
    } catch (_: Throwable) {
        null
    }

    fun delete(name: String?) {
        if (name.isNullOrBlank()) return
        paths.imageFile(name).delete()
    }

    companion object {
        private const val MAX_EDGE = 2048
        private const val JPEG_QUALITY = 88
        const val MAX_ORIGINAL_BYTES = 24L * 1024 * 1024
    }
}
