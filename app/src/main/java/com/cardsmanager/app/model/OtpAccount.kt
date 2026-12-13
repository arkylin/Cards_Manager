package com.cardsmanager.app.model

import com.cardsmanager.app.otp.OtpAlgorithm
import com.cardsmanager.app.otp.Totp

data class OtpAccount(
    val id: String,
    val issuer: String = "",
    val accountName: String = "",
    /** Base32，已规范化：大写、无分隔符。 */
    val secret: String,
    val algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    val digits: Int = Totp.DEFAULT_DIGITS,
    val period: Int = Totp.DEFAULT_PERIOD,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val title: String
        get() = issuer.ifBlank { accountName.ifBlank { "未命名账户" } }

    val subtitle: String?
        get() = accountName.takeIf { it.isNotBlank() && it != title }
}
