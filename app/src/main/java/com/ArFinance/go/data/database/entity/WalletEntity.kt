package com.ArFinance.go.data.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.ArFinance.go.models.WalletType

@Entity(
    tableName = "wallets",
    indices = [Index(value = ["name"], unique = true)]
)
data class WalletEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val type: WalletType,
    val initialBalance: Long,
    val currentBalance: Long,
    val colorHex: String,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
