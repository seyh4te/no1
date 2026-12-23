package com.example.domain.model

import kotlinx.serialization.Serializable

enum class TransactionType {
    INCOME,
    EXPENSE
}

enum class CurrencyCode(val symbol: String, val decimalDigits: Int) {
    USD("$", 2),
    KHR("៛", 0)
}

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    EN("en"),
    KM("km")
}

enum class RecurringFrequency {
    DAILY,
    WEEKLY,
    MONTHLY,
    CUSTOM_DAYS
}

enum class BudgetAlertLevel {
    NONE,
    APPROACHING,
    EXCEEDED
}

enum class RestoreConflictMode {
    MERGE_SKIP_DUPLICATES,
    REPLACE_ALL
}

enum class WalletType(val iconKey: String) {
    CASH("cash"),
    BANK("bank"),
    MOBILE("mobile"),
    CARD("card"),
    OTHER("wallet")
}

data class MoneyAmount(
    val minorUnits: Long,
    val currency: CurrencyCode
)

data class CurrencyConfig(
    val activeCurrency: CurrencyCode = CurrencyCode.USD,
    val khrPerUsdRate: Double = 4100.0,
    val combineWithExchangeRate: Boolean = false
) {
    fun switched(): CurrencyConfig {
        val next = if (activeCurrency == CurrencyCode.USD) CurrencyCode.KHR else CurrencyCode.USD
        return copy(activeCurrency = next)
    }
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val preferredCurrency: CurrencyCode = CurrencyCode.USD,
    val khrPerUsdRate: Double = 4100.0,
    val combineCurrenciesWithRate: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val budgetNotificationsEnabled: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val exchangeRateUpdatedAtMillis: Long = 0L,
    val exchangeRateSource: String = "DEFAULT",
    val autoSyncExchangeRate: Boolean = true,
    val converterFormatOptions: CurrencyFormatOptions = CurrencyFormatOptions()
)

data class CurrencyBreakdownTotals(
    val usdIncomeMinor: Long = 0L,
    val usdExpenseMinor: Long = 0L,
    val khrIncomeMinor: Long = 0L,
    val khrExpenseMinor: Long = 0L,
    val combinedIncomeMinor: Long? = null,
    val combinedExpenseMinor: Long? = null,
    val combinedCurrency: CurrencyCode? = null
) {
    val usdBalanceMinor: Long get() = usdIncomeMinor - usdExpenseMinor
    val khrBalanceMinor: Long get() = khrIncomeMinor - khrExpenseMinor
    val combinedBalanceMinor: Long?
        get() = if (combinedIncomeMinor != null && combinedExpenseMinor != null) {
            combinedIncomeMinor - combinedExpenseMinor
        } else null

    val hasUsd: Boolean get() = usdIncomeMinor != 0L || usdExpenseMinor != 0L
    val hasKhr: Boolean get() = khrIncomeMinor != 0L || khrExpenseMinor != 0L
}

data class CategorySlice(
    val categoryId: Long,
    val categoryName: String,
    val localizationKey: String?,
    val iconKey: String,
    val colorHex: Long,
    val amountMinor: Long,
    val currencyCode: CurrencyCode,
    val percentage: Float
)

data class MonthlyComparisonPoint(
    val monthKey: String,
    val label: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val currencyCode: CurrencyCode
)

data class DailySpendPoint(
    val dayOfMonth: Int,
    val expenseMinor: Long
)

data class BudgetAlertEvent(
    val budgetId: Long,
    val categoryName: String,
    val level: BudgetAlertLevel,
    val spentMinor: Long,
    val limitMinor: Long,
    val currencyCode: CurrencyCode,
    val percentage: Int
)

@Serializable
data class BackupCategoryDto(
    val id: Long,
    val name: String,
    val localizationKey: String? = null,
    val type: String,
    val iconKey: String,
    val colorHex: Long,
    val isDefault: Boolean,
    val sortOrder: Int
)

@Serializable
data class BackupTransactionDto(
    val id: Long,
    val title: String,
    val amountMinor: Long,
    val currencyCode: String,
    val type: String,
    val categoryId: Long,
    val timestampMillis: Long,
    val note: String = "",
    val recurringRuleId: Long? = null,
    val recurringExecutionKey: String? = null,
    val walletId: Long? = null
)

@Serializable
data class BackupBudgetDto(
    val id: Long,
    val categoryId: Long? = null,
    val limitMinor: Long,
    val currencyCode: String,
    val monthKey: String,
    val alertThresholdPercent: Int = 80,
    val lastAlertLevelSent: String = "NONE"
)

@Serializable
data class BackupRecurringDto(
    val id: Long,
    val title: String,
    val amountMinor: Long,
    val currencyCode: String,
    val type: String,
    val categoryId: Long,
    val frequency: String,
    val intervalDays: Int = 1,
    val nextDueDateMillis: Long,
    val note: String = "",
    val isPaused: Boolean = false,
    val createdAtMillis: Long,
    val recurrencePattern: String = frequency,
    val dayOfWeek: Int? = null,
    val dayOfMonth: Int? = null,
    val endDateMillis: Long? = null,
    val lastGeneratedAtMillis: Long? = null
)

@Serializable
data class BackupSavingsGoalDto(
    val id: Long,
    val name: String,
    val targetAmountMinor: Long,
    val currentAmountMinor: Long = 0L,
    val currencyCode: String,
    val targetDateMillis: Long? = null,
    val iconKey: String = "savings",
    val colorHex: Long = 0xFFE5E5E5,
    val note: String = "",
    val createdAtMillis: Long
)

@Serializable
data class BackupWalletDto(
    val id: Long,
    val name: String,
    val localizationKey: String? = null,
    val type: String = WalletType.CASH.name,
    val currencyCode: String,
    val initialBalanceMinor: Long = 0L,
    val iconKey: String = "cash",
    val colorHex: Long = 0xFFE5E5E5,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    val createdAtMillis: Long = 0L
)

@Serializable
data class BackupTransferDto(
    val id: Long,
    val fromWalletId: Long,
    val toWalletId: Long,
    val sourceAmountMinor: Long,
    val sourceCurrencyCode: String,
    val targetAmountMinor: Long,
    val targetCurrencyCode: String,
    val exchangeRateUsed: Double? = null,
    val note: String = "",
    val timestampMillis: Long
)

@Serializable
data class BackupPayload(
    val formatVersion: Int = 3,
    val appName: String = "MY MONEY",
    val exportedAtMillis: Long,
    val categories: List<BackupCategoryDto> = emptyList(),
    val transactions: List<BackupTransactionDto> = emptyList(),
    val budgets: List<BackupBudgetDto> = emptyList(),
    val recurringRules: List<BackupRecurringDto> = emptyList(),
    val savingsGoals: List<BackupSavingsGoalDto> = emptyList(),
    val wallets: List<BackupWalletDto> = emptyList(),
    val walletTransfers: List<BackupTransferDto> = emptyList()
)

data class BackupPreview(
    val payload: BackupPayload,
    val transactionCount: Int,
    val categoryCount: Int,
    val budgetCount: Int,
    val recurringCount: Int,
    val savingsGoalCount: Int = 0,
    val walletCount: Int = 0,
    val transferCount: Int = 0
)

data class RestoreSummary(
    val transactionsRestored: Int,
    val categoriesRestored: Int,
    val budgetsRestored: Int,
    val recurringRestored: Int,
    val savingsGoalsRestored: Int = 0,
    val walletsRestored: Int = 0,
    val transfersRestored: Int = 0
)
