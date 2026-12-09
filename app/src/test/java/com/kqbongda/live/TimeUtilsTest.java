package com.kqbongda.live;

import com.kqbongda.live.util.TimeUtils;

import org.junit.Test;

import java.util.Calendar;
import java.util.Date;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class TimeUtilsTest {

    @Test
    public void parseIsoDate_handlesSecondsMillisAndNull() {
        Date d1 = TimeUtils.parseIsoDate("2026-11-11T17:45Z");
        Date d2 = TimeUtils.parseIsoDate("2026-11-11T17:45:00Z");
        Date d3 = TimeUtils.parseIsoDate("2026-11-11T20:00:00.000Z");

        assertNotNull(d1);
        assertNotNull(d2);
        assertNotNull(d3);
        assertEquals(d1.getTime(), d2.getTime());
        assertNull(TimeUtils.parseIsoDate(null));
        assertNull(TimeUtils.parseIsoDate(""));
        assertNull(TimeUtils.parseIsoDate("invalid-date"));
    }

    @Test
    public void formatIsoToVietnamTimeOnly_convertsUtcToGmtPlus7AcrossMidnight() {
        // 17:45 UTC + 7h = 00:45 next day VN
        assertEquals("00:45", TimeUtils.formatIsoToVietnamTimeOnly("2026-11-11T17:45Z"));
        // 20:00 UTC + 7h = 03:00 next day VN
        assertEquals("03:00", TimeUtils.formatIsoToVietnamTimeOnly("2026-11-11T20:00Z"));
        // 14:30 UTC + 7h = 21:30 same day VN
        assertEquals("21:30", TimeUtils.formatIsoToVietnamTimeOnly("2026-11-11T14:30:00Z"));
    }

    @Test
    public void getVietnamDateYYYYMMDD_handlesOvernightBoundaryCorrectly() {
        // 2026-11-11T16:59Z -> 23:59 on 2026-11-11 in GMT+7
        assertEquals("20261111", TimeUtils.getVietnamDateYYYYMMDD("2026-11-11T16:59Z"));
        // 2026-11-11T17:00Z -> 00:00 on 2026-11-12 in GMT+7
        assertEquals("20261112", TimeUtils.getVietnamDateYYYYMMDD("2026-11-11T17:00Z"));
        // 2026-11-11T20:00Z -> 03:00 on 2026-11-12 in GMT+7
        assertEquals("20261112", TimeUtils.getVietnamDateYYYYMMDD("2026-11-11T20:00Z"));
    }

    @Test
    public void isSameVietnamDate_matchesAcrossUtcAndGmt7Boundaries() {
        assertTrue(TimeUtils.isSameVietnamDate("2026-11-11T20:00Z", "20261112"));
        assertFalse(TimeUtils.isSameVietnamDate("2026-11-11T20:00Z", "20261111"));
        assertTrue(TimeUtils.isSameVietnamDate("2026-11-11T16:30Z", "20261111"));
        assertFalse(TimeUtils.isSameVietnamDate(null, "20261111"));
        assertFalse(TimeUtils.isSameVietnamDate("2026-11-11T16:30Z", null));
    }

    @Test
    public void addDaysToYYYYMMDD_handlesMonthAndYearBoundaries() {
        assertEquals("20261111", TimeUtils.addDaysToYYYYMMDD("20261112", -1));
        assertEquals("20261031", TimeUtils.addDaysToYYYYMMDD("20261101", -1));
        assertEquals("20270101", TimeUtils.addDaysToYYYYMMDD("20261231", 1));
    }

    @Test
    public void getVietnamMonthYYYYMM_returnsValidSixDigitMonthAndHandlesDay31() {
        String current = TimeUtils.getVietnamMonthYYYYMM(0);
        String next = TimeUtils.getVietnamMonthYYYYMM(1);
        assertTrue(current.matches("\\d{6}"));
        assertTrue(next.matches("\\d{6}"));

        // Regression test: Jan 31 + 1 month must yield Feb (202602), not Mar
        Calendar jan31 = Calendar.getInstance(TimeUtils.VN_TIMEZONE);
        jan31.set(2026, Calendar.JANUARY, 31, 12, 0, 0);
        assertEquals("202602", TimeUtils.getVietnamMonthYYYYMM(jan31, 1));
        assertEquals("202603", TimeUtils.getVietnamMonthYYYYMM(jan31, 2));
    }

    @Test
    public void formatIsoToVietnamShortDate_formatsDayMonthInGmtPlus7() {
        assertEquals("12/11", TimeUtils.formatIsoToVietnamShortDate("2026-11-11T20:00Z"));
        assertEquals("11/11", TimeUtils.formatIsoToVietnamShortDate("2026-11-11T16:30Z"));
        assertEquals("", TimeUtils.formatIsoToVietnamShortDate(null));
    }
}

