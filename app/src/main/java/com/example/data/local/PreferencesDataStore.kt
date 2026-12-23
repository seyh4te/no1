package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppLanguage
import com.example.domain.model.CurrencyCode
import com.example.domain.model.CurrencyFormatOptions
import com.example.domain.model.CurrencySymbolStyle
import com.example.domain.model.KhrRoundingRule
import com.example.domain.model.SymbolPosition
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.myMoneyDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "my_money_preferences"
)

class PreferencesDataStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val PREFERRED_CURRENCY = stringPreferencesKey("preferred_currency")
        val KHR_PER_USD_RATE = doublePreferencesKey("khr_per_usd_rate")
        val COMBINE_CURRENCIES = booleanPreferencesKey("combine_currencies_with_rate")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val BUDGET_NOTIFICATIONS_ENABLED = booleanPreferencesKey("budget_notifications_enabled")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val EXCHANGE_RATE_UPDATED_AT = androidx.datastore.preferences.core.longPreferencesKey("exchange_rate_updated_at_millis")
        val EXCHANGE_RATE_SOURCE = stringPreferencesKey("exchange_rate_source")
        val AUTO_SYNC_EXCHANGE_RATE = booleanPreferencesKey("auto_sync_exchange_rate")
        val CONVERTER_SYMBOL_STYLE = stringPreferencesKey("converter_symbol_style")
        val CONVERTER_SYMBOL_POSITION = stringPreferencesKey("converter_symbol_position")
        val CONVERTER_USD_DECIMALS = intPreferencesKey("converter_usd_decimals")
        val CONVERTER_KHR_ROUNDING = stringPreferencesKey("converter_khr_rounding")
        val CONVERTER_GROUPING = booleanPreferencesKey("converter_grouping_enabled")
        val CONVERTER_KHMER_DIGITS = booleanPreferencesKey("converter_khmer_digits")
        val CONVERTER_SHOW_PLUS = booleanPreferencesKey("converter_show_plus_sign")
    }

    val preferencesFlow: Flow<UserPreferences> = context.myMoneyDataStore.data.map { prefs ->
        val symbolStyle = prefs[Keys.CONVERTER_SYMBOL_STYLE]?.let {
            runCatching { CurrencySymbolStyle.valueOf(it) }.getOrNull()
        } ?: CurrencySymbolStyle.SYMBOL
        val storedPos = prefs[Keys.CONVERTER_SYMBOL_POSITION]?.let {
            runCatching { SymbolPosition.valueOf(it) }.getOrNull()
        }
        val usdPos = storedPos ?: SymbolPosition.LEADING
        val khrPos = storedPos ?: SymbolPosition.TRAILING
        val khrRounding = prefs[Keys.CONVERTER_KHR_ROUNDING]?.let {
            runCatching { KhrRoundingRule.valueOf(it) }.getOrNull()
        } ?: KhrRoundingRule.EXACT
        val formatOptions = CurrencyFormatOptions(
            symbolStyle = symbolStyle,
            usdSymbolPosition = usdPos,
            khrSymbolPosition = khrPos,
            usdDecimalPlaces = (prefs[Keys.CONVERTER_USD_DECIMALS] ?: 2).coerceIn(0, 4),
            khrRoundingRule = khrRounding,
            groupingEnabled = prefs[Keys.CONVERTER_GROUPING] ?: true,
            showPlusSign = prefs[Keys.CONVERTER_SHOW_PLUS] ?: false,
            useKhmerDigits = prefs[Keys.CONVERTER_KHMER_DIGITS] ?: false
        )

        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.DARK,
            language = prefs[Keys.LANGUAGE]?.let {
                runCatching { AppLanguage.valueOf(it) }.getOrNull()
            } ?: AppLanguage.SYSTEM,
            preferredCurrency = prefs[Keys.PREFERRED_CURRENCY]?.let {
                runCatching { CurrencyCode.valueOf(it) }.getOrNull()
            } ?: CurrencyCode.USD,
            khrPerUsdRate = prefs[Keys.KHR_PER_USD_RATE]?.takeIf { it > 0.0 && it.isFinite() } ?: 4100.0,
            combineCurrenciesWithRate = prefs[Keys.COMBINE_CURRENCIES] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            budgetNotificationsEnabled = prefs[Keys.BUDGET_NOTIFICATIONS_ENABLED] ?: true,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false,
            exchangeRateUpdatedAtMillis = prefs[Keys.EXCHANGE_RATE_UPDATED_AT] ?: 0L,
            exchangeRateSource = prefs[Keys.EXCHANGE_RATE_SOURCE] ?: "DEFAULT",
            autoSyncExchangeRate = prefs[Keys.AUTO_SYNC_EXCHANGE_RATE] ?: true,
            converterFormatOptions = formatOptions
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.myMoneyDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.myMoneyDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setPreferredCurrency(currency: CurrencyCode) {
        context.myMoneyDataStore.edit { it[Keys.PREFERRED_CURRENCY] = currency.name }
    }

    suspend fun setExchangeRate(khrPerUsd: Double) {
        if (khrPerUsd > 0.0 && khrPerUsd.isFinite()) {
            context.myMoneyDataStore.edit {
                it[Keys.KHR_PER_USD_RATE] = khrPerUsd
                it[Keys.EXCHANGE_RATE_SOURCE] = "MANUAL"
                it[Keys.EXCHANGE_RATE_UPDATED_AT] = System.currentTimeMillis()
            }
        }
    }

    suspend fun saveLiveExchangeRate(
        khrPerUsd: Double,
        updatedAtMillis: Long,
        sourceName: String
    ) {
        if (khrPerUsd > 0.0 && khrPerUsd.isFinite()) {
            context.myMoneyDataStore.edit {
                it[Keys.KHR_PER_USD_RATE] = khrPerUsd
                it[Keys.EXCHANGE_RATE_SOURCE] = sourceName
                it[Keys.EXCHANGE_RATE_UPDATED_AT] = updatedAtMillis
            }
        }
    }

    suspend fun setAutoSyncExchangeRate(enabled: Boolean) {
        context.myMoneyDataStore.edit { it[Keys.AUTO_SYNC_EXCHANGE_RATE] = enabled }
    }

    suspend fun setCombineCurrencies(enabled: Boolean) {
        context.myMoneyDataStore.edit { it[Keys.COMBINE_CURRENCIES] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.myMoneyDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setBudgetNotificationsEnabled(enabled: Boolean) {
        context.myMoneyDataStore.edit { it[Keys.BUDGET_NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.myMoneyDataStore.edit { it[Keys.BIOMETRIC_LOCK_ENABLED] = enabled }
    }

    suspend fun saveConverterFormatOptions(options: CurrencyFormatOptions) {
        context.myMoneyDataStore.edit {
            it[Keys.CONVERTER_SYMBOL_STYLE] = options.symbolStyle.name
            it[Keys.CONVERTER_SYMBOL_POSITION] = options.khrSymbolPosition.name
            it[Keys.CONVERTER_USD_DECIMALS] = options.usdDecimalPlaces.coerceIn(0, 4)
            it[Keys.CONVERTER_KHR_ROUNDING] = options.khrRoundingRule.name
            it[Keys.CONVERTER_GROUPING] = options.groupingEnabled
            it[Keys.CONVERTER_KHMER_DIGITS] = options.useKhmerDigits
            it[Keys.CONVERTER_SHOW_PLUS] = options.showPlusSign
        }
    }
}
