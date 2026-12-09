package com.kqbongda.live.model;

import java.io.Serializable;

public class MatchEvent implements Serializable {
    private String clock;      // e.g. "23'"
    private String type;       // "GOAL", "YELLOW_CARD", "RED_CARD", "SUB"
    private String text;       // e.g. "Goal! Marcus Rashford"
    private String teamName;   // e.g. "Manchester United"

    public MatchEvent(String clock, String type, String text, String teamName) {
        this.clock = clock;
        this.type = type;
        this.text = text;
        this.teamName = teamName;
    }

    public String getClock() { return clock != null ? clock : ""; }
    public String getType() { return type != null ? type : "OTHER"; }
    public String getText() { return text != null ? text : ""; }
    public String getTeamName() { return teamName != null ? teamName : ""; }
}
