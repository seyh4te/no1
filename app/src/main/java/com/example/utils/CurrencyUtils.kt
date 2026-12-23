package com.example.utils

import com.example.data.entity.TransactionEntity
import com.example.domain.model.CurrencyBreakdownTotals
import com.example.domain.model.CurrencyCode
import com.example.domain.model.MoneyAmount
import com.example.domain.model.TransactionType
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object CurrencyUtils {

    private val usdSymbols = DecimalFormatSymbols(Locale.US)
    private val usdMoneyFormatter = ThreadLocal.withInitial { DecimalFormat("#,##0.00", usdSymbols) }
    private val khrMoneyFormatter = ThreadLocal.withInitial { DecimalFormat("#,##0", usdSymbols) }
    private val exchangeRateFormatter = ThreadLocal.withInitial { DecimalFormat("#,##0.##", usdSymbols) }

    private fun safeAdd(a: Long, b: Long): Long {
        if (b > 0L && a > Long.MAX_VALUE - b) return Long.MAX_VALUE
        if (b < 0L && a < Long.MIN_VALUE - b) return Long.MIN_VALUE
        return a + b
    }

    /**
     * Parses user-entered amount string into integer minor units:
     * - USD: cents (e.g., "12.50" -> 1250L)
     * - KHR: whole riels (e.g., "15000" -> 15000L)
     * Returns null if invalid or <= 0.
     */
    fun parseAmountToMinor(raw: String, currency: CurrencyCode): Long? {
        val cleaned = raw.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return when (currency) {
            CurrencyCode.USD -> {
                val regex = Regex("^\\d+(\\.\\d{1,2})?$")
                if (!regex.matches(cleaned)) return null
                val parts = cleaned.split(".")
                val whole = parts[0].toLongOrNull() ?: return null
                val cents = if (parts.size == 2) {
                    parts[1].padEnd(2, '0').toLongOrNull() ?: return null
                } else {
                    0L
                }
                if (whole > (Long.MAX_VALUE - cents) / 100L) return null
                val total = whole * 100L + cents
                if (total > 0L) total else null
            }
            CurrencyCode.KHR -> {
                val regex = Regex("^\\d+$")
                if (!regex.matches(cleaned)) return null
                val value = cleaned.toLongOrNull() ?: return null
                if (value > 0L) value else null
            }
        }
    }

    fun minorToEditableString(amountMinor: Long, currency: CurrencyCode): String {
        return when (currency) {
            CurrencyCode.USD -> {
                val whole = amountMinor / 100L
                val cents = abs(amountMinor % 100L)
                if (cents == 0L) whole.toString()
                else "$whole.${cents.toString().padStart(2, '0')}"
            }
            CurrencyCode.KHR -> amountMinor.toString()
        }
    }

    /**
     * Sanitizes incremental text input for monetary fields:
     * - USD: digits, at most one '.', and at most 2 decimal places (prefixes "0" if starting with '.').
     * - KHR: digits only.
     */
    fun sanitizeAmountInput(raw: String, currency: CurrencyCode): String {
        if (currency == CurrencyCode.KHR) {
            return raw.substringBefore('.').filter { it.isDigit() }
        }
        val sb = StringBuilder()
        var dotSeen = false
        var decimalsAfterDot = 0
        for (ch in raw) {
            when {
                ch.isDigit() -> {
                    if (dotSeen) {
                        if (decimalsAfterDot < 2) {
                            sb.append(ch)
                            decimalsAfterDot++
                        }
                    } else {
                        sb.append(ch)
                    }
                }
                ch == '.' && !dotSeen -> {
                    if (sb.isEmpty()) {
                        sb.append('0')
                    }
                    sb.append('.')
                    dotSeen = true
                }
            }
        }
        return sb.toString()
    }

    /**
     * Adjusts an existing input string cleanly when the user switches currency pills
     * (e.g. "100.50" USD -> "100" KHR) so stale decimal characters never block saving.
     */
    fun convertInputOnCurrencySwitch(raw: String, targetCurrency: CurrencyCode): String {
        if (raw.isBlank()) return ""
        return when (targetCurrency) {
            CurrencyCode.KHR -> raw.substringBefore('.').filter { it.isDigit() }
            CurrencyCode.USD -> sanitizeAmountInput(raw, CurrencyCode.USD)
        }
    }

    /**
     * Sanitizes decimal rate inputs such as the KHR-per-USD exchange rate (at most one decimal point).
     */
    fun sanitizeDecimalInput(raw: String): String {
        val sb = StringBuilder()
        var dotSeen = false
        for (ch in raw) {
            when {
                ch.isDigit() -> sb.append(ch)
                ch == '.' && !dotSeen -> {
                    if (sb.isEmpty()) {
                        sb.append('0')
                    }
                    sb.append('.')
                    dotSeen = true
                }
            }
        }
        return sb.toString()
    }

    fun formatMoney(amountMinor: Long, currency: CurrencyCode, showPlusSign: Boolean = false): String {
        val sign = when {
            amountMinor < 0L -> "-"
            showPlusSign && amountMinor > 0L -> "+"
            else -> ""
        }
        val absMinor = abs(amountMinor)
        return when (currency) {
            CurrencyCode.USD -> {
                val dollars = absMinor / 100.0
                val formatted = usdMoneyFormatter.get()!!.format(dollars)
                "$sign$$formatted"
            }
            CurrencyCode.KHR -> {
                val formatted = khrMoneyFormatter.get()!!.format(absMinor)
                "$sign$formatted ៛"
            }
        }
    }

    fun formatCompact(amountMinor: Long, currency: CurrencyCode): String {
        val absMinor = abs(amountMinor)
        val sign = if (amountMinor < 0L) "-" else ""
        return when (currency) {
            CurrencyCode.USD -> {
                val value = absMinor / 100.0
                when {
                    value >= 1_000_000 -> "$sign$${String.format(Locale.US, "%.1fM", value / 1_000_000)}"
                    value >= 1_000 -> "$sign$${String.format(Locale.US, "%.1fK", value / 1_000)}"
                    else -> "$sign$${String.format(Locale.US, "%.0f", value)}"
                }
            }
            CurrencyCode.KHR -> {
                val value = absMinor.toDouble()
                when {
                    value >= 1_000_000 -> "$sign${String.format(Locale.US, "%.1fM", value / 1_000_000)} ៛"
                    value >= 1_000 -> "$sign${String.format(Locale.US, "%.0fK", value / 1_000)} ៛"
                    else -> "$sign${absMinor} ៛"
                }
            }
        }
    }

    fun convertMinor(
        amountMinor: Long,
        from: CurrencyCode,
        to: CurrencyCode,
        khrPerUsdRate: Double
    ): Long {
        if (from == to) return amountMinor
        val safeRate = if (khrPerUsdRate > 0.0) khrPerUsdRate else 4100.0
        return when {
            from == CurrencyCode.USD && to == CurrencyCode.KHR -> {
                val usd = amountMinor / 100.0
                (usd * safeRate).roundToLong()
            }
            from == CurrencyCode.KHR && to == CurrencyCode.USD -> {
                val usd = amountMinor / safeRate
                (usd * 100.0).roundToLong()
            }
            else -> amountMinor
        }
    }

    fun computeTotals(
        transactions: List<TransactionEntity>,
        preferredCurrency: CurrencyCode,
        khrPerUsdRate: Double,
        combineWithRate: Boolean
    ): CurrencyBreakdownTotals {
        var usdIncome = 0L
        var usdExpense = 0L
        var khrIncome = 0L
        var khrExpense = 0L

        for (tx in transactions) {
            val currency = runCatching { CurrencyCode.valueOf(tx.currencyCode) }
                .getOrDefault(CurrencyCode.USD)
            val isIncome = tx.type == TransactionType.INCOME.name
            when (currency) {
                CurrencyCode.USD -> {
                    if (isIncome) usdIncome = safeAdd(usdIncome, tx.amountMinor)
                    else usdExpense = safeAdd(usdExpense, tx.amountMinor)
                }
                CurrencyCode.KHR -> {
                    if (isIncome) khrIncome = safeAdd(khrIncome, tx.amountMinor)
                    else khrExpense = safeAdd(khrExpense, tx.amountMinor)
                }
            }
        }

        val canCombine = combineWithRate && khrPerUsdRate > 0.0
        val combinedIncome = if (canCombine) {
            safeAdd(
                convertMinor(usdIncome, CurrencyCode.USD, preferredCurrency, khrPerUsdRate),
                convertMinor(khrIncome, CurrencyCode.KHR, preferredCurrency, khrPerUsdRate)
            )
        } else null

        val combinedExpense = if (canCombine) {
            safeAdd(
                convertMinor(usdExpense, CurrencyCode.USD, preferredCurrency, khrPerUsdRate),
                convertMinor(khrExpense, CurrencyCode.KHR, preferredCurrency, khrPerUsdRate)
            )
        } else null

        return CurrencyBreakdownTotals(
            usdIncomeMinor = usdIncome,
            usdExpenseMinor = usdExpense,
            khrIncomeMinor = khrIncome,
            khrExpenseMinor = khrExpense,
            combinedIncomeMinor = combinedIncome,
            combinedExpenseMinor = combinedExpense,
            combinedCurrency = if (canCombine) preferredCurrency else null
        )
    }

    fun formatExchangeRate(rate: Double): String {
        return exchangeRateFormatter.get()!!.format(rate)
    }

    fun formatExchangeRateLabel(khrPerUsdRate: Double): String {
        return "1 USD = ${formatExchangeRate(khrPerUsdRate)} ៛"
    }

    fun validateExchangeRate(raw: String): Double? {
        val parsed = raw.trim().replace(",", "").toDoubleOrNull() ?: return null
        return if (parsed > 0.0 && parsed.isFinite()) parsed else null
    }

    fun formatMoneyAmount(amount: MoneyAmount, showPlusSign: Boolean = false): String {
        return formatMoney(amount.minorUnits, amount.currency, showPlusSign)
    }
}
