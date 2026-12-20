package ir.hamrahyar.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.IBinder;
import androidx.core.app.NotificationCompat;
import java.io.File;

public class AdhanPlaybackService extends Service {
    private static final String CHANNEL = "adhan_playback";
    private MediaPlayer player;

    @Override public void onCreate() {
        super.onCreate();
        createChannel();
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "پخش اذان", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("پخش کامل فایل اذان در زمان‌های انتخاب‌شده");
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        Notification notification = new NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
                .setContentTitle("همراه‌یار")
                .setContentText("در حال پخش اذان")
                .setOngoing(true).build();
        startForeground(4107, notification);
        try {
            File audio = new File(getFilesDir(), "selected-adhan-audio");
            if (!audio.exists() || audio.length() == 0) { stopSelf(); return START_NOT_STICKY; }
            if (player != null) { player.release(); player = null; }
            player = new MediaPlayer();
            // Keep the CPU awake while the screen is off so long adhan playback is not suspended.
            player.setWakeMode(this, android.os.PowerManager.PARTIAL_WAKE_LOCK);
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            player.setDataSource(audio.getAbsolutePath());
            int volume = getSharedPreferences("hamrah_yar_adhan", MODE_PRIVATE).getInt("volume", 80);
            float level = Math.max(0, Math.min(100, volume)) / 100f;
            player.setVolume(level, level);
            player.setOnCompletionListener(mp -> stopSelf());
            player.setOnErrorListener((mp, what, extra) -> { stopSelf(); return true; });
            player.prepare();
            player.start();
        } catch (Exception e) { stopSelf(); }
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        if (player != null) { try { if (player.isPlaying()) player.stop(); } catch (Exception ignored) {} player.release(); player = null; }
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
