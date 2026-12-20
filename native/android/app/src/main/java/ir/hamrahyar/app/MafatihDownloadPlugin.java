package ir.hamrahyar.app;

import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.util.Log;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "MafatihDownload")
public class MafatihDownloadPlugin extends Plugin {
    private static final String TAG = "MafatihDownload";
    private static final String PREFS = "hamrah_yar_mafatih";
    private static final String KEY_ID = "download_id";
    private static final String PDF_URL = "https://upload.wikimedia.org/wikipedia/commons/f/f0/%DA%A9%D8%AA%D8%A7%D8%A8_%D9%85%D9%81%D8%A7%D8%AA%DB%8C%D8%AD_%D8%A7%D9%84%D8%AC%D9%86%D8%A7%D9%86.pdf";

    private long savedId() {
        return getContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_ID, -1L);
    }

    private Cursor query(long id) {
        DownloadManager manager = (DownloadManager) getContext().getSystemService(Context.DOWNLOAD_SERVICE);
        if (manager == null || id < 0) return null;
        return manager.query(new DownloadManager.Query().setFilterById(id));
    }

    @PluginMethod
    public void download(PluginCall call) {
        try {
            DownloadManager manager = (DownloadManager) getContext().getSystemService(Context.DOWNLOAD_SERVICE);
            if (manager == null) {
                call.reject("سرویس دانلود اندروید در دسترس نیست.");
                return;
            }
            long existing = savedId();
            try (Cursor cursor = query(existing)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                    if (status == DownloadManager.STATUS_PENDING || status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PAUSED || status == DownloadManager.STATUS_SUCCESSFUL) {
                        JSObject result = new JSObject();
                        result.put("downloadId", existing);
                        call.resolve(result);
                        return;
                    }
                }
            }
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(PDF_URL));
            request.setTitle("مفاتیح‌الجنان");
            request.setDescription("دریافت نسخهٔ اسکن‌شده برای مطالعهٔ آفلاین");
            request.setMimeType("application/pdf");
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(false);
            request.setDestinationInExternalFilesDir(getContext(), Environment.DIRECTORY_DOWNLOADS, "Mafatih-al-Jinan.pdf");
            long id = manager.enqueue(request);
            getContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(KEY_ID, id).apply();
            JSObject result = new JSObject();
            result.put("downloadId", id);
            call.resolve(result);
        } catch (Exception e) {
            Log.e(TAG, "Unable to enqueue Mafatih download", e);
            call.reject("شروع دانلود مفاتیح‌الجنان ناموفق بود.", e);
        }
    }

    @PluginMethod
    public void getDownloadStatus(PluginCall call) {
        long id = savedId();
        JSObject result = new JSObject();
        if (id < 0) {
            result.put("state", "not_started");
            result.put("progress", 0);
            call.resolve(result);
            return;
        }
        try (Cursor cursor = query(id)) {
            if (cursor == null || !cursor.moveToFirst()) {
                result.put("state", "failed");
                result.put("progress", 0);
                call.resolve(result);
                return;
            }
            int status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
            long downloaded = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
            long total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
            String state = "failed";
            if (status == DownloadManager.STATUS_PENDING) state = "pending";
            else if (status == DownloadManager.STATUS_RUNNING) state = "running";
            else if (status == DownloadManager.STATUS_PAUSED) state = "paused";
            else if (status == DownloadManager.STATUS_SUCCESSFUL) state = "successful";
            int progress = total > 0 ? (int) Math.min(100, (downloaded * 100L) / total) : -1;
            result.put("state", state);
            result.put("progress", progress);
            result.put("downloadedBytes", downloaded);
            result.put("totalBytes", total);
            call.resolve(result);
        } catch (Exception e) {
            call.reject("خواندن وضعیت دانلود ناموفق بود.", e);
        }
    }

    @PluginMethod
    public void openDownloaded(PluginCall call) {
        long id = savedId();
        try {
            DownloadManager manager = (DownloadManager) getContext().getSystemService(Context.DOWNLOAD_SERVICE);
            Uri uri = manager == null ? null : manager.getUriForDownloadedFile(id);
            if (uri == null) {
                call.reject("فایل مفاتیح هنوز دانلود نشده است.");
                return;
            }
            Intent view = new Intent(Intent.ACTION_VIEW);
            view.setDataAndType(uri, "application/pdf");
            view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent chooser = Intent.createChooser(view, "بازکردن مفاتیح‌الجنان");
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(chooser);
            call.resolve();
        } catch (Exception e) {
            call.reject("برای بازکردن PDF، یک برنامهٔ نمایش PDF نصب یا فعال کن.", e);
        }
    }
}
