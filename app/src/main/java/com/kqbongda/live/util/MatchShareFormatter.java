package com.kqbongda.live.util;

import com.kqbongda.live.model.Match;

/**
 * Formats a clean Vietnamese text summary of a match for sharing via Zalo, Messenger, SMS, etc.
 */
public final class MatchShareFormatter {

    private MatchShareFormatter() {
    }

    public static String formatShareText(Match match) {
        if (match == null) return "";
        StringBuilder sb = new StringBuilder();
        String league = (match.getLeagueName() != null && !match.getLeagueName().isEmpty())
                ? match.getLeagueName() : "Bóng Đá";
        String home = match.getHomeTeamName() != null ? match.getHomeTeamName() : "Đội nhà";
        String away = match.getAwayTeamName() != null ? match.getAwayTeamName() : "Đội khách";

        sb.append("⚽ ").append(league).append("\n");
        if (match.isLive() || match.isFinished()) {
            String statusTag = match.isLive()
                    ? ("🔴 LIVE " + (match.getStatusDetail() != null ? match.getStatusDetail() : ""))
                    : ("🏁 " + (match.getStatusDetail() != null ? match.getStatusDetail() : "FT"));
            sb.append(home).append(" ")
                    .append(match.getHomeScore()).append(" - ").append(match.getAwayScore())
                    .append(" ").append(away).append("  (").append(statusTag.trim()).append(")\n");
        } else {
            String time = match.getMatchDate() != null && !match.getMatchDate().isEmpty()
                    ? match.getMatchDate() + " (Giờ VN)"
                    : (match.getKickoffTimeVn() != null ? match.getKickoffTimeVn() : "Sắp diễn ra");
            sb.append(home).append(" vs ").append(away).append("\n");
            sb.append("⏰ ").append(time).append("\n");
        }

        String homeScorers = match.getHomeGoalScorers().trim();
        String awayScorers = match.getAwayGoalScorers().trim();
        if (!homeScorers.isEmpty()) {
            sb.append("\n").append(home).append(":\n").append(homeScorers).append("\n");
        }
        if (!awayScorers.isEmpty()) {
            sb.append("\n").append(away).append(":\n").append(awayScorers).append("\n");
        }

        if (match.getVenue() != null && !match.getVenue().isEmpty()) {
            sb.append("\n🏟️ ").append(match.getVenue()).append("\n");
        }
        sb.append("\n— Chia sẻ từ KQ Bóng Đá Pro (GMT+7)");
        return sb.toString();
    }
}
