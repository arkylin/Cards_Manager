package com.cardsmanager.app.scan

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrTextDecoderTest {

    private fun qrImage(text: String, size: Int = 260): GrayImage {
        val matrix = QRCodeWriter().encode(
            text,
            BarcodeFormat.QR_CODE,
            size,
            size,
            mapOf(EncodeHintType.MARGIN to 2)
        )
        val pixels = ByteArray(matrix.width * matrix.height)
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                pixels[y * matrix.width + x] = if (matrix.get(x, y)) 0 else 0xFF.toByte()
            }
        }
        return GrayImage(matrix.width, matrix.height, pixels)
    }

    @Test
    fun decodesOtpauthUri() {
        val uri = "otpauth://totp/Acme:bob@example.com?secret=JBSWY3DPEHPK3PXP"

        assertEquals(uri, QrTextDecoder.decode(qrImage(uri)))
    }

    @Test
    fun decodesMigrationUri() {
        val uri = "otpauth-migration://offline?data=CjEKBhABGgJ4eA"

        assertEquals(uri, QrTextDecoder.decode(qrImage(uri)))
    }

    @Test
    fun blankImageYieldsNothing() {
        assertNull(QrTextDecoder.decode(GrayImage(64, 64, ByteArray(64 * 64))))
    }
}
