package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.entity.CategoryEntity
import com.example.data.entity.SavingsGoalEntity
import com.example.data.entity.TransactionEntity
import com.example.data.entity.WalletEntity
import com.example.data.entity.WalletTransferEntity
import com.example.data.local.PreferencesDataStore
import com.example.data.repository.MoneyRepository
import com.example.domain.model.BudgetAlertEvent
import com.example.domain.model.BudgetAlertLevel
import com.example.domain.model.CategorySlice
import com.example.domain.model.CurrencyBreakdownTotals
import com.example.domain.model.CurrencyCode
import com.example.domain.model.DailySpendPoint
import com.example.domain.model.MonthlyComparisonPoint
import com.example.domain.model.TransactionType
import com.example.domain.model.UserPreferences
import com.example.utils.CategoryIconMapper
import com.example.utils.CurrencyUtils
import com.example.utils.DateUtils
import com.example.utils.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TransactionItemUi(
    val entity: TransactionEntity,
    val categoryName: String,
    val iconKey: String,
    val colorHex: Long
)

data class HomeUiState(
    val monthKey: String = DateUtils.currentMonthKey(),
    val preferences: UserPreferences = UserPreferences(),
    val totals: CurrencyBreakdownTotals = CurrencyBreakdownTotals(),
    val activeChartCurrency: CurrencyCode = CurrencyCode.USD,
    val showChartCurrencyToggle: Boolean = false,
    val expenseSlices: List<CategorySlice> = emptyList(),
    val totalChartExpenseMinor: Long = 0L,
    val selectedCategoryId: Long? = null,
    val recentTransactions: List<TransactionItemUi> = emptyList(),
    val budgetAlerts: List<BudgetAlertEvent> = emptyList(),
    val budgetSummaries: List<BudgetItemUi> = emptyList(),
    val savingsGoals: List<SavingsGoalItemUi> = emptyList(),
    val wallets: List<WalletSummaryUi> = emptyList(),
    val monthlyExpenseTrend: List<MonthlyComparisonPoint> = emptyList(),
    val dailySpendTrend: List<DailySpendPoint> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val application: Application,
    private val moneyRepository: MoneyRepository,
    preferencesDataStore: PreferencesDataStore
) : ViewModel() {

    private val _selectedMonthKey = MutableStateFlow(DateUtils.currentMonthKey())
    private val _chartCurrencyOverride = MutableStateFlow<CurrencyCode?>(null)
    private val _selectedCategoryId = MutableStateFlow<Long?>(null)

    private val monthTransactionsFlow = _selectedMonthKey.flatMapLatest { monthKey ->
        val (start, end) = DateUtils.monthRangeMillis(monthKey)
        moneyRepository.observeTransactionsInRange(start, end)
    }

    private val monthBudgetsFlow = _selectedMonthKey.flatMapLatest { monthKey ->
        moneyRepository.observeBudgetsForMonth(monthKey)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        _selectedMonthKey,
        monthTransactionsFlow,
        moneyRepository.allTransactions,
        moneyRepository.allCategories,
        monthBudgetsFlow,
        moneyRepository.allSavingsGoals,
        moneyRepository.allWallets,
        moneyRepository.allWalletTransfers,
        preferencesDataStore.preferencesFlow,
        _chartCurrencyOverride,
        _selectedCategoryId
    ) { values ->
        val monthKey = values[0] as String
        @Suppress("UNCHECKED_CAST")
        val transactions = values[1] as List<TransactionEntity>
        @Suppress("UNCHECKED_CAST")
        val allTransactions = values[2] as List<TransactionEntity>
        @Suppress("UNCHECKED_CAST")
        val categories = values[3] as List<CategoryEntity>
        @Suppress("UNCHECKED_CAST")
        val budgets = values[4] as List<com.example.data.entity.BudgetEntity>
        @Suppress("UNCHECKED_CAST")
        val rawGoals = values[5] as List<SavingsGoalEntity>
        @Suppress("UNCHECKED_CAST")
        val rawWallets = values[6] as List<WalletEntity>
        @Suppress("UNCHECKED_CAST")
        val rawTransfers = values[7] as List<WalletTransferEntity>
        val prefs = values[8] as UserPreferences
        val chartOverride = values[9] as CurrencyCode?
        val selectedCatId = values[10] as Long?

        val localizedApp = LocaleHelper.createLocalizedContext(application, prefs.language)
        val activeLocale = LocaleHelper.resolveLocale(prefs.language)
        val categoriesById = categories.associateBy { it.id }
        val totals = CurrencyUtils.computeTotals(
            transactions = transactions,
            preferredCurrency = prefs.preferredCurrency,
            khrPerUsdRate = prefs.khrPerUsdRate,
            combineWithRate = prefs.combineCurrenciesWithRate
        )

        val expenses = transactions.filter { it.type == TransactionType.EXPENSE.name }
        val hasUsdExpenses = expenses.any { it.currencyCode == CurrencyCode.USD.name }
        val hasKhrExpenses = expenses.any { it.currencyCode == CurrencyCode.KHR.name }
        val showToggle = !prefs.combineCurrenciesWithRate && hasUsdExpenses && hasKhrExpenses

        val activeChartCurrency = when {
            prefs.combineCurrenciesWithRate -> prefs.preferredCurrency
            chartOverride != null -> chartOverride
            prefs.preferredCurrency == CurrencyCode.KHR && hasKhrExpenses -> CurrencyCode.KHR
            prefs.preferredCurrency == CurrencyCode.USD && hasUsdExpenses -> CurrencyCode.USD
            hasUsdExpenses -> CurrencyCode.USD
            hasKhrExpenses -> CurrencyCode.KHR
            else -> prefs.preferredCurrency
        }

        val groupedMinor = mutableMapOf<Long, Long>()
        for (tx in expenses) {
            val txCurrency = runCatching { CurrencyCode.valueOf(tx.currencyCode) }
                .getOrDefault(CurrencyCode.USD)
            val amountForChart = if (prefs.combineCurrenciesWithRate) {
                CurrencyUtils.convertMinor(
                    tx.amountMinor,
                    txCurrency,
                    activeChartCurrency,
                    prefs.khrPerUsdRate
                )
            } else if (txCurrency == activeChartCurrency) {
                tx.amountMinor
            } else {
                0L
            }
            if (amountForChart > 0L) {
                groupedMinor[tx.categoryId] = (groupedMinor[tx.categoryId] ?: 0L) + amountForChart
            }
        }

        val totalChartExpense = groupedMinor.values.sum()
        val slices = groupedMinor.entries
            .sortedByDescending { it.value }
            .map { (catId, amount) ->
                val cat = categoriesById[catId]
                val name = if (cat != null) {
                    CategoryIconMapper.localizedCategoryName(localizedApp, cat.name, cat.localizationKey)
                } else {
                    localizedApp.getString(R.string.cat_other_expense)
                }
                val pct = if (totalChartExpense > 0L) {
                    (amount.toFloat() / totalChartExpense.toFloat()) * 100f
                } else 0f
                CategorySlice(
                    categoryId = catId,
                    categoryName = name,
                    localizationKey = cat?.localizationKey,
                    iconKey = cat?.iconKey ?: "other",
                    colorHex = cat?.colorHex ?: 0xFFA3A3A3,
                    amountMinor = amount,
                    currencyCode = activeChartCurrency,
                    percentage = pct
                )
            }

        val recent = transactions.take(8).map { tx ->
            val cat = categoriesById[tx.categoryId]
            TransactionItemUi(
                entity = tx,
                categoryName = if (cat != null) {
                    CategoryIconMapper.localizedCategoryName(localizedApp, cat.name, cat.localizationKey)
                } else {
                    localizedApp.getString(R.string.cat_other_expense)
                },
                iconKey = cat?.iconKey ?: "other",
                colorHex = cat?.colorHex ?: 0xFFA3A3A3
            )
        }

        val overallBudgetSpent = HashMap<String, Long>(4)
        val catBudgetSpent = HashMap<Pair<String, Long>, Long>(expenses.size.coerceAtLeast(4))
        for (tx in expenses) {
            overallBudgetSpent[tx.currencyCode] = (overallBudgetSpent[tx.currencyCode] ?: 0L) + tx.amountMinor
            val key = tx.currencyCode to tx.categoryId
            catBudgetSpent[key] = (catBudgetSpent[key] ?: 0L) + tx.amountMinor
        }

        val budgetSummaries = budgets.map { budget ->
            val spent = if (budget.categoryId == null) {
                overallBudgetSpent[budget.currencyCode] ?: 0L
            } else {
                catBudgetSpent[budget.currencyCode to budget.categoryId] ?: 0L
            }
            val limit = budget.limitMinor.coerceAtLeast(1L)
            val pct = (((spent.toDouble() * 100.0) / limit.toDouble()) + 1e-9).toInt()
            val level = when {
                budget.limitMinor <= 0L -> BudgetAlertLevel.NONE
                spent >= budget.limitMinor -> BudgetAlertLevel.EXCEEDED
                pct >= budget.alertThresholdPercent -> BudgetAlertLevel.APPROACHING
                else -> BudgetAlertLevel.NONE
            }
            val cat = budget.categoryId?.let { categoriesById[it] }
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
                progressFraction = (spent.toFloat() / limit.toFloat()).coerceIn(0f, 1f),
                percentage = pct,
                alertLevel = level
            )
        }

        val alerts = budgetSummaries.mapNotNull { summary ->
            if (summary.entity.limitMinor <= 0L || summary.alertLevel == BudgetAlertLevel.NONE) {
                return@mapNotNull null
            }
            BudgetAlertEvent(
                budgetId = summary.entity.id,
                categoryName = summary.title,
                level = summary.alertLevel,
                spentMinor = summary.spentMinor,
                limitMinor = summary.entity.limitMinor,
                currencyCode = summary.currency,
                percentage = summary.percentage
            )
        }

        val spendByDay = mutableMapOf<Int, Long>()
        for (tx in expenses) {
            val txCurr = runCatching { CurrencyCode.valueOf(tx.currencyCode) }
                .getOrDefault(CurrencyCode.USD)
            val amt = if (prefs.combineCurrenciesWithRate) {
                CurrencyUtils.convertMinor(tx.amountMinor, txCurr, activeChartCurrency, prefs.khrPerUsdRate)
            } else if (txCurr == activeChartCurrency) {
                tx.amountMinor
            } else {
                0L
            }
            if (amt > 0L) {
                val day = DateUtils.dayOfMonth(tx.timestampMillis)
                spendByDay[day] = (spendByDay[day] ?: 0L) + amt
            }
        }
        val totalDays = DateUtils.daysInMonth(monthKey)
        val dailySpendTrend = (1..totalDays).map { day ->
            DailySpendPoint(dayOfMonth = day, expenseMinor = spendByDay[day] ?: 0L)
        }

        val trendMonthKeys = (-5..0).map { offset -> DateUtils.shiftMonthKey(monthKey, offset) }
        val (trendWindowStart, _) = DateUtils.monthRangeMillis(trendMonthKeys.first())
        val (_, trendWindowEnd) = DateUtils.monthRangeMillis(trendMonthKeys.last())
        val trendTotalsByMonth = HashMap<String, Pair<Long, Long>>(8)
        for (tx in allTransactions) {
            if (tx.timestampMillis !in trendWindowStart..trendWindowEnd) continue
            val txCurr = runCatching { CurrencyCode.valueOf(tx.currencyCode) }
                .getOrDefault(CurrencyCode.USD)
            val amt = if (prefs.combineCurrenciesWithRate) {
                CurrencyUtils.convertMinor(tx.amountMinor, txCurr, activeChartCurrency, prefs.khrPerUsdRate)
            } else if (txCurr == activeChartCurrency) {
                tx.amountMinor
            } else {
                0L
            }
            if (amt > 0L) {
                val mk = DateUtils.monthKeyFromMillis(tx.timestampMillis)
                val prev = trendTotalsByMonth[mk] ?: (0L to 0L)
                trendTotalsByMonth[mk] = if (tx.type == TransactionType.INCOME.name) {
                    (prev.first + amt) to prev.second
                } else {
                    prev.first to (prev.second + amt)
                }
            }
        }
        val monthlyExpenseTrend = trendMonthKeys.map { mk ->
            val (inc, exp) = trendTotalsByMonth[mk] ?: (0L to 0L)
            MonthlyComparisonPoint(
                monthKey = mk,
                label = DateUtils.formatShortMonth(mk, activeLocale),
                incomeMinor = inc,
                expenseMinor = exp,
                currencyCode = activeChartCurrency
            )
        }

        val savingsGoals = rawGoals
            .map(SavingsGoalItemUi::fromEntity)
            .sortedWith(compareBy<SavingsGoalItemUi> { it.isCompleted }.thenByDescending { it.progressFraction })

        val walletSummaries = WalletsViewModel.computeWalletSummaries(
            context = localizedApp,
            wallets = rawWallets,
            transactions = allTransactions,
            transfers = rawTransfers,
            khrPerUsdRate = prefs.khrPerUsdRate
        )

        HomeUiState(
            monthKey = monthKey,
            preferences = prefs,
            totals = totals,
            activeChartCurrency = activeChartCurrency,
            showChartCurrencyToggle = showToggle,
            expenseSlices = slices,
            totalChartExpenseMinor = totalChartExpense,
            selectedCategoryId = selectedCatId,
            recentTransactions = recent,
            budgetAlerts = alerts,
            budgetSummaries = budgetSummaries,
            savingsGoals = savingsGoals,
            wallets = walletSummaries,
            monthlyExpenseTrend = monthlyExpenseTrend,
            dailySpendTrend = dailySpendTrend
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    fun shiftMonth(delta: Int) {
        _selectedCategoryId.value = null
        _selectedMonthKey.value = DateUtils.shiftMonthKey(_selectedMonthKey.value, delta)
    }

    fun selectChartCurrency(currency: CurrencyCode) {
        _selectedCategoryId.value = null
        _chartCurrencyOverride.value = currency
    }

    fun toggleSliceSelection(categoryId: Long) {
        _selectedCategoryId.value = if (_selectedCategoryId.value == categoryId) null else categoryId
    }

    fun contributeToSavingsGoal(goalId: Long, deltaMinor: Long) {
        viewModelScope.launch {
            moneyRepository.contributeToSavingsGoal(goalId, deltaMinor)
        }
    }
}
