package com.cardsmanager.app.data

import com.cardsmanager.app.model.CardCategory
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.model.CardTheme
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
                putNullable("cardNumber", card.cardNumber)
                putNullable("holder", card.holder)
                putNullable("validUntil", card.validUntil)
                putNullable("notes", card.notes)
                put("theme", card.theme.name)
                putNullable("frontImage", card.frontImage)
                putNullable("backImage", card.backImage)
                put("createdAt", card.createdAt)
                put("updatedAt", card.updatedAt)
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
                        cardNumber = item.optNullableString("cardNumber"),
                        holder = item.optNullableString("holder"),
                        validUntil = item.optNullableString("validUntil"),
                        notes = item.optNullableString("notes"),
                        theme = CardTheme.fromName(item.optString("theme")),
                        frontImage = item.optNullableString("frontImage"),
                        backImage = item.optNullableString("backImage"),
                        createdAt = item.optLong("createdAt", 0L),
                        updatedAt = item.optLong("updatedAt", 0L)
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
}
