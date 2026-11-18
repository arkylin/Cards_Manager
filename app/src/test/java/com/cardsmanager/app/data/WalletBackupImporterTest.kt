package com.cardsmanager.app.data

import com.cardsmanager.app.model.CardRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WalletRestorePlannerTest {

    @Test
    fun mergeUpdatesSameIdAndKeepsOtherCards() {
        val existing = listOf(
            card(id = "a", name = "Old A", front = "old-a.jpg", createdAt = 2),
            card(id = "b", name = "Keep B", front = "keep-b.jpg", createdAt = 1)
        )
        val incoming = listOf(
            restored(card(id = "a", name = "Restored A", front = "new-a.jpg", createdAt = 3))
        )

        val plan = WalletRestorePlanner.plan(existing, incoming, BackupImportMode.MERGE)

        assertEquals(0, plan.added)
        assertEquals(1, plan.updated)
        assertEquals(2, plan.cards.size)
        assertEquals("Restored A", plan.cards.first { it.id == "a" }.name)
        assertEquals("new-a.jpg", plan.cards.first { it.id == "a" }.frontImage)
        assertEquals("Keep B", plan.cards.first { it.id == "b" }.name)
    }

    @Test
    fun missingDeclaredImagePreservesExistingImageOnMerge() {
        val existing = card(id = "a", name = "Local", front = "local.jpg")
        val incoming = CardRecord(id = "a", name = "Restored", frontImage = null)

        val plan = WalletRestorePlanner.plan(
            existing = listOf(existing),
            incoming = listOf(RestoredCard(incoming, frontImageDeclared = true, backImageDeclared = false)),
            mode = BackupImportMode.MERGE
        )

        assertEquals("local.jpg", plan.cards.single().frontImage)
    }

    @Test
    fun explicitNullImageClearsExistingImageOnMerge() {
        val existing = card(id = "a", name = "Local", front = "local.jpg")
        val incoming = CardRecord(id = "a", name = "Restored", frontImage = null)

        val plan = WalletRestorePlanner.plan(
            existing = listOf(existing),
            incoming = listOf(RestoredCard(incoming, frontImageDeclared = false, backImageDeclared = false)),
            mode = BackupImportMode.MERGE
        )

        assertNull(plan.cards.single().frontImage)
    }

    @Test
    fun replaceModeDropsCardsThatAreNotInBackup() {
        val existing = card(id = "local", name = "Local")
        val incoming = restored(card(id = "backup", name = "From Backup"))

        val plan = WalletRestorePlanner.plan(
            existing = listOf(existing),
            incoming = listOf(incoming),
            mode = BackupImportMode.REPLACE
        )

        assertEquals(1, plan.added)
        assertEquals(0, plan.updated)
        assertEquals(listOf("backup"), plan.cards.map { it.id })
    }

    private fun card(
        id: String,
        name: String,
        front: String? = null,
        createdAt: Long = 1
    ) = CardRecord(
        id = id,
        name = name,
        frontImage = front,
        createdAt = createdAt
    )

    private fun restored(card: CardRecord) = RestoredCard(
        record = card,
        frontImageDeclared = card.frontImage != null,
        backImageDeclared = card.backImage != null
    )
}

class WalletArchiveRulesTest {

    @Test
    fun rejectsPathTraversalAndUnsafeFileNames() {
        listOf(
            "../secret.jpg",
            "images/front.jpg",
            "front\\back.jpg",
            ".hidden.jpg",
            "front..jpg",
            ""
        ).forEach { name ->
            assertTrue("Expected unsafe: $name", !WalletArchiveRules.isSafeFileComponent(name))
        }
    }

    @Test
    fun acceptsGeneratedBackupImageNames() {
        assertTrue(
            WalletArchiveRules.isSafeFileComponent(
                "2e98f6e5-b5ba-48ea-9cbc-1e67fb62c5ec-front-1.jpg"
            )
        )
    }

    @Test
    fun validatesCardIdsUsedInImageFileNames() {
        assertTrue(WalletArchiveRules.isSafeCardId("2e98f6e5-b5ba-48ea-9cbc-1e67fb62c5ec"))
        assertTrue(!WalletArchiveRules.isSafeCardId("../escape"))
        assertTrue(!WalletArchiveRules.isSafeCardId("card/other"))
    }

    @Test
    fun importedImagesAlwaysUseSupportedExtensions() {
        assertEquals("jpg", WalletArchiveRules.importedImageName("front.JPG").substringAfterLast('.'))
        assertEquals("png", WalletArchiveRules.importedImageName("front.png").substringAfterLast('.'))
        assertEquals("jpg", WalletArchiveRules.importedImageName("front.unknown").substringAfterLast('.'))
    }
}
