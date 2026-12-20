package ao.kuvika.alerta

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Strict allowlist. Do not read SMS or notifications from generic messaging apps.
 * Add a bank package only after independently verifying its official Android package ID.
 */
class BankNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(Dispatchers.IO)
    private val http = OkHttpClient.Builder().callTimeout(12, TimeUnit.SECONDS).build()
    private val jsonType = "application/json".toMediaType()

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val allowed = BuildConfig.ALLOWED_BANK_PACKAGES.split(',')
            .map { it.trim() }.filter { it.isNotBlank() }.toSet()
        if (sbn.packageName !in allowed) return

        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val text = extras.getCharSequence("android.text")?.toString().orEmpty()
        val combined = "$title $text"
        val keyword = listOf("recebeu", "recebimento", "transferência", "transferencia", "crédito", "credito", "pagamento recebido", "transferência recebida", "transferencia recebida")
            .firstOrNull { combined.contains(it, ignoreCase = true) } ?: return

        // Extract only a plausible amount; never forward/store the raw notification text.
        val amount = Regex("""(?i)(?:Kz|AOA)\s*([\d.,]+)|([\d.,]+)\s*(?:Kz|AOA)""")
            .find(combined)?.let { it.groupValues.drop(1).firstOrNull(String::isNotBlank)
                ?: it.groupValues.getOrNull(2)?.takeIf(String::isNotBlank) }
        val token = SecureSession(applicationContext).accessToken() ?: return
        val endpoint = BuildConfig.BANK_WEBHOOK_URL
        if (!endpoint.startsWith("https://")) return

        val payload = JSONObject()
            .put("source_package", sbn.packageName)
            .put("event_type", keyword.lowercase())
            .put("amount_text", amount ?: JSONObject.NULL)
            .put("device_timestamp", sbn.postTime)
            .put("notification_key", sbn.key.take(160))

        scope.launch {
            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $token")
                .header("X-Device-Timestamp", sbn.postTime.toString())
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonType))
                .build()
            runCatching {
                http.newCall(request).execute().use { response ->
                    if (response.isSuccessful) AlertStats.increment(applicationContext)
                }
            }
            // Only an aggregate counter is retained; no financial fields or raw notification text are stored.
        }
    }
}
