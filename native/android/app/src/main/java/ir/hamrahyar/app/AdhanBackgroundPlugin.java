package ir.hamrahyar.app;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.util.Base64;
import com.getcapacitor.Plugin;
import com.getcapacitor.JSObject;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Iterator;
import org.json.JSONObject;
import org.json.JSONArray;
import android.app.AlarmManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Handler;
import android.os.Looper;

@CapacitorPlugin(name = "AdhanBackground", permissions = { @com.getcapacitor.annotation.Permission(alias = "notifications", strings = { android.Manifest.permission.POST_NOTIFICATIONS }), @com.getcapacitor.annotation.Permission(alias = "location", strings = { android.Manifest.permission.ACCESS_COARSE_LOCATION, android.Manifest.permission.ACCESS_FINE_LOCATION }) })
public class AdhanBackgroundPlugin extends Plugin {

    // Android 12+ lets users grant approximate location only. Treat either
    // coarse or fine permission as sufficient, and select providers accordingly.
    private boolean hasAnyLocationPermission() {
        return getContext().checkCallingOrSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED
                || getContext().checkCallingOrSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    @PluginMethod
    public void requestLocationPermission(PluginCall call) {
        if (hasAnyLocationPermission()) call.resolve();
        else requestPermissionForAlias("location", call, "locationPermissionCallback");
    }

    @com.getcapacitor.annotation.PermissionCallback
    private void locationPermissionCallback(PluginCall call) {
        if (hasAnyLocationPermission()) call.resolve();
        else call.reject("اجازهٔ مکان داده نشد؛ برای اوقات شرعی می‌توانی شهر را دستی انتخاب کنی.");
    }

    @PluginMethod
    public void getCurrentLocation(PluginCall call) {
        if (hasAnyLocationPermission()) {
            locateOnce(call);
        } else {
            requestPermissionForAlias("location", call, "currentLocationPermissionCallback");
        }
    }

    @com.getcapacitor.annotation.PermissionCallback
    private void currentLocationPermissionCallback(PluginCall call) {
        if (hasAnyLocationPermission()) locateOnce(call);
        else call.reject("اجازهٔ مکان داده نشد.");
    }

    private void locateOnce(PluginCall call) {
        try {
            LocationManager manager = (LocationManager) getContext().getSystemService(android.content.Context.LOCATION_SERVICE);
            boolean finePermission = getContext().checkCallingOrSelfPermission(
                    android.Manifest.permission.ACCESS_FINE_LOCATION)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
            boolean coarsePermission = getContext().checkCallingOrSelfPermission(
                    android.Manifest.permission.ACCESS_COARSE_LOCATION)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
            boolean gps = finePermission && manager.isProviderEnabled(LocationManager.GPS_PROVIDER);
            // Network location works with either fine or approximate permission.
            boolean network = (finePermission || coarsePermission)
                    && manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
            if (!gps && !network) {
                call.reject("مکان‌یاب گوشی خاموش است یا مجوز مکان فعال نیست؛ Location را روشن کن یا شهر را دستی انتخاب کن.");
                return;
            }
            final Handler handler = new Handler(Looper.getMainLooper());
            final boolean[] completed = { false };
            final LocationListener listener = new LocationListener() {
                @Override public void onLocationChanged(Location location) {
                    if (completed[0]) return;
                    completed[0] = true;
                    handler.removeCallbacksAndMessages(null);
                    try { manager.removeUpdates(this); } catch (Exception ignored) {}
                    JSObject result = new JSObject();
                    result.put("latitude", location.getLatitude());
                    result.put("longitude", location.getLongitude());
                    result.put("accuracy", location.getAccuracy());
                    call.resolve(result);
                }
                @Override public void onStatusChanged(String provider, int status, android.os.Bundle extras) {}
                @Override public void onProviderEnabled(String provider) {}
                @Override public void onProviderDisabled(String provider) {}
            };
            if (gps) manager.requestSingleUpdate(LocationManager.GPS_PROVIDER, listener, Looper.getMainLooper());
            if (network) manager.requestSingleUpdate(LocationManager.NETWORK_PROVIDER, listener, Looper.getMainLooper());
            handler.postDelayed(() -> {
                if (completed[0]) return;
                completed[0] = true;
                try { manager.removeUpdates(listener); } catch (Exception ignored) {}
                call.reject("گوشی در زمان مقرر موقعیت مکانی را پیدا نکرد؛ GPS را روشن کن و دوباره تلاش کن.");
            }, 20000);
        } catch (SecurityException e) {
            call.reject("اجازهٔ دسترسی به مکان فعال نیست.", e);
        } catch (Exception e) {
            call.reject("دریافت موقعیت مکانی ناموفق بود.", e);
        }
    }

    @PluginMethod
    public void saveAudio(PluginCall call) {
        String data = call.getString("base64");
        if (data == null || data.isEmpty()) {
            call.reject("محتوای فایل اذان ارسال نشده است.");
            return;
        }
        try {
            byte[] bytes = Base64.decode(data, Base64.DEFAULT);
            File file = new File(getContext().getFilesDir(), "selected-adhan-audio");
            try (FileOutputStream stream = new FileOutputStream(file)) {
                stream.write(bytes);
                stream.flush();
            }
            call.resolve();
        } catch (Exception e) {
            call.reject("ذخیره فایل اذان ناموفق بود.", e);
        }
    }

    @PluginMethod
    public void hasSavedAudio(PluginCall call) {
        File file = new File(getContext().getFilesDir(), "selected-adhan-audio");
        JSObject result = new JSObject();
        result.put("available", file.exists() && file.length() > 0);
        call.resolve(result);
    }

    @PluginMethod
    public void stopAdhanPlayback(PluginCall call) {
        try {
            Intent service = new Intent(getContext(), AdhanPlaybackService.class);
            getContext().stopService(service);
            call.resolve();
        } catch (Exception e) {
            call.reject("توقف پخش اذان ناموفق بود.", e);
        }
    }

    @PluginMethod
    public void scheduleAlarms(PluginCall call) {
        try {
            boolean enabled = call.getBoolean("enabled", false);
            JSONObject times = call.getObject("times");
            JSONArray selected = call.getArray("selected");
            if (!enabled) {
                AdhanAlarmScheduler.cancelAll(getContext());
                getContext().getSharedPreferences("hamrah_yar_adhan", android.content.Context.MODE_PRIVATE)
                        .edit().putBoolean("enabled", false).apply();
                call.resolve();
                return;
            }
            if (times == null || selected == null) {
                call.reject("زمان‌ها یا انتخاب اذان‌ها ارسال نشده‌اند.");
                return;
            }
            AlarmManager manager = (AlarmManager) getContext().getSystemService(android.content.Context.ALARM_SERVICE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !manager.canScheduleExactAlarms()) {
                call.reject("برای زمان‌بندی دقیق اذان، اجازهٔ Alarm & reminders را فعال کن.");
                return;
            }
            int volume = call.getInt("volume", 80);
            AdhanAlarmScheduler.saveAndSchedule(getContext(), times, selected, volume);
            call.resolve();
        } catch (Exception e) {
            call.reject("زمان‌بندی اذان ناموفق بود.", e);
        }
    }

    @PluginMethod
    public void requestCalendarNotificationPermission(PluginCall call) {
        if (Build.VERSION.SDK_INT >= 33 && !hasPermission("notifications")) {
            requestPermissionForAlias("notifications", call, "calendarNotificationPermissionCallback");
        } else {
            call.resolve();
        }
    }

    @com.getcapacitor.annotation.PermissionCallback
    private void calendarNotificationPermissionCallback(PluginCall call) {
        if (Build.VERSION.SDK_INT < 33 || hasPermission("notifications")) call.resolve();
        else call.reject("اجازهٔ اعلان‌ها داده نشد.");
    }

    @PluginMethod
    public void scheduleCalendarReminders(PluginCall call) {
        try {
            JSONArray reminders = call.getArray("reminders");
            if (reminders == null) {
                call.reject("فهرست یادآوری‌ها ارسال نشده است.");
                return;
            }
            CalendarReminderScheduler.saveAndSchedule(getContext(), reminders);
            call.resolve();
        } catch (Exception e) {
            call.reject("ثبت یادآوری‌های تقویم ناموفق بود.", e);
        }
    }

    @PluginMethod
    public void canScheduleExactAlarms(PluginCall call) {
        AlarmManager manager = (AlarmManager) getContext().getSystemService(android.content.Context.ALARM_SERVICE);
        boolean allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms();
        JSObject result = new JSObject();
        result.put("allowed", allowed);
        call.resolve(result);
    }

    @PluginMethod
    public void openExactAlarmSettings(PluginCall call) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + getContext().getPackageName()));
                // Launch settings from the foreground Activity, not an application Context.
                // Some Android builds crash/throw when startActivity is called on the latter.
                if (intent.resolveActivity(getContext().getPackageManager()) != null) {
                    getActivity().startActivity(intent);
                } else {
                    Intent appSettings = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + getContext().getPackageName()));
                    getActivity().startActivity(appSettings);
                }
            }
            call.resolve();
        } catch (Exception e) {
            call.reject("باز کردن تنظیمات «هشدارها و یادآورها» ناموفق بود.", e);
        }
    }
}
