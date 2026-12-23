package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.CurrencyCode

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val targetAmountMinor: Long,
    val currentAmountMinor: Long = 0L,
    val currencyCode: String = CurrencyCode.USD.name,
    val targetDateMillis: Long? = null,
    val iconKey: String = "savings",
    val colorHex: Long = 0xFFE5E5E5,
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)
