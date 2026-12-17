package com.kqbongda.live;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kqbongda.live.api.FootballApiClient;
import com.kqbongda.live.model.Match;
import com.kqbongda.live.ui.view.PitchLineupView;
import com.kqbongda.live.util.MatchShareFormatter;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class PitchFormationAndSummaryTest {

    @Test
    public void parseFormationRows_handlesStandardAndFallbackFormations() {
        assertEquals(Arrays.asList(1, 4, 2, 3, 1), PitchLineupView.parseFormationRows("4-2-3-1", 11));
        assertEquals(Arrays.asList(1, 4, 3, 3), PitchLineupView.parseFormationRows("4-3-3", 11));
        assertEquals(Arrays.asList(1, 3, 5, 2), PitchLineupView.parseFormationRows("3-5-2", 11));
        // Missing formation falls back cleanly to 1-4-4-2
        assertEquals(Arrays.asList(1, 4, 4, 2), PitchLineupView.parseFormationRows("", 11));
    }

    @Test
    public void parseMatchSummaryRoot_extractsRostersAndLastFiveForm() {
        String json = "{"
                + "\"header\":{\"competitions\":[{\"date\":\"2026-12-10T19:00Z\",\"competitors\":["
                + "  {\"id\":\"368\",\"homeAway\":\"home\",\"score\":\"1\",\"team\":{\"id\":\"368\",\"displayName\":\"Everton\",\"shortDisplayName\":\"Everton\"}},"
                + "  {\"id\":\"359\",\"homeAway\":\"away\",\"score\":\"2\",\"team\":{\"id\":\"359\",\"displayName\":\"Arsenal\",\"shortDisplayName\":\"Arsenal\"}}"
                + "],\"status\":{\"type\":{\"state\":\"post\",\"name\":\"STATUS_FULL_TIME\",\"shortDetail\":\"FT\"}}}]},"
                + "\"rosters\":["
                + "  {\"homeAway\":\"home\",\"formation\":\"4-2-3-1\",\"team\":{\"id\":\"368\",\"displayName\":\"Everton\"},\"roster\":["
                + "    {\"starter\":true,\"jersey\":\"1\",\"formationPlace\":1,\"position\":{\"abbreviation\":\"G\"},\"athlete\":{\"displayName\":\"Jordan Pickford\"}},"
                + "    {\"starter\":false,\"jersey\":\"23\",\"formationPlace\":0,\"subbedIn\":true,\"position\":{\"abbreviation\":\"SUB\"},\"athlete\":{\"displayName\":\"Seamus Coleman\"}}"
                + "  ]}"
                + "],"
                + "\"lastFiveGames\":["
                + "  {\"team\":{\"id\":\"368\",\"displayName\":\"Everton\"},\"events\":["
                + "    {\"id\":\"1\",\"atVs\":\"vs\",\"gameDate\":\"2026-12-01T19:00Z\",\"score\":\"2-1\",\"gameResult\":\"W\",\"opponent\":{\"displayName\":\"Chelsea\"}}"
                + "  ]}"
                + "]"
                + "}";

        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        Match parsed = FootballApiClient.parseMatchSummaryRoot(root, "eng.1", "999");

        assertEquals("368", parsed.getHomeTeamId());
        assertEquals("359", parsed.getAwayTeamId());
        assertNotNull(parsed.getHomeLineup());
        assertEquals("4-2-3-1", parsed.getHomeLineup().getFormation());
        assertEquals(1, parsed.getHomeLineup().getStarters().size());
        assertEquals("Pickford", parsed.getHomeLineup().getStarters().get(0).getShortLastName());
        assertEquals(1, parsed.getHomeLineup().getSubstitutes().size());
        assertTrue(parsed.getHomeLineup().getSubstitutes().get(0).isSubbedIn());

        List<?> homeForm = parsed.getHomeLastFive();
        assertEquals(1, homeForm.size());
        assertEquals("W", parsed.getHomeLastFive().get(0).getResult());
        assertEquals("Chelsea", parsed.getHomeLastFive().get(0).getOpponentName());
    }

    @Test
    public void matchShareFormatter_includesTeamsScoreAndScorers() {
        Match m = new Match();
        m.setLeagueName("Ngoại Hạng Anh");
        m.setHomeTeamName("Arsenal");
        m.setAwayTeamName("Liverpool");
        m.setHomeScore("2");
        m.setAwayScore("1");
        m.setFinished(true);
        m.setStatusDetail("FT");
        m.setHomeGoalScorers("⚽ Saka 12', 55'");
        m.setAwayGoalScorers("Salah 70' ⚽");
        m.setVenue("Emirates Stadium");

        String text = MatchShareFormatter.formatShareText(m);
        assertTrue(text.contains("Arsenal 2 - 1 Liverpool"));
        assertTrue(text.contains("Saka 12', 55'"));
        assertTrue(text.contains("Salah 70'"));
        assertTrue(text.contains("Emirates Stadium"));
    }
}
