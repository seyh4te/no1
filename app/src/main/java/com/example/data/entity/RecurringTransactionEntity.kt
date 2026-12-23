package com.example.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "recurring_transactions",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["categoryId"]),
        Index(value = ["nextDueDateMillis"])
    ]
)
data class RecurringTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val amountMinor: Long,
    val currencyCode: String,
    val type: String, // "INCOME" or "EXPENSE"
    val categoryId: Long,
    val frequency: String, // "DAILY", "WEEKLY", "MONTHLY", "CUSTOM_DAYS"
    val intervalDays: Int = 1,
    val nextDueDateMillis: Long,
    val note: String = "",
    val isPaused: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val recurrencePattern: String = "MONTHLY",
    val dayOfWeek: Int? = null,
    val dayOfMonth: Int? = null,
    val endDateMillis: Long? = null,
    val lastGeneratedAtMillis: Long? = null
)
