package com.ArFinance.go.workers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ArFinance.go.ArFinanceApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootAndTimezoneReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val app = context.applicationContext as? ArFinanceApp
                    val settings = app?.repository?.getOrCreateSettings()
                    if (settings != null) {
                        ReminderScheduler.syncReminders(
                            context = context,
                            morningEnabled = settings.morningReminderEnabled,
                            eveningEnabled = settings.eveningReminderEnabled
                        )
                        ReminderScheduler.scheduleDebtDueCheck(context)
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
