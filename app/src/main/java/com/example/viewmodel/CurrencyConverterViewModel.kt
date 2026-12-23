package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PreferencesDataStore
import com.example.data.repository.ExchangeRateRepository
import com.example.domain.model.ConversionResult
import com.example.domain.model.CurrencyCode
import com.example.domain.model.CurrencyFormatOptions
import com.example.domain.model.CurrencySymbolStyle
import com.example.domain.model.ExchangeRateQuote
import com.example.domain.model.ExchangeRateSource
import com.example.domain.model.KhrRoundingRule
import com.example.domain.model.QuickConversionRow
import com.example.domain.model.SymbolPosition
import com.example.utils.CurrencyConverter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.math.BigDecimal

data class CurrencyConverterUiState(
    val amountInput: String = "10",
    val fromCurrency: CurrencyCode = CurrencyCode.USD,
    val toCurrency: CurrencyCode = CurrencyCode.KHR,
    val quote: ExchangeRateQuote = ExchangeRateQuote(),
    val formatOptions: CurrencyFormatOptions = CurrencyFormatOptions(),
    val result: ConversionResult? = null,
    val quickTable: List<QuickConversionRow> = emptyList(),
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val manualRateInput: String = "4100",
    val manualRateError: Boolean = false,
    val autoSyncEnabled: Boolean = true,
    val lastRefreshSucceeded: Boolean = false
)

class CurrencyConverterViewModel(
    private val preferencesDataStore: PreferencesDataStore,
    private val exchangeRateRepository: ExchangeRateRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        recompute(CurrencyConverterUiState())
    )
    val uiState: StateFlow<CurrencyConverterUiState> = _uiState.asStateFlow()

    private var didInitializeCurrency = false
    private var didUserEditFormatOptions = false
    private var didAttemptAutoRefresh = false
    private var lastLiveSourceTimestamp = 0L
    private val formatSaveMutex = Mutex()

    init {
        viewModelScope.launch {
            preferencesDataStore.preferencesFlow.collect { prefs ->
                val isInitial = !didInitializeCurrency
                if (isInitial) {
                    didInitializeCurrency = true
                }
                val cachedQuote = exchangeRateRepository.buildQuoteFromPreferences(
                    khrPerUsdRate = prefs.khrPerUsdRate,
                    updatedAtMillis = prefs.exchangeRateUpdatedAtMillis,
                    storedSource = prefs.exchangeRateSource
                )
                val resolvedQuote = if (
                    cachedQuote.source == ExchangeRateSource.CACHED &&
                    lastLiveSourceTimestamp > 0L &&
                    cachedQuote.fetchedAtMillis == lastLiveSourceTimestamp
                ) {
                    cachedQuote.copy(source = ExchangeRateSource.LIVE_API, isStale = false)
                } else {
                    cachedQuote
                }

                _uiState.update { current ->
                    val fromCurrency = if (isInitial) prefs.preferredCurrency else current.fromCurrency
                    val toCurrency = oppositeOf(fromCurrency)
                    val amountInput = if (isInitial && fromCurrency == CurrencyCode.KHR && current.amountInput == "10") {
                        "41000"
                    } else {
                        current.amountInput
                    }
                    val rateFormatted = if (resolvedQuote.khrPerUsd % 1.0 == 0.0) {
                        resolvedQuote.khrPerUsd.toLong().toString()
                    } else {
                        String.format(java.util.Locale.US, "%.2f", resolvedQuote.khrPerUsd)
                    }
                    val formatOptions = if (isInitial && !didUserEditFormatOptions) {
                        prefs.converterFormatOptions
                    } else {
                        current.formatOptions
                    }
                    recompute(
                        current.copy(
                            amountInput = amountInput,
                            fromCurrency = fromCurrency,
                            toCurrency = toCurrency,
                            quote = resolvedQuote,
                            formatOptions = formatOptions,
                            autoSyncEnabled = prefs.autoSyncExchangeRate,
                            manualRateInput = if (isInitial || !current.manualRateError) rateFormatted else current.manualRateInput
                        )
                    )
                }

                if (!didAttemptAutoRefresh) {
                    didAttemptAutoRefresh = true
                    if (prefs.autoSyncExchangeRate &&
                        resolvedQuote.source != ExchangeRateSource.MANUAL &&
                        resolvedQuote.isStale
                    ) {
                        refreshLiveRate()
                    }
                }
            }
        }
    }

    fun onAmountChange(raw: String) {
        val current = _uiState.value
        val sanitized = CurrencyConverter.sanitizeInput(
            raw = raw,
            currency = current.fromCurrency,
            maxUsdDecimals = current.formatOptions.usdDecimalPlaces
        )
        _uiState.update { recompute(it.copy(amountInput = sanitized)) }
    }

    fun onQuickAmountSelected(rawAmount: String) {
        onAmountChange(rawAmount)
    }

    fun onSelectFromCurrency(currency: CurrencyCode) {
        _uiState.update { current ->
            if (current.fromCurrency == currency) return@update current
            val sanitized = CurrencyConverter.sanitizeInput(
                raw = current.amountInput,
                currency = currency,
                maxUsdDecimals = current.formatOptions.usdDecimalPlaces
            )
            recompute(
                current.copy(
                    fromCurrency = currency,
                    toCurrency = oppositeOf(currency),
                    amountInput = sanitized
                )
            )
        }
    }

    fun onSwapCurrencies() {
        _uiState.update { current ->
            val nextFrom = current.toCurrency
            val nextTo = current.fromCurrency
            val nextInput = current.result?.roundedTargetAmount
                ?.takeIf { it.compareTo(BigDecimal.ZERO) > 0 }
                ?.let { target ->
                    CurrencyConverter.sanitizeInput(
                        raw = target.toPlainString(),
                        currency = nextFrom,
                        maxUsdDecimals = current.formatOptions.usdDecimalPlaces
                    )
                } ?: CurrencyConverter.sanitizeInput(
                raw = current.amountInput,
                currency = nextFrom,
                maxUsdDecimals = current.formatOptions.usdDecimalPlaces
            )

            recompute(
                current.copy(
                    fromCurrency = nextFrom,
                    toCurrency = nextTo,
                    amountInput = nextInput
                )
            )
        }
    }

    fun refreshLiveRate() {
        didAttemptAutoRefresh = true
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null, lastRefreshSucceeded = false) }
            val result = exchangeRateRepository.refreshLiveRate()
            result.fold(
                onSuccess = { quote ->
                    lastLiveSourceTimestamp = quote.fetchedAtMillis
                    val formattedRate = if (quote.khrPerUsd % 1.0 == 0.0) {
                        quote.khrPerUsd.toLong().toString()
                    } else {
                        String.format(java.util.Locale.US, "%.2f", quote.khrPerUsd)
                    }
                    _uiState.update { current ->
                        recompute(
                            current.copy(
                                quote = quote,
                                manualRateInput = formattedRate,
                                manualRateError = false,
                                isRefreshing = false,
                                errorMessage = null,
                                lastRefreshSucceeded = true
                            )
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { current ->
                        current.copy(
                            isRefreshing = false,
                            errorMessage = err.localizedMessage?.takeIf { it.isNotBlank() } ?: "OFFLINE_FALLBACK",
                            lastRefreshSucceeded = false
                        )
                    }
                }
            )
        }
    }

    fun onManualRateInputChange(raw: String) {
        _uiState.update {
            it.copy(
                manualRateInput = CurrencyConverter.sanitizeInput(raw, CurrencyCode.USD, maxUsdDecimals = 4),
                manualRateError = false
            )
        }
    }

    fun applyManualRate(): Boolean {
        val raw = _uiState.value.manualRateInput
        val parsed = raw.trim().toDoubleOrNull()
        if (parsed == null || !CurrencyConverter.isValidRate(parsed)) {
            _uiState.update { it.copy(manualRateError = true) }
            return false
        }
        viewModelScope.launch {
            preferencesDataStore.setExchangeRate(parsed)
        }
        lastLiveSourceTimestamp = 0L
        _uiState.update { current ->
            recompute(
                current.copy(
                    quote = ExchangeRateQuote(
                        khrPerUsd = parsed,
                        source = ExchangeRateSource.MANUAL,
                        providerName = "",
                        fetchedAtMillis = System.currentTimeMillis(),
                        isStale = false
                    ),
                    manualRateError = false,
                    errorMessage = null
                )
            )
        }
        return true
    }

    fun setAutoSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesDataStore.setAutoSyncExchangeRate(enabled)
        }
        _uiState.update { it.copy(autoSyncEnabled = enabled) }
        if (enabled && _uiState.value.quote.isStale) {
            refreshLiveRate()
        }
    }

    fun setSymbolStyle(style: CurrencySymbolStyle) {
        updateFormatOptions { it.copy(symbolStyle = style) }
    }

    fun setSymbolPosition(position: SymbolPosition) {
        updateFormatOptions {
            it.copy(
                usdSymbolPosition = position,
                khrSymbolPosition = position
            )
        }
    }

    fun setKhrRoundingRule(rule: KhrRoundingRule) {
        updateFormatOptions { it.copy(khrRoundingRule = rule) }
    }

    fun setUsdDecimalPlaces(places: Int) {
        didUserEditFormatOptions = true
        val clamped = places.coerceIn(0, 4)
        _uiState.update { current ->
            val nextOptions = current.formatOptions.copy(usdDecimalPlaces = clamped)
            val nextInput = if (current.fromCurrency == CurrencyCode.USD) {
                CurrencyConverter.sanitizeInput(current.amountInput, CurrencyCode.USD, maxUsdDecimals = clamped)
            } else {
                current.amountInput
            }
            recompute(current.copy(formatOptions = nextOptions, amountInput = nextInput))
        }
        persistLatestFormatOptions()
    }

    fun setGroupingEnabled(enabled: Boolean) {
        updateFormatOptions { it.copy(groupingEnabled = enabled) }
    }

    fun setUseKhmerDigits(enabled: Boolean) {
        updateFormatOptions { it.copy(useKhmerDigits = enabled) }
    }

    fun setShowPlusSign(enabled: Boolean) {
        updateFormatOptions { it.copy(showPlusSign = enabled) }
    }

    fun setSeparators(thousands: Char, decimal: Char) {
        if (thousands == decimal) return
        updateFormatOptions { it.copy(thousandsSeparator = thousands, decimalSeparator = decimal) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun consumeRefreshSuccess() {
        _uiState.update { it.copy(lastRefreshSucceeded = false) }
    }

    private fun updateFormatOptions(transform: (CurrencyFormatOptions) -> CurrencyFormatOptions) {
        didUserEditFormatOptions = true
        _uiState.update { current ->
            val next = transform(current.formatOptions)
            recompute(current.copy(formatOptions = next))
        }
        persistLatestFormatOptions()
    }

    private fun persistLatestFormatOptions() {
        viewModelScope.launch {
            formatSaveMutex.withLock {
                preferencesDataStore.saveConverterFormatOptions(_uiState.value.formatOptions)
            }
        }
    }

    private fun recompute(state: CurrencyConverterUiState): CurrencyConverterUiState {
        val parsed = CurrencyConverter.parseInput(state.amountInput, state.fromCurrency)
        val result = parsed?.let {
            CurrencyConverter.convert(
                amount = it,
                from = state.fromCurrency,
                to = state.toCurrency,
                khrPerUsdRate = state.quote.khrPerUsd,
                formatOptions = state.formatOptions
            )
        }
        val table = CurrencyConverter.quickReferenceTable(
            fromCurrency = state.fromCurrency,
            khrPerUsdRate = state.quote.khrPerUsd,
            options = state.formatOptions
        )
        return state.copy(result = result, quickTable = table)
    }

    private fun oppositeOf(currency: CurrencyCode): CurrencyCode {
        return if (currency == CurrencyCode.USD) CurrencyCode.KHR else CurrencyCode.USD
    }
}
