package com.ArFinance.go.workers

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.ArFinance.go.domain.DateRangeHelper
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object ReminderScheduler {

    private const val WORK_MORNING = "arfinance_morning_reminder"
    private const val WORK_EVENING = "arfinance_evening_reminder"
    private const val WORK_DEBT_CHECK = "arfinance_debt_due_check"

    fun syncReminders(
        context: Context,
        morningEnabled: Boolean,
        eveningEnabled: Boolean
    ) {
        val workManager = WorkManager.getInstance(context.applicationContext)

        if (morningEnabled) {
            scheduleSlot(workManager, WORK_MORNING, ReminderWorker.SLOT_MORNING, 8, 0)
        } else {
            workManager.cancelUniqueWork(WORK_MORNING)
        }

        if (eveningEnabled) {
            scheduleSlot(workManager, WORK_EVENING, ReminderWorker.SLOT_EVENING, 18, 0)
        } else {
            workManager.cancelUniqueWork(WORK_EVENING)
        }
    }

    fun scheduleDebtDueCheck(context: Context) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        val request = PeriodicWorkRequestBuilder<DebtReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(calculateInitialDelayMillis(9, 0), TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniquePeriodicWork(
            WORK_DEBT_CHECK,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    private fun scheduleSlot(
        workManager: WorkManager,
        uniqueWorkName: String,
        slot: String,
        hour: Int,
        minute: Int
    ) {
        val delayMillis = calculateInitialDelayMillis(hour, minute)
        val input = Data.Builder()
            .putString(ReminderWorker.KEY_SLOT, slot)
            .build()

        val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .build()

        workManager.enqueueUniquePeriodicWork(
            uniqueWorkName,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun calculateInitialDelayMillis(targetHour: Int, targetMinute: Int): Long {
        val jakartaZone = DateRangeHelper.jakartaZone
        val now = ZonedDateTime.now(jakartaZone)
        var nextRun = now.withHour(targetHour).withMinute(targetMinute).withSecond(0).withNano(0)
        if (!nextRun.isAfter(now)) {
            nextRun = nextRun.plusDays(1)
        }
        return Duration.between(now, nextRun).toMillis().coerceAtLeast(1_000L)
    }
}
