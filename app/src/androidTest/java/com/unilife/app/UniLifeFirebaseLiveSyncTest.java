package com.unilife.app;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.unilife.app.database.DeadlineDao;
import com.unilife.app.database.GradeDao;
import com.unilife.app.database.NoteChecklistDao;
import com.unilife.app.database.NoteDao;
import com.unilife.app.database.ScheduleDao;
import com.unilife.app.database.UniLifeDbHelper;
import com.unilife.app.model.Deadline;
import com.unilife.app.model.Grade;
import com.unilife.app.model.Note;
import com.unilife.app.model.NoteChecklist;
import com.unilife.app.model.Schedule;
import com.unilife.app.sync.FirebaseSyncManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Kiểm thử End-to-End trực tiếp với Firebase Auth & Cloud Firestore (project unilife-phn):
 * Đăng ký tài khoản tạm -> Push 5 bảng -> Xóa SQLite cục bộ -> Pull khôi phục -> Xóa tài khoản & dữ liệu Cloud.
 */
@RunWith(AndroidJUnit4.class)
public class UniLifeFirebaseLiveSyncTest {

    private Context context;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        UniLifeTestHelper.setNetworkEnabled(true);
        UniLifeTestHelper.resetAppState(context);
    }

    @After
    public void tearDown() {
        FirebaseAuth auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() != null) {
            try {
                Tasks.await(auth.getCurrentUser().delete(), 15, TimeUnit.SECONDS);
            } catch (Exception ignored) {
                auth.signOut();
            }
        }
        UniLifeTestHelper.resetAppState(context);
    }

    @Test
    public void testEndToEndRegisterPushPullAndDeleteAccount() throws Exception {
        String email = "unilife.e2e." + System.currentTimeMillis() + "@example.com";
        String password = "TestSync#2026";

        FirebaseAuth auth = FirebaseAuth.getInstance();
        AuthResult authResult = Tasks.await(
                auth.createUserWithEmailAndPassword(email, password), 20, TimeUnit.SECONDS);
        assertNotNull(authResult.getUser());

        // Tạo đủ dữ liệu trên cả 5 bảng SQLite
        ScheduleDao scheduleDao = new ScheduleDao(context);
        DeadlineDao deadlineDao = new DeadlineDao(context);
        GradeDao gradeDao = new GradeDao(context);
        NoteDao noteDao = new NoteDao(context);
        NoteChecklistDao checklistDao = new NoteChecklistDao(context);

        scheduleDao.insert(new Schedule("Phát triển Mobile", 2, "07:30", "09:30",
                "B1-204", "TS. Minh", Schedule.DEFAULT_COLOR_HEX));
        deadlineDao.insert(new Deadline("Nộp báo cáo cuối kỳ", "Phát triển Mobile", "2026-12-20",
                Deadline.PRIORITY_HIGH, Deadline.STATUS_DOING, "Hoàn thiện đồng bộ Firebase"));
        gradeDao.insert(new Grade("Phát triển Mobile", 3, 9.0, "HK1 2026-2027"));
        Note note = new Note("Ghi chú đồng bộ", "Nội dung kiểm thử E2E", "Phát triển Mobile",
                Note.DEFAULT_COLOR_HEX, 1, Note.TEMPLATE_LECTURE);
        noteDao.insert(note);
        checklistDao.insert(new NoteChecklist(note.getSyncId(), "Kiểm tra Push/Pull Firestore", 1, 0));

        FirebaseSyncManager syncManager = new FirebaseSyncManager(context);
        assertEquals(5, syncManager.getPendingCount());

        // 1. Push lên Firestore
        FirebaseSyncManager.SyncResult pushResult = awaitSync(syncManager);
        assertEquals(5, pushResult.getPushedCount());
        assertEquals(0, syncManager.getPendingCount());

        // 2. Xóa sạch SQLite trên máy (mô phỏng thiết bị mới thứ 2) rồi Pull về
        clearLocalTablesKeepAuth();
        assertEquals(0, syncManager.getLocalDataSummary().getScheduleCount());

        FirebaseSyncManager.SyncResult pullResult = awaitSync(syncManager);
        assertTrue(pullResult.getPulledCount() >= 5);

        List<Schedule> schedules = scheduleDao.getByDayOfWeek(2);
        List<Deadline> deadlines = deadlineDao.filter(null, null, null);
        List<Grade> grades = gradeDao.getBySemester(null);
        List<Note> notes = noteDao.search("");
        assertEquals(1, schedules.size());
        assertEquals("Phát triển Mobile", schedules.get(0).getSubjectName());
        assertEquals(1, deadlines.size());
        assertEquals("Nộp báo cáo cuối kỳ", deadlines.get(0).getTitle());
        assertEquals(1, grades.size());
        assertEquals(9.0, grades.get(0).getScore10(), 0.01);
        assertEquals(1, notes.size());
        assertEquals(1, checklistDao.getByNoteSyncId(notes.get(0).getSyncId()).size());

        // 3. Xóa tài khoản & toàn bộ dữ liệu đám mây (LG-03) -> kiểm tra dữ liệu máy giữ nguyên ở PENDING
        CountDownLatch deleteLatch = new CountDownLatch(1);
        AtomicReference<FirebaseSyncManager.SyncResult> deleteResultRef = new AtomicReference<>();
        AtomicReference<String> deleteErrRef = new AtomicReference<>();
        syncManager.deleteCloudDataAndAccount(password, new FirebaseSyncManager.SyncCallback() {
            @Override
            public void onSuccess(FirebaseSyncManager.SyncResult result) {
                deleteResultRef.set(result);
                deleteLatch.countDown();
            }

            @Override
            public void onError(FirebaseSyncManager.SyncErrorType errorType, String message) {
                deleteErrRef.set(errorType + ": " + message);
                deleteLatch.countDown();
            }
        });
        assertTrue(deleteLatch.await(30, TimeUnit.SECONDS));
        assertNull("Delete error: " + deleteErrRef.get(), deleteErrRef.get());
        assertNotNull(deleteResultRef.get());
        assertTrue(deleteResultRef.get().getPushedCount() >= 5);
        assertNull(FirebaseAuth.getInstance().getCurrentUser());
        assertEquals(5, syncManager.getPendingCount());
    }

    private void clearLocalTablesKeepAuth() {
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
    }

    private FirebaseSyncManager.SyncResult awaitSync(FirebaseSyncManager syncManager) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<FirebaseSyncManager.SyncResult> okRef = new AtomicReference<>();
        AtomicReference<String> errRef = new AtomicReference<>();
        syncManager.syncNow(new FirebaseSyncManager.SyncCallback() {
            @Override
            public void onSuccess(FirebaseSyncManager.SyncResult result) {
                okRef.set(result);
                latch.countDown();
            }

            @Override
            public void onError(FirebaseSyncManager.SyncErrorType errorType, String message) {
                errRef.set(errorType + ": " + message);
                latch.countDown();
            }
        });
        assertTrue("Sync timed out", latch.await(35, TimeUnit.SECONDS));
        assertNull("Sync failed: " + errRef.get(), errRef.get());
        assertNotNull(okRef.get());
        return okRef.get();
    }
}
