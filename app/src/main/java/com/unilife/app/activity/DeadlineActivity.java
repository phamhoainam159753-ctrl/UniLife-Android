package com.unilife.app.activity;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.Menu;
import android.view.SubMenu;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.unilife.app.R;
import com.unilife.app.adapter.DeadlineAdapter;
import com.unilife.app.database.DeadlineDao;
import com.unilife.app.database.ScheduleDao;
import com.unilife.app.model.Deadline;
import com.unilife.app.reminder.ReminderScheduler;
import com.unilife.app.utils.DateTimeUtils;
import com.unilife.app.utils.NavHelper;
import com.unilife.app.utils.ThemeManager;
import com.unilife.app.utils.UiUtils;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * MH-03: Màn hình Quản lý Deadline và nhiệm vụ học tập (FR-03, FR-07.1, BR-04, BR-07).
 */
public class DeadlineActivity extends AppCompatActivity implements DeadlineAdapter.OnDeadlineActionListener {

    private static final String[] PRIORITY_VALUES = {
            Deadline.PRIORITY_HIGH, Deadline.PRIORITY_MEDIUM, Deadline.PRIORITY_LOW
    };
    private static final String[] STATUS_VALUES = {
            Deadline.STATUS_TODO, Deadline.STATUS_DOING, Deadline.STATUS_DONE
    };

    private DeadlineDao deadlineDao;
    private ScheduleDao scheduleDao;
    private DeadlineAdapter adapter;

    private TextView[] statusTabs;
    private LinearLayout llActiveFilter;
    private TextView tvActiveFilter;

    private String selectedStatus = null;
    private String selectedPriority = null;
    private String selectedSubject = null;
    private String appliedThemeKey;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        appliedThemeKey = ThemeManager.applyTheme(this, true);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_deadline);

        deadlineDao = new DeadlineDao(this);
        scheduleDao = new ScheduleDao(this);

        setupViews();
        selectStatusTab(null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (ThemeManager.syncThemeIfChanged(this, appliedThemeKey)) {
            return;
        }
        NavHelper.setupBottomNav(this, NavHelper.TAB_DEADLINE);
        loadDeadlines();
    }

    private void setupViews() {
        NavHelper.setupBottomNav(this, NavHelper.TAB_DEADLINE);

        statusTabs = new TextView[]{
                findViewById(R.id.tabStatusAll),
                findViewById(R.id.tabStatusTodo),
                findViewById(R.id.tabStatusDoing),
                findViewById(R.id.tabStatusDone)
        };
        statusTabs[0].setOnClickListener(v -> selectStatusTab(null));
        statusTabs[1].setOnClickListener(v -> selectStatusTab(Deadline.STATUS_TODO));
        statusTabs[2].setOnClickListener(v -> selectStatusTab(Deadline.STATUS_DOING));
        statusTabs[3].setOnClickListener(v -> selectStatusTab(Deadline.STATUS_DONE));

        llActiveFilter = findViewById(R.id.llActiveDeadlineFilter);
        tvActiveFilter = findViewById(R.id.tvActiveDeadlineFilter);
        findViewById(R.id.tvClearDeadlineFilter).setOnClickListener(v -> {
            selectedPriority = null;
            selectedSubject = null;
            updateActiveFilterBanner();
            loadDeadlines();
        });

        findViewById(R.id.btnFilterDeadlines).setOnClickListener(this::showFilterPopupMenu);
        findViewById(R.id.btnAddDeadline).setOnClickListener(v -> showDeadlineFormDialog(null));

        ListView lvDeadlines = findViewById(R.id.lvDeadlines);
        lvDeadlines.setEmptyView(findViewById(R.id.emptyViewDeadline));
        adapter = new DeadlineAdapter(this, this);
        lvDeadlines.setAdapter(adapter);
        lvDeadlines.setOnItemClickListener((parent, view, position, id) ->
                showDeadlineFormDialog(adapter.getItem(position)));
    }

    private void selectStatusTab(String status) {
        selectedStatus = status;
        String[] tabStatuses = {null, Deadline.STATUS_TODO, Deadline.STATUS_DOING, Deadline.STATUS_DONE};
        int white = getColor(R.color.surface_white);
        int textPrimary = ThemeManager.resolveColor(this, R.attr.unilifeTextPrimary);

        for (int i = 0; i < statusTabs.length; i++) {
            boolean isSelected = (status == null && tabStatuses[i] == null)
                    || (status != null && status.equals(tabStatuses[i]));
            statusTabs[i].setBackgroundResource(isSelected
                    ? R.drawable.bg_day_selected : R.drawable.bg_day_unselected);
            statusTabs[i].setTextColor(isSelected ? white : textPrimary);
        }
        loadDeadlines();
    }

    private void showFilterPopupMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        Menu menu = popup.getMenu();

        SubMenu priorityMenu = menu.addSubMenu(R.string.deadline_filter_priority_menu);
        priorityMenu.add(1, 100, 0, R.string.deadline_filter_all)
                .setOnMenuItemClickListener(item -> {
                    selectedPriority = null;
                    updateActiveFilterBanner();
                    loadDeadlines();
                    return true;
                });
        priorityMenu.add(1, 101, 1, R.string.deadline_priority_high)
                .setOnMenuItemClickListener(item -> {
                    selectedPriority = Deadline.PRIORITY_HIGH;
                    updateActiveFilterBanner();
                    loadDeadlines();
                    return true;
                });
        priorityMenu.add(1, 102, 2, R.string.deadline_priority_medium)
                .setOnMenuItemClickListener(item -> {
                    selectedPriority = Deadline.PRIORITY_MEDIUM;
                    updateActiveFilterBanner();
                    loadDeadlines();
                    return true;
                });
        priorityMenu.add(1, 103, 3, R.string.deadline_priority_low)
                .setOnMenuItemClickListener(item -> {
                    selectedPriority = Deadline.PRIORITY_LOW;
                    updateActiveFilterBanner();
                    loadDeadlines();
                    return true;
                });

        SubMenu subjectMenu = menu.addSubMenu(R.string.deadline_filter_subject_menu);
        subjectMenu.add(2, 200, 0, R.string.deadline_all_subjects)
                .setOnMenuItemClickListener(item -> {
                    selectedSubject = null;
                    updateActiveFilterBanner();
                    loadDeadlines();
                    return true;
                });
        Set<String> subjectSet = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        subjectSet.addAll(scheduleDao.getDistinctSubjectNames());
        subjectSet.addAll(deadlineDao.getDistinctSubjectNames());
        int idx = 0;
        for (String subj : subjectSet) {
            final String chosen = subj;
            subjectMenu.add(2, 201 + idx, idx + 1, chosen)
                    .setOnMenuItemClickListener(item -> {
                        selectedSubject = chosen;
                        updateActiveFilterBanner();
                        loadDeadlines();
                        return true;
                    });
            idx++;
        }

        menu.add(3, 300, 2, R.string.deadline_filter_clear)
                .setOnMenuItemClickListener(item -> {
                    selectedPriority = null;
                    selectedSubject = null;
                    updateActiveFilterBanner();
                    loadDeadlines();
                    return true;
                });

        popup.show();
    }

    private void updateActiveFilterBanner() {
        if (selectedPriority == null && selectedSubject == null) {
            llActiveFilter.setVisibility(View.GONE);
            return;
        }
        StringBuilder sb = new StringBuilder();
        if (selectedPriority != null) {
            sb.append(getPriorityLabel(selectedPriority));
        }
        if (selectedSubject != null) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append(selectedSubject);
        }
        llActiveFilter.setVisibility(View.VISIBLE);
        tvActiveFilter.setText(getString(R.string.deadline_active_filter, sb.toString()));
    }

    private String getPriorityLabel(String priority) {
        if (Deadline.PRIORITY_HIGH.equals(priority)) {
            return getString(R.string.deadline_priority_high);
        } else if (Deadline.PRIORITY_LOW.equals(priority)) {
            return getString(R.string.deadline_priority_low);
        }
        return getString(R.string.deadline_priority_medium);
    }

    private void loadDeadlines() {
        List<Deadline> list = deadlineDao.filter(selectedStatus, selectedPriority, selectedSubject);
        adapter.setItems(list);
    }

    private void showDeadlineFormDialog(Deadline existing) {
        boolean isEdit = existing != null;
        View formView = getLayoutInflater().inflate(R.layout.dialog_deadline_form, null);

        EditText edtTitle = formView.findViewById(R.id.edtDeadlineTitle);
        AutoCompleteTextView actvSubject = formView.findViewById(R.id.actvDeadlineSubject);
        EditText edtDueDate = formView.findViewById(R.id.edtDeadlineDueDate);
        Spinner spnPriority = formView.findViewById(R.id.spnDeadlinePriority);
        Spinner spnStatus = formView.findViewById(R.id.spnDeadlineStatus);
        EditText edtDescription = formView.findViewById(R.id.edtDeadlineDescription);

        // FR-07.1: Gợi ý danh sách môn học đã tồn tại trong bảng schedules
        UiUtils.attachSubjectDropdown(actvSubject, scheduleDao.getDistinctSubjectNames());

        String[] priorityLabels = {
                getString(R.string.deadline_priority_high),
                getString(R.string.deadline_priority_medium),
                getString(R.string.deadline_priority_low)
        };
        ArrayAdapter<String> priorityAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, priorityLabels);
        priorityAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spnPriority.setAdapter(priorityAdapter);

        String[] statusLabels = {
                getString(R.string.deadline_status_todo),
                getString(R.string.deadline_status_doing),
                getString(R.string.deadline_status_done)
        };
        ArrayAdapter<String> statusAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, statusLabels);
        statusAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spnStatus.setAdapter(statusAdapter);

        final String[] chosenIsoDate = {isEdit ? existing.getDueDate() : DateTimeUtils.getTodayIsoDate()};

        if (isEdit) {
            edtTitle.setText(existing.getTitle());
            actvSubject.setText(existing.getSubjectName());
            edtDueDate.setText(DateTimeUtils.formatDisplayDate(chosenIsoDate[0]));
            spnPriority.setSelection(indexOf(PRIORITY_VALUES, existing.getPriority(), 1));
            spnStatus.setSelection(indexOf(STATUS_VALUES, existing.getStatus(), 0));
            edtDescription.setText(existing.getDescription());
        } else {
            edtDueDate.setText(DateTimeUtils.formatDisplayDate(chosenIsoDate[0]));
            spnPriority.setSelection(1); // MEDIUM
            spnStatus.setSelection(0);   // TODO (FR-03.1)
        }

        edtDueDate.setOnClickListener(v -> {
            int[] parts = DateTimeUtils.parseIsoDateParts(chosenIsoDate[0]);
            new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
                chosenIsoDate[0] = DateTimeUtils.formatIsoDate(year, month, dayOfMonth);
                edtDueDate.setError(null);
                edtDueDate.setText(DateTimeUtils.formatDisplayDate(chosenIsoDate[0]));
            }, parts[0], parts[1], parts[2]).show();
        });

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(isEdit ? R.string.deadline_dialog_edit : R.string.deadline_dialog_add)
                .setView(formView)
                .setPositiveButton(R.string.action_save, null)
                .setNegativeButton(R.string.action_cancel, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String title = edtTitle.getText().toString().trim();
            edtTitle.setError(null);
            edtDueDate.setError(null);

            if (title.isEmpty()) {
                edtTitle.setError(getString(R.string.deadline_error_title_empty));
                edtTitle.requestFocus();
                return;
            }
            if (chosenIsoDate[0] == null || chosenIsoDate[0].trim().isEmpty()) {
                edtDueDate.setError(getString(R.string.deadline_error_due_date_empty));
                return;
            }

            Deadline target = isEdit ? existing : new Deadline();
            target.setTitle(title);
            target.setSubjectName(actvSubject.getText().toString().trim());
            target.setDueDate(chosenIsoDate[0]);
            target.setPriority(PRIORITY_VALUES[spnPriority.getSelectedItemPosition()]);
            target.setStatus(STATUS_VALUES[spnStatus.getSelectedItemPosition()]);
            target.setDescription(edtDescription.getText().toString().trim());

            if (isEdit) {
                deadlineDao.update(target);
            } else {
                long insertedId = deadlineDao.insert(target);
                target.setId(insertedId);
            }
            ReminderScheduler.scheduleForDeadline(this, target);

            dialog.dismiss();
            if (selectedStatus != null && !selectedStatus.equals(target.getStatus())) {
                selectStatusTab(target.getStatus());
            } else {
                loadDeadlines();
            }
            Toast.makeText(this, R.string.deadline_saved_success, Toast.LENGTH_SHORT).show();
        }));

        UiUtils.enableDialogResizeOnKeyboard(dialog);
        dialog.show();
    }

    private int indexOf(String[] array, String target, int defaultIndex) {
        for (int i = 0; i < array.length; i++) {
            if (array[i].equals(target)) {
                return i;
            }
        }
        return defaultIndex;
    }

    @Override
    public void onToggleDone(Deadline deadline, boolean isChecked) {
        String nextStatus = isChecked ? Deadline.STATUS_DONE : Deadline.STATUS_TODO;
        deadlineDao.updateStatus(deadline.getId(), nextStatus);
        deadline.setStatus(nextStatus);
        ReminderScheduler.scheduleForDeadline(this, deadline);
        loadDeadlines();
        Toast.makeText(this,
                isChecked ? R.string.deadline_marked_done : R.string.deadline_marked_todo,
                Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onDelete(Deadline deadline) {
        UiUtils.showDeleteConfirmDialog(
                this,
                getString(R.string.deadline_delete_title),
                getString(R.string.deadline_delete_message, deadline.getTitle()),
                () -> {
                    deadlineDao.softDelete(deadline.getId());
                    ReminderScheduler.cancelForDeadline(this, deadline.getId());
                    loadDeadlines();
                    Toast.makeText(this, R.string.deadline_deleted_success, Toast.LENGTH_SHORT).show();
                });
    }
}
