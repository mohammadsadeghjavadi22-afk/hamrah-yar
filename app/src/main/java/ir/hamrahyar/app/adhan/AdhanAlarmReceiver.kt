package ir.hamrahyar.app.adhan

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class AdhanAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prayer = intent.getStringExtra(AdhanScheduler.EXTRA_PRAYER) ?: return
        // Immediately schedule the next occurrence so daily playback continues.
        val prefs = context.getSharedPreferences("adhan_schedule", Context.MODE_PRIVATE)
        val times = prefs.getString("times", "").orEmpty().split(";").mapNotNull { item ->
            val parts = item.split("=", limit = 2)
            if (parts.size == 2) parts[0] to parts[1] else null
        }.toMap()
        if (prayer in prefs.getStringSet("selected", emptySet()).orEmpty()) {
            times[prayer]?.let { AdhanScheduler.scheduleNext(context, prayer, it) }
        }
        val service = Intent(context, AdhanPlaybackService::class.java).putExtra(AdhanScheduler.EXTRA_PRAYER, prayer)
        runCatching { ContextCompat.startForegroundService(context, service) }
    }
}
