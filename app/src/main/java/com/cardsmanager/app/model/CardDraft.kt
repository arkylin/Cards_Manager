package com.cardsmanager.app.model

import java.util.UUID

enum class ImageSlot { FRONT, BACK }

data class CardDraft(
    val id: String = UUID.randomUUID().toString(),
    val isEditing: Boolean = false,
    val name: String = "",
    val category: CardCategory = CardCategory.MEMBERSHIP,
    val sortOrder: Int = 0,
    val cardNumber: String = "",
    val barcodeFormat: String? = null,
    val holder: String = "",
    val validUntil: String = "",
    val issuer: String = "",
    val notes: String = "",
    val theme: CardTheme = CardTheme.PORCELAIN,
    val frontImage: String? = null,
    val backImage: String? = null,
    val frontCrop: CropQuad? = null,
    val backCrop: CropQuad? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val nameError: String? = null
) {
    fun validate(): CardDraft =
        if (name.isBlank()) copy(nameError = "请输入卡片名称") else copy(nameError = null)

    fun toRecord(): CardRecord = CardRecord(
        id = id,
        name = name.trim(),
        category = category,
        sortOrder = sortOrder,
        cardNumber = cardNumber.trim().ifBlank { null },
        barcodeFormat = CardRecord.normalizeBarcodeFormat(barcodeFormat),
        holder = holder.trim().ifBlank { null },
        validUntil = validUntil.trim().ifBlank { null },
        issuer = issuer.trim().ifBlank { null },
        notes = notes.trim().ifBlank { null },
        theme = theme,
        frontImage = frontImage,
        backImage = backImage,
        frontCrop = frontImage?.let { frontCrop },
        backCrop = backImage?.let { backCrop },
        createdAt = createdAt,
        updatedAt = System.currentTimeMillis()
    )

    companion object {
        fun from(record: CardRecord): CardDraft = CardDraft(
            id = record.id,
            isEditing = true,
            name = record.name,
            category = record.category,
            sortOrder = record.sortOrder,
            cardNumber = record.cardNumber.orEmpty(),
            barcodeFormat = CardRecord.normalizeBarcodeFormat(record.barcodeFormat),
            holder = record.holder.orEmpty(),
            validUntil = record.validUntil.orEmpty(),
            issuer = record.issuer.orEmpty(),
            notes = record.notes.orEmpty(),
            theme = record.theme,
            frontImage = record.frontImage,
            backImage = record.backImage,
            frontCrop = record.frontCrop,
            backCrop = record.backCrop,
            createdAt = record.createdAt
        )
    }
}
