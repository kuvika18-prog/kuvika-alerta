package ao.kuvika.alerta

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Stores only an aggregate daily count, never financial notification content. */
object AlertStats {
    private fun dayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    fun today(context: Context): Int {
        val prefs = context.getSharedPreferences("alert_aggregate", Context.MODE_PRIVATE)
        return if (prefs.getString("day", "") == dayKey()) prefs.getInt("count", 0) else 0
    }
    fun increment(context: Context) {
        val prefs = context.getSharedPreferences("alert_aggregate", Context.MODE_PRIVATE)
        val sameDay = prefs.getString("day", "") == dayKey()
        prefs.edit().putString("day", dayKey()).putInt("count", (if (sameDay) prefs.getInt("count", 0) else 0) + 1).apply()
    }
}
