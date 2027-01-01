package com.unilife.app.activity;

import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.unilife.app.R;
import com.unilife.app.adapter.ScheduleAdapter;
import com.unilife.app.database.DeadlineDao;
import com.unilife.app.database.NoteDao;
import com.unilife.app.database.ScheduleDao;
import com.unilife.app.model.Deadline;
import com.unilife.app.model.Note;
import com.unilife.app.model.Schedule;
import com.unilife.app.reminder.ReminderScheduler;
import com.unilife.app.utils.DateTimeUtils;
import com.unilife.app.utils.NavHelper;
import com.unilife.app.utils.ThemeManager;
import com.unilife.app.utils.UiUtils;

import java.util.List;

/**
 * MH-02: Màn hình Quản lý lịch học theo tuần (FR-02, BR-05)
 * và xem tổng quan liên kết môn học theo phong cách Notion (FR-07.2).
 */
public class ScheduleActivity extends AppCompatActivity implements ScheduleAdapter.OnScheduleActionListener {

    private static final String[] SCHEDULE_COLORS = {
            "#E8DDF7", "#DCECE3", "#F5DFDF", "#DFECF8", "#F5EEDB", "#E2E8F0"
    };

    private ScheduleDao scheduleDao;
    private DeadlineDao deadlineDao;
    private NoteDao noteDao;

    private ScheduleAdapter adapter;
    private TextView[] dayTabs;
    private TextView tvMonthYear;
    private int[] weekDayNumbers = new int[7];
    private int selectedDayOfWeek;
    private String appliedThemeKey;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        appliedThemeKey = ThemeManager.applyTheme(this, true);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_schedule);

        scheduleDao = new ScheduleDao(this);
        deadlineDao = new DeadlineDao(this);
        noteDao = new NoteDao(this);
        selectedDayOfWeek = DateTimeUtils.getCurrentDayOfWeek();

        setupViews();
        selectDayTab(selectedDayOfWeek);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (ThemeManager.syncThemeIfChanged(this, appliedThemeKey)) {
            return;
        }
        NavHelper.setupBottomNav(this, NavHelper.TAB_SCHEDULE);
        loadSchedulesForSelectedDay();
    }

    private void setupViews() {
        NavHelper.setupBottomNav(this, NavHelper.TAB_SCHEDULE);

        tvMonthYear = findViewById(R.id.tvScheduleMonthYear);
        java.util.Calendar cal = java.util.Calendar.getInstance();
        int month = cal.get(java.util.Calendar.MONTH) + 1;
        int year = cal.get(java.util.Calendar.YEAR);
        if (tvMonthYear != null) {
            tvMonthYear.setText("Tháng " + month + ", " + year);
        }
        int offsetFromMonday = (cal.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7;
        cal.add(java.util.Calendar.DAY_OF_MONTH, -offsetFromMonday);
        for (int i = 0; i < 7; i++) {
            weekDayNumbers[i] = cal.get(java.util.Calendar.DAY_OF_MONTH);
            cal.add(java.util.Calendar.DAY_OF_MONTH, 1);
        }

        String[] shortNames = {
                getString(R.string.day_short_mon),
                getString(R.string.day_short_tue),
                getString(R.string.day_short_wed),
                getString(R.string.day_short_thu),
                getString(R.string.day_short_fri),
                getString(R.string.day_short_sat),
                getString(R.string.day_short_sun)
        };

        dayTabs = new TextView[]{
                findViewById(R.id.tabDayMon),
                findViewById(R.id.tabDayTue),
                findViewById(R.id.tabDayWed),
                findViewById(R.id.tabDayThu),
                findViewById(R.id.tabDayFri),
                findViewById(R.id.tabDaySat),
                findViewById(R.id.tabDaySun)
        };
        for (int i = 0; i < dayTabs.length; i++) {
            final int dayValue = i + 2;
            dayTabs[i].setText(shortNames[i] + "\n" + weekDayNumbers[i]);
            dayTabs[i].setOnClickListener(v -> selectDayTab(dayValue));
        }

        ListView lvSchedules = findViewById(R.id.lvSchedules);
        View emptyView = findViewById(R.id.emptyViewSchedule);
        lvSchedules.setEmptyView(emptyView);

        adapter = new ScheduleAdapter(this, this);
        lvSchedules.setAdapter(adapter);
        lvSchedules.setOnItemClickListener((parent, view, position, id) ->
                showSubjectHubDialog(adapter.getItem(position)));

        findViewById(R.id.btnAddSchedule).setOnClickListener(v -> showScheduleFormDialog(null));
    }

    private void selectDayTab(int dayOfWeek) {
        selectedDayOfWeek = dayOfWeek;
        int selectedText = getColor(R.color.text_primary);
        int unselectedText = getColor(R.color.text_secondary);

        for (int i = 0; i < dayTabs.length; i++) {
            boolean isSelected = (i + 2) == dayOfWeek;
            dayTabs[i].setBackgroundResource(isSelected
                    ? R.drawable.bg_day_selected : R.drawable.bg_day_unselected);
            dayTabs[i].setTextColor(isSelected ? selectedText : unselectedText);
            dayTabs[i].setTypeface(null, isSelected
                    ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
        loadSchedulesForSelectedDay();
    }

    private void loadSchedulesForSelectedDay() {
        List<Schedule> list = scheduleDao.getByDayOfWeek(selectedDayOfWeek);
        adapter.setItems(list);
    }

    private void showScheduleFormDialog(Schedule existing) {
        boolean isEdit = existing != null;
        View formView = getLayoutInflater().inflate(R.layout.dialog_schedule_form, null);

        EditText edtSubject = formView.findViewById(R.id.edtScheduleSubject);
        Spinner spnDay = formView.findViewById(R.id.spnScheduleDay);
        EditText edtStartTime = formView.findViewById(R.id.edtScheduleStartTime);
        EditText edtEndTime = formView.findViewById(R.id.edtScheduleEndTime);
        EditText edtRoom = formView.findViewById(R.id.edtScheduleRoom);
        EditText edtLecturer = formView.findViewById(R.id.edtScheduleLecturer);
        LinearLayout llColors = formView.findViewById(R.id.llScheduleColorPicker);

        String[] dayLabels = {
                getString(R.string.day_full_mon),
                getString(R.string.day_full_tue),
                getString(R.string.day_full_wed),
                getString(R.string.day_full_thu),
                getString(R.string.day_full_fri),
                getString(R.string.day_full_sat),
                getString(R.string.day_full_sun)
        };
        ArrayAdapter<String> dayAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, dayLabels);
        dayAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spnDay.setAdapter(dayAdapter);

        final String[] chosenColor = {isEdit ? existing.getColorHex() : Schedule.DEFAULT_COLOR_HEX};
        if (isEdit) {
            edtSubject.setText(existing.getSubjectName());
            spnDay.setSelection(Math.max(0, Math.min(6, existing.getDayOfWeek() - 2)));
            edtStartTime.setText(existing.getStartTime());
            edtEndTime.setText(existing.getEndTime());
            edtRoom.setText(existing.getRoom());
            edtLecturer.setText(existing.getLecturer());
        } else {
            spnDay.setSelection(Math.max(0, Math.min(6, selectedDayOfWeek - 2)));
            edtStartTime.setText("07:00");
            edtEndTime.setText("09:00");
        }

        edtStartTime.setOnClickListener(v -> openTimePicker(edtStartTime, 7, 0));
        edtEndTime.setOnClickListener(v -> openTimePicker(edtEndTime, 9, 0));
        UiUtils.buildColorPicker(this, llColors, SCHEDULE_COLORS, chosenColor[0],
                colorHex -> chosenColor[0] = colorHex);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(isEdit ? R.string.schedule_dialog_edit : R.string.schedule_dialog_add)
                .setView(formView)
                .setPositiveButton(R.string.action_save, null)
                .setNegativeButton(R.string.action_cancel, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String subject = edtSubject.getText().toString().trim();
            String startTime = edtStartTime.getText().toString().trim();
            String endTime = edtEndTime.getText().toString().trim();
            int dayOfWeek = spnDay.getSelectedItemPosition() + 2;

            edtSubject.setError(null);
            edtEndTime.setError(null);

            if (subject.isEmpty()) {
                edtSubject.setError(getString(R.string.schedule_error_subject_empty));
                edtSubject.requestFocus();
                return;
            }
            if (!DateTimeUtils.isEndTimeAfterStartTime(startTime, endTime)) {
                edtEndTime.setError(getString(R.string.schedule_error_end_time));
                Toast.makeText(this, R.string.schedule_error_end_time, Toast.LENGTH_SHORT).show();
                return;
            }

            Schedule target = isEdit ? existing : new Schedule();
            target.setSubjectName(subject);
            target.setDayOfWeek(dayOfWeek);
            target.setStartTime(startTime);
            target.setEndTime(endTime);
            target.setRoom(edtRoom.getText().toString().trim());
            target.setLecturer(edtLecturer.getText().toString().trim());
            target.setColorHex(chosenColor[0]);

            if (isEdit) {
                scheduleDao.update(target);
            } else {
                long insertedId = scheduleDao.insert(target);
                target.setId(insertedId);
            }
            ReminderScheduler.scheduleForClass(this, target);

            dialog.dismiss();
            Toast.makeText(this, R.string.schedule_saved_success, Toast.LENGTH_SHORT).show();
            selectDayTab(dayOfWeek);
        }));

        UiUtils.enableDialogResizeOnKeyboard(dialog);
        dialog.show();
    }

    private void openTimePicker(EditText targetField, int fallbackHour, int fallbackMinute) {
        int[] parts = DateTimeUtils.parseTimeParts(
                targetField.getText().toString().trim(), fallbackHour, fallbackMinute);
        new TimePickerDialog(this, (view, hourOfDay, minute) -> {
            targetField.setError(null);
            targetField.setText(DateTimeUtils.formatTime(hourOfDay, minute));
        }, parts[0], parts[1], true).show();
    }

    /**
     * FR-07.2: Hiển thị hộp thoại tổng quan môn học liệt kê Deadline chưa xong và Ghi chú cùng môn.
     */
    private void showSubjectHubDialog(Schedule schedule) {
        View hubView = getLayoutInflater().inflate(R.layout.dialog_subject_hub, null);
        TextView tvTitle = hubView.findViewById(R.id.tvSubjectHubTitle);
        TextView tvMeta = hubView.findViewById(R.id.tvSubjectHubMeta);
        LinearLayout llDeadlines = hubView.findViewById(R.id.llSubjectHubDeadlines);
        LinearLayout llNotes = hubView.findViewById(R.id.llSubjectHubNotes);

        String subjectName = schedule.getSubjectName();
        tvTitle.setText(subjectName);
        tvMeta.setText(DateTimeUtils.getDayOfWeekLabel(this, schedule.getDayOfWeek())
                + " · " + getString(R.string.schedule_time_range,
                schedule.getStartTime(), schedule.getEndTime()));

        List<Deadline> pendingDeadlines = deadlineDao.getPendingBySubject(subjectName);
        List<Note> linkedNotes = noteDao.getBySubjectTag(subjectName);
        AlertDialog hubDialog = new AlertDialog.Builder(this)
                .setTitle(R.string.subject_hub_title)
                .setView(hubView)
                .setPositiveButton(R.string.subject_hub_open_deadlines, (d, w) ->
                        NavHelper.navigateTo(this, DeadlineActivity.class))
                .setNegativeButton(R.string.action_close, null)
                .create();

        if (pendingDeadlines.isEmpty()) {
            addSimpleRow(llDeadlines, getString(R.string.subject_hub_no_deadlines), true);
        } else {
            for (Deadline d : pendingDeadlines) {
                String line = "• " + d.getTitle() + " ("
                        + DateTimeUtils.formatDisplayDate(d.getDueDate()) + ")";
                TextView row = addSimpleRow(llDeadlines, line, false);
                row.setTextColor(ThemeManager.resolveColor(this, R.attr.unilifePrimary));
                row.setOnClickListener(v -> {
                    hubDialog.dismiss();
                    NavHelper.navigateTo(this, DeadlineActivity.class);
                });
            }
        }

        if (linkedNotes.isEmpty()) {
            addSimpleRow(llNotes, getString(R.string.subject_hub_no_notes), true);
        } else {
            for (Note n : linkedNotes) {
                TextView row = addSimpleRow(llNotes, "• " + n.getTitle(), false);
                row.setTextColor(ThemeManager.resolveColor(this, R.attr.unilifePrimary));
                row.setOnClickListener(v -> {
                    hubDialog.dismiss();
                    Intent intent = new Intent(this, NoteDetailActivity.class);
                    intent.putExtra(NoteDetailActivity.EXTRA_NOTE_ID, n.getId());
                    startActivity(intent);
                });
            }
        }

        hubDialog.show();
    }

    private TextView addSimpleRow(LinearLayout container, String text, boolean isMuted) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(14f);
        tv.setPadding(0, 6, 0, 6);
        tv.setTextColor(ThemeManager.resolveColor(this,
                isMuted ? R.attr.unilifeTextSecondary : R.attr.unilifeTextPrimary));
        container.addView(tv);
        return tv;
    }

    @Override
    public void onEdit(Schedule schedule) {
        showScheduleFormDialog(schedule);
    }

    @Override
    public void onDelete(Schedule schedule) {
        UiUtils.showDeleteConfirmDialog(
                this,
                getString(R.string.schedule_delete_title),
                getString(R.string.schedule_delete_message, schedule.getSubjectName()),
                () -> {
                    scheduleDao.softDelete(schedule.getId());
                    ReminderScheduler.cancelForClass(this, schedule.getId());
                    loadSchedulesForSelectedDay();
                    Toast.makeText(this, R.string.schedule_deleted_success, Toast.LENGTH_SHORT).show();
                });
    }
}
