package com.unilife.app.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.unilife.app.model.BaseSyncModel;
import com.unilife.app.model.Schedule;

import java.util.ArrayList;
import java.util.List;

/**
 * DAO thao tác với bảng {@code schedules} (Lịch học theo tuần — FR-02, BR-03, BR-05, FR-07).
 */
public class ScheduleDao {

    private final UniLifeDbHelper dbHelper;

    public ScheduleDao(Context context) {
        this.dbHelper = UniLifeDbHelper.getInstance(context);
    }

    public long insert(Schedule schedule) {
        schedule.prepareForInsert();
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return db.insert(UniLifeDbHelper.TABLE_SCHEDULES, null, toContentValues(schedule));
    }

    public int update(Schedule schedule) {
        schedule.prepareForUpdate();
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return db.update(UniLifeDbHelper.TABLE_SCHEDULES,
                toContentValues(schedule),
                UniLifeDbHelper.COL_ID + " = ?",
                new String[]{String.valueOf(schedule.getId())});
    }

    public int softDelete(long id) {
        return BaseDaoHelper.softDeleteById(
                dbHelper.getWritableDatabase(), UniLifeDbHelper.TABLE_SCHEDULES, id);
    }

    /**
     * Lấy một môn học còn hoạt động theo ID cục bộ (dùng cho AlarmReceiver).
     */
    public Schedule getById(long id) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_SCHEDULES,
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
     * Lấy toàn bộ lịch học đang hoạt động để lập lịch nhắc nhở khi khởi động lại máy.
     */
    public List<Schedule> getAllActive() {
        List<Schedule> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_SCHEDULES,
                null,
                UniLifeDbHelper.COL_IS_DELETED + " = 0",
                null,
                null,
                null,
                UniLifeDbHelper.COL_DAY_OF_WEEK + " ASC, " + UniLifeDbHelper.COL_START_TIME + " ASC")) {
            while (c.moveToNext()) {
                result.add(fromCursor(c));
            }
        }
        return result;
    }

    /**
     * Lấy danh sách môn học theo thứ trong tuần (2..8), sắp xếp giờ bắt đầu tăng dần (FR-02.1).
     */
    public List<Schedule> getByDayOfWeek(int dayOfWeek) {
        List<Schedule> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_SCHEDULES,
                null,
                UniLifeDbHelper.COL_IS_DELETED + " = 0 AND " + UniLifeDbHelper.COL_DAY_OF_WEEK + " = ?",
                new String[]{String.valueOf(dayOfWeek)},
                null,
                null,
                UniLifeDbHelper.COL_START_TIME + " ASC")) {
            while (c.moveToNext()) {
                result.add(fromCursor(c));
            }
        }
        return result;
    }

    /**
     * Tìm tiết học tiếp theo theo quy tắc BR-03:
     * ưu tiên môn hôm nay có {@code start_time > currentTime}, nếu hết tiết thì duyệt vòng tròn sang các thứ tiếp theo.
     */
    public Schedule getNextSchedule(int todayDayOfWeek, String currentTimeHHmm) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();

        // 1. Kiểm tra các tiết còn lại trong ngày hôm nay
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_SCHEDULES,
                null,
                UniLifeDbHelper.COL_IS_DELETED + " = 0 AND "
                        + UniLifeDbHelper.COL_DAY_OF_WEEK + " = ? AND "
                        + UniLifeDbHelper.COL_START_TIME + " > ?",
                new String[]{String.valueOf(todayDayOfWeek), currentTimeHHmm},
                null,
                null,
                UniLifeDbHelper.COL_START_TIME + " ASC",
                "1")) {
            if (c.moveToFirst()) {
                return fromCursor(c);
            }
        }

        // 2. Duyệt vòng tròn 6 ngày còn lại (tối đa 7 ngày kể cả quay lại chính thứ hôm nay ở tuần sau)
        for (int offset = 1; offset <= 7; offset++) {
            int nextDay = ((todayDayOfWeek - 2 + offset) % 7) + 2;
            try (Cursor c = db.query(
                    UniLifeDbHelper.TABLE_SCHEDULES,
                    null,
                    UniLifeDbHelper.COL_IS_DELETED + " = 0 AND " + UniLifeDbHelper.COL_DAY_OF_WEEK + " = ?",
                    new String[]{String.valueOf(nextDay)},
                    null,
                    null,
                    UniLifeDbHelper.COL_START_TIME + " ASC",
                    "1")) {
                if (c.moveToFirst()) {
                    return fromCursor(c);
                }
            }
        }
        return null;
    }

    /**
     * Lấy danh sách tên môn học không trùng để gợi ý khi tạo Deadline / Ghi chú (FR-07.1).
     */
    public List<String> getDistinctSubjectNames() {
        List<String> subjects = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT DISTINCT " + UniLifeDbHelper.COL_SUBJECT_NAME
                        + " FROM " + UniLifeDbHelper.TABLE_SCHEDULES
                        + " WHERE " + UniLifeDbHelper.COL_IS_DELETED + " = 0"
                        + " AND TRIM(" + UniLifeDbHelper.COL_SUBJECT_NAME + ") != ''"
                        + " ORDER BY " + UniLifeDbHelper.COL_SUBJECT_NAME + " ASC",
                null)) {
            while (c.moveToNext()) {
                subjects.add(c.getString(0));
            }
        }
        return subjects;
    }

    public List<Schedule> getPendingRecords() {
        List<Schedule> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.query(
                UniLifeDbHelper.TABLE_SCHEDULES,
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
                dbHelper.getWritableDatabase(), UniLifeDbHelper.TABLE_SCHEDULES, syncId);
    }

    /**
     * Hợp nhất hàng loạt bản ghi từ đám mây trong một transaction (NFR-05, BR-08 Last-Write-Wins).
     */
    public void upsertAllFromSync(List<Schedule> remoteList) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            upsertAllFromSync(db, remoteList);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Hợp nhất bản ghi vào transaction SQLite do caller quản lý (dùng cho Pull nguyên tử 5 bảng - NFR-05).
     */
    public void upsertAllFromSync(SQLiteDatabase db, List<Schedule> remoteList) {
        for (Schedule item : remoteList) {
            long localUpdatedAt = BaseDaoHelper.getExistingUpdatedAt(
                    db, UniLifeDbHelper.TABLE_SCHEDULES, item.getSyncId());
            if (localUpdatedAt == -1L) {
                item.setSyncStatus(BaseSyncModel.SYNC_STATUS_SYNCED);
                db.insert(UniLifeDbHelper.TABLE_SCHEDULES, null, toContentValues(item));
            } else if (item.getUpdatedAt() > localUpdatedAt) {
                item.setSyncStatus(BaseSyncModel.SYNC_STATUS_SYNCED);
                db.update(UniLifeDbHelper.TABLE_SCHEDULES, toContentValues(item),
                        UniLifeDbHelper.COL_SYNC_ID + " = ?",
                        new String[]{item.getSyncId()});
            }
        }
    }

    private ContentValues toContentValues(Schedule s) {
        ContentValues cv = new ContentValues();
        BaseDaoHelper.putSyncColumns(cv, s);
        cv.put(UniLifeDbHelper.COL_SUBJECT_NAME, s.getSubjectName());
        cv.put(UniLifeDbHelper.COL_DAY_OF_WEEK, s.getDayOfWeek());
        cv.put(UniLifeDbHelper.COL_START_TIME, s.getStartTime());
        cv.put(UniLifeDbHelper.COL_END_TIME, s.getEndTime());
        cv.put(UniLifeDbHelper.COL_ROOM, s.getRoom());
        cv.put(UniLifeDbHelper.COL_LECTURER, s.getLecturer());
        cv.put(UniLifeDbHelper.COL_COLOR_HEX, s.getColorHex());
        return cv;
    }

    private Schedule fromCursor(Cursor c) {
        Schedule s = new Schedule();
        BaseDaoHelper.readSyncColumns(c, s);
        s.setSubjectName(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_SUBJECT_NAME)));
        s.setDayOfWeek(c.getInt(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_DAY_OF_WEEK)));
        s.setStartTime(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_START_TIME)));
        s.setEndTime(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_END_TIME)));
        s.setRoom(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_ROOM)));
        s.setLecturer(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_LECTURER)));
        s.setColorHex(c.getString(c.getColumnIndexOrThrow(UniLifeDbHelper.COL_COLOR_HEX)));
        return s;
    }
}
