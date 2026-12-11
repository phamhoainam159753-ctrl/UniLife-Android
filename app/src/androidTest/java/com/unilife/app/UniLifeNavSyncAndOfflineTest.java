package com.unilife.app;

import android.content.Context;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.Espresso;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.unilife.app.activity.AuthActivity;
import com.unilife.app.activity.MainActivity;
import com.unilife.app.activity.NoteDetailActivity;
import com.unilife.app.database.NoteDao;
import com.unilife.app.database.ScheduleDao;
import com.unilife.app.model.BaseSyncModel;
import com.unilife.app.model.Note;
import com.unilife.app.model.Schedule;
import com.unilife.app.sync.FirebaseSyncManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Kiểm thử điều hướng Bottom Nav (FLAG_ACTIVITY_REORDER_TO_FRONT), bàn phím adjustResize (3.2.2 / NFR-13),
 * màn hình AuthActivity (MH-07) và khả năng chịu lỗi Offline / chế độ máy bay (FR-08.4, NFR-11).
 */
@RunWith(AndroidJUnit4.class)
public class UniLifeNavSyncAndOfflineTest {

    private Context context;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        UniLifeTestHelper.resetAppState(context);
    }

    @After
    public void tearDown() {
        UniLifeTestHelper.setNetworkEnabled(true);
    }

    @Test
    public void testBottomNavReorderToFrontPreventsBackStackOverflow() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            // Chuyển qua lại nhiều lần giữa 4 tab chính
            onView(withId(R.id.navTabSchedule)).perform(click());
            onView(withId(R.id.btnAddSchedule)).check(matches(isDisplayed()));

            onView(withId(R.id.navTabDeadline)).perform(click());
            onView(withId(R.id.btnAddDeadline)).check(matches(isDisplayed()));

            onView(withId(R.id.navTabNote)).perform(click());
            onView(withId(R.id.btnAddNote)).check(matches(isDisplayed()));

            onView(withId(R.id.navTabHome)).perform(click());
            onView(withId(R.id.cardNextSchedule)).check(matches(isDisplayed()));

            onView(withId(R.id.navTabSchedule)).perform(click());
            onView(withId(R.id.btnAddSchedule)).check(matches(isDisplayed()));
            onView(withId(R.id.navTabDeadline)).perform(click());
            onView(withId(R.id.btnAddDeadline)).check(matches(isDisplayed()));
            onView(withId(R.id.navTabNote)).perform(click());
            onView(withId(R.id.btnAddNote)).check(matches(isDisplayed()));

            // Bấm Back 1 lần từ bất kỳ tab con nào sẽ quay về thẳng Trang chủ (không đi ngược từng tab)
            Espresso.pressBack();
            onView(withId(R.id.cardNextSchedule)).check(matches(isDisplayed()));

            // Bấm Back thêm 1 lần nữa tại Trang chủ sẽ thoát ứng dụng (MainActivity -> DESTROYED)
            Espresso.pressBackUnconditionally();
            for (int i = 0; i < 30 && scenario.getState() != Lifecycle.State.DESTROYED; i++) {
                android.os.SystemClock.sleep(100);
            }
            assertEquals(Lifecycle.State.DESTROYED, scenario.getState());
        }
    }

    @Test
    public void testKeyboardAdjustResizeAndAuthValidationOnSmallPhone_NFR13() {
        try (ActivityScenario<NoteDetailActivity> ignored = ActivityScenario.launch(NoteDetailActivity.class)) {
            // Bật bàn phím trong khi nhập nội dung -> nút Lưu trên thanh tiêu đề vẫn hiển thị rõ
            onView(withId(R.id.edtNoteContent)).perform(click(), replaceText("Kiểm tra adjustResize"));
            onView(withId(R.id.btnNoteSave)).check(matches(isDisplayed()));
        }

        try (ActivityScenario<AuthActivity> ignored = ActivityScenario.launch(AuthActivity.class)) {
            // Kiểm tra báo lỗi khi bỏ trống email (SF-01)
            onView(withId(R.id.btnAuthLogin)).perform(scrollTo(), click());
            onView(withId(R.id.edtAuthEmail))
                    .check(matches(UniLifeTestHelper.hasErrorText(
                            context.getString(R.string.auth_error_email_empty))));

            // Kiểm tra nút Đăng nhập & Tiếp tục Offline vẫn hiển thị không bị che trên màn hình 5.0"
            onView(withId(R.id.edtAuthPassword)).perform(scrollTo(), click(), replaceText("123456"));
            onView(withId(R.id.btnAuthLogin)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.btnAuthContinueOffline)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.edtAuthPassword)).perform(closeSoftKeyboard());
        }
    }

    @Test
    public void testOfflineModeZeroCrashAndSyncBlockedSafely_FR08_4_NFR11() throws InterruptedException {
        new ScheduleDao(context).insert(new Schedule("Mạng máy tính", 3, "08:00", "10:00",
                "P.201", "Thầy Minh", Schedule.DEFAULT_COLOR_HEX));

        UniLifeTestHelper.setNetworkEnabled(false);

        FirebaseSyncManager syncManager = new FirebaseSyncManager(context);
        assertFalse(syncManager.isNetworkAvailable());

        // Thao tác toàn bộ ứng dụng ở chế độ Offline không crash
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.tvHomeSyncBadge)).check(matches(withText(R.string.home_offline_badge)));
            onView(withId(R.id.navTabSchedule)).perform(click());
            onView(withId(R.id.navTabDeadline)).perform(click());
            onView(withId(R.id.navTabNote)).perform(click());
            onView(withId(R.id.navTabHome)).perform(click());

            // Mở màn hình đăng nhập đồng bộ khi mất mạng và bấm Đăng nhập -> không crash (FR-08.4)
            onView(withId(R.id.btnHomeSync)).perform(click());
            onView(withId(R.id.edtAuthEmail)).perform(scrollTo(), replaceText("sv01@example.com"), closeSoftKeyboard());
            onView(withId(R.id.edtAuthPassword)).perform(scrollTo(), replaceText("123456"), closeSoftKeyboard());
            onView(withId(R.id.cbAuthConsent)).perform(scrollTo(), click());
            onView(withId(R.id.btnAuthLogin)).perform(scrollTo(), click());
            onView(withId(R.id.btnAuthLogin)).check(matches(isDisplayed()));
        }

        // Kiểm tra syncNow giữ nguyên PENDING và báo lỗi an toàn khi chưa đăng nhập / mất mạng
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<FirebaseSyncManager.SyncErrorType> errorRef = new AtomicReference<>();
        syncManager.syncNow(new FirebaseSyncManager.SyncCallback() {
            @Override
            public void onSuccess(FirebaseSyncManager.SyncResult result) {
                latch.countDown();
            }

            @Override
            public void onError(FirebaseSyncManager.SyncErrorType errorType, String message) {
                errorRef.set(errorType);
                latch.countDown();
            }
        });
        assertTrue(latch.await(5, TimeUnit.SECONDS));
        assertEquals(FirebaseSyncManager.SyncErrorType.NOT_AUTHENTICATED, errorRef.get());
        assertTrue(syncManager.getPendingCount() >= 1);
    }

    @Test
    public void testForgotPasswordDialogAndLocalSyncSummary() {
        ScheduleDao scheduleDao = new ScheduleDao(context);
        Schedule schedule = new Schedule("Lập trình Mobile", 2, "07:00", "09:30",
                "A101", "Cô Lan", Schedule.DEFAULT_COLOR_HEX);
        scheduleDao.insert(schedule);
        scheduleDao.markSynced(schedule.getSyncId());

        NoteDao noteDao = new NoteDao(context);
        noteDao.insert(new Note("Ôn tập Firebase", "Chi tiết đồng bộ", "Mobile",
                Note.DEFAULT_COLOR_HEX, 1, Note.TEMPLATE_EXAM_REVIEW));

        FirebaseSyncManager syncManager = new FirebaseSyncManager(context);
        FirebaseSyncManager.LocalDataSummary summary = syncManager.getLocalDataSummary();
        assertEquals(1, summary.getScheduleCount());
        assertEquals(1, summary.getNoteCount());
        assertEquals(1, syncManager.getPendingCount());

        noteDao.markAllRecordsPending();
        assertEquals(2, syncManager.getPendingCount());

        try (ActivityScenario<AuthActivity> ignored = ActivityScenario.launch(AuthActivity.class)) {
            onView(withId(R.id.edtAuthEmail)).perform(scrollTo(), replaceText("student@unilife.edu.vn"), closeSoftKeyboard());
            onView(withId(R.id.btnAuthForgotPassword)).perform(scrollTo(), click());
            onView(withText(R.string.auth_forgot_dialog_title)).check(matches(isDisplayed()));
            onView(withText(R.string.auth_forgot_send_btn)).check(matches(isDisplayed()));
            onView(withText(R.string.action_cancel)).perform(click());
        }
    }
}
