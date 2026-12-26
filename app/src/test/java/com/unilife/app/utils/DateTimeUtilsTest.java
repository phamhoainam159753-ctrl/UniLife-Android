package com.unilife.app.utils;

import org.junit.Test;

import java.util.Calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Unit test kiểm chứng chuẩn ngày giờ và quy tắc BR-05.
 */
public class DateTimeUtilsTest {

    @Test
    public void formatDisplayDate_convertsIsoToVietnameseFormat() {
        assertEquals("15/12/2026", DateTimeUtils.formatDisplayDate("2026-12-15"));
        assertEquals("08/12/2026", DateTimeUtils.formatDisplayDate("2026-12-08"));
    }

    @Test
    public void isEndTimeAfterStartTime_checksBr05() {
        assertTrue(DateTimeUtils.isEndTimeAfterStartTime("09:00", "11:00"));
        assertTrue(DateTimeUtils.isEndTimeAfterStartTime("11:30", "13:00"));
        assertFalse(DateTimeUtils.isEndTimeAfterStartTime("11:00", "11:00"));
        assertFalse(DateTimeUtils.isEndTimeAfterStartTime("11:00", "09:00"));
    }

    @Test
    public void toUniLifeDayOfWeek_mapsSundayToEight() {
        assertEquals(2, DateTimeUtils.toUniLifeDayOfWeek(Calendar.MONDAY));
        assertEquals(6, DateTimeUtils.toUniLifeDayOfWeek(Calendar.FRIDAY));
        assertEquals(8, DateTimeUtils.toUniLifeDayOfWeek(Calendar.SUNDAY));
    }

    @Test
    public void dueDateUrgency_checksOverdueAndToday() {
        assertTrue(DateTimeUtils.isOverdue("2026-12-07", "2026-12-08"));
        assertFalse(DateTimeUtils.isOverdue("2026-12-08", "2026-12-08"));
        assertTrue(DateTimeUtils.isDueToday("2026-12-08", "2026-12-08"));
        assertTrue(DateTimeUtils.isOverdueOrDueToday("2026-12-08", "2026-12-08"));
        assertTrue(DateTimeUtils.isOverdueOrDueToday("2026-12-07", "2026-12-08"));
        assertFalse(DateTimeUtils.isOverdueOrDueToday("2026-12-09", "2026-12-08"));
    }

    @Test
    public void parseTimeParts_parsesValidAndFallsBackOnInvalid() {
        int[] valid = DateTimeUtils.parseTimeParts("13:45", 7, 0);
        assertEquals(13, valid[0]);
        assertEquals(45, valid[1]);

        int[] fallback = DateTimeUtils.parseTimeParts("invalid", 7, 0);
        assertEquals(7, fallback[0]);
        assertEquals(0, fallback[1]);
    }

    @Test
    public void formatDisplayDate_handlesEmptyAndInvalidSafely() {
        assertEquals("", DateTimeUtils.formatDisplayDate(null));
        assertEquals("", DateTimeUtils.formatDisplayDate("   "));
        assertEquals("not-a-date", DateTimeUtils.formatDisplayDate("not-a-date"));
    }

    @Test
    public void toUniLifeDayOfWeek_mapsSaturdayAndThursday() {
        assertEquals(5, DateTimeUtils.toUniLifeDayOfWeek(Calendar.THURSDAY));
        assertEquals(7, DateTimeUtils.toUniLifeDayOfWeek(Calendar.SATURDAY));
    }
}
