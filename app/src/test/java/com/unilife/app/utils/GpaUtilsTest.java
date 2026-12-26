package com.unilife.app.utils;

import com.unilife.app.model.Grade;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Unit test kiểm chứng toàn bộ các ngưỡng biên của BR-01 và công thức trọng số BR-02.
 */
public class GpaUtilsTest {

    @Test
    public void toLetterAndScore4_matchesAllBoundariesFromSrsBr01() {
        assertEquals("F", GpaUtils.toLetterGrade(3.5));
        assertEquals(0.0, GpaUtils.toScore4(3.5), 0.001);

        assertEquals("F", GpaUtils.toLetterGrade(3.9));
        assertEquals(0.0, GpaUtils.toScore4(3.9), 0.001);

        assertEquals("D", GpaUtils.toLetterGrade(4.0));
        assertEquals(1.0, GpaUtils.toScore4(4.0), 0.001);

        assertEquals("D", GpaUtils.toLetterGrade(4.9));
        assertEquals(1.0, GpaUtils.toScore4(4.9), 0.001);

        assertEquals("D+", GpaUtils.toLetterGrade(5.0));
        assertEquals(1.5, GpaUtils.toScore4(5.0), 0.001);

        assertEquals("C", GpaUtils.toLetterGrade(5.5));
        assertEquals(2.0, GpaUtils.toScore4(5.5), 0.001);

        assertEquals("C+", GpaUtils.toLetterGrade(6.5));
        assertEquals(2.5, GpaUtils.toScore4(6.5), 0.001);

        assertEquals("C+", GpaUtils.toLetterGrade(6.9));
        assertEquals(2.5, GpaUtils.toScore4(6.9), 0.001);

        assertEquals("B", GpaUtils.toLetterGrade(7.0));
        assertEquals(3.0, GpaUtils.toScore4(7.0), 0.001);

        assertEquals("B", GpaUtils.toLetterGrade(7.5));
        assertEquals(3.0, GpaUtils.toScore4(7.5), 0.001);

        assertEquals("B+", GpaUtils.toLetterGrade(8.2));
        assertEquals(3.5, GpaUtils.toScore4(8.2), 0.001);

        assertEquals("B+", GpaUtils.toLetterGrade(8.4));
        assertEquals(3.5, GpaUtils.toScore4(8.4), 0.001);

        assertEquals("A", GpaUtils.toLetterGrade(8.5));
        assertEquals(4.0, GpaUtils.toScore4(8.5), 0.001);

        assertEquals("A", GpaUtils.toLetterGrade(9.0));
        assertEquals(4.0, GpaUtils.toScore4(9.0), 0.001);

        assertEquals("A", GpaUtils.toLetterGrade(10.0));
        assertEquals(4.0, GpaUtils.toScore4(10.0), 0.001);
    }

    @Test
    public void calculateWeightedGpa_matchesSrsGherkinExample() {
        Grade android = new Grade("Lập trình Android", 3, 9.0, "HK1 2026-2027");
        Grade probStat = new Grade("Xác suất thống kê", 2, 7.5, "HK1 2026-2027");

        assertEquals(5, GpaUtils.calculateTotalCredits(Arrays.asList(android, probStat)));
        assertEquals("3.60", GpaUtils.formatScore(GpaUtils.calculateGpa4(Arrays.asList(android, probStat))));
        assertEquals("8.40", GpaUtils.formatScore(GpaUtils.calculateAverage10(Arrays.asList(android, probStat))));
    }

    @Test
    public void calculateWeightedGpa_returnsZeroWhenEmpty() {
        assertEquals(0, GpaUtils.calculateTotalCredits(Collections.emptyList()));
        assertEquals("0.00", GpaUtils.formatScore(GpaUtils.calculateGpa4(Collections.emptyList())));
        assertEquals("0.00", GpaUtils.formatScore(GpaUtils.calculateAverage10(Collections.emptyList())));
    }

    @Test
    public void validation_checksScoreAndCredits() {
        assertTrue(GpaUtils.isValidScore10(0.0));
        assertTrue(GpaUtils.isValidScore10(10.0));
        assertFalse(GpaUtils.isValidScore10(-0.1));
        assertFalse(GpaUtils.isValidScore10(10.5));

        assertTrue(GpaUtils.isValidCredits(1));
        assertTrue(GpaUtils.isValidCredits(100));
        assertFalse(GpaUtils.isValidCredits(0));
        assertFalse(GpaUtils.isValidCredits(101));
    }
}
