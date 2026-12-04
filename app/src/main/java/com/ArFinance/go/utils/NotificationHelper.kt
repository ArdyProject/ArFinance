package com.ArFinance.go.utils

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ArFinance.go.R
import com.ArFinance.go.ui.MainActivity

object NotificationHelper {
    const val CHANNEL_REMINDERS = "arfinance_reminders"
    const val CHANNEL_DEBT_ALERTS = "arfinance_debt_alerts"

    const val NOTIF_ID_MORNING = 1001
    const val NOTIF_ID_EVENING = 1002
    const val NOTIF_ID_DEBT_BASE = 2000

    fun createNotificationChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            "Pengingat Pencatatan Keuangan",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Pengingat harian pagi (08:00 WIB) dan sore (18:00 WIB) untuk mencatat transaksi"
        }

        val debtChannel = NotificationChannel(
            CHANNEL_DEBT_ALERTS,
            "Pengingat Jatuh Tempo Hutang/Piutang",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Pengingat jatuh tempo hutang dan piutang yang masih aktif"
        }

        manager.createNotificationChannel(reminderChannel)
        manager.createNotificationChannel(debtChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showReminderNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String,
        channelId: String = CHANNEL_REMINDERS
    ) {
        if (!hasNotificationPermission(context)) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_wallet)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
