package com.ArFinance.go.data.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "savings_goals",
    indices = [Index(value = ["name"])]
)
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val targetAmount: Long,
    val currentAmount: Long = 0L,
    val startDateMillis: Long,
    val targetDateMillis: Long,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
