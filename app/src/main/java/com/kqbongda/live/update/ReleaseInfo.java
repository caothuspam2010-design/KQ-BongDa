package com.kqbongda.live.update;

public class ReleaseInfo {
    private final String tagName;
    private final String versionName;
    private final String title;
    private final String releaseNotes;
    private final String htmlUrl;
    private final String apkDownloadUrl;
    private final String apkFileName;
    private final long apkSizeBytes;
    private final String publishedAt;

    public ReleaseInfo(String tagName,
                       String versionName,
                       String title,
                       String releaseNotes,
                       String htmlUrl,
                       String apkDownloadUrl,
                       String apkFileName,
                       long apkSizeBytes,
                       String publishedAt) {
        this.tagName = tagName != null ? tagName : "";
        this.versionName = versionName != null ? versionName : "";
        this.title = title != null ? title : "";
        this.releaseNotes = releaseNotes != null ? releaseNotes : "";
        this.htmlUrl = htmlUrl != null ? htmlUrl : "";
        this.apkDownloadUrl = apkDownloadUrl != null ? apkDownloadUrl : "";
        this.apkFileName = apkFileName != null ? apkFileName : "KQ_BongDa_update.apk";
        this.apkSizeBytes = Math.max(0L, apkSizeBytes);
        this.publishedAt = publishedAt != null ? publishedAt : "";
    }

    public String getTagName() { return tagName; }
    public String getVersionName() { return versionName; }
    public String getTitle() { return title; }
    public String getReleaseNotes() { return releaseNotes; }
    public String getHtmlUrl() { return htmlUrl; }
    public String getApkDownloadUrl() { return apkDownloadUrl; }
    public String getApkFileName() { return apkFileName; }
    public long getApkSizeBytes() { return apkSizeBytes; }
    public String getPublishedAt() { return publishedAt; }

    public boolean hasApkAsset() {
        return !apkDownloadUrl.isEmpty();
    }
}
