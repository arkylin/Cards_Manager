package com.cardsmanager.app.scan

data class TextCandidate(val value: String, val score: Int)

data class CardTextSuggestions(
    val cardNumbers: List<TextCandidate> = emptyList(),
    val expiries: List<TextCandidate> = emptyList(),
    val names: List<TextCandidate> = emptyList()
) {
    val isEmpty: Boolean
        get() = cardNumbers.isEmpty() && expiries.isEmpty() && names.isEmpty()
}

/**
 * Turns raw OCR lines into ranked suggestions. Every candidate is preserved in
 * a list; nothing is auto-applied and no "best" value is guessed from length.
 */
object CardTextParser {

    fun parse(lines: List<String>): CardTextSuggestions {
        val clean = lines
            .map { it.replace('\u3000', ' ').trim() }
            .filter { it.isNotEmpty() }
        if (clean.isEmpty()) return CardTextSuggestions()
        return CardTextSuggestions(
            cardNumbers = cardNumbers(clean),
            expiries = expiries(clean),
            names = names(clean)
        )
    }

    private fun cardNumbers(lines: List<String>): List<TextCandidate> {
        val best = LinkedHashMap<String, Int>()
        lines.forEachIndexed { index, line ->
            if (PHONE_LABEL.containsMatchIn(line)) return@forEachIndexed
            val labeled = CARD_LABEL.containsMatchIn(line)
            val previousLabeled = index > 0 && CARD_LABEL.containsMatchIn(lines[index - 1])
            NUMBER_RUN.findAll(line).forEach { match ->
                val raw = match.value.trim()
                val digits = raw.filter(Char::isDigit)
                if (digits.length !in MIN_CARD_DIGITS..MAX_CARD_DIGITS) return@forEach
                if (isDateLike(raw, digits) || isPhoneLike(digits)) return@forEach

                var score = 10
                if (labeled) score += 60 else if (previousLabeled) score += 45
                if (raw.length > digits.length) score += 10
                if (digits.length in 12..19) score += 5
                if (digits.length == 16) score += 5
                if ((best[digits] ?: Int.MIN_VALUE) < score) best[digits] = score
            }
        }
        return rank(best)
    }

    private fun expiries(lines: List<String>): List<TextCandidate> {
        val best = LinkedHashMap<String, Int>()
        for (line in lines) {
            val labeled = EXPIRY_LABEL.containsMatchIn(line)

            val withoutFullDates = DATE_YMD.replace(line, " ")
            for (match in DATE_YMD.findAll(line)) {
                val year = match.groupValues[1].toIntOrNull() ?: continue
                val month = match.groupValues[2].toIntOrNull() ?: continue
                val day = match.groupValues[3].toIntOrNull() ?: continue
                if (month !in 1..12 || day !in 1..31) continue
                val value = "$year-${month.pad2()}-${day.pad2()}"
                offer(best, value, 70 + if (labeled) 30 else 0)
            }

            val withoutYearMonth = DATE_YM.replace(withoutFullDates, " ")
            for (match in DATE_YM.findAll(withoutFullDates)) {
                val year = match.groupValues[1].toIntOrNull() ?: continue
                val month = match.groupValues[2].toIntOrNull() ?: continue
                if (month !in 1..12) continue
                offer(best, "$year-${month.pad2()}", 40 + if (labeled) 20 else 0)
            }

            for (match in DATE_MY.findAll(withoutYearMonth)) {
                val month = match.groupValues[1].toIntOrNull() ?: continue
                if (month !in 1..12) continue
                offer(best, "${month.pad2()}/${match.groupValues[2]}", 10 + if (labeled) 5 else 0)
            }
        }
        return rank(best)
    }

    private fun names(lines: List<String>): List<TextCandidate> {
        val found = ArrayList<TextCandidate>()
        lines.forEachIndexed { index, line ->
            if (found.size >= MAX_NAME_SUGGESTIONS) return@forEachIndexed
            val normalized = normalizeName(line)
            if (!isPlausibleName(normalized)) return@forEachIndexed
            var score = 30 - index.coerceAtMost(20)
            if (HAN_CHAR.containsMatchIn(normalized)) score += 5
            found += TextCandidate(normalized, score)
        }
        return found.sortedByDescending { it.score }
    }

    private fun normalizeName(line: String): String {
        var value = NAME_PREFIX.replace(line, "").trim()
        val tokens = value.split(WHITESPACE).filter { it.isNotEmpty() }
        if (tokens.size > 1) {
            val deduped = ArrayList<String>(tokens.size)
            tokens.forEach { token ->
                if (deduped.isEmpty() || deduped.last() != token) deduped += token
            }
            value = deduped.joinToString(" ")
        }
        if (value.length >= 4 && value.length % 2 == 0) {
            val half = value.length / 2
            if (value.substring(0, half) == value.substring(half)) {
                value = value.substring(0, half)
            }
        }
        return value
    }

    private fun isPlausibleName(line: String): Boolean {
        if (line.length !in 2..40) return false
        if (NAME_REJECT.containsMatchIn(line)) return false
        if (NAME_CHARS.findAll(line).count() < 2) return false
        if (line.count(Char::isDigit) >= 6) return false
        if (isDateLike(line, line.filter(Char::isDigit))) return false
        if (line.contains('@') || line.contains("http", true) || line.contains("www", true)) {
            return false
        }
        return true
    }

    private fun isDateLike(raw: String, digits: String): Boolean =
        DATE_SEPARATED.containsMatchIn(raw) ||
            DATE_YEAR_MONTH.containsMatchIn(raw) ||
            DATE_COMPACT.matches(digits)

    private fun isPhoneLike(digits: String): Boolean =
        (digits.length == 11 && digits.startsWith("1")) ||
            (digits.length == 10 && (digits.startsWith("400") || digits.startsWith("800")))

    private fun offer(best: MutableMap<String, Int>, value: String, score: Int) {
        if ((best[value] ?: Int.MIN_VALUE) < score) best[value] = score
    }

    private fun rank(best: Map<String, Int>): List<TextCandidate> =
        best.entries
            .sortedByDescending { it.value }
            .map { TextCandidate(it.key, it.value) }

    private fun Int.pad2(): String = toString().padStart(2, '0')

    private const val MIN_CARD_DIGITS = 6
    private const val MAX_CARD_DIGITS = 32
    private const val MAX_NAME_SUGGESTIONS = 3

    private val NUMBER_RUN = Regex("""\d[\d \-]{4,40}\d""")
    private val PHONE_LABEL = Regex("""电话|手机|联系方式|\btel\b|\bphone\b""", RegexOption.IGNORE_CASE)
    private val CARD_LABEL = Regex("""卡号|卡号码|编号|会员号|\bno\b|\bno\.|\bnumber\b""", RegexOption.IGNORE_CASE)
    private val EXPIRY_LABEL = Regex(
        """有效期|有效至|到期|失效|\bexpiry\b|\bexpires\b|\bvalid\b""",
        RegexOption.IGNORE_CASE
    )
    private val DATE_YMD = Regex("""((?:19|20)\d{2})\s*[-/.年]\s*(\d{1,2})\s*[-/.月]\s*(\d{1,2})\s*日?""")
    private val DATE_YM = Regex("""((?:19|20)\d{2})\s*年\s*(\d{1,2})\s*月""")
    private val DATE_MY = Regex("""(?<!\d)(0?[1-9]|1[0-2])\s*/\s*(\d{2})(?!\d)""")
    private val DATE_SEPARATED = Regex(
        """(?:19|20)\d{2}\s*[-/.年]\s*\d{1,2}\s*[-/.月]\s*\d{1,2}"""
    )
    private val DATE_YEAR_MONTH = Regex(
        """(?:19|20)\d{2}\s*(?:[-/.]\s*\d{1,2}|年\s*\d{1,2}\s*月)(?!\d)"""
    )
    private val DATE_COMPACT = Regex("""(?:19|20)\d{2}(?:0[1-9]|1[0-2])(?:0[1-9]|[12]\d|3[01])""")
    private val NAME_PREFIX = Regex(
        """^(?:持卡人|姓名|名称|会员名|会员|holder)\s*[:：]?\s*""",
        RegexOption.IGNORE_CASE
    )
    private val WHITESPACE = Regex("""\s+""")
    private val NAME_REJECT = Regex(
        """卡号|卡号码|编号|会员号|有效期|有效至|到期|失效|电话|手机|姓名|会员|\bno\b|\bno\.|\bnumber\b|\bexpiry\b|\bvalid\b|\btel\b""",
        RegexOption.IGNORE_CASE
    )
    private val NAME_CHARS = Regex("""[\p{IsHan}A-Za-z]""")
    private val HAN_CHAR = Regex("""\p{IsHan}""")
}
