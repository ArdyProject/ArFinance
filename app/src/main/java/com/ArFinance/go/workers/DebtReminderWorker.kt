package com.ArFinance.go.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ArFinance.go.ArFinanceApp
import com.ArFinance.go.models.DebtType
import com.ArFinance.go.utils.CurrencyFormatter
import com.ArFinance.go.utils.NotificationHelper
import java.util.concurrent.TimeUnit

class DebtReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? ArFinanceApp ?: return Result.success()
        val threshold = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(1)
        val dueList = app.database.debtDao().getActiveDueDebts(threshold)

        dueList.take(3).forEach { debt ->
            val remaining = (debt.totalAmount - debt.paidAmount).coerceAtLeast(0L)
            if (remaining > 0L) {
                val label = if (debt.type == DebtType.DEBT) "Hutang ke" else "Piutang dari"
                NotificationHelper.showReminderNotification(
                    context = applicationContext,
                    notificationId = NotificationHelper.NOTIF_ID_DEBT_BASE + debt.id.toInt(),
                    title = "Jatuh Tempo $label ${debt.partyName}",
                    message = "Sisa ${CurrencyFormatter.formatRupiah(remaining)}. Cek menu Hutang/Piutang.",
                    channelId = NotificationHelper.CHANNEL_DEBT_ALERTS
                )
            }
        }
        return Result.success()
    }
}
