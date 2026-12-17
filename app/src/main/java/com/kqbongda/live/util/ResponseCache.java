package com.kqbongda.live.util;

import android.content.Context;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Two-tier (RAM + Disk) HTTP JSON cache with TTL freshness and offline stale fallback.
 */
public class ResponseCache {

    private static final String TAG = "ResponseCache";
    private static final int MAX_MEMORY_ENTRIES = 64;

    private static ResponseCache instance;
    private final Map<String, CacheEntry> memoryCache = new LinkedHashMap<>(32, 0.75f, true);
    private File diskDir;

    public static class CacheEntry {
        public final String payload;
        public final long savedAtMillis;

        public CacheEntry(String payload, long savedAtMillis) {
            this.payload = payload;
            this.savedAtMillis = savedAtMillis;
        }

        public boolean isFresh(long ttlMillis, long nowMillis) {
            return (nowMillis - savedAtMillis) <= ttlMillis;
        }
    }

    private ResponseCache() {
    }

    public static synchronized ResponseCache getInstance() {
        if (instance == null) {
            instance = new ResponseCache();
        }
        return instance;
    }

    public synchronized void init(Context context) {
        if (context == null) return;
        File dir = new File(context.getApplicationContext().getCacheDir(), "espn_api_cache");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        this.diskDir = dir;
    }

    public synchronized void initWithDir(File directory) {
        if (directory != null && !directory.exists()) {
            //noinspection ResultOfMethodCallIgnored
            directory.mkdirs();
        }
        this.diskDir = directory;
    }

    public synchronized String getFresh(String key, long ttlMillis) {
        if (key == null || ttlMillis <= 0) return null;
        CacheEntry entry = getEntry(key);
        if (entry != null && entry.isFresh(ttlMillis, System.currentTimeMillis())) {
            return entry.payload;
        }
        return null;
    }

    public synchronized String getStale(String key) {
        if (key == null) return null;
        CacheEntry entry = getEntry(key);
        return entry != null ? entry.payload : null;
    }

    public synchronized void put(String key, String payload) {
        if (key == null || payload == null || payload.isEmpty()) return;
        long now = System.currentTimeMillis();
        memoryCache.put(key, new CacheEntry(payload, now));
        trimMemoryIfNeeded();
        writeToDisk(key, payload, now);
    }

    public synchronized void clearAll() {
        memoryCache.clear();
        if (diskDir != null && diskDir.isDirectory()) {
            File[] files = diskDir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (f.isFile()) {
                        //noinspection ResultOfMethodCallIgnored
                        f.delete();
                    }
                }
            }
        }
    }

    public synchronized long getDiskCacheSizeBytes() {
        if (diskDir == null || !diskDir.isDirectory()) return 0L;
        long total = 0L;
        File[] files = diskDir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (f.isFile()) total += f.length();
            }
        }
        return total;
    }

    private CacheEntry getEntry(String key) {
        CacheEntry mem = memoryCache.get(key);
        if (mem != null) {
            return mem;
        }
        CacheEntry disk = readFromDisk(key);
        if (disk != null) {
            memoryCache.put(key, disk);
            trimMemoryIfNeeded();
        }
        return disk;
    }

    private void trimMemoryIfNeeded() {
        while (memoryCache.size() > MAX_MEMORY_ENTRIES) {
            Iterator<String> it = memoryCache.keySet().iterator();
            if (it.hasNext()) {
                it.next();
                it.remove();
            } else {
                break;
            }
        }
    }

    private File fileForKey(String key) {
        if (diskDir == null) return null;
        return new File(diskDir, hashKey(key) + ".cache");
    }

    private void writeToDisk(String key, String payload, long timestamp) {
        File file = fileForKey(key);
        if (file == null) return;
        try (FileOutputStream fos = new FileOutputStream(file)) {
            String header = timestamp + "\n";
            fos.write(header.getBytes(StandardCharsets.UTF_8));
            fos.write(payload.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            Log.w(TAG, "Cache write failed: " + e.getMessage());
        }
    }

    private CacheEntry readFromDisk(String key) {
        File file = fileForKey(key);
        if (file == null || !file.exists() || !file.isFile()) return null;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String firstLine = reader.readLine();
            if (firstLine == null) return null;
            long savedAt = Long.parseLong(firstLine.trim());
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(line);
            }
            if (sb.length() == 0) return null;
            return new CacheEntry(sb.toString(), savedAt);
        } catch (Exception e) {
            return null;
        }
    }

    private static String hashKey(String key) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(key.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < Math.min(bytes.length, 16); i++) {
                hex.append(String.format(Locale.ROOT, "%02x", bytes[i]));
            }
            return hex.toString();
        } catch (Exception e) {
            return String.valueOf(key.hashCode() & 0x7fffffff);
        }
    }
}
