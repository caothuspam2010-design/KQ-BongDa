package com.kqbongda.live.update;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Semantic version comparison & GitHub Release JSON parser for OTA updates.
 */
public final class VersionComparator {

    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\d+");

    private VersionComparator() {
    }

    public static String normalizeVersion(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        while (trimmed.startsWith("v") || trimmed.startsWith("V")) {
            trimmed = trimmed.substring(1).trim();
        }
        int dashIdx = trimmed.indexOf('-');
        if (dashIdx > 0) {
            trimmed = trimmed.substring(0, dashIdx);
        }
        int spaceIdx = trimmed.indexOf(' ');
        if (spaceIdx > 0) {
            trimmed = trimmed.substring(0, spaceIdx);
        }
        return trimmed.trim();
    }

    /**
     * Returns > 0 if v1 > v2, < 0 if v1 < v2, 0 if numerically equal.
     */
    public static int compare(String v1, String v2) {
        List<Integer> p1 = parseNumericParts(normalizeVersion(v1));
        List<Integer> p2 = parseNumericParts(normalizeVersion(v2));
        int maxLen = Math.max(p1.size(), p2.size());
        for (int i = 0; i < maxLen; i++) {
            int n1 = i < p1.size() ? p1.get(i) : 0;
            int n2 = i < p2.size() ? p2.get(i) : 0;
            if (n1 != n2) {
                return Integer.compare(n1, n2);
            }
        }
        return 0;
    }

    public static boolean isNewer(String remoteVersion, String currentVersion) {
        return compare(remoteVersion, currentVersion) > 0;
    }

    private static List<Integer> parseNumericParts(String version) {
        List<Integer> parts = new ArrayList<>();
        if (version == null || version.isEmpty()) {
            return parts;
        }
        Matcher matcher = NUMBER_PATTERN.matcher(version);
        while (matcher.find()) {
            try {
                parts.add(Integer.parseInt(matcher.group()));
            } catch (NumberFormatException ignored) {
                parts.add(0);
            }
        }
        return parts;
    }

    public static ReleaseInfo parseGitHubReleaseJson(String json) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }
        JsonElement rootElem = JsonParser.parseString(json);
        if (!rootElem.isJsonObject()) {
            return null;
        }
        JsonObject root = rootElem.getAsJsonObject();

        String tagName = safeString(root, "tag_name");
        String title = safeString(root, "name");
        String body = safeString(root, "body");
        String htmlUrl = safeString(root, "html_url");
        String publishedAt = safeString(root, "published_at");

        String versionName = normalizeVersion(!tagName.isEmpty() ? tagName : title);
        String apkUrl = "";
        String apkName = "KQ_BongDa_" + (tagName.isEmpty() ? "latest" : tagName) + ".apk";
        long apkSize = 0L;

        if (root.has("assets") && root.get("assets").isJsonArray()) {
            JsonArray assets = root.getAsJsonArray("assets");
            for (JsonElement elem : assets) {
                if (!elem.isJsonObject()) continue;
                JsonObject asset = elem.getAsJsonObject();
                String name = safeString(asset, "name");
                String downloadUrl = safeString(asset, "browser_download_url");
                if (name.toLowerCase(Locale.ROOT).endsWith(".apk") && !downloadUrl.isEmpty()) {
                    apkUrl = downloadUrl;
                    apkName = name;
                    apkSize = safeLong(asset, "size");
                    break;
                }
            }
        }

        if (versionName.isEmpty() && apkUrl.isEmpty()) {
            return null;
        }

        return new ReleaseInfo(tagName, versionName, title, body, htmlUrl, apkUrl, apkName, apkSize, publishedAt);
    }

    /**
     * Parses `https://github.com/{owner}/{repo}/releases/latest` JSON fallback response (no API rate-limit).
     */
    public static String parseTagNameFromWebLatestJson(String json) {
        if (json == null || json.trim().isEmpty()) {
            return "";
        }
        try {
            JsonElement elem = JsonParser.parseString(json);
            if (!elem.isJsonObject()) return "";
            return safeString(elem.getAsJsonObject(), "tag_name");
        } catch (Exception ignored) {
            return "";
        }
    }

    /**
     * Parses `https://github.com/{owner}/{repo}/releases/expanded_assets/{tag}` HTML
     * to extract the `.apk` download link when GitHub REST API hits rate limits.
     */
    public static ReleaseInfo parseReleaseFromExpandedAssetsHtml(String tagName,
                                                                 String expandedAssetsHtml,
                                                                 String owner,
                                                                 String repo) {
        String safeTag = tagName != null ? tagName.trim() : "";
        String versionName = normalizeVersion(safeTag);
        if (versionName.isEmpty() || expandedAssetsHtml == null || expandedAssetsHtml.isEmpty()) {
            return null;
        }

        Pattern hrefPattern = Pattern.compile(
                "href=\"([^\"]*/releases/download/[^\"]+\\.apk)\"",
                Pattern.CASE_INSENSITIVE
        );
        Matcher m = hrefPattern.matcher(expandedAssetsHtml);
        if (!m.find()) {
            return null;
        }

        String rawHref = m.group(1);
        String apkUrl = rawHref.startsWith("http")
                ? rawHref
                : "https://github.com" + (rawHref.startsWith("/") ? "" : "/") + rawHref;

        int lastSlash = apkUrl.lastIndexOf('/');
        String apkName = (lastSlash >= 0 && lastSlash < apkUrl.length() - 1)
                ? apkUrl.substring(lastSlash + 1)
                : ("KQ_BongDa_" + safeTag + ".apk");

        String htmlUrl = "https://github.com/" + owner + "/" + repo + "/releases/tag/" + safeTag;
        String title = "KQ Bóng Đá Pro " + (safeTag.startsWith("v") ? safeTag : ("v" + versionName));
        return new ReleaseInfo(safeTag, versionName, title, "", htmlUrl, apkUrl, apkName, 0L, "");
    }

    public static String formatFileSize(long bytes) {
        if (bytes <= 0) return "";
        double mb = bytes / (1024.0 * 1024.0);
        if (mb >= 1.0) {
            return String.format(Locale.US, "%.1f MB", mb);
        }
        double kb = bytes / 1024.0;
        return String.format(Locale.US, "%.0f KB", kb);
    }

    private static String safeString(JsonObject obj, String key) {
        if (obj == null || !obj.has(key)) return "";
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull() || !el.isJsonPrimitive()) return "";
        return el.getAsString();
    }

    private static long safeLong(JsonObject obj, String key) {
        if (obj == null || !obj.has(key)) return 0L;
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull() || !el.isJsonPrimitive()) return 0L;
        try {
            return el.getAsLong();
        } catch (Exception ignored) {
            return 0L;
        }
    }
}
