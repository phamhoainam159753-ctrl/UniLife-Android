package com.unilife.app.database;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.unilife.app.model.BaseSyncModel;

/**
 * Tiện ích nội bộ dùng chung cho các DAO để tránh lặp logic ánh xạ cột đồng bộ,
 * xóa mềm (BR-07) và hợp nhất dữ liệu Last-Write-Wins (BR-08).
 */
final class BaseDaoHelper {

    private BaseDaoHelper() {
    }

    static void putSyncColumns(ContentValues cv, BaseSyncModel model) {
        cv.put(UniLifeDbHelper.COL_SYNC_ID, model.getSyncId());
        cv.put(UniLifeDbHelper.COL_UPDATED_AT, model.getUpdatedAt());
        cv.put(UniLifeDbHelper.COL_IS_DELETED, model.getIsDeleted());
        cv.put(UniLifeDbHelper.COL_SYNC_STATUS, model.getSyncStatus());
    }

    static void readSyncColumns(Cursor c, BaseSyncModel model) {
        model.setId(c.getLong(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_ID)));
        model.setSyncId(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_SYNC_ID)));
        model.setUpdatedAt(c.getLong(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_UPDATED_AT)));
        model.setIsDeleted(c.getInt(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_IS_DELETED)));
        model.setSyncStatus(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_SYNC_STATUS)));
    }

    static int softDeleteById(SQLiteDatabase db, String tableName, long id) {
        ContentValues cv = new ContentValues();
        cv.put(UniLifeDbHelper.COL_IS_DELETED, 1);
        cv.put(UniLifeDbHelper.COL_UPDATED_AT, System.currentTimeMillis());
        cv.put(UniLifeDbHelper.COL_SYNC_STATUS, BaseSyncModel.SYNC_STATUS_PENDING);
        return db.update(tableName, cv, UniLifeDbHelper.COL_ID + " = ?",
                new String[]{String.valueOf(id)});
    }

    static int markSynced(SQLiteDatabase db, String tableName, String syncId) {
        ContentValues cv = new ContentValues();
        cv.put(UniLifeDbHelper.COL_SYNC_STATUS, BaseSyncModel.SYNC_STATUS_SYNCED);
        return db.update(tableName, cv, UniLifeDbHelper.COL_SYNC_ID + " = ?",
                new String[]{syncId});
    }

    /**
     * Trả về {@code updated_at} hiện tại của bản ghi theo {@code sync_id},
     * hoặc {@code -1L} nếu bản ghi chưa tồn tại trong SQLite.
     */
    static long getExistingUpdatedAt(SQLiteDatabase db, String tableName, String syncId) {
        try (Cursor c = db.query(tableName,
                new String[]{UniLifeDbHelper.COL_UPDATED_AT},
                UniLifeDbHelper.COL_SYNC_ID + " = ?",
                new String[]{syncId},
                null, null, null)) {
            if (c.moveToFirst()) {
                return c.getLong(0);
            }
            return -1L;
        }
    }

    /**
     * Đếm tổng số bản ghi đang ở trạng thái {@code PENDING} trên cả 5 bảng (SF-05).
     */
    static int countAllPending(SQLiteDatabase db) {
        String[] tables = {
                UniLifeDbHelper.TABLE_SCHEDULES,
                UniLifeDbHelper.TABLE_DEADLINES,
                UniLifeDbHelper.TABLE_GRADES,
                UniLifeDbHelper.TABLE_NOTES,
                UniLifeDbHelper.TABLE_NOTE_CHECKLISTS
        };
        int total = 0;
        for (String table : tables) {
            try (Cursor c = db.rawQuery(
                    "SELECT COUNT(*) FROM " + table + " WHERE " + UniLifeDbHelper.COL_SYNC_STATUS + " = ?",
                    new String[]{BaseSyncModel.SYNC_STATUS_PENDING})) {
                if (c.moveToFirst()) {
                    total += c.getInt(0);
                }
            }
        }
        return total;
    }

    static int countActiveRows(SQLiteDatabase db, String tableName) {
        try (Cursor c = db.rawQuery(
                "SELECT COUNT(*) FROM " + tableName + " WHERE " + UniLifeDbHelper.COL_IS_DELETED + " = 0",
                null)) {
            if (c.moveToFirst()) {
                return c.getInt(0);
            }
            return 0;
        }
    }

    static void markAllPending(SQLiteDatabase db) {
        String[] tables = {
                UniLifeDbHelper.TABLE_SCHEDULES,
                UniLifeDbHelper.TABLE_DEADLINES,
                UniLifeDbHelper.TABLE_GRADES,
                UniLifeDbHelper.TABLE_NOTES,
                UniLifeDbHelper.TABLE_NOTE_CHECKLISTS
        };
        ContentValues cv = new ContentValues();
        cv.put(UniLifeDbHelper.COL_SYNC_STATUS, BaseSyncModel.SYNC_STATUS_PENDING);
        db.beginTransaction();
        try {
            for (String table : tables) {
                db.update(table, cv, UniLifeDbHelper.COL_SYNC_STATUS + " != ?",
                        new String[]{BaseSyncModel.SYNC_STATUS_PENDING});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }
}
