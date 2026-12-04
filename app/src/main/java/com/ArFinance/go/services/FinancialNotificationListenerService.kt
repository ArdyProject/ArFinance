package com.ArFinance.go.services

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.text.TextUtils
import com.ArFinance.go.ArFinanceApp
import com.ArFinance.go.data.database.entity.NotificationHistoryEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class FinancialNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val content = bigText.ifEmpty { text }

        if (title.isEmpty() && content.isEmpty()) return

        // Security rule: NEVER capture OTP, PIN, password, CVV, or auth codes
        val combinedLower = "$title $content".lowercase()
        if (SENSITIVE_AUTH_PATTERN.containsMatchIn(combinedLower)) {
            return
        }

        val app = applicationContext as? ArFinanceApp ?: return
        serviceScope.launch {
            val settings = app.repository.getOrCreateSettings()
            val allowedPackages = settings.allowedNotificationPackages
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()

            if (pkg !in allowedPackages) return@launch

            val appLabel = runCatching {
                val appInfo = packageManager.getApplicationInfo(pkg, 0)
                packageManager.getApplicationLabel(appInfo).toString()
            }.getOrDefault(pkg)

            val suggestedAmount = extractSuggestedRupiahAmount("$title $content")

            // Store locally ONLY for manual review — NEVER auto-create financial transactions
            app.repository.insertNotificationHistory(
                NotificationHistoryEntity(
                    packageName = pkg,
                    appName = appLabel,
                    title = title.ifEmpty { appLabel },
                    content = content,
                    detectedAmount = suggestedAmount,
                    timestamp = sbn.postTime,
                    isRecorded = false
                )
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        private val SENSITIVE_AUTH_PATTERN = Regex(
            """\b(otp|kode\s*verifikasi|verification\s*code|kode\s*keamanan|security\s*code|passcode|password|kata\s*sandi|pin\s*anda|mpin|cvv|cvc|token|rahasia|jangan\s*bagikan|do\s*not\s*share|auth\s*code)\b"""
        )

        private val RUPIAH_AMOUNT_PATTERN = Regex(
            """(?:rp|idr)\.?\s*([0-9][0-9.,]{1,15})""",
            RegexOption.IGNORE_CASE
        )

        fun isNotificationAccessEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val target = ComponentName(context, FinancialNotificationListenerService::class.java)
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(flat)
            while (splitter.hasNext()) {
                val cn = ComponentName.unflattenFromString(splitter.next())
                if (cn == target) return true
            }
            return false
        }

        fun extractSuggestedRupiahAmount(text: String): Long? {
            val match = RUPIAH_AMOUNT_PATTERN.find(text) ?: return null
            val raw = match.groupValues[1]
            // Handle Indonesian decimal separator ",00" at end
            val withoutCents = raw.replace(Regex(",00$|\\.00$"), "")
            val digitsOnly = withoutCents.replace(Regex("[^0-9]"), "")
            return digitsOnly.toLongOrNull()?.takeIf { it > 0L }
        }
    }
}
