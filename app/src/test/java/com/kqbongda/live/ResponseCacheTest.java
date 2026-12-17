package com.kqbongda.live;

import com.kqbongda.live.util.ResponseCache;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ResponseCacheTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void storesAndReadsFreshAndStaleEntriesFromDiskAndMemory() throws Exception {
        File dir = tempFolder.newFolder("cache_test");
        ResponseCache cache = ResponseCache.getInstance();
        cache.initWithDir(dir);
        cache.clearAll();

        cache.put("https://example.com/scoreboard", "{\"ok\":true}");
        assertEquals("{\"ok\":true}", cache.getFresh("https://example.com/scoreboard", 60_000L));
        assertEquals("{\"ok\":true}", cache.getStale("https://example.com/scoreboard"));
        assertTrue(cache.getDiskCacheSizeBytes() > 0);

        // Zero TTL should not count as fresh, while stale fallback still succeeds
        assertNull(cache.getFresh("https://example.com/scoreboard", 0L));
        assertEquals("{\"ok\":true}", cache.getStale("https://example.com/scoreboard"));

        cache.clearAll();
        assertNull(cache.getStale("https://example.com/scoreboard"));
        assertEquals(0L, cache.getDiskCacheSizeBytes());
    }
}
