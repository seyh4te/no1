package com.example.ui.navigation

import com.example.domain.model.TransactionType
import kotlinx.serialization.Serializable

@Serializable
sealed class AppRoute {
    @Serializable
    data object Splash : AppRoute()

    @Serializable
    data object Onboarding : AppRoute()

    @Serializable
    data object Home : AppRoute()

    @Serializable
    data object History : AppRoute()

    @Serializable
    data class AddTransaction(val initialType: String = TransactionType.EXPENSE.name) : AppRoute()

    @Serializable
    data class EditTransaction(val transactionId: Long) : AppRoute()

    @Serializable
    data object Statistics : AppRoute()

    @Serializable
    data object Budgets : AppRoute()

    @Serializable
    data object Categories : AppRoute()

    @Serializable
    data object Recurring : AppRoute()

    @Serializable
    data object SavingsGoals : AppRoute()

    @Serializable
    data object CurrencyConverter : AppRoute()

    @Serializable
    data object Wallets : AppRoute()

    @Serializable
    data object Settings : AppRoute()
}
