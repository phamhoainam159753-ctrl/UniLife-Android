package com.unilife.app.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.unilife.app.model.BaseSyncModel;
import com.unilife.app.model.NoteChecklist;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * DAO thao tác với bảng {@code note_checklists} (Khối Checklist trong ghi chú — FR-06).
 */
public class NoteChecklistDao {

    private final UniLifeDbHelper dbHelper;

    public NoteChecklistDao(Context context) {
        this.dbHelper = UniLifeDbHelper.getInstance(context);
    }

    public long insert(NoteChecklist item) {
        item.prepareForInsert();
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return db.insert(UniLifeDbHelper.TABLE_NOTE_CHECKLISTS, null, toContentValues(item));
    }

    public int updateChecked(long id, boolean isChecked) {
        ContentValues cv = new ContentValues();
        cv.put(UniLifeDbHelper.COL_IS_CHECKED, isChecked ? 1 : 0);
        cv.put(UniLifeDbHelper.COL_UPDATED_AT, System.currentTimeMillis());
        cv.put(UniLifeDbHelper.COL_SYNC_STATUS, BaseSyncModel.SYNC_STATUS_PENDING);
        return dbHelper.getWritableDatabase().update(
                UniLifeDbHelper.TABLE_NOTE_CHECKLISTS,
                cv,
                UniLifeDbHelper.COL_ID + " = ?",
                new String[]{String.valueOf(id)});
    }

    public int softDelete(long id) {
        return BaseDaoHelper.softDeleteById(
                dbHelper.getWritableDatabase(), UniLifeDbHelper.TABLE_NOTE_CHECKLISTS, id);
    }

    public List<NoteChecklist> getByNoteSyncId(String noteSyncId) {
        List<NoteChecklist> result = new ArrayList<>();
        if (noteSyncId == null || noteSyncId.trim().isEmpty()) {
            return result;
        }
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_NOTE_CHECKLISTS,
                null,
                UniLifeDbHelper.COL_IS_DELETED + " = 0 AND " + UniLifeDbHelper.COL_NOTE_SYNC_ID + " = ?",
                new String[]{noteSyncId},
                null,
                null,
                UniLifeDbHelper.COL_SORT_ORDER + " ASC, " + UniLifeDbHelper.COL_ID + " ASC")) {
            while (c.moveToNext()) {
                result.add(fromCursor(c));
            }
        }
        return result;
    }

    /**
     * Lấy bản đồ tiến độ checklist cho toàn bộ ghi chú: {@code noteSyncId -> [checkedCount, totalCount]}
     * phục vụ hiển thị nhanh tóm tắt (ví dụ: "2/4 việc xong") trên MH-05 (FR-06.3).
     */
    public Map<String, int[]> getProgressMap() {
        Map<String, int[]> progressMap = new HashMap<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT " + UniLifeDbHelper.COL_NOTE_SYNC_ID + ", "
                        + "SUM(CASE WHEN " + UniLifeDbHelper.COL_IS_CHECKED + " = 1 THEN 1 ELSE 0 END), "
                        + "COUNT(*) "
                        + "FROM " + UniLifeDbHelper.TABLE_NOTE_CHECKLISTS + " "
                        + "WHERE " + UniLifeDbHelper.COL_IS_DELETED + " = 0 "
                        + "GROUP BY " + UniLifeDbHelper.COL_NOTE_SYNC_ID,
                null)) {
            while (c.moveToNext()) {
                String noteSyncId = c.getString(0);
                int checkedCount = c.getInt(1);
                int totalCount = c.getInt(2);
                progressMap.put(noteSyncId, new int[]{checkedCount, totalCount});
            }
        }
        return progressMap;
    }

    public List<NoteChecklist> getPendingRecords() {
        List<NoteChecklist> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_NOTE_CHECKLISTS,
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
                dbHelper.getWritableDatabase(), UniLifeDbHelper.TABLE_NOTE_CHECKLISTS, syncId);
    }

    public void upsertAllFromSync(List<NoteChecklist> remoteList) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            upsertAllFromSync(db, remoteList);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void upsertAllFromSync(SQLiteDatabase db, List<NoteChecklist> remoteList) {
        for (NoteChecklist item : remoteList) {
            long localUpdatedAt = BaseDaoHelper.getExistingUpdatedAt(
                    db, UniLifeDbHelper.TABLE_NOTE_CHECKLISTS, item.getSyncId());
            if (localUpdatedAt == -1L) {
                item.setSyncStatus(BaseSyncModel.SYNC_STATUS_SYNCED);
                db.insert(UniLifeDbHelper.TABLE_NOTE_CHECKLISTS, null, toContentValues(item));
            } else if (item.getUpdatedAt() > localUpdatedAt) {
                item.setSyncStatus(BaseSyncModel.SYNC_STATUS_SYNCED);
                db.update(UniLifeDbHelper.TABLE_NOTE_CHECKLISTS, toContentValues(item),
                        UniLifeDbHelper.COL_SYNC_ID + " = ?",
                        new String[]{item.getSyncId()});
            }
        }
    }

    private ContentValues toContentValues(NoteChecklist item) {
        ContentValues cv = new ContentValues();
        BaseDaoHelper.putSyncColumns(cv, item);
        cv.put(UniLifeDbHelper.COL_NOTE_SYNC_ID, item.getNoteSyncId());
        cv.put(UniLifeDbHelper.COL_ITEM_TEXT, item.getItemText());
        cv.put(UniLifeDbHelper.COL_IS_CHECKED, item.getIsChecked());
        cv.put(UniLifeDbHelper.COL_SORT_ORDER, item.getSortOrder());
        return cv;
    }

    private NoteChecklist fromCursor(Cursor c) {
        NoteChecklist item = new NoteChecklist();
        BaseDaoHelper.readSyncColumns(c, item);
        item.setNoteSyncId(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_NOTE_SYNC_ID)));
        item.setItemText(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_ITEM_TEXT)));
        item.setIsChecked(c.getInt(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_IS_CHECKED)));
        item.setSortOrder(c.getInt(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_SORT_ORDER)));
        return item;
    }
}
