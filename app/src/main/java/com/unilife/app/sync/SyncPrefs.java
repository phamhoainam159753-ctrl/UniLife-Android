package com.unilife.app.sync;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Lưu trữ cấu hình và mốc thời gian đồng bộ gần nhất ({@code last_sync_at}) trong {@link SharedPreferences}.
 * Không lưu mật khẩu hoặc token nhạy cảm theo quy định NFR-09 và SF-04.
 */
public class SyncPrefs {

    private static final String PREFS_NAME = "unilife_sync_prefs";
    private static final String KEY_LAST_SYNC_PREFIX = "last_sync_at_";
    private static final String KEY_AUTO_SYNC = "auto_sync_enabled";
    private static final String KEY_PRIVACY_CONSENT = "privacy_consent_accepted";

    private final SharedPreferences prefs;

    public SyncPrefs(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public long getLastSyncAt(String uid) {
        if (uid == null || uid.trim().isEmpty()) {
            return 0L;
        }
        return prefs.getLong(KEY_LAST_SYNC_PREFIX + uid, 0L);
    }

    public void setLastSyncAt(String uid, long epochMillis) {
        if (uid == null || uid.trim().isEmpty()) {
            return;
        }
        prefs.edit().putLong(KEY_LAST_SYNC_PREFIX + uid, epochMillis).apply();
    }

    public void clearLastSyncAt(String uid) {
        if (uid == null || uid.trim().isEmpty()) {
            return;
        }
        prefs.edit().remove(KEY_LAST_SYNC_PREFIX + uid).apply();
    }

    public boolean isAutoSyncEnabled() {
        return prefs.getBoolean(KEY_AUTO_SYNC, false);
    }

    public void setAutoSyncEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_AUTO_SYNC, enabled).apply();
    }

    public boolean isPrivacyConsentAccepted() {
        return prefs.getBoolean(KEY_PRIVACY_CONSENT, false);
    }

    public void setPrivacyConsentAccepted(boolean accepted) {
        prefs.edit().putBoolean(KEY_PRIVACY_CONSENT, accepted).apply();
    }
}
