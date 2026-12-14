package com.cardsmanager.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class CardOrderingTest {

    private fun card(id: String, name: String, sortOrder: Int) =
        CardRecord(id = id, name = name, sortOrder = sortOrder)

    @Test
    fun sortOrderWinsOverName() {
        val cards = listOf(card("zebra", "Zebra", 2), card("apple", "Apple", 1))

        assertEquals(listOf("apple", "zebra"), CardOrdering.sorted(cards).map { it.id })
    }

    @Test
    fun equalSortOrderFallsBackToName() {
        val cards = listOf(card("beta", "Beta", 0), card("alpha", "Alpha", 0))

        assertEquals(listOf("alpha", "beta"), CardOrdering.sorted(cards).map { it.id })
    }

    @Test
    fun renumberWritesVisibleOrder() {
        val cards = listOf(card("one", "One", 5), card("two", "Two", 5), card("three", "Three", 9))

        val renumbered = CardOrdering.renumber(cards)

        assertEquals(listOf(0, 1, 2), renumbered.map { it.sortOrder })
        assertEquals(listOf("one", "two", "three"), renumbered.map { it.id })
    }
}

