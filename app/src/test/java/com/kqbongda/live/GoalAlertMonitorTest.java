package com.kqbongda.live;

import com.kqbongda.live.model.Match;
import com.kqbongda.live.util.GoalAlertMonitor;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class GoalAlertMonitorTest {

    @Test
    public void detectsGoalAndFullTimeAlertsOnlyForFavoritedTeams() {
        Set<String> favs = new HashSet<>(Collections.singletonList("arsenal"));

        Map<String, GoalAlertMonitor.ScoreSnapshot> prev = new HashMap<>();
        prev.put("m1", new GoalAlertMonitor.ScoreSnapshot("1", "0", true, false, System.currentTimeMillis()));
        prev.put("m2", new GoalAlertMonitor.ScoreSnapshot("2", "1", true, false, System.currentTimeMillis()));
        prev.put("m3", new GoalAlertMonitor.ScoreSnapshot("0", "0", true, false, System.currentTimeMillis()));

        // m1: Arsenal scored (1-0 -> 2-0) => GOAL alert
        Match m1 = makeMatch("m1", "Arsenal", "Chelsea", "2", "0", true, false);
        // m2: Arsenal match ended without new goal => FULL-TIME alert
        Match m2 = makeMatch("m2", "Liverpool", "Arsenal", "2", "1", false, true);
        // m3: Non-favorite match scored => ignored
        Match m3 = makeMatch("m3", "Everton", "Fulham", "1", "0", true, false);
        // m4: Unseen match baseline => ignored (no spam)
        Match m4 = makeMatch("m4", "Arsenal", "Spurs", "3", "0", true, false);

        List<GoalAlertMonitor.AlertNotification> alerts = GoalAlertMonitor.detectAlerts(
                prev, Arrays.asList(m1, m2, m3, m4), favs);

        assertEquals(2, alerts.size());
        assertTrue(alerts.get(0).title.contains("VÀO!"));
        assertTrue(alerts.get(0).title.contains("2 - 0"));
        assertTrue(alerts.get(1).title.contains("HẾT GIỜ!"));
    }

    private static Match makeMatch(String id, String home, String away, String hs, String as, boolean live, boolean fin) {
        Match m = new Match();
        m.setId(id);
        m.setLeagueName("Ngoại Hạng Anh");
        m.setHomeTeamName(home);
        m.setAwayTeamName(away);
        m.setHomeScore(hs);
        m.setAwayScore(as);
        m.setLive(live);
        m.setFinished(fin);
        m.setStatusDetail(live ? "65'" : "KẾT THÚC");
        return m;
    }
}
