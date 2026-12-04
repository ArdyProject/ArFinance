package com.ArFinance.go

import android.app.Application
import com.ArFinance.go.data.database.ArFinanceDatabase
import com.ArFinance.go.data.repository.ArFinanceRepository
import com.ArFinance.go.utils.NotificationHelper
import com.ArFinance.go.utils.ThemeManager
import com.ArFinance.go.workers.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ArFinanceApp : Application() {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: ArFinanceDatabase by lazy { ArFinanceDatabase.getInstance(this) }
    val repository: ArFinanceRepository by lazy { ArFinanceRepository(database) }

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createNotificationChannels(this)
        applicationScope.launch {
            ArFinanceDatabase.seedInitialData(database)
            val settings = repository.getOrCreateSettings()
            ThemeManager.applyThemeOnMain(settings.themeMode)
            ReminderScheduler.syncReminders(
                context = this@ArFinanceApp,
                morningEnabled = settings.morningReminderEnabled,
                eveningEnabled = settings.eveningReminderEnabled
            )
            ReminderScheduler.scheduleDebtDueCheck(this@ArFinanceApp)
        }
    }
}
