package ir.hamrahyar.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import java.util.Calendar;
import org.json.JSONArray;
import org.json.JSONObject;

public final class AdhanAlarmScheduler {
    private static final String PREFS = "hamrah_yar_adhan";
    private static final String[] KEYS = {"Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"};
    private AdhanAlarmScheduler() {}

    public static void saveAndSchedule(Context context, JSONObject times, JSONArray selected, int volume) throws Exception {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                 .putString("times", times.toString()).putString("selected", selected.toString()).putInt("volume", Math.max(0, Math.min(100, volume))).putBoolean("enabled", true).apply();
        cancelAll(context);
        for (int i = 0; i < selected.length(); i++) {
            String key = selected.getString(i);
            String time = times.optString(key, "");
            if (time.matches("\\d{1,2}:\\d{2}")) scheduleNext(context, key, time, false);
        }
    }

    public static void scheduleNext(Context context, String key, String time, boolean tomorrow) {
        try {
            String[] parts = time.split(":");
            Calendar target = Calendar.getInstance();
            target.set(Calendar.HOUR_OF_DAY, Integer.parseInt(parts[0]));
            target.set(Calendar.MINUTE, Integer.parseInt(parts[1]));
            target.set(Calendar.SECOND, 0);
            target.set(Calendar.MILLISECOND, 0);
            if (tomorrow || target.getTimeInMillis() <= System.currentTimeMillis()) target.add(Calendar.DAY_OF_YEAR, 1);
            Intent intent = new Intent(context, AdhanAlarmReceiver.class).setAction("ir.hamrahyar.app.ADHAN_" + key);
            intent.putExtra("prayer", key);
            int requestCode = key.hashCode();
            PendingIntent pending = PendingIntent.getBroadcast(context, requestCode, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.getTimeInMillis(), pending);
            else manager.setExact(AlarmManager.RTC_WAKEUP, target.getTimeInMillis(), pending);
        } catch (Exception ignored) {}
    }

    public static void cancelAll(Context context) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        for (String key : KEYS) {
            Intent intent = new Intent(context, AdhanAlarmReceiver.class).setAction("ir.hamrahyar.app.ADHAN_" + key);
            PendingIntent pending = PendingIntent.getBroadcast(context, key.hashCode(), intent,
                    PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
            if (pending != null) { manager.cancel(pending); pending.cancel(); }
        }
    }

    public static void restore(Context context) {
        android.content.SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!prefs.getBoolean("enabled", false)) return;
        try {
            JSONObject times = new JSONObject(prefs.getString("times", "{}"));
            JSONArray selected = new JSONArray(prefs.getString("selected", "[]"));
            for (int i = 0; i < selected.length(); i++) {
                String key = selected.getString(i);
                scheduleNext(context, key, times.optString(key, ""), false);
            }
        } catch (Exception ignored) {}
    }
}
