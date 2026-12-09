package com.kqbongda.live.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class Match implements Serializable {
    private String id;
    private String leagueId;
    private String leagueName;
    private String rawDateIso;
    private String matchDate;       // Format: e.g. "21:00 - 03/11 (Giờ VN)"
    private String kickoffTimeVn;   // Format: e.g. "21:00 (Giờ VN)"
    private String statusDetail;    // e.g. "FT", "HT", "68'", "21:00"
    private boolean isLive;
    private boolean isFinished;
    private boolean isFavorite;

    private String homeTeamName;
    private String homeTeamShortName;
    private String homeTeamLogo;
    private String homeScore;

    private String awayTeamName;
    private String awayTeamShortName;
    private String awayTeamLogo;
    private String awayScore;

    private String goalScorersSummary;
    private String homeGoalScorers;
    private String awayGoalScorers;
    private String venue;
    private List<MatchEvent> events;
    private List<MatchStatItem> statistics;

    public Match() {
        this.events = new ArrayList<>();
        this.statistics = new ArrayList<>();
        this.homeScore = "-";
        this.awayScore = "-";
        this.goalScorersSummary = "";
        this.homeGoalScorers = "";
        this.awayGoalScorers = "";
        this.isFavorite = false;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getLeagueId() { return leagueId; }
    public void setLeagueId(String leagueId) { this.leagueId = leagueId; }

    public String getLeagueName() { return leagueName; }
    public void setLeagueName(String leagueName) { this.leagueName = leagueName; }

    public String getRawDateIso() { return rawDateIso; }
    public void setRawDateIso(String rawDateIso) { this.rawDateIso = rawDateIso; }

    public String getMatchDate() { return matchDate; }
    public void setMatchDate(String matchDate) { this.matchDate = matchDate; }

    public String getKickoffTimeVn() { return kickoffTimeVn; }
    public void setKickoffTimeVn(String kickoffTimeVn) { this.kickoffTimeVn = kickoffTimeVn; }

    public String getStatusDetail() { return statusDetail; }
    public void setStatusDetail(String statusDetail) { this.statusDetail = statusDetail; }

    public boolean isLive() { return isLive; }
    public void setLive(boolean live) { isLive = live; }

    public boolean isFinished() { return isFinished; }
    public void setFinished(boolean finished) { isFinished = finished; }

    public boolean isFavorite() { return isFavorite; }
    public void setFavorite(boolean favorite) { isFavorite = favorite; }

    public String getHomeTeamName() { return homeTeamName; }
    public void setHomeTeamName(String homeTeamName) { this.homeTeamName = homeTeamName; }

    public String getHomeTeamShortName() { return homeTeamShortName; }
    public void setHomeTeamShortName(String homeTeamShortName) { this.homeTeamShortName = homeTeamShortName; }

    public String getHomeTeamLogo() { return homeTeamLogo; }
    public void setHomeTeamLogo(String homeTeamLogo) { this.homeTeamLogo = homeTeamLogo; }

    public String getHomeScore() { return homeScore; }
    public void setHomeScore(String homeScore) { this.homeScore = homeScore; }

    public String getAwayTeamName() { return awayTeamName; }
    public void setAwayTeamName(String awayTeamName) { this.awayTeamName = awayTeamName; }

    public String getAwayTeamShortName() { return awayTeamShortName; }
    public void setAwayTeamShortName(String awayTeamShortName) { this.awayTeamShortName = awayTeamShortName; }

    public String getAwayTeamLogo() { return awayTeamLogo; }
    public void setAwayTeamLogo(String awayTeamLogo) { this.awayTeamLogo = awayTeamLogo; }

    public String getAwayScore() { return awayScore; }
    public void setAwayScore(String awayScore) { this.awayScore = awayScore; }

    public String getGoalScorersSummary() { return goalScorersSummary; }
    public void setGoalScorersSummary(String goalScorersSummary) { this.goalScorersSummary = goalScorersSummary; }

    public String getHomeGoalScorers() { return homeGoalScorers != null ? homeGoalScorers : ""; }
    public void setHomeGoalScorers(String homeGoalScorers) { this.homeGoalScorers = homeGoalScorers; }

    public String getAwayGoalScorers() { return awayGoalScorers != null ? awayGoalScorers : ""; }
    public void setAwayGoalScorers(String awayGoalScorers) { this.awayGoalScorers = awayGoalScorers; }

    public String getVenue() { return venue; }
    public void setVenue(String venue) { this.venue = venue; }

    public List<MatchEvent> getEvents() { return events; }
    public void setEvents(List<MatchEvent> events) { this.events = events; }

    public List<MatchStatItem> getStatistics() { return statistics; }
    public void setStatistics(List<MatchStatItem> statistics) { this.statistics = statistics; }
}
