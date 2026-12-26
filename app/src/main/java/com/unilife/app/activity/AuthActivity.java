package com.unilife.app.activity;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.Patterns;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.unilife.app.R;
import com.unilife.app.sync.FirebaseSyncManager;
import com.unilife.app.sync.SyncPrefs;
import com.unilife.app.utils.ThemeManager;

/**
 * MH-07: Màn hình Đăng nhập / Đăng ký tài khoản Firebase cho tính năng đồng bộ đám mây (FR-08.1, FR-08.2, LG-02).
 * Hỗ trợ đặt lại mật khẩu qua email và chuyển đổi về chế độ Offline bất kỳ lúc nào.
 * Tuyệt đối không lưu mật khẩu cục bộ (NFR-09) và không ghi log thông tin nhạy cảm (SF-04).
 */
public class AuthActivity extends AppCompatActivity {

    private static final int MIN_PASSWORD_LENGTH = 6;

    private EditText edtEmail;
    private EditText edtPassword;
    private CheckBox cbConsent;
    private ProgressBar pbLoading;
    private MaterialButton btnLogin;
    private MaterialButton btnRegister;
    private MaterialButton btnContinueOffline;
    private TextView btnForgotPassword;

    private FirebaseSyncManager syncManager;
    private SyncPrefs syncPrefs;
    private String appliedThemeKey;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        appliedThemeKey = ThemeManager.applyTheme(this, false);
        super.onCreate(savedInstanceState);

        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            openSyncActivityAndFinish(false);
            return;
        }

        setContentView(R.layout.activity_auth);

        syncManager = new FirebaseSyncManager(this);
        syncPrefs = syncManager.getSyncPrefs();

        bindViews();
        setupActions();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (ThemeManager.syncThemeIfChanged(this, appliedThemeKey)) {
            return;
        }
    }

    private void bindViews() {
        edtEmail = findViewById(R.id.edtAuthEmail);
        edtPassword = findViewById(R.id.edtAuthPassword);
        cbConsent = findViewById(R.id.cbAuthConsent);
        pbLoading = findViewById(R.id.pbAuthLoading);
        btnLogin = findViewById(R.id.btnAuthLogin);
        btnRegister = findViewById(R.id.btnAuthRegister);
        btnContinueOffline = findViewById(R.id.btnAuthContinueOffline);
        btnForgotPassword = findViewById(R.id.btnAuthForgotPassword);

        cbConsent.setChecked(syncPrefs.isPrivacyConsentAccepted());
    }

    private void setupActions() {
        findViewById(R.id.btnAuthBack).setOnClickListener(v -> finish());
        btnContinueOffline.setOnClickListener(v -> finish());
        btnLogin.setOnClickListener(v -> attemptAuth(false));
        btnRegister.setOnClickListener(v -> attemptAuth(true));
        btnForgotPassword.setOnClickListener(v -> showForgotPasswordDialog());
        edtPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptAuth(false);
                return true;
            }
            return false;
        });
    }

    private void attemptAuth(boolean isRegister) {
        String email = edtEmail.getText().toString().trim();
        String password = edtPassword.getText().toString();

        if (!validateInputs(email, password)) {
            return;
        }

        if (!syncManager.isNetworkAvailable()) {
            Toast.makeText(this, R.string.sync_error_no_network, Toast.LENGTH_LONG).show();
            return;
        }

        setLoading(true);
        FirebaseAuth auth = FirebaseAuth.getInstance();
        if (isRegister) {
            auth.createUserWithEmailAndPassword(email, password)
                    .addOnCompleteListener(this, task -> {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        setLoading(false);
                        if (task.isSuccessful()) {
                            syncPrefs.setPrivacyConsentAccepted(true);
                            Toast.makeText(this, R.string.auth_register_success, Toast.LENGTH_SHORT).show();
                            openSyncActivityAndFinish(true);
                        } else {
                            Toast.makeText(this, mapAuthError(task.getException()), Toast.LENGTH_LONG).show();
                        }
                    });
        } else {
            auth.signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener(this, task -> {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        setLoading(false);
                        if (task.isSuccessful()) {
                            syncPrefs.setPrivacyConsentAccepted(true);
                            Toast.makeText(this, R.string.auth_login_success, Toast.LENGTH_SHORT).show();
                            openSyncActivityAndFinish(true);
                        } else {
                            Toast.makeText(this, mapAuthError(task.getException()), Toast.LENGTH_LONG).show();
                        }
                    });
        }
    }

    private void showForgotPasswordDialog() {
        int padPx = Math.round(20 * getResources().getDisplayMetrics().density);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(padPx, padPx / 2, padPx, 0);

        EditText edtResetEmail = new EditText(this);
        edtResetEmail.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        edtResetEmail.setHint(R.string.auth_field_email);
        edtResetEmail.setMaxLines(1);
        String currentEmail = edtEmail.getText().toString().trim();
        if (!currentEmail.isEmpty()) {
            edtResetEmail.setText(currentEmail);
            edtResetEmail.setSelection(currentEmail.length());
        }
        container.addView(edtResetEmail);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.auth_forgot_dialog_title)
                .setMessage(R.string.auth_forgot_dialog_message)
                .setView(container)
                .setPositiveButton(R.string.auth_forgot_send_btn, null)
                .setNegativeButton(R.string.action_cancel, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String targetEmail = edtResetEmail.getText().toString().trim();
            if (targetEmail.isEmpty()) {
                edtResetEmail.setError(getString(R.string.auth_error_email_empty));
                edtResetEmail.requestFocus();
                return;
            }
            if (!Patterns.EMAIL_ADDRESS.matcher(targetEmail).matches()) {
                edtResetEmail.setError(getString(R.string.auth_error_email_invalid));
                edtResetEmail.requestFocus();
                return;
            }
            if (!syncManager.isNetworkAvailable()) {
                Toast.makeText(this, R.string.sync_error_no_network, Toast.LENGTH_LONG).show();
                return;
            }
            dialog.dismiss();
            setLoading(true);
            FirebaseAuth.getInstance().sendPasswordResetEmail(targetEmail)
                    .addOnCompleteListener(this, task -> {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        setLoading(false);
                        if (task.isSuccessful()) {
                            Toast.makeText(this, R.string.auth_forgot_success, Toast.LENGTH_LONG).show();
                        } else {
                            Toast.makeText(this, R.string.auth_forgot_failed, Toast.LENGTH_LONG).show();
                        }
                    });
        }));
        dialog.show();
    }

    private boolean validateInputs(String email, String password) {
        edtEmail.setError(null);
        edtPassword.setError(null);

        if (email.isEmpty()) {
            edtEmail.setError(getString(R.string.auth_error_email_empty));
            edtEmail.requestFocus();
            return false;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            edtEmail.setError(getString(R.string.auth_error_email_invalid));
            edtEmail.requestFocus();
            return false;
        }
        if (password.isEmpty()) {
            edtPassword.setError(getString(R.string.auth_error_password_empty));
            edtPassword.requestFocus();
            return false;
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            edtPassword.setError(getString(R.string.auth_error_password_short));
            edtPassword.requestFocus();
            return false;
        }
        if (!cbConsent.isChecked()) {
            Toast.makeText(this, R.string.auth_error_consent_required, Toast.LENGTH_LONG).show();
            return false;
        }
        return true;
    }

    private String mapAuthError(Exception exception) {
        if (exception instanceof FirebaseNetworkException || !syncManager.isNetworkAvailable()) {
            return getString(R.string.sync_error_no_network);
        }
        if (exception instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) exception).getErrorCode();
            switch (code) {
                case "ERROR_INVALID_EMAIL":
                    return getString(R.string.auth_error_invalid_email);
                case "ERROR_WRONG_PASSWORD":
                case "ERROR_USER_NOT_FOUND":
                case "ERROR_INVALID_CREDENTIAL":
                    return getString(R.string.auth_error_wrong_credentials);
                case "ERROR_EMAIL_ALREADY_IN_USE":
                    return getString(R.string.auth_error_email_in_use);
                case "ERROR_WEAK_PASSWORD":
                    return getString(R.string.auth_error_weak_password);
                case "ERROR_TOO_MANY_REQUESTS":
                    return getString(R.string.auth_error_too_many_requests);
                case "ERROR_USER_DISABLED":
                    return getString(R.string.auth_error_user_disabled);
                case "ERROR_OPERATION_NOT_ALLOWED":
                    return getString(R.string.auth_error_operation_not_allowed);
                default:
                    return getString(R.string.auth_error_generic);
            }
        }
        return getString(R.string.auth_error_generic);
    }

    private void setLoading(boolean loading) {
        pbLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnLogin.setEnabled(!loading);
        btnRegister.setEnabled(!loading);
        btnContinueOffline.setEnabled(!loading);
        btnForgotPassword.setEnabled(!loading);
        edtEmail.setEnabled(!loading);
        edtPassword.setEnabled(!loading);
        cbConsent.setEnabled(!loading);
    }

    private void openSyncActivityAndFinish(boolean triggerInitialSync) {
        Intent intent = new Intent(this, SyncActivity.class);
        intent.putExtra(SyncActivity.EXTRA_AUTO_SYNC_ON_START, triggerInitialSync);
        startActivity(intent);
        finish();
    }
}
