package ir.hamrahyar.app.adhan

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object AdhanScheduler {
    const val EXTRA_PRAYER = "prayer"
    private const val PREFS = "adhan_schedule"
    private val prayers = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")

    fun saveAndSchedule(context: Context, times: Map<String, String>, selected: Set<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("times", times.entries.joinToString(";") { "${it.key}=${it.value}" })
            .putStringSet("selected", selected).apply()
        cancelAll(context)
        selected.forEach { prayer -> times[prayer]?.let { scheduleNext(context, prayer, it) } }
    }

    fun scheduleNext(context: Context, prayer: String, hhmm: String) {
        val parts = hhmm.split(":")
        if (parts.size != 2) return
        val hour = parts[0].toIntOrNull() ?: return
        val minute = parts[1].toIntOrNull() ?: return
        if (hour !in 0..23 || minute !in 0..59) return
        val at = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis
        val intent = Intent(context, AdhanAlarmReceiver::class.java).putExtra(EXTRA_PRAYER, prayer)
        val pending = PendingIntent.getBroadcast(context, prayer.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val manager = context.getSystemService(AlarmManager::class.java)
        try {
            if (Build.VERSION.SDK_INT >= 31 && !manager.canScheduleExactAlarms()) return
            if (Build.VERSION.SDK_INT >= 23) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            else manager.setExact(AlarmManager.RTC_WAKEUP, at, pending)
        } catch (_: SecurityException) {
            // The UI requests the exact-alarm special access before scheduling.
        }
    }

    fun cancelAll(context: Context) {
        val manager = context.getSystemService(AlarmManager::class.java)
        prayers.forEach { prayer ->
            val intent = Intent(context, AdhanAlarmReceiver::class.java)
            val pending = PendingIntent.getBroadcast(context, prayer.hashCode(), intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            if (pending != null) { manager.cancel(pending); pending.cancel() }
        }
    }

    fun restore(context: Context) {
        cancelAll(context)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val times = prefs.getString("times", "").orEmpty().split(";").mapNotNull {
            val p = it.split("=", limit = 2); if (p.size == 2) p[0] to p[1] else null
        }.toMap()
        prefs.getStringSet("selected", emptySet()).orEmpty().forEach { p -> times[p]?.let { scheduleNext(context, p, it) } }
    }
}
