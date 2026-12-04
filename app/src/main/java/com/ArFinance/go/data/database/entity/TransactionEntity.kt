package com.ArFinance.go.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.ArFinance.go.models.TransactionType
import java.util.UUID

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["walletId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["targetWalletId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["uuid"], unique = true),
        Index(value = ["dateMillis"]),
        Index(value = ["type"]),
        Index(value = ["categoryId"]),
        Index(value = ["walletId"]),
        Index(value = ["targetWalletId"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val uuid: String = UUID.randomUUID().toString(),
    val amount: Long,
    val type: TransactionType,
    val categoryId: Long? = null,
    val walletId: Long,
    val targetWalletId: Long? = null,
    val savingsGoalId: Long? = null,
    val debtId: Long? = null,
    val dateMillis: Long,
    val timeString: String,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
