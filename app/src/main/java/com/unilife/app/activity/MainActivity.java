package com.unilife.app.activity;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.unilife.app.R;
import com.unilife.app.database.DeadlineDao;
import com.unilife.app.database.GradeDao;
import com.unilife.app.database.NoteDao;
import com.unilife.app.database.ScheduleDao;
import com.unilife.app.model.Deadline;
import com.unilife.app.model.Grade;
import com.unilife.app.model.Note;
import com.unilife.app.model.Schedule;
import com.unilife.app.reminder.ReminderNotificationHelper;
import com.unilife.app.reminder.ReminderScheduler;
import com.unilife.app.reminder.ReminderSettingsDialogHelper;
import com.unilife.app.sync.FirebaseSyncManager;
import com.unilife.app.utils.DateTimeUtils;
import com.unilife.app.utils.GpaUtils;
import com.unilife.app.utils.NavHelper;
import com.unilife.app.utils.ThemeManager;
import com.unilife.app.utils.UiUtils;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * MH-01: Màn hình Trang chủ tổng hợp (Dashboard) phong cách Taskhive Pastel-Bento (FR-01, BR-03, BR-04).
 */
public class MainActivity extends AppCompatActivity {

    private static final int MAX_HOME_DEADLINES = 3;
    private static final int REQ_POST_NOTIFICATIONS = 1001;

    private static final int[] UPCOMING_PASTEL_COLORS = {
            R.color.pastel_sky_bg,
            R.color.pastel_cream_bg,
            R.color.pastel_lavender_bg
    };

    private ScheduleDao scheduleDao;
    private DeadlineDao deadlineDao;
    private GradeDao gradeDao;
    private NoteDao noteDao;
    private FirebaseSyncManager syncManager;

    private TextView tvHomeDateSubtitle;
    private TextView tvHomeSyncBadge;
    private TextView tvNextScheduleDayBadge;
    private LinearLayout llNextScheduleContent;
    private View viewNextScheduleColor;
    private TextView tvNextScheduleSubject;
    private TextView tvNextScheduleTime;
    private TextView tvNextScheduleMeta;
    private LinearLayout llNextScheduleEmpty;

    private TextView tvBentoDeadlineValue;
    private TextView tvBentoDeadlineSubtitle;
    private ProgressBar pbBentoDeadline;
    private TextView tvBentoDeadlinePercent;

    private TextView tvBentoGpaValue;
    private TextView tvBentoGpaSubtitle;
    private ProgressBar pbBentoGpa;
    private TextView tvBentoGpaPercent;

    private TextView tvBentoNoteValue;
    private TextView tvBentoNoteSubtitle;
    private ProgressBar pbBentoNote;
    private TextView tvBentoNotePercent;

    private LinearLayout llUpcomingDeadlines;
    private TextView tvUpcomingDeadlinesEmpty;
    private LinearLayout llPinnedNotes;
    private TextView tvPinnedNotesEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyTheme(this, true);
        super.onCreate(savedInstanceState);

        if (OnboardingActivity.shouldShow(this)) {
            startActivity(new Intent(this, OnboardingActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_main);

        scheduleDao = new ScheduleDao(this);
        deadlineDao = new DeadlineDao(this);
        gradeDao = new GradeDao(this);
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
        tvNextScheduleDayBadge = findViewById(R.id.tvNextScheduleDayBadge);
        llNextScheduleContent = findViewById(R.id.llNextScheduleContent);
        viewNextScheduleColor = findViewById(R.id.viewNextScheduleColor);
        tvNextScheduleSubject = findViewById(R.id.tvNextScheduleSubject);
        tvNextScheduleTime = findViewById(R.id.tvNextScheduleTime);
        tvNextScheduleMeta = findViewById(R.id.tvNextScheduleMeta);
        llNextScheduleEmpty = findViewById(R.id.llNextScheduleEmpty);

        tvBentoDeadlineValue = findViewById(R.id.tvBentoDeadlineValue);
        tvBentoDeadlineSubtitle = findViewById(R.id.tvBentoDeadlineSubtitle);
        pbBentoDeadline = findViewById(R.id.pbBentoDeadline);
        tvBentoDeadlinePercent = findViewById(R.id.tvBentoDeadlinePercent);

        tvBentoGpaValue = findViewById(R.id.tvBentoGpaValue);
        tvBentoGpaSubtitle = findViewById(R.id.tvBentoGpaSubtitle);
        pbBentoGpa = findViewById(R.id.pbBentoGpa);
        tvBentoGpaPercent = findViewById(R.id.tvBentoGpaPercent);

        tvBentoNoteValue = findViewById(R.id.tvBentoNoteValue);
        tvBentoNoteSubtitle = findViewById(R.id.tvBentoNoteSubtitle);
        pbBentoNote = findViewById(R.id.pbBentoNote);
        tvBentoNotePercent = findViewById(R.id.tvBentoNotePercent);

        llUpcomingDeadlines = findViewById(R.id.llUpcomingDeadlines);
        tvUpcomingDeadlinesEmpty = findViewById(R.id.tvUpcomingDeadlinesEmpty);
        llPinnedNotes = findViewById(R.id.llPinnedNotes);
        tvPinnedNotesEmpty = findViewById(R.id.tvPinnedNotesEmpty);
    }

    private void setupNavigationAndActions() {
        NavHelper.setupBottomNav(this, NavHelper.TAB_HOME);

        findViewById(R.id.btnHomeReminder).setOnClickListener(v -> ReminderSettingsDialogHelper.show(this));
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

        refreshSyncBadge();
        renderNextSchedule(todayDow, nowHHmm);
        renderBentoStats();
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
            UiUtils.applyRoundedChipStyle(tvHomeSyncBadge, R.color.primary, R.color.pastel_lavender_bg);
            return;
        }
        int pendingCount = syncManager.getPendingCount();
        long lastSyncAt = syncManager.getSyncPrefs().getLastSyncAt(currentUser.getUid());
        if (pendingCount > 0) {
            tvHomeSyncBadge.setText(getString(R.string.home_sync_pending_badge, pendingCount));
            UiUtils.applyRoundedChipStyle(tvHomeSyncBadge, R.color.status_warning, R.color.status_warning_bg);
        } else if (lastSyncAt > 0L) {
            tvHomeSyncBadge.setText(getString(R.string.home_sync_synced_badge,
                    DateTimeUtils.formatTimestampHHmm(lastSyncAt)));
            UiUtils.applyRoundedChipStyle(tvHomeSyncBadge, R.color.status_success, R.color.status_success_bg);
        } else {
            tvHomeSyncBadge.setText(R.string.home_sync_ready_badge);
            UiUtils.applyRoundedChipStyle(tvHomeSyncBadge, R.color.primary, R.color.pastel_lavender_bg);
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

        int accentColor = ContextCompat.getColor(this, R.color.pastel_mint_accent);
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
        tvNextScheduleMeta.setText(roomText);
    }

    private void renderBentoStats() {
        List<Deadline> allDeadlines = deadlineDao.filter(null, null, null);
        int totalDeadlines = allDeadlines.size();
        int doneDeadlines = 0;
        for (Deadline d : allDeadlines) {
            if (d.isDone()) {
                doneDeadlines++;
            }
        }
        int deadlinePct = totalDeadlines == 0 ? 0 : Math.round((doneDeadlines * 100f) / totalDeadlines);
        tvBentoDeadlineValue.setText(doneDeadlines + " / " + totalDeadlines);
        tvBentoDeadlineSubtitle.setText(getString(R.string.home_bento_deadline_subtitle, doneDeadlines, totalDeadlines));
        pbBentoDeadline.setProgress(deadlinePct);
        tvBentoDeadlinePercent.setText(deadlinePct + "%");

        List<Grade> allGrades = gradeDao.getBySemester(null);
        double gpa4 = GpaUtils.calculateGpa4(allGrades);
        int credits = GpaUtils.calculateTotalCredits(allGrades);
        int gpaPct = (int) Math.max(0, Math.min(100, Math.round((gpa4 / 4.0) * 100.0)));
        tvBentoGpaValue.setText(GpaUtils.formatScore(gpa4) + " / 4.0");
        tvBentoGpaSubtitle.setText(getString(R.string.home_bento_gpa_subtitle, credits));
        pbBentoGpa.setProgress(gpaPct);
        tvBentoGpaPercent.setText(gpaPct + "%");

        List<Note> allNotes = noteDao.search(null);
        int totalNotes = allNotes.size();
        int pinnedCount = 0;
        for (Note n : allNotes) {
            if (n.isPinned()) {
                pinnedCount++;
            }
        }
        int notePct = totalNotes == 0 ? 0 : Math.round((pinnedCount * 100f) / totalNotes);
        tvBentoNoteValue.setText(String.valueOf(totalNotes));
        tvBentoNoteSubtitle.setText(getString(R.string.home_bento_note_subtitle, totalNotes, pinnedCount));
        pbBentoNote.setProgress(notePct);
        tvBentoNotePercent.setText(notePct + "%");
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

        for (int i = 0; i < upcoming.size(); i++) {
            Deadline d = upcoming.get(i);
            View itemView = inflater.inflate(R.layout.item_home_deadline, llUpcomingDeadlines, false);
            MaterialCardView card = itemView.findViewById(R.id.cardHomeDeadline);
            card.setCardBackgroundColor(ContextCompat.getColor(this,
                    UPCOMING_PASTEL_COLORS[i % UPCOMING_PASTEL_COLORS.length]));

            TextView tvTitle = itemView.findViewById(R.id.tvHomeDeadlineTitle);
            TextView tvDaysBadge = itemView.findViewById(R.id.tvHomeDeadlineDaysBadge);
            TextView tvMeta = itemView.findViewById(R.id.tvHomeDeadlineMeta);
            TextView tvPriority = itemView.findViewById(R.id.tvHomeDeadlinePriority);
            ProgressBar pbRing = itemView.findViewById(R.id.pbHomeDeadlineRing);
            TextView tvPct = itemView.findViewById(R.id.tvHomeDeadlinePercent);

            tvTitle.setText(d.getTitle());

            String daysLabel = formatDaysLeftLabel(d.getDueDate(), todayIso);
            tvDaysBadge.setText(daysLabel);
            if (DateTimeUtils.isOverdue(d.getDueDate(), todayIso)) {
                tvDaysBadge.setTextColor(ContextCompat.getColor(this, R.color.status_danger));
            } else {
                tvDaysBadge.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            }

            StringBuilder meta = new StringBuilder();
            if (d.getSubjectName() != null && !d.getSubjectName().trim().isEmpty()) {
                meta.append(d.getSubjectName().trim()).append(" · ");
            }
            meta.append(getString(R.string.deadline_due_prefix,
                    DateTimeUtils.formatDisplayDate(d.getDueDate())));
            tvMeta.setText(meta.toString());

            if (DateTimeUtils.isOverdueOrDueToday(d.getDueDate(), todayIso)) {
                tvMeta.setTextColor(ContextCompat.getColor(this, R.color.status_danger));
            }

            int progress = Deadline.STATUS_DONE.equals(d.getStatus()) ? 100
                    : (Deadline.STATUS_DOING.equals(d.getStatus()) ? 50 : 15);
            pbRing.setProgress(progress);
            tvPct.setText(progress + "%");

            bindPriorityChip(tvPriority, d.getPriority());
            itemView.setOnClickListener(v -> NavHelper.navigateTo(this, DeadlineActivity.class));
            llUpcomingDeadlines.addView(itemView);
        }
    }

    private String formatDaysLeftLabel(String dueIso, String todayIso) {
        if (DateTimeUtils.isOverdue(dueIso, todayIso)) {
            return getString(R.string.home_deadline_overdue_short);
        }
        if (DateTimeUtils.isDueToday(dueIso, todayIso)) {
            return getString(R.string.home_deadline_today_short);
        }
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        try {
            Date due = sdf.parse(dueIso);
            Date today = sdf.parse(todayIso);
            if (due != null && today != null) {
                long diffDays = TimeUnit.MILLISECONDS.toDays(due.getTime() - today.getTime());
                return getString(R.string.home_deadline_days_left, (int) Math.max(1, diffDays));
            }
        } catch (ParseException ignored) {
            // Fall through to display date
        }
        return DateTimeUtils.formatDisplayDate(dueIso);
    }

    private void bindPriorityChip(TextView tvPriority, String priority) {
        if (Deadline.PRIORITY_HIGH.equals(priority)) {
            tvPriority.setText(R.string.deadline_priority_high);
            tvPriority.setTextColor(ContextCompat.getColor(this, R.color.status_danger));
        } else if (Deadline.PRIORITY_LOW.equals(priority)) {
            tvPriority.setText(R.string.deadline_priority_low);
            tvPriority.setTextColor(ContextCompat.getColor(this, R.color.status_success));
        } else {
            tvPriority.setText(R.string.deadline_priority_medium);
            tvPriority.setTextColor(ContextCompat.getColor(this, R.color.status_warning));
        }
    }

    private void renderPinnedNotes() {
        llPinnedNotes.removeAllViews();
        List<Note> pinned = noteDao.getPinnedNotes();
        if (pinned.isEmpty()) {
            tvPinnedNotesEmpty.setVisibility(View.VISIBLE);
            return;
        }
        tvPinnedNotesEmpty.setVisibility(View.GONE);

        LayoutInflater inflater = LayoutInflater.from(this);
        int defaultBg = ContextCompat.getColor(this, R.color.pastel_cream_bg);

        for (Note note : pinned) {
            View itemView = inflater.inflate(R.layout.item_home_pinned_note, llPinnedNotes, false);
            MaterialCardView card = itemView.findViewById(R.id.cardHomePinnedNote);
            TextView tvTitle = itemView.findViewById(R.id.tvHomeNoteTitle);
            TextView tvSubject = itemView.findViewById(R.id.tvHomeNoteSubject);
            TextView tvPreview = itemView.findViewById(R.id.tvHomeNotePreview);

            boolean isCustomColor = ThemeManager.isCustomNoteColor(note.getColorHex());
            card.setCardBackgroundColor(isCustomColor
                    ? UiUtils.parseColorSafe(note.getColorHex(), defaultBg)
                    : defaultBg);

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
