package com.cardsmanager.app.model

import com.cardsmanager.app.otp.Base32
import com.cardsmanager.app.otp.OtpAlgorithm
import com.cardsmanager.app.otp.OtpImport
import com.cardsmanager.app.otp.Totp
import java.util.UUID

/** 添加/编辑验证码时的可编辑状态。 */
data class OtpDraft(
    val id: String = UUID.randomUUID().toString(),
    val issuer: String = "",
    val accountName: String = "",
    val secret: String = "",
    val algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    val digits: Int = Totp.DEFAULT_DIGITS,
    val period: Int = Totp.DEFAULT_PERIOD,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val nameError: String? = null,
    val secretError: String? = null
) {
    fun validate(): OtpDraft {
        val normalized = Base32.normalize(secret)
        val secretBytes = normalized?.let(Base32::decode)
        val secretError = when {
            secret.isBlank() -> "请输入密钥"
            normalized == null -> "密钥只能包含 Base32 字符（A–Z、2–7）"
            secretBytes == null -> "密钥格式不正确"
            secretBytes.size < Totp.MIN_SECRET_BYTES -> "密钥太短，至少 16 位 Base32 字符"
            else -> null
        }
        val nameError = if (issuer.isBlank() && accountName.isBlank()) {
            "填写服务名或账号"
        } else {
            null
        }
        return copy(
            secret = normalized ?: secret.trim(),
            nameError = nameError,
            secretError = secretError
        )
    }

    val isValid: Boolean
        get() = Base32.decode(secret)?.size?.let { it >= Totp.MIN_SECRET_BYTES } == true &&
            (issuer.isNotBlank() || accountName.isNotBlank())

    fun toRecord(now: Long = System.currentTimeMillis()): OtpAccount = OtpAccount(
        id = id,
        issuer = issuer.trim(),
        accountName = accountName.trim(),
        secret = Base32.normalize(secret).orEmpty(),
        algorithm = algorithm,
        digits = digits,
        period = period,
        createdAt = if (createdAt > 0L) createdAt else now,
        updatedAt = now
    )

    companion object {
        fun from(account: OtpAccount): OtpDraft = OtpDraft(
            id = account.id,
            issuer = account.issuer,
            accountName = account.accountName,
            secret = account.secret,
            algorithm = account.algorithm,
            digits = account.digits,
            period = account.period,
            createdAt = account.createdAt,
            updatedAt = account.updatedAt
        )

        fun fromImport(import: OtpImport, id: String = UUID.randomUUID().toString()): OtpDraft =
            OtpDraft(
                id = id,
                issuer = import.issuer,
                accountName = import.accountName,
                secret = import.secret,
                algorithm = import.algorithm,
                digits = import.digits,
                period = import.period
            )
    }
}
