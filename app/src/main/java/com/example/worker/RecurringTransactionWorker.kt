package com.example.worker

import android.content.Context
import androidx.work.Configuration
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.database.MyMoneyDatabase
import com.example.data.local.PreferencesDataStore
import com.example.data.repository.MoneyRepository
import com.example.utils.DateUtils
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class RecurringTransactionWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val db = MyMoneyDatabase.getInstance(applicationContext)
            val repo = MoneyRepository(applicationContext, db)
            repo.ensureDefaultCategoriesSeeded()
            val generated = repo.processDueRecurringTransactions()
            if (generated > 0) {
                val prefs = PreferencesDataStore(applicationContext).preferencesFlow.first()
                repo.evaluateAndNotifyBudgetAlerts(
                    monthKeys = listOf(DateUtils.currentMonthKey()),
                    preferences = prefs
                )
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "my_money_recurring_daily_work"
        private const val IMMEDIATE_WORK_NAME = "my_money_recurring_immediate_sync"

        fun schedule(context: Context) {
            runCatching {
                val appContext = ensureWorkManagerInitialized(context)
                val request = PeriodicWorkRequestBuilder<RecurringTransactionWorker>(
                    1, TimeUnit.DAYS
                ).build()
                WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            }
        }

        fun enqueueImmediateRun(context: Context) {
            runCatching {
                val appContext = ensureWorkManagerInitialized(context)
                val request = OneTimeWorkRequestBuilder<RecurringTransactionWorker>().build()
                WorkManager.getInstance(appContext).enqueueUniqueWork(
                    IMMEDIATE_WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    request
                )
            }
        }

        private fun ensureWorkManagerInitialized(context: Context): Context {
            val appContext = context.applicationContext
            if (!WorkManager.isInitialized()) {
                WorkManager.initialize(
                    appContext,
                    Configuration.Builder().build()
                )
            }
            return appContext
        }
    }
}
