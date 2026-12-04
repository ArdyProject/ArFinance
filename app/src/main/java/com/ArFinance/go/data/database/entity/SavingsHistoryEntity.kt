package com.ArFinance.go.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.ArFinance.go.models.SavingsHistoryType

@Entity(
    tableName = "savings_history",
    foreignKeys = [
        ForeignKey(
            entity = SavingsGoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["walletId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["goalId"]),
        Index(value = ["walletId"]),
        Index(value = ["timestamp"])
    ]
)
data class SavingsHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val goalId: Long,
    val walletId: Long,
    val transactionId: Long? = null,
    val type: SavingsHistoryType,
    val amount: Long,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
