package ao.kuvika.alerta

import ao.kuvika.alerta.BuildConfig

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build

object KuvikaNotificationChannels {
    const val APPROVED = "receipt-approved"
    const val REJECTED = "receipt-rejected"

    fun ensure(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel(APPROVED, "Comprovativos aprovados", R.raw.cash_register))
        manager.createNotificationChannel(channel(REJECTED, "Comprovativos rejeitados", R.raw.alert))
    }

    fun channelFor(type: String): String = when (type.lowercase()) {
        "receipt_rejected", "receipt-rejected", "rejected", "rejeitado", "rejeitada" -> REJECTED
        else -> APPROVED
    }

    private fun channel(id: String, name: String, soundRes: Int): NotificationChannel =
        NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH).apply {
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 250, 120, 250)
            setSound(
                Uri.parse("android.resource://${BuildConfig.APPLICATION_ID}/$soundRes"),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }
}
