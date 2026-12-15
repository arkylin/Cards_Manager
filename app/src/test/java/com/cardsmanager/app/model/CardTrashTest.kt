package com.cardsmanager.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardTrashTest {

    private fun card(id: String, trashedAt: Long? = null) =
        CardRecord(id = id, name = id, trashedAt = trashedAt)

    @Test
    fun activeKeepsOnlyCardsThatAreNotInTheTrash() {
        val cards = listOf(
            card("a"),
            card("b", trashedAt = 1_000L),
            card("c"),
            card("d", trashedAt = 2_000L)
        )

        assertEquals(listOf("a", "c"), CardTrash.active(cards).map { it.id })
    }

    @Test
    fun activePreservesTheExistingOrder() {
        val cards = listOf(card("z"), card("m"), card("a"))

        // 顺序由排序值决定，这里不能重排
        assertEquals(listOf("z", "m", "a"), CardTrash.active(cards).map { it.id })
    }

    @Test
    fun trashedPutsTheMostRecentlyMovedCardFirst() {
        val cards = listOf(
            card("old", trashedAt = 1_000L),
            card("live"),
            card("newest", trashedAt = 5_000L),
            card("middle", trashedAt = 3_000L)
        )

        assertEquals(listOf("newest", "middle", "old"), CardTrash.trashed(cards).map { it.id })
    }

    @Test
    fun emptyWalletYieldsEmptyLists() {
        assertTrue(CardTrash.active(emptyList()).isEmpty())
        assertTrue(CardTrash.trashed(emptyList()).isEmpty())
    }

    @Test
    fun aCardIsNeverInBothLists() {
        val cards = listOf(card("a"), card("b", trashedAt = 1L))

        val active = CardTrash.active(cards).map { it.id }.toSet()
        val trashed = CardTrash.trashed(cards).map { it.id }.toSet()

        assertTrue(active.intersect(trashed).isEmpty())
        assertEquals(cards.size, active.size + trashed.size)
    }
}
