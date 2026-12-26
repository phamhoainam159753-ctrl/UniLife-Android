package com.unilife.app.activity;

import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.unilife.app.R;
import com.unilife.app.adapter.ChecklistAdapter;
import com.unilife.app.database.NoteChecklistDao;
import com.unilife.app.database.NoteDao;
import com.unilife.app.database.ScheduleDao;
import com.unilife.app.model.Note;
import com.unilife.app.model.NoteChecklist;
import com.unilife.app.utils.NoteTemplateUtils;
import com.unilife.app.utils.ThemeManager;
import com.unilife.app.utils.UiUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * MH-06: Màn hình Chi tiết / Soạn thảo Ghi chú và Khối Checklist (FR-05, FR-06, FR-07.1, BR-07).
 */
public class NoteDetailActivity extends AppCompatActivity
        implements ChecklistAdapter.OnChecklistActionListener {

    public static final String EXTRA_NOTE_ID = "extra_note_id";
    public static final String EXTRA_TEMPLATE_TYPE = "extra_template_type";

    private static final String[] PASTEL_COLORS = {
            "#FFFFFF", "#FBF3DB", "#EDF3EC", "#E7F3F8", "#F9EEF3"
    };

    private NoteDao noteDao;
    private NoteChecklistDao checklistDao;
    private ScheduleDao scheduleDao;

    private LinearLayout rootNoteDetail;
    private TextView tvHeader;
    private ImageButton btnPin;
    private ImageButton btnDelete;
    private EditText edtTitle;
    private AutoCompleteTextView actvSubjectTag;
    private EditText edtContent;
    private EditText edtChecklistInput;
    private TextView tvNoteColorLabel;
    private TextView tvNoteChecklistTitle;
    private TextView tvChecklistProgress;
    private TextView tvChecklistEmpty;
    private ListView lvChecklists;

    private ChecklistAdapter checklistAdapter;
    private final List<NoteChecklist> checklistItems = new ArrayList<>();

    private Note currentNote;
    private boolean isEditMode = false;

    private String initialTitle = "";
    private String initialSubjectTag = "";
    private String initialContent = "";
    private String initialColorHex = Note.DEFAULT_COLOR_HEX;
    private boolean initialPinned = false;
    private boolean checklistChangedOnNewNote = false;
    private String appliedThemeKey;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        appliedThemeKey = ThemeManager.applyTheme(this, false);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_note_detail);

        noteDao = new NoteDao(this);
        checklistDao = new NoteChecklistDao(this);
        scheduleDao = new ScheduleDao(this);

        bindViews();
        loadNoteOrCreateNew();
        setupListeners();
        renderNoteToForm();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (ThemeManager.syncThemeIfChanged(this, appliedThemeKey)) {
            return;
        }
    }

    private void bindViews() {
        rootNoteDetail = findViewById(R.id.rootNoteDetail);
        tvHeader = findViewById(R.id.tvNoteDetailHeader);
        btnPin = findViewById(R.id.btnNotePin);
        btnDelete = findViewById(R.id.btnNoteDelete);
        edtTitle = findViewById(R.id.edtNoteTitle);
        actvSubjectTag = findViewById(R.id.actvNoteSubjectTag);
        edtContent = findViewById(R.id.edtNoteContent);
        edtChecklistInput = findViewById(R.id.edtChecklistInput);
        tvNoteColorLabel = findViewById(R.id.tvNoteColorLabel);
        tvNoteChecklistTitle = findViewById(R.id.tvNoteChecklistTitle);
        tvChecklistProgress = findViewById(R.id.tvChecklistProgress);
        tvChecklistEmpty = findViewById(R.id.tvChecklistEmpty);
        lvChecklists = findViewById(R.id.lvNoteChecklists);

        lvChecklists.setEmptyView(findViewById(R.id.tvChecklistEmpty));
        checklistAdapter = new ChecklistAdapter(this, this);
        lvChecklists.setAdapter(checklistAdapter);

        // FR-07.1: Gợi ý môn học từ Lịch học
        UiUtils.attachSubjectDropdown(actvSubjectTag, scheduleDao.getDistinctSubjectNames());
    }

    private void loadNoteOrCreateNew() {
        long noteId = getIntent().getLongExtra(EXTRA_NOTE_ID, -1L);
        if (noteId > 0) {
            Note loaded = noteDao.getById(noteId);
            if (loaded != null) {
                currentNote = loaded;
                isEditMode = true;
                checklistItems.clear();
                checklistItems.addAll(checklistDao.getByNoteSyncId(currentNote.getSyncId()));
                return;
            }
        }

        isEditMode = false;
        currentNote = new Note();
        currentNote.setSyncId(UUID.randomUUID().toString());
        String templateType = getIntent().getStringExtra(EXTRA_TEMPLATE_TYPE);
        currentNote.setTemplateType(templateType);
        currentNote.setContent(NoteTemplateUtils.getTemplateContent(this, templateType));
        currentNote.setColorHex(Note.DEFAULT_COLOR_HEX);
    }

    private void setupListeners() {
        findViewById(R.id.btnNoteBack).setOnClickListener(v -> handleBackNavigation());
        findViewById(R.id.btnNoteSave).setOnClickListener(v -> saveNote());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                handleBackNavigation();
            }
        });

        btnPin.setOnClickListener(v -> {
            currentNote.setPinned(!currentNote.isPinned());
            updatePinButtonState();
            if (isEditMode && currentNote.getId() > 0) {
                noteDao.update(currentNote);
                initialPinned = currentNote.isPinned();
            }
            Toast.makeText(this,
                    currentNote.isPinned() ? R.string.note_pinned_toast : R.string.note_unpinned_toast,
                    Toast.LENGTH_SHORT).show();
        });

        btnDelete.setOnClickListener(v -> {
            if (!isEditMode || currentNote.getId() <= 0) {
                return;
            }
            String titleForDialog = currentNote.getTitle() != null && !currentNote.getTitle().trim().isEmpty()
                    ? currentNote.getTitle()
                    : edtTitle.getText().toString().trim();
            UiUtils.showDeleteConfirmDialog(
                    this,
                    getString(R.string.note_delete_title),
                    getString(R.string.note_delete_message, titleForDialog),
                    () -> {
                        noteDao.softDeleteWithChecklists(currentNote.getId(), currentNote.getSyncId());
                        Toast.makeText(this, R.string.note_deleted_success, Toast.LENGTH_SHORT).show();
                        finish();
                    });
        });

        findViewById(R.id.btnAddChecklistItem).setOnClickListener(v -> addChecklistItem());
        edtChecklistInput.setOnEditorActionListener((v, actionId, event) -> {
            boolean isEnter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_DONE || isEnter) {
                addChecklistItem();
                return true;
            }
            return false;
        });

        LinearLayout llColorPicker = findViewById(R.id.llNoteColorPicker);
        UiUtils.buildColorPicker(this, llColorPicker, PASTEL_COLORS, currentNote.getColorHex(),
                colorHex -> {
                    currentNote.setColorHex(colorHex);
                    applyBackgroundColor();
                });
    }

    private void renderNoteToForm() {
        tvHeader.setText(isEditMode ? R.string.note_detail_title_edit : R.string.note_detail_title_new);
        btnDelete.setVisibility(isEditMode ? View.VISIBLE : View.GONE);

        edtTitle.setText(currentNote.getTitle());
        actvSubjectTag.setText(currentNote.getSubjectTag());
        edtContent.setText(currentNote.getContent());

        updatePinButtonState();
        applyBackgroundColor();
        refreshChecklistUi();
        captureInitialState();
    }

    private void captureInitialState() {
        initialTitle = safeTrim(currentNote.getTitle());
        initialSubjectTag = safeTrim(currentNote.getSubjectTag());
        initialContent = currentNote.getContent() != null ? currentNote.getContent() : "";
        initialColorHex = currentNote.getColorHex() != null ? currentNote.getColorHex() : Note.DEFAULT_COLOR_HEX;
        initialPinned = currentNote.isPinned();
        checklistChangedOnNewNote = false;
    }

    private String safeTrim(String text) {
        return text != null ? text.trim() : "";
    }

    private boolean hasUnsavedChanges() {
        String currentTitle = safeTrim(edtTitle.getText().toString());
        String currentSubject = safeTrim(actvSubjectTag.getText().toString());
        String currentContent = edtContent.getText().toString();
        String currentColor = currentNote.getColorHex() != null
                ? currentNote.getColorHex() : Note.DEFAULT_COLOR_HEX;

        return !currentTitle.equals(initialTitle)
                || !currentSubject.equals(initialSubjectTag)
                || !currentContent.equals(initialContent)
                || !currentColor.equalsIgnoreCase(initialColorHex)
                || currentNote.isPinned() != initialPinned
                || checklistChangedOnNewNote;
    }

    private void handleBackNavigation() {
        if (!hasUnsavedChanges()) {
            finish();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.note_unsaved_title)
                .setMessage(R.string.note_unsaved_message)
                .setPositiveButton(R.string.note_save_btn, (d, w) -> saveNote())
                .setNegativeButton(R.string.note_unsaved_discard, (d, w) -> finish())
                .setNeutralButton(R.string.note_unsaved_stay, null)
                .show();
    }

    private void updatePinButtonState() {
        int color = ThemeManager.resolveColor(this,
                currentNote.isPinned() ? R.attr.unilifePrimary : R.attr.unilifeTextSecondary);
        btnPin.setColorFilter(color);
    }

    private void applyBackgroundColor() {
        int surface = ThemeManager.resolveColor(this, R.attr.unilifeSurface);
        boolean isCustom = ThemeManager.isCustomNoteColor(currentNote.getColorHex());
        rootNoteDetail.setBackgroundColor(isCustom
                ? UiUtils.parseColorSafe(currentNote.getColorHex(), surface)
                : surface);
        int textPrimary = isCustom
                ? ContextCompat.getColor(this, R.color.note_pastel_text)
                : ThemeManager.resolveColor(this, R.attr.unilifeTextPrimary);
        int textSecondary = isCustom
                ? ContextCompat.getColor(this, R.color.note_pastel_text_muted)
                : ThemeManager.resolveColor(this, R.attr.unilifeTextSecondary);
        int textMuted = isCustom
                ? ContextCompat.getColor(this, R.color.note_pastel_text_muted)
                : ThemeManager.resolveColor(this, R.attr.unilifeTextMuted);

        edtTitle.setTextColor(textPrimary);
        edtTitle.setHintTextColor(textMuted);
        edtContent.setTextColor(textPrimary);
        edtContent.setHintTextColor(textMuted);
        actvSubjectTag.setTextColor(textPrimary);
        actvSubjectTag.setHintTextColor(textMuted);
        if (tvNoteColorLabel != null) {
            tvNoteColorLabel.setTextColor(textSecondary);
        }
        if (tvNoteChecklistTitle != null) {
            tvNoteChecklistTitle.setTextColor(textPrimary);
        }
        if (tvChecklistEmpty != null) {
            tvChecklistEmpty.setTextColor(textSecondary);
        }
        if (checklistAdapter != null) {
            checklistAdapter.setDarkTextOnLightBackground(isCustom);
        }
    }

    private void addChecklistItem() {
        edtChecklistInput.setError(null);
        String text = edtChecklistInput.getText().toString().trim();
        if (text.isEmpty()) {
            edtChecklistInput.setError(getString(R.string.note_error_checklist_empty));
            edtChecklistInput.requestFocus();
            return;
        }

        NoteChecklist item = new NoteChecklist(
                currentNote.getSyncId(),
                text,
                0,
                checklistItems.size()
        );

        if (isEditMode && currentNote.getId() > 0) {
            long id = checklistDao.insert(item);
            item.setId(id);
        } else {
            checklistChangedOnNewNote = true;
        }
        checklistItems.add(item);
        edtChecklistInput.setText("");
        refreshChecklistUi();
    }

    private void refreshChecklistUi() {
        checklistAdapter.setItems(checklistItems);
        UiUtils.setListViewHeightBasedOnChildren(lvChecklists);

        int total = checklistItems.size();
        if (total == 0) {
            tvChecklistProgress.setVisibility(View.GONE);
        } else {
            int checkedCount = 0;
            for (NoteChecklist item : checklistItems) {
                if (item.isChecked()) {
                    checkedCount++;
                }
            }
            tvChecklistProgress.setVisibility(View.VISIBLE);
            tvChecklistProgress.setText(getString(R.string.note_checklist_progress, checkedCount, total));
        }
    }

    private void saveNote() {
        edtTitle.setError(null);
        String title = edtTitle.getText().toString().trim();
        if (title.isEmpty()) {
            edtTitle.setError(getString(R.string.note_error_title_empty));
            edtTitle.requestFocus();
            return;
        }

        currentNote.setTitle(title);
        currentNote.setSubjectTag(actvSubjectTag.getText().toString().trim());
        currentNote.setContent(edtContent.getText().toString());

        if (isEditMode && currentNote.getId() > 0) {
            noteDao.update(currentNote);
        } else {
            long newId = noteDao.insert(currentNote);
            currentNote.setId(newId);
            isEditMode = true;
            for (int i = 0; i < checklistItems.size(); i++) {
                NoteChecklist item = checklistItems.get(i);
                item.setNoteSyncId(currentNote.getSyncId());
                item.setSortOrder(i);
                if (item.getId() <= 0) {
                    long itemId = checklistDao.insert(item);
                    item.setId(itemId);
                }
            }
        }

        Toast.makeText(this, R.string.note_saved_success, Toast.LENGTH_SHORT).show();
        finish();
    }

    @Override
    public void onToggleChecked(NoteChecklist item, boolean isChecked) {
        item.setChecked(isChecked);
        if (item.getId() > 0) {
            checklistDao.updateChecked(item.getId(), isChecked);
        } else {
            checklistChangedOnNewNote = true;
        }
        refreshChecklistUi();
    }

    @Override
    public void onDeleteItem(NoteChecklist item) {
        UiUtils.showDeleteConfirmDialog(
                this,
                getString(R.string.note_checklist_delete_title),
                getString(R.string.note_checklist_delete_message, item.getItemText()),
                () -> {
                    if (item.getId() > 0) {
                        checklistDao.softDelete(item.getId());
                    } else {
                        checklistChangedOnNewNote = true;
                    }
                    checklistItems.remove(item);
                    refreshChecklistUi();
                });
    }
}
