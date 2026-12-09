package com.kqbongda.live;

import com.kqbongda.live.util.GoalScorerFormatter;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GoalScorerFormatterTest {

    @Test
    public void separatesHomeAndAwayScorersAndGroupsMultipleGoalsPerPlayer() {
        GoalScorerFormatter fmt = new GoalScorerFormatter();
        fmt.addGoal(true, "Bukayo Saka", "9'", false, false);
        fmt.addGoal(false, "Virgil van Dijk", "18'", false, false);
        fmt.addGoal(true, "Bukayo Saka", "43'", false, true);
        fmt.addGoal(false, "Mohamed Salah", "81'", false, false);
        fmt.addGoal(true, "Axel Tuanzebe", "46'", true, false);

        assertTrue(fmt.hasAnyGoals());
        assertEquals(
                "⚽ Bukayo Saka 9', 43' (P)\n⚽ Axel Tuanzebe 46' (OG)",
                fmt.formatHomeScorers()
        );
        assertEquals(
                "Virgil van Dijk 18' ⚽\nMohamed Salah 81' ⚽",
                fmt.formatAwayScorers()
        );
    }

    @Test
    public void handlesSingleSideScoringWithoutCrashing() {
        GoalScorerFormatter fmt = new GoalScorerFormatter();
        fmt.addGoal(false, "Liam Delap", "16'", false, false);
        fmt.addGoal(false, "Liam Delap", "72'", false, false);

        assertEquals("", fmt.formatHomeScorers());
        assertEquals("Liam Delap 16', 72' ⚽", fmt.formatAwayScorers());
        assertTrue(fmt.formatCombinedSummary().contains("Liam Delap 16', 72'"));
    }

    @Test
    public void handlesEmptyMatchCleanly() {
        GoalScorerFormatter fmt = new GoalScorerFormatter();
        assertFalse(fmt.hasAnyGoals());
        assertEquals("", fmt.formatHomeScorers());
        assertEquals("", fmt.formatAwayScorers());
        assertEquals("", fmt.formatCombinedSummary());
    }
}
