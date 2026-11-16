package com.cardsmanager.app.ui.util

import com.cardsmanager.app.model.CardCategory
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardBarcodeTest {

    private fun decode(matrix: BitMatrix): String {
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                pixels[y * width + x] =
                    if (matrix[x, y]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            }
        }
        val source = RGBLuminanceSource(width, height, pixels)
        return MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source))).text
    }

    @Test
    fun code128RoundTripsCardNumber() {
        val payload = "CARD-1234-8899"
        val matrix = encodeCardBarcodeMatrix(payload, CardBarcodeFormat.CODE_128, 840, 264)
        requireNotNull(matrix) { "Code 128 matrix should be generated" }
        assertEquals(payload, decode(matrix))
    }

    @Test
    fun qrRoundTripsUnicodePayload() {
        val payload = "票务-2026-音乐节"
        val matrix = encodeCardBarcodeMatrix(payload, CardBarcodeFormat.QR_CODE, 432, 432)
        requireNotNull(matrix) { "QR matrix should be generated" }
        assertEquals(payload, decode(matrix))
    }

    @Test
    fun blankPayloadIsRejected() {
        assertNull(encodeCardBarcodeMatrix("", CardBarcodeFormat.CODE_128, 840, 264))
    }

    @Test
    fun ticketCategoryUsesQrCode() {
        assertEquals(CardBarcodeFormat.QR_CODE, barcodeFormatFor(CardCategory.TICKET))
        assertEquals(CardBarcodeFormat.CODE_128, barcodeFormatFor(CardCategory.MEMBERSHIP))
    }
}
