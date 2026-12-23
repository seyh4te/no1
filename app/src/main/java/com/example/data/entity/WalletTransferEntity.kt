package com.example.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "wallet_transfers",
    foreignKeys = [
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["fromWalletId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["toWalletId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["fromWalletId"]),
        Index(value = ["toWalletId"]),
        Index(value = ["timestampMillis"])
    ]
)
data class WalletTransferEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val fromWalletId: Long,
    val toWalletId: Long,
    val sourceAmountMinor: Long,
    val sourceCurrencyCode: String,
    val targetAmountMinor: Long,
    val targetCurrencyCode: String,
    val exchangeRateUsed: Double? = null,
    val note: String = "",
    val timestampMillis: Long = System.currentTimeMillis()
)
