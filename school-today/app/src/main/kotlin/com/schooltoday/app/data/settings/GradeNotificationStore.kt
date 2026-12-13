package com.schooltoday.app.data.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * Налаштування фонових сповіщень про оцінки.
 *
 * `knownGradeIds` — знімок уже показаних оцінок: перша синхронізація лише
 * заповнює його (baseline), щоб не завалити користувача історією оцінок.
 * Ключ складений з предмета, дати, балу й типу — він стабільний між
 * перезапусками навіть якщо сервер переставляє записи.
 */
class GradeNotificationStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, false)

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun intervalMinutes(): Long = prefs.getLong(KEY_INTERVAL, DEFAULT_INTERVAL_MINUTES)

    fun setIntervalMinutes(minutes: Long) {
        prefs.edit().putLong(KEY_INTERVAL, minutes).apply()
    }

    fun knownGradeIds(): Set<String> =
        prefs.getStringSet(KEY_KNOWN_IDS, emptySet())?.toSet().orEmpty()

    fun setKnownGradeIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_KNOWN_IDS, ids.toSet()).apply()
    }

    fun isBaselineInitialized(): Boolean = prefs.getBoolean(KEY_BASELINE, false)

    fun setBaselineInitialized(initialized: Boolean) {
        prefs.edit().putBoolean(KEY_BASELINE, initialized).apply()
    }

    fun knownRemarkIds(): Set<String> =
        prefs.getStringSet(KEY_KNOWN_REMARK_IDS, emptySet())?.toSet().orEmpty()

    fun setKnownRemarkIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_KNOWN_REMARK_IDS, ids.toSet()).apply()
    }

    fun isRemarksBaselineInitialized(): Boolean = prefs.getBoolean(KEY_REMARKS_BASELINE, false)

    fun setRemarksBaselineInitialized(initialized: Boolean) {
        prefs.edit().putBoolean(KEY_REMARKS_BASELINE, initialized).apply()
    }

    fun lastCheckAtMs(): Long = prefs.getLong(KEY_LAST_CHECK_AT, 0L)

    fun setLastCheckAtMs(timestampMs: Long) {
        prefs.edit().putLong(KEY_LAST_CHECK_AT, timestampMs).apply()
    }

    /** Після повторного ввімкнення знову збираємо baseline без сповіщень. */
    fun resetBaseline() {
        prefs.edit()
            .putBoolean(KEY_BASELINE, false)
            .putStringSet(KEY_KNOWN_IDS, emptySet())
            .putBoolean(KEY_REMARKS_BASELINE, false)
            .putStringSet(KEY_KNOWN_REMARK_IDS, emptySet())
            .putLong(KEY_LAST_CHECK_AT, 0L)
            .apply()
    }

    companion object {
        const val DEFAULT_INTERVAL_MINUTES = 30L

        private const val FILE_NAME = "grade_notifications"
        private const val KEY_ENABLED = "notifications_enabled"
        private const val KEY_INTERVAL = "check_interval_minutes"
        private const val KEY_KNOWN_IDS = "known_grade_ids"
        private const val KEY_BASELINE = "baseline_initialized"
        private const val KEY_KNOWN_REMARK_IDS = "known_remark_ids"
        private const val KEY_REMARKS_BASELINE = "remarks_baseline_initialized"
        private const val KEY_LAST_CHECK_AT = "last_check_at_ms"
    }
}
