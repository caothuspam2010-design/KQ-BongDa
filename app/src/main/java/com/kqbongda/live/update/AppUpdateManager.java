package com.kqbongda.live.update;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import androidx.core.content.FileProvider;

import com.kqbongda.live.BuildConfig;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Checks GitHub Releases (API + rate-limit-free Web fallback) for newer APK versions,
 * downloads reliably with retries and progress, verifies the APK archive header,
 * persists pending installs across permission restarts, and launches the Android installer.
 */
public class AppUpdateManager {

    private static final String TAG = "AppUpdateManager";
    private static final int MAX_REDIRECTS = 10;
    private static final long MIN_VALID_APK_BYTES = 100 * 1024L;
    private static final long CACHE_FRESH_MS = 3 * 60 * 1000L;
    private static final int MAX_DOWNLOAD_ATTEMPTS = 2;

    private static final String PREFS_OTA = "kq_bongda_ota_prefs";
    private static final String KEY_PENDING_APK_PATH = "pending_apk_path";
    private static final String KEY_PENDING_APK_VERSION = "pending_apk_version";

    private static AppUpdateManager instance;
    private final ExecutorService checkExecutor = Executors.newCachedThreadPool();
    private final ExecutorService downloadExecutor = Executors.newCachedThreadPool();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile ReleaseInfo latestReleaseCache;
    private volatile long latestReleaseFetchedAtMs = 0L;

    public interface CheckCallback {
        void onUpdateAvailable(ReleaseInfo release);
        void onUpToDate(String currentVersion, ReleaseInfo latestRelease);
        void onError(String errorMessage);
    }

    public interface DownloadCallback {
        void onProgress(long downloadedBytes, long totalBytes, int percent);
        void onComplete(File apkFile);
        void onCancelled();
        void onError(String errorMessage);
    }

    public static class DownloadHandle {
        private final AtomicBoolean cancelled = new AtomicBoolean(false);
        private volatile HttpURLConnection activeConnection;

        void attachConnection(HttpURLConnection conn) {
            this.activeConnection = conn;
            if (cancelled.get() && conn != null) {
                disconnectQuietly(conn);
            }
        }

        void detachConnection(HttpURLConnection conn) {
            if (this.activeConnection == conn) {
                this.activeConnection = null;
            }
        }

        public void cancel() {
            cancelled.set(true);
            HttpURLConnection conn = this.activeConnection;
            if (conn != null) {
                new Thread(() -> disconnectQuietly(conn), "ota-cancel").start();
            }
        }

        public boolean isCancelled() {
            return cancelled.get();
        }
    }

    private AppUpdateManager() {
    }

    public static synchronized AppUpdateManager getInstance() {
        if (instance == null) {
            instance = new AppUpdateManager();
        }
        return instance;
    }

    public static String getLatestReleaseApiUrl() {
        return "https://api.github.com/repos/"
                + BuildConfig.GITHUB_OWNER + "/"
                + BuildConfig.GITHUB_REPO + "/releases/latest";
    }

    public static String getLatestReleaseWebJsonUrl() {
        return "https://github.com/"
                + BuildConfig.GITHUB_OWNER + "/"
                + BuildConfig.GITHUB_REPO + "/releases/latest";
    }

    public static String getExpandedAssetsWebUrl(String tagName) {
        return "https://github.com/"
                + BuildConfig.GITHUB_OWNER + "/"
                + BuildConfig.GITHUB_REPO + "/releases/expanded_assets/" + tagName;
    }

    public static String getRepoReleasesWebUrl() {
        return "https://github.com/"
                + BuildConfig.GITHUB_OWNER + "/"
                + BuildConfig.GITHUB_REPO + "/releases";
    }

    public ReleaseInfo getCachedLatestRelease() {
        return latestReleaseCache;
    }

    public boolean hasCachedNewerVersion() {
        ReleaseInfo cached = latestReleaseCache;
        return cached != null && VersionComparator.isNewer(cached.getVersionName(), BuildConfig.VERSION_NAME);
    }

    public void checkForUpdates(CheckCallback callback) {
        checkForUpdates(true, callback);
    }

    public void checkForUpdates(boolean forceRefresh, CheckCallback callback) {
        if (!forceRefresh && latestReleaseCache != null
                && (System.currentTimeMillis() - latestReleaseFetchedAtMs) <= CACHE_FRESH_MS) {
            ReleaseInfo cached = latestReleaseCache;
            if (VersionComparator.isNewer(cached.getVersionName(), BuildConfig.VERSION_NAME)) {
                mainHandler.post(() -> callback.onUpdateAvailable(cached));
                return;
            }
        }

        checkExecutor.execute(() -> {
            ReleaseInfo release = null;
            int apiStatus = -1;
            String lastErrorDetail = null;

            // 1. Primary: GitHub REST API
            try {
                HttpResult apiResult = fetchStringWithRedirects(
                        getLatestReleaseApiUrl(),
                        "application/vnd.github+json"
                );
                apiStatus = apiResult.statusCode;
                if (apiStatus == 200) {
                    release = VersionComparator.parseGitHubReleaseJson(apiResult.body);
                } else {
                    lastErrorDetail = "HTTP " + apiStatus;
                }
            } catch (Exception e) {
                lastErrorDetail = e.getMessage();
                Log.w(TAG, "GitHub API update check failed: " + lastErrorDetail);
            }

            // 2. Fallback: GitHub Web releases/latest + expanded_assets (bypasses API rate limits)
            if (release == null || !release.hasApkAsset()) {
                try {
                    ReleaseInfo webRelease = fetchLatestReleaseViaWebFallback();
                    if (webRelease != null && webRelease.hasApkAsset()) {
                        release = webRelease;
                    }
                } catch (Exception e) {
                    if (lastErrorDetail == null) {
                        lastErrorDetail = e.getMessage();
                    }
                    Log.w(TAG, "GitHub Web fallback check failed: " + e.getMessage());
                }
            }

            if (release != null) {
                latestReleaseCache = release;
                latestReleaseFetchedAtMs = System.currentTimeMillis();
                final ReleaseInfo resolved = release;
                if (VersionComparator.isNewer(resolved.getVersionName(), BuildConfig.VERSION_NAME)) {
                    mainHandler.post(() -> callback.onUpdateAvailable(resolved));
                } else {
                    mainHandler.post(() -> callback.onUpToDate(BuildConfig.VERSION_NAME, resolved));
                }
                return;
            }

            if (apiStatus == 404) {
                mainHandler.post(() -> callback.onUpToDate(BuildConfig.VERSION_NAME, null));
            } else if (apiStatus == 403 || apiStatus == 429) {
                mainHandler.post(() -> callback.onError(
                        "GitHub đang giới hạn truy vấn. Vui lòng thử lại sau ít phút."));
            } else {
                mainHandler.post(() -> callback.onError(
                        "Không thể kết nối GitHub để kiểm tra cập nhật. Vui lòng kiểm tra mạng."));
            }
        });
    }

    private ReleaseInfo fetchLatestReleaseViaWebFallback() throws IOException {
        HttpResult latestResult = fetchStringWithRedirects(
                getLatestReleaseWebJsonUrl(),
                "application/json"
        );
        if (latestResult.statusCode != 200) {
            return null;
        }
        String tagName = VersionComparator.parseTagNameFromWebLatestJson(latestResult.body);
        if (tagName.isEmpty()) {
            return null;
        }
        HttpResult assetsResult = fetchStringWithRedirects(
                getExpandedAssetsWebUrl(tagName),
                "text/html,application/xhtml+xml"
        );
        if (assetsResult.statusCode != 200) {
            return null;
        }
        return VersionComparator.parseReleaseFromExpandedAssetsHtml(
                tagName,
                assetsResult.body,
                BuildConfig.GITHUB_OWNER,
                BuildConfig.GITHUB_REPO
        );
    }

    public DownloadHandle downloadApk(Context context, ReleaseInfo release, DownloadCallback callback) {
        DownloadHandle handle = new DownloadHandle();
        Context appContext = context.getApplicationContext();

        downloadExecutor.execute(() -> {
            if (release == null || !release.hasApkAsset()) {
                mainHandler.post(() -> callback.onError("Bản phát hành chưa đính kèm tệp cài đặt (.apk)."));
                return;
            }

            mainHandler.post(() -> callback.onProgress(0L, release.getApkSizeBytes(),
                    release.getApkSizeBytes() > 0 ? 0 : -1));

            File downloadDir = getWritableDownloadDir(appContext);
            if (downloadDir == null) {
                mainHandler.post(() -> callback.onError("Không có quyền ghi vào bộ nhớ để tải tệp APK."));
                return;
            }

            String safeName = sanitizeApkFileName(release.getApkFileName());
            File targetFile = new File(downloadDir, safeName);

            // Reuse already-downloaded verified APK if exact size matches
            if (release.getApkSizeBytes() > 0
                    && targetFile.exists()
                    && targetFile.length() == release.getApkSizeBytes()
                    && isValidApkFile(targetFile)) {
                final long size = targetFile.length();
                mainHandler.post(() -> {
                    callback.onProgress(size, size, 100);
                    callback.onComplete(targetFile);
                });
                return;
            }

            cleanupOldApks(downloadDir);
            File tempFile = new File(downloadDir, safeName + ".part");

            Exception lastFailure = null;
            for (int attempt = 1; attempt <= MAX_DOWNLOAD_ATTEMPTS; attempt++) {
                if (handle.isCancelled()) {
                    deleteQuietly(tempFile);
                    mainHandler.post(callback::onCancelled);
                    return;
                }

                HttpURLConnection conn = null;
                try {
                    conn = openConnectionFollowRedirects(release.getApkDownloadUrl(), "application/octet-stream", false);
                    handle.attachConnection(conn);

                    int code = conn.getResponseCode();
                    if (code != 200) {
                        throw new IOException("HTTP " + code);
                    }

                    long contentLength = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N)
                            ? conn.getContentLengthLong()
                            : conn.getContentLength();
                    if (contentLength <= 0) {
                        contentLength = release.getApkSizeBytes();
                    }

                    long totalDownloaded = 0L;
                    long lastProgressUpdate = 0L;
                    byte[] buffer = new byte[16 * 1024];

                    try (InputStream in = new BufferedInputStream(conn.getInputStream());
                         FileOutputStream out = new FileOutputStream(tempFile)) {
                        int bytesRead;
                        while ((bytesRead = in.read(buffer)) != -1) {
                            if (handle.isCancelled()) {
                                deleteQuietly(tempFile);
                                mainHandler.post(callback::onCancelled);
                                return;
                            }
                            out.write(buffer, 0, bytesRead);
                            totalDownloaded += bytesRead;

                            long now = System.currentTimeMillis();
                            if (now - lastProgressUpdate >= 100) {
                                lastProgressUpdate = now;
                                long dl = totalDownloaded;
                                long total = contentLength;
                                int pct = total > 0 ? (int) Math.min(100L, (dl * 100L) / total) : -1;
                                mainHandler.post(() -> callback.onProgress(dl, total, pct));
                            }
                        }
                        out.flush();
                    }

                    if (handle.isCancelled()) {
                        deleteQuietly(tempFile);
                        mainHandler.post(callback::onCancelled);
                        return;
                    }

                    if (!isValidApkFile(tempFile)) {
                        deleteQuietly(tempFile);
                        throw new IOException("Tệp tải về không hợp lệ hoặc chưa hoàn chỉnh.");
                    }

                    File finalApk = finalizeApkFile(tempFile, targetFile);
                    long finalLen = finalApk.length();
                    long finalTotal = Math.max(contentLength, finalLen);
                    mainHandler.post(() -> {
                        callback.onProgress(finalLen, finalTotal, 100);
                        callback.onComplete(finalApk);
                    });
                    return;

                } catch (Exception e) {
                    lastFailure = e;
                    deleteQuietly(tempFile);
                    if (handle.isCancelled()) {
                        mainHandler.post(callback::onCancelled);
                        return;
                    }
                    Log.w(TAG, "APK download attempt " + attempt + " failed: " + e.getMessage());
                } finally {
                    handle.detachConnection(conn);
                    disconnectQuietly(conn);
                }
            }

            final String errMsg = (lastFailure != null && lastFailure.getMessage() != null)
                    ? lastFailure.getMessage()
                    : "Kết nối bị gián đoạn";
            mainHandler.post(() -> callback.onError("Không thể tải tệp cập nhật (" + errMsg + "). Vui lòng thử lại."));
        });

        return handle;
    }

    public static boolean canInstallPackages(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return context.getPackageManager().canRequestPackageInstalls();
        }
        return true;
    }

    public static Intent buildUnknownSourcesSettingsIntent(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + context.getPackageName()));
        }
        return new Intent(Settings.ACTION_SECURITY_SETTINGS);
    }

    public static Intent buildGenericUnknownSourcesFallbackIntent() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
        }
        return new Intent(Settings.ACTION_SECURITY_SETTINGS);
    }

    /**
     * Persists pending APK path so Android 11+ process restarts after granting
     * "Install unknown apps" permission can immediately resume installation in onResume().
     */
    public static void savePendingInstallApk(Context context, File apkFile, String versionName) {
        if (context == null || apkFile == null) return;
        SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(PREFS_OTA, Context.MODE_PRIVATE);
        prefs.edit()
                .putString(KEY_PENDING_APK_PATH, apkFile.getAbsolutePath())
                .putString(KEY_PENDING_APK_VERSION, versionName != null ? versionName : "")
                .apply();
    }

    public static void clearPendingInstallApk(Context context) {
        if (context == null) return;
        SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(PREFS_OTA, Context.MODE_PRIVATE);
        prefs.edit().remove(KEY_PENDING_APK_PATH).remove(KEY_PENDING_APK_VERSION).apply();
    }

    public static File consumePendingInstallApkIfReady(Context context) {
        if (context == null || !canInstallPackages(context)) return null;
        SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(PREFS_OTA, Context.MODE_PRIVATE);
        String path = prefs.getString(KEY_PENDING_APK_PATH, "");
        String targetVer = prefs.getString(KEY_PENDING_APK_VERSION, "");
        if (path == null || path.isEmpty()) return null;

        prefs.edit().remove(KEY_PENDING_APK_PATH).remove(KEY_PENDING_APK_VERSION).apply();

        if (!targetVer.isEmpty() && !VersionComparator.isNewer(targetVer, BuildConfig.VERSION_NAME)) {
            return null;
        }
        File file = new File(path);
        return isValidApkFile(file) ? file : null;
    }

    public static boolean launchApkInstaller(Context context, File apkFile) {
        if (context == null || !isValidApkFile(apkFile)) {
            return false;
        }
        clearPendingInstallApk(context);

        Uri apkUri;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                apkUri = FileProvider.getUriForFile(
                        context,
                        context.getPackageName() + ".fileprovider",
                        apkFile
                );
            } else {
                apkUri = Uri.fromFile(apkFile);
            }
        } catch (IllegalArgumentException e) {
            Log.e(TAG, "FileProvider URI failed for " + apkFile.getAbsolutePath() + ": " + e.getMessage());
            return false;
        }

        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(apkUri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN) {
                intent.setClipData(ClipData.newRawUri("APK", apkUri));
            }
            context.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException | IllegalArgumentException e) {
            Log.w(TAG, "ACTION_VIEW installer fallback: " + e.getMessage());
            try {
                @SuppressWarnings("deprecation")
                Intent installIntent = new Intent(Intent.ACTION_INSTALL_PACKAGE);
                installIntent.setData(apkUri);
                installIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                installIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                context.startActivity(installIntent);
                return true;
            } catch (Exception ex) {
                Log.e(TAG, "Failed to launch APK installer: " + ex.getMessage());
                return false;
            }
        }
    }

    private static class HttpResult {
        final int statusCode;
        final String body;

        HttpResult(int statusCode, String body) {
            this.statusCode = statusCode;
            this.body = body;
        }
    }

    private static HttpResult fetchStringWithRedirects(String urlStr, String acceptHeader) throws IOException {
        HttpURLConnection conn = null;
        try {
            conn = openConnectionFollowRedirects(urlStr, acceptHeader, true);
            int code = conn.getResponseCode();
            if (code != 200) {
                return new HttpResult(code, "");
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
            }
            return new HttpResult(code, sb.toString());
        } finally {
            disconnectQuietly(conn);
        }
    }

    private static HttpURLConnection openConnectionFollowRedirects(String urlStr,
                                                                   String acceptHeader,
                                                                   boolean isShortRequest) throws IOException {
        String currentUrl = urlStr;
        for (int redirectCount = 0; redirectCount < MAX_REDIRECTS; redirectCount++) {
            URL url = new URL(currentUrl);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(isShortRequest ? 12000 : 30000);
            conn.setRequestProperty("User-Agent", "KQ-BongDa-Android/" + BuildConfig.VERSION_NAME);
            conn.setRequestProperty("Accept", acceptHeader);
            if (!isShortRequest) {
                conn.setRequestProperty("Accept-Encoding", "identity");
            }

            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_PERM
                    || code == HttpURLConnection.HTTP_MOVED_TEMP
                    || code == HttpURLConnection.HTTP_SEE_OTHER
                    || code == 307
                    || code == 308) {
                String location = conn.getHeaderField("Location");
                disconnectQuietly(conn);
                if (location == null || location.trim().isEmpty()) {
                    throw new IOException("Empty redirect location");
                }
                currentUrl = new URL(url, location).toExternalForm();
            } else {
                return conn;
            }
        }
        throw new IOException("Too many redirects");
    }

    private static String sanitizeApkFileName(String rawName) {
        String base = (rawName != null && !rawName.trim().isEmpty()) ? rawName.trim() : "KQ_BongDa_update.apk";
        String safeName = base.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (!safeName.toLowerCase(java.util.Locale.ROOT).endsWith(".apk")) {
            safeName += ".apk";
        }
        return safeName;
    }

    private static File getWritableDownloadDir(Context context) {
        List<File> candidates = new ArrayList<>();
        if (Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState())) {
            File extDownloads = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (extDownloads != null) {
                candidates.add(new File(extDownloads, "updates"));
            }
        }
        candidates.add(new File(context.getCacheDir(), "updates"));
        candidates.add(new File(context.getFilesDir(), "updates"));

        for (File dir : candidates) {
            if ((dir.exists() || dir.mkdirs()) && dir.isDirectory() && dir.canWrite()) {
                return dir;
            }
        }
        return null;
    }

    private static File finalizeApkFile(File tempFile, File targetFile) throws IOException {
        if (targetFile.exists()) {
            deleteQuietly(targetFile);
        }
        if (tempFile.renameTo(targetFile) && targetFile.exists()) {
            return targetFile;
        }
        // Cross-mount or FUSE fallback: copy to ensure filename ends with .apk
        byte[] buf = new byte[16 * 1024];
        try (InputStream in = new FileInputStream(tempFile);
             FileOutputStream out = new FileOutputStream(targetFile)) {
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            out.flush();
        }
        deleteQuietly(tempFile);
        return targetFile;
    }

    private static void cleanupOldApks(File dir) {
        if (dir == null || !dir.isDirectory()) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isFile() && (f.getName().endsWith(".apk") || f.getName().endsWith(".part"))) {
                deleteQuietly(f);
            }
        }
    }

    public static boolean isValidApkFile(File file) {
        if (file == null || !file.exists() || file.length() < MIN_VALID_APK_BYTES) {
            return false;
        }
        byte[] header = new byte[4];
        try (FileInputStream fis = new FileInputStream(file)) {
            int read = fis.read(header);
            // APK files are ZIP archives starting with PK\x03\x04
            return read == 4
                    && header[0] == 0x50
                    && header[1] == 0x4B
                    && header[2] == 0x03
                    && header[3] == 0x04;
        } catch (IOException e) {
            return false;
        }
    }

    private static void disconnectQuietly(HttpURLConnection conn) {
        if (conn != null) {
            try {
                conn.disconnect();
            } catch (Exception ignored) {
            }
        }
    }

    private static void deleteQuietly(File file) {
        if (file != null && file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }
}
