package com.unilife.app.utils;

import android.content.Context;

import com.unilife.app.R;
import com.unilife.app.model.Note;

/**
 * Cung cấp các mẫu ghi chú nhanh (Quick Templates) phong cách Notion theo FR-05.1.
 */
public final class NoteTemplateUtils {

    private NoteTemplateUtils() {
    }

    public static String getTemplateContent(Context context, String templateType) {
        if (context == null) {
            return getTemplateContent(templateType);
        }
        if (Note.TEMPLATE_LECTURE.equals(templateType)) {
            return context.getString(R.string.note_template_body_lecture);
        }
        if (Note.TEMPLATE_EXAM_REVIEW.equals(templateType)) {
            return context.getString(R.string.note_template_body_exam);
        }
        if (Note.TEMPLATE_GROUP_MEETING.equals(templateType)) {
            return context.getString(R.string.note_template_body_meeting);
        }
        return "";
    }

    public static String getTemplateContent(String templateType) {
        if (Note.TEMPLATE_LECTURE.equals(templateType)) {
            return "1. Mục tiêu bài học:\n- \n\n"
                    + "2. Ý chính:\n- \n\n"
                    + "3. Câu hỏi cần hỏi:\n- ";
        }
        if (Note.TEMPLATE_EXAM_REVIEW.equals(templateType)) {
            return "1. Trọng tâm ôn thi:\n- \n\n"
                    + "2. Công thức / Khái niệm cần nhớ:\n- \n\n"
                    + "3. Dạng bài tập luyện thêm:\n- ";
        }
        if (Note.TEMPLATE_GROUP_MEETING.equals(templateType)) {
            return "1. Thành viên tham gia:\n- \n\n"
                    + "2. Nội dung thảo luận:\n- \n\n"
                    + "3. Phân công & Hạn hoàn thành:\n- ";
        }
        return "";
    }
}
