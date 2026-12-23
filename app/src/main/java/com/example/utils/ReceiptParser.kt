package com.example.utils

import com.example.domain.model.CurrencyCode
import java.util.Calendar
import java.util.Locale

data class ParsedReceiptResult(
    val amountMinor: Long? = null,
    val currency: CurrencyCode = CurrencyCode.USD,
    val dateMillis: Long? = null,
    val merchantTitle: String? = null,
    val rawText: String = ""
)

object ReceiptParser {

    private data class CandidateAmount(
        val amountMinor: Long,
        val currency: CurrencyCode,
        val priority: Int,
        val lineIndex: Int
    )

    private val priorityTotalKeywords = listOf(
        "grand total",
        "total due",
        "amount due",
        "balance due",
        "net total",
        "total paid",
        "total amount",
        "total",
        "amount",
        "paid",
        "visa",
        "mastercard",
        "cash",
        "សរុប"
    )

    private val excludeAmountKeywords = listOf(
        "subtotal",
        "sub total",
        "sub-total",
        "change",
        "discount",
        "tax",
        "vat",
        "qty",
        "quantity",
        "tel",
        "phone",
        "fax",
        "tin",
        "inv",
        "invoice",
        "receipt #",
        "order #",
        "card #"
    )

    private val monthMap = mapOf(
        "jan" to 1, "january" to 1,
        "feb" to 2, "february" to 2,
        "mar" to 3, "march" to 3,
        "apr" to 4, "april" to 4,
        "may" to 5,
        "jun" to 6, "june" to 6,
        "jul" to 7, "july" to 7,
        "aug" to 8, "august" to 8,
        "sep" to 9, "sept" to 9, "september" to 9,
        "oct" to 10, "october" to 10,
        "nov" to 11, "november" to 11,
        "dec" to 12, "december" to 12
    )

    private val currencyNumberRegex = Regex(
        """(?i)(?:(\$|USD|KHR|៛|RIEL(?:S)?)\s*)?(\d{1,3}(?:,\d{3})+|\d+)(?:\.(\d{1,2}))?(?:\s*(USD|KHR|៛|RIEL(?:S)?))?"""
    )

    private val isoDateRegex = Regex("""\b(20\d{2})[-/.](\d{1,2})[-/.](\d{1,2})\b""")
    private val slashDateRegex = Regex("""\b(\d{1,2})[-/.](\d{1,2})[-/.](\d{2,4})\b""")
    private val textMonthFirstRegex = Regex(
        """(?i)\b(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t|tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\s+(\d{1,2})(?:st|nd|rd|th)?,?\s+(20\d{2})\b"""
    )
    private val dayMonthFirstRegex = Regex(
        """(?i)\b(\d{1,2})(?:st|nd|rd|th)?[-\s]+(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t|tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)[-\s,]+(20\d{2})\b"""
    )

    fun parse(
        rawText: String,
        defaultCurrency: CurrencyCode = CurrencyCode.USD
    ): ParsedReceiptResult {
        val lines = rawText
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (lines.isEmpty()) {
            return ParsedReceiptResult(currency = defaultCurrency, rawText = rawText)
        }

        val docCurrencyHint = detectDocumentCurrency(rawText, defaultCurrency)
        val bestAmount = extractAmount(lines, docCurrencyHint)
        val extractedDate = extractDate(lines)
        val merchant = extractMerchantTitle(lines)

        return ParsedReceiptResult(
            amountMinor = bestAmount?.amountMinor,
            currency = bestAmount?.currency ?: docCurrencyHint,
            dateMillis = extractedDate,
            merchantTitle = merchant,
            rawText = rawText
        )
    }

    private fun detectDocumentCurrency(rawText: String, fallback: CurrencyCode): CurrencyCode {
        val upper = rawText.uppercase(Locale.US)
        val hasKhr = rawText.contains("៛") || upper.contains("KHR") || upper.contains("RIEL")
        val hasUsd = rawText.contains("$") || upper.contains("USD")
        return when {
            hasKhr && !hasUsd -> CurrencyCode.KHR
            hasUsd && !hasKhr -> CurrencyCode.USD
            else -> fallback
        }
    }

    private fun extractAmount(
        lines: List<String>,
        docCurrencyHint: CurrencyCode
    ): CandidateAmount? {
        val candidates = mutableListOf<CandidateAmount>()

        lines.forEachIndexed { index, line ->
            val lower = line.lowercase(Locale.US)
            val looksLikeDateOrTime = isoDateRegex.containsMatchIn(line) ||
                slashDateRegex.containsMatchIn(line) ||
                Regex("""\b\d{1,2}:\d{2}\b""").containsMatchIn(line)
            val isExcludedLine = excludeAmountKeywords.any { lower.contains(it) } &&
                !lower.contains("grand total") &&
                !Regex("""\btotal\b""").containsMatchIn(lower)

            val keywordPriority = when {
                lower.contains("grand total") || lower.contains("amount due") || lower.contains("balance due") || lower.contains("total due") -> 100
                Regex("""\btotal\b""").containsMatchIn(lower) && !lower.contains("subtotal") -> 90
                lower.contains("សរុប") -> 90
                lower.contains("net total") || lower.contains("total amount") -> 85
                lower.contains("paid") || lower.contains("visa") || lower.contains("mastercard") || lower.contains("cash") -> 60
                lower.contains("amount") -> 55
                isExcludedLine -> 5
                else -> 20
            }

            // Skip pure telephone/invoice/tax lines unless they explicitly carry a currency cue
            val lineHasCurrencySymbol = line.contains("$") || line.contains("៛") ||
                lower.contains("usd") || lower.contains("khr") || lower.contains("riel")

            if (isExcludedLine && keywordPriority < 50 && !lineHasCurrencySymbol) {
                return@forEachIndexed
            }

            currencyNumberRegex.findAll(line).forEach { match ->
                val prefixSym = match.groupValues[1]
                val wholePartRaw = match.groupValues[2]
                val fracPart = match.groupValues[3]
                val suffixSym = match.groupValues[4]

                val wholeClean = wholePartRaw.replace(",", "")
                val wholeVal = wholeClean.toLongOrNull() ?: return@forEach

                // Avoid mistaking dates, years, card digits, or receipt IDs for amounts
                if (prefixSym.isEmpty() && suffixSym.isEmpty() && fracPart.isEmpty()) {
                    if (wholeVal in 1990L..2100L) return@forEach
                    if (looksLikeDateOrTime) return@forEach
                    if (wholeClean.length > 4 && !wholePartRaw.contains(",")) return@forEach
                }

                // Skip numbers right inside a matched date/time token
                if (looksLikeDateOrTime && prefixSym.isEmpty() && suffixSym.isEmpty()) {
                    val matchStart = match.range.first
                    val insideDate = slashDateRegex.findAll(line).any { matchStart in it.range } ||
                        isoDateRegex.findAll(line).any { matchStart in it.range }
                    if (insideDate) return@forEach
                }

                val detectedCurrency = when {
                    prefixSym.equals("KHR", true) || prefixSym == "៛" ||
                        prefixSym.startsWith("RIEL", true) ||
                        suffixSym.equals("KHR", true) || suffixSym == "៛" ||
                        suffixSym.startsWith("RIEL", true) -> CurrencyCode.KHR
                    prefixSym == "$" || prefixSym.equals("USD", true) ||
                        suffixSym.equals("USD", true) -> CurrencyCode.USD
                    fracPart.isNotEmpty() -> CurrencyCode.USD
                    wholeVal >= 1000L && docCurrencyHint == CurrencyCode.KHR -> CurrencyCode.KHR
                    else -> docCurrencyHint
                }

                val amountMinor = when (detectedCurrency) {
                    CurrencyCode.USD -> {
                        val cents = when (fracPart.length) {
                            0 -> 0L
                            1 -> (fracPart.toLongOrNull() ?: 0L) * 10L
                            else -> fracPart.take(2).toLongOrNull() ?: 0L
                        }
                        if (wholeVal > (Long.MAX_VALUE - cents) / 100L) return@forEach
                        (wholeVal * 100L) + cents
                    }
                    CurrencyCode.KHR -> wholeVal
                }

                if (amountMinor > 0L) {
                    val currencyBoost = if (prefixSym.isNotEmpty() || suffixSym.isNotEmpty() || fracPart.isNotEmpty()) 10 else 0
                    candidates.add(
                        CandidateAmount(
                            amountMinor = amountMinor,
                            currency = detectedCurrency,
                            priority = keywordPriority + currencyBoost,
                            lineIndex = index
                        )
                    )
                }
            }
        }

        if (candidates.isEmpty()) return null

        return candidates.sortedWith(
            compareByDescending<CandidateAmount> { it.priority }
                .thenByDescending { it.lineIndex }
                .thenByDescending { it.amountMinor }
        ).first()
    }

    private fun extractDate(lines: List<String>): Long? {
        for (line in lines) {
            isoDateRegex.find(line)?.let { match ->
                val year = match.groupValues[1].toIntOrNull()
                val month = match.groupValues[2].toIntOrNull()
                val day = match.groupValues[3].toIntOrNull()
                buildDateMillis(year, month, day)?.let { return it }
            }

            textMonthFirstRegex.find(line)?.let { match ->
                val month = monthMap[match.groupValues[1].lowercase(Locale.US)]
                val day = match.groupValues[2].toIntOrNull()
                val year = match.groupValues[3].toIntOrNull()
                buildDateMillis(year, month, day)?.let { return it }
            }

            dayMonthFirstRegex.find(line)?.let { match ->
                val day = match.groupValues[1].toIntOrNull()
                val month = monthMap[match.groupValues[2].lowercase(Locale.US)]
                val year = match.groupValues[3].toIntOrNull()
                buildDateMillis(year, month, day)?.let { return it }
            }

            slashDateRegex.find(line)?.let { match ->
                val first = match.groupValues[1].toIntOrNull() ?: return@let
                val second = match.groupValues[2].toIntOrNull() ?: return@let
                val rawYear = match.groupValues[3].toIntOrNull() ?: return@let
                val year = if (rawYear < 100) 2000 + rawYear else rawYear
                val (day, month) = when {
                    first > 12 -> first to second
                    second > 12 -> second to first
                    else -> first to second // Default to DD/MM/YYYY when ambiguous
                }
                buildDateMillis(year, month, day)?.let { return it }
            }
        }
        return null
    }

    private fun buildDateMillis(year: Int?, month: Int?, day: Int?): Long? {
        if (year == null || month == null || day == null) return null
        if (year !in 2000..2100 || month !in 1..12 || day !in 1..31) return null
        val cal = Calendar.getInstance().apply {
            isLenient = false
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return runCatching { cal.timeInMillis }.getOrNull()
    }

    private fun extractMerchantTitle(lines: List<String>): String? {
        val ignoredHeaders = setOf(
            "receipt", "tax invoice", "invoice", "official receipt",
            "welcome", "thank you", "cash receipt", "sale receipt"
        )
        return lines.take(6).firstOrNull { line ->
            val lower = line.lowercase(Locale.US)
            val letterCount = line.count { it.isLetter() }
            letterCount >= 2 &&
                line.length in 2..40 &&
                !ignoredHeaders.contains(lower) &&
                !lower.startsWith("tel") &&
                !lower.startsWith("phone") &&
                !lower.startsWith("date") &&
                !isoDateRegex.containsMatchIn(line) &&
                !slashDateRegex.containsMatchIn(line)
        }
    }
}
