package com.kqbongda.live.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class TeamLineup implements Serializable {
    private final String teamId;
    private final String teamName;
    private final String formation;
    private final boolean isHome;
    private final List<LineupPlayer> starters;
    private final List<LineupPlayer> substitutes;

    public TeamLineup(String teamId, String teamName, String formation, boolean isHome,
                      List<LineupPlayer> starters, List<LineupPlayer> substitutes) {
        this.teamId = teamId != null ? teamId : "";
        this.teamName = teamName != null ? teamName : "";
        this.formation = formation != null ? formation : "";
        this.isHome = isHome;
        this.starters = starters != null ? new ArrayList<>(starters) : new ArrayList<>();
        this.substitutes = substitutes != null ? new ArrayList<>(substitutes) : new ArrayList<>();
    }

    public String getTeamId() { return teamId; }
    public String getTeamName() { return teamName; }
    public String getFormation() { return formation; }
    public boolean isHome() { return isHome; }
    public List<LineupPlayer> getStarters() { return starters; }
    public List<LineupPlayer> getSubstitutes() { return substitutes; }
    public boolean hasStarters() { return !starters.isEmpty(); }
}
