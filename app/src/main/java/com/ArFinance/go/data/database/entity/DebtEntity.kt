package com.ArFinance.go.data.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.ArFinance.go.models.DebtStatus
import com.ArFinance.go.models.DebtType

@Entity(
    tableName = "debts",
    indices = [
        Index(value = ["type"]),
        Index(value = ["status"]),
        Index(value = ["dueDateMillis"])
    ]
)
data class DebtEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val type: DebtType,
    val partyName: String,
    val totalAmount: Long,
    val paidAmount: Long = 0L,
    val transactionDateMillis: Long,
    val dueDateMillis: Long,
    val description: String = "",
    val status: DebtStatus = DebtStatus.UNPAID,
    val reminderEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
