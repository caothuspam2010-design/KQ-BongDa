package com.kqbongda.live.model;

import java.io.Serializable;

public class MatchStatItem implements Serializable {
    private String statName;
    private String homeDisplay;
    private String awayDisplay;
    private int homePercent;
    private int awayPercent;

    public MatchStatItem(String statName, String homeDisplay, String awayDisplay, int homePercent, int awayPercent) {
        this.statName = statName;
        this.homeDisplay = homeDisplay;
        this.awayDisplay = awayDisplay;
        this.homePercent = homePercent;
        this.awayPercent = awayPercent;
    }

    public String getStatName() { return statName; }
    public String getHomeDisplay() { return homeDisplay; }
    public String getAwayDisplay() { return awayDisplay; }
    public int getHomePercent() { return homePercent; }
    public int getAwayPercent() { return awayPercent; }
}
