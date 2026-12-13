package com.cardsmanager.app.scan

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer

/** 二维码文本识别，用于导入 2FA 账户。 */
object QrTextDecoder {

    private val hints: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.CHARACTER_SET to "UTF-8"
    )

    fun decode(image: GrayImage): String? {
        if (image.width <= 0 || image.height <= 0) return null
        if (image.pixels.size < image.width * image.height) return null
        return try {
            val source = PlanarYUVLuminanceSource(
                image.pixels,
                image.width,
                image.height,
                0,
                0,
                image.width,
                image.height,
                false
            )
            val reader = MultiFormatReader()
            reader.setHints(hints)
            try {
                reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
                    ?.takeIf { it.isNotBlank() }
            } finally {
                reader.reset()
            }
        } catch (_: Throwable) {
            null
        }
    }
}
