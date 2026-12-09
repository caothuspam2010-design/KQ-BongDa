package com.kqbongda.live;

import com.kqbongda.live.util.NotificationHelper;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class NotificationHelperTest {

    @Test
    public void getSafeRequestCode_isAlwaysNonNegativeAndDeterministic() {
        assertEquals(1001, NotificationHelper.getSafeRequestCode(null));
        assertEquals(0, NotificationHelper.getSafeRequestCode(""));

        int codeMinHash = NotificationHelper.getSafeRequestCode("polygenelubricants");
        assertTrue("Expected non-negative requestCode even for Integer.MIN_VALUE hashCode", codeMinHash >= 0);

        int codeA = NotificationHelper.getSafeRequestCode("740605");
        int codeB = NotificationHelper.getSafeRequestCode("740605");
        assertEquals(codeA, codeB);
        assertTrue(codeA >= 0);
    }

    @Test
    public void computeReminderTriggerTime_rejectsMissingInvalidOrPastKickoff() {
        long now = 1_794_412_800_000L; // 2026-11-11T16:00:00Z
        assertEquals(-1L, NotificationHelper.computeReminderTriggerTime(null, now));
        assertEquals(-1L, NotificationHelper.computeReminderTriggerTime("", now));
        assertEquals(-1L, NotificationHelper.computeReminderTriggerTime("not-a-date", now));
        // Past match
        assertEquals(-1L, NotificationHelper.computeReminderTriggerTime("2026-11-11T15:00:00Z", now));
        // Future match (2 hours ahead -> 15 min before kickoff)
        long trigger = NotificationHelper.computeReminderTriggerTime("2026-11-11T18:00:00Z", now);
        assertTrue(trigger > now);
        assertEquals(15 * 60 * 1000L, (1_794_420_000_000L - trigger));
    }
}

