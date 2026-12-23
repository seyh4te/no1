package com.example.utils

import com.example.domain.model.ConversionResult
import com.example.domain.model.CurrencyCode
import com.example.domain.model.CurrencyFormatOptions
import com.example.domain.model.CurrencySymbolStyle
import com.example.domain.model.KhrRoundingRule
import com.example.domain.model.QuickConversionRow
import com.example.domain.model.SymbolPosition
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * High-precision USD <-> KHR currency conversion and custom formatting utility.
 * Uses [BigDecimal] to avoid binary floating-point rounding drift and supports
 * Cambodian cash rounding rules, Khmer numerals, and flexible symbol styling.
 */
object CurrencyConverter {

    const val DEFAULT_KHR_PER_USD = 4100.0
    const val MIN_VALID_RATE = 1.0
    const val MAX_VALID_RATE = 1_000_000.0

    private val KHMER_DIGITS = charArrayOf('០', '១', '២', '៣', '៤', '៥', '៦', '៧', '៨', '៩')
    private val USD_QUICK_AMOUNTS = listOf(1, 5, 10, 20, 50, 100)
    private val KHR_QUICK_AMOUNTS = listOf(1_000, 4_000, 10_000, 20_000, 50_000, 100_000)

    fun isValidRate(rate: Double): Boolean {
        return rate.isFinite() && rate >= MIN_VALID_RATE && rate <= MAX_VALID_RATE
    }

    fun normalizeRate(rate: Double): Double {
        return if (isValidRate(rate)) rate else DEFAULT_KHR_PER_USD
    }

    fun toAsciiDigits(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            val khmerIdx = ch - '០'
            if (khmerIdx in 0..9) {
                sb.append(('0' + khmerIdx))
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toKhmerDigits(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            val asciiIdx = ch - '0'
            if (asciiIdx in 0..9) {
                sb.append(KHMER_DIGITS[asciiIdx])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun sanitizeInput(
        raw: String,
        currency: CurrencyCode,
        maxUsdDecimals: Int = 2
    ): String {
        val ascii = toAsciiDigits(raw)
        val allowedDecimals = if (currency == CurrencyCode.KHR) 0 else maxUsdDecimals.coerceIn(0, 4)
        val source = if (allowedDecimals == 0) ascii.substringBefore('.') else ascii
        val sb = StringBuilder()
        var dotSeen = false
        var decimalsAfterDot = 0

        for (ch in source) {
            when {
                ch.isDigit() -> {
                    if (dotSeen) {
                        if (decimalsAfterDot < allowedDecimals) {
                            sb.append(ch)
                            decimalsAfterDot++
                        }
                    } else {
                        sb.append(ch)
                    }
                }
                ch == '.' && !dotSeen && allowedDecimals > 0 -> {
                    if (sb.isEmpty()) sb.append('0')
                    sb.append('.')
                    dotSeen = true
                }
            }
        }
        return sb.toString()
    }

    fun parseInput(raw: String, currency: CurrencyCode): BigDecimal? {
        val ascii = toAsciiDigits(raw)
            .trim()
            .replace(",", "")
            .replace(" ", "")
            .replace("$", "")
            .replace("៛", "")
        if (ascii.isEmpty() || ascii == ".") return null
        val parsed = runCatching { BigDecimal(ascii) }.getOrNull() ?: return null
        if (parsed.compareTo(BigDecimal.ZERO) < 0) return null
        return if (currency == CurrencyCode.KHR) {
            parsed.setScale(0, RoundingMode.HALF_UP)
        } else {
            parsed
        }
    }

    fun convert(
        amount: BigDecimal,
        from: CurrencyCode,
        to: CurrencyCode,
        khrPerUsdRate: Double,
        formatOptions: CurrencyFormatOptions = CurrencyFormatOptions()
    ): ConversionResult {
        val safeRate = normalizeRate(khrPerUsdRate)
        val rateDecimal = BigDecimal.valueOf(safeRate)
        val usdDecimals = formatOptions.usdDecimalPlaces.coerceIn(0, 4)

        val rawConverted = when {
            from == to -> amount
            from == CurrencyCode.USD && to == CurrencyCode.KHR -> {
                amount.multiply(rateDecimal, MathContext.DECIMAL128)
            }
            else -> {
                amount.divide(rateDecimal, MathContext.DECIMAL128)
            }
        }

        val roundedTarget = when (to) {
            CurrencyCode.KHR -> applyKhrRounding(rawConverted, formatOptions.khrRoundingRule)
            CurrencyCode.USD -> rawConverted.setScale(usdDecimals, RoundingMode.HALF_UP)
        }

        val sourceRounded = when (from) {
            CurrencyCode.KHR -> amount.setScale(0, RoundingMode.HALF_UP)
            CurrencyCode.USD -> amount.setScale(usdDecimals, RoundingMode.HALF_UP)
        }

        return ConversionResult(
            sourceAmount = amount,
            sourceCurrency = from,
            targetCurrency = to,
            rawConvertedAmount = rawConverted,
            roundedTargetAmount = roundedTarget,
            formattedSource = format(sourceRounded, from, formatOptions),
            formattedTarget = format(roundedTarget, to, formatOptions),
            appliedRateLabel = formatRatePair(safeRate, formatOptions),
            inverseRateLabel = formatInverseRatePair(safeRate, formatOptions)
        )
    }

    fun convert(
        amount: Double,
        from: CurrencyCode,
        to: CurrencyCode,
        khrPerUsdRate: Double,
        formatOptions: CurrencyFormatOptions = CurrencyFormatOptions()
    ): ConversionResult {
        val safeAmount = if (amount.isFinite()) BigDecimal.valueOf(amount) else BigDecimal.ZERO
        return convert(safeAmount, from, to, khrPerUsdRate, formatOptions)
    }

    fun convertMinorUnits(
        amountMinor: Long,
        from: CurrencyCode,
        to: CurrencyCode,
        khrPerUsdRate: Double,
        roundingRule: KhrRoundingRule = KhrRoundingRule.EXACT
    ): Long {
        if (from == to) return amountMinor
        val safeRate = BigDecimal.valueOf(normalizeRate(khrPerUsdRate))
        val converted = when {
            from == CurrencyCode.USD && to == CurrencyCode.KHR -> {
                val dollars = BigDecimal.valueOf(amountMinor).divide(BigDecimal(100), MathContext.DECIMAL128)
                applyKhrRounding(dollars.multiply(safeRate, MathContext.DECIMAL128), roundingRule)
            }
            from == CurrencyCode.KHR && to == CurrencyCode.USD -> {
                val dollars = BigDecimal.valueOf(amountMinor).divide(safeRate, MathContext.DECIMAL128)
                dollars.multiply(BigDecimal(100), MathContext.DECIMAL128).setScale(0, RoundingMode.HALF_UP)
            }
            else -> BigDecimal.valueOf(amountMinor)
        }
        return when {
            converted.compareTo(BigDecimal.valueOf(Long.MAX_VALUE)) > 0 -> Long.MAX_VALUE
            converted.compareTo(BigDecimal.valueOf(Long.MIN_VALUE)) < 0 -> Long.MIN_VALUE
            else -> converted.toLong()
        }
    }

    fun applyKhrRounding(value: BigDecimal, rule: KhrRoundingRule): BigDecimal {
        if (rule == KhrRoundingRule.EXACT) {
            return value.setScale(0, RoundingMode.HALF_UP)
        }
        val step = BigDecimal.valueOf(rule.stepRiels.toLong())
        val units = value.divide(step, 0, RoundingMode.HALF_UP)
        return units.multiply(step).setScale(0, RoundingMode.UNNECESSARY)
    }

    fun format(
        amount: BigDecimal,
        currency: CurrencyCode,
        options: CurrencyFormatOptions = CurrencyFormatOptions()
    ): String {
        val isNegative = amount.signum() < 0
        val isPositive = amount.signum() > 0
        val absValue = amount.abs()

        val scaled = when (currency) {
            CurrencyCode.USD -> absValue.setScale(options.usdDecimalPlaces.coerceIn(0, 4), RoundingMode.HALF_UP)
            CurrencyCode.KHR -> applyKhrRounding(absValue, options.khrRoundingRule)
        }

        val plain = scaled.toPlainString()
        val parts = plain.split(".")
        val rawInt = parts[0]
        val rawFrac = parts.getOrNull(1).orEmpty()

        val groupedInt = if (options.groupingEnabled && rawInt.length > 3) {
            buildString(rawInt.length + rawInt.length / 3) {
                for (i in rawInt.indices) {
                    if (i > 0 && (rawInt.length - i) % 3 == 0) {
                        append(options.thousandsSeparator)
                    }
                    append(rawInt[i])
                }
            }
        } else {
            rawInt
        }

        val numericPart = if (rawFrac.isNotEmpty()) {
            "$groupedInt${options.decimalSeparator}$rawFrac"
        } else {
            groupedInt
        }

        val localizedDigits = if (options.useKhmerDigits) toKhmerDigits(numericPart) else numericPart
        val signPrefix = when {
            isNegative -> "-"
            isPositive && options.showPlusSign -> "+"
            else -> ""
        }

        val label = currencyLabel(currency, options.symbolStyle)
        val position = if (currency == CurrencyCode.USD) {
            options.usdSymbolPosition
        } else {
            options.khrSymbolPosition
        }

        if (label.isEmpty()) return "$signPrefix$localizedDigits"

        val needsSpace = options.symbolStyle != CurrencySymbolStyle.SYMBOL ||
            currency == CurrencyCode.KHR ||
            position == SymbolPosition.TRAILING

        return when (position) {
            SymbolPosition.LEADING -> if (needsSpace) "$signPrefix$label $localizedDigits" else "$signPrefix$label$localizedDigits"
            SymbolPosition.TRAILING -> "$signPrefix$localizedDigits $label"
        }
    }

    fun formatRatePair(
        khrPerUsd: Double,
        options: CurrencyFormatOptions = CurrencyFormatOptions()
    ): String {
        val safe = normalizeRate(khrPerUsd)
        val rateDecimal = BigDecimal.valueOf(safe).setScale(if (safe % 1.0 == 0.0) 0 else 2, RoundingMode.HALF_UP)
        val khrOptions = options.copy(
            khrRoundingRule = KhrRoundingRule.EXACT,
            showPlusSign = false
        )
        val usdLabel = format(BigDecimal.ONE, CurrencyCode.USD, options.copy(usdDecimalPlaces = 0, showPlusSign = false))
        val khrFormatted = formatPlainNumber(rateDecimal, khrOptions)
        val symbol = currencyLabel(CurrencyCode.KHR, options.symbolStyle).ifEmpty { CurrencyCode.KHR.symbol }
        return "$usdLabel = $khrFormatted $symbol"
    }

    fun formatInverseRatePair(
        khrPerUsd: Double,
        options: CurrencyFormatOptions = CurrencyFormatOptions()
    ): String {
        val safe = normalizeRate(khrPerUsd)
        val thousandRiels = BigDecimal.valueOf(1000)
        val usdValue = thousandRiels.divide(BigDecimal.valueOf(safe), 4, RoundingMode.HALF_UP)
        val khrText = format(thousandRiels, CurrencyCode.KHR, options.copy(khrRoundingRule = KhrRoundingRule.EXACT, showPlusSign = false))
        val usdText = format(usdValue, CurrencyCode.USD, options.copy(usdDecimalPlaces = maxOf(options.usdDecimalPlaces, 2), showPlusSign = false))
        return "$khrText = $usdText"
    }

    fun quickReferenceTable(
        fromCurrency: CurrencyCode,
        khrPerUsdRate: Double,
        options: CurrencyFormatOptions = CurrencyFormatOptions()
    ): List<QuickConversionRow> {
        val toCurrency = if (fromCurrency == CurrencyCode.USD) CurrencyCode.KHR else CurrencyCode.USD
        val amounts = if (fromCurrency == CurrencyCode.USD) USD_QUICK_AMOUNTS else KHR_QUICK_AMOUNTS
        return amounts.map { amount ->
            val res = convert(
                amount = BigDecimal.valueOf(amount.toLong()),
                from = fromCurrency,
                to = toCurrency,
                khrPerUsdRate = khrPerUsdRate,
                formatOptions = options
            )
            QuickConversionRow(
                sourceFormatted = res.formattedSource,
                targetFormatted = res.formattedTarget,
                rawSourceAmount = amount.toString()
            )
        }
    }

    private fun currencyLabel(currency: CurrencyCode, style: CurrencySymbolStyle): String {
        return when (style) {
            CurrencySymbolStyle.SYMBOL -> currency.symbol
            CurrencySymbolStyle.ISO_CODE -> currency.name
            CurrencySymbolStyle.KHMER_LABEL -> if (currency == CurrencyCode.USD) "ដុល្លារ" else "រៀល"
            CurrencySymbolStyle.NONE -> ""
        }
    }

    private fun formatPlainNumber(value: BigDecimal, options: CurrencyFormatOptions): String {
        val stripped = value.stripTrailingZeros().let {
            if (it.scale() < 0) it.setScale(0, RoundingMode.UNNECESSARY) else it
        }
        val parts = stripped.toPlainString().split(".")
        val rawInt = parts[0]
        val rawFrac = parts.getOrNull(1).orEmpty()
        val groupedInt = if (options.groupingEnabled && rawInt.length > 3) {
            buildString(rawInt.length + rawInt.length / 3) {
                for (i in rawInt.indices) {
                    if (i > 0 && (rawInt.length - i) % 3 == 0) {
                        append(options.thousandsSeparator)
                    }
                    append(rawInt[i])
                }
            }
        } else rawInt
        val joined = if (rawFrac.isNotEmpty()) "$groupedInt${options.decimalSeparator}$rawFrac" else groupedInt
        return if (options.useKhmerDigits) toKhmerDigits(joined) else joined
    }
}
