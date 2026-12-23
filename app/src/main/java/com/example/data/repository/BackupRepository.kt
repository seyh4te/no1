package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.data.database.MyMoneyDatabase
import com.example.data.entity.BudgetEntity
import com.example.data.entity.CategoryEntity
import com.example.data.entity.RecurringTransactionEntity
import com.example.data.entity.SavingsGoalEntity
import com.example.data.entity.TransactionEntity
import com.example.data.entity.WalletEntity
import com.example.data.entity.WalletTransferEntity
import com.example.domain.model.AppLanguage
import com.example.domain.model.BackupBudgetDto
import com.example.domain.model.BackupCategoryDto
import com.example.domain.model.BackupPayload
import com.example.domain.model.BackupPreview
import com.example.domain.model.BackupRecurringDto
import com.example.domain.model.BackupSavingsGoalDto
import com.example.domain.model.BackupTransactionDto
import com.example.domain.model.BackupTransferDto
import com.example.domain.model.BackupWalletDto
import com.example.domain.model.BudgetAlertLevel
import com.example.domain.model.CurrencyCode
import com.example.domain.model.RecurringFrequency
import com.example.domain.model.RestoreConflictMode
import com.example.domain.model.RestoreSummary
import com.example.domain.model.TransactionType
import com.example.domain.model.WalletType
import java.io.ByteArrayOutputStream
import com.example.utils.CategoryIconMapper
import com.example.utils.CurrencyUtils
import com.example.utils.DateUtils
import com.example.utils.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class BackupRepository(
    private val context: Context,
    private val database: MyMoneyDatabase
) {
    companion object {
        const val MAX_BACKUP_BYTES = 10L * 1024L * 1024L
        private val MONTH_KEY_REGEX = Regex("^\\d{4}-(0[1-9]|1[0-2])$")
    }

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportJsonBackupToString(): String = withContext(Dispatchers.IO) {
        val categories = database.categoryDao().getAll().map {
            BackupCategoryDto(
                id = it.id,
                name = it.name,
                localizationKey = it.localizationKey,
                type = it.type,
                iconKey = it.iconKey,
                colorHex = it.colorHex,
                isDefault = it.isDefault,
                sortOrder = it.sortOrder
            )
        }
        val transactions = database.transactionDao().getAll().map {
            BackupTransactionDto(
                id = it.id,
                title = it.title,
                amountMinor = it.amountMinor,
                currencyCode = it.currencyCode,
                type = it.type,
                categoryId = it.categoryId,
                timestampMillis = it.timestampMillis,
                note = it.note,
                recurringRuleId = it.recurringRuleId,
                recurringExecutionKey = it.recurringExecutionKey,
                walletId = it.walletId
            )
        }
        val budgets = database.budgetDao().getAll().map {
            BackupBudgetDto(
                id = it.id,
                categoryId = it.categoryId,
                limitMinor = it.limitMinor,
                currencyCode = it.currencyCode,
                monthKey = it.monthKey,
                alertThresholdPercent = it.alertThresholdPercent,
                lastAlertLevelSent = it.lastAlertLevelSent
            )
        }
        val recurringRules = database.recurringTransactionDao().getAll().map {
            BackupRecurringDto(
                id = it.id,
                title = it.title,
                amountMinor = it.amountMinor,
                currencyCode = it.currencyCode,
                type = it.type,
                categoryId = it.categoryId,
                frequency = it.frequency,
                intervalDays = it.intervalDays,
                nextDueDateMillis = it.nextDueDateMillis,
                note = it.note,
                isPaused = it.isPaused,
                createdAtMillis = it.createdAtMillis,
                recurrencePattern = it.recurrencePattern,
                dayOfWeek = it.dayOfWeek,
                dayOfMonth = it.dayOfMonth,
                endDateMillis = it.endDateMillis,
                lastGeneratedAtMillis = it.lastGeneratedAtMillis
            )
        }

        val savingsGoals = database.savingsGoalDao().getAll().map {
            BackupSavingsGoalDto(
                id = it.id,
                name = it.name,
                targetAmountMinor = it.targetAmountMinor,
                currentAmountMinor = it.currentAmountMinor,
                currencyCode = it.currencyCode,
                targetDateMillis = it.targetDateMillis,
                iconKey = it.iconKey,
                colorHex = it.colorHex,
                note = it.note,
                createdAtMillis = it.createdAtMillis
            )
        }

        val wallets = database.walletDao().getAll().map {
            BackupWalletDto(
                id = it.id,
                name = it.name,
                localizationKey = it.localizationKey,
                type = it.type,
                currencyCode = it.currencyCode,
                initialBalanceMinor = it.initialBalanceMinor,
                iconKey = it.iconKey,
                colorHex = it.colorHex,
                isDefault = it.isDefault,
                sortOrder = it.sortOrder,
                createdAtMillis = it.createdAtMillis
            )
        }

        val walletTransfers = database.walletTransferDao().getAll().map {
            BackupTransferDto(
                id = it.id,
                fromWalletId = it.fromWalletId,
                toWalletId = it.toWalletId,
                sourceAmountMinor = it.sourceAmountMinor,
                sourceCurrencyCode = it.sourceCurrencyCode,
                targetAmountMinor = it.targetAmountMinor,
                targetCurrencyCode = it.targetCurrencyCode,
                exchangeRateUsed = it.exchangeRateUsed,
                note = it.note,
                timestampMillis = it.timestampMillis
            )
        }

        val payload = BackupPayload(
            formatVersion = 3,
            exportedAtMillis = System.currentTimeMillis(),
            categories = categories,
            transactions = transactions,
            budgets = budgets,
            recurringRules = recurringRules,
            savingsGoals = savingsGoals,
            wallets = wallets,
            walletTransfers = walletTransfers
        )
        json.encodeToString(payload)
    }

    suspend fun exportJsonBackup(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val serialized = exportJsonBackupToString()
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(serialized.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Unable to open output stream")
            Unit
        }
    }

    suspend fun exportCsvReportToString(
        language: AppLanguage = AppLanguage.SYSTEM
    ): String = withContext(Dispatchers.IO) {
        val localizedContext = LocaleHelper.createLocalizedContext(context, language)
        val categoriesById = database.categoryDao().getAll().associateBy { it.id }
        val transactions = database.transactionDao().getAll()

        val sb = StringBuilder()
        // UTF-8 BOM for clean Khmer & Unicode rendering in Excel / spreadsheet tools
        sb.append('\uFEFF')
        sb.appendLine("Date,Type,Title,Category,Amount,Currency,Formatted,Note")

        for (tx in transactions) {
            val category = categoriesById[tx.categoryId]
            val categoryName = if (category != null) {
                CategoryIconMapper.localizedCategoryName(
                    localizedContext,
                    category.name,
                    category.localizationKey
                )
            } else {
                ""
            }
            val currency = runCatching { CurrencyCode.valueOf(tx.currencyCode) }
                .getOrDefault(CurrencyCode.USD)
            val plainAmount = CurrencyUtils.minorToEditableString(tx.amountMinor, currency)
            val formatted = CurrencyUtils.formatMoney(tx.amountMinor, currency)
            val dateStr = DateUtils.formatIsoDate(tx.timestampMillis)

            sb.appendLine(
                listOf(
                    csvCell(dateStr),
                    csvCell(tx.type),
                    csvCell(tx.title),
                    csvCell(categoryName),
                    csvCell(plainAmount),
                    csvCell(tx.currencyCode),
                    csvCell(formatted),
                    csvCell(tx.note)
                ).joinToString(",")
            )
        }
        sb.toString()
    }

    suspend fun exportCsvReport(
        uri: Uri,
        language: AppLanguage = AppLanguage.SYSTEM
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val csv = exportCsvReportToString(language)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(csv.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Unable to open CSV output stream")
            Unit
        }
    }

    fun parseBackupJson(raw: String): Result<BackupPreview> {
        return runCatching {
            require(raw.toByteArray(Charsets.UTF_8).size <= MAX_BACKUP_BYTES) {
                "Backup file exceeds maximum supported size"
            }
            val trimmed = raw.trim()
            val payload = if (trimmed.startsWith("[")) {
                val txList = json.decodeFromString<List<BackupTransactionDto>>(trimmed)
                BackupPayload(
                    exportedAtMillis = System.currentTimeMillis(),
                    transactions = txList
                )
            } else {
                json.decodeFromString<BackupPayload>(trimmed).also {
                    require(it.appName == "MY MONEY" && it.formatVersion >= 1) {
                        "Unsupported backup format"
                    }
                }
            }
            BackupPreview(
                payload = payload,
                transactionCount = payload.transactions.size,
                categoryCount = payload.categories.size,
                budgetCount = payload.budgets.size,
                recurringCount = payload.recurringRules.size,
                savingsGoalCount = payload.savingsGoals.size,
                walletCount = payload.wallets.size,
                transferCount = payload.walletTransfers.size
            )
        }
    }

    suspend fun parseBackupFromUri(uri: Uri): Result<BackupPreview> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var totalRead = 0L
                while (true) {
                    val read = stream.read(buffer)
                    if (read == -1) break
                    totalRead += read
                    require(totalRead <= MAX_BACKUP_BYTES) {
                        "Backup file exceeds maximum supported size"
                    }
                    out.write(buffer, 0, read)
                }
                out.toString(Charsets.UTF_8.name())
            } ?: error("Unable to read selected file")
            parseBackupJson(raw).getOrThrow()
        }
    }

    suspend fun restoreBackup(
        payload: BackupPayload,
        mode: RestoreConflictMode
    ): Result<RestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val categoryDao = database.categoryDao()
            val transactionDao = database.transactionDao()
            val budgetDao = database.budgetDao()
            val recurringDao = database.recurringTransactionDao()
            val savingsGoalDao = database.savingsGoalDao()
            val walletDao = database.walletDao()
            val walletTransferDao = database.walletTransferDao()

            database.withTransaction {
                val categoryIdMap = mutableMapOf<Long, Long>()
                val walletIdMap = mutableMapOf<Long, Long>()
                var categoriesRestored = 0
                var transactionsRestored = 0
                var budgetsRestored = 0
                var recurringRestored = 0
                var savingsGoalsRestored = 0
                var walletsRestored = 0
                var transfersRestored = 0

                if (mode == RestoreConflictMode.REPLACE_ALL) {
                    walletTransferDao.deleteAll()
                    transactionDao.deleteAll()
                    budgetDao.deleteAll()
                    recurringDao.deleteAll()
                    savingsGoalDao.deleteAll()
                    categoryDao.deleteAll()
                    walletDao.deleteAll()

                    for (cat in payload.categories) {
                        val safeName = cat.name.trim()
                        val safeType = runCatching { TransactionType.valueOf(cat.type) }.getOrNull() ?: continue
                        if (safeName.isEmpty()) continue
                        val insertedId = categoryDao.insert(
                            CategoryEntity(
                                id = 0L,
                                name = safeName,
                                localizationKey = cat.localizationKey,
                                type = safeType.name,
                                iconKey = cat.iconKey.ifBlank { "other" },
                                colorHex = cat.colorHex,
                                isDefault = cat.isDefault,
                                sortOrder = cat.sortOrder
                            )
                        )
                        categoryIdMap[cat.id] = insertedId
                        categoriesRestored++
                    }

                    // Ensure defaults are present if backup had empty categories
                    if (categoryDao.count() == 0) {
                        categoryDao.insertAll(MyMoneyDatabase.defaultCategories())
                    }
                } else {
                    val existingCategories = categoryDao.getAll().toMutableList()
                    for (cat in payload.categories) {
                        val safeName = cat.name.trim()
                        val safeType = runCatching { TransactionType.valueOf(cat.type) }.getOrNull() ?: continue
                        if (safeName.isEmpty()) continue
                        val existingMatch = existingCategories.firstOrNull { existing ->
                            (cat.localizationKey != null && existing.localizationKey == cat.localizationKey) ||
                                (existing.name.equals(safeName, ignoreCase = true) && existing.type == safeType.name)
                        }
                        if (existingMatch != null) {
                            categoryIdMap[cat.id] = existingMatch.id
                        } else {
                            val newEntity = CategoryEntity(
                                id = 0L,
                                name = safeName,
                                localizationKey = cat.localizationKey,
                                type = safeType.name,
                                iconKey = cat.iconKey.ifBlank { "other" },
                                colorHex = cat.colorHex,
                                isDefault = cat.isDefault,
                                sortOrder = cat.sortOrder
                            )
                            val newId = categoryDao.insert(newEntity)
                            existingCategories.add(newEntity.copy(id = newId))
                            categoryIdMap[cat.id] = newId
                            categoriesRestored++
                        }
                    }
                }

                // Restore wallets before transactions and transfers
                if (mode == RestoreConflictMode.REPLACE_ALL) {
                    for (w in payload.wallets) {
                        val safeName = w.name.trim()
                        val safeCurrency = runCatching { CurrencyCode.valueOf(w.currencyCode) }.getOrNull() ?: continue
                        val safeType = runCatching { WalletType.valueOf(w.type) }.getOrDefault(WalletType.OTHER)
                        if (safeName.isEmpty()) continue
                        val newId = walletDao.insert(
                            WalletEntity(
                                id = 0L,
                                name = safeName,
                                localizationKey = w.localizationKey,
                                type = safeType.name,
                                currencyCode = safeCurrency.name,
                                initialBalanceMinor = w.initialBalanceMinor,
                                iconKey = w.iconKey.ifBlank { safeType.iconKey },
                                colorHex = w.colorHex,
                                isDefault = w.isDefault,
                                sortOrder = w.sortOrder,
                                createdAtMillis = w.createdAtMillis.coerceAtLeast(0L)
                            )
                        )
                        walletIdMap[w.id] = newId
                        walletsRestored++
                    }
                    if (walletDao.count() == 0) {
                        walletDao.insertAll(MyMoneyDatabase.defaultWallets())
                    }
                } else {
                    val existingWallets = walletDao.getAll().toMutableList()
                    for (w in payload.wallets) {
                        val safeName = w.name.trim()
                        val safeCurrency = runCatching { CurrencyCode.valueOf(w.currencyCode) }.getOrNull() ?: continue
                        val safeType = runCatching { WalletType.valueOf(w.type) }.getOrDefault(WalletType.OTHER)
                        if (safeName.isEmpty()) continue
                        val existingMatch = existingWallets.firstOrNull { existing ->
                            (w.localizationKey != null && existing.localizationKey == w.localizationKey) ||
                                (existing.name.equals(safeName, ignoreCase = true) && existing.currencyCode == safeCurrency.name)
                        }
                        if (existingMatch != null) {
                            walletIdMap[w.id] = existingMatch.id
                        } else {
                            val newEntity = WalletEntity(
                                id = 0L,
                                name = safeName,
                                localizationKey = w.localizationKey,
                                type = safeType.name,
                                currencyCode = safeCurrency.name,
                                initialBalanceMinor = w.initialBalanceMinor,
                                iconKey = w.iconKey.ifBlank { safeType.iconKey },
                                colorHex = w.colorHex,
                                isDefault = w.isDefault,
                                sortOrder = w.sortOrder,
                                createdAtMillis = w.createdAtMillis.coerceAtLeast(0L)
                            )
                            val newId = walletDao.insert(newEntity)
                            existingWallets.add(newEntity.copy(id = newId))
                            walletIdMap[w.id] = newId
                            walletsRestored++
                        }
                    }
                    if (walletDao.count() == 0) {
                        walletDao.insertAll(MyMoneyDatabase.defaultWallets())
                    }
                }

                val fallbackCategories = categoryDao.getAll()
                fun resolveCategoryId(oldId: Long, type: String): Long {
                    return categoryIdMap[oldId]
                        ?: fallbackCategories.firstOrNull { it.id == oldId }?.id
                        ?: fallbackCategories.firstOrNull { it.type == type }?.id
                        ?: fallbackCategories.firstOrNull()?.id
                        ?: 0L
                }

                val fallbackWallets = walletDao.getAll()
                fun resolveWalletId(oldId: Long?, currencyCode: String): Long? {
                    if (oldId != null) {
                        walletIdMap[oldId]?.let { return it }
                    }
                    val preferredKey = if (currencyCode == CurrencyCode.KHR.name) {
                        "wallet_cash_khr"
                    } else {
                        "wallet_cash_usd"
                    }
                    return fallbackWallets.firstOrNull { it.localizationKey == preferredKey }?.id
                        ?: fallbackWallets.firstOrNull { it.isDefault && it.currencyCode == currencyCode }?.id
                        ?: fallbackWallets.firstOrNull { it.currencyCode == currencyCode }?.id
                        ?: fallbackWallets.firstOrNull()?.id
                }

                // Restore recurring rules first so transactions can reference remapped rule IDs if needed
                val existingRules = if (mode == RestoreConflictMode.MERGE_SKIP_DUPLICATES) {
                    recurringDao.getAll()
                } else emptyList()
                val ruleIdMap = mutableMapOf<Long, Long>()

                for (rule in payload.recurringRules) {
                    val safeTitle = rule.title.trim()
                    val safeType = runCatching { TransactionType.valueOf(rule.type) }.getOrNull() ?: continue
                    val safeCurrency = runCatching { CurrencyCode.valueOf(rule.currencyCode) }.getOrNull() ?: continue
                    val safeFreq = runCatching { RecurringFrequency.valueOf(rule.frequency) }.getOrNull() ?: continue
                    if (safeTitle.isEmpty() || rule.amountMinor <= 0L) continue

                    val mappedCatId = resolveCategoryId(rule.categoryId, safeType.name)
                    val safeInterval = rule.intervalDays.coerceAtLeast(1)
                    val duplicate = existingRules.firstOrNull {
                        it.title == safeTitle &&
                            it.amountMinor == rule.amountMinor &&
                            it.currencyCode == safeCurrency.name &&
                            it.frequency == safeFreq.name &&
                            it.type == safeType.name
                    }
                    if (duplicate != null) {
                        ruleIdMap[rule.id] = duplicate.id
                    } else {
                        val newRuleId = recurringDao.insert(
                            RecurringTransactionEntity(
                                id = 0L,
                                title = safeTitle,
                                amountMinor = rule.amountMinor,
                                currencyCode = safeCurrency.name,
                                type = safeType.name,
                                categoryId = mappedCatId,
                                frequency = safeFreq.name,
                                intervalDays = safeInterval,
                                nextDueDateMillis = rule.nextDueDateMillis,
                                note = rule.note.trim(),
                                isPaused = rule.isPaused,
                                createdAtMillis = rule.createdAtMillis.coerceAtLeast(0L),
                                recurrencePattern = rule.recurrencePattern.ifBlank { safeFreq.name },
                                dayOfWeek = rule.dayOfWeek,
                                dayOfMonth = rule.dayOfMonth,
                                endDateMillis = rule.endDateMillis,
                                lastGeneratedAtMillis = rule.lastGeneratedAtMillis
                            )
                        )
                        ruleIdMap[rule.id] = newRuleId
                        recurringRestored++
                    }
                }

                // Restore transactions
                val existingTx = if (mode == RestoreConflictMode.MERGE_SKIP_DUPLICATES) {
                    transactionDao.getAll()
                } else emptyList()

                for (tx in payload.transactions) {
                    val safeTitle = tx.title.trim()
                    val safeType = runCatching { TransactionType.valueOf(tx.type) }.getOrNull() ?: continue
                    val safeCurrency = runCatching { CurrencyCode.valueOf(tx.currencyCode) }.getOrNull() ?: continue
                    if (safeTitle.isEmpty() || tx.amountMinor <= 0L) continue

                    val mappedCatId = resolveCategoryId(tx.categoryId, safeType.name)
                    val mappedRuleId = tx.recurringRuleId?.let { ruleIdMap[it] }
                    val newExecKey = if (tx.recurringExecutionKey != null && mappedRuleId != null) {
                        "${mappedRuleId}_${DateUtils.formatExecutionDayKey(tx.timestampMillis)}"
                    } else {
                        tx.recurringExecutionKey
                    }

                    val isDuplicate = if (mode == RestoreConflictMode.MERGE_SKIP_DUPLICATES) {
                        (newExecKey != null && transactionDao.existsByExecutionKey(newExecKey)) ||
                            existingTx.any {
                                it.timestampMillis == tx.timestampMillis &&
                                    it.amountMinor == tx.amountMinor &&
                                    it.currencyCode == safeCurrency.name &&
                                    it.type == safeType.name &&
                                    it.title == safeTitle
                            }
                    } else false

                    if (!isDuplicate) {
                        val rowId = transactionDao.insertIgnore(
                            TransactionEntity(
                                id = 0L,
                                title = safeTitle,
                                amountMinor = tx.amountMinor,
                                currencyCode = safeCurrency.name,
                                type = safeType.name,
                                categoryId = mappedCatId,
                                timestampMillis = tx.timestampMillis,
                                note = tx.note.trim(),
                                recurringRuleId = mappedRuleId,
                                recurringExecutionKey = newExecKey,
                                walletId = resolveWalletId(tx.walletId, safeCurrency.name)
                            )
                        )
                        if (rowId != -1L) {
                            transactionsRestored++
                        }
                    }
                }

                // Restore budgets
                val existingBudgets = if (mode == RestoreConflictMode.MERGE_SKIP_DUPLICATES) {
                    budgetDao.getAll()
                } else emptyList()

                for (budget in payload.budgets) {
                    if (budget.limitMinor <= 0L) continue
                    val safeCurrency = runCatching { CurrencyCode.valueOf(budget.currencyCode) }.getOrNull() ?: continue
                    if (!MONTH_KEY_REGEX.matches(budget.monthKey)) continue
                    val safeAlertLevel = runCatching { BudgetAlertLevel.valueOf(budget.lastAlertLevelSent) }
                        .getOrDefault(BudgetAlertLevel.NONE)
                    val mappedCatId = if (budget.categoryId == null) {
                        null
                    } else {
                        categoryIdMap[budget.categoryId]
                            ?: resolveCategoryId(budget.categoryId, TransactionType.EXPENSE.name).takeIf { it > 0L }
                    }
                    val isDuplicate = existingBudgets.any {
                        it.monthKey == budget.monthKey &&
                            it.categoryId == mappedCatId &&
                            it.currencyCode == safeCurrency.name
                    }
                    if (!isDuplicate) {
                        budgetDao.insert(
                            BudgetEntity(
                                id = 0L,
                                categoryId = mappedCatId,
                                limitMinor = budget.limitMinor,
                                currencyCode = safeCurrency.name,
                                monthKey = budget.monthKey,
                                alertThresholdPercent = budget.alertThresholdPercent.coerceIn(50, 100),
                                lastAlertLevelSent = safeAlertLevel.name
                            )
                        )
                        budgetsRestored++
                    }
                }

                // Restore savings goals
                val existingGoals = if (mode == RestoreConflictMode.MERGE_SKIP_DUPLICATES) {
                    savingsGoalDao.getAll()
                } else emptyList()

                for (goal in payload.savingsGoals) {
                    val safeName = goal.name.trim()
                    val safeCurrency = runCatching { CurrencyCode.valueOf(goal.currencyCode) }.getOrNull() ?: continue
                    if (safeName.isEmpty() || goal.targetAmountMinor <= 0L) continue

                    val isDuplicate = existingGoals.any {
                        it.name.equals(safeName, ignoreCase = true) &&
                            it.currencyCode == safeCurrency.name &&
                            it.targetAmountMinor == goal.targetAmountMinor
                    }
                    if (!isDuplicate) {
                        savingsGoalDao.insert(
                            SavingsGoalEntity(
                                id = 0L,
                                name = safeName,
                                targetAmountMinor = goal.targetAmountMinor,
                                currentAmountMinor = goal.currentAmountMinor.coerceAtLeast(0L),
                                currencyCode = safeCurrency.name,
                                targetDateMillis = goal.targetDateMillis,
                                iconKey = goal.iconKey.ifBlank { "savings" },
                                colorHex = goal.colorHex,
                                note = goal.note.trim(),
                                createdAtMillis = goal.createdAtMillis.coerceAtLeast(0L)
                            )
                        )
                        savingsGoalsRestored++
                    }
                }

                // Restore wallet transfers
                val existingTransfers = if (mode == RestoreConflictMode.MERGE_SKIP_DUPLICATES) {
                    walletTransferDao.getAll()
                } else emptyList()

                for (transfer in payload.walletTransfers) {
                    val safeSourceCurr = runCatching { CurrencyCode.valueOf(transfer.sourceCurrencyCode) }.getOrNull() ?: continue
                    val safeTargetCurr = runCatching { CurrencyCode.valueOf(transfer.targetCurrencyCode) }.getOrNull() ?: continue
                    if (transfer.sourceAmountMinor <= 0L || transfer.targetAmountMinor <= 0L) continue

                    val mappedFromId = walletIdMap[transfer.fromWalletId]
                        ?: fallbackWallets.firstOrNull { it.id == transfer.fromWalletId }?.id
                        ?: continue
                    val mappedToId = walletIdMap[transfer.toWalletId]
                        ?: fallbackWallets.firstOrNull { it.id == transfer.toWalletId }?.id
                        ?: continue
                    if (mappedFromId == mappedToId) continue

                    val isDuplicate = existingTransfers.any {
                        it.fromWalletId == mappedFromId &&
                            it.toWalletId == mappedToId &&
                            it.sourceAmountMinor == transfer.sourceAmountMinor &&
                            it.targetAmountMinor == transfer.targetAmountMinor &&
                            it.timestampMillis == transfer.timestampMillis
                    }
                    if (!isDuplicate) {
                        walletTransferDao.insert(
                            WalletTransferEntity(
                                id = 0L,
                                fromWalletId = mappedFromId,
                                toWalletId = mappedToId,
                                sourceAmountMinor = transfer.sourceAmountMinor,
                                sourceCurrencyCode = safeSourceCurr.name,
                                targetAmountMinor = transfer.targetAmountMinor,
                                targetCurrencyCode = safeTargetCurr.name,
                                exchangeRateUsed = transfer.exchangeRateUsed?.takeIf { it.isFinite() && it > 0.0 },
                                note = transfer.note.trim(),
                                timestampMillis = transfer.timestampMillis
                            )
                        )
                        transfersRestored++
                    }
                }

                RestoreSummary(
                    transactionsRestored = transactionsRestored,
                    categoriesRestored = categoriesRestored,
                    budgetsRestored = budgetsRestored,
                    recurringRestored = recurringRestored,
                    savingsGoalsRestored = savingsGoalsRestored,
                    walletsRestored = walletsRestored,
                    transfersRestored = transfersRestored
                )
            }
        }
    }

    private fun csvCell(raw: String): String {
        val trimmedLeading = raw.trimStart { it == ' ' }
        val neutralized = if (trimmedLeading.isNotEmpty() &&
            trimmedLeading[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')
        ) {
            "'$raw"
        } else {
            raw
        }
        val escaped = neutralized.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
