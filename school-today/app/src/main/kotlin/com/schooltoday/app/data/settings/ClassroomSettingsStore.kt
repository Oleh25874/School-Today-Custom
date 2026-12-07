package com.schooltoday.app.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Налаштування ввімкнення/вимкнення вкладки Google Classroom.
 * Якщо вимкнено — вкладка приховується, WebView не створюється і кеш не завантажується.
 */
class ClassroomSettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("classroom_settings", Context.MODE_PRIVATE)

    private val _enabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, true))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        _enabled.value = enabled
    }

    private companion object {
        const val KEY_ENABLED = "enabled"
    }
}
