package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.MyMoneyApplication

class MyMoneyViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val app = application as MyMoneyApplication
        return when {
            modelClass.isAssignableFrom(MainViewModel::class.java) -> {
                MainViewModel(app.preferencesDataStore, app.moneyRepository) as T
            }
            modelClass.isAssignableFrom(HomeViewModel::class.java) -> {
                HomeViewModel(app, app.moneyRepository, app.preferencesDataStore) as T
            }
            modelClass.isAssignableFrom(TransactionViewModel::class.java) -> {
                TransactionViewModel(app, app.moneyRepository, app.preferencesDataStore) as T
            }
            modelClass.isAssignableFrom(StatisticsViewModel::class.java) -> {
                StatisticsViewModel(app, app.moneyRepository, app.preferencesDataStore) as T
            }
            modelClass.isAssignableFrom(BudgetViewModel::class.java) -> {
                BudgetViewModel(app, app.moneyRepository, app.preferencesDataStore) as T
            }
            modelClass.isAssignableFrom(SavingsGoalsViewModel::class.java) -> {
                SavingsGoalsViewModel(app.moneyRepository, app.preferencesDataStore) as T
            }
            modelClass.isAssignableFrom(ManagementViewModel::class.java) -> {
                ManagementViewModel(app, app.moneyRepository, app.backupRepository, app.preferencesDataStore) as T
            }
            modelClass.isAssignableFrom(CurrencyConverterViewModel::class.java) -> {
                CurrencyConverterViewModel(app.preferencesDataStore, app.exchangeRateRepository) as T
            }
            modelClass.isAssignableFrom(WalletsViewModel::class.java) -> {
                WalletsViewModel(app, app.moneyRepository, app.preferencesDataStore) as T
            }
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
