package com.cardsmanager.app.otp

/**
 * RFC 4648 Base32，用于 TOTP 共享密钥。
 *
 * 解码容忍小写、空格、连字符与 `=` 填充：用户从网页或二维码复制的密钥形态并不统一。
 */
object Base32 {

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun decode(input: String?): ByteArray? {
        if (input == null) return null
        val cleaned = StringBuilder(input.length)
        input.forEach { raw ->
            when {
                raw.isWhitespace() || raw == '-' || raw == '=' -> Unit
                else -> cleaned.append(raw.uppercaseChar())
            }
        }
        if (cleaned.isEmpty()) return null
        val output = ByteArray(cleaned.length * 5 / 8)
        var buffer = 0
        var bits = 0
        var index = 0
        cleaned.forEach { char ->
            val value = ALPHABET.indexOf(char)
            if (value < 0) return null
            buffer = (buffer shl 5) or value
            bits += 5
            if (bits >= 8) {
                bits -= 8
                output[index++] = ((buffer ushr bits) and 0xFF).toByte()
            }
        }
        // 少于 8 个字符解不出完整字节，按无效密钥处理，免得下游拿到空数组。
        if (index == 0) return null
        return output
    }

    fun encode(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val out = StringBuilder((bytes.size * 8 + 4) / 5)
        var buffer = 0
        var bits = 0
        bytes.forEach { byte ->
            buffer = (buffer shl 8) or (byte.toInt() and 0xFF)
            bits += 8
            while (bits >= 5) {
                bits -= 5
                out.append(ALPHABET[(buffer ushr bits) and 0x1F])
            }
        }
        if (bits > 0) {
            out.append(ALPHABET[(buffer shl (5 - bits)) and 0x1F])
        }
        return out.toString()
    }

    /** 规范化后的密钥：大写、无分隔符，可直接参与计算与存储。 */
    fun normalize(input: String?): String? {
        if (input == null) return null
        val cleaned = StringBuilder(input.length)
        input.forEach { raw ->
            when {
                raw.isWhitespace() || raw == '-' || raw == '=' -> Unit
                else -> cleaned.append(raw.uppercaseChar())
            }
        }
        if (cleaned.isEmpty()) return null
        return cleaned.toString().takeIf { value -> value.all { ALPHABET.indexOf(it) >= 0 } }
    }

    /** 展示用分组，每 4 个字符空一格。 */
    fun format(secret: String): String {
        val normalized = normalize(secret).orEmpty()
        if (normalized.isEmpty()) return ""
        return normalized.chunked(4).joinToString(" ")
    }
}
