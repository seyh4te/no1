package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.R
import com.example.data.database.MyMoneyDatabase
import com.example.data.entity.BudgetEntity
import com.example.data.entity.CategoryEntity
import com.example.data.entity.RecurringTransactionEntity
import com.example.data.entity.SavingsGoalEntity
import com.example.data.entity.TransactionEntity
import com.example.data.entity.WalletEntity
import com.example.data.entity.WalletTransferEntity
import com.example.domain.model.AppLanguage
import com.example.domain.model.BudgetAlertEvent
import com.example.domain.model.BudgetAlertLevel
import com.example.domain.model.CurrencyCode
import com.example.domain.model.RecurringFrequency
import com.example.domain.model.TransactionType
import com.example.domain.model.UserPreferences
import com.example.utils.BudgetNotificationHelper
import com.example.utils.CategoryIconMapper
import com.example.utils.DateUtils
import com.example.utils.LocaleHelper
import kotlinx.coroutines.flow.Flow

class MoneyRepository(
    private val context: Context,
    private val database: MyMoneyDatabase
) {
    private val categoryDao = database.categoryDao()
    private val transactionDao = database.transactionDao()
    private val budgetDao = database.budgetDao()
    private val recurringDao = database.recurringTransactionDao()
    private val savingsGoalDao = database.savingsGoalDao()
    private val walletDao = database.walletDao()
    private val walletTransferDao = database.walletTransferDao()

    val allCategories: Flow<List<CategoryEntity>> = categoryDao.observeAll()
    val allTransactions: Flow<List<TransactionEntity>> = transactionDao.observeAll()
    val allBudgets: Flow<List<BudgetEntity>> = budgetDao.observeAll()
    val allRecurringRules: Flow<List<RecurringTransactionEntity>> = recurringDao.observeAll()
    val allSavingsGoals: Flow<List<SavingsGoalEntity>> = savingsGoalDao.observeAll()
    val allWallets: Flow<List<WalletEntity>> = walletDao.observeAll()
    val allWalletTransfers: Flow<List<WalletTransferEntity>> = walletTransferDao.observeAll()

    fun observeTransactionsInRange(startMillis: Long, endMillis: Long): Flow<List<TransactionEntity>> {
        return transactionDao.observeByDateRange(startMillis, endMillis)
    }

    fun observeBudgetsForMonth(monthKey: String): Flow<List<BudgetEntity>> {
        return budgetDao.observeByMonth(monthKey)
    }

    suspend fun ensureDefaultCategoriesSeeded() {
        database.withTransaction {
            if (categoryDao.count() == 0) {
                categoryDao.insertAll(MyMoneyDatabase.defaultCategories())
            }
        }
    }

    suspend fun ensureDefaultWalletsSeeded() {
        database.withTransaction {
            if (walletDao.count() == 0) {
                walletDao.insertAll(MyMoneyDatabase.defaultWallets())
            }
        }
    }

    suspend fun getWalletById(id: Long): WalletEntity? = walletDao.getById(id)

    suspend fun resolveDefaultWalletId(currencyCode: String): Long? {
        val preferredKey = if (currencyCode == CurrencyCode.KHR.name) {
            "wallet_cash_khr"
        } else {
            "wallet_cash_usd"
        }
        walletDao.getByLocalizationKey(preferredKey)?.let { return it.id }
        val wallets = walletDao.getAll()
        return wallets.firstOrNull { it.isDefault && it.currencyCode == currencyCode }?.id
            ?: wallets.firstOrNull { it.currencyCode == currencyCode }?.id
            ?: wallets.firstOrNull()?.id
    }

    suspend fun saveWallet(wallet: WalletEntity): Long {
        val sanitized = wallet.copy(
            name = wallet.name.trim(),
            iconKey = wallet.iconKey.ifBlank { "wallet" }
        )
        require(sanitized.name.isNotEmpty()) { "Wallet name cannot be blank" }
        return if (sanitized.id == 0L) {
            walletDao.insert(sanitized)
        } else {
            walletDao.update(sanitized)
            sanitized.id
        }
    }

    suspend fun deleteWalletSafely(wallet: WalletEntity): Boolean {
        return database.withTransaction {
            if (walletDao.count() <= 1) return@withTransaction false
            val remaining = walletDao.getAll().filter { it.id != wallet.id }
            if (remaining.isEmpty()) return@withTransaction false
            val preferredKey = if (wallet.currencyCode == CurrencyCode.KHR.name) {
                "wallet_cash_khr"
            } else {
                "wallet_cash_usd"
            }
            val fallback = remaining.firstOrNull { it.localizationKey == preferredKey }
                ?: remaining.firstOrNull { it.isDefault && it.currencyCode == wallet.currencyCode }
                ?: remaining.firstOrNull { it.currencyCode == wallet.currencyCode }
                ?: remaining.first()

            transactionDao.reassignWallet(wallet.id, fallback.id)
            walletTransferDao.reassignFromWallet(wallet.id, fallback.id)
            walletTransferDao.reassignToWallet(wallet.id, fallback.id)
            walletTransferDao.deleteSelfTransfers()
            walletDao.delete(wallet)
            true
        }
    }

    suspend fun createWalletTransfer(
        fromWalletId: Long,
        toWalletId: Long,
        sourceAmountMinor: Long,
        targetAmountMinor: Long,
        exchangeRateUsed: Double? = null,
        note: String = "",
        timestampMillis: Long = System.currentTimeMillis()
    ): Long? {
        if (fromWalletId == toWalletId || sourceAmountMinor <= 0L || targetAmountMinor <= 0L) {
            return null
        }
        return database.withTransaction {
            val fromWallet = walletDao.getById(fromWalletId) ?: return@withTransaction null
            val toWallet = walletDao.getById(toWalletId) ?: return@withTransaction null
            val safeRate = exchangeRateUsed?.takeIf { it.isFinite() && it > 0.0 }
            walletTransferDao.insert(
                WalletTransferEntity(
                    id = 0L,
                    fromWalletId = fromWallet.id,
                    toWalletId = toWallet.id,
                    sourceAmountMinor = sourceAmountMinor,
                    sourceCurrencyCode = fromWallet.currencyCode,
                    targetAmountMinor = targetAmountMinor,
                    targetCurrencyCode = toWallet.currencyCode,
                    exchangeRateUsed = safeRate,
                    note = note.trim(),
                    timestampMillis = timestampMillis
                )
            )
        }
    }

    suspend fun deleteWalletTransfer(id: Long) {
        walletTransferDao.deleteById(id)
    }

    suspend fun getTransactionById(id: Long): TransactionEntity? = transactionDao.getById(id)

    suspend fun saveTransaction(transaction: TransactionEntity): Long {
        val savedId = if (transaction.id == 0L) {
            transactionDao.insert(transaction)
        } else {
            transactionDao.update(transaction)
            transaction.id
        }
        return savedId
    }

    suspend fun deleteTransaction(id: Long) {
        transactionDao.deleteById(id)
    }

    suspend fun saveCategory(category: CategoryEntity): Long {
        return if (category.id == 0L) {
            categoryDao.insert(category)
        } else {
            categoryDao.update(category)
            category.id
        }
    }

    suspend fun deleteCustomCategorySafely(category: CategoryEntity): Boolean {
        if (category.isDefault) return false
        return database.withTransaction {
            val fallbackKey = if (category.type == TransactionType.INCOME.name) {
                "cat_other_income"
            } else {
                "cat_other_expense"
            }
            val fallback = categoryDao.getByLocalizationKey(fallbackKey)
                ?: categoryDao.getAll().firstOrNull { it.type == category.type && it.id != category.id }
            if (fallback != null) {
                transactionDao.reassignCategory(category.id, fallback.id)
                recurringDao.reassignCategory(category.id, fallback.id)
                categoryDao.delete(category)
                true
            } else {
                false
            }
        }
    }

    suspend fun getBudgetById(id: Long): BudgetEntity? = budgetDao.getById(id)

    suspend fun getBudgetByScope(
        monthKey: String,
        categoryId: Long?,
        currencyCode: String
    ): BudgetEntity? = budgetDao.getByScope(monthKey, categoryId, currencyCode)

    suspend fun saveBudget(budget: BudgetEntity): Long {
        return if (budget.id == 0L) {
            budgetDao.insert(budget)
        } else {
            budgetDao.update(budget)
            budget.id
        }
    }

    suspend fun deleteBudget(id: Long) {
        budgetDao.deleteById(id)
    }

    suspend fun getRecurringRuleById(id: Long): RecurringTransactionEntity? = recurringDao.getById(id)

    suspend fun saveRecurringRule(rule: RecurringTransactionEntity): Long {
        return if (rule.id == 0L) {
            recurringDao.insert(rule)
        } else {
            recurringDao.update(rule)
            rule.id
        }
    }

    suspend fun setRecurringPaused(rule: RecurringTransactionEntity, paused: Boolean) {
        recurringDao.update(rule.copy(isPaused = paused))
    }

    suspend fun deleteRecurringRule(id: Long) {
        recurringDao.deleteById(id)
    }

    suspend fun getSavingsGoalById(id: Long): SavingsGoalEntity? = savingsGoalDao.getById(id)

    suspend fun saveSavingsGoal(goal: SavingsGoalEntity): Long {
        val sanitized = goal.copy(
            targetAmountMinor = goal.targetAmountMinor.coerceAtLeast(1L),
            currentAmountMinor = goal.currentAmountMinor.coerceAtLeast(0L)
        )
        return if (sanitized.id == 0L) {
            savingsGoalDao.insert(sanitized)
        } else {
            savingsGoalDao.update(sanitized)
            sanitized.id
        }
    }

    suspend fun contributeToSavingsGoal(goalId: Long, deltaMinor: Long): SavingsGoalEntity? {
        return database.withTransaction {
            val existing = savingsGoalDao.getById(goalId) ?: return@withTransaction null
            val current = existing.currentAmountMinor.coerceAtLeast(0L)
            val nextAmount = when {
                deltaMinor >= 0L -> if (current > Long.MAX_VALUE - deltaMinor) Long.MAX_VALUE else current + deltaMinor
                else -> (current + deltaMinor).coerceAtLeast(0L)
            }
            val updated = existing.copy(currentAmountMinor = nextAmount)
            savingsGoalDao.update(updated)
            updated
        }
    }

    suspend fun deleteSavingsGoal(id: Long) {
        savingsGoalDao.deleteById(id)
    }

    /**
     * Generates due recurring transactions up to [nowMillis] without duplicates.
     * Uses deterministic recurringExecutionKey backed by a unique SQLite index.
     */
    suspend fun processDueRecurringTransactions(nowMillis: Long = System.currentTimeMillis()): Int {
        val endOfToday = DateUtils.dayRangeMillis(nowMillis).second
        var generatedCount = 0

        database.withTransaction {
            val dueRules = recurringDao.getDueRules(endOfToday)
            for (rule in dueRules) {
                val freq = runCatching { RecurringFrequency.valueOf(rule.frequency) }
                    .getOrDefault(RecurringFrequency.MONTHLY)
                val effectiveEndMillis = rule.endDateMillis?.let { DateUtils.dayRangeMillis(it).second }
                var currentDue = rule.nextDueDateMillis
                var iterations = 0
                val maxCatchUpIterations = 366
                var ruleGenerated = 0

                while (currentDue <= endOfToday &&
                    (effectiveEndMillis == null || currentDue <= effectiveEndMillis) &&
                    iterations < maxCatchUpIterations
                ) {
                    val execKey = "${rule.id}_${DateUtils.formatExecutionDayKey(currentDue)}"
                    val defaultWalletId = resolveDefaultWalletId(rule.currencyCode)
                    val row = TransactionEntity(
                        title = rule.title,
                        amountMinor = rule.amountMinor,
                        currencyCode = rule.currencyCode,
                        type = rule.type,
                        categoryId = rule.categoryId,
                        timestampMillis = currentDue,
                        note = rule.note,
                        recurringRuleId = rule.id,
                        recurringExecutionKey = execKey,
                        walletId = defaultWalletId
                    )
                    val insertedId = transactionDao.insertIgnore(row)
                    if (insertedId != -1L) {
                        generatedCount++
                        ruleGenerated++
                    }
                    currentDue = DateUtils.computeNextDueDate(
                        currentDueMillis = currentDue,
                        frequency = freq,
                        intervalDays = rule.intervalDays,
                        dayOfMonth = rule.dayOfMonth,
                        dayOfWeek = rule.dayOfWeek
                    )
                    iterations++
                }

                val reachedEnd = effectiveEndMillis != null && currentDue > effectiveEndMillis
                if (currentDue != rule.nextDueDateMillis || ruleGenerated > 0 || reachedEnd) {
                    recurringDao.update(
                        rule.copy(
                            nextDueDateMillis = currentDue,
                            lastGeneratedAtMillis = if (ruleGenerated > 0) nowMillis else rule.lastGeneratedAtMillis,
                            isPaused = if (reachedEnd) true else rule.isPaused
                        )
                    )
                }
            }
        }
        return generatedCount
    }

    /**
     * Checks budgets for [monthKey] and returns newly crossed alert events
     * (approaching threshold such as 80%, or 100% reached/exceeded).
     */
    suspend fun evaluateBudgetAlerts(
        monthKey: String = DateUtils.currentMonthKey(),
        language: AppLanguage = AppLanguage.SYSTEM
    ): List<BudgetAlertEvent> {
        val (startMillis, endMillis) = DateUtils.monthRangeMillis(monthKey)
        val budgets = budgetDao.getByMonth(monthKey)
        if (budgets.isEmpty()) return emptyList()

        val localizedContext = LocaleHelper.createLocalizedContext(context, language)
        val monthExpenses = transactionDao.getByDateRange(startMillis, endMillis)
            .filter { it.type == TransactionType.EXPENSE.name }
        val overallByCurrency = HashMap<String, Long>(4)
        val byCurrencyAndCategory = HashMap<Pair<String, Long>, Long>(monthExpenses.size.coerceAtLeast(4))
        for (tx in monthExpenses) {
            overallByCurrency[tx.currencyCode] = (overallByCurrency[tx.currencyCode] ?: 0L) + tx.amountMinor
            val key = tx.currencyCode to tx.categoryId
            byCurrencyAndCategory[key] = (byCurrencyAndCategory[key] ?: 0L) + tx.amountMinor
        }
        val categoriesById = categoryDao.getAll().associateBy { it.id }

        val triggeredEvents = mutableListOf<BudgetAlertEvent>()

        for (budget in budgets) {
            if (budget.limitMinor <= 0L) continue
            val spentMinor = if (budget.categoryId == null) {
                overallByCurrency[budget.currencyCode] ?: 0L
            } else {
                byCurrencyAndCategory[budget.currencyCode to budget.categoryId] ?: 0L
            }

            val percent = (((spentMinor.toDouble() * 100.0) / budget.limitMinor.toDouble()) + 1e-9).toInt()
            val newLevel = when {
                spentMinor >= budget.limitMinor -> BudgetAlertLevel.EXCEEDED
                percent >= budget.alertThresholdPercent -> BudgetAlertLevel.APPROACHING
                else -> BudgetAlertLevel.NONE
            }

            val prevLevel = runCatching { BudgetAlertLevel.valueOf(budget.lastAlertLevelSent) }
                .getOrDefault(BudgetAlertLevel.NONE)

            if (newLevel != prevLevel) {
                budgetDao.update(budget.copy(lastAlertLevelSent = newLevel.name))
                if (newLevel.ordinal > prevLevel.ordinal &&
                    (newLevel == BudgetAlertLevel.APPROACHING || newLevel == BudgetAlertLevel.EXCEEDED)
                ) {
                    val catName = if (budget.categoryId == null) {
                        localizedContext.getString(R.string.budgets_overall_monthly)
                    } else {
                        val cat = categoriesById[budget.categoryId]
                        if (cat != null) {
                            CategoryIconMapper.localizedCategoryName(
                                localizedContext,
                                cat.name,
                                cat.localizationKey
                            )
                        } else {
                            localizedContext.getString(R.string.cat_other_expense)
                        }
                    }
                    val currency = runCatching { CurrencyCode.valueOf(budget.currencyCode) }
                        .getOrDefault(CurrencyCode.USD)
                    triggeredEvents.add(
                        BudgetAlertEvent(
                            budgetId = budget.id,
                            categoryName = catName,
                            level = newLevel,
                            spentMinor = spentMinor,
                            limitMinor = budget.limitMinor,
                            currencyCode = currency,
                            percentage = percent
                        )
                    )
                }
            }
        }
        return triggeredEvents
    }

    suspend fun evaluateAndNotifyBudgetAlerts(
        monthKeys: Collection<String>,
        preferences: UserPreferences
    ): List<BudgetAlertEvent> {
        val allAlerts = monthKeys.distinct().flatMap { mk ->
            evaluateBudgetAlerts(monthKey = mk, language = preferences.language)
        }
        if (preferences.budgetNotificationsEnabled && allAlerts.isNotEmpty()) {
            BudgetNotificationHelper.notifyBudgetAlerts(
                context = context,
                events = allAlerts,
                language = preferences.language
            )
        }
        return allAlerts
    }
}
