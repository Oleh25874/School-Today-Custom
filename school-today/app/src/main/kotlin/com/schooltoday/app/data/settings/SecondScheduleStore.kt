package com.schooltoday.app.data.settings

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class SecondScheduleConfig(
    val enabled: Boolean = true,
    val title: String = DEFAULT_TITLE,
) {
    companion object {
        const val DEFAULT_TITLE = "Другий розклад"
    }
}

/**
 * Налаштування відображення та назви додаткового розкладу на Головній.
 */
class SecondScheduleStore(context: Context) {

    private val prefs = context.getSharedPreferences("second_schedule_settings", Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(read())
    val config: StateFlow<SecondScheduleConfig> = _config.asStateFlow()

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        _config.value = _config.value.copy(enabled = enabled)
    }

    fun setTitle(title: String) {
        val clean = title.trim().ifEmpty { SecondScheduleConfig.DEFAULT_TITLE }
        prefs.edit().putString(KEY_TITLE, clean).apply()
        _config.value = _config.value.copy(title = clean)
    }

    private fun read(): SecondScheduleConfig {
        val enabled = prefs.getBoolean(KEY_ENABLED, true)
        val title = prefs.getString(KEY_TITLE, null)?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: SecondScheduleConfig.DEFAULT_TITLE
        return SecondScheduleConfig(enabled = enabled, title = title)
    }

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_TITLE = "title"
    }
}
