package com.cardsmanager.app.data

import com.cardsmanager.app.model.CardCategory
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.model.CardTheme
import com.cardsmanager.app.model.CropQuad
import org.json.JSONArray
import org.json.JSONObject

data class DecodedWallet(
    val cards: List<CardRecord>,
    val skipped: Int
)

object CardJsonCodec {
    private const val VERSION = 1

    fun encode(cards: List<CardRecord>): String {
        val root = JSONObject()
        root.put("version", VERSION)
        val array = JSONArray()
        cards.forEach { card ->
            array.put(JSONObject().apply {
                put("id", card.id)
                put("name", card.name)
                put("category", card.category.name)
                put("sortOrder", card.sortOrder)
                putNullable("cardNumber", card.cardNumber)
                putNullable("barcodeFormat", CardRecord.normalizeBarcodeFormat(card.barcodeFormat))
                putNullable("holder", card.holder)
                putNullable("validUntil", card.validUntil)
                putNullable("issuer", card.issuer)
                putNullable("notes", card.notes)
                put("theme", card.theme.name)
                putNullable("frontImage", card.frontImage)
                putNullable("backImage", card.backImage)
                putCrop("frontCrop", card.frontCrop, card.frontImage != null)
                putCrop("backCrop", card.backCrop, card.backImage != null)
                put("createdAt", card.createdAt)
                put("updatedAt", card.updatedAt)
                if (card.trashedAt != null) put("trashedAt", card.trashedAt) else put("trashedAt", JSONObject.NULL)
            })
        }
        root.put("cards", array)
        return root.toString()
    }

    fun decode(raw: String): DecodedWallet {
        if (raw.isBlank()) throw IllegalArgumentException("Empty wallet payload")
        val root = JSONObject(raw)
        val array = root.optJSONArray("cards")
            ?: throw IllegalArgumentException("Wallet payload has no cards array")

        val result = ArrayList<CardRecord>(array.length())
        var skipped = 0
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index)
            if (item == null) {
                skipped++
                continue
            }
            try {
                val id = if (item.isNull("id")) "" else item.optString("id")
                val name = if (item.isNull("name")) "" else item.optString("name")
                if (id.isBlank() || name.isBlank()) {
                    skipped++
                    continue
                }
                result.add(
                    CardRecord(
                        id = id,
                        name = name,
                        category = CardCategory.fromName(item.optString("category")),
                        sortOrder = item.optInt("sortOrder", 0),
                        cardNumber = item.optNullableString("cardNumber"),
                        barcodeFormat = CardRecord.normalizeBarcodeFormat(
                            item.optNullableString("barcodeFormat")
                        ),
                        holder = item.optNullableString("holder"),
                        validUntil = item.optNullableString("validUntil"),
                        issuer = item.optNullableString("issuer"),
                        notes = item.optNullableString("notes"),
                        theme = CardTheme.fromName(item.optString("theme")),
                        frontImage = item.optNullableString("frontImage"),
                        backImage = item.optNullableString("backImage"),
                        frontCrop = item.optCrop("frontCrop", item.optNullableString("frontImage") != null),
                        backCrop = item.optCrop("backCrop", item.optNullableString("backImage") != null),
                        createdAt = item.optLong("createdAt", 0L),
                        updatedAt = item.optLong("updatedAt", 0L),
                        trashedAt = if (item.isNull("trashedAt")) {
                            null
                        } else {
                            item.optLong("trashedAt", 0L).takeIf { it > 0L }
                        }
                    )
                )
            } catch (_: Exception) {
                skipped++
            }
        }
        return DecodedWallet(result, skipped)
    }

    private fun JSONObject.putNullable(key: String, value: String?) {
        if (value == null) put(key, JSONObject.NULL) else put(key, value)
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).ifBlank { null }
    }

    private fun JSONObject.putCrop(key: String, crop: CropQuad?, hasImage: Boolean) {
        if (crop == null || !hasImage) {
            put(key, JSONObject.NULL)
            return
        }
        val values = crop.toFloatArray()
        put(key, JSONArray().apply { values.forEach { put(it.toDouble()) } })
    }

    private fun JSONObject.optCrop(key: String, hasImage: Boolean): CropQuad? {
        if (!hasImage || !has(key) || isNull(key)) return null
        val array = optJSONArray(key) ?: return null
        if (array.length() != 8) return null
        val values = FloatArray(8) { index ->
            val value = array.optDouble(index, Double.NaN)
            if (value.isFinite()) value.toFloat() else Float.NaN
        }
        return CropQuad.fromArray(values)
    }
}
