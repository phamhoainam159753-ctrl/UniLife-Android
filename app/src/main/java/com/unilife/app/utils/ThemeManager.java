package com.unilife.app.utils;

import android.app.Activity;
import android.content.Context;
import android.util.TypedValue;

import com.unilife.app.R;

/**
 * Quản lý giao diện thống nhất phong cách Taskhive Pastel-Bento cho toàn bộ UniLife.
 */
public final class ThemeManager {

    public static final String THEME_TASKHIVE = "taskhive_pastel";

    private ThemeManager() {
    }

    public static String getCurrentThemeKey(Context context) {
        return THEME_TASKHIVE;
    }

    /**
     * Áp dụng theme Taskhive chuẩn trước khi gọi {@code setContentView(...)}.
     */
    public static String applyTheme(Activity activity, boolean isTabActivity) {
        activity.setTheme(isTabActivity ? R.style.Theme_UniLife_Tab : R.style.Theme_UniLife);
        return THEME_TASKHIVE;
    }

    public static boolean isDarkTheme(Context context) {
        return false;
    }

    /**
     * Đọc màu thực tế từ attribute của Theme hiện đang áp dụng.
     */
    public static int resolveColor(Context context, int attrResId) {
        TypedValue tv = new TypedValue();
        if (context.getTheme().resolveAttribute(attrResId, tv, true)) {
            if (tv.resourceId != 0) {
                return context.getColor(tv.resourceId);
            }
            return tv.data;
        }
        return context.getColor(R.color.text_primary);
    }

    public static boolean syncThemeIfChanged(Activity activity, String appliedThemeKey) {
        return false;
    }

    /**
     * Trả về {@code true} nếu ghi chú có màu pastel tùy chỉnh (khác nền mặc định #FFFFFF).
     */
    public static boolean isCustomNoteColor(String colorHex) {
        return colorHex != null
                && !colorHex.trim().isEmpty()
                && !"#FFFFFF".equalsIgnoreCase(colorHex.trim());
    }
}
