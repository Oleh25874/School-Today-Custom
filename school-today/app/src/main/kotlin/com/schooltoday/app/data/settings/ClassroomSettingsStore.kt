package com.schooltoday.app.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Налаштування вкладки Google Classroom: ввімкнення та індекс Google-акаунта (`/u/0/`, `/u/1/`, `/u/2/`).
 */
class ClassroomSettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("classroom_settings", Context.MODE_PRIVATE)

    private val _enabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, true))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _accountIndex = MutableStateFlow(prefs.getInt(KEY_ACCOUNT_INDEX, 0).coerceIn(0, 3))
    val accountIndex: StateFlow<Int> = _accountIndex.asStateFlow()

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        _enabled.value = enabled
    }

    fun setAccountIndex(index: Int) {
        val safe = index.coerceIn(0, 3)
        prefs.edit().putInt(KEY_ACCOUNT_INDEX, safe).apply()
        _accountIndex.value = safe
    }

    fun homeUrl(): String = "https://classroom.google.com/u/${_accountIndex.value}/h"

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_ACCOUNT_INDEX = "account_index"
    }
}
