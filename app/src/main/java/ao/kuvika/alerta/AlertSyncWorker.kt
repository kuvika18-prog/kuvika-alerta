package ao.kuvika.alerta

import ao.kuvika.alerta.BuildConfig

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class AlertSyncWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    private val http = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()
    private val jsonType = "application/json".toMediaType()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val token = SecureSession(applicationContext).accessToken() ?: return@withContext Result.failure()
        val endpoint = BuildConfig.BANK_WEBHOOK_URL
        if (!endpoint.startsWith("https://")) return@withContext Result.failure()
        val store = PendingAlertStore(applicationContext)
        try {
            for (event in store.all()) {
                val body = JSONObject().apply {
                    put("event_id", event.id)
                    put("source_package", event.sourcePackage)
                    put("event_type", event.eventType)
                    put("amount_text", event.amountText ?: JSONObject.NULL)
                    put("device_timestamp", event.deviceTimestamp)
                    put("notification_key_hash", event.notificationKeyHash)
                }.toString().toRequestBody(jsonType)
                val request = Request.Builder().url(endpoint)
                    .header("Authorization", "Bearer $token")
                    .header("Content-Type", "application/json")
                    .post(body).build()
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext Result.retry()
                }
                store.remove(event.id)
                AlertStats.increment(applicationContext)
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK = "kuvika-alert-sync"

        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<AlertSyncWorker>()
                .setConstraints(androidx.work.Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_WORK, ExistingWorkPolicy.KEEP, request)
        }
    }
}
