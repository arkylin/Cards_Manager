package com.cardsmanager.app.otp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TotpTest {

    /** RFC 6238 附录 B 的种子是循环的十进制数字串，用生成函数写免得和密钥字面量混淆。 */
    private fun digits(count: Int): String =
        (0 until count).map { ('0' + ((it + 1) % 10)) }.joinToString("")

    private fun bytes(value: String) = value.toByteArray(Charsets.US_ASCII)

    private val sha1Secret = digits(20)
    private val sha256Secret = digits(32)
    private val sha512Secret = digits(64)

    @Test
    fun matchesRfc6238Sha1Vectors() {
        val cases = listOf(
            59L to "94287082",
            1_111_111_109L to "07081804",
            1_111_111_111L to "14050471",
            1_234_567_890L to "89005924",
            2_000_000_000L to "69279037",
            20_000_000_000L to "65353130"
        )
        cases.forEach { (seconds, expected) ->
            assertEquals(
                expected,
                Totp.codeFor(bytes(sha1Secret), seconds * 1000L, 30, 8, OtpAlgorithm.SHA1)
            )
        }
    }

    @Test
    fun matchesRfc6238Sha256AndSha512Vectors() {
        assertEquals(
            "46119246",
            Totp.codeFor(bytes(sha256Secret), 59_000L, 30, 8, OtpAlgorithm.SHA256)
        )
        assertEquals(
            "90693936",
            Totp.codeFor(bytes(sha512Secret), 59_000L, 30, 8, OtpAlgorithm.SHA512)
        )
    }

    @Test
    fun codeIsStableInsideThePeriodAndChangesAtTheBoundary() {
        val first = Totp.codeFor(bytes(sha1Secret), 30_000L)
        val last = Totp.codeFor(bytes(sha1Secret), 59_999L)
        val next = Totp.codeFor(bytes(sha1Secret), 60_000L)

        assertEquals(first, last)
        assertEquals(false, first == next)
        assertEquals(6, first.length)
    }

    @Test
    fun digitsAndPeriodAreHonoured() {
        val code = Totp.codeFor(bytes(sha1Secret), 59_000L, 60, 8, OtpAlgorithm.SHA1)

        assertEquals(8, code.length)
        assertEquals(1L, Totp.counterFor(59_000L, 30))
        assertEquals(2L, Totp.counterFor(60_000L, 30))
        assertEquals(0L, Totp.counterFor(59_000L, 60))
    }

    @Test
    fun remainingTimeAndProgressStayInsideThePeriod() {
        assertEquals(30_000L, Totp.millisRemaining(0L, 30))
        assertEquals(1_000L, Totp.millisRemaining(29_000L, 30))
        assertEquals(30_000L, Totp.millisRemaining(30_000L, 30))
        assertEquals(1f, Totp.progress(30_000L, 30))
        assertEquals(0.5f, Totp.progress(45_000L, 30))
    }

    @Test
    fun formatCodeSplitsSixAndEightDigits() {
        assertEquals("123 456", Totp.formatCode("123456"))
        assertEquals("1234 5678", Totp.formatCode("12345678"))
        assertEquals("123", Totp.formatCode("123"))
    }

    @Test
    fun base32SecretProducesTheSameCodeAsRawBytes() {
        val encoded = Base32.encode(bytes(sha1Secret))
        val decoded = Base32.decode(encoded)

        assertNotNull(decoded)
        assertEquals(
            Totp.codeFor(bytes(sha1Secret), 1_111_111_111_000L),
            Totp.codeFor(decoded!!, 1_111_111_111_000L)
        )
    }

    @Test
    fun hotpCounterIsEightByteBigEndian() {
        // RFC 4226 附录 D：种子与计数器 0..9 的 6 位结果。
        val expected = listOf(
            "755224", "287082", "359152", "969429", "338314",
            "254676", "287922", "162583", "399871", "520489"
        )
        expected.forEachIndexed { counter, code ->
            assertEquals(code, Totp.hotp(bytes(sha1Secret), counter.toLong(), 6, OtpAlgorithm.SHA1))
        }
    }

    @Test
    fun invalidBase32IsRejected() {
        assertNull(Base32.decode("JBSWY3DP1"))
        assertNull(Base32.decode("   "))
        assertEquals("JBSWY3DPEHPK3PXP", Base32.normalize("jbsw y3dp ehpk 3pxp="))
        assertEquals("JBSW Y3DP EHPK 3PXP", Base32.format("jbswy3dpehpk3pxp"))
    }
}
