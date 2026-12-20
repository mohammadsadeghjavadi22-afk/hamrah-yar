package ir.hamrahyar.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class CalendarReminderReceiver extends BroadcastReceiver {
    private static final String CHANNEL = "calendar_reminders";
    @Override public void onReceive(Context context, Intent intent) {
        String title = intent.getStringExtra("title");
        if (title == null || title.trim().isEmpty()) title = "یادآوری همراه‌یار";
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "یادآوری‌های تقویم", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("اعلان یادآوری‌های ثبت‌شده در تقویم همراه‌یار");
            manager.createNotificationChannel(channel);
        }
        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, CHANNEL)
                : new Notification.Builder(context);
        builder.setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("یادآوری همراه‌یار")
                .setContentText(title)
                .setAutoCancel(true)
                .setPriority(Notification.PRIORITY_HIGH);
        try { manager.notify((intent.getStringExtra("reminder_id") + "").hashCode(), builder.build()); }
        catch (SecurityException ignored) {}
    }
}
