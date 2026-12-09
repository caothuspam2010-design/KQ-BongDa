package com.kqbongda.live.util;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MatchEventTranslator {

    private static final Pattern SUB_PATTERN = Pattern.compile("Substitution,\\s*([^\\.]+)\\.\\s*(.+?)\\s+replaces\\s+(.+?)\\.", Pattern.CASE_INSENSITIVE);
    private static final Pattern YELLOW_CARD_PATTERN = Pattern.compile("(.+?)(?:\\s*\\([^\\)]+\\))?\\s+is shown the yellow card(.*)", Pattern.CASE_INSENSITIVE);
    private static final Pattern RED_CARD_PATTERN = Pattern.compile("(.+?)(?:\\s*\\([^\\)]+\\))?\\s+is shown the red card(.*)", Pattern.CASE_INSENSITIVE);
    private static final Pattern SECOND_YELLOW_PATTERN = Pattern.compile("Second yellow card to\\s+(.+?)(?:\\s*\\([^\\)]+\\))?(?:\\s+for.*)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern OWN_GOAL_PATTERN = Pattern.compile("Own Goal by\\s+(.+?),\\s*(.+?)\\.(.*)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PENALTY_GOAL_PATTERN = Pattern.compile("Penalty Goal!(.*)", Pattern.CASE_INSENSITIVE);
    private static final Pattern CORNER_PATTERN = Pattern.compile("Corner,\\s*([^\\.]+)\\.(.*)", Pattern.CASE_INSENSITIVE);
    private static final Pattern OFFSIDE_PATTERN = Pattern.compile("Offside,\\s*([^\\.]+)\\.\\s*(.+?)\\s+is caught offside\\.", Pattern.CASE_INSENSITIVE);
    private static final Pattern FOUL_PATTERN = Pattern.compile("Foul by\\s+(.+?)\\.", Pattern.CASE_INSENSITIVE);
    private static final Pattern PENALTY_SAVED_PATTERN = Pattern.compile("Penalty (saved|missed)!(.*)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PENALTY_CONCEDED_PATTERN = Pattern.compile("Penalty conceded by\\s+(.+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern ATTEMPT_PLAYER_PATTERN = Pattern.compile("Attempt (saved|blocked|missed)\\.\\s*([^(]+?)(?:\\s*\\([^)]+\\))?\\s+(?:right|left|header|shot).*", Pattern.CASE_INSENSITIVE);

    private static final String[] TRANSLATED_PREFIXES = {
            "⚽", "🟨", "🟥", "🔄", "⏱️", "⏸️", "🏁", "⏳", "▶️",
            "🤦♂️", "❌", "⚠️", "🚫", "🚩", "🧤", "🛡️", "💨", "💥", "🖥️"
    };

    public static String translateToVietnamese(String text) {
        if (text == null || text.trim().isEmpty()) {
            return "";
        }
        String clean = text.trim();

        // Already translated
        for (String prefix : TRANSLATED_PREFIXES) {
            if (clean.startsWith(prefix)) {
                return clean;
            }
        }
        if (clean.contains("Bàn thắng") || clean.contains("Thẻ vàng") || clean.contains("Thẻ đỏ") || clean.contains("Thay người")) {
            return clean;
        }

        // Halves & Full Time
        if (clean.equalsIgnoreCase("First Half begins.") || clean.startsWith("First Half begins")) {
            return "⏱️ Trọng tài nổi còi bắt đầu Hiệp 1.";
        }
        if (clean.startsWith("First Half ends")) {
            return "⏸️ Kết thúc Hiệp 1.";
        }
        if (clean.equalsIgnoreCase("Second Half begins.") || clean.startsWith("Second Half begins")) {
            return "⏱️ Bắt đầu Hiệp 2.";
        }
        if (clean.startsWith("Second Half ends") || clean.startsWith("Match ends") || clean.contains("Full Time")) {
            return "🏁 Trận đấu kết thúc.";
        }
        if (clean.startsWith("Delay in match")) {
            return "⏳ Trận đấu tạm dừng do có cầu thủ bị đau.";
        }
        if (clean.startsWith("Delay over")) {
            return "▶️ Trận đấu tiếp tục trở lại.";
        }

        // Substitution
        Matcher subMatcher = SUB_PATTERN.matcher(clean);
        if (subMatcher.find()) {
            String team = subMatcher.group(1).trim();
            String playerIn = subMatcher.group(2).trim();
            String playerOut = subMatcher.group(3).trim();
            return "🔄 Thay người (" + team + "): " + playerIn + " vào sân thay " + playerOut + ".";
        }

        // Second Yellow Card -> Red Card
        Matcher secondYellowMatcher = SECOND_YELLOW_PATTERN.matcher(clean);
        if (secondYellowMatcher.find()) {
            String player = secondYellowMatcher.group(1).trim();
            return "🟥 Thẻ đỏ gián tiếp (2 thẻ vàng): " + player + " bị truất quyền thi đấu!";
        }

        // Red Card
        Matcher redMatcher = RED_CARD_PATTERN.matcher(clean);
        if (redMatcher.find()) {
            String player = redMatcher.group(1).trim();
            return "🟥 Thẻ đỏ trực tiếp: " + player + " bị truất quyền thi đấu!";
        }

        // Yellow Card
        Matcher yellowMatcher = YELLOW_CARD_PATTERN.matcher(clean);
        if (yellowMatcher.find()) {
            String player = yellowMatcher.group(1).trim();
            String reason = yellowMatcher.group(2).trim();
            String vnReason;
            String reasonLower = reason.toLowerCase(Locale.ROOT);
            if (reasonLower.contains("bad foul")) {
                vnReason = " do phạm lỗi nguy hiểm.";
            } else if (reasonLower.contains("unsporting")) {
                vnReason = " do lỗi hành vi phi thể thao.";
            } else if (reasonLower.contains("time wasting")) {
                vnReason = " do lỗi câu giờ.";
            } else if (reasonLower.contains("handball")) {
                vnReason = " do lỗi để bóng chạm tay.";
            } else {
                vnReason = ".";
            }
            return "🟨 Thẻ vàng: " + player + " nhận thẻ vàng" + vnReason;
        }

        // Own Goal
        Matcher ogMatcher = OWN_GOAL_PATTERN.matcher(clean);
        if (ogMatcher.find()) {
            String player = ogMatcher.group(1).trim();
            String team = ogMatcher.group(2).trim();
            return "🤦♂️ Phản lưới nhà! " + player + " (" + team + ") vô tình đưa bóng vào lưới nhà.";
        }

        // Penalty Goal (keeps scorer details if available)
        Matcher penGoalMatcher = PENALTY_GOAL_PATTERN.matcher(clean);
        if (penGoalMatcher.find()) {
            String rest = penGoalMatcher.group(1).trim();
            return rest.isEmpty()
                    ? "⚽ Phạt đền thành công! Ghi bàn từ chấm 11m."
                    : "⚽ Bàn thắng (Phạt đền)! " + translateGoalBody(rest);
        }

        // Penalty Missed / Saved
        Matcher penSavedMatcher = PENALTY_SAVED_PATTERN.matcher(clean);
        if (penSavedMatcher.find()) {
            return "❌ Sút hỏng phạt đền! Cú sút 11m không thể chuyển hóa thành bàn thắng.";
        }

        // Penalty Conceded
        Matcher penConcededMatcher = PENALTY_CONCEDED_PATTERN.matcher(clean);
        if (penConcededMatcher.find()) {
            String player = penConcededMatcher.group(1).trim();
            return "⚠️ Phạt đền! " + player + " phạm lỗi trong vòng cấm, trọng tài thổi phạt 11m.";
        }

        // Regular & Penalty Goal starting with "Goal!"
        String cleanLower = clean.toLowerCase(Locale.ROOT);
        if (cleanLower.startsWith("goal!")) {
            return translateGoalDetail(clean);
        }

        // Offside
        Matcher offsideMatcher = OFFSIDE_PATTERN.matcher(clean);
        if (offsideMatcher.find()) {
            String team = offsideMatcher.group(1).trim();
            String player = offsideMatcher.group(2).trim();
            return "🚫 Việt vị: " + player + " (" + team + ") rơi vào thế việt vị.";
        }

        // Corner
        Matcher cornerMatcher = CORNER_PATTERN.matcher(clean);
        if (cornerMatcher.find()) {
            String team = cornerMatcher.group(1).trim();
            return "🚩 Phạt góc dành cho " + team + ".";
        }

        // Foul
        Matcher foulMatcher = FOUL_PATTERN.matcher(clean);
        if (foulMatcher.find()) {
            String player = foulMatcher.group(1).trim();
            return "⚠️ Trọng tài thổi phạt lỗi của " + player + ".";
        }

        // VAR Decision (translated into Vietnamese)
        if (cleanLower.startsWith("var decision")) {
            String desc = clean.replaceFirst("(?i)^var decision:?\\s*", "").trim();
            return "🖥️ VAR: " + translateVarDecision(desc);
        }

        // Saves & Misses (keep player name when extractable)
        Matcher attemptMatcher = ATTEMPT_PLAYER_PATTERN.matcher(clean);
        String attemptPlayer = attemptMatcher.find() ? attemptMatcher.group(2).trim() : "";

        if (clean.startsWith("Attempt saved")) {
            return attemptPlayer.isEmpty()
                    ? "🧤 Thủ môn cứu thua xuất sắc cản phá cú sút nguy hiểm."
                    : "🧤 Thủ môn cứu thua sau cú dứt điểm của " + attemptPlayer + ".";
        }
        if (clean.startsWith("Attempt blocked")) {
            return attemptPlayer.isEmpty()
                    ? "🛡️ Cú sút bị hậu vệ chặn đứng."
                    : "🛡️ Cú sút của " + attemptPlayer + " bị hậu vệ cản phá.";
        }
        if (clean.startsWith("Attempt missed")) {
            return attemptPlayer.isEmpty()
                    ? "💨 Cú dứt điểm đi chệch khung thành trong gang tấc."
                    : "💨 Cú dứt điểm của " + attemptPlayer + " đi chệch khung thành.";
        }
        if (cleanLower.contains("hits the left post") || cleanLower.contains("hits the right post")) {
            return "💥 Bóng dội trúng cột dọc khung thành!";
        }
        if (cleanLower.contains("hits the bar")) {
            return "💥 Cú sút dội trúng xà ngang khung thành!";
        }

        return replaceCommonFootballTerms(clean);
    }

    private static String translateVarDecision(String desc) {
        if (desc == null || desc.isEmpty()) {
            return "Trọng tài đang kiểm tra tình huống.";
        }
        String s = desc;
        s = s.replaceAll("(?i)Goal Disallowed", "Không công nhận bàn thắng");
        s = s.replaceAll("(?i)No Goal", "Không công nhận bàn thắng");
        s = s.replaceAll("(?i)Goal Awarded", "Công nhận bàn thắng");
        s = s.replaceAll("(?i)Goal Stands", "Giữ nguyên bàn thắng");
        s = s.replaceAll("(?i)Penalty Cancelled", "Hủy quả phạt đền");
        s = s.replaceAll("(?i)Penalty Overturned", "Hủy quả phạt đền");
        s = s.replaceAll("(?i)No Penalty", "Không có phạt đền");
        s = s.replaceAll("(?i)Penalty Confirmed", "Xác nhận phạt đền");
        s = s.replaceAll("(?i)Penalty Awarded", "Cho hưởng phạt đền");
        s = s.replaceAll("(?i)Card Upgraded", "Nâng mức thẻ phạt");
        s = s.replaceAll("(?i)No Red Card", "Không rút thẻ đỏ");
        s = s.replaceAll("(?i)Red Card", "Thẻ đỏ");
        s = s.replaceAll("(?i)Offside", "Việt vị");
        s = s.replaceAll("(?i)Handball", "Lỗi chạm tay");
        s = s.replaceAll("(?i)Foul", "Phạm lỗi");
        return replaceCommonFootballTerms(s);
    }

    private static String translateGoalDetail(String goalStr) {
        String prefix = goalStr.toLowerCase(Locale.ROOT).contains("penalty")
                ? "⚽ Bàn thắng (Phạt đền)! "
                : "⚽ Bàn thắng! ";
        String body = goalStr.replaceFirst("(?i)^goal!\\s*", "");
        return prefix + translateGoalBody(body);
    }

    private static String translateGoalBody(String body) {
        String result = body;
        result = result.replaceAll("(?i)converts the penalty with a", "thực hiện thành công phạt đền bằng pha");
        result = result.replaceAll("(?i)converts the penalty", "thực hiện thành công quả phạt đền");
        result = result.replaceAll("(?i)left footed shot", "sút chân trái");
        result = result.replaceAll("(?i)right footed shot", "sút chân phải");
        result = result.replaceAll("(?i)header", "đánh đầu");
        result = result.replaceAll("(?i)from the centre of the box", "từ giữa vòng cấm");
        result = result.replaceAll("(?i)from the right side of the box", "từ góc phải vòng cấm");
        result = result.replaceAll("(?i)from the left side of the box", "từ góc trái vòng cấm");
        result = result.replaceAll("(?i)from very close range", "ở cự ly rất gần");
        result = result.replaceAll("(?i)from outside the box", "từ ngoài vòng cấm");
        result = result.replaceAll("(?i)to the bottom left corner", "vào góc thấp bên trái");
        result = result.replaceAll("(?i)to the bottom right corner", "vào góc thấp bên phải");
        result = result.replaceAll("(?i)to the top left corner", "vào góc cao bên trái");
        result = result.replaceAll("(?i)to the top right corner", "vào góc cao bên phải");
        result = result.replaceAll("(?i)to the centre of the goal", "vào chính giữa khung thành");
        result = result.replaceAll("(?i)assisted by", "kiến tạo:");
        return result;
    }

    private static String replaceCommonFootballTerms(String text) {
        String s = text;
        s = s.replaceAll("(?i)\\bGoal\\b", "Bàn thắng");
        s = s.replaceAll("(?i)\\bYellow Card\\b", "Thẻ vàng");
        s = s.replaceAll("(?i)\\bRed Card\\b", "Thẻ đỏ");
        s = s.replaceAll("(?i)\\bSubstitution\\b", "Thay người");
        s = s.replaceAll("(?i)\\bPenalty\\b", "Phạt đền");
        s = s.replaceAll("(?i)\\bCorner\\b", "Phạt góc");
        s = s.replaceAll("(?i)\\bOffside\\b", "Việt vị");
        s = s.replaceAll("(?i)\\bFoul\\b", "Phạm lỗi");
        return s;
    }
}
