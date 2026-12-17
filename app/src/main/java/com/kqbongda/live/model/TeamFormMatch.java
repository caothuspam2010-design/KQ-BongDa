package com.kqbongda.live.model;

import java.io.Serializable;

public class TeamFormMatch implements Serializable {
    private final String matchId;
    private final String opponentName;
    private final String opponentLogo;
    private final String score;
    private final String result; // "W", "D", "L"
    private final String atVs;   // "vs" or "@"
    private final String dateLabel;
    private final String leagueName;

    public TeamFormMatch(String matchId, String opponentName, String opponentLogo,
                         String score, String result, String atVs,
                         String dateLabel, String leagueName) {
        this.matchId = matchId != null ? matchId : "";
        this.opponentName = opponentName != null ? opponentName : "";
        this.opponentLogo = opponentLogo != null ? opponentLogo : "";
        this.score = score != null ? score : "";
        this.result = result != null ? result : "";
        this.atVs = atVs != null ? atVs : "";
        this.dateLabel = dateLabel != null ? dateLabel : "";
        this.leagueName = leagueName != null ? leagueName : "";
    }

    public String getMatchId() { return matchId; }
    public String getOpponentName() { return opponentName; }
    public String getOpponentLogo() { return opponentLogo; }
    public String getScore() { return score; }
    public String getResult() { return result; }
    public String getAtVs() { return atVs; }
    public String getDateLabel() { return dateLabel; }
    public String getLeagueName() { return leagueName; }
}
