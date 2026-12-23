package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val localizationKey: String? = null,
    val type: String, // "INCOME" or "EXPENSE"
    val iconKey: String,
    val colorHex: Long,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0
)
