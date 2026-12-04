package com.ArFinance.go.data.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "notification_history",
    indices = [
        Index(value = ["packageName"]),
        Index(value = ["timestamp"])
    ]
)
data class NotificationHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val packageName: String,
    val appName: String,
    val title: String,
    val content: String,
    val detectedAmount: Long? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val isRecorded: Boolean = false
)
