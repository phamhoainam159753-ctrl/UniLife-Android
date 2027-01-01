package com.unilife.app.utils;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.unilife.app.R;

import java.util.List;

/**
 * Các tiện ích giao diện dùng chung cho toàn bộ phân hệ Offline (NFR-06, NFR-13).
 */
public final class UiUtils {

    private UiUtils() {
    }

    /**
     * Hiển thị hộp thoại xác nhận trước khi xóa dữ liệu theo NFR-06.
     */
    public static void showDeleteConfirmDialog(Context context, String title, String message,
                                               Runnable onConfirm) {
        new AlertDialog.Builder(context)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(R.string.action_confirm, (dialog, which) -> {
                    if (onConfirm != null) {
                        onConfirm.run();
                    }
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    /**
     * Chuyển đổi mã màu HEX sang int an toàn, trả về màu mặc định nếu chuỗi không hợp lệ.
     */
    public static int parseColorSafe(String colorHex, int fallbackColor) {
        if (colorHex == null || colorHex.trim().isEmpty()) {
            return fallbackColor;
        }
        try {
            return Color.parseColor(colorHex.trim());
        } catch (IllegalArgumentException e) {
            return fallbackColor;
        }
    }

    /**
     * Tính lại chiều cao thực của ListView đặt bên trong ScrollView (phục vụ khối Checklist trên MH-06).
     */
    public static void setListViewHeightBasedOnChildren(ListView listView) {
        setListViewHeightBasedOnChildren(listView, 0);
    }

    private static void setListViewHeightBasedOnChildren(ListView listView, int retryCount) {
        ListAdapter adapter = listView.getAdapter();
        if (adapter == null || adapter.getCount() == 0 || listView.getVisibility() == View.GONE) {
            ViewGroup.LayoutParams params = listView.getLayoutParams();
            if (params != null && params.height != 0) {
                params.height = 0;
                listView.setLayoutParams(params);
            }
            return;
        }
        int width = listView.getWidth();
        if (width <= 0 && listView.getParent() instanceof View) {
            View parent = (View) listView.getParent();
            if (parent.getWidth() > 0) {
                width = Math.max(0, parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight());
            }
        }
        if (width <= 0) {
            if (retryCount < 3) {
                listView.post(() -> setListViewHeightBasedOnChildren(listView, retryCount + 1));
            }
            return;
        }
        int widthMeasureSpec = View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.AT_MOST);
        int totalHeight = 0;
        for (int i = 0; i < adapter.getCount(); i++) {
            View listItem = adapter.getView(i, null, listView);
            listItem.measure(widthMeasureSpec, View.MeasureSpec.UNSPECIFIED);
            totalHeight += listItem.getMeasuredHeight();
        }
        ViewGroup.LayoutParams params = listView.getLayoutParams();
        int dividerHeight = listView.getDividerHeight() * Math.max(0, adapter.getCount() - 1);
        params.height = totalHeight + dividerHeight + listView.getPaddingTop() + listView.getPaddingBottom();
        listView.setLayoutParams(params);
        listView.requestLayout();
    }

    /**
     * Cập nhật trạng thái chọn cho một tab trong Floating Capsule Bottom Nav (phong cách Taskhive).
     */
    public static void styleBottomNavTab(Activity activity, View circleContainer, ImageView icon,
                                         TextView label, boolean isActive) {
        if (circleContainer != null) {
            circleContainer.setBackgroundResource(isActive ? R.drawable.bg_nav_active_circle : 0);
        }
        int iconColor = activity.getColor(isActive ? R.color.surface_white : R.color.text_secondary);
        if (icon != null) {
            icon.setColorFilter(iconColor);
        }
        if (label != null) {
            int labelColor = activity.getColor(isActive ? R.color.text_primary : R.color.text_secondary);
            label.setTextColor(labelColor);
            label.setTypeface(null, isActive ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    /**
     * Overload giữ tương thích chữ ký cũ nếu nơi khác gọi 4 tham số.
     */
    public static void styleBottomNavTab(Activity activity, ImageView icon, TextView label, boolean isActive) {
        styleBottomNavTab(activity, null, icon, label, isActive);
    }

    public interface OnColorSelectedListener {
        void onColorSelected(String colorHex);
    }

    /**
     * Tạo hàng chọn màu tròn dùng chung cho form Lịch học (MH-02) và Chi tiết ghi chú (MH-06).
     */
    public static void buildColorPicker(Context context, LinearLayout container,
                                        String[] colorHexList, String initialColorHex,
                                        OnColorSelectedListener listener) {
        container.removeAllViews();
        int sizePx = (int) (30 * context.getResources().getDisplayMetrics().density);
        int marginPx = (int) (10 * context.getResources().getDisplayMetrics().density);
        int selectedBorder = ThemeManager.resolveColor(context, R.attr.unilifeTextPrimary);

        View[] swatchViews = new View[colorHexList.length];
        for (int i = 0; i < colorHexList.length; i++) {
            final String hex = colorHexList[i];
            View swatch = new View(context);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sizePx, sizePx);
            lp.setMarginEnd(marginPx);
            swatch.setLayoutParams(lp);
            swatchViews[i] = swatch;

            updateColorSwatch(swatch, hex, hex.equalsIgnoreCase(initialColorHex), selectedBorder);
            swatch.setOnClickListener(v -> {
                for (int j = 0; j < colorHexList.length; j++) {
                    updateColorSwatch(swatchViews[j], colorHexList[j],
                            colorHexList[j].equalsIgnoreCase(hex), selectedBorder);
                }
                if (listener != null) {
                    listener.onColorSelected(hex);
                }
            });
            container.addView(swatch);
        }
    }

    private static void updateColorSwatch(View view, String hex, boolean isSelected, int selectedBorder) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(Color.parseColor(hex));
        gd.setStroke(isSelected ? 6 : 2, isSelected ? selectedBorder : Color.LTGRAY);
        view.setBackground(gd);
    }

    /**
     * Tô màu chữ và nền bo tròn thống nhất theo Theme hiện tại cho các badge/chip trạng thái.
     */
    public static void applyThemedChipStyle(TextView textView, int textColorAttr, int bgColorAttr) {
        Context context = textView.getContext();
        float radiusPx = 10f * context.getResources().getDisplayMetrics().density;
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(radiusPx);
        gd.setColor(ThemeManager.resolveColor(context, bgColorAttr));
        textView.setTextColor(ThemeManager.resolveColor(context, textColorAttr));
        textView.setBackground(gd);
    }

    /**
     * Tô màu chữ và nền bo tròn thống nhất cho các badge/chip theo mã tài nguyên màu cố định.
     */
    public static void applyRoundedChipStyle(TextView textView, int textColorRes, int bgColorRes) {
        Context context = textView.getContext();
        float radiusPx = 10f * context.getResources().getDisplayMetrics().density;
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(radiusPx);
        gd.setColor(context.getColor(bgColorRes));
        textView.setTextColor(context.getColor(textColorRes));
        textView.setBackground(gd);
    }

    /**
     * Gắn danh sách gợi ý môn học cho {@link AutoCompleteTextView} và tự mở dropdown ngay khi chạm/focus.
     */
    public static void attachSubjectDropdown(AutoCompleteTextView field, List<String> suggestions) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                field.getContext(), android.R.layout.simple_dropdown_item_1line, suggestions);
        field.setAdapter(adapter);
        field.setOnClickListener(v -> {
            if (!suggestions.isEmpty()) {
                field.showDropDown();
            }
        });
        field.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus && !suggestions.isEmpty()) {
                field.post(field::showDropDown);
            }
        });
    }

    /**
     * Cho phép AlertDialog tự co chiều cao vùng cuộn khi bàn phím ảo bật lên, tránh che mất nút Lưu.
     */
    @SuppressWarnings("deprecation")
    public static void enableDialogResizeOnKeyboard(AlertDialog dialog) {
        Window window = dialog.getWindow();
        if (window != null) {
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
    }
}
