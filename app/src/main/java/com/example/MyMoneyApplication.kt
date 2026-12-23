package com.example

import android.app.Application
import androidx.work.Configuration
import com.example.data.database.MyMoneyDatabase
import com.example.data.local.PreferencesDataStore
import com.example.data.repository.BackupRepository
import com.example.data.repository.ExchangeRateRepository
import com.example.data.repository.MoneyRepository
import com.example.utils.BudgetNotificationHelper
import com.example.utils.DateUtils
import com.example.worker.RecurringTransactionWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MyMoneyApplication : Application(), Configuration.Provider {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: MyMoneyDatabase by lazy { MyMoneyDatabase.getInstance(this) }
    val preferencesDataStore: PreferencesDataStore by lazy { PreferencesDataStore(this) }
    val moneyRepository: MoneyRepository by lazy { MoneyRepository(this, database) }
    val backupRepository: BackupRepository by lazy { BackupRepository(this, database) }
    val exchangeRateRepository: ExchangeRateRepository by lazy { ExchangeRateRepository(preferencesDataStore) }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        BudgetNotificationHelper.ensureChannel(this)
        RecurringTransactionWorker.schedule(this)
        appScope.launch {
            moneyRepository.ensureDefaultCategoriesSeeded()
            moneyRepository.ensureDefaultWalletsSeeded()
            val generated = moneyRepository.processDueRecurringTransactions()
            if (generated > 0) {
                val prefs = preferencesDataStore.preferencesFlow.first()
                moneyRepository.evaluateAndNotifyBudgetAlerts(
                    monthKeys = listOf(DateUtils.currentMonthKey()),
                    preferences = prefs
                )
            }
        }
    }
}
