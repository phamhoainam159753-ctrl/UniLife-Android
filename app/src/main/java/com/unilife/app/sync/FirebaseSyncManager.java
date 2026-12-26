package com.unilife.app.sync;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;
import com.unilife.app.R;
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
import com.unilife.app.reminder.ReminderScheduler;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Điều phối đồng bộ hai chiều (Push & Pull) giữa SQLite cục bộ và Cloud Firestore (FR-08).
 * <p>
 * Toàn bộ hoạt động Firebase chỉ khởi tạo lười khi người dùng chủ động kích hoạt đồng bộ,
 * đảm bảo các màn hình lõi Offline (FR-01..FR-07) vận hành 100% không phụ thuộc mạng (NFR-11).
 * Tuyệt đối không ghi email, uid hoặc token ra Logcat (SF-04).
 */
public class FirebaseSyncManager {

    private static final int FIRESTORE_BATCH_LIMIT = 400;
    private static final long NETWORK_TIMEOUT_SECONDS = 25L;
    private static final long AUTO_SYNC_PULL_COOLDOWN_MS = 60_000L;

    public enum SyncErrorType {
        NOT_AUTHENTICATED,
        NO_NETWORK,
        SYNC_IN_PROGRESS,
        REQUIRES_REAUTH,
        FAILED
    }

    public static final class LocalDataSummary {
        private final int scheduleCount;
        private final int deadlineCount;
        private final int gradeCount;
        private final int noteCount;

        public LocalDataSummary(int scheduleCount, int deadlineCount, int gradeCount, int noteCount) {
            this.scheduleCount = scheduleCount;
            this.deadlineCount = deadlineCount;
            this.gradeCount = gradeCount;
            this.noteCount = noteCount;
        }

        public int getScheduleCount() {
            return scheduleCount;
        }

        public int getDeadlineCount() {
            return deadlineCount;
        }

        public int getGradeCount() {
            return gradeCount;
        }

        public int getNoteCount() {
            return noteCount;
        }
    }

    public static final class SyncResult {
        private final int pushedCount;
        private final int pulledCount;
        private final long syncedAtMillis;

        public SyncResult(int pushedCount, int pulledCount, long syncedAtMillis) {
            this.pushedCount = pushedCount;
            this.pulledCount = pulledCount;
            this.syncedAtMillis = syncedAtMillis;
        }

        public int getPushedCount() {
            return pushedCount;
        }

        public int getPulledCount() {
            return pulledCount;
        }

        public long getSyncedAtMillis() {
            return syncedAtMillis;
        }
    }

    public interface SyncCallback {
        void onSuccess(SyncResult result);

        void onError(SyncErrorType errorType, String message);
    }

    private static final class PendingWrite {
        final String collection;
        final String syncId;
        final Map<String, Object> data;

        PendingWrite(String collection, String syncId, Map<String, Object> data) {
            this.collection = collection;
            this.syncId = syncId;
            this.data = data;
        }
    }

    private static final ExecutorService SYNC_EXECUTOR = Executors.newSingleThreadExecutor();
    private static final AtomicBoolean SYNC_IN_PROGRESS = new AtomicBoolean(false);

    private final Context appContext;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final SyncPrefs syncPrefs;

    private final ScheduleDao scheduleDao;
    private final DeadlineDao deadlineDao;
    private final GradeDao gradeDao;
    private final NoteDao noteDao;
    private final NoteChecklistDao checklistDao;

    public FirebaseSyncManager(Context context) {
        this.appContext = context.getApplicationContext();
        this.syncPrefs = new SyncPrefs(this.appContext);
        this.scheduleDao = new ScheduleDao(this.appContext);
        this.deadlineDao = new DeadlineDao(this.appContext);
        this.gradeDao = new GradeDao(this.appContext);
        this.noteDao = new NoteDao(this.appContext);
        this.checklistDao = new NoteChecklistDao(this.appContext);
    }

    public SyncPrefs getSyncPrefs() {
        return syncPrefs;
    }

    public int getPendingCount() {
        return noteDao.countAllPendingChanges();
    }

    public LocalDataSummary getLocalDataSummary() {
        int[] counts = noteDao.countActiveSummary();
        return new LocalDataSummary(counts[0], counts[1], counts[2], counts[3]);
    }

    public boolean isNetworkAvailable() {
        ConnectivityManager cm = (ConnectivityManager)
                appContext.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) {
            return false;
        }
        Network activeNetwork = cm.getActiveNetwork();
        if (activeNetwork == null) {
            return false;
        }
        NetworkCapabilities caps = cm.getNetworkCapabilities(activeNetwork);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    /**
     * Thực hiện đồng bộ hai chiều theo đúng BR-08 (Last-Write-Wins):
     * Pull & hợp nhất bản ghi mới hơn từ đám mây trong 1 transaction nguyên tử (NFR-05),
     * sau đó mới Push các bản ghi PENDING còn mới hơn cục bộ lên Firestore.
     */
    public void syncNow(SyncCallback callback) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            notifyError(callback, SyncErrorType.NOT_AUTHENTICATED,
                    appContext.getString(R.string.sync_error_not_logged_in));
            return;
        }

        if (!isNetworkAvailable()) {
            notifyError(callback, SyncErrorType.NO_NETWORK,
                    appContext.getString(R.string.sync_error_no_network));
            return;
        }

        if (!SYNC_IN_PROGRESS.compareAndSet(false, true)) {
            notifyError(callback, SyncErrorType.SYNC_IN_PROGRESS,
                    appContext.getString(R.string.sync_in_progress));
            return;
        }

        final String uid = currentUser.getUid();
        SYNC_EXECUTOR.execute(() -> {
            try {
                DocumentReference userRoot = FirebaseFirestore.getInstance()
                        .collection(SyncMapper.COLLECTION_USERS)
                        .document(uid);

                int pulledCount = pullAndMergeRecords(userRoot);
                int pushedCount = pushPendingRecords(userRoot);

                long now = System.currentTimeMillis();
                syncPrefs.setLastSyncAt(uid, now);

                SyncResult result = new SyncResult(pushedCount, pulledCount, now);
                if (callback != null) {
                    mainHandler.post(() -> callback.onSuccess(result));
                }
            } catch (Exception e) {
                SyncErrorType type = isOfflineException(e)
                        ? SyncErrorType.NO_NETWORK
                        : SyncErrorType.FAILED;
                String msg = type == SyncErrorType.NO_NETWORK
                        ? appContext.getString(R.string.sync_error_no_network)
                        : appContext.getString(R.string.sync_error_failed);
                notifyError(callback, type, msg);
            } finally {
                SYNC_IN_PROGRESS.set(false);
            }
        });
    }

    /**
     * Tự động đồng bộ nhẹ ở chế độ nền khi người dùng bật công tắc tự động đồng bộ và đang có mạng.
     * Nếu còn dữ liệu PENDING sẽ đẩy ngay; nếu không còn PENDING vẫn kéo cập nhật từ đám mây
     * sau mỗi chu kỳ tối thiểu {@link #AUTO_SYNC_PULL_COOLDOWN_MS}.
     */
    public void syncInBackgroundIfEligible(Runnable onSyncedUiRefresh) {
        if (!syncPrefs.isAutoSyncEnabled()) {
            return;
        }
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null || !isNetworkAvailable()) {
            return;
        }
        int pendingCount = getPendingCount();
        long lastSyncAt = syncPrefs.getLastSyncAt(currentUser.getUid());
        long elapsed = System.currentTimeMillis() - lastSyncAt;
        if (pendingCount <= 0 && lastSyncAt > 0L && elapsed < AUTO_SYNC_PULL_COOLDOWN_MS) {
            return;
        }
        syncNow(new SyncCallback() {
            @Override
            public void onSuccess(SyncResult result) {
                if (onSyncedUiRefresh != null) {
                    onSyncedUiRefresh.run();
                }
            }

            @Override
            public void onError(SyncErrorType errorType, String message) {
                // Chế độ tự động chạy nền không làm phiền người dùng bằng thông báo lỗi
            }
        });
    }

    /**
     * Xóa toàn bộ dữ liệu đám mây của tài khoản trên Cloud Firestore và xóa tài khoản Firebase Auth (LG-03).
     * Dữ liệu cục bộ trên thiết bị được giữ nguyên và đặt về PENDING để tiếp tục dùng Offline (LG-05).
     */
    public void deleteCloudDataAndAccount(String reauthPassword, SyncCallback callback) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            notifyError(callback, SyncErrorType.NOT_AUTHENTICATED,
                    appContext.getString(R.string.sync_error_not_logged_in));
            return;
        }
        if (!isNetworkAvailable()) {
            notifyError(callback, SyncErrorType.NO_NETWORK,
                    appContext.getString(R.string.sync_error_no_network));
            return;
        }
        if (!SYNC_IN_PROGRESS.compareAndSet(false, true)) {
            notifyError(callback, SyncErrorType.SYNC_IN_PROGRESS,
                    appContext.getString(R.string.sync_in_progress));
            return;
        }

        final String uid = currentUser.getUid();
        final String email = currentUser.getEmail();
        SYNC_EXECUTOR.execute(() -> {
            try {
                if (reauthPassword != null && email != null && !email.trim().isEmpty()) {
                    AuthCredential credential = EmailAuthProvider.getCredential(email, reauthPassword);
                    Tasks.await(currentUser.reauthenticate(credential), NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                }

                DocumentReference userRoot = FirebaseFirestore.getInstance()
                        .collection(SyncMapper.COLLECTION_USERS)
                        .document(uid);
                int deletedDocs = deleteAllCloudCollections(userRoot);

                Tasks.await(currentUser.delete(), NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS);

                syncPrefs.clearLastSyncAt(uid);
                syncPrefs.setAutoSyncEnabled(false);
                noteDao.markAllRecordsPending();

                SyncResult result = new SyncResult(deletedDocs, 0, System.currentTimeMillis());
                if (callback != null) {
                    mainHandler.post(() -> callback.onSuccess(result));
                }
            } catch (Exception e) {
                Throwable cause = (e instanceof ExecutionException && e.getCause() != null) ? e.getCause() : e;
                if (cause instanceof FirebaseAuthRecentLoginRequiredException) {
                    notifyError(callback, SyncErrorType.REQUIRES_REAUTH,
                            appContext.getString(R.string.sync_delete_reauth_required));
                } else {
                    SyncErrorType type = isOfflineException(e)
                            ? SyncErrorType.NO_NETWORK
                            : SyncErrorType.FAILED;
                    String msg = type == SyncErrorType.NO_NETWORK
                            ? appContext.getString(R.string.sync_error_no_network)
                            : appContext.getString(R.string.sync_delete_account_failed);
                    notifyError(callback, type, msg);
                }
            } finally {
                SYNC_IN_PROGRESS.set(false);
            }
        });
    }

    private int deleteAllCloudCollections(DocumentReference userRoot) throws Exception {
        String[] collections = {
                SyncMapper.COLLECTION_SCHEDULES,
                SyncMapper.COLLECTION_DEADLINES,
                SyncMapper.COLLECTION_GRADES,
                SyncMapper.COLLECTION_NOTES,
                SyncMapper.COLLECTION_NOTE_CHECKLISTS
        };
        List<DocumentReference> refsToDelete = new ArrayList<>();
        for (String col : collections) {
            QuerySnapshot snap = Tasks.await(
                    userRoot.collection(col).get(), NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            for (DocumentSnapshot doc : snap.getDocuments()) {
                refsToDelete.add(doc.getReference());
            }
        }
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        int deleted = 0;
        for (int start = 0; start < refsToDelete.size(); start += FIRESTORE_BATCH_LIMIT) {
            int end = Math.min(start + FIRESTORE_BATCH_LIMIT, refsToDelete.size());
            WriteBatch batch = firestore.batch();
            for (int i = start; i < end; i++) {
                batch.delete(refsToDelete.get(i));
            }
            Tasks.await(batch.commit(), NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            deleted += (end - start);
        }
        return deleted;
    }

    private int pushPendingRecords(DocumentReference userRoot) throws Exception {
        List<PendingWrite> pendingWrites = collectPendingWrites();
        if (pendingWrites.isEmpty()) {
            return 0;
        }

        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        int totalPushed = 0;

        for (int start = 0; start < pendingWrites.size(); start += FIRESTORE_BATCH_LIMIT) {
            int end = Math.min(start + FIRESTORE_BATCH_LIMIT, pendingWrites.size());
            List<PendingWrite> chunk = pendingWrites.subList(start, end);

            WriteBatch batch = firestore.batch();
            for (PendingWrite item : chunk) {
                DocumentReference docRef = userRoot.collection(item.collection).document(item.syncId);
                batch.set(docRef, item.data, SetOptions.merge());
            }
            Tasks.await(batch.commit(), NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS);

            for (PendingWrite item : chunk) {
                markItemSynced(item.collection, item.syncId);
                totalPushed++;
            }
        }
        return totalPushed;
    }

    private int pullAndMergeRecords(DocumentReference userRoot) throws Exception {
        Task<QuerySnapshot> schedulesTask =
                userRoot.collection(SyncMapper.COLLECTION_SCHEDULES).get();
        Task<QuerySnapshot> deadlinesTask =
                userRoot.collection(SyncMapper.COLLECTION_DEADLINES).get();
        Task<QuerySnapshot> gradesTask =
                userRoot.collection(SyncMapper.COLLECTION_GRADES).get();
        Task<QuerySnapshot> notesTask =
                userRoot.collection(SyncMapper.COLLECTION_NOTES).get();
        Task<QuerySnapshot> checklistsTask =
                userRoot.collection(SyncMapper.COLLECTION_NOTE_CHECKLISTS).get();

        Tasks.await(
                Tasks.whenAllComplete(schedulesTask, deadlinesTask, gradesTask, notesTask, checklistsTask),
                NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS);

        ensureTaskSucceeded(schedulesTask);
        ensureTaskSucceeded(deadlinesTask);
        ensureTaskSucceeded(gradesTask);
        ensureTaskSucceeded(notesTask);
        ensureTaskSucceeded(checklistsTask);

        List<Schedule> remoteSchedules = new ArrayList<>();
        for (DocumentSnapshot doc : schedulesTask.getResult().getDocuments()) {
            Schedule item = SyncMapper.scheduleFromMap(doc.getId(), doc.getData());
            if (item != null) {
                remoteSchedules.add(item);
            }
        }

        List<Deadline> remoteDeadlines = new ArrayList<>();
        for (DocumentSnapshot doc : deadlinesTask.getResult().getDocuments()) {
            Deadline item = SyncMapper.deadlineFromMap(doc.getId(), doc.getData());
            if (item != null) {
                remoteDeadlines.add(item);
            }
        }

        List<Grade> remoteGrades = new ArrayList<>();
        for (DocumentSnapshot doc : gradesTask.getResult().getDocuments()) {
            Grade item = SyncMapper.gradeFromMap(doc.getId(), doc.getData());
            if (item != null) {
                remoteGrades.add(item);
            }
        }

        List<Note> remoteNotes = new ArrayList<>();
        for (DocumentSnapshot doc : notesTask.getResult().getDocuments()) {
            Note item = SyncMapper.noteFromMap(doc.getId(), doc.getData());
            if (item != null) {
                remoteNotes.add(item);
            }
        }

        List<NoteChecklist> remoteChecklists = new ArrayList<>();
        for (DocumentSnapshot doc : checklistsTask.getResult().getDocuments()) {
            NoteChecklist item = SyncMapper.noteChecklistFromMap(doc.getId(), doc.getData());
            if (item != null) {
                remoteChecklists.add(item);
            }
        }

        // Hợp nhất toàn bộ 5 bảng trong MỘT Transaction SQLite nguyên tử theo Last-Write-Wins (NFR-05, BR-08)
        SQLiteDatabase db = UniLifeDbHelper.getInstance(appContext).getWritableDatabase();
        db.beginTransaction();
        try {
            scheduleDao.upsertAllFromSync(db, remoteSchedules);
            deadlineDao.upsertAllFromSync(db, remoteDeadlines);
            gradeDao.upsertAllFromSync(db, remoteGrades);
            noteDao.upsertAllFromSync(db, remoteNotes);
            checklistDao.upsertAllFromSync(db, remoteChecklists);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }

        // Đặt lại lịch nhắc cho các lịch học và deadline vừa đồng bộ về
        ReminderScheduler.rescheduleAll(appContext);

        return remoteSchedules.size()
                + remoteDeadlines.size()
                + remoteGrades.size()
                + remoteNotes.size()
                + remoteChecklists.size();
    }

    private List<PendingWrite> collectPendingWrites() {
        List<PendingWrite> writes = new ArrayList<>();

        for (Schedule s : scheduleDao.getPendingRecords()) {
            if (s.getSyncId() != null) {
                writes.add(new PendingWrite(
                        SyncMapper.COLLECTION_SCHEDULES, s.getSyncId(), SyncMapper.toFirestoreMap(s)));
            }
        }
        for (Deadline d : deadlineDao.getPendingRecords()) {
            if (d.getSyncId() != null) {
                writes.add(new PendingWrite(
                        SyncMapper.COLLECTION_DEADLINES, d.getSyncId(), SyncMapper.toFirestoreMap(d)));
            }
        }
        for (Grade g : gradeDao.getPendingRecords()) {
            if (g.getSyncId() != null) {
                writes.add(new PendingWrite(
                        SyncMapper.COLLECTION_GRADES, g.getSyncId(), SyncMapper.toFirestoreMap(g)));
            }
        }
        for (Note n : noteDao.getPendingRecords()) {
            if (n.getSyncId() != null) {
                writes.add(new PendingWrite(
                        SyncMapper.COLLECTION_NOTES, n.getSyncId(), SyncMapper.toFirestoreMap(n)));
            }
        }
        for (NoteChecklist c : checklistDao.getPendingRecords()) {
            if (c.getSyncId() != null && c.getNoteSyncId() != null && !c.getNoteSyncId().trim().isEmpty()) {
                writes.add(new PendingWrite(
                        SyncMapper.COLLECTION_NOTE_CHECKLISTS, c.getSyncId(), SyncMapper.toFirestoreMap(c)));
            }
        }
        return writes;
    }

    private void markItemSynced(String collection, String syncId) {
        switch (collection) {
            case SyncMapper.COLLECTION_SCHEDULES:
                scheduleDao.markSynced(syncId);
                break;
            case SyncMapper.COLLECTION_DEADLINES:
                deadlineDao.markSynced(syncId);
                break;
            case SyncMapper.COLLECTION_GRADES:
                gradeDao.markSynced(syncId);
                break;
            case SyncMapper.COLLECTION_NOTES:
                noteDao.markSynced(syncId);
                break;
            case SyncMapper.COLLECTION_NOTE_CHECKLISTS:
                checklistDao.markSynced(syncId);
                break;
            default:
                break;
        }
    }

    private static void ensureTaskSucceeded(Task<QuerySnapshot> task) throws Exception {
        if (!task.isSuccessful()) {
            Exception ex = task.getException();
            throw ex != null ? ex : new IllegalStateException("Firestore query failed");
        }
    }

    private boolean isOfflineException(Exception e) {
        if (!isNetworkAvailable()) {
            return true;
        }
        Throwable cause = (e instanceof ExecutionException && e.getCause() != null) ? e.getCause() : e;
        if (cause instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) cause).getCode();
            return code == FirebaseFirestoreException.Code.UNAVAILABLE
                    || code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED;
        }
        return false;
    }

    private void notifyError(SyncCallback callback, SyncErrorType errorType, String message) {
        if (callback != null) {
            mainHandler.post(() -> callback.onError(errorType, message));
        }
    }
}
