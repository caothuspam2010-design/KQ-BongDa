package com.kqbongda.live.update;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Checks GitHub Releases for newer APK versions, downloads with progress,
 * verifies the APK archive header, and launches the Android package installer.
 */
public class AppUpdateManager {

    private static final String TAG = "AppUpdateManager";
    private static final int MAX_REDIRECTS = 6;
    private static final long MIN_VALID_APK_BYTES = 100 * 1024L;

    private static AppUpdateManager instance;
    private final ExecutorService executor = Executors.newFixedThreadPool(2);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile ReleaseInfo latestReleaseCache;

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

        public void cancel() {
            cancelled.set(true);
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
        executor.execute(() -> {
            HttpURLConnection conn = null;
            try {
                conn = openConnectionFollowRedirects(getLatestReleaseApiUrl(), true);
                int code = conn.getResponseCode();
                if (code == 404) {
                    mainHandler.post(() -> callback.onUpToDate(BuildConfig.VERSION_NAME, null));
                    return;
                }
                if (code == 403) {
                    mainHandler.post(() -> callback.onError("GitHub đang giới hạn tốc độ truy vấn. Vui lòng thử lại sau ít phút."));
                    return;
                }
                if (code != 200) {
                    int finalCode = code;
                    mainHandler.post(() -> callback.onError("Không thể kiểm tra cập nhật (HTTP " + finalCode + ")."));
                    return;
                }

                StringBuilder sb = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line);
                    }
                }

                ReleaseInfo release = VersionComparator.parseGitHubReleaseJson(sb.toString());
                if (release == null) {
                    mainHandler.post(() -> callback.onError("Dữ liệu bản phát hành trên GitHub chưa hợp lệ."));
                    return;
                }

                latestReleaseCache = release;
                if (VersionComparator.isNewer(release.getVersionName(), BuildConfig.VERSION_NAME)) {
                    mainHandler.post(() -> callback.onUpdateAvailable(release));
                } else {
                    mainHandler.post(() -> callback.onUpToDate(BuildConfig.VERSION_NAME, release));
                }
            } catch (Exception e) {
                Log.w(TAG, "Update check failed: " + e.getMessage());
                mainHandler.post(() -> callback.onError("Không thể kết nối GitHub để kiểm tra cập nhật. Vui lòng kiểm tra mạng."));
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });
    }

    public DownloadHandle downloadApk(Context context, ReleaseInfo release, DownloadCallback callback) {
        DownloadHandle handle = new DownloadHandle();
        Context appContext = context.getApplicationContext();

        executor.execute(() -> {
            if (release == null || !release.hasApkAsset()) {
                mainHandler.post(() -> callback.onError("Bản phát hành chưa đính kèm tệp cài đặt (.apk)."));
                return;
            }

            File downloadDir = getUpdateDownloadDir(appContext);
            cleanupOldApks(downloadDir);

            String safeName = release.getApkFileName().replaceAll("[^a-zA-Z0-9._-]", "_");
            if (!safeName.endsWith(".apk")) {
                safeName += ".apk";
            }
            File tempFile = new File(downloadDir, safeName + ".part");
            File targetFile = new File(downloadDir, safeName);

            HttpURLConnection conn = null;
            try {
                conn = openConnectionFollowRedirects(release.getApkDownloadUrl(), false);
                int code = conn.getResponseCode();
                if (code != 200) {
                    int finalCode = code;
                    mainHandler.post(() -> callback.onError("Tải bản cập nhật thất bại (HTTP " + finalCode + ")."));
                    return;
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
                        if (now - lastProgressUpdate >= 120) {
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
                    mainHandler.post(() -> callback.onError("Tệp tải về không hợp lệ hoặc bị gián đoạn. Vui lòng thử lại."));
                    return;
                }

                if (targetFile.exists()) {
                    deleteQuietly(targetFile);
                }
                if (!tempFile.renameTo(targetFile)) {
                    targetFile = tempFile;
                }

                final long finalTotal = Math.max(contentLength, targetFile.length());
                final File finalApk = targetFile;
                mainHandler.post(() -> {
                    callback.onProgress(finalApk.length(), finalTotal, 100);
                    callback.onComplete(finalApk);
                });
            } catch (Exception e) {
                deleteQuietly(tempFile);
                if (handle.isCancelled()) {
                    mainHandler.post(callback::onCancelled);
                } else {
                    Log.w(TAG, "APK download failed: " + e.getMessage());
                    mainHandler.post(() -> callback.onError("Lỗi khi tải tệp cập nhật: " + e.getMessage()));
                }
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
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

    public static boolean launchApkInstaller(Context context, File apkFile) {
        if (context == null || apkFile == null || !apkFile.exists()) {
            return false;
        }
        try {
            Uri apkUri;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                apkUri = FileProvider.getUriForFile(
                        context,
                        context.getPackageName() + ".fileprovider",
                        apkFile
                );
            } else {
                apkUri = Uri.fromFile(apkFile);
            }

            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(apkUri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            context.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | IllegalArgumentException e) {
            Log.e(TAG, "Failed to launch APK installer: " + e.getMessage());
            return false;
        }
    }

    private static HttpURLConnection openConnectionFollowRedirects(String urlStr, boolean isApiJson) throws IOException {
        String currentUrl = urlStr;
        for (int redirectCount = 0; redirectCount < MAX_REDIRECTS; redirectCount++) {
            URL url = new URL(currentUrl);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(isApiJson ? 10000 : 30000);
            conn.setRequestProperty("User-Agent", "KQ-BongDa-Android/" + BuildConfig.VERSION_NAME);
            if (isApiJson) {
                conn.setRequestProperty("Accept", "application/vnd.github+json");
            } else {
                conn.setRequestProperty("Accept", "application/octet-stream");
            }

            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_PERM
                    || code == HttpURLConnection.HTTP_MOVED_TEMP
                    || code == HttpURLConnection.HTTP_SEE_OTHER
                    || code == 307
                    || code == 308) {
                String location = conn.getHeaderField("Location");
                conn.disconnect();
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

    private static File getUpdateDownloadDir(Context context) {
        File external = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        File dir = (external != null) ? new File(external, "updates") : new File(context.getCacheDir(), "updates");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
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

    private static boolean isValidApkFile(File file) {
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

    private static void deleteQuietly(File file) {
        if (file != null && file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }
}
