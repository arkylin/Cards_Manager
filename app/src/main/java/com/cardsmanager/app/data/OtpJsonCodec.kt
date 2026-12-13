package com.cardsmanager.app.data

import com.cardsmanager.app.model.OtpAccount
import com.cardsmanager.app.otp.OtpAlgorithm
import com.cardsmanager.app.otp.Totp
import org.json.JSONArray
import org.json.JSONObject

data class DecodedOtpVault(
    val accounts: List<OtpAccount>,
    val skipped: Int
)

object OtpJsonCodec {
    private const val VERSION = 1

    fun encode(accounts: List<OtpAccount>): String {
        val root = JSONObject()
        root.put("version", VERSION)
        val array = JSONArray()
        accounts.forEach { account ->
            array.put(JSONObject().apply {
                put("id", account.id)
                put("issuer", account.issuer)
                put("accountName", account.accountName)
                put("secret", account.secret)
                put("algorithm", account.algorithm.name)
                put("digits", account.digits)
                put("period", account.period)
                put("createdAt", account.createdAt)
                put("updatedAt", account.updatedAt)
            })
        }
        root.put("accounts", array)
        return root.toString()
    }

    fun decode(raw: String): DecodedOtpVault {
        if (raw.isBlank()) throw IllegalArgumentException("Empty OTP payload")
        val root = JSONObject(raw)
        val array = root.optJSONArray("accounts")
            ?: throw IllegalArgumentException("OTP payload has no accounts array")

        val result = ArrayList<OtpAccount>(array.length())
        var skipped = 0
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index)
            if (item == null) {
                skipped++
                continue
            }
            try {
                val id = if (item.isNull("id")) "" else item.optString("id")
                val secret = if (item.isNull("secret")) "" else item.optString("secret")
                if (id.isBlank() || secret.isBlank()) {
                    skipped++
                    continue
                }
                result.add(
                    OtpAccount(
                        id = id,
                        issuer = item.optString("issuer"),
                        accountName = item.optString("accountName"),
                        secret = secret,
                        algorithm = OtpAlgorithm.fromName(item.optString("algorithm"))
                            ?: OtpAlgorithm.SHA1,
                        digits = item.optInt("digits", Totp.DEFAULT_DIGITS).coerceIn(6, 8),
                        period = item.optInt("period", Totp.DEFAULT_PERIOD).coerceIn(10, 300),
                        createdAt = item.optLong("createdAt", 0L),
                        updatedAt = item.optLong("updatedAt", 0L)
                    )
                )
            } catch (_: Exception) {
                skipped++
            }
        }
        return DecodedOtpVault(result, skipped)
    }
}
