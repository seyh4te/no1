package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.entity.BudgetEntity
import com.example.data.entity.CategoryEntity
import com.example.data.local.PreferencesDataStore
import com.example.data.repository.MoneyRepository
import com.example.domain.model.BudgetAlertLevel
import com.example.domain.model.CurrencyCode
import com.example.domain.model.TransactionType
import com.example.domain.model.UserPreferences
import com.example.utils.CategoryIconMapper
import com.example.utils.DateUtils
import com.example.utils.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BudgetItemUi(
    val entity: BudgetEntity,
    val title: String,
    val iconKey: String,
    val colorHex: Long,
    val currency: CurrencyCode,
    val spentMinor: Long,
    val remainingMinor: Long,
    val progressFraction: Float,
    val percentage: Int,
    val alertLevel: BudgetAlertLevel
)

data class BudgetScreenUiState(
    val monthKey: String = DateUtils.currentMonthKey(),
    val items: List<BudgetItemUi> = emptyList(),
    val expenseCategories: List<CategoryEntity> = emptyList(),
    val preferences: UserPreferences = UserPreferences()
)

@OptIn(ExperimentalCoroutinesApi::class)
class BudgetViewModel(
    private val application: Application,
    private val moneyRepository: MoneyRepository,
    private val preferencesDataStore: PreferencesDataStore
) : ViewModel() {

    private val _selectedMonthKey = MutableStateFlow(DateUtils.currentMonthKey())

    private val monthBudgetsFlow = _selectedMonthKey.flatMapLatest { monthKey ->
        moneyRepository.observeBudgetsForMonth(monthKey)
    }

    private val monthTransactionsFlow = _selectedMonthKey.flatMapLatest { monthKey ->
        val (start, end) = DateUtils.monthRangeMillis(monthKey)
        moneyRepository.observeTransactionsInRange(start, end)
    }

    val uiState: StateFlow<BudgetScreenUiState> = combine(
        _selectedMonthKey,
        monthBudgetsFlow,
        monthTransactionsFlow,
        moneyRepository.allCategories,
        preferencesDataStore.preferencesFlow
    ) { monthKey, budgets, transactions, categories, prefs ->
        val localizedApp = LocaleHelper.createLocalizedContext(application, prefs.language)
        val catsById = categories.associateBy { it.id }
        val expenses = transactions.filter { it.type == TransactionType.EXPENSE.name }
        val overallByCurrency = HashMap<String, Long>(4)
        val byCurrencyAndCategory = HashMap<Pair<String, Long>, Long>(expenses.size.coerceAtLeast(4))
        for (tx in expenses) {
            overallByCurrency[tx.currencyCode] = (overallByCurrency[tx.currencyCode] ?: 0L) + tx.amountMinor
            val key = tx.currencyCode to tx.categoryId
            byCurrencyAndCategory[key] = (byCurrencyAndCategory[key] ?: 0L) + tx.amountMinor
        }

        val items = budgets.map { budget ->
            val spent = if (budget.categoryId == null) {
                overallByCurrency[budget.currencyCode] ?: 0L
            } else {
                byCurrencyAndCategory[budget.currencyCode to budget.categoryId] ?: 0L
            }

            val limit = budget.limitMinor.coerceAtLeast(1L)
            val fraction = (spent.toFloat() / limit.toFloat()).coerceIn(0f, 1.5f)
            val pct = (((spent.toDouble() * 100.0) / limit.toDouble()) + 1e-9).toInt()
            val level = when {
                spent >= budget.limitMinor -> BudgetAlertLevel.EXCEEDED
                pct >= budget.alertThresholdPercent -> BudgetAlertLevel.APPROACHING
                else -> BudgetAlertLevel.NONE
            }

            val cat = budget.categoryId?.let { catsById[it] }
            val title = if (budget.categoryId == null) {
                localizedApp.getString(R.string.budgets_overall_monthly)
            } else if (cat != null) {
                CategoryIconMapper.localizedCategoryName(localizedApp, cat.name, cat.localizationKey)
            } else {
                localizedApp.getString(R.string.cat_other_expense)
            }

            BudgetItemUi(
                entity = budget,
                title = title,
                iconKey = cat?.iconKey ?: "savings",
                colorHex = cat?.colorHex ?: 0xFFA3A3A3,
                currency = runCatching { CurrencyCode.valueOf(budget.currencyCode) }
                    .getOrDefault(CurrencyCode.USD),
                spentMinor = spent,
                remainingMinor = budget.limitMinor - spent,
                progressFraction = fraction.coerceAtMost(1f),
                percentage = pct,
                alertLevel = level
            )
        }

        BudgetScreenUiState(
            monthKey = monthKey,
            items = items,
            expenseCategories = categories.filter { it.type == TransactionType.EXPENSE.name },
            preferences = prefs
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BudgetScreenUiState()
    )

    fun shiftMonth(delta: Int) {
        _selectedMonthKey.value = DateUtils.shiftMonthKey(_selectedMonthKey.value, delta)
    }

    fun saveBudget(
        id: Long = 0L,
        categoryId: Long?,
        limitMinor: Long,
        currency: CurrencyCode,
        thresholdPercent: Int
    ) {
        viewModelScope.launch {
            val monthKey = _selectedMonthKey.value
            val existingById = if (id > 0L) moneyRepository.getBudgetById(id) else null
            val existingByScope = moneyRepository.getBudgetByScope(monthKey, categoryId, currency.name)
            val targetId = when {
                existingById != null && existingByScope != null && existingByScope.id != existingById.id -> {
                    moneyRepository.deleteBudget(existingById.id)
                    existingByScope.id
                }
                existingById != null -> existingById.id
                existingByScope != null -> existingByScope.id
                else -> 0L
            }
            val sameScopeAsPrevious = existingById != null &&
                existingById.categoryId == categoryId &&
                existingById.currencyCode == currency.name &&
                existingById.monthKey == monthKey
            val preservedAlertLevel = when {
                sameScopeAsPrevious -> existingById!!.lastAlertLevelSent
                existingByScope != null && existingByScope.id == targetId -> existingByScope.lastAlertLevelSent
                else -> BudgetAlertLevel.NONE.name
            }
            moneyRepository.saveBudget(
                BudgetEntity(
                    id = targetId,
                    categoryId = categoryId,
                    limitMinor = limitMinor,
                    currencyCode = currency.name,
                    monthKey = monthKey,
                    alertThresholdPercent = thresholdPercent.coerceIn(50, 100),
                    lastAlertLevelSent = preservedAlertLevel
                )
            )
            val prefs = preferencesDataStore.preferencesFlow.first()
            moneyRepository.evaluateAndNotifyBudgetAlerts(listOf(monthKey), prefs)
        }
    }

    fun deleteBudget(id: Long) {
        viewModelScope.launch {
            moneyRepository.deleteBudget(id)
        }
    }
}
