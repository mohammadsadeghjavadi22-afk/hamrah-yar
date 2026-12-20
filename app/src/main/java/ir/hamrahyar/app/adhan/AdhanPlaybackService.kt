package ir.hamrahyar.app.adhan

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import ir.hamrahyar.app.R

class AdhanPlaybackService : Service() {
    private var player: MediaPlayer? = null
    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "پخش اذان", NotificationManager.IMPORTANCE_LOW))
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prayer = intent?.getStringExtra(AdhanScheduler.EXTRA_PRAYER) ?: "اذان"
        startForeground(NOTIFICATION_ID, notification(prayer))
        val uri = getSharedPreferences("adhan_audio", MODE_PRIVATE).getString("selected_uri", null)
        if (uri == null) { stopSelf(startId); return START_NOT_STICKY }
        runCatching {
            player?.release()
            player = MediaPlayer().apply {
                setDataSource(this@AdhanPlaybackService, Uri.parse(uri))
                setOnCompletionListener { stopSelf() }
                setOnErrorListener { _, _, _ -> stopSelf(); true }
                prepare(); start()
            }
        }.onFailure { stopSelf(startId) }
        return START_NOT_STICKY
    }
    private fun notification(prayer: String): Notification =
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentTitle("همراه‌یار · $prayer")
            .setContentText("در حال پخش اذان")
            .setOngoing(true).build()
    override fun onDestroy() { player?.release(); player = null; super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
    companion object { private const val CHANNEL = "adhan_playback"; private const val NOTIFICATION_ID = 2401 }
}
