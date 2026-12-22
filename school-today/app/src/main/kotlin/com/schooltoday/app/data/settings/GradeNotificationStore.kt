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

    fun knownGradeIds(pupilId: Int = 0): Set<String> =
        prefs.getStringSet(scoped(KEY_KNOWN_IDS, pupilId), null)?.toSet()
            ?: if (pupilId > 0) prefs.getStringSet(KEY_KNOWN_IDS, emptySet())?.toSet().orEmpty() else emptySet()

    fun setKnownGradeIds(ids: Set<String>, pupilId: Int = 0) {
        prefs.edit().putStringSet(scoped(KEY_KNOWN_IDS, pupilId), ids.toSet()).apply()
    }

    fun isBaselineInitialized(pupilId: Int = 0): Boolean =
        if (prefs.contains(scoped(KEY_BASELINE, pupilId))) {
            prefs.getBoolean(scoped(KEY_BASELINE, pupilId), false)
        } else if (pupilId > 0) {
            prefs.getBoolean(KEY_BASELINE, false)
        } else {
            false
        }

    fun setBaselineInitialized(initialized: Boolean, pupilId: Int = 0) {
        prefs.edit().putBoolean(scoped(KEY_BASELINE, pupilId), initialized).apply()
    }

    fun knownRemarkIds(pupilId: Int = 0): Set<String> =
        prefs.getStringSet(scoped(KEY_KNOWN_REMARK_IDS, pupilId), null)?.toSet()
            ?: if (pupilId > 0) prefs.getStringSet(KEY_KNOWN_REMARK_IDS, emptySet())?.toSet().orEmpty() else emptySet()

    fun setKnownRemarkIds(ids: Set<String>, pupilId: Int = 0) {
        prefs.edit().putStringSet(scoped(KEY_KNOWN_REMARK_IDS, pupilId), ids.toSet()).apply()
    }

    fun isRemarksBaselineInitialized(pupilId: Int = 0): Boolean =
        if (prefs.contains(scoped(KEY_REMARKS_BASELINE, pupilId))) {
            prefs.getBoolean(scoped(KEY_REMARKS_BASELINE, pupilId), false)
        } else if (pupilId > 0) {
            prefs.getBoolean(KEY_REMARKS_BASELINE, false)
        } else {
            false
        }

    fun setRemarksBaselineInitialized(initialized: Boolean, pupilId: Int = 0) {
        prefs.edit().putBoolean(scoped(KEY_REMARKS_BASELINE, pupilId), initialized).apply()
    }

    fun lastCheckAtMs(): Long = prefs.getLong(KEY_LAST_CHECK_AT, 0L)

    fun setLastCheckAtMs(timestampMs: Long) {
        prefs.edit().putLong(KEY_LAST_CHECK_AT, timestampMs).apply()
    }

    /** Після повторного ввімкнення знову збираємо baseline без сповіщень. */
    fun resetBaseline() {
        val editor = prefs.edit()
        prefs.all.keys
            .filter {
                it.startsWith(KEY_BASELINE) ||
                    it.startsWith(KEY_KNOWN_IDS) ||
                    it.startsWith(KEY_REMARKS_BASELINE) ||
                    it.startsWith(KEY_KNOWN_REMARK_IDS)
            }
            .forEach { editor.remove(it) }
        editor.putLong(KEY_LAST_CHECK_AT, 0L).apply()
    }

    private fun scoped(base: String, pupilId: Int): String =
        if (pupilId > 0) "${base}_$pupilId" else base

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
