package com.kqbongda.live.model;

import java.io.Serializable;

public class League implements Serializable {
    private String id;              // e.g. "eng.1", "uefa.champions"
    private String displayName;     // e.g. "Ngoại Hạng Anh"
    private String originalName;    // e.g. "English Premier League"
    private String country;         // e.g. "Anh"
    private String logoUrl;         // URL to official logo

    public League(String id, String displayName, String originalName, String country, String logoUrl) {
        this.id = id;
        this.displayName = displayName;
        this.originalName = originalName;
        this.country = country;
        this.logoUrl = logoUrl;
    }

    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public String getName() { return displayName; }
    public String getOriginalName() { return originalName; }
    public String getCountry() { return country; }
    public String getLogoUrl() { return logoUrl; }
}
