package com.cardsmanager.app.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportCryptoTest {

    @Test
    fun encryptedPayloadRoundTrips() {
        val payload = (
            "cards.json SECRET-CARD-PAYLOAD " + "x".repeat(2048)
            ).toByteArray(Charsets.UTF_8)
        val encrypted = ExportCrypto.encrypt(payload, "secret123".toCharArray(), 20_000)
        val decrypted = ExportCrypto.decrypt(encrypted, "secret123".toCharArray())
        assertArrayEquals(payload, decrypted)
        assertFalse(String(encrypted, Charsets.ISO_8859_1).contains("SECRET-CARD-PAYLOAD"))
    }

    @Test
    fun wrongPasswordReturnsNull() {
        val encrypted = ExportCrypto.encrypt(
            "payload".toByteArray(),
            "correct-password".toCharArray(),
            20_000
        )
        assertNull(ExportCrypto.decrypt(encrypted, "wrong-password".toCharArray()))
    }

    @Test
    fun truncatedContainerReturnsNull() {
        val encrypted = ExportCrypto.encrypt(
            "payload".toByteArray(),
            "secret123".toCharArray(),
            20_000
        )
        assertNull(ExportCrypto.decrypt(encrypted.copyOf(16), "secret123".toCharArray()))
    }

    @Test
    fun detectsEncryptedContainerMagic() {
        val encrypted = ExportCrypto.encrypt(
            "payload".toByteArray(),
            "secret123".toCharArray(),
            20_000
        )
        assertTrue(ExportCrypto.isEncrypted(encrypted))
        assertFalse(ExportCrypto.isEncrypted("PK\u0003\u0004".toByteArray(Charsets.ISO_8859_1)))
    }
}
