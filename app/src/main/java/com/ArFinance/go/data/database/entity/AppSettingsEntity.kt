package com.ArFinance.go.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.ArFinance.go.models.ThemeMode

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey
    val id: Int = 1,
    val morningReminderEnabled: Boolean = true,
    val eveningReminderEnabled: Boolean = true,
    val appLockEnabled: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val allowedNotificationPackages: String = "",
    val lastBackupTimestamp: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)
