package com.cardsmanager.app.otp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Base64

class OtpAuthUriTest {

    private val secretBytes = ByteArray(20) { (it + 1).toByte() }
    private val secret = Base32.encode(secretBytes)

    @Test
    fun parsesStandardTotpUri() {
        val uri = "otpauth://totp/GitHub:alice%40example.com" +
            "?secret=$secret&issuer=GitHub&algorithm=SHA256&digits=8&period=60"

        val parsed = OtpAuthUri.parse(uri)

        assertNotNull(parsed)
        val account = parsed!!.single()
        assertEquals("GitHub", account.issuer)
        assertEquals("alice@example.com", account.accountName)
        assertEquals(secret, account.secret)
        assertEquals(OtpAlgorithm.SHA256, account.algorithm)
        assertEquals(8, account.digits)
        assertEquals(60, account.period)
    }

    @Test
    fun fallsBackToLabelIssuerAndDefaultParameters() {
        val account = OtpAuthUri.parse("otpauth://totp/ACME%20Co:john.doe%40acme.com?secret=$secret")
            ?.single()

        assertNotNull(account)
        assertEquals("ACME Co", account!!.issuer)
        assertEquals("john.doe@acme.com", account.accountName)
        assertEquals(OtpAlgorithm.SHA1, account.algorithm)
        assertEquals(6, account.digits)
        assertEquals(30, account.period)
    }

    @Test
    fun labelWithoutColonBecomesTheAccountName() {
        val account = OtpAuthUri.parse("otpauth://totp/alice%40example.com?secret=$secret")?.single()

        assertNotNull(account)
        assertEquals("", account!!.issuer)
        assertEquals("alice@example.com", account.accountName)
    }

    @Test
    fun lowercaseAndSpacedSecretIsNormalized() {
        val spaced = secret.chunked(4).joinToString(" ").lowercase()

        val account = OtpAuthUri.parse("otpauth://totp/Shop?secret=$spaced")?.single()

        assertNotNull(account)
        assertEquals(secret, account!!.secret)
    }

    @Test
    fun plusSignInAccountNameIsPreserved() {
        val account = OtpAuthUri.parse(
            "otpauth://totp/Mail:alice%2Btag%40example.com?secret=$secret"
        )?.single()

        assertNotNull(account)
        assertEquals("alice+tag@example.com", account!!.accountName)
    }

    @Test
    fun rejectsUnknownSchemeBadTypeAndShortSecret() {
        assertNull(OtpAuthUri.parse("https://example.com"))
        assertNull(OtpAuthUri.parse("otpauth://hotp/ACME?secret=$secret&counter=1"))
        assertNull(OtpAuthUri.parse("otpauth://totp/ACME?secret=ABC"))
        assertNull(OtpAuthUri.parse("otpauth://totp/ACME"))
        assertNull(OtpAuthUri.parse(null))
    }

    @Test
    fun parsesGoogleAuthenticatorMigrationPayload() {
        val params = protoBytes(1, secretBytes) +
            protoBytes(2, "GitHub:alice@example.com".toByteArray(Charsets.UTF_8)) +
            protoBytes(3, "GitHub".toByteArray(Charsets.UTF_8)) +
            protoVarintField(4, 2) +
            protoVarintField(5, 2) +
            protoVarintField(6, 2)
        val payload = protoBytes(1, params)
        val data = Base64.getUrlEncoder().withoutPadding().encodeToString(payload)

        val parsed = OtpAuthUri.parse("otpauth-migration://offline?data=$data")

        assertNotNull(parsed)
        val account = parsed!!.single()
        assertEquals("GitHub", account.issuer)
        assertEquals("alice@example.com", account.accountName)
        assertEquals(secret, account.secret)
        assertEquals(OtpAlgorithm.SHA256, account.algorithm)
        assertEquals(8, account.digits)
    }

    @Test
    fun skipsHotpEntriesInsideMigrationPayload() {
        val totp = protoBytes(1, secretBytes) +
            protoBytes(2, "Keep".toByteArray(Charsets.UTF_8)) +
            protoVarintField(6, 2)
        val hotp = protoBytes(1, secretBytes) +
            protoBytes(2, "Skip".toByteArray(Charsets.UTF_8)) +
            protoVarintField(6, 1) +
            protoVarintField(7, 5)
        val payload = protoBytes(1, totp) + protoBytes(1, hotp)
        val data = Base64.getUrlEncoder().withoutPadding().encodeToString(payload)

        val parsed = OtpAuthUri.parse("otpauth-migration://offline?data=$data")

        assertNotNull(parsed)
        assertEquals(1, parsed!!.size)
        assertEquals("Keep", parsed.single().accountName)
    }

    @Test
    fun malformedMigrationDataIsRejected() {
        assertNull(OtpAuthUri.parse("otpauth-migration://offline"))
        assertNull(OtpAuthUri.parse("otpauth-migration://offline?data=%%%%"))
    }

    private fun protoVarint(value: Int): ByteArray {
        var remaining = value
        val out = ArrayList<Byte>()
        do {
            var byte = remaining and 0x7F
            remaining = remaining ushr 7
            if (remaining != 0) byte = byte or 0x80
            out.add(byte.toByte())
        } while (remaining != 0)
        return out.toByteArray()
    }

    private fun protoBytes(number: Int, payload: ByteArray): ByteArray =
        protoVarint((number shl 3) or 2) + protoVarint(payload.size) + payload

    private fun protoVarintField(number: Int, value: Int): ByteArray =
        protoVarint(number shl 3) + protoVarint(value)
}
