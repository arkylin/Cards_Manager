package com.cardsmanager.app.data

import com.cardsmanager.app.model.OtpAccount
import com.cardsmanager.app.otp.Base32
import com.cardsmanager.app.otp.OtpAlgorithm
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class OtpJsonCodecTest {

    private val secret = Base32.encode(ByteArray(20) { (it + 7).toByte() })

    @Test
    fun accountsRoundTrip() {
        val account = OtpAccount(
            id = "otp-1",
            issuer = "GitHub",
            accountName = "alice@example.com",
            secret = secret,
            algorithm = OtpAlgorithm.SHA256,
            digits = 8,
            period = 60,
            createdAt = 1_000L,
            updatedAt = 2_000L
        )

        val decoded = OtpJsonCodec.decode(OtpJsonCodec.encode(listOf(account))).accounts.single()

        assertEquals(account.id, decoded.id)
        assertEquals(account.issuer, decoded.issuer)
        assertEquals(account.accountName, decoded.accountName)
        assertEquals(account.secret, decoded.secret)
        assertEquals(account.algorithm, decoded.algorithm)
        assertEquals(account.digits, decoded.digits)
        assertEquals(account.period, decoded.period)
        assertEquals(account.createdAt, decoded.createdAt)
        assertEquals(account.updatedAt, decoded.updatedAt)
    }

    @Test
    fun missingOptionalFieldsFallBackToDefaults() {
        val payload = JSONObject()
            .put("version", 1)
            .put(
                "accounts",
                JSONArray().put(
                    JSONObject()
                        .put("id", "legacy")
                        .put("secret", secret)
                )
            )
            .toString()

        val account = OtpJsonCodec.decode(payload).accounts.single()

        assertEquals("legacy", account.id)
        assertEquals("", account.issuer)
        assertEquals(OtpAlgorithm.SHA1, account.algorithm)
        assertEquals(6, account.digits)
        assertEquals(30, account.period)
    }

    @Test
    fun outOfRangeParametersAreClamped() {
        val payload = JSONObject()
            .put("version", 1)
            .put(
                "accounts",
                JSONArray().put(
                    JSONObject()
                        .put("id", "clamped")
                        .put("secret", secret)
                        .put("digits", 12)
                        .put("period", 1)
                )
            )
            .toString()

        val account = OtpJsonCodec.decode(payload).accounts.single()

        assertEquals(8, account.digits)
        assertEquals(10, account.period)
    }

    @Test
    fun entriesWithoutSecretOrIdAreSkipped() {
        val payload = JSONObject()
            .put("version", 1)
            .put(
                "accounts",
                JSONArray()
                    .put(JSONObject().put("id", "no-secret"))
                    .put(JSONObject().put("secret", secret))
                    .put(JSONObject().put("id", "ok").put("secret", secret))
            )
            .toString()

        val decoded = OtpJsonCodec.decode(payload)

        assertEquals(1, decoded.accounts.size)
        assertEquals(2, decoded.skipped)
        assertEquals("ok", decoded.accounts.single().id)
    }
}
