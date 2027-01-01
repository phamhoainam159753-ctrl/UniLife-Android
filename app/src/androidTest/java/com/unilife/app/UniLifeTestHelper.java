package com.unilife.app;

import android.app.UiAutomation;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.ParcelFileDescriptor;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.matcher.BoundedMatcher;
import androidx.test.platform.app.InstrumentationRegistry;

import com.google.firebase.auth.FirebaseAuth;
import com.unilife.app.database.UniLifeDbHelper;

import org.hamcrest.Description;
import org.hamcrest.Matcher;

import java.io.BufferedReader;
import java.io.InputStreamReader;

import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;

/**
 * Tiện ích dùng chung cho bộ kiểm thử Instrumented Test (Espresso) trên máy ảo Small_Phone.
 */
public final class UniLifeTestHelper {

    private UniLifeTestHelper() {
    }

    /**
     * Xóa sạch dữ liệu 5 bảng SQLite và đăng xuất Firebase để mỗi ca kiểm thử chạy độc lập.
     */
    public static void resetAppState(Context context) {
        FirebaseAuth.getInstance().signOut();
        SQLiteDatabase db = UniLifeDbHelper.getInstance(context).getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete(UniLifeDbHelper.TABLE_NOTE_CHECKLISTS, null, null);
            db.delete(UniLifeDbHelper.TABLE_NOTES, null, null);
            db.delete(UniLifeDbHelper.TABLE_GRADES, null, null);
            db.delete(UniLifeDbHelper.TABLE_DEADLINES, null, null);
            db.delete(UniLifeDbHelper.TABLE_SCHEDULES, null, null);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        context.getSharedPreferences("unilife_sync_prefs", Context.MODE_PRIVATE)
                .edit().clear().commit();
        context.getSharedPreferences("unilife_onboarding_prefs", Context.MODE_PRIVATE)
                .edit().putBoolean("onboarding_completed", true).commit();
    }

    /**
     * Đếm số bản ghi trực tiếp trong SQLite để kiểm chứng xóa mềm (is_deleted = 1) và trạng thái PENDING (BR-07).
     */
    public static int countRows(Context context, String table, String whereClause, String[] args) {
        SQLiteDatabase db = UniLifeDbHelper.getInstance(context).getReadableDatabase();
        String sql = "SELECT COUNT(*) FROM " + table
                + (whereClause != null && !whereClause.isEmpty() ? " WHERE " + whereClause : "");
        try (Cursor c = db.rawQuery(sql, args)) {
            if (c.moveToFirst()) {
                return c.getInt(0);
            }
            return 0;
        }
    }

    /**
     * Bật/tắt Wi-Fi và dữ liệu di động trên máy ảo qua UiAutomation để kiểm thử chế độ Offline (FR-08.4, NFR-11).
     */
    public static void setNetworkEnabled(boolean enabled) {
        String action = enabled ? "enable" : "disable";
        executeShell("svc wifi " + action);
        executeShell("svc data " + action);
        try {
            Thread.sleep(1200L);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    public static void executeShell(String command) {
        UiAutomation uiAutomation = InstrumentationRegistry.getInstrumentation().getUiAutomation();
        try (ParcelFileDescriptor pfd = uiAutomation.executeShellCommand(command);
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(new ParcelFileDescriptor.AutoCloseInputStream(pfd)))) {
            while (reader.readLine() != null) {
                // Đọc hết luồng để lệnh shell thực thi hoàn tất
            }
        } catch (Exception ignored) {
            // Bỏ qua nếu thiết bị không hỗ trợ lệnh phụ
        }
    }

    public static ViewAction clickChildViewWithId(final int id) {
        return new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return isDisplayed();
            }

            @Override
            public String getDescription() {
                return "Click child view with id " + id;
            }

            @Override
            public void perform(UiController uiController, View view) {
                View target = view.findViewById(id);
                if (target != null) {
                    target.performClick();
                }
            }
        };
    }

    public static Matcher<View> hasChildCount(final int expectedCount) {
        return new BoundedMatcher<View, ViewGroup>(ViewGroup.class) {
            @Override
            public void describeTo(Description description) {
                description.appendText("ViewGroup with child count " + expectedCount);
            }

            @Override
            protected boolean matchesSafely(ViewGroup viewGroup) {
                return viewGroup.getChildCount() == expectedCount;
            }
        };
    }

    public static Matcher<View> hasErrorText(final String expectedError) {
        return new BoundedMatcher<View, TextView>(TextView.class) {
            @Override
            public void describeTo(Description description) {
                description.appendText("TextView with error: " + expectedError);
            }

            @Override
            protected boolean matchesSafely(TextView view) {
                CharSequence error = view.getError();
                return error != null && expectedError.equals(error.toString());
            }
        };
    }
}
