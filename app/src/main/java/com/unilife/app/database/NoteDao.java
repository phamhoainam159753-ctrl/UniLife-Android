package com.unilife.app.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.unilife.app.model.BaseSyncModel;
import com.unilife.app.model.Note;

import java.util.ArrayList;
import java.util.List;

/**
 * DAO thao tác với bảng {@code notes} (Ghi chú phong cách Notion — FR-05, BR-06, NFR-07).
 */
public class NoteDao {

    private static final String ORDER_BY_PIN_AND_TIME =
            UniLifeDbHelper.COL_IS_PINNED + " DESC, " + UniLifeDbHelper.COL_UPDATED_AT + " DESC";

    private final UniLifeDbHelper dbHelper;

    public NoteDao(Context context) {
        this.dbHelper = UniLifeDbHelper.getInstance(context);
    }

    public long insert(Note note) {
        note.prepareForInsert();
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return db.insert(UniLifeDbHelper.TABLE_NOTES, null, toContentValues(note));
    }

    public int update(Note note) {
        note.prepareForUpdate();
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return db.update(UniLifeDbHelper.TABLE_NOTES,
                toContentValues(note),
                UniLifeDbHelper.COL_ID + " = ?",
                new String[]{String.valueOf(note.getId())});
    }

    public Note getById(long id) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_NOTES,
                null,
                UniLifeDbHelper.COL_IS_DELETED + " = 0 AND " + UniLifeDbHelper.COL_ID + " = ?",
                new String[]{String.valueOf(id)},
                null, null, null)) {
            if (c.moveToFirst()) {
                return fromCursor(c);
            }
            return null;
        }
    }

    /**
     * Xóa mềm ghi chú và toàn bộ mục checklist trực thuộc trong cùng một giao dịch (FR-05.4).
     */
    public void softDeleteWithChecklists(long noteId, String noteSyncId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            BaseDaoHelper.softDeleteById(db, UniLifeDbHelper.TABLE_NOTES, noteId);
            if (noteSyncId != null && !noteSyncId.trim().isEmpty()) {
                ContentValues cv = new ContentValues();
                cv.put(UniLifeDbHelper.COL_IS_DELETED, 1);
                cv.put(UniLifeDbHelper.COL_UPDATED_AT, System.currentTimeMillis());
                cv.put(UniLifeDbHelper.COL_SYNC_STATUS, BaseSyncModel.SYNC_STATUS_PENDING);
                db.update(UniLifeDbHelper.TABLE_NOTE_CHECKLISTS,
                        cv,
                        UniLifeDbHelper.COL_NOTE_SYNC_ID + " = ? AND " + UniLifeDbHelper.COL_IS_DELETED + " = 0",
                        new String[]{noteSyncId});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Tìm kiếm ghi chú theo tiêu đề, nội dung hoặc thẻ môn học (không phân biệt hoa thường — FR-05.3, NFR-07).
     */
    public List<Note> search(String keyword) {
        List<Note> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String selection = UniLifeDbHelper.COL_IS_DELETED + " = 0";
        String[] args = null;

        if (keyword != null && !keyword.trim().isEmpty()) {
            String likePattern = "%" + keyword.trim().toLowerCase() + "%";
            selection += " AND (LOWER(COALESCE(" + UniLifeDbHelper.COL_TITLE + ", '')) LIKE ?"
                    + " OR LOWER(COALESCE(" + UniLifeDbHelper.COL_CONTENT + ", '')) LIKE ?"
                    + " OR LOWER(COALESCE(" + UniLifeDbHelper.COL_SUBJECT_TAG + ", '')) LIKE ?)";
            args = new String[]{likePattern, likePattern, likePattern};
        }

        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_NOTES,
                null,
                selection,
                args,
                null,
                null,
                ORDER_BY_PIN_AND_TIME)) {
            while (c.moveToNext()) {
                result.add(fromCursor(c));
            }
        }
        return result;
    }

    /**
     * Lấy danh sách ghi chú đã ghim để hiển thị trên Trang chủ (FR-01.2).
     */
    public List<Note> getPinnedNotes() {
        List<Note> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_NOTES,
                null,
                UniLifeDbHelper.COL_IS_DELETED + " = 0 AND " + UniLifeDbHelper.COL_IS_PINNED + " = 1",
                null,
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
     * Lấy các ghi chú gắn với một môn học (Subject Hub — FR-07.2).
     */
    public List<Note> getBySubjectTag(String subjectName) {
        List<Note> result = new ArrayList<>();
        if (subjectName == null || subjectName.trim().isEmpty()) {
            return result;
        }
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_NOTES,
                null,
                UniLifeDbHelper.COL_IS_DELETED + " = 0 AND LOWER("
                        + UniLifeDbHelper.COL_SUBJECT_TAG + ") = LOWER(?)",
                new String[]{subjectName.trim()},
                null,
                null,
                ORDER_BY_PIN_AND_TIME)) {
            while (c.moveToNext()) {
                result.add(fromCursor(c));
            }
        }
        return result;
    }

    public List<Note> getPendingRecords() {
        List<Note> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_NOTES,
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
                dbHelper.getWritableDatabase(), UniLifeDbHelper.TABLE_NOTES, syncId);
    }

    public int countAllPendingChanges() {
        return BaseDaoHelper.countAllPending(dbHelper.getReadableDatabase());
    }

    public int[] countActiveSummary() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        return new int[]{
                BaseDaoHelper.countActiveRows(db, UniLifeDbHelper.TABLE_SCHEDULES),
                BaseDaoHelper.countActiveRows(db, UniLifeDbHelper.TABLE_DEADLINES),
                BaseDaoHelper.countActiveRows(db, UniLifeDbHelper.TABLE_GRADES),
                BaseDaoHelper.countActiveRows(db, UniLifeDbHelper.TABLE_NOTES)
        };
    }

    public void markAllRecordsPending() {
        BaseDaoHelper.markAllPending(dbHelper.getWritableDatabase());
    }

    public void upsertAllFromSync(List<Note> remoteList) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            upsertAllFromSync(db, remoteList);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void upsertAllFromSync(SQLiteDatabase db, List<Note> remoteList) {
        for (Note item : remoteList) {
            long localUpdatedAt = BaseDaoHelper.getExistingUpdatedAt(
                    db, UniLifeDbHelper.TABLE_NOTES, item.getSyncId());
            if (localUpdatedAt == -1L) {
                item.setSyncStatus(BaseSyncModel.SYNC_STATUS_SYNCED);
                db.insert(UniLifeDbHelper.TABLE_NOTES, null, toContentValues(item));
            } else if (item.getUpdatedAt() > localUpdatedAt) {
                item.setSyncStatus(BaseSyncModel.SYNC_STATUS_SYNCED);
                db.update(UniLifeDbHelper.TABLE_NOTES, toContentValues(item),
                        UniLifeDbHelper.COL_SYNC_ID + " = ?",
                        new String[]{item.getSyncId()});
            }
        }
    }

    private ContentValues toContentValues(Note n) {
        ContentValues cv = new ContentValues();
        BaseDaoHelper.putSyncColumns(cv, n);
        cv.put(UniLifeDbHelper.COL_TITLE, n.getTitle());
        cv.put(UniLifeDbHelper.COL_CONTENT, n.getContent());
        cv.put(UniLifeDbHelper.COL_SUBJECT_TAG, n.getSubjectTag());
        cv.put(UniLifeDbHelper.COL_COLOR_HEX, n.getColorHex());
        cv.put(UniLifeDbHelper.COL_IS_PINNED, n.getIsPinned());
        cv.put(UniLifeDbHelper.COL_TEMPLATE_TYPE, n.getTemplateType());
        return cv;
    }

    private Note fromCursor(Cursor c) {
        Note n = new Note();
        BaseDaoHelper.readSyncColumns(c, n);
        n.setTitle(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_TITLE)));
        n.setContent(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_CONTENT)));
        n.setSubjectTag(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_SUBJECT_TAG)));
        n.setColorHex(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_COLOR_HEX)));
        n.setIsPinned(c.getInt(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_IS_PINNED)));
        n.setTemplateType(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_TEMPLATE_TYPE)));
        return n;
    }
}
