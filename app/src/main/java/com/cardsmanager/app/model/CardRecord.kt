package com.cardsmanager.app.model

data class CardRecord(
    val id: String,
    val name: String,
    val category: CardCategory = CardCategory.MEMBERSHIP,
    val cardNumber: String? = null,
    val holder: String? = null,
    val validUntil: String? = null,
    val notes: String? = null,
    val theme: CardTheme = CardTheme.PORCELAIN,
    val frontImage: String? = null,
    val backImage: String? = null,
    val frontCrop: CropQuad? = null,
    val backCrop: CropQuad? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val maskedNumber: String?
        get() {
            val digits = cardNumber?.trim().orEmpty()
            if (digits.isEmpty()) return null
            val tail = digits.takeLast(4)
            return "•••• $tail"
        }
}
