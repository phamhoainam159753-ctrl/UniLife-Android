package com.unilife.app.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.unilife.app.model.BaseSyncModel;
import com.unilife.app.model.Grade;

import java.util.ArrayList;
import java.util.List;

/**
 * DAO thao tác với bảng {@code grades} (Tính điểm và theo dõi GPA — FR-04).
 */
public class GradeDao {

    private final UniLifeDbHelper dbHelper;

    public GradeDao(Context context) {
        this.dbHelper = UniLifeDbHelper.getInstance(context);
    }

    public long insert(Grade grade) {
        grade.prepareForInsert();
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return db.insert(UniLifeDbHelper.TABLE_GRADES, null, toContentValues(grade));
    }

    public int update(Grade grade) {
        grade.prepareForUpdate();
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return db.update(UniLifeDbHelper.TABLE_GRADES,
                toContentValues(grade),
                UniLifeDbHelper.COL_ID + " = ?",
                new String[]{String.valueOf(grade.getId())});
    }

    public int softDelete(long id) {
        return BaseDaoHelper.softDeleteById(
                dbHelper.getWritableDatabase(), UniLifeDbHelper.TABLE_GRADES, id);
    }

    /**
     * Lấy danh sách điểm môn học theo học kỳ (truyền null hoặc rỗng để lấy tất cả học kỳ — FR-04.3).
     */
    public List<Grade> getBySemester(String semester) {
        List<Grade> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String selection = UniLifeDbHelper.COL_IS_DELETED + " = 0";
        String[] args = null;
        if (semester != null && !semester.trim().isEmpty()) {
            selection += " AND " + UniLifeDbHelper.COL_SEMESTER + " = ?";
            args = new String[]{semester.trim()};
        }
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_GRADES,
                null,
                selection,
                args,
                null,
                null,
                UniLifeDbHelper.COL_UPDATED_AT + " DESC")) {
            while (c.moveToNext()) {
                result.add(fromCursor(c));
            }
        }
        return result;
    }

    /**
     * Lấy danh sách tên các học kỳ hiện có trong bảng {@code grades} cho Spinner lọc học kỳ.
     */
    public List<String> getDistinctSemesters() {
        List<String> semesters = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT DISTINCT " + UniLifeDbHelper.COL_SEMESTER
                        + " FROM " + UniLifeDbHelper.TABLE_GRADES
                        + " WHERE " + UniLifeDbHelper.COL_IS_DELETED + " = 0"
                        + " AND TRIM(" + UniLifeDbHelper.COL_SEMESTER + ") != ''"
                        + " ORDER BY " + UniLifeDbHelper.COL_SEMESTER + " ASC",
                null)) {
            while (c.moveToNext()) {
                semesters.add(c.getString(0));
            }
        }
        return semesters;
    }

    public List<Grade> getPendingRecords() {
        List<Grade> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_GRADES,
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

    public int markSynced(String syncId) {
        return BaseDaoHelper.markSynced(
                dbHelper.getWritableDatabase(), UniLifeDbHelper.TABLE_GRADES, syncId);
    }

    public void upsertAllFromSync(List<Grade> remoteList) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            upsertAllFromSync(db, remoteList);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void upsertAllFromSync(SQLiteDatabase db, List<Grade> remoteList) {
        for (Grade item : remoteList) {
            long localUpdatedAt = BaseDaoHelper.getExistingUpdatedAt(
                    db, UniLifeDbHelper.TABLE_GRADES, item.getSyncId());
            if (localUpdatedAt == -1L) {
                item.setSyncStatus(BaseSyncModel.SYNC_STATUS_SYNCED);
                db.insert(UniLifeDbHelper.TABLE_GRADES, null, toContentValues(item));
            } else if (item.getUpdatedAt() > localUpdatedAt) {
                item.setSyncStatus(BaseSyncModel.SYNC_STATUS_SYNCED);
                db.update(UniLifeDbHelper.TABLE_GRADES, toContentValues(item),
                        UniLifeDbHelper.COL_SYNC_ID + " = ?",
                        new String[]{item.getSyncId()});
            }
        }
    }

    private ContentValues toContentValues(Grade g) {
        ContentValues cv = new ContentValues();
        BaseDaoHelper.putSyncColumns(cv, g);
        cv.put(UniLifeDbHelper.COL_SUBJECT_NAME, g.getSubjectName());
        cv.put(UniLifeDbHelper.COL_CREDITS, g.getCredits());
        cv.put(UniLifeDbHelper.COL_SCORE_10, g.getScore10());
        cv.put(UniLifeDbHelper.COL_SEMESTER, g.getSemester());
        return cv;
    }

    private Grade fromCursor(Cursor c) {
        Grade g = new Grade();
        BaseDaoHelper.readSyncColumns(c, g);
        g.setSubjectName(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_SUBJECT_NAME)));
        g.setCredits(c.getInt(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_CREDITS)));
        g.setScore10(c.getDouble(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_SCORE_10)));
        g.setSemester(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_SEMESTER)));
        return g;
    }
}
