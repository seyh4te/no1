package com.example

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PreferencesDataStore
import com.example.data.repository.ExchangeRateClient
import com.example.data.repository.ExchangeRateRepository
import com.example.data.repository.RemoteExchangeRate
import com.example.domain.model.CurrencyCode
import com.example.domain.model.CurrencyFormatOptions
import com.example.domain.model.CurrencySymbolStyle
import com.example.domain.model.ExchangeRateSource
import com.example.domain.model.KhrRoundingRule
import com.example.domain.model.SymbolPosition
import com.example.viewmodel.CurrencyConverterViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CurrencyConverterViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var prefsDataStore: PreferencesDataStore
    private lateinit var viewModelStore: ViewModelStore

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        prefsDataStore = PreferencesDataStore(context)
        viewModelStore = ViewModelStore()
        runBlocking {
            prefsDataStore.saveConverterFormatOptions(CurrencyFormatOptions())
            prefsDataStore.setAutoSyncExchangeRate(true)
            prefsDataStore.saveLiveExchangeRate(4100.0, updatedAtMillis = 0L, sourceName = "DEFAULT")
        }
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        Dispatchers.resetMain()
    }

    private fun createViewModel(key: String, repo: ExchangeRateRepository): CurrencyConverterViewModel {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CurrencyConverterViewModel(prefsDataStore, repo) as T
            }
        }
        return ViewModelProvider(viewModelStore, factory)[key, CurrencyConverterViewModel::class.java]
    }

    @Test(timeout = 15_000L)
    fun `refreshes live rate and updates conversion output and cache`() = runBlocking {
        val fakeClient = ExchangeRateClient {
            Result.success(
                RemoteExchangeRate(
                    khrPerUsd = 4050.0,
                    providerName = "test-provider",
                    fetchedAtMillis = 1_800_000_000_000L
                )
            )
        }
        val repo = ExchangeRateRepository(
            preferencesDataStore = prefsDataStore,
            client = fakeClient,
            clockMillis = { 1_800_000_005_000L }
        )
        val vm = createViewModel("vm_refresh", repo)
        vm.refreshLiveRate()

        val state = withTimeout(5_000L) {
            vm.uiState.first { it.quote.khrPerUsd == 4050.0 && !it.isRefreshing }
        }
        vm.onAmountChange("10")

        val updated = vm.uiState.value
        assertEquals(4050.0, state.quote.khrPerUsd, 0.0)
        assertEquals(ExchangeRateSource.LIVE_API, state.quote.source)
        assertEquals("40,500 ៛", updated.result?.formattedTarget)
        assertFalse(updated.isRefreshing)
        assertNull(updated.errorMessage)
    }

    @Test(timeout = 15_000L)
    fun `swap currencies and custom formatting rules update output instantaneously`() = runBlocking {
        val fakeClient = ExchangeRateClient {
            Result.success(
                RemoteExchangeRate(
                    khrPerUsd = 4000.0,
                    providerName = "test-provider",
                    fetchedAtMillis = 1_800_000_000_000L
                )
            )
        }
        val repo = ExchangeRateRepository(
            preferencesDataStore = prefsDataStore,
            client = fakeClient,
            clockMillis = { 1_800_000_005_000L }
        )
        val vm = createViewModel("vm_swap", repo)
        vm.refreshLiveRate()
        withTimeout(5_000L) {
            vm.uiState.first { it.quote.khrPerUsd == 4000.0 && !it.isRefreshing }
        }

        vm.onSelectFromCurrency(CurrencyCode.USD)
        vm.onAmountChange("12.34")
        vm.setKhrRoundingRule(KhrRoundingRule.NEAREST_1000)
        assertEquals("49,000 ៛", vm.uiState.value.result?.formattedTarget)

        vm.setSymbolStyle(CurrencySymbolStyle.ISO_CODE)
        vm.setSymbolPosition(SymbolPosition.LEADING)
        vm.setUseKhmerDigits(true)
        assertEquals("KHR ៤៩,០០០", vm.uiState.value.result?.formattedTarget)

        vm.onSwapCurrencies()
        assertEquals(CurrencyCode.KHR, vm.uiState.value.fromCurrency)
        assertEquals(CurrencyCode.USD, vm.uiState.value.toCurrency)
        assertEquals("49000", vm.uiState.value.amountInput)
        assertNotNull(vm.uiState.value.result)
    }

    @Test(timeout = 15_000L)
    fun `handles offline failure gracefully and accepts manual rate override`() = runBlocking {
        val failingClient = ExchangeRateClient {
            Result.failure(RuntimeException("No internet"))
        }
        val repo = ExchangeRateRepository(
            preferencesDataStore = prefsDataStore,
            client = failingClient,
            clockMillis = { 1_800_000_005_000L }
        )
        val vm = createViewModel("vm_offline", repo)
        vm.refreshLiveRate()
        withTimeout(5_000L) {
            vm.uiState.first { it.errorMessage != null && !it.isRefreshing }
        }

        assertNotNull(vm.uiState.value.errorMessage)
        vm.clearError()
        assertNull(vm.uiState.value.errorMessage)

        vm.onManualRateInputChange("0")
        assertFalse(vm.applyManualRate())
        assertTrue(vm.uiState.value.manualRateError)

        vm.onManualRateInputChange("4125")
        assertTrue(vm.applyManualRate())
        assertEquals(4125.0, vm.uiState.value.quote.khrPerUsd, 0.0)
        assertEquals(ExchangeRateSource.MANUAL, vm.uiState.value.quote.source)
    }

    @Test(timeout = 15_000L)
    fun `repository rejects implausible remote rates`() = runBlocking {
        val badClient = ExchangeRateClient {
            Result.success(
                RemoteExchangeRate(
                    khrPerUsd = 0.0001,
                    providerName = "bad-provider",
                    fetchedAtMillis = 1_800_000_000_000L
                )
            )
        }
        val repo = ExchangeRateRepository(preferencesDataStore = prefsDataStore, client = badClient)
        val result = repo.refreshLiveRate()
        assertTrue(result.isFailure)
    }

    @Test(timeout = 15_000L)
    fun `converter rounding and formatting preferences persist across ViewModel instances`() = runBlocking {
        prefsDataStore.setAutoSyncExchangeRate(false)
        val fakeRepo = ExchangeRateRepository(
            preferencesDataStore = prefsDataStore,
            client = ExchangeRateClient { Result.failure(RuntimeException("offline")) }
        )

        val vm1 = createViewModel("vm_persist_1", fakeRepo)
        vm1.setSymbolStyle(CurrencySymbolStyle.KHMER_LABEL)
        vm1.setSymbolPosition(SymbolPosition.LEADING)
        vm1.setKhrRoundingRule(KhrRoundingRule.NEAREST_500)
        vm1.setUsdDecimalPlaces(3)
        vm1.setGroupingEnabled(false)
        vm1.setUseKhmerDigits(true)
        vm1.setShowPlusSign(true)

        val actualPrefs = try {
            withTimeout(5_000L) {
                prefsDataStore.preferencesFlow.first { p ->
                    p.converterFormatOptions.symbolStyle == CurrencySymbolStyle.KHMER_LABEL &&
                        p.converterFormatOptions.usdSymbolPosition == SymbolPosition.LEADING &&
                        p.converterFormatOptions.khrSymbolPosition == SymbolPosition.LEADING &&
                        p.converterFormatOptions.khrRoundingRule == KhrRoundingRule.NEAREST_500 &&
                        p.converterFormatOptions.usdDecimalPlaces == 3 &&
                        !p.converterFormatOptions.groupingEnabled &&
                        p.converterFormatOptions.useKhmerDigits &&
                        p.converterFormatOptions.showPlusSign
                }
            }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            val current = prefsDataStore.preferencesFlow.first().converterFormatOptions
            val uiOpts = vm1.uiState.value.formatOptions
            throw AssertionError("Timed out! dataStore=$current, vm1=$uiOpts", e)
        }
        assertEquals(CurrencySymbolStyle.KHMER_LABEL, actualPrefs.converterFormatOptions.symbolStyle)

        val vm2 = createViewModel("vm_persist_2", fakeRepo)
        val restored = withTimeout(5_000L) {
            vm2.uiState.first {
                it.formatOptions.khrRoundingRule == KhrRoundingRule.NEAREST_500 &&
                    it.formatOptions.usdDecimalPlaces == 3
            }
        }
        assertEquals(CurrencySymbolStyle.KHMER_LABEL, restored.formatOptions.symbolStyle)
        assertEquals(SymbolPosition.LEADING, restored.formatOptions.usdSymbolPosition)
        assertEquals(SymbolPosition.LEADING, restored.formatOptions.khrSymbolPosition)
        assertFalse(restored.formatOptions.groupingEnabled)
        assertTrue(restored.formatOptions.useKhmerDigits)
        assertTrue(restored.formatOptions.showPlusSign)
    }
}
