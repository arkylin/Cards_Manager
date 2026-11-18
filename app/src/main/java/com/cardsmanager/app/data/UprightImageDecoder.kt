package com.cardsmanager.app.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.File

/**
 * Decodes plain image bytes (JPEG/PNG) sampled down to [maxEdge] and applies the
 * full EXIF orientation, including the four mirrored variants. Returns null for
 * undecodable input; never throws for malformed files.
 */
object UprightImageDecoder {

    fun decode(file: File?, maxEdge: Int): Bitmap? {
        if (file == null || !file.isFile) return null
        val bytes = try {
            file.readBytes()
        } catch (_: Throwable) {
            return null
        }
        return decode(bytes, maxEdge)
    }

    fun decode(bytes: ByteArray?, maxEdge: Int): Bitmap? {
        if (bytes == null || bytes.isEmpty()) return null
        val edge = maxEdge.coerceAtLeast(1)
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, edge)
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                ?: return null
            applyExifOrientation(bytes, decoded)
        } catch (_: Throwable) {
            null
        }
    }

    private fun applyExifOrientation(bytes: ByteArray, bitmap: Bitmap): Bitmap {
        val orientation = try {
            ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (_: Throwable) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }

            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }

            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap
        }

        val upright = try {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: Throwable) {
            bitmap
        }
        if (upright !== bitmap && !bitmap.isRecycled) bitmap.recycle()
        return upright
    }

    private fun sampleSize(width: Int, height: Int, maxEdge: Int): Int {
        val target = maxEdge.coerceAtLeast(1)
        val minimum = (target * 3 / 4).coerceAtLeast(1)
        var sample = 1
        while (maxOf(width / (sample * 2), height / (sample * 2)) >= minimum) {
            sample *= 2
        }
        return sample
    }
}
