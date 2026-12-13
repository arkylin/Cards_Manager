package com.cardsmanager.app.otp

import java.io.ByteArrayOutputStream
import java.util.Base64

/** 从二维码或链接解析出来的一个验证码账户。 */
data class OtpImport(
    val issuer: String,
    val accountName: String,
    val secret: String,
    val algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    val digits: Int = Totp.DEFAULT_DIGITS,
    val period: Int = Totp.DEFAULT_PERIOD
)

/**
 * 解析 `otpauth://totp/...` 链接与 Google 身份验证器的 `otpauth-migration://offline?data=...` 迁移包。
 *
 * 只用标准库实现，便于在 JVM 单元测试中直接验证。
 */
object OtpAuthUri {

    private const val MIN_PERIOD = 10
    private const val MAX_PERIOD = 300

    fun parse(raw: String?): List<OtpImport>? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        return when {
            text.startsWith("otpauth-migration://", ignoreCase = true) -> parseMigration(text)
            text.startsWith("otpauth://", ignoreCase = true) -> parseSingle(text)
            else -> null
        }
    }

    private fun parseSingle(text: String): List<OtpImport>? {
        val body = text.substringAfter("://", "")
        if (body.isEmpty()) return null
        val pathPart = body.substringBefore('?')
        val queryPart = body.substringAfter('?', "")
        val type = pathPart.substringBefore('/').lowercase()
        if (type != "totp") return null
        val label = percentDecode(pathPart.substringAfter('/', "").trim('/'))
        val params = parseQuery(queryPart)
        val secret = Base32.normalize(params["secret"]) ?: return null
        val secretBytes = Base32.decode(secret) ?: return null
        if (secretBytes.size < Totp.MIN_SECRET_BYTES) return null

        val (labelIssuer, labelAccount) = splitLabel(label)
        val issuer = params["issuer"]?.trim()?.takeIf { it.isNotEmpty() } ?: labelIssuer
        val account = labelAccount.ifBlank { labelIssuer }
        val algorithm = OtpAlgorithm.fromName(params["algorithm"]) ?: OtpAlgorithm.SHA1
        val digits = params["digits"]?.toIntOrNull()?.takeIf { it in 6..8 } ?: Totp.DEFAULT_DIGITS
        val period = params["period"]?.toIntOrNull()?.takeIf { it in MIN_PERIOD..MAX_PERIOD }
            ?: Totp.DEFAULT_PERIOD
        return listOf(OtpImport(issuer, account, secret, algorithm, digits, period))
    }

    private fun splitLabel(label: String): Pair<String, String> {
        val separator = label.indexOf(':')
        if (separator < 0) return "" to label.trim()
        return label.substring(0, separator).trim() to label.substring(separator + 1).trim()
    }

    private fun parseQuery(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        query.split('&').forEach { pair ->
            if (pair.isEmpty()) return@forEach
            val key = percentDecode(pair.substringBefore('=')).trim().lowercase()
            if (key.isEmpty()) return@forEach
            result[key] = percentDecode(pair.substringAfter('=', ""))
        }
        return result
    }

    /** 只解码百分号转义：`+` 在账号名里是合法字符，不能当空格处理。 */
    private fun percentDecode(value: String): String {
        if ('%' !in value) return value
        val out = ByteArrayOutputStream(value.length)
        var index = 0
        while (index < value.length) {
            val char = value[index]
            if (char == '%' && index + 2 < value.length) {
                val code = value.substring(index + 1, index + 3).toIntOrNull(16)
                if (code != null) {
                    out.write(code)
                    index += 3
                    continue
                }
            }
            val bytes = char.toString().toByteArray(Charsets.UTF_8)
            out.write(bytes, 0, bytes.size)
            index++
        }
        return out.toString("UTF-8")
    }

    private fun parseMigration(text: String): List<OtpImport>? {
        val query = text.substringAfter('?', "")
        val data = parseQuery(query)["data"] ?: return null
        val padded = when (data.length % 4) {
            2 -> "$data=="
            3 -> "$data="
            else -> data
        }
        val bytes = try {
            Base64.getUrlDecoder().decode(padded)
        } catch (_: Throwable) {
            return null
        }
        val parsed = MigrationPayload.parse(bytes)
        return parsed.ifEmpty { null }
    }

    private object MigrationPayload {

        private const val FIELD_PARAMETERS = 1
        private const val FIELD_SECRET = 1
        private const val FIELD_NAME = 2
        private const val FIELD_ISSUER = 3
        private const val FIELD_ALGORITHM = 4
        private const val FIELD_DIGITS = 5
        private const val FIELD_TYPE = 6

        private const val TYPE_TOTP = 2

        fun parse(bytes: ByteArray): List<OtpImport> {
            val reader = ProtoReader(bytes)
            val result = ArrayList<OtpImport>()
            while (reader.hasMore()) {
                val tag = reader.readVarint()
                val field = (tag ushr 3).toInt()
                val wire = (tag and 0x07).toInt()
                if (field == FIELD_PARAMETERS && wire == WIRE_LENGTH) {
                    parseParameters(reader.readBytes())?.let(result::add)
                } else {
                    reader.skip(wire)
                }
            }
            return result
        }

        private fun parseParameters(bytes: ByteArray): OtpImport? {
            val reader = ProtoReader(bytes)
            var secret: ByteArray? = null
            var name = ""
            var issuer = ""
            var algorithm = OtpAlgorithm.SHA1
            var digits = Totp.DEFAULT_DIGITS
            var type = TYPE_TOTP
            while (reader.hasMore()) {
                val tag = reader.readVarint()
                val field = (tag ushr 3).toInt()
                val wire = (tag and 0x07).toInt()
                when {
                    field == FIELD_SECRET && wire == WIRE_LENGTH -> secret = reader.readBytes()
                    field == FIELD_NAME && wire == WIRE_LENGTH ->
                        name = String(reader.readBytes(), Charsets.UTF_8)
                    field == FIELD_ISSUER && wire == WIRE_LENGTH ->
                        issuer = String(reader.readBytes(), Charsets.UTF_8)
                    field == FIELD_ALGORITHM && wire == WIRE_VARINT -> {
                        algorithm = when (reader.readVarint().toInt()) {
                            2 -> OtpAlgorithm.SHA256
                            3 -> OtpAlgorithm.SHA512
                            else -> OtpAlgorithm.SHA1
                        }
                    }
                    field == FIELD_DIGITS && wire == WIRE_VARINT ->
                        digits = if (reader.readVarint().toInt() == 2) 8 else Totp.DEFAULT_DIGITS
                    field == FIELD_TYPE && wire == WIRE_VARINT ->
                        type = reader.readVarint().toInt()
                    else -> reader.skip(wire)
                }
            }
            val rawSecret = secret ?: return null
            if (type != TYPE_TOTP) return null
            if (rawSecret.size < Totp.MIN_SECRET_BYTES) return null
            val (parsedIssuer, parsedAccount) = splitLabel(name)
            return OtpImport(
                issuer = issuer.ifBlank { parsedIssuer },
                accountName = parsedAccount.ifBlank { name },
                secret = Base32.encode(rawSecret),
                algorithm = algorithm,
                digits = digits,
                period = Totp.DEFAULT_PERIOD
            )
        }

        private const val WIRE_VARINT = 0
        private const val WIRE_LENGTH = 2
    }

    private class ProtoReader(private val bytes: ByteArray) {
        private var position = 0

        fun hasMore(): Boolean = position < bytes.size

        fun readVarint(): Long {
            var result = 0L
            var shift = 0
            while (position < bytes.size && shift < 64) {
                val byte = bytes[position++].toInt() and 0xFF
                result = result or ((byte and 0x7F).toLong() shl shift)
                if (byte and 0x80 == 0) break
                shift += 7
            }
            return result
        }

        fun readBytes(): ByteArray {
            val length = readVarint().toInt().coerceAtLeast(0)
            val end = (position + length).coerceAtMost(bytes.size)
            val slice = bytes.copyOfRange(position, end)
            position = end
            return slice
        }

        fun skip(wire: Int) {
            when (wire) {
                0 -> readVarint()
                1 -> position = (position + 8).coerceAtMost(bytes.size)
                2 -> readBytes()
                5 -> position = (position + 4).coerceAtMost(bytes.size)
                else -> position = bytes.size
            }
        }
    }
}
