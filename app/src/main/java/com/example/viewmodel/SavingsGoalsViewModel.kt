package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.entity.SavingsGoalEntity
import com.example.data.local.PreferencesDataStore
import com.example.data.repository.MoneyRepository
import com.example.domain.model.CurrencyCode
import com.example.domain.model.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SavingsGoalItemUi(
    val entity: SavingsGoalEntity,
    val currency: CurrencyCode,
    val remainingMinor: Long,
    val progressFraction: Float,
    val percentage: Int,
    val isCompleted: Boolean
) {
    companion object {
        fun fromEntity(entity: SavingsGoalEntity): SavingsGoalItemUi {
            val target = entity.targetAmountMinor.coerceAtLeast(1L)
            val current = entity.currentAmountMinor.coerceAtLeast(0L)
            val currency = runCatching { CurrencyCode.valueOf(entity.currencyCode) }
                .getOrDefault(CurrencyCode.USD)
            val pct = (((current.toDouble() * 100.0) / target.toDouble()) + 1e-9).toInt()
            return SavingsGoalItemUi(
                entity = entity,
                currency = currency,
                remainingMinor = (target - current).coerceAtLeast(0L),
                progressFraction = (current.toFloat() / target.toFloat()).coerceIn(0f, 1f),
                percentage = pct,
                isCompleted = current >= target
            )
        }
    }
}

data class SavingsGoalsUiState(
    val goals: List<SavingsGoalItemUi> = emptyList(),
    val activeCount: Int = 0,
    val completedCount: Int = 0,
    val preferences: UserPreferences = UserPreferences()
)

class SavingsGoalsViewModel(
    private val moneyRepository: MoneyRepository,
    preferencesDataStore: PreferencesDataStore
) : ViewModel() {

    val uiState: StateFlow<SavingsGoalsUiState> = combine(
        moneyRepository.allSavingsGoals,
        preferencesDataStore.preferencesFlow
    ) { goals, prefs ->
        val items = goals.map(SavingsGoalItemUi::fromEntity)
        val completed = items.count { it.isCompleted }
        SavingsGoalsUiState(
            goals = items,
            activeCount = items.size - completed,
            completedCount = completed,
            preferences = prefs
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SavingsGoalsUiState()
    )

    fun saveGoal(
        id: Long = 0L,
        name: String,
        targetAmountMinor: Long,
        currentAmountMinor: Long,
        currency: CurrencyCode,
        targetDateMillis: Long?,
        iconKey: String,
        colorHex: Long,
        note: String
    ) {
        viewModelScope.launch {
            val existingCreatedAt = if (id != 0L) {
                moneyRepository.getSavingsGoalById(id)?.createdAtMillis ?: System.currentTimeMillis()
            } else {
                System.currentTimeMillis()
            }
            moneyRepository.saveSavingsGoal(
                SavingsGoalEntity(
                    id = id,
                    name = name.trim(),
                    targetAmountMinor = targetAmountMinor.coerceAtLeast(1L),
                    currentAmountMinor = currentAmountMinor.coerceAtLeast(0L),
                    currencyCode = currency.name,
                    targetDateMillis = targetDateMillis,
                    iconKey = iconKey,
                    colorHex = colorHex,
                    note = note.trim(),
                    createdAtMillis = existingCreatedAt
                )
            )
        }
    }

    fun contributeToGoal(goalId: Long, deltaMinor: Long) {
        viewModelScope.launch {
            moneyRepository.contributeToSavingsGoal(goalId, deltaMinor)
        }
    }

    fun deleteGoal(id: Long) {
        viewModelScope.launch {
            moneyRepository.deleteSavingsGoal(id)
        }
    }
}
