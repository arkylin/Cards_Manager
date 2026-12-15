package com.cardsmanager.app.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardTextParserTest {

    @Test
    fun groupedCardNumberKeepsLeadingZeros() {
        val result = CardTextParser.parse(listOf("会员卡号 0123 4567 8901"))

        assertEquals(1, result.cardNumbers.size)
        assertEquals("012345678901", result.cardNumbers.first().value)
        assertTrue(result.cardNumbers.first().value.startsWith("0"))
    }

    @Test
    fun phoneNumberIsNotOfferedAsCardNumber() {
        val result = CardTextParser.parse(
            listOf("联系电话 138 0013 8000", "会员号 0012 3456 7890")
        )

        assertEquals(1, result.cardNumbers.size)
        assertEquals("001234567890", result.cardNumbers.first().value)
        assertTrue(result.cardNumbers.none { it.value.contains("13800138000") })
    }

    @Test
    fun labeledExpiryIsRankedFirst() {
        val dashed = CardTextParser.parse(listOf("有效期至 2027-12-31"))
        assertEquals("2027-12-31", dashed.expiries.first().value)
        assertTrue(dashed.expiries.first().score >= 90)

        val slashed = CardTextParser.parse(listOf("有效期至 2027/12/31"))
        assertEquals("2027-12-31", slashed.expiries.first().value)

        val dotted = CardTextParser.parse(listOf("到期 2027.12.31"))
        assertEquals("2027-12-31", dotted.expiries.first().value)

        val yearMonth = CardTextParser.parse(listOf("有效期至 2027年12月"))
        assertEquals("2027-12", yearMonth.expiries.first().value)
    }

    @Test
    fun twoDigitYearIsLowConfidence() {
        val result = CardTextParser.parse(listOf("有效期 09/26"))

        assertEquals(1, result.expiries.size)
        assertEquals("09/26", result.expiries.single().value)
        assertTrue(result.expiries.single().score < 40)
        assertTrue(result.expiries.none { it.value.startsWith("2026") })
    }

    @Test
    fun dateLineIsNotOfferedAsCardNumber() {
        val result = CardTextParser.parse(listOf("2027-12-31", "6222 0202 0000 1234"))

        assertEquals(1, result.cardNumbers.size)
        assertEquals("6222020200001234", result.cardNumbers.first().value)
    }

    @Test
    fun noCandidateForNonCardText() {
        val result = CardTextParser.parse(listOf("1234", "----", "////", "###"))

        assertTrue(result.isEmpty)
    }

    @Test
    fun blankInputYieldsNoSuggestions() {
        assertTrue(CardTextParser.parse(emptyList()).isEmpty)
        assertTrue(CardTextParser.parse(listOf("", "   ", "\t")).isEmpty)
        assertFalse(CardTextParser.parse(listOf("张三")).isEmpty)
    }

    @Test
    fun holderLabelAndDuplicateTokensAreCleaned() {
        val labeled = CardTextParser.parse(listOf("持卡人 林小满 林小满"))
        assertEquals("林小满", labeled.names.first().value)

        val joined = CardTextParser.parse(listOf("林小满林小满"))
        assertEquals("林小满", joined.names.first().value)
    }

    @Test
    fun bankLineIsOfferedAsIssuer() {
        val result = CardTextParser.parse(
            listOf("招商银行", "6222 0202 0000 1234", "有效期至 2029-09")
        )

        assertEquals("招商银行", result.issuers.first().value)
        assertTrue(result.issuers.none { it.value == "6222 0202 0000 1234" })
    }

    @Test
    fun ticketOperatorIsOfferedAsIssuer() {
        val result = CardTextParser.parse(listOf("城市地铁运营公司", "票号 3301 0012 3456"))

        assertEquals("城市地铁运营公司", result.issuers.first().value)
    }

    @Test
    fun creditCardAndDebitCardLabelsAreOfferedAsCategory() {
        val credit = CardTextParser.parse(listOf("招商银行 信用卡", "6225 8801 0000 1234"))
        assertEquals("信用卡", credit.categories.first().value)

        val debit = CardTextParser.parse(listOf("储蓄卡", "6214 8301 0000 1234"))
        assertEquals("储蓄卡", debit.categories.first().value)

        val plain = CardTextParser.parse(listOf("会员号 0012 3456 7890"))
        assertTrue(plain.categories.isEmpty())
    }
}
