package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.entity.CategoryEntity
import com.example.data.entity.TransactionEntity
import com.example.data.local.PreferencesDataStore
import com.example.data.repository.MoneyRepository
import com.example.domain.model.CategorySlice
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlin.math.roundToInt

data class StatisticsUiState(
    val monthKey: String = DateUtils.currentMonthKey(),
    val activeCurrency: CurrencyCode = CurrencyCode.USD,
    val showCurrencySwitch: Boolean = true,
    val isCombinedMode: Boolean = false,
    val monthlyIncomeMinor: Long = 0L,
    val monthlyExpenseMinor: Long = 0L,
    val netSavingsMinor: Long = 0L,
    val savingsRatePercent: Int = 0,
    val prevMonthIncomeMinor: Long = 0L,
    val prevMonthExpenseMinor: Long = 0L,
    val incomeDeltaPercent: Int? = null,
    val expenseDeltaPercent: Int? = null,
    val monthlyComparison: List<MonthlyComparisonPoint> = emptyList(),
    val dailySpendingTrend: List<DailySpendPoint> = emptyList(),
    val categoryBreakdown: List<CategorySlice> = emptyList(),
    val hasTransactionsThisMonth: Boolean = false
)

class StatisticsViewModel(
    private val application: Application,
    moneyRepository: MoneyRepository,
    preferencesDataStore: PreferencesDataStore
) : ViewModel() {

    private val _selectedMonthKey = MutableStateFlow(DateUtils.currentMonthKey())
    private val _currencyOverride = MutableStateFlow<CurrencyCode?>(null)

    val uiState: StateFlow<StatisticsUiState> = combine(
        _selectedMonthKey,
        _currencyOverride,
        moneyRepository.allTransactions,
        moneyRepository.allCategories,
        preferencesDataStore.preferencesFlow
    ) { monthKey, currencyOverride, transactions, categories, prefs ->
        val activeCurrency = if (prefs.combineCurrenciesWithRate) {
            prefs.preferredCurrency
        } else {
            currencyOverride ?: prefs.preferredCurrency
        }

        val localizedApp = LocaleHelper.createLocalizedContext(application, prefs.language)
        val activeLocale = LocaleHelper.resolveLocale(prefs.language)
        val categoriesById = categories.associateBy { it.id }

        fun amountInActiveCurrency(tx: TransactionEntity): Long {
            val txCurr = runCatching { CurrencyCode.valueOf(tx.currencyCode) }
                .getOrDefault(CurrencyCode.USD)
            return if (prefs.combineCurrenciesWithRate) {
                CurrencyUtils.convertMinor(tx.amountMinor, txCurr, activeCurrency, prefs.khrPerUsdRate)
            } else if (txCurr == activeCurrency) {
                tx.amountMinor
            } else {
                0L
            }
        }

        val (curStart, curEnd) = DateUtils.monthRangeMillis(monthKey)
        val curMonthTx = transactions.filter { it.timestampMillis in curStart..curEnd }

        val curIncome = curMonthTx
            .filter { it.type == TransactionType.INCOME.name }
            .sumOf { amountInActiveCurrency(it) }
        val curExpense = curMonthTx
            .filter { it.type == TransactionType.EXPENSE.name }
            .sumOf { amountInActiveCurrency(it) }
        val netSavings = curIncome - curExpense
        val savingsRate = if (curIncome > 0L) {
            ((netSavings.toDouble() / curIncome.toDouble()) * 100.0).roundToInt().coerceIn(-100, 100)
        } else 0

        val prevKey = DateUtils.shiftMonthKey(monthKey, -1)
        val (prevStart, prevEnd) = DateUtils.monthRangeMillis(prevKey)
        val prevMonthTx = transactions.filter { it.timestampMillis in prevStart..prevEnd }
        val prevIncome = prevMonthTx
            .filter { it.type == TransactionType.INCOME.name }
            .sumOf { amountInActiveCurrency(it) }
        val prevExpense = prevMonthTx
            .filter { it.type == TransactionType.EXPENSE.name }
            .sumOf { amountInActiveCurrency(it) }

        val incomeDelta = if (prevIncome > 0L) {
            (((curIncome - prevIncome).toDouble() / prevIncome.toDouble()) * 100.0).roundToInt()
        } else null
        val expenseDelta = if (prevExpense > 0L) {
            (((curExpense - prevExpense).toDouble() / prevExpense.toDouble()) * 100.0).roundToInt()
        } else null

        val comparisonMonthKeys = (-5..0).map { offset -> DateUtils.shiftMonthKey(monthKey, offset) }
        val (windowStart, _) = DateUtils.monthRangeMillis(comparisonMonthKeys.first())
        val (_, windowEnd) = DateUtils.monthRangeMillis(comparisonMonthKeys.last())
        val monthTotals = HashMap<String, Pair<Long, Long>>(8)
        for (tx in transactions) {
            if (tx.timestampMillis !in windowStart..windowEnd) continue
            val amt = amountInActiveCurrency(tx)
            if (amt > 0L) {
                val mk = DateUtils.monthKeyFromMillis(tx.timestampMillis)
                val prev = monthTotals[mk] ?: (0L to 0L)
                monthTotals[mk] = if (tx.type == TransactionType.INCOME.name) {
                    (prev.first + amt) to prev.second
                } else {
                    prev.first to (prev.second + amt)
                }
            }
        }
        val comparisonPoints = comparisonMonthKeys.map { mk ->
            val (inc, exp) = monthTotals[mk] ?: (0L to 0L)
            MonthlyComparisonPoint(
                monthKey = mk,
                label = DateUtils.formatShortMonth(mk, activeLocale),
                incomeMinor = inc,
                expenseMinor = exp,
                currencyCode = activeCurrency
            )
        }

        // Daily spending trend for selected monthKey
        val totalDays = DateUtils.daysInMonth(monthKey)
        val spendByDay = mutableMapOf<Int, Long>()
        for (tx in curMonthTx) {
            if (tx.type == TransactionType.EXPENSE.name) {
                val amt = amountInActiveCurrency(tx)
                if (amt > 0L) {
                    val day = DateUtils.dayOfMonth(tx.timestampMillis)
                    spendByDay[day] = (spendByDay[day] ?: 0L) + amt
                }
            }
        }
        val dailyTrend = (1..totalDays).map { day ->
            DailySpendPoint(dayOfMonth = day, expenseMinor = spendByDay[day] ?: 0L)
        }

        // Category breakdown
        val catTotals = mutableMapOf<Long, Long>()
        for (tx in curMonthTx) {
            if (tx.type == TransactionType.EXPENSE.name) {
                val amt = amountInActiveCurrency(tx)
                if (amt > 0L) {
                    catTotals[tx.categoryId] = (catTotals[tx.categoryId] ?: 0L) + amt
                }
            }
        }
        val totalCatExpense = catTotals.values.sum()
        val breakdown = catTotals.entries
            .sortedByDescending { it.value }
            .map { (catId, amount) ->
                val cat = categoriesById[catId]
                val name = if (cat != null) {
                    CategoryIconMapper.localizedCategoryName(localizedApp, cat.name, cat.localizationKey)
                } else {
                    localizedApp.getString(R.string.cat_other_expense)
                }
                val pct = if (totalCatExpense > 0L) {
                    (amount.toFloat() / totalCatExpense.toFloat()) * 100f
                } else 0f
                CategorySlice(
                    categoryId = catId,
                    categoryName = name,
                    localizationKey = cat?.localizationKey,
                    iconKey = cat?.iconKey ?: "other",
                    colorHex = cat?.colorHex ?: 0xFFA3A3A3,
                    amountMinor = amount,
                    currencyCode = activeCurrency,
                    percentage = pct
                )
            }

        StatisticsUiState(
            monthKey = monthKey,
            activeCurrency = activeCurrency,
            showCurrencySwitch = !prefs.combineCurrenciesWithRate,
            isCombinedMode = prefs.combineCurrenciesWithRate,
            monthlyIncomeMinor = curIncome,
            monthlyExpenseMinor = curExpense,
            netSavingsMinor = netSavings,
            savingsRatePercent = savingsRate,
            prevMonthIncomeMinor = prevIncome,
            prevMonthExpenseMinor = prevExpense,
            incomeDeltaPercent = incomeDelta,
            expenseDeltaPercent = expenseDelta,
            monthlyComparison = comparisonPoints,
            dailySpendingTrend = dailyTrend,
            categoryBreakdown = breakdown,
            hasTransactionsThisMonth = curIncome > 0L || curExpense > 0L
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StatisticsUiState()
    )

    fun shiftMonth(delta: Int) {
        _selectedMonthKey.value = DateUtils.shiftMonthKey(_selectedMonthKey.value, delta)
    }

    fun selectCurrency(currency: CurrencyCode) {
        _currencyOverride.value = currency
    }
}
