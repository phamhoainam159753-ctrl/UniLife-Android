package com.unilife.app.utils;

import android.content.Context;

import com.unilife.app.R;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Tiện ích xử lý ngày giờ chuẩn múi giờ Việt Nam ({@code UTC+7}) theo mục 2.2, 4.3 và DB-03:
 * lưu trữ nội bộ {@code yyyy-MM-dd} / {@code HH:mm}, hiển thị {@code dd/MM/yyyy}.
 */
public final class DateTimeUtils {

    public static final TimeZone VN_TIME_ZONE = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
    private static final String ISO_DATE_PATTERN = "yyyy-MM-dd";
    private static final String DISPLAY_DATE_PATTERN = "dd/MM/yyyy";
    private static final String TIME_HHMM_PATTERN = "HH:mm";
    private static final String SYNC_TIME_PATTERN = "HH:mm dd/MM/yyyy";

    private DateTimeUtils() {
    }

    public static String formatIsoDate(int year, int monthZeroBased, int dayOfMonth) {
        return String.format(Locale.US, "%04d-%02d-%02d", year, monthZeroBased + 1, dayOfMonth);
    }

    public static String formatTime(int hourOfDay, int minute) {
        return String.format(Locale.US, "%02d:%02d", hourOfDay, minute);
    }

    /**
     * Chuyển đổi ngày chuẩn ISO {@code yyyy-MM-dd} sang định dạng hiển thị {@code dd/MM/yyyy}.
     */
    public static String formatDisplayDate(String isoDate) {
        if (isoDate == null || isoDate.trim().isEmpty()) {
            return "";
        }
        SimpleDateFormat isoFormat = createFormatter(ISO_DATE_PATTERN);
        SimpleDateFormat displayFormat = createFormatter(DISPLAY_DATE_PATTERN);
        try {
            Date date = isoFormat.parse(isoDate.trim());
            return date != null ? displayFormat.format(date) : isoDate;
        } catch (ParseException e) {
            return isoDate;
        }
    }

    public static String formatTimestampHHmm(long epochMillis) {
        if (epochMillis <= 0L) {
            return "";
        }
        return createFormatter(TIME_HHMM_PATTERN).format(new Date(epochMillis));
    }

    public static String formatSyncDateTime(long epochMillis) {
        if (epochMillis <= 0L) {
            return "";
        }
        return createFormatter(SYNC_TIME_PATTERN).format(new Date(epochMillis));
    }

    public static String getTodayIsoDate() {
        return createFormatter(ISO_DATE_PATTERN).format(new Date());
    }

    public static String getCurrentTimeHHmm() {
        return createFormatter(TIME_HHMM_PATTERN).format(new Date());
    }

    /**
     * Lấy thứ hiện tại theo quy ước bảng {@code schedules} (2 = Thứ Hai ... 8 = Chủ Nhật).
     */
    public static int getCurrentDayOfWeek() {
        Calendar cal = Calendar.getInstance(VN_TIME_ZONE);
        return toUniLifeDayOfWeek(cal.get(Calendar.DAY_OF_WEEK));
    }

    public static int toUniLifeDayOfWeek(int calendarDayOfWeek) {
        return calendarDayOfWeek == Calendar.SUNDAY ? 8 : calendarDayOfWeek;
    }

    public static String getDayOfWeekLabel(Context context, int dayOfWeek) {
        if (context == null) {
            return getDayOfWeekLabel(dayOfWeek);
        }
        switch (dayOfWeek) {
            case 2:
                return context.getString(R.string.day_full_mon);
            case 3:
                return context.getString(R.string.day_full_tue);
            case 4:
                return context.getString(R.string.day_full_wed);
            case 5:
                return context.getString(R.string.day_full_thu);
            case 6:
                return context.getString(R.string.day_full_fri);
            case 7:
                return context.getString(R.string.day_full_sat);
            case 8:
                return context.getString(R.string.day_full_sun);
            default:
                return "";
        }
    }

    public static String getDayOfWeekLabel(int dayOfWeek) {
        switch (dayOfWeek) {
            case 2:
                return "Thứ hai";
            case 3:
                return "Thứ ba";
            case 4:
                return "Thứ tư";
            case 5:
                return "Thứ năm";
            case 6:
                return "Thứ sáu";
            case 7:
                return "Thứ bảy";
            case 8:
                return "Chủ nhật";
            default:
                return "";
        }
    }

    /**
     * Kiểm tra giờ kết thúc phải sau giờ bắt đầu theo quy tắc BR-05 ({@code end_time > start_time}).
     */
    public static boolean isEndTimeAfterStartTime(String startHHmm, String endHHmm) {
        Integer startMinutes = parseTimeToMinutes(startHHmm);
        Integer endMinutes = parseTimeToMinutes(endHHmm);
        if (startMinutes == null || endMinutes == null) {
            return false;
        }
        return endMinutes > startMinutes;
    }

    /**
     * Kiểm tra một ngày {@code yyyy-MM-dd} đã quá hạn so với hôm nay hay chưa (phụ lục 5.1).
     */
    public static boolean isOverdue(String dueDateIso, String todayIso) {
        if (dueDateIso == null || todayIso == null) {
            return false;
        }
        return dueDateIso.trim().compareTo(todayIso.trim()) < 0;
    }

    /**
     * Kiểm tra bài tập đến hạn trong ngày hôm nay hoặc đã quá hạn (ngưỡng cảnh báo đỏ TBD-02: dưới 24 giờ).
     */
    public static boolean isOverdueOrDueToday(String dueDateIso, String todayIso) {
        if (dueDateIso == null || todayIso == null) {
            return false;
        }
        return dueDateIso.trim().compareTo(todayIso.trim()) <= 0;
    }

    /**
     * Kiểm tra bài tập có hạn đúng vào ngày hôm nay hay không.
     */
    public static boolean isDueToday(String dueDateIso, String todayIso) {
        if (dueDateIso == null || todayIso == null) {
            return false;
        }
        return dueDateIso.trim().equals(todayIso.trim());
    }

    /**
     * Phân tách ngày ISO {@code yyyy-MM-dd} thành mảng {@code [year, monthZeroBased, dayOfMonth]},
     * hoặc trả về ngày hiện tại (UTC+7) nếu chuỗi rỗng/không hợp lệ.
     */
    public static int[] parseIsoDateParts(String isoDate) {
        Calendar cal = Calendar.getInstance(VN_TIME_ZONE);
        if (isoDate != null && isoDate.trim().matches("\\d{4}-\\d{2}-\\d{2}")) {
            try {
                Date parsed = createFormatter(ISO_DATE_PATTERN).parse(isoDate.trim());
                if (parsed != null) {
                    cal.setTime(parsed);
                }
            } catch (ParseException ignored) {
                // Giữ nguyên ngày hiện tại
            }
        }
        return new int[]{
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        };
    }

    /**
     * Phân tách giờ {@code HH:mm} thành mảng {@code [hour, minute]}, trả về mặc định nếu không hợp lệ.
     */
    public static int[] parseTimeParts(String timeHHmm, int defaultHour, int defaultMinute) {
        Integer totalMinutes = parseTimeToMinutes(timeHHmm);
        if (totalMinutes == null) {
            return new int[]{defaultHour, defaultMinute};
        }
        return new int[]{totalMinutes / 60, totalMinutes % 60};
    }

    private static Integer parseTimeToMinutes(String timeHHmm) {
        if (timeHHmm == null || !timeHHmm.trim().matches("\\d{2}:\\d{2}")) {
            return null;
        }
        String[] parts = timeHHmm.trim().split(":");
        int hour = Integer.parseInt(parts[0]);
        int minute = Integer.parseInt(parts[1]);
        if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
            return null;
        }
        return hour * 60 + minute;
    }

    private static SimpleDateFormat createFormatter(String pattern) {
        SimpleDateFormat sdf = new SimpleDateFormat(pattern, Locale.US);
        sdf.setTimeZone(VN_TIME_ZONE);
        sdf.setLenient(false);
        return sdf;
    }
}
