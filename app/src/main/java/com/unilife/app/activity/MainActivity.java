package com.unilife.app.activity;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.unilife.app.R;
import com.unilife.app.database.DeadlineDao;
import com.unilife.app.database.NoteDao;
import com.unilife.app.database.ScheduleDao;
import com.unilife.app.model.Deadline;
import com.unilife.app.model.Note;
import com.unilife.app.model.Schedule;
import com.unilife.app.reminder.ReminderNotificationHelper;
import com.unilife.app.reminder.ReminderScheduler;
import com.unilife.app.reminder.ReminderSettingsDialogHelper;
import com.unilife.app.sync.FirebaseSyncManager;
import com.unilife.app.utils.DateTimeUtils;
import com.unilife.app.utils.NavHelper;
import com.unilife.app.utils.ThemeManager;
import com.unilife.app.utils.UiUtils;

import java.util.List;

/**
 * MH-01: Màn hình Trang chủ tổng hợp (Dashboard) của ứng dụng UniLife (FR-01, BR-03, BR-04).
 */
public class MainActivity extends AppCompatActivity {

    private static final int MAX_HOME_DEADLINES = 3;
    private static final int REQ_POST_NOTIFICATIONS = 1001;

    private ScheduleDao scheduleDao;
    private DeadlineDao deadlineDao;
    private NoteDao noteDao;
    private FirebaseSyncManager syncManager;

    private TextView tvHomeDateSubtitle;
    private TextView tvHomeSyncBadge;
    private TextView tvHomeThemeBadge;
    private TextView tvNextScheduleDayBadge;
    private LinearLayout llNextScheduleContent;
    private View viewNextScheduleColor;
    private TextView tvNextScheduleSubject;
    private TextView tvNextScheduleTime;
    private TextView tvNextScheduleMeta;
    private LinearLayout llNextScheduleEmpty;

    private LinearLayout llUpcomingDeadlines;
    private TextView tvUpcomingDeadlinesEmpty;
    private LinearLayout llPinnedNotes;
    private TextView tvPinnedNotesEmpty;
    private String appliedThemeKey;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        appliedThemeKey = ThemeManager.applyTheme(this, true);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        scheduleDao = new ScheduleDao(this);
        deadlineDao = new DeadlineDao(this);
        noteDao = new NoteDao(this);
        syncManager = new FirebaseSyncManager(this);

        bindViews();
        setupNavigationAndActions();
        ReminderNotificationHelper.ensureChannels(this);
        requestNotificationPermissionIfNeeded();
        ReminderScheduler.rescheduleAll(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (ThemeManager.syncThemeIfChanged(this, appliedThemeKey)) {
            return;
        }
        NavHelper.setupBottomNav(this, NavHelper.TAB_HOME);
        refreshDashboard();
        syncManager.syncInBackgroundIfEligible(() -> {
            if (!isFinishing() && !isDestroyed()) {
                refreshDashboard();
            }
        });
    }

    private void bindViews() {
        tvHomeDateSubtitle = findViewById(R.id.tvHomeDateSubtitle);
        tvHomeSyncBadge = findViewById(R.id.tvHomeSyncBadge);
        tvHomeThemeBadge = findViewById(R.id.tvHomeThemeBadge);
        tvNextScheduleDayBadge = findViewById(R.id.tvNextScheduleDayBadge);
        llNextScheduleContent = findViewById(R.id.llNextScheduleContent);
        viewNextScheduleColor = findViewById(R.id.viewNextScheduleColor);
        tvNextScheduleSubject = findViewById(R.id.tvNextScheduleSubject);
        tvNextScheduleTime = findViewById(R.id.tvNextScheduleTime);
        tvNextScheduleMeta = findViewById(R.id.tvNextScheduleMeta);
        llNextScheduleEmpty = findViewById(R.id.llNextScheduleEmpty);

        llUpcomingDeadlines = findViewById(R.id.llUpcomingDeadlines);
        tvUpcomingDeadlinesEmpty = findViewById(R.id.tvUpcomingDeadlinesEmpty);
        llPinnedNotes = findViewById(R.id.llPinnedNotes);
        tvPinnedNotesEmpty = findViewById(R.id.tvPinnedNotesEmpty);
    }

    private void setupNavigationAndActions() {
        NavHelper.setupBottomNav(this, NavHelper.TAB_HOME);

        findViewById(R.id.btnHomeReminder).setOnClickListener(v -> ReminderSettingsDialogHelper.show(this));
        findViewById(R.id.btnHomeTheme).setOnClickListener(v -> ThemeManager.showThemePickerDialog(this));
        tvHomeThemeBadge.setOnClickListener(v -> ThemeManager.showThemePickerDialog(this));
        findViewById(R.id.btnHomeSync).setOnClickListener(v -> openSyncOrAuthScreen());
        tvHomeSyncBadge.setOnClickListener(v -> openSyncOrAuthScreen());

        findViewById(R.id.cardNextSchedule).setOnClickListener(v ->
                NavHelper.navigateTo(this, ScheduleActivity.class));
        findViewById(R.id.cardUtilSchedule).setOnClickListener(v ->
                NavHelper.navigateTo(this, ScheduleActivity.class));
        findViewById(R.id.cardUtilDeadline).setOnClickListener(v ->
                NavHelper.navigateTo(this, DeadlineActivity.class));
        findViewById(R.id.cardUtilGpa).setOnClickListener(v ->
                startActivity(new Intent(this, GpaActivity.class)));
        findViewById(R.id.cardUtilNote).setOnClickListener(v ->
                NavHelper.navigateTo(this, NoteActivity.class));

        findViewById(R.id.tvHomeSeeAllDeadlines).setOnClickListener(v ->
                NavHelper.navigateTo(this, DeadlineActivity.class));
        findViewById(R.id.tvHomeSeeAllNotes).setOnClickListener(v ->
                NavHelper.navigateTo(this, NoteActivity.class));

        tvHomeDateSubtitle.setOnClickListener(v -> ReminderSettingsDialogHelper.show(this));
        findViewById(R.id.cardNextSchedule).setOnLongClickListener(v -> {
            ReminderSettingsDialogHelper.show(this);
            return true;
        });
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQ_POST_NOTIFICATIONS);
        }
    }

    private void refreshDashboard() {
        int todayDow = DateTimeUtils.getCurrentDayOfWeek();
        String nowHHmm = DateTimeUtils.getCurrentTimeHHmm();
        String todayDisplay = DateTimeUtils.formatDisplayDate(DateTimeUtils.getTodayIsoDate());
        tvHomeDateSubtitle.setText(DateTimeUtils.getDayOfWeekLabel(this, todayDow) + " · " + todayDisplay);

        tvHomeThemeBadge.setText(ThemeManager.getCurrentThemeTitleRes(this));
        refreshSyncBadge();
        renderNextSchedule(todayDow, nowHHmm);
        renderUpcomingDeadlines();
        renderPinnedNotes();
    }

    private void openSyncOrAuthScreen() {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        Class<?> target = currentUser != null ? SyncActivity.class : AuthActivity.class;
        startActivity(new Intent(this, target));
    }

    private void refreshSyncBadge() {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            tvHomeSyncBadge.setText(R.string.home_offline_badge);
            UiUtils.applyThemedChipStyle(tvHomeSyncBadge, R.attr.unilifePrimary, R.attr.unilifePrimaryLight);
            return;
        }
        int pendingCount = syncManager.getPendingCount();
        long lastSyncAt = syncManager.getSyncPrefs().getLastSyncAt(currentUser.getUid());
        if (pendingCount > 0) {
            tvHomeSyncBadge.setText(getString(R.string.home_sync_pending_badge, pendingCount));
            UiUtils.applyThemedChipStyle(tvHomeSyncBadge, R.attr.unilifeStatusWarning, R.attr.unilifeStatusWarningBg);
        } else if (lastSyncAt > 0L) {
            tvHomeSyncBadge.setText(getString(R.string.home_sync_synced_badge,
                    DateTimeUtils.formatTimestampHHmm(lastSyncAt)));
            UiUtils.applyThemedChipStyle(tvHomeSyncBadge, R.attr.unilifeStatusSuccess, R.attr.unilifeStatusSuccessBg);
        } else {
            tvHomeSyncBadge.setText(R.string.home_sync_ready_badge);
            UiUtils.applyThemedChipStyle(tvHomeSyncBadge, R.attr.unilifePrimary, R.attr.unilifePrimaryLight);
        }
    }

    private void renderNextSchedule(int todayDow, String nowHHmm) {
        Schedule next = scheduleDao.getNextSchedule(todayDow, nowHHmm);
        if (next == null) {
            llNextScheduleContent.setVisibility(View.GONE);
            tvNextScheduleDayBadge.setVisibility(View.GONE);
            llNextScheduleEmpty.setVisibility(View.VISIBLE);
            return;
        }

        llNextScheduleEmpty.setVisibility(View.GONE);
        llNextScheduleContent.setVisibility(View.VISIBLE);
        tvNextScheduleDayBadge.setVisibility(View.VISIBLE);

        boolean isLaterToday = next.getDayOfWeek() == todayDow
                && next.getStartTime() != null
                && next.getStartTime().compareTo(nowHHmm) > 0;
        tvNextScheduleDayBadge.setText(isLaterToday
                ? getString(R.string.home_today_label)
                : DateTimeUtils.getDayOfWeekLabel(this, next.getDayOfWeek()));

        int accentColor = UiUtils.parseColorSafe(next.getColorHex(),
                ContextCompat.getColor(this, R.color.surface_white));
        android.graphics.drawable.GradientDrawable bar = new android.graphics.drawable.GradientDrawable();
        bar.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        bar.setCornerRadius(getResources().getDisplayMetrics().density * 4f);
        bar.setColor(accentColor);
        viewNextScheduleColor.setBackground(bar);
        tvNextScheduleSubject.setText(next.getSubjectName());
        tvNextScheduleTime.setText(getString(R.string.schedule_time_range,
                next.getStartTime(), next.getEndTime()));

        String roomText = (next.getRoom() != null && !next.getRoom().trim().isEmpty())
                ? getString(R.string.schedule_room_prefix, next.getRoom().trim())
                : getString(R.string.schedule_no_room);
        if (next.getLecturer() != null && !next.getLecturer().trim().isEmpty()) {
            roomText += " · " + getString(R.string.schedule_lecturer_prefix, next.getLecturer().trim());
        }
        tvNextScheduleMeta.setText(roomText);
    }

    private void renderUpcomingDeadlines() {
        llUpcomingDeadlines.removeAllViews();
        List<Deadline> upcoming = deadlineDao.getUpcomingDeadlines(MAX_HOME_DEADLINES);
        if (upcoming.isEmpty()) {
            tvUpcomingDeadlinesEmpty.setVisibility(View.VISIBLE);
            return;
        }
        tvUpcomingDeadlinesEmpty.setVisibility(View.GONE);

        LayoutInflater inflater = LayoutInflater.from(this);
        String todayIso = DateTimeUtils.getTodayIsoDate();

        for (Deadline d : upcoming) {
            View itemView = inflater.inflate(R.layout.item_home_deadline, llUpcomingDeadlines, false);
            TextView tvTitle = itemView.findViewById(R.id.tvHomeDeadlineTitle);
            TextView tvMeta = itemView.findViewById(R.id.tvHomeDeadlineMeta);
            TextView tvPriority = itemView.findViewById(R.id.tvHomeDeadlinePriority);

            tvTitle.setText(d.getTitle());

            StringBuilder meta = new StringBuilder();
            if (d.getSubjectName() != null && !d.getSubjectName().trim().isEmpty()) {
                meta.append(d.getSubjectName().trim()).append(" · ");
            }
            meta.append(getString(R.string.deadline_due_prefix,
                    DateTimeUtils.formatDisplayDate(d.getDueDate())));
            tvMeta.setText(meta.toString());

            if (DateTimeUtils.isOverdueOrDueToday(d.getDueDate(), todayIso)) {
                tvMeta.setTextColor(ThemeManager.resolveColor(this, R.attr.unilifeStatusDanger));
            }

            bindPriorityChip(tvPriority, d.getPriority());
            itemView.setOnClickListener(v -> NavHelper.navigateTo(this, DeadlineActivity.class));
            llUpcomingDeadlines.addView(itemView);
        }
    }

    private void bindPriorityChip(TextView tvPriority, String priority) {
        if (Deadline.PRIORITY_HIGH.equals(priority)) {
            tvPriority.setText(R.string.deadline_priority_high);
            UiUtils.applyThemedChipStyle(tvPriority, R.attr.unilifeStatusDanger, R.attr.unilifeStatusDangerBg);
        } else if (Deadline.PRIORITY_LOW.equals(priority)) {
            tvPriority.setText(R.string.deadline_priority_low);
            UiUtils.applyThemedChipStyle(tvPriority, R.attr.unilifeStatusSuccess, R.attr.unilifeStatusSuccessBg);
        } else {
            tvPriority.setText(R.string.deadline_priority_medium);
            UiUtils.applyThemedChipStyle(tvPriority, R.attr.unilifeStatusWarning, R.attr.unilifeStatusWarningBg);
        }
    }

    private void renderPinnedNotes() {
        llPinnedNotes.removeAllViews();
        List<Note> pinnedNotes = noteDao.getPinnedNotes();
        if (pinnedNotes.isEmpty()) {
            tvPinnedNotesEmpty.setVisibility(View.VISIBLE);
            return;
        }
        tvPinnedNotesEmpty.setVisibility(View.GONE);

        LayoutInflater inflater = LayoutInflater.from(this);
        int surfaceColor = ThemeManager.resolveColor(this, R.attr.unilifeSurface);

        for (Note note : pinnedNotes) {
            View itemView = inflater.inflate(R.layout.item_home_pinned_note, llPinnedNotes, false);
            MaterialCardView card = itemView.findViewById(R.id.cardHomePinnedNote);
            TextView tvTitle = itemView.findViewById(R.id.tvHomeNoteTitle);
            TextView tvSubject = itemView.findViewById(R.id.tvHomeNoteSubject);
            TextView tvPreview = itemView.findViewById(R.id.tvHomeNotePreview);

            boolean isCustomColor = ThemeManager.isCustomNoteColor(note.getColorHex());
            card.setCardBackgroundColor(isCustomColor
                    ? UiUtils.parseColorSafe(note.getColorHex(), surfaceColor)
                    : surfaceColor);
            tvTitle.setTextColor(isCustomColor
                    ? ContextCompat.getColor(this, R.color.note_pastel_text)
                    : ThemeManager.resolveColor(this, R.attr.unilifeTextPrimary));
            tvPreview.setTextColor(isCustomColor
                    ? ContextCompat.getColor(this, R.color.note_pastel_text)
                    : ThemeManager.resolveColor(this, R.attr.unilifeTextSecondary));
            tvTitle.setText(note.getTitle());

            if (note.getSubjectTag() != null && !note.getSubjectTag().trim().isEmpty()) {
                tvSubject.setVisibility(View.VISIBLE);
                tvSubject.setText(note.getSubjectTag().trim());
            } else {
                tvSubject.setVisibility(View.GONE);
            }

            if (note.getContent() != null && !note.getContent().trim().isEmpty()) {
                tvPreview.setVisibility(View.VISIBLE);
                tvPreview.setText(note.getContent().trim());
            } else {
                tvPreview.setVisibility(View.GONE);
            }

            itemView.setOnClickListener(v -> {
                Intent intent = new Intent(this, NoteDetailActivity.class);
                intent.putExtra(NoteDetailActivity.EXTRA_NOTE_ID, note.getId());
                startActivity(intent);
            });
            llPinnedNotes.addView(itemView);
        }
    }
}
