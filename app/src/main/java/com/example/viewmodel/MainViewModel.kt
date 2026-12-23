package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PreferencesDataStore
import com.example.data.repository.MoneyRepository
import com.example.domain.model.AppLanguage
import com.example.domain.model.CurrencyCode
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserPreferences
import com.example.utils.LocaleHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val preferencesDataStore: PreferencesDataStore,
    private val moneyRepository: MoneyRepository
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesDataStore.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferences()
        )

    private val _splashFinished = MutableStateFlow(false)
    val splashFinished: StateFlow<Boolean> = _splashFinished.asStateFlow()

    private val _initialPrefsLoaded = MutableStateFlow(false)
    val initialPrefsLoaded: StateFlow<Boolean> = _initialPrefsLoaded.asStateFlow()

    private val _isBiometricUnlocked = MutableStateFlow(false)
    val isBiometricUnlocked: StateFlow<Boolean> = _isBiometricUnlocked.asStateFlow()

    init {
        viewModelScope.launch {
            moneyRepository.ensureDefaultCategoriesSeeded()
            moneyRepository.ensureDefaultWalletsSeeded()
            moneyRepository.processDueRecurringTransactions()
            val loaded = preferencesDataStore.preferencesFlow.first()
            LocaleHelper.applyLanguage(loaded.language)
            if (!loaded.biometricLockEnabled) {
                _isBiometricUnlocked.value = true
            }
            _initialPrefsLoaded.value = true
            delay(850)
            _splashFinished.value = true
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesDataStore.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferencesDataStore.setLanguage(language)
            LocaleHelper.applyLanguage(language)
        }
    }

    fun setPreferredCurrency(currency: CurrencyCode) {
        viewModelScope.launch { preferencesDataStore.setPreferredCurrency(currency) }
    }

    fun setExchangeRate(rate: Double) {
        viewModelScope.launch { preferencesDataStore.setExchangeRate(rate) }
    }

    fun setCombineCurrencies(enabled: Boolean) {
        viewModelScope.launch { preferencesDataStore.setCombineCurrencies(enabled) }
    }

    fun setBudgetNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesDataStore.setBudgetNotificationsEnabled(enabled) }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesDataStore.setBiometricLockEnabled(enabled)
            _isBiometricUnlocked.value = true
        }
    }

    fun markBiometricUnlocked() {
        _isBiometricUnlocked.value = true
    }

    fun lockIfBiometricEnabled() {
        if (preferences.value.biometricLockEnabled) {
            _isBiometricUnlocked.value = false
        }
    }

    fun completeOnboarding(language: AppLanguage, currency: CurrencyCode) {
        viewModelScope.launch {
            preferencesDataStore.setLanguage(language)
            preferencesDataStore.setPreferredCurrency(currency)
            preferencesDataStore.setOnboardingCompleted(true)
            LocaleHelper.applyLanguage(language)
        }
    }

    fun skipOnboarding() {
        viewModelScope.launch {
            preferencesDataStore.setOnboardingCompleted(true)
        }
    }

    fun replayOnboarding() {
        viewModelScope.launch {
            preferencesDataStore.setOnboardingCompleted(false)
        }
    }
}
