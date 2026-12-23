package com.example.domain.model

import java.math.BigDecimal

enum class ExchangeRateSource {
    LIVE_API,
    CACHED,
    MANUAL,
    DEFAULT
}

enum class CurrencySymbolStyle {
    SYMBOL,
    ISO_CODE,
    KHMER_LABEL,
    NONE
}

enum class SymbolPosition {
    LEADING,
    TRAILING
}

enum class KhrRoundingRule(val stepRiels: Int) {
    EXACT(1),
    NEAREST_100(100),
    NEAREST_500(500),
    NEAREST_1000(1000)
}

data class CurrencyFormatOptions(
    val symbolStyle: CurrencySymbolStyle = CurrencySymbolStyle.SYMBOL,
    val usdSymbolPosition: SymbolPosition = SymbolPosition.LEADING,
    val khrSymbolPosition: SymbolPosition = SymbolPosition.TRAILING,
    val usdDecimalPlaces: Int = 2,
    val khrRoundingRule: KhrRoundingRule = KhrRoundingRule.EXACT,
    val groupingEnabled: Boolean = true,
    val showPlusSign: Boolean = false,
    val useKhmerDigits: Boolean = false,
    val thousandsSeparator: Char = ',',
    val decimalSeparator: Char = '.'
)

data class ExchangeRateQuote(
    val khrPerUsd: Double = 4100.0,
    val source: ExchangeRateSource = ExchangeRateSource.DEFAULT,
    val providerName: String = "",
    val fetchedAtMillis: Long = 0L,
    val isStale: Boolean = true
) {
    val usdPerKhr: Double
        get() = if (khrPerUsd > 0.0 && khrPerUsd.isFinite()) 1.0 / khrPerUsd else 0.0
}

data class ConversionResult(
    val sourceAmount: BigDecimal,
    val sourceCurrency: CurrencyCode,
    val targetCurrency: CurrencyCode,
    val rawConvertedAmount: BigDecimal,
    val roundedTargetAmount: BigDecimal,
    val formattedSource: String,
    val formattedTarget: String,
    val appliedRateLabel: String,
    val inverseRateLabel: String
)

data class QuickConversionRow(
    val sourceFormatted: String,
    val targetFormatted: String,
    val rawSourceAmount: String
)
