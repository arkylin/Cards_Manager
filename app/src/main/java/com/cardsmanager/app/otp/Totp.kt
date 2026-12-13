package com.cardsmanager.app.otp

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** RFC 4226（HOTP）与 RFC 6238（TOTP）计算。 */
object Totp {

    const val MIN_SECRET_BYTES = 10
    const val DEFAULT_DIGITS = 6
    const val DEFAULT_PERIOD = 30

    fun counterFor(epochMillis: Long, periodSeconds: Int): Long {
        val period = periodSeconds.coerceAtLeast(1)
        return epochMillis.coerceAtLeast(0L) / 1000L / period
    }

    /** 距离当前验证码失效还剩多少毫秒，范围 `(0, period * 1000]`。 */
    fun millisRemaining(epochMillis: Long, periodSeconds: Int): Long {
        val period = periodSeconds.coerceAtLeast(1) * 1000L
        val elapsed = epochMillis.coerceAtLeast(0L) % period
        return period - elapsed
    }

    /** 剩余比例，用于倒计时环：1 表示刚刷新，0 表示即将失效。 */
    fun progress(epochMillis: Long, periodSeconds: Int): Float {
        val period = periodSeconds.coerceAtLeast(1) * 1000L
        return (millisRemaining(epochMillis, periodSeconds).toFloat() / period).coerceIn(0f, 1f)
    }

    fun codeFor(
        secret: ByteArray,
        epochMillis: Long,
        periodSeconds: Int = DEFAULT_PERIOD,
        digits: Int = DEFAULT_DIGITS,
        algorithm: OtpAlgorithm = OtpAlgorithm.SHA1
    ): String = hotp(secret, counterFor(epochMillis, periodSeconds), digits, algorithm)

    fun hotp(
        secret: ByteArray,
        counter: Long,
        digits: Int = DEFAULT_DIGITS,
        algorithm: OtpAlgorithm = OtpAlgorithm.SHA1
    ): String {
        if (secret.isEmpty()) return ""
        val safeDigits = digits.coerceIn(6, 8)
        val mac = Mac.getInstance(algorithm.macName)
        mac.init(SecretKeySpec(secret, algorithm.macName))
        val message = ByteArray(8)
        var remaining = counter
        for (index in 7 downTo 0) {
            message[index] = (remaining and 0xFF).toByte()
            remaining = remaining ushr 8
        }
        val hash = mac.doFinal(message)
        val offset = hash.last().toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)
        val code = binary % POWERS_OF_TEN[safeDigits]
        return code.toString().padStart(safeDigits, '0')
    }

    /** 6 位分两段、8 位分两段，方便一眼读出来。 */
    fun formatCode(code: String): String {
        if (code.length <= 4) return code
        val half = code.length / 2
        return code.substring(0, half) + " " + code.substring(half)
    }

    private val POWERS_OF_TEN = intArrayOf(1, 10, 100, 1_000, 10_000, 100_000, 1_000_000, 10_000_000, 100_000_000)
}
