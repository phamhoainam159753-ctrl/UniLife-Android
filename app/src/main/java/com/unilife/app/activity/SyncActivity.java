package com.unilife.app.activity;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.unilife.app.R;
import com.unilife.app.sync.FirebaseSyncManager;
import com.unilife.app.sync.SyncPrefs;
import com.unilife.app.utils.DateTimeUtils;
import com.unilife.app.utils.ThemeManager;
import com.unilife.app.utils.UiUtils;

/**
 * MH-08: Màn hình Cài đặt & Đồng bộ đám mây Firebase (FR-08.3, FR-08.4, FR-08.5, SF-05, LG-03, LG-05).
 */
public class SyncActivity extends AppCompatActivity {

    public static final String EXTRA_AUTO_SYNC_ON_START = "extra_auto_sync_on_start";

    private TextView tvEmail;
    private TextView tvStatusBadge;
    private TextView tvLastTime;
    private TextView tvPendingCount;
    private TextView tvDataSummary;
    private TextView tvCurrentTheme;
    private SwitchCompat swAutoSync;
    private ProgressBar pbLoading;
    private MaterialButton btnSyncNow;
    private MaterialButton btnLogout;
    private MaterialButton btnDeleteAccount;

    private FirebaseSyncManager syncManager;
    private SyncPrefs syncPrefs;
    private String appliedThemeKey;
    private boolean autoSyncOnStartPending;
    private boolean isUpdatingAutoSyncSwitch = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        appliedThemeKey = ThemeManager.applyTheme(this, false);
        super.onCreate(savedInstanceState);

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            redirectToAuth();
            return;
        }

        setContentView(R.layout.activity_sync);

        syncManager = new FirebaseSyncManager(this);
        syncPrefs = syncManager.getSyncPrefs();
        autoSyncOnStartPending = getIntent().getBooleanExtra(EXTRA_AUTO_SYNC_ON_START, false);

        bindViews();
        setupActions();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (ThemeManager.syncThemeIfChanged(this, appliedThemeKey)) {
            return;
        }
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            redirectToAuth();
            return;
        }
        refreshSyncStatus();
        if (autoSyncOnStartPending) {
            autoSyncOnStartPending = false;
            if (syncManager.isNetworkAvailable()) {
                triggerManualSync();
            }
        }
    }

    private void bindViews() {
        tvEmail = findViewById(R.id.tvSyncEmail);
        tvStatusBadge = findViewById(R.id.tvSyncStatusBadge);
        tvLastTime = findViewById(R.id.tvSyncLastTime);
        tvPendingCount = findViewById(R.id.tvSyncPendingCount);
        tvDataSummary = findViewById(R.id.tvSyncDataSummary);
        tvCurrentTheme = findViewById(R.id.tvSyncCurrentTheme);
        swAutoSync = findViewById(R.id.swAutoSync);
        pbLoading = findViewById(R.id.pbSyncLoading);
        btnSyncNow = findViewById(R.id.btnSyncNow);
        btnLogout = findViewById(R.id.btnSyncLogout);
        btnDeleteAccount = findViewById(R.id.btnSyncDeleteAccount);

        isUpdatingAutoSyncSwitch = true;
        swAutoSync.setChecked(syncPrefs.isAutoSyncEnabled());
        isUpdatingAutoSyncSwitch = false;
    }

    private void setupActions() {
        findViewById(R.id.btnSyncBack).setOnClickListener(v -> finish());
        findViewById(R.id.cardSyncTheme).setOnClickListener(v -> ThemeManager.showThemePickerDialog(this));
        findViewById(R.id.btnSyncChangeTheme).setOnClickListener(v -> ThemeManager.showThemePickerDialog(this));

        swAutoSync.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isUpdatingAutoSyncSwitch) {
                return;
            }
            syncPrefs.setAutoSyncEnabled(isChecked);
            if (isChecked && syncManager.isNetworkAvailable()) {
                triggerManualSync();
            }
        });

        btnSyncNow.setOnClickListener(v -> triggerManualSync());
        btnLogout.setOnClickListener(v -> confirmAndLogout());
        btnDeleteAccount.setOnClickListener(v -> confirmDeleteAccount());
    }

    private void refreshSyncStatus() {
        if (tvCurrentTheme != null) {
            tvCurrentTheme.setText(ThemeManager.getCurrentThemeTitleRes(this));
        }
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            return;
        }
        String email = user.getEmail();
        tvEmail.setText((email != null && !email.trim().isEmpty())
                ? email : getString(R.string.sync_account_unknown));

        long lastSyncAt = syncPrefs.getLastSyncAt(user.getUid());
        tvLastTime.setText(lastSyncAt > 0L
                ? DateTimeUtils.formatSyncDateTime(lastSyncAt)
                : getString(R.string.sync_last_sync_never));

        int pendingCount = syncManager.getPendingCount();
        tvPendingCount.setText(getString(R.string.sync_pending_count_value, pendingCount));

        FirebaseSyncManager.LocalDataSummary summary = syncManager.getLocalDataSummary();
        tvDataSummary.setText(getString(R.string.sync_data_summary_value,
                summary.getScheduleCount(),
                summary.getDeadlineCount(),
                summary.getGradeCount(),
                summary.getNoteCount()));

        boolean online = syncManager.isNetworkAvailable();
        if (!online) {
            tvStatusBadge.setText(R.string.sync_status_offline);
            UiUtils.applyThemedChipStyle(tvStatusBadge, R.attr.unilifeStatusWarning, R.attr.unilifeStatusWarningBg);
        } else if (pendingCount > 0) {
            tvStatusBadge.setText(getString(R.string.sync_status_pending, pendingCount));
            UiUtils.applyThemedChipStyle(tvStatusBadge, R.attr.unilifePrimary, R.attr.unilifePrimaryLight);
        } else if (lastSyncAt > 0L) {
            tvStatusBadge.setText(getString(R.string.sync_status_synced_at,
                    DateTimeUtils.formatTimestampHHmm(lastSyncAt)));
            UiUtils.applyThemedChipStyle(tvStatusBadge, R.attr.unilifeStatusSuccess, R.attr.unilifeStatusSuccessBg);
        } else {
            tvStatusBadge.setText(R.string.sync_status_ready);
            UiUtils.applyThemedChipStyle(tvStatusBadge, R.attr.unilifePrimary, R.attr.unilifePrimaryLight);
        }
    }

    private void triggerManualSync() {
        if (!syncManager.isNetworkAvailable()) {
            Toast.makeText(this, R.string.sync_error_no_network, Toast.LENGTH_LONG).show();
            refreshSyncStatus();
            return;
        }

        setSyncingState(true, false);
        syncManager.syncNow(new FirebaseSyncManager.SyncCallback() {
            @Override
            public void onSuccess(FirebaseSyncManager.SyncResult result) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setSyncingState(false, false);
                refreshSyncStatus();
                Toast.makeText(SyncActivity.this,
                        getString(R.string.sync_success_summary,
                                result.getPushedCount(), result.getPulledCount()),
                        Toast.LENGTH_LONG).show();
            }

            @Override
            public void onError(FirebaseSyncManager.SyncErrorType errorType, String message) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setSyncingState(false, false);
                refreshSyncStatus();
                Toast.makeText(SyncActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void confirmAndLogout() {
        int pendingCount = syncManager.getPendingCount();
        if (pendingCount > 0) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.sync_logout_warning_title)
                    .setMessage(getString(R.string.sync_logout_warning_message, pendingCount))
                    .setPositiveButton(R.string.sync_logout_confirm_btn, (dialog, which) -> performLogout())
                    .setNegativeButton(R.string.action_cancel, null)
                    .show();
        } else {
            performLogout();
        }
    }

    private void confirmDeleteAccount() {
        if (!syncManager.isNetworkAvailable()) {
            Toast.makeText(this, R.string.sync_error_no_network, Toast.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.sync_delete_confirm_title)
                .setMessage(R.string.sync_delete_confirm_message)
                .setPositiveButton(R.string.sync_delete_confirm_btn, (dialog, which) -> executeDeleteAccount(null))
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void executeDeleteAccount(String reauthPassword) {
        setSyncingState(true, true);
        syncManager.deleteCloudDataAndAccount(reauthPassword, new FirebaseSyncManager.SyncCallback() {
            @Override
            public void onSuccess(FirebaseSyncManager.SyncResult result) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setSyncingState(false, false);
                Toast.makeText(SyncActivity.this, R.string.sync_delete_account_success, Toast.LENGTH_LONG).show();
                finish();
            }

            @Override
            public void onError(FirebaseSyncManager.SyncErrorType errorType, String message) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setSyncingState(false, false);
                if (errorType == FirebaseSyncManager.SyncErrorType.REQUIRES_REAUTH) {
                    showReauthForDeleteDialog();
                } else {
                    Toast.makeText(SyncActivity.this, message, Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    private void showReauthForDeleteDialog() {
        int padPx = Math.round(20 * getResources().getDisplayMetrics().density);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(padPx, padPx / 2, padPx, 0);

        EditText edtPassword = new EditText(this);
        edtPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        edtPassword.setHint(R.string.auth_field_password);
        edtPassword.setMaxLines(1);
        container.addView(edtPassword);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.sync_delete_reauth_title)
                .setMessage(R.string.sync_delete_reauth_required)
                .setView(container)
                .setPositiveButton(R.string.sync_delete_confirm_btn, null)
                .setNegativeButton(R.string.action_cancel, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String password = edtPassword.getText().toString();
            if (password.trim().isEmpty()) {
                edtPassword.setError(getString(R.string.sync_delete_reauth_empty));
                edtPassword.requestFocus();
                return;
            }
            dialog.dismiss();
            executeDeleteAccount(password);
        }));
        dialog.show();
    }

    private void performLogout() {
        FirebaseAuth.getInstance().signOut();
        Toast.makeText(this, R.string.sync_logout_success, Toast.LENGTH_SHORT).show();
        finish();
    }

    private void setSyncingState(boolean busy, boolean isDeleting) {
        pbLoading.setVisibility(busy ? View.VISIBLE : View.GONE);
        btnSyncNow.setEnabled(!busy);
        btnSyncNow.setText(busy && !isDeleting ? R.string.sync_btn_syncing : R.string.sync_btn_now);
        btnLogout.setEnabled(!busy);
        btnDeleteAccount.setEnabled(!busy);
        btnDeleteAccount.setText(busy && isDeleting
                ? R.string.sync_btn_deleting_account
                : R.string.sync_btn_delete_account);
        swAutoSync.setEnabled(!busy);
    }

    private void redirectToAuth() {
        startActivity(new Intent(this, AuthActivity.class));
        finish();
    }
}
