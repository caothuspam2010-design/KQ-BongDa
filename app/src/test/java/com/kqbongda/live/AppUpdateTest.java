package com.kqbongda.live;

import com.kqbongda.live.update.ReleaseInfo;
import com.kqbongda.live.update.VersionComparator;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class AppUpdateTest {

    @Test
    public void normalizeVersion_stripsPrefixAndSuffix() {
        assertEquals("1.7.0", VersionComparator.normalizeVersion("v1.7.0"));
        assertEquals("2.0.1", VersionComparator.normalizeVersion("V2.0.1-pro"));
        assertEquals("1.10.0", VersionComparator.normalizeVersion(" 1.10.0 Pro "));
    }

    @Test
    public void isNewer_comparesSemanticVersionsAccurately() {
        assertTrue(VersionComparator.isNewer("v1.7.1", "1.7.0"));
        assertTrue(VersionComparator.isNewer("v1.10.0", "1.9.9"));
        assertTrue(VersionComparator.isNewer("2.0", "1.9.5"));
        assertFalse(VersionComparator.isNewer("v1.7.0", "1.7.0"));
        assertFalse(VersionComparator.isNewer("v1.6.9", "1.7.0"));
        assertEquals(0, VersionComparator.compare("v1.7", "1.7.0"));
    }

    @Test
    public void parseGitHubReleaseJson_extractsApkAssetAndMetadata() {
        String sampleJson = "{"
                + "\"tag_name\": \"v1.8.0\","
                + "\"name\": \"KQ Bóng Đá v1.8.0\","
                + "\"body\": \"- Nâng cấp giao diện\\n- Sửa lỗi tỷ số\","
                + "\"html_url\": \"https://github.com/caothuspam2010-design/KQ-BongDa/releases/tag/v1.8.0\","
                + "\"published_at\": \"2026-12-09T10:00:00Z\","
                + "\"assets\": ["
                + "  {\"name\": \"checksums.txt\", \"size\": 128, \"browser_download_url\": \"https://example.com/checksums.txt\"},"
                + "  {\"name\": \"KQ_BongDa_v1.8.0.apk\", \"size\": 4823449, \"browser_download_url\": \"https://github.com/caothuspam2010-design/KQ-BongDa/releases/download/v1.8.0/KQ_BongDa_v1.8.0.apk\"}"
                + "]"
                + "}";

        ReleaseInfo info = VersionComparator.parseGitHubReleaseJson(sampleJson);
        assertNotNull(info);
        assertEquals("v1.8.0", info.getTagName());
        assertEquals("1.8.0", info.getVersionName());
        assertEquals("KQ_BongDa_v1.8.0.apk", info.getApkFileName());
        assertEquals(4823449L, info.getApkSizeBytes());
        assertTrue(info.hasApkAsset());
        assertTrue(info.getApkDownloadUrl().endsWith(".apk"));
        assertEquals("4.6 MB", VersionComparator.formatFileSize(info.getApkSizeBytes()));
    }

    @Test
    public void webFallbackParsers_extractTagAndApkUrlWithoutApi() {
        String latestJson = "{\"id\":486426623,\"tag_name\":\"v2.0.2\",\"update_url\":\"/caothuspam2010-design/KQ-BongDa/releases/tag/v2.0.2\"}";
        String tag = VersionComparator.parseTagNameFromWebLatestJson(latestJson);
        assertEquals("v2.0.2", tag);

        String expandedHtml = "<ul><li>"
                + "<a href=\"/caothuspam2010-design/KQ-BongDa/releases/download/v2.0.2/KQ_BongDa_v2.0.2.apk\" rel=\"nofollow\">"
                + "KQ_BongDa_v2.0.2.apk</a>"
                + "</li></ul>";
        ReleaseInfo fallback = VersionComparator.parseReleaseFromExpandedAssetsHtml(
                tag, expandedHtml, "caothuspam2010-design", "KQ-BongDa");
        assertNotNull(fallback);
        assertEquals("v2.0.2", fallback.getTagName());
        assertEquals("2.0.2", fallback.getVersionName());
        assertEquals("KQ_BongDa_v2.0.2.apk", fallback.getApkFileName());
        assertTrue(fallback.hasApkAsset());
        assertEquals("https://github.com/caothuspam2010-design/KQ-BongDa/releases/download/v2.0.2/KQ_BongDa_v2.0.2.apk",
                fallback.getApkDownloadUrl());
    }
}
