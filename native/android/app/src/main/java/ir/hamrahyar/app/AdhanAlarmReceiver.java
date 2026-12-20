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
        if (!prefs.getBoolean("enabled", false)) return;
        try {
            org.json.JSONArray selected = new org.json.JSONArray(prefs.getString("selected", "[]"));
            boolean isSelected = false;
            for (int i = 0; i < selected.length(); i++) {
                if (prayer.equals(selected.optString(i))) { isSelected = true; break; }
            }
            if (!isSelected) return;
            org.json.JSONObject times = new org.json.JSONObject(prefs.getString("times", "{}"));
            String nextTime = times.optString(prayer, "");
            if (nextTime.matches("\\d{1,2}:\\d{2}")) {
                AdhanAlarmScheduler.scheduleNext(context, prayer, nextTime, true);
            }
        } catch (Exception ignored) { return; }
        Intent service = new Intent(context, AdhanPlaybackService.class).putExtra("prayer", prayer);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(service);
            else context.startService(service);
        } catch (Exception ignored) {}
    }
}
