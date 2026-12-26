package com.unilife.app.sync;

import com.unilife.app.model.BaseSyncModel;
import com.unilife.app.model.Deadline;
import com.unilife.app.model.Grade;
import com.unilife.app.model.Note;
import com.unilife.app.model.NoteChecklist;
import com.unilife.app.model.Schedule;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Unit test kiểm chứng ánh xạ 5 bảng sang Cloud Firestore và ngược lại (FR-08, BR-07, NFR-08).
 */
public class SyncMapperTest {

    @Test
    public void schedule_roundTripAndAllowedFieldsMatchFirestoreRules() {
        Schedule s = new Schedule("Lập trình Android", 6, "09:00", "11:00",
                "Phòng 606", "Nguyễn Văn A", "#5B4BDB");
        s.setSyncId("sched-uuid-123");
        s.setUpdatedAt(1765000000000L);
        s.setIsDeleted(0);

        Map<String, Object> map = SyncMapper.toFirestoreMap(s);
        Set<String> allowed = new HashSet<>(Arrays.asList(
                "syncId", "updatedAt", "isDeleted", "syncStatus",
                "subjectName", "dayOfWeek", "startTime", "endTime",
                "room", "lecturer", "colorHex"
        ));
        assertTrue(allowed.containsAll(map.keySet()));
        assertEquals(BaseSyncModel.SYNC_STATUS_SYNCED, map.get("syncStatus"));

        Schedule restored = SyncMapper.scheduleFromMap("sched-uuid-123", map);
        assertNotNull(restored);
        assertEquals("sched-uuid-123", restored.getSyncId());
        assertEquals("Lập trình Android", restored.getSubjectName());
        assertEquals(6, restored.getDayOfWeek());
        assertEquals("09:00", restored.getStartTime());
        assertEquals("11:00", restored.getEndTime());
        assertEquals("Phòng 606", restored.getRoom());
        assertEquals("Nguyễn Văn A", restored.getLecturer());
        assertEquals("#5B4BDB", restored.getColorHex());
        assertEquals(1765000000000L, restored.getUpdatedAt());
        assertEquals(0, restored.getIsDeleted());
        assertEquals(BaseSyncModel.SYNC_STATUS_SYNCED, restored.getSyncStatus());
    }

    @Test
    public void deadline_roundTripPreservesSoftDelete() {
        Deadline d = new Deadline("Báo cáo Android", "Lập trình Android", "2026-12-15",
                Deadline.PRIORITY_HIGH, Deadline.STATUS_DOING, "Nộp PDF");
        d.setSyncId("dl-uuid-456");
        d.setUpdatedAt(1765000123000L);
        d.setIsDeleted(1);

        Map<String, Object> map = SyncMapper.toFirestoreMap(d);
        Deadline restored = SyncMapper.deadlineFromMap("dl-uuid-456", map);

        assertNotNull(restored);
        assertEquals("dl-uuid-456", restored.getSyncId());
        assertEquals("Báo cáo Android", restored.getTitle());
        assertEquals("2026-12-15", restored.getDueDate());
        assertEquals(Deadline.PRIORITY_HIGH, restored.getPriority());
        assertEquals(Deadline.STATUS_DOING, restored.getStatus());
        assertEquals(1, restored.getIsDeleted());
        assertTrue(restored.isDeleted());
    }

    @Test
    public void grade_roundTripHandlesFirestoreLongNumbers() {
        Map<String, Object> firestoreDoc = new HashMap<>();
        firestoreDoc.put("syncId", "grade-uuid-1");
        firestoreDoc.put("updatedAt", 1765000999000L);
        firestoreDoc.put("isDeleted", 0L);
        firestoreDoc.put("subjectName", "Xác suất thống kê");
        firestoreDoc.put("credits", 3L);
        firestoreDoc.put("score10", 8L);
        firestoreDoc.put("semester", "HK1 2026-2027");

        Grade g = SyncMapper.gradeFromMap("grade-uuid-1", firestoreDoc);
        assertNotNull(g);
        assertEquals(3, g.getCredits());
        assertEquals(8.0, g.getScore10(), 0.001);
        assertEquals("HK1 2026-2027", g.getSemester());
    }

    @Test
    public void noteAndChecklist_roundTripMatchesAllFields() {
        Note n = new Note("Ôn tập SQLite", "Nội dung", "Lập trình Android",
                "#FFF9C4", 1, Note.TEMPLATE_EXAM_REVIEW);
        n.setSyncId("note-uuid-789");
        n.setUpdatedAt(1765000555000L);

        Map<String, Object> noteMap = SyncMapper.toFirestoreMap(n);
        Note restoredNote = SyncMapper.noteFromMap("note-uuid-789", noteMap);
        assertNotNull(restoredNote);
        assertEquals(1, restoredNote.getIsPinned());
        assertEquals(Note.TEMPLATE_EXAM_REVIEW, restoredNote.getTemplateType());
        assertEquals("#FFF9C4", restoredNote.getColorHex());

        NoteChecklist item = new NoteChecklist("note-uuid-789", "Làm slide", 1, 2);
        item.setSyncId("chk-uuid-001");
        item.setUpdatedAt(1765000666000L);

        Map<String, Object> chkMap = SyncMapper.toFirestoreMap(item);
        NoteChecklist restoredChk = SyncMapper.noteChecklistFromMap("chk-uuid-001", chkMap);
        assertNotNull(restoredChk);
        assertEquals("note-uuid-789", restoredChk.getNoteSyncId());
        assertEquals("Làm slide", restoredChk.getItemText());
        assertEquals(1, restoredChk.getIsChecked());
        assertEquals(2, restoredChk.getSortOrder());
    }

    @Test
    public void invalidDocuments_returnNullSafely() {
        assertNull(SyncMapper.scheduleFromMap("bad-id", null));
        assertNull(SyncMapper.noteFromMap("../bad", new HashMap<>()));

        Map<String, Object> missingTitle = new HashMap<>();
        missingTitle.put("syncId", "valid-id-1");
        assertNull(SyncMapper.deadlineFromMap("valid-id-1", missingTitle));

        Map<String, Object> missingNoteSync = new HashMap<>();
        missingNoteSync.put("syncId", "valid-chk-1");
        missingNoteSync.put("itemText", "Test");
        assertNull(SyncMapper.noteChecklistFromMap("valid-chk-1", missingNoteSync));
    }

    @Test
    public void grade_creditsClampingMatchesRuleBoundaries() {
        Grade low = new Grade("Môn A", 0, 7.5, "HK1");
        low.setSyncId("grade-low");
        low.setUpdatedAt(1000L);
        assertEquals(1, ((Number) SyncMapper.toFirestoreMap(low).get("credits")).intValue());

        Grade max = new Grade("Môn B", 100, 8.5, "HK1");
        max.setSyncId("grade-max");
        max.setUpdatedAt(1000L);
        assertEquals(100, ((Number) SyncMapper.toFirestoreMap(max).get("credits")).intValue());

        Grade over = new Grade("Môn C", 150, 9.0, "HK1");
        over.setSyncId("grade-over");
        over.setUpdatedAt(1000L);
        assertEquals(1, ((Number) SyncMapper.toFirestoreMap(over).get("credits")).intValue());
    }
}
