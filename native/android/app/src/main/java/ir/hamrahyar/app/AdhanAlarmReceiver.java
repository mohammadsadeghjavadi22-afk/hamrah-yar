package ir.hamrahyar.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class AdhanAlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String prayer = intent.getStringExtra("prayer");
        if (prayer == null) return;
        android.content.SharedPreferences prefs = context.getSharedPreferences("hamrah_yar_adhan", Context.MODE_PRIVATE);
        try {
            org.json.JSONObject times = new org.json.JSONObject(prefs.getString("times", "{}"));
            AdhanAlarmScheduler.scheduleNext(context, prayer, times.optString(prayer, ""), true);
        } catch (Exception ignored) {}
        Intent service = new Intent(context, AdhanPlaybackService.class).putExtra("prayer", prayer);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(service);
            else context.startService(service);
        } catch (Exception ignored) {}
    }
}
