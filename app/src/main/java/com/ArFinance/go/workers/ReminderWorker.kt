package com.ArFinance.go.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ArFinance.go.ArFinanceApp
import com.ArFinance.go.utils.NotificationHelper

class ReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val slot = inputData.getString(KEY_SLOT) ?: SLOT_MORNING
        val app = applicationContext as? ArFinanceApp ?: return Result.success()
        val settings = app.repository.getOrCreateSettings()

        if (slot == SLOT_MORNING && settings.morningReminderEnabled) {
            NotificationHelper.showReminderNotification(
                context = applicationContext,
                notificationId = NotificationHelper.NOTIF_ID_MORNING,
                title = "ArFinance — Pengingat Pagi",
                message = "Jangan lupa catat keuangan hari ini."
            )
        } else if (slot == SLOT_EVENING && settings.eveningReminderEnabled) {
            NotificationHelper.showReminderNotification(
                context = applicationContext,
                notificationId = NotificationHelper.NOTIF_ID_EVENING,
                title = "ArFinance — Pengingat Sore",
                message = "Sudah mencatat pemasukan dan pengeluaran hari ini?"
            )
        }
        return Result.success()
    }

    companion object {
        const val KEY_SLOT = "reminder_slot"
        const val SLOT_MORNING = "morning"
        const val SLOT_EVENING = "evening"
    }
}
