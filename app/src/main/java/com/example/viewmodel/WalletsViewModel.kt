package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.entity.TransactionEntity
import com.example.data.entity.WalletEntity
import com.example.data.entity.WalletTransferEntity
import com.example.data.local.PreferencesDataStore
import com.example.data.repository.MoneyRepository
import com.example.domain.model.CurrencyCode
import com.example.domain.model.TransactionType
import com.example.domain.model.UserPreferences
import com.example.domain.model.WalletType
import com.example.utils.CurrencyUtils
import com.example.utils.LocaleHelper
import com.example.utils.WalletIconMapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WalletSummaryUi(
    val entity: WalletEntity,
    val displayName: String,
    val currency: CurrencyCode,
    val type: WalletType,
    val balanceMinor: Long,
    val transactionCount: Int,
    val transferCount: Int
)

data class WalletTransferItemUi(
    val entity: WalletTransferEntity,
    val fromWalletName: String,
    val toWalletName: String,
    val sourceCurrency: CurrencyCode,
    val targetCurrency: CurrencyCode
)

data class WalletsUiState(
    val wallets: List<WalletSummaryUi> = emptyList(),
    val transfers: List<WalletTransferItemUi> = emptyList(),
    val totalUsdMinor: Long = 0L,
    val totalKhrMinor: Long = 0L,
    val preferences: UserPreferences = UserPreferences()
)

class WalletsViewModel(
    private val application: Application,
    private val moneyRepository: MoneyRepository,
    private val preferencesDataStore: PreferencesDataStore
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val uiState: StateFlow<WalletsUiState> = combine(
        moneyRepository.allWallets,
        moneyRepository.allTransactions,
        moneyRepository.allWalletTransfers,
        preferencesDataStore.preferencesFlow
    ) { wallets, transactions, transfers, prefs ->
        val localizedApp = LocaleHelper.createLocalizedContext(application, prefs.language)
        val summaries = computeWalletSummaries(
            context = localizedApp,
            wallets = wallets,
            transactions = transactions,
            transfers = transfers,
            khrPerUsdRate = prefs.khrPerUsdRate
        )
        val namesById = summaries.associate { it.entity.id to it.displayName }
        val transferItems = transfers.map { tr ->
            WalletTransferItemUi(
                entity = tr,
                fromWalletName = namesById[tr.fromWalletId] ?: localizedApp.getString(R.string.wallets_unknown),
                toWalletName = namesById[tr.toWalletId] ?: localizedApp.getString(R.string.wallets_unknown),
                sourceCurrency = runCatching { CurrencyCode.valueOf(tr.sourceCurrencyCode) }
                    .getOrDefault(CurrencyCode.USD),
                targetCurrency = runCatching { CurrencyCode.valueOf(tr.targetCurrencyCode) }
                    .getOrDefault(CurrencyCode.USD)
            )
        }
        val totalUsd = summaries.filter { it.currency == CurrencyCode.USD }.sumOf { it.balanceMinor }
        val totalKhr = summaries.filter { it.currency == CurrencyCode.KHR }.sumOf { it.balanceMinor }
        WalletsUiState(
            wallets = summaries,
            transfers = transferItems,
            totalUsdMinor = totalUsd,
            totalKhrMinor = totalKhr,
            preferences = prefs
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WalletsUiState()
    )

    companion object {
        internal fun computeWalletSummaries(
            context: Context,
            wallets: List<WalletEntity>,
            transactions: List<TransactionEntity>,
            transfers: List<WalletTransferEntity>,
            khrPerUsdRate: Double
        ): List<WalletSummaryUi> {
            if (wallets.isEmpty()) return emptyList()

            val walletById = wallets.associateBy { it.id }
            val defaultUsdWalletId = wallets.firstOrNull { it.localizationKey == "wallet_cash_usd" }?.id
                ?: wallets.firstOrNull { it.isDefault && it.currencyCode == CurrencyCode.USD.name }?.id
                ?: wallets.firstOrNull { it.currencyCode == CurrencyCode.USD.name }?.id
                ?: wallets.first().id
            val defaultKhrWalletId = wallets.firstOrNull { it.localizationKey == "wallet_cash_khr" }?.id
                ?: wallets.firstOrNull { it.isDefault && it.currencyCode == CurrencyCode.KHR.name }?.id
                ?: wallets.firstOrNull { it.currencyCode == CurrencyCode.KHR.name }?.id
                ?: wallets.first().id

            val balanceDelta = HashMap<Long, Long>(wallets.size * 2)
            val txCount = HashMap<Long, Int>(wallets.size * 2)
            val transferCount = HashMap<Long, Int>(wallets.size * 2)

            for (tx in transactions) {
                val targetId = tx.walletId?.takeIf { walletById.containsKey(it) }
                    ?: if (tx.currencyCode == CurrencyCode.KHR.name) defaultKhrWalletId else defaultUsdWalletId
                val wallet = walletById[targetId] ?: continue
                val walletCurr = runCatching { CurrencyCode.valueOf(wallet.currencyCode) }
                    .getOrDefault(CurrencyCode.USD)
                val txCurr = runCatching { CurrencyCode.valueOf(tx.currencyCode) }
                    .getOrDefault(CurrencyCode.USD)
                val converted = if (txCurr == walletCurr) {
                    tx.amountMinor
                } else {
                    CurrencyUtils.convertMinor(tx.amountMinor, txCurr, walletCurr, khrPerUsdRate)
                }
                val signed = if (tx.type == TransactionType.INCOME.name) converted else -converted
                balanceDelta[targetId] = (balanceDelta[targetId] ?: 0L) + signed
                txCount[targetId] = (txCount[targetId] ?: 0) + 1
            }

            for (tr in transfers) {
                val fromWallet = walletById[tr.fromWalletId]
                if (fromWallet != null) {
                    val walletCurr = runCatching { CurrencyCode.valueOf(fromWallet.currencyCode) }
                        .getOrDefault(CurrencyCode.USD)
                    val srcCurr = runCatching { CurrencyCode.valueOf(tr.sourceCurrencyCode) }
                        .getOrDefault(walletCurr)
                    val outMinor = if (srcCurr == walletCurr) {
                        tr.sourceAmountMinor
                    } else {
                        CurrencyUtils.convertMinor(tr.sourceAmountMinor, srcCurr, walletCurr, khrPerUsdRate)
                    }
                    balanceDelta[fromWallet.id] = (balanceDelta[fromWallet.id] ?: 0L) - outMinor
                    transferCount[fromWallet.id] = (transferCount[fromWallet.id] ?: 0) + 1
                }
                val toWallet = walletById[tr.toWalletId]
                if (toWallet != null) {
                    val walletCurr = runCatching { CurrencyCode.valueOf(toWallet.currencyCode) }
                        .getOrDefault(CurrencyCode.USD)
                    val dstCurr = runCatching { CurrencyCode.valueOf(tr.targetCurrencyCode) }
                        .getOrDefault(walletCurr)
                    val inMinor = if (dstCurr == walletCurr) {
                        tr.targetAmountMinor
                    } else {
                        CurrencyUtils.convertMinor(tr.targetAmountMinor, dstCurr, walletCurr, khrPerUsdRate)
                    }
                    balanceDelta[toWallet.id] = (balanceDelta[toWallet.id] ?: 0L) + inMinor
                    transferCount[toWallet.id] = (transferCount[toWallet.id] ?: 0) + 1
                }
            }

            return wallets.map { wallet ->
                val currency = runCatching { CurrencyCode.valueOf(wallet.currencyCode) }
                    .getOrDefault(CurrencyCode.USD)
                val type = runCatching { WalletType.valueOf(wallet.type) }
                    .getOrDefault(WalletType.OTHER)
                val delta = balanceDelta[wallet.id] ?: 0L
                WalletSummaryUi(
                    entity = wallet,
                    displayName = WalletIconMapper.localizedWalletName(
                        context = context,
                        fallbackName = wallet.name,
                        localizationKey = wallet.localizationKey
                    ),
                    currency = currency,
                    type = type,
                    balanceMinor = wallet.initialBalanceMinor + delta,
                    transactionCount = txCount[wallet.id] ?: 0,
                    transferCount = transferCount[wallet.id] ?: 0
                )
            }
        }
    }

    private suspend fun localizedContext(): Context {
        val lang = preferencesDataStore.preferencesFlow.first().language
        return LocaleHelper.createLocalizedContext(application, lang)
    }

    fun saveWallet(
        id: Long = 0L,
        name: String,
        type: WalletType,
        currency: CurrencyCode,
        initialBalanceMinor: Long,
        iconKey: String,
        colorHex: Long
    ) {
        viewModelScope.launch {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) return@launch
            val existing = if (id > 0L) moneyRepository.getWalletById(id) else null
            // If user edits a starter wallet's name, clear localizationKey so custom name displays.
            val keepLocalizationKey = existing?.localizationKey?.takeIf {
                existing.name.equals(trimmed, ignoreCase = true)
            }
            moneyRepository.saveWallet(
                WalletEntity(
                    id = id,
                    name = trimmed,
                    localizationKey = keepLocalizationKey,
                    type = type.name,
                    currencyCode = currency.name,
                    initialBalanceMinor = initialBalanceMinor,
                    iconKey = iconKey.ifBlank { type.iconKey },
                    colorHex = colorHex,
                    isDefault = existing?.isDefault ?: false,
                    sortOrder = existing?.sortOrder ?: 100,
                    createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis()
                )
            )
            _statusMessage.value = localizedContext().getString(R.string.wallets_saved_msg)
        }
    }

    fun deleteWallet(wallet: WalletEntity) {
        viewModelScope.launch {
            val deleted = moneyRepository.deleteWalletSafely(wallet)
            val ctx = localizedContext()
            _statusMessage.value = if (deleted) {
                ctx.getString(R.string.wallets_deleted_msg)
            } else {
                ctx.getString(R.string.wallets_delete_last_blocked)
            }
        }
    }

    fun createTransfer(
        fromWalletId: Long,
        toWalletId: Long,
        sourceAmountMinor: Long,
        targetAmountMinor: Long,
        exchangeRateUsed: Double?,
        note: String,
        timestampMillis: Long = System.currentTimeMillis(),
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val insertedId = moneyRepository.createWalletTransfer(
                fromWalletId = fromWalletId,
                toWalletId = toWalletId,
                sourceAmountMinor = sourceAmountMinor,
                targetAmountMinor = targetAmountMinor,
                exchangeRateUsed = exchangeRateUsed,
                note = note,
                timestampMillis = timestampMillis
            )
            val ctx = localizedContext()
            if (insertedId != null) {
                _statusMessage.value = ctx.getString(R.string.transfer_saved_msg)
                onSuccess()
            } else {
                _statusMessage.value = ctx.getString(R.string.transfer_error_invalid)
            }
        }
    }

    fun deleteTransfer(id: Long) {
        viewModelScope.launch {
            moneyRepository.deleteWalletTransfer(id)
            _statusMessage.value = localizedContext().getString(R.string.transfer_deleted_msg)
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
