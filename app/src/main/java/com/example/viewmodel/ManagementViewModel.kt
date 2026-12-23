package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.entity.CategoryEntity
import com.example.data.entity.RecurringTransactionEntity
import com.example.data.local.PreferencesDataStore
import com.example.data.repository.BackupRepository
import com.example.data.repository.MoneyRepository
import com.example.domain.model.BackupPreview
import com.example.domain.model.CurrencyCode
import com.example.domain.model.RecurringFrequency
import com.example.domain.model.RestoreConflictMode
import com.example.domain.model.TransactionType
import com.example.domain.model.UserPreferences
import com.example.utils.DateUtils
import com.example.utils.LocaleHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ManagementViewModel(
    private val application: Application,
    private val moneyRepository: MoneyRepository,
    private val backupRepository: BackupRepository,
    private val preferencesDataStore: PreferencesDataStore
) : ViewModel() {

    val categories: StateFlow<List<CategoryEntity>> = moneyRepository.allCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recurringRules: StateFlow<List<RecurringTransactionEntity>> = moneyRepository.allRecurringRules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<UserPreferences> = preferencesDataStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    private val _pendingRestorePreview = MutableStateFlow<BackupPreview?>(null)
    val pendingRestorePreview: StateFlow<BackupPreview?> = _pendingRestorePreview.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private suspend fun localizedContext(): android.content.Context {
        val lang = preferencesDataStore.preferencesFlow.first().language
        return LocaleHelper.createLocalizedContext(application, lang)
    }

    fun saveCategory(
        id: Long = 0L,
        name: String,
        type: TransactionType,
        iconKey: String,
        colorHex: Long
    ) {
        viewModelScope.launch {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) return@launch
            moneyRepository.saveCategory(
                CategoryEntity(
                    id = id,
                    name = trimmed,
                    localizationKey = null,
                    type = type.name,
                    iconKey = iconKey,
                    colorHex = colorHex,
                    isDefault = false,
                    sortOrder = 100
                )
            )
        }
    }

    fun deleteCustomCategory(category: CategoryEntity) {
        viewModelScope.launch {
            val deleted = moneyRepository.deleteCustomCategorySafely(category)
            val ctx = localizedContext()
            _statusMessage.value = if (deleted) {
                ctx.getString(R.string.categories_in_use_reassigned)
            } else {
                ctx.getString(R.string.categories_delete_blocked)
            }
        }
    }

    fun saveRecurringRule(
        id: Long = 0L,
        title: String,
        amountMinor: Long,
        currency: CurrencyCode,
        type: TransactionType,
        categoryId: Long,
        frequency: RecurringFrequency,
        intervalDays: Int,
        nextDueDateMillis: Long,
        note: String,
        endDateMillis: Long? = null
    ) {
        viewModelScope.launch {
            val safeInterval = intervalDays.coerceAtLeast(1)
            val patternInfo = com.example.utils.DateUtils.buildRecurrencePattern(
                frequency = frequency,
                intervalDays = safeInterval,
                anchorMillis = nextDueDateMillis
            )
            val existing = if (id > 0L) moneyRepository.getRecurringRuleById(id) else null
            moneyRepository.saveRecurringRule(
                RecurringTransactionEntity(
                    id = id,
                    title = title.trim(),
                    amountMinor = amountMinor,
                    currencyCode = currency.name,
                    type = type.name,
                    categoryId = categoryId,
                    frequency = frequency.name,
                    intervalDays = safeInterval,
                    nextDueDateMillis = nextDueDateMillis,
                    note = note.trim(),
                    isPaused = existing?.isPaused ?: false,
                    createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis(),
                    recurrencePattern = patternInfo.pattern,
                    dayOfWeek = patternInfo.dayOfWeek,
                    dayOfMonth = patternInfo.dayOfMonth,
                    endDateMillis = endDateMillis,
                    lastGeneratedAtMillis = existing?.lastGeneratedAtMillis
                )
            )
            val generated = moneyRepository.processDueRecurringTransactions()
            if (generated > 0) {
                val prefs = preferencesDataStore.preferencesFlow.first()
                moneyRepository.evaluateAndNotifyBudgetAlerts(
                    monthKeys = listOf(DateUtils.currentMonthKey()),
                    preferences = prefs
                )
            }
            com.example.worker.RecurringTransactionWorker.enqueueImmediateRun(application)
            _statusMessage.value = localizedContext().getString(R.string.recurring_rule_saved_msg)
        }
    }

    fun toggleRecurringPaused(rule: RecurringTransactionEntity) {
        viewModelScope.launch {
            moneyRepository.setRecurringPaused(rule, !rule.isPaused)
        }
    }

    fun deleteRecurringRule(id: Long) {
        viewModelScope.launch {
            moneyRepository.deleteRecurringRule(id)
            _statusMessage.value = localizedContext().getString(R.string.recurring_rule_deleted_msg)
        }
    }

    fun processDueRecurringNow() {
        viewModelScope.launch {
            _isBusy.value = true
            val count = moneyRepository.processDueRecurringTransactions()
            if (count > 0) {
                val prefs = preferencesDataStore.preferencesFlow.first()
                moneyRepository.evaluateAndNotifyBudgetAlerts(
                    monthKeys = listOf(DateUtils.currentMonthKey()),
                    preferences = prefs
                )
            }
            com.example.worker.RecurringTransactionWorker.enqueueImmediateRun(application)
            _isBusy.value = false
            _statusMessage.value = localizedContext().getString(R.string.recurring_processed_msg, count)
        }
    }

    fun exportJsonBackup(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = backupRepository.exportJsonBackup(uri)
            _isBusy.value = false
            val ctx = localizedContext()
            _statusMessage.value = result.fold(
                onSuccess = { ctx.getString(R.string.backup_success_msg) },
                onFailure = { ctx.getString(R.string.backup_error_msg, it.localizedMessage ?: "Error") }
            )
        }
    }

    fun exportCsvReport(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val lang = preferencesDataStore.preferencesFlow.first().language
            val result = backupRepository.exportCsvReport(uri, lang)
            _isBusy.value = false
            val ctx = localizedContext()
            _statusMessage.value = result.fold(
                onSuccess = { ctx.getString(R.string.export_csv_success_msg) },
                onFailure = { ctx.getString(R.string.backup_error_msg, it.localizedMessage ?: "Error") }
            )
        }
    }

    fun inspectBackupFile(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = backupRepository.parseBackupFromUri(uri)
            _isBusy.value = false
            val ctx = localizedContext()
            result.fold(
                onSuccess = { _pendingRestorePreview.value = it },
                onFailure = { _statusMessage.value = ctx.getString(R.string.restore_invalid_file) }
            )
        }
    }

    fun confirmRestore(mode: RestoreConflictMode) {
        val preview = _pendingRestorePreview.value ?: return
        _pendingRestorePreview.value = null
        viewModelScope.launch {
            _isBusy.value = true
            val result = backupRepository.restoreBackup(preview.payload, mode)
            _isBusy.value = false
            val ctx = localizedContext()
            _statusMessage.value = result.fold(
                onSuccess = { summary ->
                    ctx.getString(
                        R.string.restore_success_msg,
                        summary.transactionsRestored,
                        summary.categoriesRestored,
                        summary.budgetsRestored,
                        summary.recurringRestored
                    )
                },
                onFailure = { ctx.getString(R.string.backup_error_msg, it.localizedMessage ?: "Error") }
            )
        }
    }

    fun dismissRestorePreview() {
        _pendingRestorePreview.value = null
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
