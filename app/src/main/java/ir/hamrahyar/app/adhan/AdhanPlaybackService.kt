package ir.hamrahyar.app.adhan

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

class AdhanPlaybackService : Service() {
    private var player: MediaPlayer? = null
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "پخش اذان", NotificationManager.IMPORTANCE_LOW)
        )
        audioManager = getSystemService(AudioManager::class.java)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prayer = intent?.getStringExtra(AdhanScheduler.EXTRA_PRAYER) ?: "اذان"
        startForeground(NOTIFICATION_ID, notification(prayer))
        val uri = getSharedPreferences("adhan_audio", MODE_PRIVATE)
            .getString("selected_uri", null)?.let(Uri::parse)
        if (uri == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        releasePlayer()
        if (!requestAudioFocus()) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val next = MediaPlayer()
        player = next
        next.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        )
        next.setOnPreparedListener { mediaPlayer ->
            if (player === mediaPlayer) mediaPlayer.start()
        }
        next.setOnCompletionListener {
            if (player === it) stopSelf()
        }
        next.setOnErrorListener { mediaPlayer, _, _ ->
            if (player === mediaPlayer) stopSelf()
            true
        }
        try {
            next.setDataSource(this, uri)
            next.prepareAsync()
        } catch (_: Exception) {
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    private fun requestAudioFocus(): Boolean {
        val manager = audioManager ?: return false
        return if (Build.VERSION.SDK_INT >= 26) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener { change ->
                    if (change == AudioManager.AUDIOFOCUS_LOSS ||
                        change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                    ) player?.pause()
                }
                .build()
            focusRequest = request
            manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            manager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonAudioFocus() {
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            focusRequest?.let(manager::abandonAudioFocusRequest)
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            manager.abandonAudioFocus(null)
        }
    }

    private fun releasePlayer() {
        player?.runCatching { reset(); release() }
        player = null
        abandonAudioFocus()
    }

    private fun notification(prayer: String): Notification =
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentTitle("همراه‌یار · $prayer")
            .setContentText("در حال آماده‌سازی پخش اذان")
            .setOngoing(true)
            .build()

    override fun onDestroy() {
        releasePlayer()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL = "adhan_playback"
        private const val NOTIFICATION_ID = 2401
    }
}
