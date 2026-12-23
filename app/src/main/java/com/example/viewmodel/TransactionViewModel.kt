package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.entity.CategoryEntity
import com.example.data.entity.TransactionEntity
import com.example.data.entity.WalletEntity
import com.example.data.local.PreferencesDataStore
import com.example.data.repository.MoneyRepository
import com.example.domain.model.CurrencyCode
import com.example.domain.model.TransactionType
import com.example.domain.model.UserPreferences
import com.example.utils.CategoryIconMapper
import com.example.utils.DateUtils
import com.example.utils.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class DateFilterMode {
    ALL,
    THIS_MONTH,
    LAST_7_DAYS,
    CUSTOM_DAY
}

data class HistoryFilterState(
    val searchQuery: String = "",
    val typeFilter: TransactionType? = null,
    val categoryIdFilter: Long? = null,
    val dateFilterMode: DateFilterMode = DateFilterMode.ALL,
    val customDayMillis: Long? = null
)

data class HistoryUiState(
    val items: List<TransactionItemUi> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val filter: HistoryFilterState = HistoryFilterState(),
    val preferences: UserPreferences = UserPreferences()
)

class TransactionViewModel(
    private val application: Application,
    private val moneyRepository: MoneyRepository,
    private val preferencesDataStore: PreferencesDataStore
) : ViewModel() {

    private val _filterState = MutableStateFlow(HistoryFilterState())

    val categories: StateFlow<List<CategoryEntity>> = moneyRepository.allCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wallets: StateFlow<List<WalletEntity>> = moneyRepository.allWallets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val historyUiState: StateFlow<HistoryUiState> = combine(
        moneyRepository.allTransactions,
        moneyRepository.allCategories,
        _filterState,
        preferencesDataStore.preferencesFlow
    ) { transactions, cats, filter, prefs ->
        val localizedApp = LocaleHelper.createLocalizedContext(application, prefs.language)
        val filtered = filterHistoryItems(
            application = localizedApp,
            transactions = transactions,
            categories = cats,
            filter = filter,
            nowMillis = System.currentTimeMillis()
        )

        HistoryUiState(
            items = filtered,
            categories = cats,
            filter = filter,
            preferences = prefs
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HistoryUiState()
    )

    companion object {
        internal fun filterHistoryItems(
            application: android.content.Context,
            transactions: List<TransactionEntity>,
            categories: List<CategoryEntity>,
            filter: HistoryFilterState,
            nowMillis: Long = System.currentTimeMillis()
        ): List<TransactionItemUi> {
            val catsById = categories.associateBy { it.id }
            val query = filter.searchQuery.trim().lowercase()
            val (thisMonthStart, thisMonthEnd) = DateUtils.monthRangeMillis(DateUtils.currentMonthKey(nowMillis))
            val last7Start = DateUtils.lastNDaysStartMillis(7, nowMillis)
            val customRange = filter.customDayMillis?.let { DateUtils.dayRangeMillis(it) }

            return transactions.mapNotNull { tx ->
                val cat = catsById[tx.categoryId]
                val localizedCatName = if (cat != null) {
                    CategoryIconMapper.localizedCategoryName(application, cat.name, cat.localizationKey)
                } else {
                    application.getString(R.string.cat_other_expense)
                }
                val matchesQuery = query.isEmpty() ||
                    tx.title.lowercase().contains(query) ||
                    tx.note.lowercase().contains(query) ||
                    (cat?.name?.lowercase()?.contains(query) == true) ||
                    localizedCatName.lowercase().contains(query)
                val matchesType = filter.typeFilter == null || tx.type == filter.typeFilter.name
                val matchesCat = filter.categoryIdFilter == null || tx.categoryId == filter.categoryIdFilter
                val matchesDate = when (filter.dateFilterMode) {
                    DateFilterMode.ALL -> true
                    DateFilterMode.THIS_MONTH -> tx.timestampMillis in thisMonthStart..thisMonthEnd
                    DateFilterMode.LAST_7_DAYS -> tx.timestampMillis >= last7Start
                    DateFilterMode.CUSTOM_DAY -> customRange == null ||
                        tx.timestampMillis in customRange.first..customRange.second
                }
                if (matchesQuery && matchesType && matchesCat && matchesDate) {
                    TransactionItemUi(
                        entity = tx,
                        categoryName = localizedCatName,
                        iconKey = cat?.iconKey ?: "other",
                        colorHex = cat?.colorHex ?: 0xFFE5E5E5
                    )
                } else {
                    null
                }
            }
        }
    }

    fun setSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(searchQuery = query)
    }

    fun setTypeFilter(type: TransactionType?) {
        _filterState.value = _filterState.value.copy(typeFilter = type)
    }

    fun setCategoryFilter(categoryId: Long?) {
        _filterState.value = _filterState.value.copy(categoryIdFilter = categoryId)
    }

    fun setDateFilter(mode: DateFilterMode, customDayMillis: Long? = _filterState.value.customDayMillis) {
        _filterState.value = _filterState.value.copy(
            dateFilterMode = mode,
            customDayMillis = if (mode == DateFilterMode.CUSTOM_DAY) customDayMillis else null
        )
    }

    fun clearFilters() {
        _filterState.value = HistoryFilterState()
    }

    suspend fun getTransactionById(id: Long): TransactionEntity? {
        return moneyRepository.getTransactionById(id)
    }

    fun saveTransaction(
        id: Long = 0L,
        title: String,
        amountMinor: Long,
        currency: CurrencyCode,
        type: TransactionType,
        categoryId: Long,
        timestampMillis: Long,
        note: String,
        walletId: Long? = null,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            val previous = if (id != 0L) moneyRepository.getTransactionById(id) else null
            val resolvedWalletId = walletId?.takeIf { it > 0L }
                ?: moneyRepository.resolveDefaultWalletId(currency.name)
            val entity = TransactionEntity(
                id = id,
                title = title.trim(),
                amountMinor = amountMinor,
                currencyCode = currency.name,
                type = type.name,
                categoryId = categoryId,
                timestampMillis = timestampMillis,
                note = note.trim(),
                recurringRuleId = previous?.recurringRuleId,
                recurringExecutionKey = previous?.recurringExecutionKey,
                walletId = resolvedWalletId
            )
            moneyRepository.saveTransaction(entity)
            val affectedMonths = buildList {
                if (previous != null && previous.type == TransactionType.EXPENSE.name) {
                    add(DateUtils.monthKeyFromMillis(previous.timestampMillis))
                }
                if (type == TransactionType.EXPENSE) {
                    add(DateUtils.monthKeyFromMillis(timestampMillis))
                }
            }
            if (affectedMonths.isNotEmpty()) {
                val prefs = preferencesDataStore.preferencesFlow.first()
                moneyRepository.evaluateAndNotifyBudgetAlerts(affectedMonths, prefs)
            }
            onSaved()
        }
    }

    fun deleteTransaction(id: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            val existing = moneyRepository.getTransactionById(id)
            moneyRepository.deleteTransaction(id)
            if (existing != null && existing.type == TransactionType.EXPENSE.name) {
                val prefs = preferencesDataStore.preferencesFlow.first()
                moneyRepository.evaluateAndNotifyBudgetAlerts(
                    monthKeys = listOf(DateUtils.monthKeyFromMillis(existing.timestampMillis)),
                    preferences = prefs
                )
            }
            onDeleted()
        }
    }
}
