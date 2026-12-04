package com.ArFinance.go.utils

import androidx.appcompat.app.AppCompatDelegate
import com.ArFinance.go.models.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ThemeManager {
    fun applyTheme(mode: ThemeMode) {
        val nightMode = when (mode) {
            ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
            ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        if (AppCompatDelegate.getDefaultNightMode() != nightMode) {
            AppCompatDelegate.setDefaultNightMode(nightMode)
        }
    }

    suspend fun applyThemeOnMain(mode: ThemeMode) = withContext(Dispatchers.Main) {
        applyTheme(mode)
    }
}
