package com.cardsmanager.app.ui.util

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.cardsmanager.app.model.CardCategory
import com.cardsmanager.app.model.CardRecord
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.EnumMap

enum class CardBarcodeFormat { CODE_128, QR_CODE }

fun barcodeFormatFor(category: CardCategory): CardBarcodeFormat =
    if (category == CardCategory.TICKET) CardBarcodeFormat.QR_CODE else CardBarcodeFormat.CODE_128

fun resolveBarcodeFormat(category: CardCategory, explicit: String?): CardBarcodeFormat =
    when (CardRecord.normalizeBarcodeFormat(explicit)) {
        CardRecord.BARCODE_FORMAT_CODE_128 -> CardBarcodeFormat.CODE_128
        CardRecord.BARCODE_FORMAT_QR_CODE -> CardBarcodeFormat.QR_CODE
        else -> barcodeFormatFor(category)
    }

fun encodeCardBarcodeMatrix(
    payload: String,
    format: CardBarcodeFormat,
    width: Int,
    height: Int
): BitMatrix? = try {
    val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java).apply {
        put(EncodeHintType.MARGIN, 4)
        put(EncodeHintType.CHARACTER_SET, "UTF-8")
    }
    MultiFormatWriter().encode(
        payload,
        if (format == CardBarcodeFormat.QR_CODE) BarcodeFormat.QR_CODE else BarcodeFormat.CODE_128,
        width.coerceAtLeast(1),
        height.coerceAtLeast(1),
        hints
    )
} catch (_: Throwable) {
    null
}

fun bitMatrixToBitmap(matrix: BitMatrix): Bitmap {
    val width = matrix.width
    val height = matrix.height
    val pixels = IntArray(width * height)
    for (y in 0 until height) {
        val offset = y * width
        for (x in 0 until width) {
            pixels[offset + x] =
                if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        }
    }
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

@Composable
fun rememberCardBarcode(
    payload: String?,
    format: CardBarcodeFormat,
    widthPx: Int,
    heightPx: Int
): ImageBitmap? {
    val data = payload?.trim().orEmpty()
    return produceState<ImageBitmap?>(null, data, format, widthPx, heightPx) {
        value = withContext(Dispatchers.IO) {
            if (data.isEmpty() || widthPx <= 0 || heightPx <= 0) {
                null
            } else {
                encodeCardBarcodeMatrix(data, format, widthPx, heightPx)
                    ?.let { bitMatrixToBitmap(it).asImageBitmap() }
            }
        }
    }.value
}
