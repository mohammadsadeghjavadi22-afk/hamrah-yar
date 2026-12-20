package ir.hamrahyar.app;

import android.content.Context;
import android.text.Html;
import android.util.Log;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.FileInputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@CapacitorPlugin(name = "MafatihDownload")
public class MafatihDownloadPlugin extends Plugin {
    private static final String TAG = "MafatihOffline";
    private static final String PREFS = "hamrah_yar_mafatih_text";
    private static final String BASE_URL = "https://persianquran.com/dua/mafatih/";
    private static final Pattern ANCHOR = Pattern.compile("<a\\b[^>]*href\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>(.*?)</a>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern PAGE_PATH = Pattern.compile("^/dua/mafatih/(\\d+)/?$");
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private volatile boolean downloading = false;

    private File dataDir() {
        File dir = new File(getContext().getFilesDir(), "mafatih_text");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private String readUrl(String address) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(20000);
        connection.setReadTimeout(30000);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent", "HamrahYar/1.0 (offline reader; source attribution: persianquran.com)");
        connection.setRequestProperty("Accept", "text/html,application/xhtml+xml");
        try {
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code + " for " + address);
            try (InputStream input = connection.getInputStream(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[16384];
                int count;
                while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                return output.toString("UTF-8");
            }
        } finally {
            connection.disconnect();
        }
    }

    private String safeTitle(String html) {
        String plain = html.replaceAll("(?is)<script.*?</script>", "")
                .replaceAll("(?is)<style.*?</style>", "")
                .replaceAll("(?s)<[^>]+>", " ")
                .replace("&nbsp;", " ").replace("&#8217;", "'").replace("&amp;", "&")
                .replaceAll("\\s+", " ").trim();
        if (android.os.Build.VERSION.SDK_INT >= 24) plain = Html.fromHtml(plain, Html.FROM_HTML_MODE_LEGACY).toString().trim();
        return plain;
    }

    private JSONArray parseIndex(String html) throws Exception {
        JSONArray pages = new JSONArray();
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        Matcher matcher = ANCHOR.matcher(html);
        while (matcher.find()) {
            String href = matcher.group(1);
            URI uri = URI.create(BASE_URL).resolve(href);
            if (!"persianquran.com".equalsIgnoreCase(uri.getHost())) continue;
            Matcher path = PAGE_PATH.matcher(uri.getPath());
            if (!path.matches()) continue;
            String id = path.group(1);
            if (!seen.add(id)) continue;
            JSONObject item = new JSONObject();
            item.put("id", id);
            item.put("title", safeTitle(matcher.group(2)));
            item.put("url", uri.toString());
            pages.put(item);
        }
        if (pages.length() == 0) throw new Exception("هیچ صفحه‌ای از فهرست مفاتیح شناسایی نشد.");
        return pages;
    }

    private String readText(File file) throws Exception {
        try (FileInputStream input = new FileInputStream(file); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[16384]; int count; while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return output.toString("UTF-8");
        }
    }

    private void saveText(File file, String value) throws Exception {
        try (FileOutputStream output = new FileOutputStream(file)) {
            output.write(value.getBytes(StandardCharsets.UTF_8));
            output.flush();
        }
    }

    @PluginMethod
    public void downloadTextOffline(PluginCall call) {
        if (downloading) {
            call.resolve();
            return;
        }
        downloading = true;
        getContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("state", "preparing").putString("error", "").apply();
        call.resolve();
        EXECUTOR.execute(() -> {
            try {
                String indexHtml = readUrl(BASE_URL);
                JSONArray pages = parseIndex(indexHtml);
                saveText(new File(dataDir(), "index.html"), indexHtml);
                saveText(new File(dataDir(), "pages.json"), pages.toString());
                int total = pages.length();
                getContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                        .putInt("total", total).putInt("done", 0).putString("state", "downloading").apply();
                AtomicInteger done = new AtomicInteger(0);
                ExecutorService workers = Executors.newFixedThreadPool(4);
                ArrayList<java.util.concurrent.Future<?>> tasks = new ArrayList<>();
                try {
                    for (int i = 0; i < total; i++) {
                        final JSONObject item = pages.getJSONObject(i);
                        tasks.add(workers.submit(() -> {
                            String id = item.getString("id");
                            File pageFile = new File(dataDir(), id + ".html");
                            if (!pageFile.exists() || pageFile.length() == 0) {
                                String html = readUrl(item.getString("url"));
                                saveText(pageFile, html);
                            }
                            int count = done.incrementAndGet();
                            getContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("done", count).apply();
                            return null;
                        }));
                    }
                    for (java.util.concurrent.Future<?> task : tasks) task.get();
                } finally {
                    workers.shutdownNow();
                }
                getContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("state", "complete").apply();
            } catch (Exception e) {
                Log.e(TAG, "Offline text download failed", e);
                getContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                        .putString("state", "failed").putString("error", e.getMessage() == null ? "خطای دریافت محتوا" : e.getMessage()).apply();
            } finally {
                downloading = false;
            }
        });
    }

    @PluginMethod
    public void getTextStatus(PluginCall call) {
        android.content.SharedPreferences prefs = getContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String state = prefs.getString("state", "not_started");
        if (("preparing".equals(state) || "downloading".equals(state)) && !downloading) {
            state = "failed";
            prefs.edit().putString("state", state).putString("error", "دریافت در اجرای قبلی متوقف شد؛ برای ادامه دوباره تلاش کن.").apply();
        }
        JSObject result = new JSObject();
        result.put("state", state);
        result.put("downloadedPages", prefs.getInt("done", 0));
        result.put("totalPages", prefs.getInt("total", 0));
        result.put("error", prefs.getString("error", ""));
        call.resolve(result);
    }

    @PluginMethod
    public void getOfflineIndex(PluginCall call) {
        try {
            File index = new File(dataDir(), "pages.json");
            if (!index.exists()) {
                JSObject empty = new JSObject();
                empty.put("pages", new JSArray());
                call.resolve(empty);
                return;
            }
            JSONArray stored = new JSONArray(readText(index));
            JSONArray available = new JSONArray();
            for (int i = 0; i < stored.length(); i++) {
                JSONObject item = stored.getJSONObject(i);
                File page = new File(dataDir(), item.getString("id") + ".html");
                if (page.exists() && page.length() > 0) available.put(item);
            }
            JSObject result = new JSObject();
            result.put("pages", new JSArray(available.toString()));
            result.put("available", available.length() > 0);
            call.resolve(result);
        } catch (Exception e) {
            call.reject("فهرست آفلاین مفاتیح خوانده نشد.", e);
        }
    }

    private String normalizeSearch(String value) {
        String normalized = java.text.Normalizer.normalize(value == null ? "" : value, java.text.Normalizer.Form.NFKC);
        normalized = normalized.replace('ي', 'ی').replace('ى', 'ی').replace('ك', 'ک').replace("ـ", "").replace("\u200c", "");
        return normalized.replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim();
    }

    @PluginMethod
    public void searchOfflineText(PluginCall call) {
        String query = normalizeSearch(call.getString("query", ""));
        JSObject result = new JSObject();
        try {
            JSONArray stored = new JSONArray(readText(new File(dataDir(), "pages.json")));
            JSONArray matches = new JSONArray();
            if (query.length() < 2) {
                result.put("pages", new JSArray(matches));
                call.resolve(result);
                return;
            }
            for (int i = 0; i < stored.length(); i++) {
                JSONObject item = stored.getJSONObject(i);
                File page = new File(dataDir(), item.getString("id") + ".html");
                if (!page.exists() || page.length() == 0) continue;
                String html = readText(page).replaceAll("(?is)<script.*?</script>", "").replaceAll("(?is)<style.*?</style>", "").replaceAll("(?s)<[^>]+>", " ");
                String plain = android.os.Build.VERSION.SDK_INT >= 24
                        ? Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY).toString()
                        : Html.fromHtml(html).toString();
                if (normalizeSearch(plain).contains(query)) matches.put(item);
            }
            result.put("pages", new JSArray(matches.toString()));
            result.put("matchCount", matches.length());
            call.resolve(result);
        } catch (Exception e) {
            call.reject("جست‌وجوی متن آفلاین ناموفق بود.", e);
        }
    }

    @PluginMethod
    public void readOfflinePage(PluginCall call) {
        String id = call.getString("id", "");
        if (!id.matches("\\d+")) {
            call.reject("شناسه صفحه معتبر نیست.");
            return;
        }
        try {
            File page = new File(dataDir(), id + ".html");
            if (!page.exists()) {
                call.reject("این بخش هنوز ذخیره نشده است.");
                return;
            }
            String html = readText(page);
            JSObject result = new JSObject();
            result.put("html", html);
            call.resolve(result);
        } catch (Exception e) {
            call.reject("خواندن صفحه آفلاین ناموفق بود.", e);
        }
    }
}
