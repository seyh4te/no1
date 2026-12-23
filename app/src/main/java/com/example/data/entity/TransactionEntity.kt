package com.example.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transactions",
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
        Index(value = ["walletId"]),
        Index(value = ["timestampMillis"]),
        Index(value = ["recurringExecutionKey"], unique = true)
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val amountMinor: Long,
    val currencyCode: String, // "USD" or "KHR"
    val type: String, // "INCOME" or "EXPENSE"
    val categoryId: Long,
    val timestampMillis: Long,
    val note: String = "",
    val recurringRuleId: Long? = null,
    val recurringExecutionKey: String? = null,
    val walletId: Long? = null
)
