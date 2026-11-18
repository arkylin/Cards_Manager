package com.cardsmanager.app.scan

import android.graphics.Bitmap
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class RecognizedText(
    val lines: List<String>,
    val blocks: List<String>
)

/**
 * Offline Chinese OCR on the bundled ML Kit model. The recognizer client is
 * process-scoped and never closed, so no in-flight request can lose its model.
 */
object CardTextRecognizer {

    @Volatile
    private var recognizer: TextRecognizer? = null

    suspend fun recognize(bitmap: Bitmap): RecognizedText? {
        if (bitmap.isRecycled) return null
        return withContext(Dispatchers.Default) {
            val client = obtainRecognizer() ?: return@withContext null
            try {
                val text = client.process(InputImage.fromBitmap(bitmap, 0)).await()
                RecognizedText(
                    lines = text.textBlocks
                        .flatMap { block -> block.lines }
                        .map { it.text.trim() }
                        .filter { it.isNotEmpty() },
                    blocks = text.textBlocks
                        .map { it.text.trim() }
                        .filter { it.isNotEmpty() }
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                null
            }
        }
    }

    private fun obtainRecognizer(): TextRecognizer? {
        recognizer?.let { return it }
        return synchronized(this) {
            recognizer ?: try {
                TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
                    .also { recognizer = it }
            } catch (_: Throwable) {
                null
            }
        }
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { value ->
            if (continuation.isActive) continuation.resume(value)
        }
        addOnFailureListener { error ->
            if (continuation.isActive) continuation.resumeWithException(error)
        }
    }
}
