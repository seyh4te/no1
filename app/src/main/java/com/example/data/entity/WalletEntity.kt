package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.CurrencyCode

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val localizationKey: String? = null,
    val type: String = "CASH", // CASH, BANK, MOBILE, CARD, OTHER
    val currencyCode: String = CurrencyCode.USD.name,
    val initialBalanceMinor: Long = 0L,
    val iconKey: String = "cash",
    val colorHex: Long = 0xFFE5E5E5,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis()
)
