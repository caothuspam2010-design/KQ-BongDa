package com.kqbongda.live.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Container returned by FootballApiClient for a club's recent results and upcoming fixtures.
 */
public class TeamScheduleBundle {
    private final String teamName;
    private final String teamLogo;
    private final String leagueName;
    private final List<Match> recentResults;
    private final List<Match> upcomingFixtures;

    public TeamScheduleBundle(String teamName, String teamLogo, String leagueName,
                              List<Match> recentResults, List<Match> upcomingFixtures) {
        this.teamName = teamName != null ? teamName : "";
        this.teamLogo = teamLogo != null ? teamLogo : "";
        this.leagueName = leagueName != null ? leagueName : "";
        this.recentResults = recentResults != null ? recentResults : new ArrayList<>();
        this.upcomingFixtures = upcomingFixtures != null ? upcomingFixtures : new ArrayList<>();
    }

    public String getTeamName() { return teamName; }
    public String getTeamLogo() { return teamLogo; }
    public String getLeagueName() { return leagueName; }
    public List<Match> getRecentResults() { return recentResults; }
    public List<Match> getUpcomingFixtures() { return upcomingFixtures; }
}
