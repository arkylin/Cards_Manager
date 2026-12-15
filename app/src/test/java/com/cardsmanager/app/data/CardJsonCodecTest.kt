package com.cardsmanager.app.data

import com.cardsmanager.app.model.CardCategory
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.model.CropPoint
import com.cardsmanager.app.model.CropQuad
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardJsonCodecTest {

    private val crop = CropQuad(
        topLeft = CropPoint(0.1f, 0.2f),
        topRight = CropPoint(0.9f, 0.18f),
        bottomRight = CropPoint(0.88f, 0.8f),
        bottomLeft = CropPoint(0.12f, 0.82f)
    )

    @Test
    fun cropsRoundTripWithTheirImages() {
        val card = CardRecord(
            id = "card-1",
            name = "Coffee",
            frontImage = "front.jpg",
            backImage = "back.jpg",
            frontCrop = crop,
            backCrop = CropQuad.FULL
        )

        val decoded = CardJsonCodec.decode(CardJsonCodec.encode(listOf(card))).cards.single()

        assertEquals(card.frontImage, decoded.frontImage)
        assertEquals(card.backImage, decoded.backImage)
        assertEquals(crop.toFloatArray().toList(), decoded.frontCrop?.toFloatArray()?.toList())
        assertEquals(CropQuad.FULL, decoded.backCrop)
    }

    @Test
    fun sortOrderRoundTrips() {
        val card = CardRecord(id = "card-9", name = "Sorted", sortOrder = 7)

        val decoded = CardJsonCodec.decode(CardJsonCodec.encode(listOf(card))).cards.single()

        assertEquals(7, decoded.sortOrder)
    }

    @Test
    fun legacyPayloadWithoutSortOrderDefaultsToZero() {
        val payload = JSONObject()
            .put("version", 1)
            .put(
                "cards",
                JSONArray().put(
                    JSONObject()
                        .put("id", "legacy")
                        .put("name", "Legacy")
                )
            )
            .toString()

        assertEquals(0, CardJsonCodec.decode(payload).cards.single().sortOrder)
    }

    @Test
    fun legacyPayloadWithoutCropsStillDecodes() {
        val payload = JSONObject()
            .put("version", 1)
            .put(
                "cards",
                JSONArray().put(
                    JSONObject()
                        .put("id", "legacy")
                        .put("name", "Legacy")
                        .put("frontImage", "legacy.jpg")
                )
            )
            .toString()

        val card = CardJsonCodec.decode(payload).cards.single()

        assertEquals("legacy.jpg", card.frontImage)
        assertNull(card.frontCrop)
        assertNull(card.backCrop)
    }

    @Test
    fun cropWithoutImageIsDiscarded() {
        val card = CardRecord(id = "no-image", name = "No image", frontCrop = crop)

        val decoded = CardJsonCodec.decode(CardJsonCodec.encode(listOf(card))).cards.single()

        assertNull(decoded.frontImage)
        assertNull(decoded.frontCrop)
    }

    @Test
    fun barcodeFormatRoundTripsAndLegacyPayloadStaysAutomatic() {
        val card = CardRecord(
            id = "barcode",
            name = "Barcode",
            barcodeFormat = CardRecord.BARCODE_FORMAT_QR_CODE
        )

        val decoded = CardJsonCodec.decode(CardJsonCodec.encode(listOf(card))).cards.single()

        assertEquals(CardRecord.BARCODE_FORMAT_QR_CODE, decoded.barcodeFormat)

        val legacy = CardRecord(id = "legacy-format", name = "Legacy format")
        val legacyDecoded =
            CardJsonCodec.decode(CardJsonCodec.encode(listOf(legacy))).cards.single()

        assertNull(legacyDecoded.barcodeFormat)
    }

    @Test
    fun issuerAndPaymentCategoriesRoundTrip() {
        val card = CardRecord(
            id = "credit",
            name = "Bank",
            category = CardCategory.CREDIT,
            issuer = "招商银行"
        )

        val decoded = CardJsonCodec.decode(CardJsonCodec.encode(listOf(card))).cards.single()

        assertEquals(CardCategory.CREDIT, decoded.category)
        assertEquals("招商银行", decoded.issuer)
    }

    @Test
    fun legacyPayloadWithoutIssuerDecodesToNull() {
        val payload = JSONObject()
            .put("version", 1)
            .put(
                "cards",
                JSONArray().put(
                    JSONObject()
                        .put("id", "legacy")
                        .put("name", "Legacy")
                )
            )
            .toString()

        val card = CardJsonCodec.decode(payload).cards.single()

        assertNull(card.issuer)
        assertEquals(CardCategory.OTHER, card.category)
    }

    @Test
    fun debitCategorySurvivesRoundTrip() {
        val card = CardRecord(id = "debit", name = "Salary", category = CardCategory.DEBIT)

        val decoded = CardJsonCodec.decode(CardJsonCodec.encode(listOf(card))).cards.single()

        assertEquals(CardCategory.DEBIT, decoded.category)
    }

    @Test
    fun trashedAtRoundTripsAndLegacyPayloadStaysInTheWallet() {
        val trashed = CardRecord(id = "trashed", name = "旧卡", trashedAt = 1_700_000_000_000L)
        val active = CardRecord(id = "active", name = "新卡")

        val decoded = CardJsonCodec.decode(CardJsonCodec.encode(listOf(trashed, active))).cards
        assertEquals(1_700_000_000_000L, decoded.first { it.id == "trashed" }.trashedAt)
        assertNull(decoded.first { it.id == "active" }.trashedAt)

        // 老备份里没有 trashedAt 字段：按「在卡包里」处理，不能把卡弄丢
        val legacyPayload = JSONObject()
            .put("version", 1)
            .put(
                "cards",
                JSONArray().put(JSONObject().put("id", "legacy").put("name", "老卡"))
            )
            .toString()
        assertNull(CardJsonCodec.decode(legacyPayload).cards.single().trashedAt)
    }

    @Test
    fun malformedCropIsIgnoredButCardSurvives() {
        val payload = JSONObject()
            .put("version", 1)
            .put(
                "cards",
                JSONArray().put(
                    JSONObject()
                        .put("id", "broken-crop")
                        .put("name", "Broken crop")
                        .put("frontImage", "front.jpg")
                        .put("frontCrop", JSONArray().put(0.1).put(0.2).put(0.3))
                )
            )
            .toString()

        val decoded = CardJsonCodec.decode(payload)

        assertEquals(0, decoded.skipped)
        assertEquals(1, decoded.cards.size)
        assertNull(decoded.cards.single().frontCrop)
        assertTrue(decoded.cards.single().frontImage == "front.jpg")
    }
}
