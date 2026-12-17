package com.kqbongda.live.model;

import java.io.Serializable;

public class StandingItem implements Serializable {
    private int rank;
    private String teamId;
    private String teamName;
    private String teamShortName;
    private String logoUrl;
    private int played;             // Số trận (ST)
    private int won;                // Thắng (T)
    private int draw;               // Hòa (H)
    private int lost;               // Thua (B)
    private int goalsFor;           // Bàn thắng
    private int goalsAgainst;       // Bàn thua
    private String goalDifference;  // Hiệu số (HS)
    private int points;             // Điểm (Đ)
    private String form;            // 5 trận gần nhất (W-D-L)

    public StandingItem(int rank, String teamName, String teamShortName, String logoUrl,
                        int played, int won, int draw, int lost,
                        int goalsFor, int goalsAgainst, String goalDifference,
                        int points, String form) {
        this(rank, "", teamName, teamShortName, logoUrl, played, won, draw, lost,
                goalsFor, goalsAgainst, goalDifference, points, form);
    }

    public StandingItem(int rank, String teamId, String teamName, String teamShortName, String logoUrl,
                        int played, int won, int draw, int lost,
                        int goalsFor, int goalsAgainst, String goalDifference,
                        int points, String form) {
        this.rank = rank;
        this.teamId = teamId != null ? teamId : "";
        this.teamName = teamName;
        this.teamShortName = teamShortName;
        this.logoUrl = logoUrl;
        this.played = played;
        this.won = won;
        this.draw = draw;
        this.lost = lost;
        this.goalsFor = goalsFor;
        this.goalsAgainst = goalsAgainst;
        this.goalDifference = goalDifference;
        this.points = points;
        this.form = form;
    }

    public int getRank() { return rank; }
    public void setRank(int rank) { this.rank = rank; }
    public String getTeamId() { return teamId != null ? teamId : ""; }
    public String getTeamName() { return teamName; }
    public String getTeamShortName() { return teamShortName != null ? teamShortName : teamName; }
    public String getLogoUrl() { return logoUrl; }
    public int getPlayed() { return played; }
    public int getWon() { return won; }
    public int getDraw() { return draw; }
    public int getLost() { return lost; }
    public int getGoalsFor() { return goalsFor; }
    public int getGoalsAgainst() { return goalsAgainst; }
    public String getGoalDifference() { return goalDifference; }
    public int getPoints() { return points; }
    public String getForm() { return form != null ? form : ""; }
}
