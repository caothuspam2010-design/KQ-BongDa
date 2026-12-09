package com.kqbongda.live;

import com.kqbongda.live.util.MatchEventTranslator;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MatchEventTranslatorTest {

    @Test
    public void translateToVietnamese_translatesGoalAndCardAndSubstitution() {
        String goal = MatchEventTranslator.translateToVietnamese(
                "Goal! Arsenal 2, Chelsea 0. Bukayo Saka (Arsenal) left footed shot from the centre of the box.");
        assertTrue(goal.contains("Vào!") || goal.contains("Bàn thắng"));
        assertTrue(goal.contains("Bukayo Saka"));

        String yellow = MatchEventTranslator.translateToVietnamese(
                "Declan Rice (Arsenal) is shown the yellow card for a bad foul.");
        assertTrue(yellow.toLowerCase().contains("thẻ vàng"));

        String sub = MatchEventTranslator.translateToVietnamese(
                "Substitution, Arsenal. Leandro Trossard replaces Gabriel Martinelli.");
        assertTrue(sub.toLowerCase().contains("thay người") || sub.toLowerCase().contains("vào sân"));
    }

    @Test
    public void translateToVietnamese_handlesEmptyOrVar() {
        assertEquals("", MatchEventTranslator.translateToVietnamese(""));
        assertEquals("", MatchEventTranslator.translateToVietnamese(null));

        String varText = MatchEventTranslator.translateToVietnamese("VAR Decision: Goal Disallowed - Offside.");
        assertFalse(varText.isEmpty());
        assertTrue(varText.contains("VAR"));
        assertTrue(varText.contains("Không công nhận bàn thắng"));
        assertTrue(varText.contains("Việt vị"));

        String saved = MatchEventTranslator.translateToVietnamese(
                "Attempt saved. Bukayo Saka (Arsenal) left footed shot from the centre of the box.");
        assertTrue(saved.contains("Bukayo Saka"));
        assertTrue(saved.contains("cứu thua"));

        String penGoal = MatchEventTranslator.translateToVietnamese(
                "Penalty Goal! Bukayo Saka (Arsenal) converts the penalty with a left footed shot.");
        assertTrue(penGoal.contains("Bukayo Saka"));
        assertTrue(penGoal.contains("Phạt đền"));
        assertEquals(penGoal, MatchEventTranslator.translateToVietnamese(penGoal));
    }
}

