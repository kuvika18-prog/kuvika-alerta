package ao.kuvika.alerta

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Stores only the structured event required for later delivery; never stores raw notification text. */
data class PendingAlert(
    val id: String,
    val sourcePackage: String,
    val eventType: String,
    val amountText: String?,
    val deviceTimestamp: Long,
    val notificationKeyHash: String
)

class PendingAlertStore(context: Context) {
    private val prefs = context.getSharedPreferences("pending_alerts", Context.MODE_PRIVATE)
    private val lock = Any()

    fun enqueue(alert: PendingAlert) = synchronized(lock) {
        val all = read().filterNot { it.notificationKeyHash == alert.notificationKeyHash } + alert
        write(all.takeLast(100))
    }

    fun all(): List<PendingAlert> = synchronized(lock) { read() }

    fun remove(id: String) = synchronized(lock) { write(read().filterNot { it.id == id }) }

    private fun read(): List<PendingAlert> {
        val raw = prefs.getString(KEY, "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    add(PendingAlert(
                        id = item.getString("id"),
                        sourcePackage = item.getString("source_package"),
                        eventType = item.getString("event_type"),
                        amountText = item.optString("amount_text").takeIf { it.isNotBlank() },
                        deviceTimestamp = item.getLong("device_timestamp"),
                        notificationKeyHash = item.getString("notification_key_hash")
                    ))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun write(items: List<PendingAlert>) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id)
                put("source_package", item.sourcePackage)
                put("event_type", item.eventType)
                put("amount_text", item.amountText ?: JSONObject.NULL)
                put("device_timestamp", item.deviceTimestamp)
                put("notification_key_hash", item.notificationKeyHash)
            })
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    companion object {
        private const val KEY = "events"
        fun newId(): String = UUID.randomUUID().toString()
    }
}
