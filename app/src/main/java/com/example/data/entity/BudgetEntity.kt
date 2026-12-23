package com.example.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "budgets",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["categoryId"]),
        Index(value = ["monthKey"])
    ]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val categoryId: Long? = null,
    val limitMinor: Long,
    val currencyCode: String, // "USD" or "KHR"
    val monthKey: String, // "YYYY-MM"
    val alertThresholdPercent: Int = 80,
    val lastAlertLevelSent: String = "NONE" // "NONE", "APPROACHING", "EXCEEDED"
)
