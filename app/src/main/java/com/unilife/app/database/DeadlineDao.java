package com.unilife.app.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.unilife.app.model.BaseSyncModel;
import com.unilife.app.model.Deadline;

import java.util.ArrayList;
import java.util.List;

/**
 * DAO thao tác với bảng {@code deadlines} (Quản lý bài tập / hạn nộp — FR-03, BR-04, FR-07).
 */
public class DeadlineDao {

    private final UniLifeDbHelper dbHelper;

    public DeadlineDao(Context context) {
        this.dbHelper = UniLifeDbHelper.getInstance(context);
    }

    public long insert(Deadline deadline) {
        deadline.prepareForInsert();
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return db.insert(UniLifeDbHelper.TABLE_DEADLINES, null, toContentValues(deadline));
    }

    public int update(Deadline deadline) {
        deadline.prepareForUpdate();
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return db.update(UniLifeDbHelper.TABLE_DEADLINES,
                toContentValues(deadline),
                UniLifeDbHelper.COL_ID + " = ?",
                new String[]{String.valueOf(deadline.getId())});
    }

    public int updateStatus(long id, String newStatus) {
        ContentValues cv = new ContentValues();
        cv.put(UniLifeDbHelper.COL_STATUS, newStatus);
        cv.put(UniLifeDbHelper.COL_UPDATED_AT, System.currentTimeMillis());
        cv.put(UniLifeDbHelper.COL_SYNC_STATUS, BaseSyncModel.SYNC_STATUS_PENDING);
        return dbHelper.getWritableDatabase().update(
                UniLifeDbHelper.TABLE_DEADLINES,
                cv,
                UniLifeDbHelper.COL_ID + " = ?",
                new String[]{String.valueOf(id)});
    }

    public int softDelete(long id) {
        return BaseDaoHelper.softDeleteById(
                dbHelper.getWritableDatabase(), UniLifeDbHelper.TABLE_DEADLINES, id);
    }

    /**
     * Lấy một bài tập còn hoạt động theo ID cục bộ (dùng cho AlarmReceiver).
     */
    public Deadline getById(long id) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_DEADLINES,
                null,
                UniLifeDbHelper.COL_IS_DELETED + " = 0 AND " + UniLifeDbHelper.COL_ID + " = ?",
                new String[]{String.valueOf(id)},
                null, null, null, "1")) {
            if (c.moveToFirst()) {
                return fromCursor(c);
            }
        }
        return null;
    }

    /**
     * Lấy toàn bộ bài tập chưa hoàn thành để đặt lại lịch nhắc nhở.
     */
    public List<Deadline> getAllActivePending() {
        List<Deadline> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_DEADLINES,
                null,
                UniLifeDbHelper.COL_IS_DELETED + " = 0 AND " + UniLifeDbHelper.COL_STATUS + " != ?",
                new String[]{Deadline.STATUS_DONE},
                null,
                null,
                UniLifeDbHelper.COL_DUE_DATE + " ASC")) {
            while (c.moveToNext()) {
                result.add(fromCursor(c));
            }
        }
        return result;
    }

    /**
     * Lấy danh sách bài tập chưa hoàn thành có hạn nộp hôm nay hoặc quá hạn cho Báo cáo đầu ngày.
     */
    public List<Deadline> getDueOrOverdue(String todayIso) {
        List<Deadline> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_DEADLINES,
                null,
                UniLifeDbHelper.COL_IS_DELETED + " = 0 AND "
                        + UniLifeDbHelper.COL_STATUS + " != ? AND "
                        + UniLifeDbHelper.COL_DUE_DATE + " <= ?",
                new String[]{Deadline.STATUS_DONE, todayIso},
                null,
                null,
                UniLifeDbHelper.COL_DUE_DATE + " ASC")) {
            while (c.moveToNext()) {
                result.add(fromCursor(c));
            }
        }
        return result;
    }

    /**
     * Lấy tối đa 3 bài tập chưa hoàn thành có hạn nộp gần nhất cho Trang chủ (BR-04).
     */
    public List<Deadline> getUpcomingDeadlines(int limit) {
        List<Deadline> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_DEADLINES,
                null,
                UniLifeDbHelper.COL_IS_DELETED + " = 0 AND " + UniLifeDbHelper.COL_STATUS + " != ?",
                new String[]{Deadline.STATUS_DONE},
                null,
                null,
                UniLifeDbHelper.COL_DUE_DATE + " ASC",
                String.valueOf(limit))) {
            while (c.moveToNext()) {
                result.add(fromCursor(c));
            }
        }
        return result;
    }

    /**
     * Lọc danh sách bài tập theo trạng thái, mức độ ưu tiên và môn học (FR-03.2).
     * Tham số null hoặc rỗng được hiểu là không lọc tiêu chí đó.
     */
    public List<Deadline> filter(String status, String priority, String subjectName) {
        StringBuilder selection = new StringBuilder(UniLifeDbHelper.COL_IS_DELETED + " = 0");
        List<String> args = new ArrayList<>();

        if (status != null && !status.trim().isEmpty()) {
            selection.append(" AND ").append(UniLifeDbHelper.COL_STATUS).append(" = ?");
            args.add(status);
        }
        if (priority != null && !priority.trim().isEmpty()) {
            selection.append(" AND ").append(UniLifeDbHelper.COL_PRIORITY).append(" = ?");
            args.add(priority);
        }
        if (subjectName != null && !subjectName.trim().isEmpty()) {
            selection.append(" AND LOWER(").append(UniLifeDbHelper.COL_SUBJECT_NAME).append(") = LOWER(?)");
            args.add(subjectName.trim());
        }

        List<Deadline> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_DEADLINES,
                null,
                selection.toString(),
                args.toArray(new String[0]),
                null,
                null,
                UniLifeDbHelper.COL_DUE_DATE + " ASC")) {
            while (c.moveToNext()) {
                result.add(fromCursor(c));
            }
        }
        return result;
    }

    /**
     * Lấy danh sách bài tập chưa hoàn thành của một môn học (Subject Hub — FR-07.2).
     */
    public List<Deadline> getPendingBySubject(String subjectName) {
        List<Deadline> result = new ArrayList<>();
        if (subjectName == null || subjectName.trim().isEmpty()) {
            return result;
        }
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_DEADLINES,
                null,
                UniLifeDbHelper.COL_IS_DELETED + " = 0 AND "
                        + UniLifeDbHelper.COL_STATUS + " != ? AND LOWER("
                        + UniLifeDbHelper.COL_SUBJECT_NAME + ") = LOWER(?)",
                new String[]{Deadline.STATUS_DONE, subjectName.trim()},
                null,
                null,
                UniLifeDbHelper.COL_DUE_DATE + " ASC")) {
            while (c.moveToNext()) {
                result.add(fromCursor(c));
            }
        }
        return result;
    }

    public List<Deadline> getPendingRecords() {
        List<Deadline> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_DEADLINES,
                null,
                UniLifeDbHelper.COL_SYNC_STATUS + " = ?",
                new String[]{BaseSyncModel.SYNC_STATUS_PENDING},
                null, null, null)) {
            while (c.moveToNext()) {
                result.add(fromCursor(c));
            }
        }
        return result;
    }

    /**
     * Lấy danh sách tên môn học không trùng từ các bài tập đang hoạt động (hỗ trợ lọc môn FR-03.2).
     */
    public List<String> getDistinctSubjectNames() {
        List<String> subjects = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT DISTINCT TRIM(" + UniLifeDbHelper.COL_SUBJECT_NAME + ")"
                        + " FROM " + UniLifeDbHelper.TABLE_DEADLINES
                        + " WHERE " + UniLifeDbHelper.COL_IS_DELETED + " = 0"
                        + " AND " + UniLifeDbHelper.COL_SUBJECT_NAME + " IS NOT NULL"
                        + " AND TRIM(" + UniLifeDbHelper.COL_SUBJECT_NAME + ") != ''"
                        + " ORDER BY " + UniLifeDbHelper.COL_SUBJECT_NAME + " COLLATE NOCASE ASC",
                null)) {
            while (c.moveToNext()) {
                subjects.add(c.getString(0));
            }
        }
        return subjects;
    }

    public int markSynced(String syncId) {
        return BaseDaoHelper.markSynced(
                dbHelper.getWritableDatabase(), UniLifeDbHelper.TABLE_DEADLINES, syncId);
    }

    public void upsertAllFromSync(List<Deadline> remoteList) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            upsertAllFromSync(db, remoteList);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void upsertAllFromSync(SQLiteDatabase db, List<Deadline> remoteList) {
        for (Deadline item : remoteList) {
            long localUpdatedAt = BaseDaoHelper.getExistingUpdatedAt(
                    db, UniLifeDbHelper.TABLE_DEADLINES, item.getSyncId());
            if (localUpdatedAt == -1L) {
                item.setSyncStatus(BaseSyncModel.SYNC_STATUS_SYNCED);
                db.insert(UniLifeDbHelper.TABLE_DEADLINES, null, toContentValues(item));
            } else if (item.getUpdatedAt() > localUpdatedAt) {
                item.setSyncStatus(BaseSyncModel.SYNC_STATUS_SYNCED);
                db.update(UniLifeDbHelper.TABLE_DEADLINES, toContentValues(item),
                        UniLifeDbHelper.COL_SYNC_ID + " = ?",
                        new String[]{item.getSyncId()});
            }
        }
    }

    private ContentValues toContentValues(Deadline d) {
        ContentValues cv = new ContentValues();
        BaseDaoHelper.putSyncColumns(cv, d);
        cv.put(UniLifeDbHelper.COL_TITLE, d.getTitle());
        cv.put(UniLifeDbHelper.COL_SUBJECT_NAME, d.getSubjectName());
        cv.put(UniLifeDbHelper.COL_DUE_DATE, d.getDueDate());
        cv.put(UniLifeDbHelper.COL_PRIORITY, d.getPriority());
        cv.put(UniLifeDbHelper.COL_STATUS, d.getStatus());
        cv.put(UniLifeDbHelper.COL_DESCRIPTION, d.getDescription());
        return cv;
    }

    private Deadline fromCursor(Cursor c) {
        Deadline d = new Deadline();
        BaseDaoHelper.readSyncColumns(c, d);
        d.setTitle(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_TITLE)));
        d.setSubjectName(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_SUBJECT_NAME)));
        d.setDueDate(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_DUE_DATE)));
        d.setPriority(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_PRIORITY)));
        d.setStatus(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_STATUS)));
        d.setDescription(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_DESCRIPTION)));
        return d;
    }
}
