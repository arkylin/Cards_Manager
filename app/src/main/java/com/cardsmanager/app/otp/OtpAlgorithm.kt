package com.cardsmanager.app.otp

/** TOTP 支持的 HMAC 摘要，取值与 otpauth 链接中的 `algorithm` 参数一致。 */
enum class OtpAlgorithm(val macName: String, val label: String) {
    SHA1("HmacSHA1", "SHA1"),
    SHA256("HmacSHA256", "SHA256"),
    SHA512("HmacSHA512", "SHA512");

    companion object {
        fun fromName(value: String?): OtpAlgorithm? {
            val normalized = value?.trim()?.uppercase() ?: return null
            return entries.firstOrNull { it.name == normalized || it.label == normalized }
        }
    }
}
