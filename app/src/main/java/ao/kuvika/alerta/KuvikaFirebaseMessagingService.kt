package ao.kuvika.alerta

import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import java.security.MessageDigest

class KuvikaFirebaseMessagingService : FirebaseMessagingService() {
    override fun onCreate() {
        super.onCreate()
        FirebaseBootstrap.initialize(this)
        KuvikaNotificationChannels.ensure(this)
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        FcmDeviceCoordinator.registerToken(applicationContext, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED
        ) return
        val data = message.data
        val messageId = data["notification_id"] ?: message.messageId ?: return
        if (!NotificationDeduplicator.accept(this, messageId)) return

        val type = data["type"] ?: data["notification_type"] ?: "receipt-approved"
        val channel = KuvikaNotificationChannels.channelFor(type)
        val title = data["title"] ?: when (channel) {
            KuvikaNotificationChannels.REJECTED -> "Comprovativo rejeitado"
            else -> "Comprovativo aprovado"
        }
        val body = data["message"] ?: data["body"] ?: "Existe uma atualização sobre um comprovativo."
        val intent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            putExtra("receipt_id", data["receipt_id"])
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pending = intent?.let {
            PendingIntent.getActivity(this, messageId.hashCode(), it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        val notification = NotificationCompat.Builder(this, channel)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .apply { if (pending != null) setContentIntent(pending) }
            .build()
        NotificationManagerCompat.from(this).notify(stableId(messageId), notification)
    }

    private fun stableId(value: String): Int = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .take(4).fold(0) { result, byte -> (result shl 8) or (byte.toInt() and 0xff) }
}

object NotificationDeduplicator {
    private const val PREFS = "fcm_notifications"
    private const val KEY = "delivered_ids"
    private const val MAX_IDS = 100

    @Synchronized
    fun accept(context: android.content.Context, id: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(KEY, emptySet()).orEmpty().toMutableSet()
        if (!existing.add(id)) return false
        if (existing.size > MAX_IDS) existing.remove(existing.first())
        prefs.edit().putStringSet(KEY, existing).apply()
        return true
    }
}
