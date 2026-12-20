package ir.hamrahyar.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;

public final class CalendarReminderScheduler {
    private static final String PREFS = "hamrah_yar_calendar_reminders";
    private CalendarReminderScheduler() {}

    public static void saveAndSchedule(Context context, JSONArray reminders) throws Exception {
        cancelScheduled(context);
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("items", reminders.toString()).apply();
        scheduleAll(context, reminders);
    }

    private static void cancelScheduled(Context context) {
        try {
            JSONArray old = new JSONArray(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("items", "[]"));
            AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            for (int i = 0; i < old.length(); i++) {
                JSONObject item = old.optJSONObject(i);
                if (item == null) continue;
                String id = item.optString("id", "");
                if (id.isEmpty()) continue;
                Intent intent = new Intent(context, CalendarReminderReceiver.class).setAction("ir.hamrahyar.app.CALENDAR_REMINDER_" + id);
                PendingIntent pending = PendingIntent.getBroadcast(context, id.hashCode(), intent,
                        PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
                if (pending != null) { manager.cancel(pending); pending.cancel(); }
            }
        } catch (Exception ignored) {}
    }

    private static void scheduleAll(Context context, JSONArray reminders) throws Exception {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        long now = System.currentTimeMillis();
        for (int i = 0; i < reminders.length(); i++) {
            JSONObject item = reminders.optJSONObject(i);
            if (item == null) continue;
            String id = item.optString("id", "");
            long at = item.optLong("at", 0L);
            if (id.isEmpty() || at <= now) continue;
            Intent intent = new Intent(context, CalendarReminderReceiver.class)
                    .setAction("ir.hamrahyar.app.CALENDAR_REMINDER_" + id)
                    .putExtra("reminder_id", id)
                    .putExtra("title", item.optString("title", "یادآوری همراه‌یار"));
            PendingIntent pending = PendingIntent.getBroadcast(context, id.hashCode(), intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending);
                } else {
                    manager.setExact(AlarmManager.RTC_WAKEUP, at, pending);
                }
            } catch (SecurityException denied) {
                throw new IllegalStateException("برای یادآوری دقیق، مجوز Alarm & reminders را فعال کن.", denied);
            }
        }
    }

    public static void restore(Context context) {
        try {
            JSONArray items = new JSONArray(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("items", "[]"));
            try { scheduleAll(context, items); } catch (Exception ignored) {}
        } catch (Exception ignored) {}
    }
}
