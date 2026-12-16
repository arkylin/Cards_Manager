package com.cardsmanager.app.ui.util

import com.cardsmanager.app.model.CardCategory
import com.cardsmanager.app.model.CardRecord
import com.cardsmanager.app.settings.CardBackDisplay
import org.junit.Assert.assertEquals
import org.junit.Test

class CardBackFaceTest {

    private fun card(
        category: CardCategory,
        cardNumber: String? = "6222 0000 0000 1234",
        backImage: String? = null
    ) = CardRecord(
        id = "card-1",
        name = "测试卡",
        category = category,
        cardNumber = cardNumber,
        backImage = backImage
    )

    @Test
    fun autoShowsBarcodeOnTicketEvenWithBackImage() {
        val ticket = card(CardCategory.TICKET, backImage = "back.webp")
        assertEquals(CardBackFace.BARCODE, resolveCardBackFace(ticket, CardBackDisplay.AUTO))
    }

    @Test
    fun autoShowsBackImageForNonTicketWithBackPhoto() {
        val credit = card(CardCategory.CREDIT, backImage = "back.webp")
        assertEquals(CardBackFace.BACK_IMAGE, resolveCardBackFace(credit, CardBackDisplay.AUTO))
    }

    @Test
    fun autoFallsBackToBarcodeWithoutBackPhoto() {
        val membership = card(CardCategory.MEMBERSHIP)
        assertEquals(CardBackFace.BARCODE, resolveCardBackFace(membership, CardBackDisplay.AUTO))
    }

    @Test
    fun barcodePreferenceWithoutNumberFallsBackToBackImage() {
        val membership = card(CardCategory.MEMBERSHIP, cardNumber = null, backImage = "back.webp")
        assertEquals(
            CardBackFace.BACK_IMAGE,
            resolveCardBackFace(membership, CardBackDisplay.BARCODE)
        )
    }

    @Test
    fun barcodePreferenceKeepsBarcodeWhenNumberPresent() {
        val credit = card(CardCategory.CREDIT, backImage = "back.webp")
        assertEquals(CardBackFace.BARCODE, resolveCardBackFace(credit, CardBackDisplay.BARCODE))
    }

    @Test
    fun backImagePreferenceFallsBackToBarcodeWithoutBackPhoto() {
        val debit = card(CardCategory.DEBIT)
        assertEquals(CardBackFace.BARCODE, resolveCardBackFace(debit, CardBackDisplay.BACK_IMAGE))
    }

    @Test
    fun backImagePreferenceWinsForTicketWithBackPhoto() {
        val ticket = card(CardCategory.TICKET, backImage = "back.webp")
        assertEquals(
            CardBackFace.BACK_IMAGE,
            resolveCardBackFace(ticket, CardBackDisplay.BACK_IMAGE)
        )
    }

    @Test
    fun backDisplayDefaultsToAuto() {
        assertEquals(CardBackDisplay.AUTO, CardBackDisplay.fromName(null))
        assertEquals(CardBackDisplay.AUTO, CardBackDisplay.fromName("nope"))
        assertEquals(CardBackDisplay.BARCODE, CardBackDisplay.fromName("BARCODE"))
        assertEquals(CardBackDisplay.BACK_IMAGE, CardBackDisplay.fromName("BACK_IMAGE"))
    }
}
