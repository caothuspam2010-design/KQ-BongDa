package com.kqbongda.live.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Accumulates and formats goal scorers separately for Home and Away teams,
 * grouping multiple goals by the same player onto one clean line.
 */
public class GoalScorerFormatter {

    private final Map<String, List<String>> homeGoals = new LinkedHashMap<>();
    private final Map<String, List<String>> awayGoals = new LinkedHashMap<>();

    public void addGoal(boolean isHomeTeam, String playerName, String clock, boolean isOwnGoal, boolean isPenalty) {
        String name = (playerName != null && !playerName.trim().isEmpty())
                ? playerName.trim()
                : "Cầu thủ";

        StringBuilder minuteToken = new StringBuilder();
        if (clock != null && !clock.trim().isEmpty()) {
            minuteToken.append(clock.trim());
        }
        if (isOwnGoal) {
            if (minuteToken.length() > 0) minuteToken.append(" ");
            minuteToken.append("(OG)");
        } else if (isPenalty) {
            if (minuteToken.length() > 0) minuteToken.append(" ");
            minuteToken.append("(P)");
        }

        Map<String, List<String>> target = isHomeTeam ? homeGoals : awayGoals;
        List<String> minutes = target.get(name);
        if (minutes == null) {
            minutes = new ArrayList<>();
            target.put(name, minutes);
        }
        if (minuteToken.length() > 0) {
            minutes.add(minuteToken.toString());
        }
    }

    public boolean hasAnyGoals() {
        return !homeGoals.isEmpty() || !awayGoals.isEmpty();
    }

    public String formatHomeScorers() {
        return formatTeamMap(homeGoals, true);
    }

    public String formatAwayScorers() {
        return formatTeamMap(awayGoals, false);
    }

    public String formatCombinedSummary() {
        String home = formatSingleLine(homeGoals);
        String away = formatSingleLine(awayGoals);
        if (!home.isEmpty() && !away.isEmpty()) {
            return home + "  |  " + away;
        }
        return !home.isEmpty() ? home : away;
    }

    private static String formatTeamMap(Map<String, List<String>> map, boolean iconOnLeft) {
        if (map.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, List<String>> entry : map.entrySet()) {
            if (sb.length() > 0) {
                sb.append("\n");
            }
            String line = buildPlayerLine(entry.getKey(), entry.getValue());
            if (iconOnLeft) {
                sb.append("⚽ ").append(line);
            } else {
                sb.append(line).append(" ⚽");
            }
        }
        return sb.toString();
    }

    private static String formatSingleLine(Map<String, List<String>> map) {
        if (map.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, List<String>> entry : map.entrySet()) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append("⚽ ").append(buildPlayerLine(entry.getKey(), entry.getValue()));
        }
        return sb.toString();
    }

    private static String buildPlayerLine(String player, List<String> minutes) {
        if (minutes == null || minutes.isEmpty()) {
            return player;
        }
        StringBuilder mins = new StringBuilder();
        for (int i = 0; i < minutes.size(); i++) {
            if (i > 0) mins.append(", ");
            mins.append(minutes.get(i));
        }
        return player + " " + mins;
    }
}
