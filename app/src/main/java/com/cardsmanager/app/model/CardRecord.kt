package com.cardsmanager.app.model

data class CardRecord(
    val id: String,
    val name: String,
    val category: CardCategory = CardCategory.MEMBERSHIP,
    /** 手动排序值：越小越靠前；相同时按名称拼音比较。 */
    val sortOrder: Int = 0,
    val cardNumber: String? = null,
    val barcodeFormat: String? = null,
    val holder: String? = null,
    val validUntil: String? = null,
    /** 发卡行 / 票据发行方 / 签发机构，按 [category] 的叫法不同。 */
    val issuer: String? = null,
    val notes: String? = null,
    val theme: CardTheme = CardTheme.PORCELAIN,
    val frontImage: String? = null,
    val backImage: String? = null,
    val frontCrop: CropQuad? = null,
    val backCrop: CropQuad? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    /** 移到垃圾桶的时间；非空表示在回收站里，不再显示在卡包首页。 */
    val trashedAt: Long? = null
) {
    val maskedNumber: String?
        get() {
            val digits = cardNumber?.trim().orEmpty()
            if (digits.isEmpty()) return null
            val tail = digits.takeLast(4)
            return "•••• $tail"
        }

    companion object {
        const val BARCODE_FORMAT_CODE_128 = "CODE_128"
        const val BARCODE_FORMAT_QR_CODE = "QR_CODE"

        /** Keeps only the supported explicit formats; anything else means automatic. */
        fun normalizeBarcodeFormat(value: String?): String? =
            when (value?.trim()?.uppercase()) {
                BARCODE_FORMAT_CODE_128 -> BARCODE_FORMAT_CODE_128
                BARCODE_FORMAT_QR_CODE -> BARCODE_FORMAT_QR_CODE
                else -> null
            }
    }
}
