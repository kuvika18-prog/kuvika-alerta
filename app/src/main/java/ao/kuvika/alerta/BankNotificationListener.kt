package ao.kuvika.alerta

import ao.kuvika.alerta.BuildConfig

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.security.MessageDigest
import java.util.Locale

/** Reads only allowlisted notifications and extracts the minimum structured event. */
class BankNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val allowed = BuildConfig.ALLOWED_BANK_PACKAGES.split(',')
            .map { it.trim() }.filter { it.isNotBlank() }.toSet()
        if (sbn.packageName !in allowed) return

        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val text = extras.getCharSequence("android.text")?.toString().orEmpty()
        val combined = "$title $text"
        val keyword = EVENT_KEYWORDS.firstOrNull { combined.contains(it, ignoreCase = true) } ?: return
        val amount = Regex("(?i)(?:Kz|AOA)\\s*([\\d.,]+)|([\\d.,]+)\\s*(?:Kz|AOA)")
            .find(combined)?.let { match ->
                match.groupValues.drop(1).firstOrNull(String::isNotBlank)
                    ?: match.groupValues.getOrNull(2)?.takeIf(String::isNotBlank)
            }

        PendingAlertStore(applicationContext).enqueue(PendingAlert(
            id = PendingAlertStore.newId(),
            sourcePackage = sbn.packageName,
            eventType = keyword.lowercase(Locale.ROOT),
            amountText = amount,
            deviceTimestamp = sbn.postTime,
            notificationKeyHash = sha256(sbn.key)
        ))
        AlertSyncWorker.enqueue(applicationContext)
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    companion object {
        private val EVENT_KEYWORDS = listOf(
            "recebeu", "recebimento", "transferência", "transferencia", "crédito", "credito",
            "pagamento recebido", "transferência recebida", "transferencia recebida"
        )
    }
}
