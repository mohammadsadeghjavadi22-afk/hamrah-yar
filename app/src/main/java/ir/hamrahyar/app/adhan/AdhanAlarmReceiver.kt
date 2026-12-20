package ir.hamrahyar.app.adhan

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class AdhanAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prayer = intent.getStringExtra(AdhanScheduler.EXTRA_PRAYER) ?: return
        val service = Intent(context, AdhanPlaybackService::class.java).putExtra(AdhanScheduler.EXTRA_PRAYER, prayer)
        runCatching { ContextCompat.startForegroundService(context, service) }
    }
}
