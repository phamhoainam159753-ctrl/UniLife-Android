package com.unilife.app.utils;

import com.unilife.app.model.Grade;

import java.util.List;
import java.util.Locale;

/**
 * Tiện ích quy đổi điểm hệ 10 sang điểm chữ / hệ 4 và tính GPA có trọng số tín chỉ
 * theo đúng quy tắc nghiệp vụ BR-01, BR-02 và DB-01 trong SRS UniLife v1.0.
 */
public final class GpaUtils {

    private GpaUtils() {
    }

    public static boolean isValidScore10(double score10) {
        return !Double.isNaN(score10) && !Double.isInfinite(score10)
                && score10 >= 0.0 && score10 <= 10.0;
    }

    public static boolean isValidCredits(int credits) {
        return credits >= 1 && credits <= 100;
    }

    /**
     * Quy đổi điểm hệ 10 sang điểm chữ theo BR-01.
     */
    public static String toLetterGrade(double score10) {
        if (score10 >= 8.5) {
            return "A";
        } else if (score10 >= 8.0) {
            return "B+";
        } else if (score10 >= 7.0) {
            return "B";
        } else if (score10 >= 6.5) {
            return "C+";
        } else if (score10 >= 5.5) {
            return "C";
        } else if (score10 >= 5.0) {
            return "D+";
        } else if (score10 >= 4.0) {
            return "D";
        }
        return "F";
    }

    /**
     * Quy đổi điểm hệ 10 sang điểm hệ 4 theo BR-01.
     */
    public static double toScore4(double score10) {
        if (score10 >= 8.5) {
            return 4.0;
        } else if (score10 >= 8.0) {
            return 3.5;
        } else if (score10 >= 7.0) {
            return 3.0;
        } else if (score10 >= 6.5) {
            return 2.5;
        } else if (score10 >= 5.5) {
            return 2.0;
        } else if (score10 >= 5.0) {
            return 1.5;
        } else if (score10 >= 4.0) {
            return 1.0;
        }
        return 0.0;
    }

    public static int calculateTotalCredits(List<Grade> grades) {
        if (grades == null || grades.isEmpty()) {
            return 0;
        }
        int totalCredits = 0;
        for (Grade grade : grades) {
            if (grade != null && grade.getCredits() >= 1) {
                totalCredits += grade.getCredits();
            }
        }
        return totalCredits;
    }

    /**
     * Tính GPA hệ 4 có trọng số tín chỉ, làm tròn 2 chữ số thập phân (BR-02).
     * Trả về {@code 0.0} nếu tổng tín chỉ bằng 0.
     */
    public static double calculateGpa4(List<Grade> grades) {
        if (grades == null || grades.isEmpty()) {
            return 0.0;
        }
        int totalCredits = 0;
        double weightedSum = 0.0;
        for (Grade grade : grades) {
            if (grade != null && grade.getCredits() >= 1) {
                totalCredits += grade.getCredits();
                weightedSum += toScore4(grade.getScore10()) * grade.getCredits();
            }
        }
        if (totalCredits == 0) {
            return 0.0;
        }
        return roundTwoDecimals(weightedSum / totalCredits);
    }

    /**
     * Tính điểm trung bình hệ 10 có trọng số tín chỉ, làm tròn 2 chữ số thập phân (FR-04.3).
     * Trả về {@code 0.0} nếu tổng tín chỉ bằng 0.
     */
    public static double calculateAverage10(List<Grade> grades) {
        if (grades == null || grades.isEmpty()) {
            return 0.0;
        }
        int totalCredits = 0;
        double weightedSum = 0.0;
        for (Grade grade : grades) {
            if (grade != null && grade.getCredits() >= 1) {
                totalCredits += grade.getCredits();
                weightedSum += grade.getScore10() * grade.getCredits();
            }
        }
        if (totalCredits == 0) {
            return 0.0;
        }
        return roundTwoDecimals(weightedSum / totalCredits);
    }

    public static String formatScore(double score) {
        return String.format(Locale.US, "%.2f", roundTwoDecimals(score));
    }

    private static double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
