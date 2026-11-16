package com.cardsmanager.app.model

import java.util.UUID

enum class ImageSlot { FRONT, BACK }

data class CardDraft(
    val id: String = UUID.randomUUID().toString(),
    val isEditing: Boolean = false,
    val name: String = "",
    val category: CardCategory = CardCategory.MEMBERSHIP,
    val cardNumber: String = "",
    val holder: String = "",
    val validUntil: String = "",
    val notes: String = "",
    val theme: CardTheme = CardTheme.MIDNIGHT,
    val frontImage: String? = null,
    val backImage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val nameError: String? = null
) {
    fun validate(): CardDraft =
        if (name.isBlank()) copy(nameError = "请输入卡片名称") else copy(nameError = null)

    fun toRecord(): CardRecord = CardRecord(
        id = id,
        name = name.trim(),
        category = category,
        cardNumber = cardNumber.trim().ifBlank { null },
        holder = holder.trim().ifBlank { null },
        validUntil = validUntil.trim().ifBlank { null },
        notes = notes.trim().ifBlank { null },
        theme = theme,
        frontImage = frontImage,
        backImage = backImage,
        createdAt = createdAt,
        updatedAt = System.currentTimeMillis()
    )

    companion object {
        fun from(record: CardRecord): CardDraft = CardDraft(
            id = record.id,
            isEditing = true,
            name = record.name,
            category = record.category,
            cardNumber = record.cardNumber.orEmpty(),
            holder = record.holder.orEmpty(),
            validUntil = record.validUntil.orEmpty(),
            notes = record.notes.orEmpty(),
            theme = record.theme,
            frontImage = record.frontImage,
            backImage = record.backImage,
            createdAt = record.createdAt
        )
    }
}
