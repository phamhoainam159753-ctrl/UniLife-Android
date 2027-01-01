package com.unilife.app.activity;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.unilife.app.R;
import com.unilife.app.utils.ThemeManager;

/**
 * Màn hình Chào mừng (Onboarding) phong cách Taskhive, chỉ hiển thị lần đầu mở ứng dụng.
 */
public class OnboardingActivity extends AppCompatActivity {

    private static final String PREF_NAME = "unilife_onboarding_prefs";
    private static final String KEY_COMPLETED = "onboarding_completed";

    public static boolean shouldShow(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return !prefs.getBoolean(KEY_COMPLETED, false);
    }

    public static void markCompleted(Context context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_COMPLETED, true)
                .apply();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyTheme(this, false);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);

        findViewById(R.id.btnOnboardingStart).setOnClickListener(v -> {
            markCompleted(this);
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            finish();
        });
    }
}
