package com.kqbongda.live;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kqbongda.live.api.FootballApiClient;
import com.kqbongda.live.model.Match;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FootballApiClientStatusTest {

    @Test
    public void applyMatchStatus_detectsHalftimeCorrectly() {
        JsonObject status = JsonParser.parseString(
                "{\"displayClock\":\"45'\",\"type\":{\"state\":\"in\",\"name\":\"STATUS_HALFTIME\",\"shortDetail\":\"HT\"}}")
                .getAsJsonObject();
        Match match = new Match();
        FootballApiClient.applyMatchStatus(match, status, "2026-11-11T19:00Z");

        assertTrue(match.isLive());
        assertFalse(match.isFinished());
        assertEquals("HT", match.getStatusDetail());
    }

    @Test
    public void applyMatchStatus_detectsExtraTimeAndPenalties() {
        JsonObject aet = JsonParser.parseString(
                "{\"type\":{\"state\":\"post\",\"name\":\"STATUS_FINAL_AET\",\"shortDetail\":\"AET\"}}")
                .getAsJsonObject();
        Match mAet = new Match();
        FootballApiClient.applyMatchStatus(mAet, aet, "2026-11-11T19:00Z");
        assertTrue(mAet.isFinished());
        assertFalse(mAet.isLive());
        assertEquals("AET", mAet.getStatusDetail());

        JsonObject pen = JsonParser.parseString(
                "{\"type\":{\"state\":\"post\",\"name\":\"STATUS_FINAL_PEN\",\"shortDetail\":\"FT-Pens\"}}")
                .getAsJsonObject();
        Match mPen = new Match();
        FootballApiClient.applyMatchStatus(mPen, pen, "2026-11-11T19:00Z");
        assertTrue(mPen.isFinished());
        assertEquals("PEN", mPen.getStatusDetail());
    }

    @Test
    public void applyMatchStatus_detectsPostponedAndCancelled() {
        JsonObject postponed = JsonParser.parseString(
                "{\"type\":{\"state\":\"pre\",\"name\":\"STATUS_POSTPONED\",\"shortDetail\":\"Postponed\"}}")
                .getAsJsonObject();
        Match m1 = new Match();
        FootballApiClient.applyMatchStatus(m1, postponed, "2026-11-11T19:00Z");
        assertFalse(m1.isLive());
        assertFalse(m1.isFinished());
        assertEquals("HOÃN", m1.getStatusDetail());

        JsonObject cancelled = JsonParser.parseString(
                "{\"type\":{\"state\":\"pre\",\"name\":\"STATUS_CANCELED\",\"shortDetail\":\"Canceled\"}}")
                .getAsJsonObject();
        Match m2 = new Match();
        FootballApiClient.applyMatchStatus(m2, cancelled, "2026-11-11T19:00Z");
        assertEquals("HỦY", m2.getStatusDetail());
    }
}
